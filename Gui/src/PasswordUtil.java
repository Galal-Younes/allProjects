import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * ============================================================
 *  PasswordUtil - تحويل الباسورد لـhash
 * ============================================================
 *
 *  الباسورد في جدول Employee مش مخزّن كنص، مخزّن SHA-256 في العمود
 *  Password_hash كنص Hex (64 حرف).
 *
 *  الكلاس ده هو المكان الوحيد اللي بيحسب الهاش، وبيستخدمه:
 *    - LoginFrame      : يحوّل الباسورد المكتوب ويقارنه بالمخزّن
 *    - EmployeesPanel  : يحوّل باسورد الموظف الجديد قبل ما يخزنه
 *
 *  لو الحسابين حسبوا الهاش بطريقتين مختلفتين، الدخول هيبقى مستحيل،
 *  فوجود الطريقة في كلاس واحد بيمنع المشكلة دي من أصلها.
 */
public final class PasswordUtil {

    private PasswordUtil() {
        // كلاس أدوات: مش بيتعمل منه object
    }

    /**
     * بترجع SHA-256 للنص كنص Hex بحروف كبيرة (64 حرف).
     * نفس نتيجة HASHBYTES('SHA2_256', ...) في SQL Server
     * للباسوردات الإنجليزية/الأرقام.
     */
    public static String sha256Hex(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(text.getBytes(StandardCharsets.UTF_8));

            StringBuilder hex = new StringBuilder();
            for (byte b : bytes) {
                hex.append(String.format("%02X", b));   // كل بايت = حرفين Hex
            }
            return hex.toString();

        } catch (NoSuchAlgorithmException ex) {
            // مش المفروض تحصل: SHA-256 جزء من Java نفسها
            throw new IllegalStateException("خوارزمية SHA-256 مش موجودة في نسخة الجافا دي", ex);
        }
    }
}
