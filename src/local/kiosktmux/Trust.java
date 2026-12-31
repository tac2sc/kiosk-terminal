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
