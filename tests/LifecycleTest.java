// SPDX-License-Identifier: Apache-2.0
package local.kiosktmux;

import android.graphics.Canvas;
import android.view.Surface;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import me.jxl.kiosk.plugins.CardSurface;

public class LifecycleTest {
    static class Fake implements Monitor.Connection {
        int calls;
        boolean closed;
        @Override public void cancel() { closed = true; }
        @Override public Snapshot fetch(Options.Target t, String pane, int cycle, Snapshot previous) throws Exception {
            calls++;
            return new Snapshot(t.host, pane + ":" + cycle);
        }
    }

    static class Display implements CardSurface {
        int attempts, requested, posted;
        Canvas canvas = new Canvas();
        public int width() { return 1280; }
        public int height() { return 746; }
        public float density() { return 1; }
        public Canvas lockCanvas() { attempts++; return canvas; }
        public void unlockCanvasAndPost(Canvas c) { posted++; assert c == canvas && c.depth == 0; }
        public Surface surface() { return null; }
        public void requestFrame() { requested++; }
        public long frameIntervalNanos() { return 0; }
    }

    public static void main(String[] args) throws Exception {
        Map<String, Object> settings = Map.of("host1", "one.example", "host2", "two.example", "user1", "a", "user2", "b");
        Options a = new Options(Map.of()), b = new Options(Map.of("server", 2.0));
        assert a.server == 1 && a.stretch("fill") == 0 && a.stretch("fit") == 100 && !a.status;
        Options custom = new Options(Map.of("vertical_stretch", 60, "font_scale", 999, "horizontal_stretch", 0,
            "interval", 1, "scale", "fit", "status", true));
        assert custom.stretch("fill") == 100 && custom.font == 150 && custom.horizontal == 50;
        assert custom.interval == 500 && custom.status && custom.scale.equals("fit");
        assert !new Options.Target(Map.of("host1", "h", "user1", "a", "port1", 22.5), 1).valid();
        assert !Ssh.validPane("1") && !Ssh.validPane("%12 ") && !Ssh.validPane("%1\n") && Ssh.validPane("%0");
        assert Ssh.select("%0 left\nbad\n%8 right", "", -1).equals("%8 right");
        assert Ssh.select("%0 left\n%8 right", "%0", 1).equals("%0 left");
        try {
            Ssh.select("%0 left", "%1", 0);
            throw new AssertionError();
        } catch (IOException expected) { }

        ArrayDeque<Runnable> pending = new ArrayDeque<>();
        List<Fake> opened = new ArrayList<>();
        Monitor m = new Monitor(pending::add, () -> {
            Fake connection = new Fake();
            opened.add(connection);
            return connection;
        });
        m.configure(settings, a);
        long now = Monitor.now() + 100;
        m.tick(now);
        assert opened.isEmpty();
        m.frame(now);
        m.tick(now);
        m.tick(now);
        assert pending.size() == 1;
        m.configure(settings, b);
        assert opened.get(0).closed;
        pending.remove().run();
        assert m.frame(now) == Snapshot.WAITING;
        m.tick(now);
        pending.remove().run();
        assert m.frame(now).header.equals("two.example");
        m.navigate(-1);
        assert m.frame(now) == Snapshot.WAITING;
        m.tick(now);
        pending.remove().run();
        assert m.frame(now).text.equals(":-1");
        m.tick(now + 1600);
        assert opened.get(2).closed;
        m.frame(now + 2000);
        m.tick(now + 2000);
        m.destroy();
        pending.remove().run();
        assert m.frame(now) == Snapshot.WAITING && opened.get(3).closed;

        AtomicInteger count = new AtomicInteger();
        Monitor errors = new Monitor(Runnable::run, () -> new Fake() {
            @Override public Snapshot fetch(Options.Target t, String p, int c, Snapshot old) throws Exception {
                if (count.incrementAndGet() == 1) throw new IOException("untrusted detail");
                throw new Monitor.Blocked("Check settings");
            }
        });
        errors.configure(settings, new Options(Map.of("pane", "invalid")));
        errors.frame(now);
        errors.tick(now);
        assert count.get() == 0;
        errors.configure(settings, a);
        errors.tick(now);
        assert !errors.frame(now).text.contains("untrusted");
        errors.tick(now + 100);
        assert count.get() == 1;
        errors.frame(now + 5000);
        errors.tick(now + 5000);
        errors.frame(now + 50000);
        errors.tick(now + 50000);
        assert count.get() == 2;
        errors.destroy();

        Plugin plugin = new Plugin();
        Display d = new Display();
        Plugin.Terminal card = plugin.create(Map.of());
        card.onFrame(d, 1);
        assert d.canvas.labels.equals(List.of("Waiting for SSH"));
        card.onFrame(d, 2);
        assert d.attempts == 1;
        card.onResize(d, d.width(), d.height());
        card.onFrame(d, 3);
        assert d.attempts == 2 && d.posted == 2;
        Snapshot full = new Snapshot("private", ("A".repeat(169) + "\n").repeat(40));
        Renderer.draw(d.canvas, full, a, "fill", false, false, 0, 0);
        assert d.canvas.labels.size() == 40 && !d.canvas.labels.contains("private");
        assert Math.abs(d.canvas.sx - .6305) < .001 && Math.abs(d.canvas.sy - .7949) < .001;
        Renderer.draw(d.canvas, full, new Options(Map.of("diagnostic", true)), "fit", false, false, 0, 0);
        assert d.canvas.labels.get(40).startsWith("canvas 1280x746 grid 169x40 fit status=false");
        d.canvas = null;
        card.onResize(d, 1280, 746);
        card.onFrame(d, 4);
        assert d.posted == 2;
        d.canvas = new Canvas();
        card.onFrame(d, 5);
        assert d.posted == 3;
        card.onTouch(d, 0, 10, 10);
        Thread.sleep(610);
        card.onTouch(d, 2, 10, 10);
        card.onTouch(d, 0, 10, 10);
        card.onTouch(d, 2, 10, 10);
        assert card.mode().equals("fit");
        card.onArgs(d, Map.of());
        assert card.mode().equals("fit");
        card.onArgs(d, Map.of("scale", "zoom", "status", 1));
        assert card.mode().equals("zoom") && card.status();
        plugin.stop();
        int before = d.requested;
        card.onFrame(d, 4);
        assert before == d.requested;
        System.out.println("Configuration, pane selection, stale result, hidden, retries, touch and same-size resize PASS");
    }
}
