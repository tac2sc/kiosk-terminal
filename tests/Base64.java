// JVM adapter only. Android supplies this API; never included in DEX.
package android.util;

public final class Base64 {
    public static final int NO_PADDING = 1, NO_WRAP = 2, URL_SAFE = 8;
    public static String encodeToString(byte[] data, int flags) {
        if ((flags & 3) != 3) throw new AssertionError();
        return ((flags & URL_SAFE) != 0 ? java.util.Base64.getUrlEncoder()
            : java.util.Base64.getEncoder()).withoutPadding().encodeToString(data);
    }
}
