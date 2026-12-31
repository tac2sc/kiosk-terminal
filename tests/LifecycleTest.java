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

    private static void endpointChanges() throws Exception {
        var dir = java.nio.file.Files.createTempDirectory("slots");
        String first = UUID.randomUUID().toString();
        var values = new HashMap<String, Object>(Map.of("host1", "one.example", "user1", "viewer",
            "password1", first, "host2", "two.example", "user2", "viewer", "password2", UUID.randomUUID().toString()));
        Options options = new Options(Map.of());
        var settings = Plugin.checkedSettings(dir.toFile(), values);
        assert new Options.Target(settings, 1).valid();
        var slot = dir.resolve("ssh-slot-1");
        assert !java.nio.file.Files.readString(slot).contains(first);
        var connections = new ArrayList<Fake>();
        Monitor m = new Monitor(Runnable::run, () -> {
            Fake f = new Fake();
            connections.add(f);
            return f;
        });
        m.configure(settings, options);
        long time = Monitor.now() + 100;
        m.frame(time);
        m.tick(time);
        assert connections.size() == 1;
        m.navigate(1);
        assert m.frame(time).text.equals(":1") && connections.size() == 1;
        values.put("host1", "two.example"); // host saved, previous password still present
        settings = Plugin.checkedSettings(dir.toFile(), values);
        assert !settings.containsKey("password1") && new Options.Target(settings, 2).valid();
        m.configure(settings, options);
        assert m.frame(time) == Snapshot.WAITING;
        m.tick(time);
        m.navigate(1);
        m.tick(time);
        assert connections.get(0).closed && connections.size() == 1;
        assert m.frame(time).text.contains("Clear");
        m.destroy();
        // Simulate a restart from just the saved files and host settings.
        assert !new Options.Target(Plugin.checkedSettings(dir.toFile(), values), 1).valid();
        values.put("password1", UUID.randomUUID().toString()); // no observed clear
        assert !new Options.Target(Plugin.checkedSettings(dir.toFile(), values), 1).valid();
        values.put("host1", "ONE.example");
        assert new Options.Target(Plugin.checkedSettings(dir.toFile(), values), 1).valid();
        values.put("port1", 2222);
        assert !new Options.Target(Plugin.checkedSettings(dir.toFile(), values), 1).valid();
        values.put("password1", "");
        assert !new Options.Target(Plugin.checkedSettings(dir.toFile(), values), 1).valid();
        assert !new Options.Target(Plugin.checkedSettings(dir.toFile(), values), 1).valid(); // still cleared after restart
        values.put("password1", UUID.randomUUID().toString());
        assert new Options.Target(Plugin.checkedSettings(dir.toFile(), values), 1).valid();
        values.put("host3", "one.example");
        values.put("password3", first);
        assert !new Options.Target(Plugin.checkedSettings(dir.toFile(), values), 3).valid();
        values.put("host3", "two.example");
        values.put("user3", "viewer");
        assert !new Options.Target(Plugin.checkedSettings(dir.toFile(), values), 3).valid();
        java.nio.file.Files.writeString(slot, "bound:");
        assert !new Options.Target(Plugin.checkedSettings(dir.toFile(), values), 1).valid();
        assert !new Options.Target(Plugin.checkedSettings(slot.toFile(), values), 1).valid();
        System.out.println("Credential destination changes, slot isolation, restart, reset and corrupt storage PASS");
    }

    public static void main(String[] args) throws Exception {
        endpointChanges();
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
        Snapshot visible = m.frame(now);
        assert visible.header.equals("two.example");
        m.navigate(1);
        assert pending.size() == 1 && m.frame(now) == visible;
        m.navigate(-1);
        m.navigate(-1);
        assert pending.size() == 1 && !opened.get(1).closed;
        pending.remove().run(); // Superseded +1 must neither publish nor defer -1.
        assert m.frame(now) == visible && pending.size() == 1;
        pending.remove().run();
        assert m.frame(now).text.equals(":-1") && opened.size() == 2;
        m.tick(now + 1600);
        assert opened.get(1).closed;
        assert m.frame(now + 2000) == Snapshot.WAITING;
        m.tick(now + 2000);
        m.destroy();
        pending.remove().run();
        assert m.frame(now) == Snapshot.WAITING && opened.get(2).closed;

        AtomicInteger count = new AtomicInteger();
        Monitor errors = new Monitor(pending::add, () -> new Fake() {
            @Override public Snapshot fetch(Options.Target t, String p, int c, Snapshot old) throws Exception {
                if (count.incrementAndGet() == 1) throw new IOException("untrusted detail");
                if (count.get() == 2) return new Snapshot(t.host, "recovered");
                throw new Monitor.Blocked("Check settings");
            }
        });
        errors.configure(settings, new Options(Map.of("pane", "invalid")));
        errors.frame(now);
        errors.tick(now);
        assert pending.isEmpty();
        errors.configure(settings, a);
        errors.tick(now);
        pending.remove().run();
        assert !errors.frame(now).text.contains("untrusted");
        errors.navigate(1); // No bypass of transport backoff.
        errors.tick(now + 100);
        assert pending.isEmpty();
        errors.frame(now + 5000);
        errors.tick(now + 5000);
        pending.remove().run();
        assert errors.frame(now + 5000).text.equals("recovered");
        errors.navigate(1);
        errors.navigate(1); // A blocking failure still applies to the entire source.
        pending.remove().run();
        assert errors.frame(now + 5000).text.equals("Check settings");
        errors.navigate(-1);
        errors.frame(now + 50000);
        errors.tick(now + 50000);
        assert pending.isEmpty() && count.get() == 3;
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
