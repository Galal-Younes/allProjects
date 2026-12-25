/**
 * ============================================================
 *  Permissions - صلاحيات الموظف
 * ============================================================
 *
 *  الكلاس ده هو المكان الوحيد اللي بيعرف مين "مدير" ومين "ويتر".
 *
 *  الدور (Role) بيتقرا من جدول dbo.Employee وقت تسجيل الدخول،
 *  وبيتبعت لشاشة الدخول → MainFrame → كل الشاشات التانية.
 *  يعني الشاشة مش بتسأل المستخدم "إنت مدير؟" — الدور جاي من الداتابيز.
 *
 *  القاعدة الوحيدة دلوقتي:
 *      إضافة موظف وحذف موظف = للمدير بس (Role = 'Admin').
 *
 *  ليه الكلاس ده لوحده؟
 *  عشان لو بكره زوّدنا صلاحية تانية (مثلاً "مين يقفل الوردية")،
 *  تتحط هنا في سطر واحد، وكل الشاشات تستخدم نفس المنطق — مفيش
 *  نسخة تانية من الشرط تتنسى وتفضل مفتوحة بالغلط.
 */
public final class Permissions {

    /** دور المدير زي ما هو مكتوب في Employees.Role. */
    public static final String ROLE_MANAGER = "Admin";

    /** دور الويتر (باقي الموظفين). */
    public static final String ROLE_WAITER = "Waiter";

    private Permissions() {
    }

    /**
     * هل الدور ده مدير؟
     * بنشيل المسافات وبنتجاهل حالة الحروف، فـ"Admin" و"admin" و" ADMIN "
     * كلهم مدير. وبنقبل "Manager" كمان لو حد كتبها بالاسم ده في الداتابيز.
     */
    public static boolean isManager(String role) {
        if (role == null) {
            return false;
        }
        String clean = role.trim();
        return ROLE_MANAGER.equalsIgnoreCase(clean) || "Manager".equalsIgnoreCase(clean);
    }

    /** اسم الدور بالعربي للعرض في الشاشة. */
    public static String roleArabic(String role) {
        return isManager(role) ? "مدير" : "ويتر";
    }

    /**
     * رسالة الرفض اللي بتطلع لو حد نادى عملية من صلاحيات المدير وهو مش مدير.
     * بتقول إيه اللي حصل، وإيه دور اللي قدامها، وإيه اللي يعمله.
     */
    public static String managerOnlyMessage(String role, String action) {
        return "مش مسموح: " + action + " من صلاحيات المدير بس.\n"
             + "إنت داخل بدور «" + roleArabic(role) + "»، والدور ده مش من حقه "
             + "يضيف موظفين ولا يحذفهم.\n"
             + "لو محتاج الصلاحية دي، اطلب من المدير يعمل لك حساب بدور Admin.";
    }
}
