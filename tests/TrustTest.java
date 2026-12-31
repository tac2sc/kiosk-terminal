package local.kiosktmux;
import java.io.File;
import java.nio.file.Files;
public class TrustTest {public static void main(String[] args)throws Exception {File d=Files.createTempDirectory("trust-test").toFile();byte[] a={1,2},b={3,4};if(!Trust.check(d,"host:22",a)||!Trust.check(d,"host:22",a)||Trust.check(d,"host:22",b)||!Trust.check(d,"host:22",a)||!Trust.check(d,"host:23",b))throw new AssertionError();System.out.println("TOFU: 5/5 PASS");}}
