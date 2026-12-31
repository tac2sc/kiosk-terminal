// SPDX-License-Identifier: Apache-2.0
package local.kiosktmux;

import java.util.Map;
import java.util.concurrent.*;
import java.util.function.Supplier;

/** One per renderer. A connection object is also the publication token for its source.
 * Only the worker calls fetch; no DNS, authentication or channel waits under this lock. */
final class Monitor {
    interface Connection {
        Snapshot fetch(Options.Target target, String fixed, int cycle, Snapshot previous) throws Exception;
        void cancel();
    }
    static final class Blocked extends Exception {
        Blocked(String safeMessage) { super(safeMessage); }
    }

    private final Executor workers;
    private final Supplier<Connection> factory;
    private Options options;
    private Options.Target target;
    private Connection connection;
    private Snapshot current = Snapshot.WAITING;
    private boolean dead, active, busy, blocked;
    private int cycle, failures;
    private long lastFrame, started, next;

    Monitor(Executor workers, Supplier<Connection> factory) {
        this.workers = workers;
        this.factory = factory;
    }

    synchronized void configure(Map<String, Object> settings, Options value) {
        if (dead) return;
        Options.Target t = new Options.Target(settings, value.server);
        boolean serverChange = options == null || options.server != value.server
            || !t.slotIssue.equals(target.slotIssue) || t.port != target.port || !t.host.equals(target.host)
            || !t.user.equals(target.user) || !t.password.equals(target.password);
        boolean paneChange = options == null || !options.pane.equals(value.pane);
        target = t;
        options = value;
        if (serverChange || paneChange) {
            cycle = 0;
            blocked = false;
            reset();
        }
    }

    synchronized void navigate(int step) {
        if (!dead && !blocked && options.pane.isEmpty()) {
            cycle += step;
            // Same source: keep its session and last frame. Don't bypass reconnect backoff.
            if (connection != null) {
                next = now();
                tick(next);
            }
        }
    }

    private void reset() {
        drop();
        failures = 0;
        next = now();
        current = Snapshot.WAITING;
    }

    private void drop() {
        if (connection != null) connection.cancel();
        connection = null;
    }

    synchronized void destroy() {
        dead = true;
        reset();
        target = null;
    }

    static long now() { return System.nanoTime() / 1_000_000L; }

    synchronized Snapshot frame(long time) {
        if (!dead) {
            lastFrame = time;
            active = true;
        }
        return current;
    }

    synchronized void tick(long time) {
        if (dead || !active) return;
        if (time - lastFrame > 1500) {
            active = false;
            if (!blocked) reset();
            return;
        }
        if (busy) {
            if (connection != null && time - started >= 20000) retry("SSH timed out");
            return;
        }
        if (blocked || time < next) return;
        if (!target.slotIssue.isEmpty()) {
            block(target.slotIssue);
            return;
        }
        if (options.server < 1 || options.server > 4 || !target.valid()) {
            block("Check SSH server, port and user in plugin settings");
            return;
        }
        if (!options.pane.isEmpty() && !Ssh.validPane(options.pane)) {
            block("Pane must be % followed by digits");
            return;
        }
        if (connection == null) connection = factory.get();
        Connection token = connection;
        Options.Target source = target;
        String pane = options.pane;
        int index = cycle;
        Snapshot previous = current;
        busy = true;
        started = time;
        try {
            workers.execute(() -> poll(token, source, pane, index, previous));
        } catch (RejectedExecutionException full) {
            busy = false; // Bounded pool saturated. Try again on the next tick.
        }
    }

    private void poll(Connection token, Options.Target source, String pane, int index, Snapshot previous) {
        Snapshot result = null;
        String stop = null;
        String transientError = "SSH or tmux unavailable. Retrying.";
        try {
            result = token.fetch(source, pane, index, previous);
        } catch (Blocked e) {
            stop = e.getMessage();
        } catch (LinkageError e) {
            stop = "SSH runtime incompatible";
        } catch (Ansi.Limit e) {
            transientError = "Pane exceeds display limits";
        } catch (Exception ignored) {
            // Transport exceptions may contain server text or credentials.
        } finally {
            synchronized (this) {
                busy = false;
                if (connection == token && !dead) {
                    if (stop != null) block(stop);
                    else if (result == null) retry(transientError);
                    else if (index != cycle) tick(now()); // Fetch the latest selection, never publish the old one.
                    else {
                        current = result;
                        failures = 0;
                        next = now() + options.interval;
                    }
                }
            }
        }
    }

    private void block(String message) {
        drop();
        blocked = true;
        current = new Snapshot("Disconnected", message);
    }

    private void retry(String message) {
        drop();
        current = new Snapshot("Disconnected", message);
        failures = Math.min(5, failures + 1);
        next = now() + (2000L << (failures - 1)) + ThreadLocalRandom.current().nextInt(500);
    }
}
