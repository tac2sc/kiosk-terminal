// Modified for v0.2.0: exercise legacy records, corrupt storage and concurrent writers.
package local.kiosktmux;

import java.io.*;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.concurrent.*;

public class TrustTest {
    public static void main(String[] args) throws Exception {
        File d = Files.createTempDirectory("trust-test").toFile();
        byte[] a = {1, 2}, b = {3, 4};
        assert Trust.check(d, "host:22", a) && Trust.check(d, "host:22", a);
        assert !Trust.check(d, "host:22", b) && Trust.check(d, "host:22", a);
        assert Trust.check(d, "host:23", b);
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        String name = Base64.getUrlEncoder().withoutPadding().encodeToString(sha.digest("host:22".getBytes("UTF-8")));
        File old = new File(d, "ssh-trust-" + name);
        assert Files.readString(old.toPath()).equals("SHA256:" + Base64.getEncoder().withoutPadding().encodeToString(sha.digest(a)));
        for (String invalid : new String[]{"", "?".repeat(50), "A".repeat(500)}) {
            Files.writeString(old.toPath(), invalid);
            try {
                Trust.check(d, "host:22", a);
                throw new AssertionError();
            } catch (IOException expected) { }
            assert Files.readString(old.toPath()).equals(invalid);
        }
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            var f = pool.submit(() -> Trust.check(d, "race:22", a));
            var g = pool.submit(() -> Trust.check(d, "race:22", b));
            assert f.get() != g.get();
            assert Trust.check(d, "race:22", f.get() ? a : b);
        }
        System.out.println("TOFU: pin, mismatch, port, legacy bytes, corrupt records, concurrency PASS");
    }
}
