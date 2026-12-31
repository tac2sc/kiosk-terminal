// SPDX-License-Identifier: Apache-2.0
// Transport split from Plugin.java in v0.2.0. Only two read-only tmux operations.
package local.kiosktmux;

import com.jcraft.jsch.*;
import java.io.*;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Worker-owned, except cancel() which may close the socket from another thread. */
final class Ssh implements Monitor.Connection, SocketFactory {
    static final String LIST = "tmux list-panes -a -F '#{pane_id} #{session_name}:#{window_index}.#{pane_index}'";
    static final String CAPTURE = "tmux capture-pane -p -e -t ";
    private final File dir;
    private final Socket socket = new Socket();
    private Session session;

    Ssh(File dir) { this.dir = dir; }

    @Override public Socket createSocket(String host, int port) throws IOException {
        socket.connect(new InetSocketAddress(host, port), 5000);
        return socket;
    }
    @Override public InputStream getInputStream(Socket s) throws IOException { return s.getInputStream(); }
    @Override public OutputStream getOutputStream(Socket s) throws IOException { return s.getOutputStream(); }

    @Override public void cancel() {
        try { socket.close(); } catch (IOException ignored) { }
    }

    private final class Pins implements HostKeyRepository {
        final String endpoint;
        boolean storageError;
        Pins(String endpoint) { this.endpoint = endpoint; }

        @Override public int check(String ignored, byte[] key) {
            if (socket.isClosed()) return CHANGED;
            try {
                return Trust.check(dir, endpoint, key) ? OK : CHANGED;
            } catch (Exception e) {
                storageError = true;
                return CHANGED;
            }
        }
        @Override public void add(HostKey k, UserInfo u) { }
        @Override public void remove(String h, String t) { }
        @Override public void remove(String h, String t, byte[] k) { }
        @Override public String getKnownHostsRepositoryID() { return "TOFU"; }
        @Override public HostKey[] getHostKey() { return new HostKey[0]; }
        @Override public HostKey[] getHostKey(String h, String t) { return getHostKey(); }
    }

    private void connect(Options.Target target) throws Exception {
        JSch jsch = new JSch();
        Pins pins = new Pins(target.endpoint);
        jsch.setHostKeyRepository(pins);
        session = jsch.getSession(target.user, target.host, target.port);
        session.setSocketFactory(this);
        session.setConfig("StrictHostKeyChecking", "yes");
        // Always verify the negotiated raw key with our endpoint repository.
        session.setConfig("server_host_key", "ssh-ed25519,ecdsa-sha2-nistp256,ecdsa-sha2-nistp384,"
            + "ecdsa-sha2-nistp521,rsa-sha2-512,rsa-sha2-256");
        session.setConfig("PreferredAuthentications", "password,keyboard-interactive");
        session.setConfig("MaxAuthTries", "1");
        session.setTimeout(5000);
        byte[] password = target.password.getBytes(StandardCharsets.UTF_8);
        try {
            session.setPassword(password);
        } finally {
            Arrays.fill(password, (byte) 0);
        }
        try {
            session.connect(5000);
        } catch (JSchHostKeyException e) {
            throw new Monitor.Blocked(pins.storageError ? "Trust storage unavailable or corrupt"
                : "SSH host key rejected. Verify independently.");
        } catch (JSchException e) {
            // This pinned JSch reports exhausted authentication as a plain JSchException.
            if (authenticationFailure(e)) {
                throw new Monitor.Blocked("SSH authentication failed. Check settings.");
            }
            throw e;
        }
    }

    static boolean authenticationFailure(JSchException e) {
        if (e instanceof JSchSessionDisconnectException) {
            // RFC 4253 section 11.1: cancelled, no methods left, illegal user.
            int reason = ((JSchSessionDisconnectException) e).getReasonCode();
            return reason == 13 || reason == 14 || reason == 15;
        }
        return e.getClass() == JSchException.class && String.valueOf(e.getMessage()).startsWith("Auth ");
    }

    static boolean validPane(String id) { return id.matches("%[0-9]{1,10}"); }

    static String select(String list, String fixed, int cycle) throws IOException {
        List<String> lines = new ArrayList<>();
        for (String line : list.split("\n")) {
            int end = line.indexOf(' ');
            if (end < 0 || !validPane(line.substring(0, end))) continue;
            if (!fixed.isEmpty() && !line.substring(0, end).equals(fixed)) continue;
            lines.add(line);
        }
        if (lines.isEmpty()) throw new IOException("Pane unavailable");
        return lines.get(Math.floorMod(cycle, lines.size()));
    }

    @Override public Snapshot fetch(Options.Target target, String fixed, int cycle, Snapshot previous) throws Exception {
        try {
            if (session == null) connect(target);
            String label = select(run(LIST, 65536), fixed, cycle);
            String pane = label.substring(0, label.indexOf(' '));
            if (!validPane(pane)) throw new IOException("Invalid pane");
            String text = run(CAPTURE + pane, 524288);
            String header = target.host + " | " + label.substring(0, Math.min(label.length(), 96))
                .replaceAll("[\\p{Cc}\\p{Cf}]", "");
            if (previous.header.equals(header) && previous.text.equals(text)) return previous;
            return new Snapshot(header, text);
        } catch (Exception | LinkageError e) {
            cancel();
            if (session != null) session.disconnect();
            throw e;
        }
    }

    private String run(String command, int limit) throws Exception {
        ChannelExec channel = (ChannelExec) session.openChannel("exec");
        try {
            channel.setCommand(command);
            channel.setInputStream(null);
            InputStream in = channel.getInputStream();
            channel.connect(4000);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            long start = System.nanoTime();
            while (!socket.isClosed() && System.nanoTime() - start < 5_000_000_000L) {
                if (in.available() > 0) {
                    int n = in.read(buffer);
                    if (n < 0) throw new EOFException();
                    if (bytes.size() + n > limit) throw new Ansi.Limit();
                    bytes.write(buffer, 0, n);
                } else if (channel.isClosed() && in.available() == 0) {
                    if (channel.getExitStatus() != 0) throw new IOException("tmux command failed");
                    return new String(bytes.toByteArray(), StandardCharsets.UTF_8);
                } else Thread.sleep(15);
            }
            throw new IOException("Command timed out");
        } finally {
            channel.disconnect();
        }
    }
}
