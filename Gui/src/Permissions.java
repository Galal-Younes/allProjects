public final class Permissions {

    public static final String ROLE_MANAGER = "Admin";

    public static final String ROLE_WAITER = "Waiter";

    private Permissions() {
    }

    public static boolean isManager(String role) {
        if (role == null) {
            return false;
        }
        String clean = role.trim();
        return ROLE_MANAGER.equalsIgnoreCase(clean) || "Manager".equalsIgnoreCase(clean);
    }

    public static String roleArabic(String role) {
        return isManager(role) ? "مدير" : "ويتر";
    }

    public static String screenDeniedMessage(String role, String screenName) {
        return "مش مسموح بفتح شاشة " + screenName + " من صلاحيات المدير بس.\n"
                + "إنت داخل بدور «" + roleArabic(role) + "»، والدور ده مش من حقه يشوف الشاشة دي.\n"
                + "لو محتاج الشاشة دي، اطلب من المدير يعمل لك حساب بدور Admin.";
    }

    public static String managerOnlyMessage(String role, String action) {
        return "مش مسموح: " + action + " من صلاحيات المدير بس.\n"
                + "إنت داخل بدور «" + roleArabic(role) + "»، والدور ده مش من حقه "
                + "يضيف موظفين ولا يحذفهم.\n"
                + "لو محتاج الصلاحية دي، اطلب من المدير يعمل لك حساب بدور Admin.";
    }
}
