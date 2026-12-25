import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * ============================================================
 *  DBConnection - كلاس الاتصال بالداتابيز
 * ============================================================
 *
 *  الكلاس ده هو المكان الوحيد في المشروع اللي فيه بيانات الاتصال
 *  (السيرفر + اسم الداتابيز + اليوزر + الباسورد).
 *
 *  ليه كلاس لوحده؟
 *  عشان لو الباسورد أو المنفذ اتغيّر، تعدّل سطر واحد هنا بس،
 *  وكل الشاشات (Login و Orders) بتاخد الاتصال من نفس المكان.
 *
 *  كل شاشة بتفتح اتصال وتقفله بعد ما تخلص، مش بتسيب اتصال مفتوح
 *  طول عمر البرنامج.
 */
public class DBConnection {

    // ============================================================
    //  1) عنوان السيرفر (Connection String)
    // ============================================================
    //  localhost:1433 = نفس الجهاز، والمنفذ الافتراضي للـSQL Server
    //  databaseName=RestaurantDB = اسم الداتابيز بتاعتنا
    //  encrypt=true = الدريفر الجديد بيشفّر الاتصال افتراضياً
    //  trustServerCertificate=true = بنقبل شهادة السيرفر المحلي المؤقتة،
    //      من غير السطر ده الاتصال بيفشل برسالة عن الشهادة (certificate)
    //
    //  لو عندك instance باسم مش الافتراضي (مثلاً SQLEXPRESS) اكتب:
    //      jdbc:sqlserver://localhost\\SQLEXPRESS;databaseName=RestaurantDB;...
    //  ولو المنفذ مختلف عن 1433 غيّر الرقم هنا.
    private static final String URL =
            "jdbc:sqlserver://localhost:1433;"
          + "databaseName=RestaurantDB;"
          + "encrypt=true;trustServerCertificate=true";

    // ============================================================
    //  2) يوزر الداتابيز
    // ============================================================
    //  ده يوزر SQL مخصوص للبرنامج (db_datareader + db_datawriter)،
    //  مش sa ومش يوزر الـWindows.
    private static final String USER = "restaurant_app";

    // ============================================================
    //  3) باسورد الداتابيز
    // ============================================================
    //  الباسورد مش مكتوب في الكود ومش مرفوع على جيت هاب.
    //  البرنامج بيقراه من متغير بيئة اسمه RESTAURANT_DB_PASSWORD:
    //      ويندوز:  set RESTAURANT_DB_PASSWORD=كلمة_السر  ثم run.bat
    //      لينكس :  export RESTAURANT_DB_PASSWORD=كلمة_السر ثم bash run.sh
    //  لو المتغير مش متعرّف، الاتصال هيفشل برسالة تسجيل دخول،
    //  ومفيش أي باسورد متخزن في الملف.
    private static final String PASSWORD = readPassword();

    private static String readPassword() {
        String fromEnv = System.getenv("RESTAURANT_DB_PASSWORD");
        return (fromEnv == null) ? "" : fromEnv;
    }

    /**
     * بترجع Connection جديد للداتابيز.
     * اللي بيناديها مسؤول إنه يقفلها، وأسهل طريقة try-with-resources:
     *
     *     try (Connection con = DBConnection.getConnection()) {
     *         ...
     *     }
     */
    public static Connection getConnection() throws SQLException {
        // الدريفر (mssql-jdbc.jar) بيتحمّل لوحده من Java 6 لو الـjar
        // موجود على الـclasspath، فمش محتاجين Class.forName().
        // لو ظهرت رسالة "No suitable driver found" يبقى الـjar مش موجود
        // على الـclasspath - شوف الـREADME.
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }
}
