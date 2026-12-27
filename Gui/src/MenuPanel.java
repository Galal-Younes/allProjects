import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Types;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * ============================================================
 *  MenuPanel - شاشة المنيو
 * ============================================================
 *
 *  الشاشة مقسومة نصين:
 *     شمال: التصنيفات (dbo.Category)
 *     يمين: أصناف التصنيف المختار (dbo.MenuItem)
 *
 *  اللي بتعمله:
 *    - تضيف تصنيف جديد
 *    - تضيف صنف جديد (اسم + سعر + تصنيف + متاح ولا لأ)
 *    - تعدّل صنف موجود
 *    - توقف صنف / ترجّعه متاح تاني (بدل ما تحذفه)
 *    - تحدد الإضافات المسموحة للصنف (dbo.MenuItemAddition)
 *
 *  ليه "إيقاف" مش "حذف"؟
 *  لأن الأوردرات القديمة بتشاور على الصنف (OrderItem.MenuItem_id)،
 *  فحذفه كان هيبوّظ تاريخ المبيعات. عمود Is_available بيخلي الصنف
 *  يختفي من شاشة الأوردر ويبقى موجود في التقارير.
 *
 *  الاستعلامات:
 *    1) التصنيفات:  SELECT Category_id, Name FROM dbo.Category
 *    2) الأصناف:    SELECT ... FROM dbo.MenuItem JOIN dbo.Category
 *    3) تصنيف جديد: INSERT INTO dbo.Category (Name) VALUES (?)
 *    4) صنف جديد:   INSERT INTO dbo.MenuItem (Name, MenuItem_price, Category_id, Is_available)
 *    5) تعديل:      UPDATE dbo.MenuItem SET ... WHERE MenuItem_id = ?
 *    6) إيقاف/تشغيل: UPDATE dbo.MenuItem SET Is_available = ? WHERE MenuItem_id = ?
 *    7) الإضافات:   SELECT/INSERT/DELETE على dbo.MenuItemAddition
 */
public class MenuPanel extends JPanel implements RefreshablePanel {

    private static final String SQL_CATEGORIES =
            "SELECT Category_id, Name FROM dbo.Category ORDER BY Name";

    /** كل الأصناف مع اسم التصنيف. الفلتر بالتصنيف بيتم في الجافا عشان
     القايمة صغيرة، ولو كبرت نضيف WHERE Category_id = ? بدل كده. */
    private static final String SQL_ITEMS =
            "SELECT mi.MenuItem_id, mi.Name, mi.MenuItem_price, mi.Is_available, "
                    + "       mi.Category_id, c.Name AS Category_name "
                    + "FROM dbo.MenuItem AS mi "
                    + "JOIN dbo.Category AS c ON c.Category_id = mi.Category_id "
                    + "ORDER BY c.Name, mi.Name";

    private final MainFrame main;

    private final DefaultTableModel categoryModel = new DefaultTableModel(
            new String[]{"كود", "التصنيف"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };

    private final DefaultTableModel itemModel = new DefaultTableModel(
            new String[]{"كود", "الصنف", "السعر", "التصنيف", "الحالة"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };

    private final JTable categoryTable = new JTable(categoryModel);
    private final JTable itemTable = new JTable(itemModel);

    private final JLabel statusLabel = new JLabel(" ");
    private final JButton refreshButton = Ui.ghost("تحديث");
    private final JButton addCategoryButton = Ui.secondary("تصنيف جديد");
    private final JButton addItemButton = Ui.primary("صنف جديد");
    private final JButton editItemButton = Ui.secondary("تعديل الصنف");
    private final JButton toggleItemButton = Ui.secondary("إيقاف / تشغيل الصنف");
    private final JButton additionsButton = Ui.secondary("إضافات الصنف");

    /** كل الأصناف اللي جاية من الداتابيز (بنفلتر منها في الجافا). */
    private final List<ItemRow> allItems = new ArrayList<>();

    /** التصنيف المختار، أو -1 يعني "كل التصنيفات". */
    private int selectedCategoryId = -1;

    public MenuPanel(MainFrame main) {
        this.main = main;
        setLayout(new BorderLayout(0, 12));
        setBorder(BorderFactory.createEmptyBorder(18, 20, 12, 20));

        // ---------- جدول التصنيفات ----------
        Ui.prepare(categoryTable);
        categoryTable.getColumnModel().getColumn(0).setPreferredWidth(50);
        categoryTable.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        categoryTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                selectedCategoryId = selectedCategoryId();
                fillItemTable();
            }
        });

