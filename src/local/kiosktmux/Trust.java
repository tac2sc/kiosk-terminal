// SPDX-License-Identifier: Apache-2.0
// Modified in v0.2.0: API 24 encoding and exclusive, fail-closed persistence.
package local.kiosktmux;

import android.util.Base64;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

final class Trust {
    private static String digest(byte[] bytes, int flags) throws NoSuchAlgorithmException {
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(bytes);
        return Base64.encodeToString(hash, flags | Base64.NO_WRAP | Base64.NO_PADDING);
    }

    static String fingerprint(byte[] key) throws NoSuchAlgorithmException {
        return "SHA256:" + digest(key, 0);
    }

    static File record(File dir, String endpoint) throws NoSuchAlgorithmException {
        return new File(dir, "ssh-trust-" + digest(endpoint.getBytes(StandardCharsets.UTF_8), Base64.URL_SAFE));
    }

    // Host settings are saved one field at a time. Bind each password-bearing
    // slot to its destination independently of renderer existence and TOFU.
    // Neither the saved endpoint digest nor the cleared marker uses password data.
    static synchronized boolean authorizeSlot(File dir, int slot, Options.Target target) throws Exception {
        if (dir == null || !dir.isDirectory()) throw new IOException("Missing plugin storage");
        File file = new File(dir, "ssh-slot-" + slot);
        boolean empty = target.password.isEmpty();
        if (empty && !file.exists()) return true; // Preserve never-passworded configurations.
        // Bind before the username is complete; fields arrive in separate saves.
        String binding = "bound:" + digest(target.endpoint.getBytes(StandardCharsets.UTF_8), Base64.URL_SAFE);
        if (!file.createNewFile()) {
            if (!file.isFile()) throw new IOException("Invalid slot record");
            if (file.length() > 64) throw new IOException("Oversized slot record");
            byte[] data = new byte[(int) Math.min(64L, file.length())];
            try (DataInputStream in = new DataInputStream(new FileInputStream(file))) {
                in.readFully(data);
                if (in.read() != -1) throw new IOException("Unexpected slot data");
            }
            String saved = new String(data, StandardCharsets.US_ASCII);
            if (saved.equals("cleared")) {
                if (empty) return false;
            } else if (!empty) {
                // A partial write is not a valid authorization.
                return saved.equals(binding);
            }
        }
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write((empty ? "cleared" : binding).getBytes(StandardCharsets.US_ASCII));
            out.getFD().sync();
        }
        return !empty;
    }

    static synchronized boolean check(File dir, String endpoint, byte[] key) throws Exception {
        if (dir == null || !dir.isDirectory() || key == null || key.length == 0) {
            throw new IOException("Invalid trust input");
        }
        File file = record(dir, endpoint);
        byte[] actual = fingerprint(key).getBytes(StandardCharsets.US_ASCII);
        // Exclusive creation never replaces another writer's pin. A partial record
        // after a crash is an error, not permission to accept the next key.
        if (file.createNewFile()) {
            try (FileOutputStream out = new FileOutputStream(file)) {
                out.write(actual);
                out.getFD().sync();
            }
            return true;
        }
        byte[] saved = new byte[actual.length];
        try (DataInputStream in = new DataInputStream(new FileInputStream(file))) {
            in.readFully(saved);
            if (in.read() != -1 || !new String(saved, StandardCharsets.US_ASCII).matches("SHA256:[A-Za-z0-9+/]{43}")) {
                throw new IOException("Invalid trust record");
            }
        }
        return MessageDigest.isEqual(saved, actual);
    }
}
