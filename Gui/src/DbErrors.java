import java.sql.SQLException;

/**
 * ============================================================
 *  DbErrors - ترجمة أخطاء الداتابيز لرسائل عربي مفهومة
 * ============================================================
 *
 *  المستخدم مش المفروض يشوف stack trace ولا رسالة إنجليزي زي
 *  "Violation of UNIQUE KEY constraint 'UQ_Employee_Username'".
 *
 *  الكلاس ده بياخد الـSQLException ويرجّع جملة عربي بتقول:
 *  إيه اللي حصل، وإيه اللي المفروض يتعمل.
 *
 *  بنقرا كود الخطأ (ErrorCode) اللي SQL Server بيرجّعه:
 *    2627 / 2601 = تكرار في قيمة لازم تكون فريدة
 *    547         = مفتاح أجنبي أو CHECK constraint اترفض
 *    18456       = يوزر أو باسورد الداتابيز غلط
 *    4060        = الداتابيز مش موجودة أو مش مسموح الدخول عليها
 *    515         = عمود إجباري جاله NULL
 *    8152 / 2628 = النص أطول من طول العمود
 *    208         = جدول أو view مش موجود
 *    1205        = deadlock (حاول تاني)
 */
public final class DbErrors {

    private DbErrors() {
    }

    /** بترجع رسالة عربي مناسبة لأي SQLException. */
    public static String toArabic(SQLException ex) {
        String message = ex.getMessage() == null ? "" : ex.getMessage();
        int code = ex.getErrorCode();

        switch (code) {
            case 2601:
            case 2627:
                return "القيمة دي مسجلة قبل كده ومش مسموح تتكرر.\n"
                     + "لو بتضيف موظف: اسم المستخدم موجود بالفعل.\n"
                     + "لو بتفتح أوردر: الطرابيزة عليها أوردر مفتوح بالفعل.";

            case 547:
                return "العملية اترفضت لأن في بيانات مرتبطة ببعضها.\n"
                     + "مثال: مش مسموح تحذف صنف أو تصنيف مستخدم في أوردر، "
                     + "أو تحفظ أوردر من غير طاولة وهو صالة.";

            case 18456:
                return "السيرفر رفض اسم المستخدم أو الباسورد بتاع الداتابيز.\n"
                     + "راجع USER و PASSWORD في كلاس DBConnection.";

            case 4060:
                return "مش قادر أفتح الداتابيز RestaurantDB.\n"
                     + "اتأكد إنها موجودة، وإن يوزر restaurant_app مسموح له يدخل عليها.";

            case 515:
                return "في عمود إجباري في الداتابيز جاله قيمة فاضية (NULL).\n"
                     + "اتأكد إن كل الخانات المطلوبة في الشاشة متعبّية.";

            case 8152:
            case 2628:
                return "النص اللي كتبته أطول من المسموح في العمود.\n"
                     + "قصّر الاسم أو الملاحظات وجرب تاني.";

            case 208:
                return "جدول أو view مش موجود في الداتابيز.\n"
                     + "اتأكد إنك شغّلت سكريبت RestaurantDB-SQLServer.sql كامل.";

            case 1205:
                return "في عمليتين على الداتابيز في نفس اللحظة، والسيرفر لغى واحدة.\n"
                     + "اضغط تحديث وجرب تاني.";

            default:
                break;
        }

        // أخطاء الاتصال بتيجي من الدرايفر من غير كود، فنعرفها من نص الرسالة
        String lower = message.toLowerCase();
        if (lower.contains("no suitable driver")) {
            return "درايفر mssql-jdbc مش موجود على الـclasspath.\n"
                 + "اتأكد إن lib/mssql-jdbc-13.6.3.jre11.jar مضاف للمشروع (شوف README).";
        }
        if (lower.contains("tcp/ip connection")
                || lower.contains("connection refused")
                || lower.contains("connect timed out")
                || lower.contains("connection reset")
                || lower.contains("the connection is closed")) {
            return "مش قادر أوصل لسيرفر SQL Server.\n"
                 + "اتأكد إن: السيرفر شغال، و TCP/IP مفعّل، والمنفذ 1433 صح، "
                 + "والاسم localhost:1433 مظبوط في DBConnection.";
        }

        // أي خطأ تاني: نعرض الكود والرسالة الأصلية (بس مش stack trace)
        return "حصل خطأ في الداتابيز (كود " + code + "):\n" + message;
    }
}