        // ---------- جدول الأصناف ----------
        Ui.prepare(itemTable);
        itemTable.getColumnModel().getColumn(0).setPreferredWidth(50);
        itemTable.getColumnModel().getColumn(1).setPreferredWidth(200);
        itemTable.getColumnModel().getColumn(2).setPreferredWidth(90);
        itemTable.getColumnModel().getColumn(3).setPreferredWidth(120);
        itemTable.getColumnModel().getColumn(4).setPreferredWidth(90);
        java.util.Map<String, Color[]> availability = new java.util.HashMap<>();
        availability.put("متاح", new Color[]{Ui.GREEN_BG, Ui.GREEN_TEXT});
        availability.put("متوقف", new Color[]{Ui.SAND, Ui.ESPRESSO_2});
        Ui.statusColumn(itemTable, 4, availability);

        JPanel left = new JPanel(new BorderLayout(0, 6));
        left.setOpaque(false);
        left.add(Ui.sectionLabel("التصنيفات"), BorderLayout.NORTH);
        left.add(Ui.tableCard(new JScrollPane(categoryTable)), BorderLayout.CENTER);
        left.setPreferredSize(new java.awt.Dimension(250, 400));

        JPanel right = new JPanel(new BorderLayout(0, 6));
        right.setOpaque(false);
        right.add(Ui.sectionLabel("أصناف التصنيف المختار"), BorderLayout.NORTH);
        right.add(Ui.tableCard(new JScrollPane(itemTable)), BorderLayout.CENTER);

