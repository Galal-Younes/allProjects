import java.awt.*;
import java.math.BigDecimal;
import java.sql.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

@SuppressWarnings("serial")
public final class MenuPanel extends JPanel implements RefreshablePanel {

    private static final String SQL_CATEGORIES =
            "SELECT Category_id, Name FROM dbo.Category ORDER BY Name";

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

    private final List<ItemRow> allItems = new ArrayList<>();

    private int selectedCategoryId = -1;

    public MenuPanel(MainFrame main) {
        this.main = main;
        setLayout(new BorderLayout(0, 12));
        setBorder(BorderFactory.createEmptyBorder(18, 20, 12, 20));

        Ui.prepare(categoryTable);
        categoryTable.getColumnModel().getColumn(0).setPreferredWidth(50);
        categoryTable.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        categoryTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                selectedCategoryId = selectedCategoryId();
                fillItemTable();
            }
        });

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

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, right, left);
        split.setResizeWeight(0.78);
        split.setBorder(BorderFactory.createEmptyBorder());
        split.setOpaque(false);
        split.setDividerSize(12);
        split.setBackground(Ui.CREAM);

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

        Ui.rtl(this);
    }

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

                    int keepId = selectedCategoryId;

                    categoryModel.setRowCount(0);
                    categoryModel.addRow(new Object[]{-1, "كل التصنيفات"});
                    for (Object[] row : categories) {
                        categoryModel.addRow(new Object[]{row[0], row[1]});
                    }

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

        int modelRow = -1;
        for (int i = 0; i < categoryModel.getRowCount(); i++) {
            int id = (Integer) categoryModel.getValueAt(i, 0);
            if (id == categoryId) {
                modelRow = i;
                break;
            }
        }
        if (modelRow < 0 && categoryModel.getRowCount() > 0) {
            modelRow = 0;
        }
        if (modelRow < 0) {
            return;
        }
        int viewRow = categoryTable.convertRowIndexToView(modelRow);
        if (viewRow >= 0) {
            categoryTable.setRowSelectionInterval(viewRow, viewRow);
        }
    }

    private void addCategory() {
        String name = JOptionPane.showInputDialog(this, "اسم التصنيف الجديد:", "تصنيف جديد",
                JOptionPane.PLAIN_MESSAGE);
        if (name == null) {
            return;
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

    private void itemDialog(ItemRow existing) {
        if (categoryModel.getRowCount() <= 1) {
            Ui.error(this, "لازم يكون عندك تصنيف واحد على الأقل.\nاضغط \"تصنيف جديد\" الأول.");
            return;
        }

        JTextField nameField = new JTextField(existing == null ? "" : existing.name, 18);
        JTextField priceField = new JTextField(
                existing == null ? "" : existing.price.toPlainString(), 10);

        JComboBox<CategoryOption> categoryCombo = new JComboBox<>();
        for (int i = 1; i < categoryModel.getRowCount(); i++) {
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

    private int selectedCategoryId() {
        int viewRow = categoryTable.getSelectedRow();
        if (viewRow < 0) {
            return -1;
        }
        int row = categoryTable.convertRowIndexToModel(viewRow);
        int id = (Integer) categoryModel.getValueAt(row, 0);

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
