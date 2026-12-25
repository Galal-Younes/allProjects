/**
 * ============================================================
 *  CategoryOption - عنصر في قايمة التصنيفات
 * ============================================================
 *
 *  الـJComboBox بيعرض اللي بيرجّعه toString() بتاع العنصر.
 *  لو حطينا Object[] مباشرة، الجافا هتطبع حاجة زي [Ljava.lang.Object;@1a2b3c
 *  (عنوان المصفوفة في الذاكرة) — وده مش مفيد للمستخدم.
 *
 *  فبنستخدم الكلاس البسيط ده: بيحمل الكود والاسم، و toString() بترجّع الاسم بس.
 *  بيستخدمه شاشة المنيو وشاشة الأوردر.
 */
public class CategoryOption {

    private final int id;
    private final String name;

    public CategoryOption(int id, String name) {
        this.id = id;
        this.name = name;
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    @Override
    public String toString() {
        return name;   // ده اللي بيظهر في القايمة
    }
}