        // في الواجهة العربية البداية على اليمين: التصنيفات يمين والأصناف شمال
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, right, left);
        split.setResizeWeight(0.78);
        split.setBorder(BorderFactory.createEmptyBorder());
        split.setOpaque(false);
        split.setDividerSize(12);
        split.setBackground(Ui.CREAM);

        // ---------- الأزرار ----------
        JPanel bar = Ui.framed(new BorderLayout(0, 6));
        bar.add(Ui.toolbar(addItemButton, editItemButton, toggleItemButton, additionsButton,
                        Ui.separator(), addCategoryButton, Ui.separator(), refreshButton),
                BorderLayout.EAST);

        JLabel hint = new JLabel("الصنف المتوقف بيختفي من شاشة الأوردر، بس بيفضل في التقارير والأوردرات القديمة.");
        hint.setFont(Ui.FONT_SMALL);
        hint.setForeground(Ui.MUTED);
        bar.add(hint, BorderLayout.SOUTH);

        Ui.statusLine(statusLabel);

        JPanel top = new JPanel(new BorderLayout(0, 10));
        top.setOpaque(false);
        top.add(Ui.screenHeader("المنيو",
                        "التصنيفات على اليمين، وأصناف التصنيف المختار على الشمال. تقدر تضيف وتعدّل وتوقف أي صنف."),
                BorderLayout.CENTER);
        top.add(bar, BorderLayout.SOUTH);

        add(top, BorderLayout.NORTH);
        add(split, BorderLayout.CENTER);
        add(statusLabel, BorderLayout.SOUTH);

        refreshButton.addActionListener(e -> refreshData());
        addCategoryButton.addActionListener(e -> addCategory());
        addItemButton.addActionListener(e -> itemDialog(null));
        editItemButton.addActionListener(e -> {
            ItemRow row = selectedItem();
            if (row == null) {
                Ui.error(this, "اختار صنف من الجدول الأول.");
                return;
            }
            itemDialog(row);
        });
        toggleItemButton.addActionListener(e -> toggleAvailability());
        additionsButton.addActionListener(e -> manageAdditions());

        Ui.rtl(this);   // واجهة عربية: من اليمين للشمال
    }

    // ============================================================
    //  تحميل البيانات
    // ============================================================

    @Override
    public void refreshData() {
        setButtonsEnabled(false);
        Ui.setStatus(statusLabel, "بيتم تحميل المنيو...", true);

        new SwingWorker<Object[], Void>() {

            @Override
            protected Object[] doInBackground() throws Exception {
                List<Object[]> categories = new ArrayList<>();
                List<ItemRow> items = new ArrayList<>();

                try (Connection con = DBConnection.getConnection()) {

                    try (PreparedStatement ps = con.prepareStatement(SQL_CATEGORIES);
                         ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            categories.add(new Object[]{
                                    rs.getInt("Category_id"),
                                    rs.getString("Name")
                            });
                        }
                    }

                    try (PreparedStatement ps = con.prepareStatement(SQL_ITEMS);
                         ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            items.add(new ItemRow(
                                    rs.getInt("MenuItem_id"),
                                    rs.getString("Name"),
                                    rs.getBigDecimal("MenuItem_price"),
                                    rs.getInt("Category_id"),
                                    rs.getString("Category_name"),
                                    rs.getBoolean("Is_available")));
                        }
                    }
                }
                return new Object[]{categories, items};
            }

            @Override
            @SuppressWarnings("unchecked")
            protected void done() {
                setButtonsEnabled(true);
                try {
                    Object[] result = get();
                    List<Object[]> categories = (List<Object[]>) result[0];
                    allItems.clear();
                    allItems.addAll((List<ItemRow>) result[1]);

                    // نحافظ على التصنيف المختار لو لسه موجود
                    int keepId = selectedCategoryId;

                    categoryModel.setRowCount(0);
                    categoryModel.addRow(new Object[]{-1, "كل التصنيفات"});
                    for (Object[] row : categories) {
                        categoryModel.addRow(new Object[]{row[0], row[1]});
                    }

                    // نرجّع الاختيار زي ما كان
                    selectedCategoryId = keepId;
                    selectCategoryRow(keepId);

                    fillItemTable();
                    Ui.setStatus(statusLabel, "عدد الأصناف: " + allItems.size()
                            + "   —   عدد التصنيفات: " + categories.size(), true);

                } catch (Exception ex) {
                    Ui.setStatus(statusLabel, "مش قادر أحمّل المنيو", false);
                    Ui.error(MenuPanel.this, errorText(ex));
                }
            }
        }.execute();
    }

    /** بتملا جدول الأصناف حسب التصنيف المختار (كل ده في الذاكرة، مفيش استعلام). */
    private void fillItemTable() {
        itemModel.setRowCount(0);
        for (ItemRow item : allItems) {
            if (selectedCategoryId != -1 && item.categoryId != selectedCategoryId) {
                continue;
            }
            itemModel.addRow(new Object[]{
                    item.menuItemId,
                    item.name,
                    Ui.money(item.price),
                    item.categoryName,
                    item.available ? "متاح" : "متوقف"
            });
        }
    }

    private void selectCategoryRow(int categoryId) {
        // بنختار صف الموديل الأول، وبعدين نحوله لرقم صف في الجدول:
        // لو المستخدم رتّب عمود التصنيف، رقم الموديل مش هو رقم اللي بيتحط عليه الاختيار.
        int modelRow = -1;
        for (int i = 0; i < categoryModel.getRowCount(); i++) {
            int id = (Integer) categoryModel.getValueAt(i, 0);
            if (id == categoryId) {
                modelRow = i;
                break;
            }
        }
        if (modelRow < 0 && categoryModel.getRowCount() > 0) {
            modelRow = 0;   // "كل التصنيفات"
        }
        if (modelRow < 0) {
            return;
        }
        int viewRow = categoryTable.convertRowIndexToView(modelRow);
        if (viewRow >= 0) {
            categoryTable.setRowSelectionInterval(viewRow, viewRow);
        }
    }

    // ============================================================
    //  إضافة تصنيف
    // ============================================================

    private void addCategory() {
        String name = JOptionPane.showInputDialog(this, "اسم التصنيف الجديد:", "تصنيف جديد",
                JOptionPane.PLAIN_MESSAGE);
        if (name == null) {
            return;   // لغى
        }
        name = name.trim();
        if (name.isEmpty()) {
            Ui.error(this, "اسم التصنيف مش ممكن يكون فاضي.");
            return;
        }
        final String categoryName = name;

        runWrite("INSERT INTO dbo.Category (Name) VALUES (?)",
                ps -> ps.setString(1, categoryName),
                "تمت إضافة التصنيف: " + categoryName);
    }

    // ============================================================
    //  إضافة / تعديل صنف
    // ============================================================

    /** null = إضافة صنف جديد، غير كده = تعديل الصنف ده. */
    private void itemDialog(ItemRow existing) {
        if (categoryModel.getRowCount() <= 1) {
            Ui.error(this, "لازم يكون عندك تصنيف واحد على الأقل.\nاضغط \"تصنيف جديد\" الأول.");
            return;
        }

        JTextField nameField = new JTextField(existing == null ? "" : existing.name, 18);
        JTextField priceField = new JTextField(
                existing == null ? "" : existing.price.toPlainString(), 10);

        JComboBox<CategoryOption> categoryCombo = new JComboBox<>();
        for (int i = 1; i < categoryModel.getRowCount(); i++) {   // بنتخطى صف "كل التصنيفات"
            int id = (Integer) categoryModel.getValueAt(i, 0);
            String name = String.valueOf(categoryModel.getValueAt(i, 1));
            categoryCombo.addItem(new CategoryOption(id, name));
            if (existing != null && existing.categoryId == id) {
                categoryCombo.setSelectedIndex(categoryCombo.getItemCount() - 1);
            }
        }

        JCheckBox availableBox = new JCheckBox("متاح للبيع", existing == null || existing.available);

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(5, 5, 5, 5);
        c.anchor = GridBagConstraints.WEST;
        c.fill = GridBagConstraints.HORIZONTAL;

        c.gridx = 0; c.gridy = 0; form.add(new JLabel("اسم الصنف:"), c);
        c.gridx = 1;               form.add(nameField, c);
        c.gridx = 0; c.gridy = 1; form.add(new JLabel("السعر (ج.م):"), c);
        c.gridx = 1;               form.add(priceField, c);
        c.gridx = 0; c.gridy = 2; form.add(new JLabel("التصنيف:"), c);
        c.gridx = 1;               form.add(categoryCombo, c);
        c.gridx = 1; c.gridy = 3;  form.add(availableBox, c);

        String title = (existing == null) ? "صنف جديد" : "تعديل صنف";
        int answer = JOptionPane.showConfirmDialog(this, form, title,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (answer != JOptionPane.OK_OPTION) {
            return;
        }

        // ---------- التحقق من المدخلات ----------
        String name = nameField.getText().trim();
        if (name.isEmpty()) {
            Ui.error(this, "اسم الصنف مطلوب.");
            return;
        }

        BigDecimal price;
        try {
            price = new BigDecimal(priceField.getText().trim());
        } catch (NumberFormatException ex) {
            Ui.error(this, "السعر لازم يكون رقم، مثال: 35 أو 35.50");
            return;
        }
        if (price.compareTo(BigDecimal.ZERO) < 0) {
            Ui.error(this, "السعر مش ممكن يكون بالسالب.");
            return;
        }

        CategoryOption selectedCategory = (CategoryOption) categoryCombo.getSelectedItem();
        if (selectedCategory == null) {
            Ui.error(this, "اختار تصنيف للصنف.");
            return;
        }
        int categoryId = selectedCategory.getId();
        boolean available = availableBox.isSelected();

        if (existing == null) {
            // صنف جديد
            runWrite("INSERT INTO dbo.MenuItem (Name, MenuItem_price, Category_id, Is_available) "
                            + "VALUES (?, ?, ?, ?)",
                    ps -> {
                        ps.setString(1, name);
                        ps.setBigDecimal(2, price);
                        ps.setInt(3, categoryId);
                        ps.setBoolean(4, available);
                    },
                    "تمت إضافة الصنف: " + name);
        } else {
            // تعديل صنف موجود
            runWrite("UPDATE dbo.MenuItem SET Name = ?, MenuItem_price = ?, "
                            + "Category_id = ?, Is_available = ? WHERE MenuItem_id = ?",
                    ps -> {
                        ps.setString(1, name);
                        ps.setBigDecimal(2, price);
                        ps.setInt(3, categoryId);
                        ps.setBoolean(4, available);
                        ps.setInt(5, existing.menuItemId);
                    },
                    "تم تعديل الصنف: " + name);
        }
    }

    // ============================================================
    //  إيقاف / تشغيل صنف
    // ============================================================

    private void toggleAvailability() {
        ItemRow row = selectedItem();
        if (row == null) {
            Ui.error(this, "اختار صنف من الجدول الأول.");
            return;
        }
        boolean newState = !row.available;
        String action = newState ? "ترجّع الصنف متاح للبيع؟" : "توقف الصنف عن البيع؟";

        if (!Ui.confirm(this, action + "\nالصنف: " + row.name
                + "\n\nملحوظة: الصنف مش بيتحذف، فبيانات الأوردرات القديمة بتفضل زي ما هي.")) {
            return;
        }

        runWrite("UPDATE dbo.MenuItem SET Is_available = ? WHERE MenuItem_id = ?",
                ps -> {
                    ps.setBoolean(1, newState);
                    ps.setInt(2, row.menuItemId);
                },
                newState ? ("الصنف " + row.name + " رجع متاح") : ("الصنف " + row.name + " اتوقف"));
    }

    // ============================================================
    //  الإضافات المسموحة للصنف (MenuItemAddition)
    // ============================================================

    private void manageAdditions() {
        ItemRow item = selectedItem();
        if (item == null) {
            Ui.error(this, "اختار صنف من الجدول الأول عشان تحدد إضافاته.");
            return;
        }

        Ui.setStatus(statusLabel, "بيتم تحميل الإضافات...", true);

        new SwingWorker<Object[], Void>() {

            @Override
            protected Object[] doInBackground() throws Exception {
                List<Object[]> additions = new ArrayList<>();
                Set<Integer> linked = new LinkedHashSet<>();

                try (Connection con = DBConnection.getConnection()) {
                    try (PreparedStatement ps = con.prepareStatement(
                            "SELECT Addition_id, Name, Price FROM dbo.Addition ORDER BY Name");
                         ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            additions.add(new Object[]{
                                    rs.getInt("Addition_id"),
                                    rs.getString("Name"),
                                    rs.getBigDecimal("Price")
                            });
                        }
                    }
                    try (PreparedStatement ps = con.prepareStatement(
                            "SELECT Addition_id FROM dbo.MenuItemAddition WHERE MenuItem_id = ?")) {
                        ps.setInt(1, item.menuItemId);
                        try (ResultSet rs = ps.executeQuery()) {
                            while (rs.next()) {
                                linked.add(rs.getInt("Addition_id"));
                            }
                        }
                    }
                }
                return new Object[]{additions, linked};
            }

            @Override
            @SuppressWarnings("unchecked")
            protected void done() {
                try {
                    Object[] result = get();
                    List<Object[]> additions = (List<Object[]>) result[0];
                    Set<Integer> linked = (Set<Integer>) result[1];
                    showAdditionsDialog(item, additions, linked);

                } catch (Exception ex) {
                    Ui.setStatus(statusLabel, "مش قادر أحمّل الإضافات", false);
                    Ui.error(MenuPanel.this, errorText(ex));
                }
            }
        }.execute();
    }

    /** دايلوج فيه checkbox لكل إضافة، والمعلّم هو المسموح للصنف. */
    private void showAdditionsDialog(ItemRow item, List<Object[]> additions, Set<Integer> linked) {
        if (additions.isEmpty()) {
            Ui.info(this, "مفيش إضافات معرّفة في الداتابيز أصلًا (جدول dbo.Addition فاضي).");
            return;
        }

        JPanel list = new JPanel();
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));

        Map<Integer, JCheckBox> boxes = new LinkedHashMap<>();
        for (Object[] addition : additions) {
            int additionId = (Integer) addition[0];
            String name = (String) addition[1];
            BigDecimal price = (BigDecimal) addition[2];

            JCheckBox box = new JCheckBox(name + "  (+" + Ui.money(price) + " ج.م)");
            box.setSelected(linked.contains(additionId));
            boxes.put(additionId, box);
            list.add(box);
        }

        JPanel panel = new JPanel(new BorderLayout(0, 6));
        panel.add(new JLabel("الإضافات المتاحة مع الصنف: " + item.name), BorderLayout.NORTH);
        panel.add(new JScrollPane(list), BorderLayout.CENTER);
        panel.setPreferredSize(new java.awt.Dimension(380, 260));

        int answer = JOptionPane.showConfirmDialog(this, panel, "إضافات الصنف",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (answer != JOptionPane.OK_OPTION) {
            return;
        }

        List<Integer> chosen = new ArrayList<>();
        for (Map.Entry<Integer, JCheckBox> entry : boxes.entrySet()) {
            if (entry.getValue().isSelected()) {
                chosen.add(entry.getKey());
            }
        }

        // الحفظ في transaction واحدة: نمسح القديم ونكتب الاختيار الجديد،
        // عشان مايحصلش إن نص التعديل يتسجل ونصه لأ.
        new SwingWorker<Void, Void>() {

            @Override
            protected Void doInBackground() throws Exception {
                try (Connection con = DBConnection.getConnection()) {
                    con.setAutoCommit(false);
                    try {
                        try (PreparedStatement ps = con.prepareStatement(
                                "DELETE FROM dbo.MenuItemAddition WHERE MenuItem_id = ?")) {
                            ps.setInt(1, item.menuItemId);
                            ps.executeUpdate();
                        }
                        try (PreparedStatement ps = con.prepareStatement(
                                "INSERT INTO dbo.MenuItemAddition (MenuItem_id, Addition_id) VALUES (?, ?)")) {
                            for (Integer additionId : chosen) {
                                ps.setInt(1, item.menuItemId);
                                ps.setInt(2, additionId);
                                ps.addBatch();
                            }
                            ps.executeBatch();
                        }
                        con.commit();
                    } catch (Exception ex) {
                        con.rollback();
                        throw ex;
                    }
                }
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    Ui.setStatus(statusLabel, "تم حفظ إضافات الصنف: " + item.name, true);
                } catch (Exception ex) {
                    Ui.setStatus(statusLabel, "مش قادر أحفظ الإضافات", false);
                    Ui.error(MenuPanel.this, errorText(ex));
                }
            }
        }.execute();
    }

    // ============================================================
    //  تنفيذ عملية كتابة (INSERT / UPDATE) في SwingWorker
    // ============================================================

    /** واجهة صغيرة عشان نمرّر تجهيز الـPreparedStatement لكل عملية كتابة. */
    private interface StatementSetter {
        void set(PreparedStatement ps) throws Exception;
    }

    private void runWrite(String sql, StatementSetter setter, String successMessage) {
        setButtonsEnabled(false);
        Ui.setStatus(statusLabel, "بيتم الحفظ...", true);

        new SwingWorker<Void, Void>() {

            @Override
            protected Void doInBackground() throws Exception {
                try (Connection con = DBConnection.getConnection();
                     PreparedStatement ps = con.prepareStatement(sql)) {
                    setter.set(ps);
                    ps.executeUpdate();
                }
                return null;
            }

            @Override
            protected void done() {
                setButtonsEnabled(true);
                try {
                    get();
                    Ui.setStatus(statusLabel, successMessage, true);
                    refreshData();
                } catch (Exception ex) {
                    Ui.setStatus(statusLabel, "مش قادر أحفظ التعديل", false);
                    Ui.error(MenuPanel.this, errorText(ex));
                }
            }
        }.execute();
    }

    // ============================================================
    //  أدوات مساعدة
    // ============================================================

    private int selectedCategoryId() {
        int viewRow = categoryTable.getSelectedRow();
        if (viewRow < 0) {
            return -1;
        }
        int row = categoryTable.convertRowIndexToModel(viewRow);
        int id = (Integer) categoryModel.getValueAt(row, 0);
        // صف "الكل" كوده -1
        return id;
    }

    private ItemRow selectedItem() {
        int viewRow = itemTable.getSelectedRow();
        if (viewRow < 0) {
            return null;
        }
        int row = itemTable.convertRowIndexToModel(viewRow);
        int menuItemId = (Integer) itemModel.getValueAt(row, 0);
        for (ItemRow item : allItems) {
            if (item.menuItemId == menuItemId) {
                return item;
            }
        }
        return null;
    }

    private void setButtonsEnabled(boolean enabled) {
        refreshButton.setEnabled(enabled);
        addCategoryButton.setEnabled(enabled);
        addItemButton.setEnabled(enabled);
        editItemButton.setEnabled(enabled);
        toggleItemButton.setEnabled(enabled);
        additionsButton.setEnabled(enabled);
    }

    private String errorText(Exception ex) {
        Throwable cause = (ex.getCause() != null) ? ex.getCause() : ex;
        if (cause instanceof java.sql.SQLException) {
            return DbErrors.toArabic((java.sql.SQLException) cause);
        }
        return "مشكلة غير متوقعة: " + cause.getMessage();
    }

    // ============================================================
    //  صفوف البيانات
    // ============================================================

    private static class ItemRow {
        final int menuItemId;
        final String name;
        final BigDecimal price;
        final int categoryId;
        final String categoryName;
        final boolean available;

        ItemRow(int menuItemId, String name, BigDecimal price,
                int categoryId, String categoryName, boolean available) {
            this.menuItemId = menuItemId;
            this.name = name;
            this.price = price;
            this.categoryId = categoryId;
            this.categoryName = categoryName;
            this.available = available;
        }
    }
}
