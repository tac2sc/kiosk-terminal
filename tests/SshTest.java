// SPDX-License-Identifier: Apache-2.0
package local.kiosktmux;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.apache.sshd.server.SshServer;
import org.apache.sshd.server.command.AbstractCommandSupport;

/** Test-only loopback peer, with ephemeral keys and canned replies, never a shell. */
public class SshTest {
    public static void main(String[] args) throws Exception {
        File dir = Files.createTempDirectory("pins").toFile();
        String password = UUID.randomUUID().toString();
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair original = generator.generateKeyPair();
        AtomicReference<KeyPair> identity = new AtomicReference<>(original);
        AtomicInteger authenticated = new AtomicInteger();
        List<String> commands = new CopyOnWriteArrayList<>();
        CountDownLatch hanging = new CountDownLatch(1);
        try (SshServer sshd = SshServer.setUpDefaultServer()) {
            sshd.setHost("127.0.0.1");
            sshd.setPort(0);
            sshd.setKeyPairProvider(session -> List.of(identity.get()));
            sshd.setPasswordAuthenticator((user, value, session) -> {
                authenticated.incrementAndGet();
                return user.equals("viewer") && value.equals(password);
            });
            sshd.setCommandFactory((channel, command) -> new AbstractCommandSupport(command, null) {
                @Override public void run() {
                    commands.add(command);
                    try {
                        String reply;
                        if (command.equals(Ssh.LIST)) reply = "%1 first\n%2 second\n%3 waiting\n";
                        else if (command.equals(Ssh.CAPTURE + "%1")) reply = "\033[32mready\n";
                        else if (command.equals(Ssh.CAPTURE + "%2")) reply = "second\n";
                        else if (command.equals(Ssh.CAPTURE + "%3")) {
                            hanging.countDown();
                            return;
                        } else {
                            onExit(1);
                            return;
                        }
                        getOutputStream().write(reply.getBytes(StandardCharsets.UTF_8));
                        getOutputStream().flush();
                        onExit(0);
                    } catch (Exception e) { onExit(1); }
                }
            });
            sshd.start();
            Map<String, Object> settings = new HashMap<>(Map.of("host1", "127.0.0.1", "port1", sshd.getPort(),
                "user1", "viewer", "password1", password));
            Options.Target target = new Options.Target(settings, 1);
            Ssh first = new Ssh(dir);
            try {
                Snapshot a = first.fetch(target, "", 0, Snapshot.WAITING);
                assert a.rows.get(0).get(0).fg == Ansi.color(2);
                assert first.fetch(target, "%1", 1, a) == a;
                assert first.fetch(target, "", 1, a).text.equals("second\n");
                assert authenticated.get() == 1 && commands.size() == 6;
                assert commands.get(0).equals("tmux list-panes -a -F '#{pane_id} #{session_name}:#{window_index}.#{pane_index}'");
                assert commands.get(1).equals("tmux capture-pane -p -e -t %1");
            } finally { first.cancel(); }
            File pin = Trust.record(dir, target.endpoint);
            String stored = Files.readString(pin.toPath());
            assert !stored.contains(password);
            Ssh second = new Ssh(dir);
            try {
                second.fetch(target, "%2", 0, Snapshot.WAITING);
            } finally { second.cancel(); }
            assert authenticated.get() == 2;
            identity.set(generator.generateKeyPair());
            blocked(dir, target, "host key rejected");
            assert authenticated.get() == 2 : "changed host received authentication";
            assert Files.readString(pin.toPath()).equals(stored);
            identity.set(original);
            blocked(pin, target, "storage");
            assert authenticated.get() == 2;
            settings.put("password1", UUID.randomUUID().toString());
            blocked(dir, new Options.Target(settings, 1), "authentication");
            Ssh pending = new Ssh(dir);
            try (ExecutorService worker = Executors.newSingleThreadExecutor()) {
                Future<Snapshot> result = worker.submit(() -> pending.fetch(target, "%3", 0, Snapshot.WAITING));
                assert hanging.await(5, TimeUnit.SECONDS);
                pending.cancel();
                try {
                    result.get(2, TimeUnit.SECONDS);
                    throw new AssertionError("late snapshot");
                } catch (ExecutionException expected) { }
            } finally { pending.cancel(); }
        }
        System.out.println("SSH loopback: password, reuse, reconnect, pin rejection before auth, storage, cancellation PASS");
    }

    static void blocked(File dir, Options.Target target, String reason) throws Exception {
        Ssh ssh = new Ssh(dir);
        try {
            ssh.fetch(target, "", 0, Snapshot.WAITING);
            throw new AssertionError(reason);
        } catch (Monitor.Blocked expected) {
            assert expected.getMessage().contains(reason) : expected.getMessage();
        } finally { ssh.cancel(); }
    }
}
