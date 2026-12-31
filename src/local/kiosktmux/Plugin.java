// SPDX-License-Identifier: Apache-2.0
// Modified in v0.2.0: separate host, render and network lifecycles.
package local.kiosktmux;

import android.graphics.Canvas;
import java.io.File;
import java.util.*;
import java.util.concurrent.*;
import me.jxl.kiosk.plugins.*;

public final class Plugin implements KioskPlugin {
    private final Set<Terminal> cards = new HashSet<>();
    private final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor();
    private final ExecutorService workers = new ThreadPoolExecutor(0, 8, 30, TimeUnit.SECONDS,
        new SynchronousQueue<>());
    private File trustDir;
    private Map<String, Object> settings = Collections.emptyMap();
    private boolean stopped;

    @Override public void start(PluginHost host, Map<String, Object> values) {
        trustDir = new File(host.dataDirectory());
        configure(values);
        host.publishCardRenderer("terminal", (surface, args) -> create(args));
        timer.scheduleWithFixedDelay(this::tick, 0, 200, TimeUnit.MILLISECONDS);
    }

    synchronized Terminal create(Map<String, Object> args) {
        Terminal card = new Terminal(args);
        if (stopped) card.onDestroy();
        else cards.add(card);
        return card;
    }

    private synchronized void tick() {
        for (Terminal card : cards) card.monitor.tick(Monitor.now());
    }

    @Override public void configure(Map<String, Object> values) {
        // The SDK serializes settings callbacks. Do not hold the card lock across disk I/O.
        Map<String, Object> checked = checkedSettings(trustDir, values);
        synchronized (this) {
            if (stopped) return;
            settings = checked;
            for (Terminal card : cards) card.monitor.configure(settings, card.options);
        }
    }

    static Map<String, Object> checkedSettings(File dir, Map<String, Object> values) {
        Map<String, Object> checked = new HashMap<>(values);
        for (int slot = 1; slot <= 4; slot++) {
            String issue = null;
            try {
                if (!Trust.authorizeSlot(dir, slot, new Options.Target(values, slot))) {
                    issue = "Check destination. Clear and save a new slot password.";
                }
            } catch (Exception e) {
                issue = "Cannot verify SSH slot storage";
            }
            checked.put("slotIssue" + slot, issue);
            if (issue != null) checked.remove("password" + slot);
        }
        return checked;
    }

    @Override public void execute(String command, Map<String, Object> args) { }
    @Override public void onEvent(String event, Map<String, Object> payload) { }

    @Override public synchronized void stop() {
        stopped = true;
        timer.shutdownNow();
        for (Terminal card : new ArrayList<>(cards)) card.onDestroy();
        workers.shutdownNow();
        settings = Collections.emptyMap();
    }

    final class Terminal implements CardRenderer {
        final Monitor monitor = new Monitor(workers, () -> new Ssh(trustDir));
        private Map<String, Object> args;
        private Options options;
        private float tx, ty, panX, panY;
        private long touchStart;
        private boolean menu, touching, toggleStatus;
        private String overrideMode;
        private int width, height;
        private volatile boolean dead;
        private volatile Object drawn;

        Terminal(Map<String, Object> a) { update(a); }

        private void update(Map<String, Object> a) {
            args = new HashMap<>(a);
            options = new Options(args);
            monitor.configure(settings, options);
            overrideMode = null;
            panX = panY = 0;
            menu = touching = toggleStatus = false;
            drawn = null;
        }

        @Override public void onArgs(CardSurface s, Map<String, Object> a) {
            synchronized (Plugin.this) {
                if (dead || args.equals(a)) return;
                update(a);
            }
            s.requestFrame();
        }

        @Override public void onResize(CardSurface s, int w, int h) {
            drawn = null; // Even an identically sized surface can be new.
            if (!dead) s.requestFrame();
        }

        @Override public void onDestroy() {
            synchronized (Plugin.this) {
                dead = true;
                monitor.destroy();
                cards.remove(this);
                drawn = null;
            }
        }

        String mode() { return overrideMode == null ? options.scale : overrideMode; }
        boolean status() { return options.status ^ toggleStatus; }

        @Override public void onTouch(CardSurface s, int action, float x, float y) {
            if (dead) return;
            if (action == CardSurface.TOUCH_DOWN) {
                tx = x;
                ty = y;
                touching = true;
                touchStart = Monitor.now();
            } else if (action == CardSurface.TOUCH_CANCEL) {
                touching = false;
            } else if (action == CardSurface.TOUCH_UP && touching) {
                touching = false;
                float w = s.width(), h = s.height();
                if (w <= 0 || h <= 0) return;
                float dx = x - tx, dy = y - ty;
                boolean swipeX = Math.abs(dx) > w * .12f, swipeY = Math.abs(dy) > h * .12f;
                if (menu) {
                    if (y < h / 2) overrideMode = x < w / 3 ? "fit" : x < 2 * w / 3 ? "fill" : "zoom";
                    else toggleStatus = !toggleStatus;
                    menu = false;
                } else if (!swipeX && !swipeY && Monitor.now() - touchStart >= 600) {
                    menu = true;
                } else if (mode().equals("zoom") && (swipeX || swipeY)) {
                    panX = Geometry.clamp(panX - dx / w);
                    panY = Geometry.clamp(panY - dy / h);
                } else if (swipeX || !swipeY) {
                    monitor.navigate(swipeX && dx > 0 ? -1 : 1);
                    s.requestFrame();
                    return; // A new snapshot revision will invalidate the canvas.
                }
                drawn = null;
                s.requestFrame();
            }
        }

        @Override public void onFrame(CardSurface s, long frameTimeNanos) {
            if (dead) return;
            Snapshot snap = monitor.frame(Monitor.now());
            int w = s.width(), h = s.height();
            if (drawn != snap.revision || width != w || height != h) {
                Canvas c = s.lockCanvas();
                if (c != null) {
                    try {
                        Renderer.draw(c, snap, options, mode(), status(), menu, panX, panY);
                        drawn = snap.revision;
                        width = w;
                        height = h;
                    } finally {
                        s.unlockCanvasAndPost(c);
                    }
                }
            }
            // Frame callbacks are also the SDK's visibility signal.
            if (!dead) s.requestFrame();
        }
    }
}
