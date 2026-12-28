import java.nio.charset.StandardCharsets;
import java.security.*;

public final class PasswordUtil {

    private PasswordUtil() {

    }

    public static String sha256Hex(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(text.getBytes(StandardCharsets.UTF_8));

            StringBuilder hex = new StringBuilder();
            for (byte b : bytes) {
                hex.append(String.format("%02X", b));
            }
            return hex.toString();

        } catch (NoSuchAlgorithmException ex) {

            throw new IllegalStateException("خوارزمية SHA-256 مش موجودة في نسخة الجافا دي", ex);
        }
    }
}
