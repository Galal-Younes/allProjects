import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingWorker;
import javax.swing.event.TableModelEvent;
import javax.swing.table.DefaultTableModel;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * ============================================================
 *  OrderPanel - شاشة الأوردر
 * ============================================================
 *
 *  هنا الويتر بياخد الطلب:
 *    - بيختار أوردر مفتوح (أو يفتح تيك أواي جديد)
 *    - يضيف أصناف بكمية وملاحظات وإضافات
 *    - يشوف إجمالي كل سطر والإجمالي الكلي بيتحدّث لوحده
 *    - يحذف سطر أو يعدّل كميته
 *    - "تأكيد الأوردر" يوديه على شاشة الدفع
 *
 *  البيانات بتتقرا من الـviews عشان الحساب يبقى في مكان واحد:
 *    vw_OrderLine  : سطر الأوردر + سعر الوحدة + إجمالي السطر
 *    vw_OrderTotal : إجمالي الأوردر كله
 *    vw_OpenOrder  : الأوردرات المفتوحة (اللي تظهر في القايمة)
 *
 *  قاعدة مهمة (BR-03): سعر الصنف بيتحفظ في OrderItem.Main_Price وقت الطلب،
 *  وسعر الإضافة في OrderItemAddition.Extra_Price. يعني لو بكره غيّرت سعر
 *  المنيو، الأوردر القديم بيفضل بسعره القديم.
 *
 *  الأوردر المدفوع أو الملغي مش بيتعدل (BR-05): قبل أي تعديل بنتأكد إن
 *  Status = 'Open'، ولو مش كده بنرفض ونقول للمستخدم.
 */
public class OrderPanel extends JPanel implements RefreshablePanel {

    /** الأوردرات المفتوحة اللي تظهر في القايمة. */
    private static final String SQL_OPEN_ORDERS =
            "SELECT Order_id, Table_id, Customer_id, Employee_id, Is_take_away, Order_date, Total "
                    + "FROM dbo.vw_OpenOrder ORDER BY Order_date DESC";

    /** حالة الأوردر (Open / Paid / Cancelled) وبياناته الأساسية. */
    private static final String SQL_ORDER_HEADER =
            "SELECT Order_id, Status, Table_id, Is_take_away, Order_date "
                    + "FROM dbo.Orders WHERE Order_id = ?";

    /** سطور الأوردر من الـview (السعر والإجمالي محسوبين هناك). */
    private static final String SQL_LINES =
            "SELECT Order_id, MenuItem_id, MenuItem_name, Quantity, Main_Price, "
                    + "       ExtraTotal, LineTotal, Notes "
                    + "FROM dbo.vw_OrderLine WHERE Order_id = ? ORDER BY MenuItem_name";

    /** إضافات كل سطر (عشان نعرض أسماءها في العمود). */
    private static final String SQL_LINE_ADDITIONS =
            "SELECT oia.MenuItem_id, a.Name, oia.Quantity, oia.Extra_Price "
                    + "FROM dbo.OrderItemAddition AS oia "
                    + "JOIN dbo.Addition AS a ON a.Addition_id = oia.Addition_id "
                    + "WHERE oia.Order_id = ? ORDER BY a.Name";

    /** إجمالي الأوردر من الـview. */
    private static final String SQL_ORDER_TOTAL =
            "SELECT Total FROM dbo.vw_OrderTotal WHERE Order_id = ?";

    /** كل المنيو (بنحمّله مرة واحدة مع كل تحديث عشان دايلوج الإضافة يفتح فورًا). */
    private static final String SQL_MENU =
            "SELECT mi.MenuItem_id, mi.Name, mi.MenuItem_price, mi.Is_available, "
                    + "       mi.Category_id, c.Name AS Category_name "
                    + "FROM dbo.MenuItem AS mi "
                    + "JOIN dbo.Category AS c ON c.Category_id = mi.Category_id "
                    + "ORDER BY c.Name, mi.Name";

    /** الإضافات المسموحة لكل صنف. */
    private static final String SQL_MENU_ADDITIONS =
            "SELECT ma.MenuItem_id, a.Addition_id, a.Name, a.Price "
                    + "FROM dbo.MenuItemAddition AS ma "
                    + "JOIN dbo.Addition AS a ON a.Addition_id = ma.Addition_id "
                    + "ORDER BY a.Name";

    private final MainFrame main;

    private final JComboBox<OrderRow> orderCombo = new JComboBox<>();
    private final JLabel orderInfoLabel = new JLabel("مفيش أوردر مختار");
    private final JLabel totalLabel = new JLabel("الإجمالي: 0.00 ج.م");
    private final JLabel statusLabel = new JLabel(" ");


    private final DefaultTableModel lineModel = new DefaultTableModel(
            new String[]{"MenuItem_id", "الصنف", "الكمية", "سعر الوحدة", "الإضافات", "إجمالي السطر", "ملاحظات"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable lineTable = new JTable(lineModel);

    private final JButton refreshButton = Ui.ghost("تحديث");
    private final JButton takeAwayButton = Ui.secondary("تيك أواي جديد");
    private final JButton addItemButton = Ui.primary("إضافة صنف");
    private final JButton editQuantityButton = Ui.secondary("تعديل الكمية");
    private final JButton deleteLineButton = Ui.danger("حذف سطر");
    private final JButton confirmOrderButton = Ui.brand("تأكيد الأوردر");
    private final JButton cancelOrderButton = Ui.ghost("إلغاء الأوردر");

    /** الأوردر المفتوح حاليًا. -1 = مفيش. */
    private int currentOrderId = -1;

    /** حالة الأوردر المختار: Open / Paid / Cancelled. */
    private String currentStatus = "";

    /** أوردر عايزين نختاره بعد التحميل (بيجي من شاشة الطرابيز). */
    private int pendingOrderId = -1;

    /** كاش المنيو والإضافات. */
    private final List<MenuItemRow> menuItems = new ArrayList<>();
    private final Map<Integer, List<AdditionRow>> menuAdditions = new HashMap<>();

    /** بنمنع الـlistener من إنه يحمّل وهو بيتحمّل. */
    private boolean updatingCombo = false;

    public OrderPanel(MainFrame main) {
        this.main = main;
        setLayout(new BorderLayout(0, 12));
        setBorder(BorderFactory.createEmptyBorder(18, 20, 12, 20));

        // ---------- اختيار الأوردر ----------
        orderCombo.setPreferredSize(new Dimension(430, 38));
        orderCombo.addActionListener(e -> {
            if (updatingCombo) {
                return;
            }
            OrderRow selected = (OrderRow) orderCombo.getSelectedItem();
            if (selected != null) {
                loadOrderDetails(selected.orderId);
            }
        });

        JLabel pickLabel = new JLabel("الأوردر المفتوح:");
        pickLabel.setFont(Ui.FONT_BOLD);
        pickLabel.setForeground(Ui.ESPRESSO_2);

        JPanel pickRow = Ui.toolbar(pickLabel, orderCombo, takeAwayButton, Ui.separator(), refreshButton);

        orderInfoLabel.setFont(new Font("Tahoma", Font.BOLD, 15));
        orderInfoLabel.setForeground(Ui.ESPRESSO);

        JPanel topCard = Ui.framed(new BorderLayout(0, 10));
        topCard.add(pickRow, BorderLayout.CENTER);
        topCard.add(orderInfoLabel, BorderLayout.SOUTH);

        JPanel top = new JPanel(new BorderLayout(0, 10));
        top.setOpaque(false);
        top.add(Ui.screenHeader("الأوردر",
                        "اختار أوردر مفتوح أو ابدأ تيك أواي، وبعدين ضيف الأصناف واحدة واحدة."),
                BorderLayout.CENTER);
        top.add(topCard, BorderLayout.SOUTH);

        // ---------- جدول السطور ----------
        Ui.prepare(lineTable);
        // عمود MenuItem_id مخفي — بنحتاجه في "تعديل الكمية" و"حذف سطر"
        lineTable.getColumnModel().getColumn(0).setMinWidth(0);
        lineTable.getColumnModel().getColumn(0).setMaxWidth(0);
        lineTable.getColumnModel().getColumn(0).setPreferredWidth(0);
        lineTable.getColumnModel().getColumn(1).setPreferredWidth(200);
        lineTable.getColumnModel().getColumn(2).setPreferredWidth(70);
        lineTable.getColumnModel().getColumn(3).setPreferredWidth(100);
        lineTable.getColumnModel().getColumn(4).setPreferredWidth(200);
        lineTable.getColumnModel().getColumn(5).setPreferredWidth(110);
        lineTable.getColumnModel().getColumn(6).setPreferredWidth(180);

        JLabel linesTitle = Ui.sectionLabel("أصناف الأوردر");
        JPanel center = new JPanel(new BorderLayout(0, 6));
        center.setOpaque(false);
        center.add(linesTitle, BorderLayout.NORTH);
        center.add(Ui.tableCard(new JScrollPane(lineTable)), BorderLayout.CENTER);

        // ---------- تحت: الإجمالي والأزرار ----------
        totalLabel.setFont(new Font("Tahoma", Font.BOLD, 20));
        totalLabel.setForeground(Ui.ESPRESSO);
        totalLabel.setBorder(BorderFactory.createEmptyBorder(2, 6, 2, 6));

        JPanel actions = Ui.toolbar(addItemButton, editQuantityButton, deleteLineButton,
                Ui.separator(), confirmOrderButton, cancelOrderButton);

        JPanel bottom = new JPanel(new BorderLayout(0, 10));
        bottom.setOpaque(false);
        bottom.add(Ui.highlight(totalLabel), BorderLayout.EAST);
        bottom.add(actions, BorderLayout.WEST);

        Ui.statusLine(statusLabel);

        JPanel south = new JPanel(new BorderLayout(0, 6));
        south.setOpaque(false);
        south.add(bottom, BorderLayout.NORTH);
        south.add(statusLabel, BorderLayout.SOUTH);

        add(top, BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);
        add(south, BorderLayout.SOUTH);

        refreshButton.addActionListener(e -> refreshData());
        takeAwayButton.addActionListener(e -> openTakeAwayOrder());
        addItemButton.addActionListener(e -> addItemDialog());
        editQuantityButton.addActionListener(e -> editQuantity());
        deleteLineButton.addActionListener(e -> deleteLine());
        confirmOrderButton.addActionListener(e -> confirmOrder());
        cancelOrderButton.addActionListener(e -> cancelOrder());

        updateButtons();

        Ui.rtl(this);   // واجهة عربية: من اليمين للشمال
    }

    // ============================================================
    //  التحميل
    // ============================================================

    @Override
    public void refreshData() {
        setBusy(true);
        Ui.setStatus(statusLabel, "بيتم تحميل الأوردرات...", true);

        new SwingWorker<Object[], Void>() {

            @Override
            protected Object[] doInBackground() throws Exception {
                List<OrderRow> orders = new ArrayList<>();
                List<MenuItemRow> items = new ArrayList<>();
                Map<Integer, List<AdditionRow>> additions = new HashMap<>();

                try (Connection con = DBConnection.getConnection()) {

                    // (1) الأوردرات المفتوحة
                    try (PreparedStatement ps = con.prepareStatement(SQL_OPEN_ORDERS);
                         ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            orders.add(new OrderRow(
                                    rs.getInt("Order_id"),
                                    (Integer) rs.getObject("Table_id"),
                                    rs.getBoolean("Is_take_away"),
                                    rs.getBigDecimal("Total"),
                                    formatDate(rs.getTimestamp("Order_date"))));
                        }
                    }

                    // (2) المنيو
                    try (PreparedStatement ps = con.prepareStatement(SQL_MENU);
                         ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            items.add(new MenuItemRow(
                                    rs.getInt("MenuItem_id"),
                                    rs.getString("Name"),
                                    rs.getBigDecimal("MenuItem_price"),
                                    rs.getBoolean("Is_available"),
                                    rs.getInt("Category_id"),
                                    rs.getString("Category_name")));
                        }
                    }

                    // (3) إضافات كل صنف
                    try (PreparedStatement ps = con.prepareStatement(SQL_MENU_ADDITIONS);
                         ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            int menuItemId = rs.getInt("MenuItem_id");
                            additions.computeIfAbsent(menuItemId, k -> new ArrayList<>())
                                    .add(new AdditionRow(
                                            rs.getInt("Addition_id"),
                                            rs.getString("Name"),
                                            rs.getBigDecimal("Price")));
                        }
                    }
                }
                return new Object[]{orders, items, additions};
            }

            @Override
            @SuppressWarnings("unchecked")
            protected void done() {
                setBusy(false);
                try {
                    Object[] result = get();
                    List<OrderRow> orders = (List<OrderRow>) result[0];

                    menuItems.clear();
                    menuItems.addAll((List<MenuItemRow>) result[1]);
                    menuAdditions.clear();
                    menuAdditions.putAll((Map<Integer, List<AdditionRow>>) result[2]);

                    // نختار: الأوردر المطلوب من شاشة تانية، أو اللي كان مفتوح
                    int wanted = pendingOrderId > 0 ? pendingOrderId : currentOrderId;
                    pendingOrderId = -1;

                    updatingCombo = true;
                    orderCombo.removeAllItems();
                    OrderRow toSelect = null;
                    for (OrderRow order : orders) {
                        orderCombo.addItem(order);
                        if (order.orderId == wanted) {
                            toSelect = order;
                        }
                    }
                    if (toSelect != null) {
                        orderCombo.setSelectedItem(toSelect);
                    }
                    updatingCombo = false;

                    Ui.setStatus(statusLabel, "عدد الأوردرات المفتوحة: " + orders.size(), true);

                    if (toSelect != null) {
                        loadOrderDetails(toSelect.orderId);
                    } else if (orders.isEmpty()) {
                        currentOrderId = -1;
                        currentStatus = "";
                        lineModel.setRowCount(0);
                        totalLabel.setText("الإجمالي: 0.00 ج.م");
                        orderInfoLabel.setText("مفيش أوردر مفتوح. افتح أوردر من شاشة الطرابيز.");
                        updateButtons();
                    } else {
                        OrderRow first = orders.get(0);
                        updatingCombo = true;
                        orderCombo.setSelectedItem(first);
                        updatingCombo = false;
                        loadOrderDetails(first.orderId);
                    }

                } catch (Exception ex) {
                    Ui.setStatus(statusLabel, "مش قادر أحمّل الأوردرات", false);
                    Ui.error(OrderPanel.this, errorText(ex));
                }
            }
        }.execute();
    }

    /** تحميل سطور أوردر معيّن وإجماليه وحالته. */
    private void loadOrderDetails(int orderId) {
        Ui.setStatus(statusLabel, "بيتم تحميل الأوردر رقم " + orderId + "...", true);

        new SwingWorker<Object[], Void>() {

            @Override
            protected Object[] doInBackground() throws Exception {
                String status = "";
                Integer tableId = null;
                boolean takeAway = false;
                String dateText = "";
                List<Object[]> lines = new ArrayList<>();
                Map<Integer, String> additionText = new HashMap<>();
                BigDecimal total = BigDecimal.ZERO;

                try (Connection con = DBConnection.getConnection()) {

                    // (1) حالة الأوردر
                    try (PreparedStatement ps = con.prepareStatement(SQL_ORDER_HEADER)) {
                        ps.setInt(1, orderId);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (rs.next()) {
                                status = rs.getString("Status");
                                tableId = (Integer) rs.getObject("Table_id");
                                takeAway = rs.getBoolean("Is_take_away");
                                dateText = formatDate(rs.getTimestamp("Order_date"));
                            }
                        }
                    }

                    // (2) الإضافات (نعرضها كنص في عمود واحد)
                    try (PreparedStatement ps = con.prepareStatement(SQL_LINE_ADDITIONS)) {
                        ps.setInt(1, orderId);
                        try (ResultSet rs = ps.executeQuery()) {
                            while (rs.next()) {
                                int menuItemId = rs.getInt("MenuItem_id");
                                String text = rs.getString("Name") + " ×" + rs.getInt("Quantity");
                                additionText.merge(menuItemId, text, (a, b) -> a + "، " + b);
                            }
                        }
                    }

                    // (3) السطور
                    try (PreparedStatement ps = con.prepareStatement(SQL_LINES)) {
                        ps.setInt(1, orderId);
                        try (ResultSet rs = ps.executeQuery()) {
                            while (rs.next()) {
                                int menuItemId = rs.getInt("MenuItem_id");
                                lines.add(new Object[]{
                                        menuItemId,
                                        rs.getString("MenuItem_name"),
                                        rs.getInt("Quantity"),
                                        rs.getBigDecimal("Main_Price"),
                                        rs.getBigDecimal("ExtraTotal"),
                                        rs.getBigDecimal("LineTotal"),
                                        rs.getString("Notes"),
                                        additionText.getOrDefault(menuItemId, "")
                                });
                            }
                        }
                    }

                    // (4) الإجمالي من الـview
                    try (PreparedStatement ps = con.prepareStatement(SQL_ORDER_TOTAL)) {
                        ps.setInt(1, orderId);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (rs.next()) {
                                total = rs.getBigDecimal("Total");
                            }
                        }
                    }
                }
                return new Object[]{status, tableId, takeAway, dateText, lines, total};
            }

            @Override
            @SuppressWarnings("unchecked")
            protected void done() {
                try {
                    Object[] result = get();
                    currentOrderId = orderId;
                    currentStatus = (String) result[0];
                    Integer tableId = (Integer) result[1];
                    boolean takeAway = (Boolean) result[2];
                    String dateText = (String) result[3];
                    List<Object[]> lines = (List<Object[]>) result[4];
                    BigDecimal total = (BigDecimal) result[5];

                    lineModel.setRowCount(0);
                    for (Object[] line : lines) {
                        lineModel.addRow(new Object[]{
                                line[0],                                        // MenuItem_id (مخفي)
                                line[1],                                        // الصنف
                                line[2],                                        // الكمية
                                Ui.money((BigDecimal) line[3]),                 // سعر الوحدة
                                line[7],                                        // الإضافات
                                Ui.money((BigDecimal) line[5]),                 // إجمالي السطر
                                line[6] == null ? "" : line[6]                  // ملاحظات
                        });
                    }

                    String place = takeAway ? "تيك أواي" : ("طرابيزة " + tableId);
                    orderInfoLabel.setText("أوردر رقم " + orderId + "   —   " + place
                            + "   —   " + statusArabic(currentStatus)
                            + "   —   " + dateText);
                    // لون السطر بيقول حالة الأوردر من نظرة واحدة
                    orderInfoLabel.setForeground("Open".equals(currentStatus) ? Ui.GREEN
                            : ("Cancelled".equals(currentStatus) ? Ui.RED : Ui.ESPRESSO_2));

                    totalLabel.setText("الإجمالي: " + Ui.money(total) + " ج.م");

                    Ui.setStatus(statusLabel, "عدد الأصناف في الأوردر: " + lines.size(), true);
                    updateButtons();

                } catch (Exception ex) {
                    Ui.setStatus(statusLabel, "مش قادر أحمّل تفاصيل الأوردر", false);
                    Ui.error(OrderPanel.this, errorText(ex));
                }
            }
        }.execute();
    }

    /** بيتندّه من شاشة الطرابيز عشان يفتح أوردر معيّن. */
    public void setPendingOrder(int orderId) {
        this.pendingOrderId = orderId;
    }

    // ============================================================
    //  إضافة صنف للأوردر
    // ============================================================

    private void addItemDialog() {
        if (currentOrderId <= 0) {
            Ui.error(this, "اختار أوردر الأول (أو افتح أوردر من شاشة الطرابيز).");
            return;
        }
        if (!"Open".equals(currentStatus)) {
            Ui.error(this, "الأوردر ده " + statusArabic(currentStatus)
                    + " ومش مسموح نعدّل فيه.");
            return;
        }
        if (menuItems.isEmpty()) {
            Ui.error(this, "المنيو فاضي أو مش متحمّل. اضغط تحديث.");
            return;
        }

        AddItemDialog dialog = new AddItemDialog(currentOrderId);
        dialog.setVisible(true);

        if (!dialog.results.isEmpty()) {
            saveLines(dialog.results);
        }
    }

    /**
     * حفظ السطر في الداتابيز (في transaction واحدة).
     *
     * الخطوات:
     *   1) نتأكد إن الأوردر لسه مفتوح (ممكن يكون اتدفع من جهاز تاني).
     *   2) لو الصنف موجود في الأوردر: نزوّد الكمية.
     *      لو مش موجود: نضيف سطر جديد بسعر المنيو الحالي (Main_Price).
     *   3) لكل إضافة مختارة: نضيفها أو نزوّد كميتها بسعرها الحالي (Extra_Price).
     *
     * ليه transaction؟ لو حصل خطأ في نص الطريق (مثلًا الإضافة مش مسموحة)،
     * بنرجّع كل حاجة زي ما كانت بدل ما نسيب أوردر ناقص.
     */
    private void saveLines(List<NewLine> lines) {
        setBusy(true);
        Ui.setStatus(statusLabel, lines.size() == 1
                ? "بيتم حفظ الصنف..."
                : "بيتم حفظ " + lines.size() + " أصناف...", true);

        new SwingWorker<Void, Void>() {

            @Override
            protected Void doInBackground() throws Exception {
                try (Connection con = DBConnection.getConnection()) {
                    con.setAutoCommit(false);
                    try {
                        // كل الأصناف في transaction واحدة: يا كلهم يا ولا واحد
                        for (NewLine line : lines) {
                            saveLineRow(con, line);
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
                setBusy(false);
                try {
                    get();
                    if (lines.size() == 1) {
                        NewLine line = lines.get(0);
                        Ui.setStatus(statusLabel,
                                "تم إضافة " + line.itemName + " ×" + line.quantity, true);
                    } else {
                        Ui.setStatus(statusLabel,
                                "تم إضافة " + lines.size() + " أصناف للأوردر", true);
                    }
                    loadOrderDetails(currentOrderId);
                } catch (Exception ex) {
                    Ui.setStatus(statusLabel, "مش قادر أضيف الأصناف", false);
                    Ui.error(OrderPanel.this, errorText(ex));
                }
            }
        }.execute();
    }

    /** بيحفظ سطر واحد جوه transaction مفتوحة بالفعل (نفس الـConnection). */
    private void saveLineRow(Connection con, NewLine line) throws Exception {
        // (1) الأوردر لازم يكون مفتوح
        String status = null;
        try (PreparedStatement ps = con.prepareStatement(
                "SELECT Status FROM dbo.Orders WHERE Order_id = ?")) {
            ps.setInt(1, currentOrderId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    status = rs.getString("Status");
                }
            }
        }
        if (!"Open".equals(status)) {
            throw new SQLException("الأوردر مش مفتوح (الحالة: " + status + ").");
        }

        // (2) هل الصنف موجود في الأوردر؟
        Integer existingQuantity = null;
        try (PreparedStatement ps = con.prepareStatement(
                "SELECT Quantity FROM dbo.OrderItem WHERE Order_id = ? AND MenuItem_id = ?")) {
            ps.setInt(1, currentOrderId);
            ps.setInt(2, line.menuItemId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    existingQuantity = rs.getInt("Quantity");
                }
            }
        }

        if (existingQuantity != null) {
            // موجود: نزوّد الكمية (وملاحظة جديدة لو اتكتبت)
            try (PreparedStatement ps = con.prepareStatement(
                    "UPDATE dbo.OrderItem SET Quantity = Quantity + ?, "
                            + "Notes = CASE WHEN ? = '' THEN Notes ELSE ? END "
                            + "WHERE Order_id = ? AND MenuItem_id = ?")) {
                ps.setInt(1, line.quantity);
                ps.setString(2, line.notes);
                ps.setString(3, line.notes);
                ps.setInt(4, currentOrderId);
                ps.setInt(5, line.menuItemId);
                ps.executeUpdate();
            }
        } else {
            // جديد: نسجّل سعر المنيو الحالي في Main_Price
            try (PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO dbo.OrderItem (Order_id, MenuItem_id, Quantity, Main_Price, Notes) "
                            + "VALUES (?, ?, ?, ?, ?)")) {
                ps.setInt(1, currentOrderId);
                ps.setInt(2, line.menuItemId);
                ps.setInt(3, line.quantity);
                ps.setBigDecimal(4, line.mainPrice);
                if (line.notes == null || line.notes.isEmpty()) {
                    ps.setNull(5, java.sql.Types.NVARCHAR);
                } else {
                    ps.setString(5, line.notes);
                }
                ps.executeUpdate();
            }
        }

        // (3) الإضافات
        for (Pick pick : line.additions) {
            Integer existingAddition = null;
            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT Quantity FROM dbo.OrderItemAddition "
                            + "WHERE Order_id = ? AND MenuItem_id = ? AND Addition_id = ?")) {
                ps.setInt(1, currentOrderId);
                ps.setInt(2, line.menuItemId);
                ps.setInt(3, pick.additionId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        existingAddition = rs.getInt("Quantity");
                    }
                }
            }

            if (existingAddition != null) {
                try (PreparedStatement ps = con.prepareStatement(
                        "UPDATE dbo.OrderItemAddition SET Quantity = Quantity + ? "
                                + "WHERE Order_id = ? AND MenuItem_id = ? AND Addition_id = ?")) {
                    ps.setInt(1, pick.quantity);
                    ps.setInt(2, currentOrderId);
                    ps.setInt(3, line.menuItemId);
                    ps.setInt(4, pick.additionId);
                    ps.executeUpdate();
                }
            } else {
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO dbo.OrderItemAddition "
                                + "(Order_id, MenuItem_id, Addition_id, Quantity, Extra_Price) "
                                + "VALUES (?, ?, ?, ?, ?)")) {
                    ps.setInt(1, currentOrderId);
                    ps.setInt(2, line.menuItemId);
                    ps.setInt(3, pick.additionId);
                    ps.setInt(4, pick.quantity);
                    ps.setBigDecimal(5, pick.price);
                    ps.executeUpdate();
                }
            }
        }
    }

    // ============================================================
    //  تعديل الكمية / حذف سطر
    // ============================================================

    private void editQuantity() {
        if (!checkEditable()) {
            return;
        }
        int row = selectedLineRow();
        if (row < 0) {
            Ui.error(this, "اختار سطر من الجدول الأول.");
            return;
        }
        int menuItemId = (Integer) lineModel.getValueAt(row, 0);
        String itemName = String.valueOf(lineModel.getValueAt(row, 1));
        int oldQuantity = (Integer) lineModel.getValueAt(row, 2);

        String input = JOptionPane.showInputDialog(this,
                "الكمية الجديدة للصنف: " + itemName, oldQuantity);
        if (input == null) {
            return;
        }
        int newQuantity;
        try {
            newQuantity = Integer.parseInt(input.trim());
        } catch (NumberFormatException ex) {
            Ui.error(this, "الكمية لازم تكون رقم صحيح.");
            return;
        }
        if (newQuantity <= 0) {
            Ui.error(this, "الكمية لازم تكون 1 أو أكتر.\nلو مش عايز الصنف، استخدم \"حذف سطر\".");
            return;
        }

        runUpdate("UPDATE dbo.OrderItem SET Quantity = ? WHERE Order_id = ? AND MenuItem_id = ?",
                ps -> {
                    ps.setInt(1, newQuantity);
                    ps.setInt(2, currentOrderId);
                    ps.setInt(3, menuItemId);
                },
                "تم تعديل كمية " + itemName);
    }

    private void deleteLine() {
        if (!checkEditable()) {
            return;
        }
        int row = selectedLineRow();
        if (row < 0) {
            Ui.error(this, "اختار سطر من الجدول الأول.");
            return;
        }
        int menuItemId = (Integer) lineModel.getValueAt(row, 0);
        String itemName = String.valueOf(lineModel.getValueAt(row, 1));

        if (!Ui.confirm(this, "تحذف الصنف \"" + itemName + "\" من الأوردر؟")) {
            return;
        }

        // حذف السطر بيمسح إضافاته تلقائيًا (ON DELETE CASCADE في الداتابيز)
        runUpdate("DELETE FROM dbo.OrderItem WHERE Order_id = ? AND MenuItem_id = ?",
                ps -> {
                    ps.setInt(1, currentOrderId);
                    ps.setInt(2, menuItemId);
                },
                "تم حذف " + itemName + " من الأوردر");
    }

    private void runUpdate(String sql, StatementSetter setter, String successMessage) {
        setBusy(true);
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
                setBusy(false);
                try {
                    get();
                    Ui.setStatus(statusLabel, successMessage, true);
                    loadOrderDetails(currentOrderId);
                } catch (Exception ex) {
                    Ui.setStatus(statusLabel, "مش قادر أنفّذ التعديل", false);
                    Ui.error(OrderPanel.this, errorText(ex));
                }
            }
        }.execute();
    }

    // ============================================================
    //  تأكيد الأوردر
    // ============================================================

    private void confirmOrder() {
        if (!checkEditable()) {
            return;
        }
        if (lineModel.getRowCount() == 0) {
            Ui.error(this, "الأوردر فاضي، ضيف صنف واحد على الأقل الأول.");
            return;
        }
        if (!Ui.confirm(this, "تأكيد الأوردر رقم " + currentOrderId + "؟\n\n"
                + "الإجمالي: " + totalLabel.getText().replace("الإجمالي: ", "") + "\n\n"
                + "بعد التأكيد هنروح لشاشة الدفع.")) {
            return;
        }
        main.showPaymentTab(currentOrderId);
    }

    /**
     * إلغاء الأوردر المفتوح (من غير دفع).
     *
     * الحالة بتبقى Cancelled بدل Open، والطرابيزة بتفضى لوحدها لأن
     * dbo.vw_TableStatus بتعتبر الطرابيزة مشغولة بس لو فيه أوردر مفتوح.
     *
     * الأوردر مش بيتمسح — بيفضل في التقارير بحالة "ملغي" (BR-05: الأوردر
     * الملغي مش بيتعدّل تاني، زي المدفوع بالظبط).
     */
    private void cancelOrder() {
        if (!checkEditable()) {
            return;
        }
        final int orderId = currentOrderId;

        if (!Ui.confirm(this, "تلغي الأوردر رقم " + orderId + "؟\n\n"
                + "الأوردر هيتقفل من غير دفع، والطرابيزة هتفضى.\n"
                + "هيفضل موجود في التقارير بحالة \"ملغي\".\n\n"
                + "مش هينفع ترجّعه بعد كده.")) {
            return;
        }

        setBusy(true);
        Ui.setStatus(statusLabel, "بيتم إلغاء الأوردر...", true);

        new SwingWorker<Void, Void>() {

            @Override
            protected Void doInBackground() throws Exception {
                try (Connection con = DBConnection.getConnection();
                     PreparedStatement ps = con.prepareStatement(
                             "UPDATE dbo.Orders SET Status = N'Cancelled' "
                                     + "WHERE Order_id = ? AND Status = N'Open'")) {
                    ps.setInt(1, orderId);
                    if (ps.executeUpdate() == 0) {
                        throw new SQLException("الأوردر مش مفتوح خلاص (ممكن يكون اتدفع من جهاز تاني).");
                    }
                }
                return null;
            }

            @Override
            protected void done() {
                setBusy(false);
                try {
                    get();
                    Ui.setStatus(statusLabel, "تم إلغاء الأوردر رقم " + orderId, true);
                    refreshData();
                } catch (Exception ex) {
                    Ui.setStatus(statusLabel, "مش قادر ألغي الأوردر", false);
                    Ui.error(OrderPanel.this, errorText(ex));
                }
            }
        }.execute();
    }

    // ============================================================
    //  تيك أواي جديد
    // ============================================================

    private void openTakeAwayOrder() {
        if (!Ui.confirm(this, "فتح أوردر تيك أواي جديد (بدون طرابيزة)؟")) {
            return;
        }
        setBusy(true);

        new SwingWorker<Integer, Void>() {

            @Override
            protected Integer doInBackground() throws Exception {
                String sql = "INSERT INTO dbo.Orders (Customer_id, Table_id, Employee_id, Is_take_away, Status) "
                        + "VALUES (NULL, NULL, ?, 1, N'Open')";

                try (Connection con = DBConnection.getConnection();
                     PreparedStatement ps = con.prepareStatement(
                             sql, java.sql.Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, main.getEmployeeId());
                    ps.executeUpdate();

                    // (أ) الدرايفر بيرجّع المفتاح اللي السيرفر ولّده
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (keys.next()) {
                            return keys.getInt(1);
                        }
                    }

                    // (ب) لو ما رجّعوش، بنسأل السيرفر عن آخر IDENTITY في نفس الاتصال
                    try (PreparedStatement idPs = con.prepareStatement(
                            "SELECT CAST(SCOPE_IDENTITY() AS INT) AS New_id");
                         ResultSet rs = idPs.executeQuery()) {
                        if (rs.next()) {
                            return rs.getInt("New_id");
                        }
                    }
                }
                return -1;
            }

            @Override
            protected void done() {
                setBusy(false);
                try {
                    int orderId = get();
                    if (orderId <= 0) {
                        Ui.error(OrderPanel.this, "مش قادر أقرا رقم الأوردر الجديد، اضغط تحديث.");
                        return;
                    }
                    pendingOrderId = orderId;
                    Ui.setStatus(statusLabel, "تم فتح أوردر تيك أواي رقم " + orderId, true);
                    refreshData();
                } catch (Exception ex) {
                    Ui.setStatus(statusLabel, "مش قادر أفتح أوردر تيك أواي", false);
                    Ui.error(OrderPanel.this, errorText(ex));
                }
            }
        }.execute();
    }

    // ============================================================
    //  أدوات مساعدة
    // ============================================================

    /** بيتأكد إن فيه أوردر مفتوح مختار وإنه قابل للتعديل. */
    private boolean checkEditable() {
        if (currentOrderId <= 0) {
            Ui.error(this, "اختار أوردر من القايمة الأول.");
            return false;
        }
        if (!"Open".equals(currentStatus)) {
            Ui.error(this, "الأوردر رقم " + currentOrderId + " " + statusArabic(currentStatus)
                    + "، ومش مسموح بتعديله.\n(الأوردر المدفوع أو الملغي مش بيتغير - BR-05)");
            return false;
        }
        return true;
    }

    private int selectedLineRow() {
        int viewRow = lineTable.getSelectedRow();
        if (viewRow < 0) {
            return -1;
        }
        return lineTable.convertRowIndexToModel(viewRow);
    }

    private void updateButtons() {
        boolean editable = currentOrderId > 0 && "Open".equals(currentStatus);
        addItemButton.setEnabled(editable);
        editQuantityButton.setEnabled(editable);
        deleteLineButton.setEnabled(editable);
        confirmOrderButton.setEnabled(editable);
        cancelOrderButton.setEnabled(editable);
    }

    private void setBusy(boolean busy) {
        refreshButton.setEnabled(!busy);
        takeAwayButton.setEnabled(!busy);
        if (busy) {
            addItemButton.setEnabled(false);
            editQuantityButton.setEnabled(false);
            deleteLineButton.setEnabled(false);
            confirmOrderButton.setEnabled(false);
            cancelOrderButton.setEnabled(false);
        } else {
            updateButtons();
        }
    }

    private static String statusArabic(String status) {
        if ("Open".equals(status)) {
            return "مفتوح";
        }
        if ("Paid".equals(status)) {
            return "مدفوع";
        }
        if ("Cancelled".equals(status)) {
            return "ملغي";
        }
        return status;
    }

    private static String formatDate(Timestamp timestamp) {
        if (timestamp == null) {
            return "";
        }
        // \u200E بيثبّت التاريخ والوقت من الشمال لليمين جوه نص عربي
        return "\u200E" + new SimpleDateFormat("dd/MM/yyyy HH:mm").format(timestamp);
    }

    private String errorText(Exception ex) {
        Throwable cause = (ex.getCause() != null) ? ex.getCause() : ex;
        if (cause instanceof SQLException) {
            return DbErrors.toArabic((SQLException) cause);
        }
        return "مشكلة غير متوقعة: " + cause.getMessage();
    }

    private interface StatementSetter {
        void set(PreparedStatement ps) throws Exception;
    }

    // ============================================================
    //  دايلوج إضافة صنف للأوردر
    // ============================================================

    /**
     * دايلوج بيختار منه الويتر:
     *    التصنيف ← الصنف ← الكمية ← الملاحظات ← الإضافات
     * وإجمالي السطر بيتحدّث مع كل تغيير قبل ما يحفظ.
     */
    private class AddItemDialog extends JDialog {

        private final JComboBox<CategoryOption> categoryCombo = new JComboBox<>();
        private final DefaultTableModel itemsModel = new DefaultTableModel(
                new String[]{"كود", "الصنف", "السعر"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        private final JTable itemsTable = new JTable(itemsModel);
        private final JSpinner quantitySpinner = new JSpinner(new SpinnerNumberModel(1, 1, 99, 1));
        private final JTextField notesField = new JTextField(18);
        private final DefaultTableModel additionsModel;
        private final JTable additionsTable;
        private final JLabel lineTotalLabel = new JLabel("إجمالي السطر: 0.00 ج.م");
        private final JLabel itemsHint = new JLabel(" ");
        private final JLabel additionsHint = new JLabel(" ");

        /** الأصناف اللي بترجع للشاشة بعد ما المستخدم يضغط "أضف للأوردر". */
        private final List<NewLine> results = new ArrayList<>();

        AddItemDialog(int orderId) {
            super((java.awt.Frame) javax.swing.SwingUtilities.getWindowAncestor(OrderPanel.this),
                    "إضافة صنف للأوردر رقم " + orderId, true);
            setLayout(new BorderLayout(0, 12));
            setSize(940, 620);
            setLocationRelativeTo(OrderPanel.this);
            getContentPane().setBackground(Ui.CREAM);
            getRootPane().setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));

            // ---------- جدول الأصناف ----------
            Ui.prepare(itemsTable);
            // اختيار أكتر من صنف في نفس الوقت (Ctrl أو Shift) وبعدين "أضف للأوردر" مرة واحدة
            itemsTable.setSelectionMode(javax.swing.ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
            itemsTable.getColumnModel().getColumn(0).setPreferredWidth(50);
            itemsTable.getColumnModel().getColumn(1).setPreferredWidth(220);
            itemsTable.getColumnModel().getColumn(2).setPreferredWidth(90);

            // ---------- جدول الإضافات ----------
            additionsModel = new DefaultTableModel(
                    new Object[]{"", "الإضافة", "السعر", "الكمية"}, 0) {
                @Override
                public Class<?> getColumnClass(int column) {
                    switch (column) {
                        case 0: return Boolean.class;
                        case 2: return BigDecimal.class;
                        case 3: return Integer.class;
                        default: return String.class;
                    }
                }

                @Override
                public boolean isCellEditable(int row, int column) {
                    return column == 0 || column == 3;   // العلم والكمية بس
                }
            };
            additionsTable = new JTable(additionsModel);
            Ui.prepare(additionsTable);
            additionsTable.getColumnModel().getColumn(0).setPreferredWidth(35);
            additionsTable.getColumnModel().getColumn(1).setPreferredWidth(180);
            additionsTable.getColumnModel().getColumn(2).setPreferredWidth(80);
            additionsTable.getColumnModel().getColumn(3).setPreferredWidth(60);

            // ---------- التصنيفات ----------
            Map<Integer, String> categories = new LinkedHashMap<>();
            for (MenuItemRow item : menuItems) {
                categories.put(item.categoryId, item.categoryName);
            }
            for (Map.Entry<Integer, String> entry : categories.entrySet()) {
                categoryCombo.addItem(new CategoryOption(entry.getKey(), entry.getValue()));
            }
            categoryCombo.addActionListener(e -> fillItems());

            itemsTable.getSelectionModel().addListSelectionListener(e -> {
                if (!e.getValueIsAdjusting()) {
                    fillAdditions();
                }
            });

            // أي تغيير في الكمية أو الإضافات → نعيد حساب الإجمالي
            quantitySpinner.addChangeListener(e -> updateLineTotal());
            additionsModel.addTableModelListener(e -> updateLineTotal());

            // ---------- التخطيط ----------
            JLabel categoryLabel = new JLabel("التصنيف:");
            categoryLabel.setFont(Ui.FONT_BOLD);
            categoryLabel.setForeground(Ui.ESPRESSO_2);
            JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 0));
            topPanel.setOpaque(false);
            topPanel.add(categoryLabel);
            topPanel.add(categoryCombo);
            categoryCombo.setPreferredSize(new Dimension(220, 36));

            itemsHint.setForeground(Ui.MUTED);
            itemsHint.setFont(Ui.FONT_SMALL);
            additionsHint.setForeground(Ui.MUTED);
            additionsHint.setFont(Ui.FONT_SMALL);

            JPanel leftPanel = new JPanel(new BorderLayout(0, 8));
            leftPanel.setOpaque(false);
            leftPanel.add(topPanel, BorderLayout.NORTH);
            leftPanel.add(Ui.tableCard(new JScrollPane(itemsTable)), BorderLayout.CENTER);
            leftPanel.add(itemsHint, BorderLayout.SOUTH);

            JPanel rightPanel = new JPanel(new BorderLayout(0, 8));
            rightPanel.setOpaque(false);
            rightPanel.add(Ui.sectionLabel("الإضافات المسموحة مع الصنف"), BorderLayout.NORTH);
            rightPanel.add(Ui.tableCard(new JScrollPane(additionsTable)), BorderLayout.CENTER);
            rightPanel.add(additionsHint, BorderLayout.SOUTH);

            JPanel middle = new JPanel(new java.awt.GridLayout(1, 2, 14, 0));
            middle.setOpaque(false);
            middle.add(leftPanel);
            middle.add(rightPanel);

            JPanel bottomPanel = new JPanel(new GridBagLayout());
            bottomPanel.setOpaque(false);
            GridBagConstraints c = new GridBagConstraints();
            c.insets = new Insets(4, 6, 4, 6);
            c.anchor = GridBagConstraints.WEST;

            JLabel qtyLabel = new JLabel("الكمية:");
            qtyLabel.setFont(Ui.FONT_BOLD);
            qtyLabel.setForeground(Ui.ESPRESSO_2);
            JLabel notesLabel = new JLabel("ملاحظات:");
            notesLabel.setFont(Ui.FONT_BOLD);
            notesLabel.setForeground(Ui.ESPRESSO_2);

            c.gridx = 0; c.gridy = 0; bottomPanel.add(qtyLabel, c);
            c.gridx = 1;               bottomPanel.add(quantitySpinner, c);
            c.gridx = 2;               bottomPanel.add(notesLabel, c);
            c.gridx = 3;               bottomPanel.add(notesField, c);

            JButton okButton = Ui.primary("أضف للأوردر");
            JButton cancelButton = Ui.secondary("إلغاء");
            c.gridx = 4; c.gridy = 0; bottomPanel.add(okButton, c);
            c.gridx = 5;               bottomPanel.add(cancelButton, c);

            lineTotalLabel.setFont(new Font("Tahoma", Font.BOLD, 18));
            lineTotalLabel.setForeground(Ui.ESPRESSO);
            c.gridx = 0; c.gridy = 1; c.gridwidth = 6;
            c.insets = new Insets(12, 6, 4, 6);
            bottomPanel.add(lineTotalLabel, c);

            quantitySpinner.setPreferredSize(new Dimension(70, 34));

            JPanel header = new JPanel(new BorderLayout());
            header.setOpaque(false);
            header.add(Ui.screenHeader("إضافة صنف للأوردر رقم " + orderId,
                            "اختار التصنيف، واختار صنف أو أكتر (Ctrl أو Shift)، حدد الكمية والملاحظات، وعلّم على الإضافات اللي العميل طلبها."),
                    BorderLayout.CENTER);

            JPanel bottomCard = Ui.framed(new BorderLayout());
            bottomCard.add(bottomPanel, BorderLayout.CENTER);

            add(header, BorderLayout.NORTH);
            add(middle, BorderLayout.CENTER);
            add(bottomCard, BorderLayout.SOUTH);

            okButton.addActionListener(e -> onOk());
            cancelButton.addActionListener(e -> dispose());

            Ui.rtl(this);

            // أول تحميل
            if (categoryCombo.getItemCount() > 0) {
                categoryCombo.setSelectedIndex(0);
            }
            fillItems();
        }

        /** بتملا أصناف التصنيف المختار (المتاحة بس). */
        private void fillItems() {
            itemsModel.setRowCount(0);
            CategoryOption category = (CategoryOption) categoryCombo.getSelectedItem();
            if (category == null) {
                return;
            }
            int categoryId = category.getId();

            for (MenuItemRow item : menuItems) {
                if (item.categoryId == categoryId && item.available) {
                    itemsModel.addRow(new Object[]{
                            item.menuItemId,
                            item.name,
                            Ui.money(item.price)
                    });
                }
            }
            if (itemsModel.getRowCount() > 0) {
                itemsHint.setText(" ");
                itemsTable.setRowSelectionInterval(0, 0);
            } else {
                itemsHint.setText("مفيش أصناف متاحة في التصنيف ده (الصنف المتوقف مش بيظهر هنا).");
                additionsModel.setRowCount(0);
                updateLineTotal();
            }
        }

        /** بتملا إضافات الصنف المختار. */
        private void fillAdditions() {
            additionsModel.setRowCount(0);
            if (itemsTable.getSelectedRowCount() > 1) {
                additionsHint.setText("اخترت أكتر من صنف — الإضافات بتتطبق لما تختار صنف واحد بس.");
                updateLineTotal();
                return;
            }
            MenuItemRow item = selectedItem();
            if (item == null) {
                updateLineTotal();
                return;
            }
            List<AdditionRow> additions = menuAdditions.get(item.menuItemId);
            if (additions == null || additions.isEmpty()) {
                // الصنف ملوش إضافات: نعرض رسالة ونحسب الإجمالي على سعر الصنف بس
                additionsHint.setText("الصنف ده ملوش إضافات.");
                updateLineTotal();
                return;
            }
            additionsHint.setText(" ");
            for (AdditionRow addition : additions) {
                additionsModel.addRow(new Object[]{
                        Boolean.FALSE,
                        addition.name,
                        addition.price,
                        1
                });
            }
            updateLineTotal();
        }

        private MenuItemRow selectedItem() {
            int viewRow = itemsTable.getSelectedRow();
            if (viewRow < 0) {
                return null;
            }
            int row = itemsTable.convertRowIndexToModel(viewRow);
            int menuItemId = (Integer) itemsModel.getValueAt(row, 0);
            for (MenuItemRow item : menuItems) {
                if (item.menuItemId == menuItemId) {
                    return item;
                }
            }
            return null;
        }

        /** كل الأصناف المختارة في الجدول. */
        private List<MenuItemRow> selectedItems() {
            List<MenuItemRow> picked = new ArrayList<>();
            for (int viewRow : itemsTable.getSelectedRows()) {
                int row = itemsTable.convertRowIndexToModel(viewRow);
                int menuItemId = (Integer) itemsModel.getValueAt(row, 0);
                for (MenuItemRow item : menuItems) {
                    if (item.menuItemId == menuItemId) {
                        picked.add(item);
                        break;
                    }
                }
            }
            return picked;
        }

        /**
         * إجمالي السطر = سعر الصنف × الكمية + (سعر كل إضافة × كميتها).
         *
         * الإضافة بتتحسب بعددها هي مش بعدد الصنف: ده نفس اللي بيعمله
         * vw_OrderLine في حساب LineTotal، فالإجمالي اللي بيظهر هنا قبل الحفظ
         * هو نفسه اللي بيتسجل في الأوردر وبعدين في الفاتورة.
         * (قبل كده كان بيضرب الإضافات في كمية الصنف كمان، فلو الكمية ٢
         * والإضافة ١ كان الإجمالي المعروض أعلى من اللي بيتحفظ.)
         */
        private void updateLineTotal() {
            List<MenuItemRow> picked = selectedItems();
            if (picked.isEmpty()) {
                lineTotalLabel.setText("إجمالي السطر: 0.00 ج.م");
                return;
            }

            int quantityAll = (Integer) quantitySpinner.getValue();
            if (picked.size() > 1) {
                BigDecimal sum = BigDecimal.ZERO;
                for (MenuItemRow pickedItem : picked) {
                    sum = sum.add(pickedItem.price.multiply(BigDecimal.valueOf(quantityAll)));
                }
                lineTotalLabel.setText("إجمالي " + picked.size() + " أصناف: " + Ui.money(sum) + " ج.م");
                return;
            }

            MenuItemRow item = picked.get(0);
            int quantity = (Integer) quantitySpinner.getValue();

            // نفس معادلة vw_OrderLine بالحرف:
            //     Quantity * (Main_Price + مجموع(Extra_Price × كمية الإضافة))
            // يعني الإضافة بتتحسب على كل وحدة من الصنف (جبنة على كل كباب)،
            // والكمية بتضرب السطر كله في الآخر — عشان اللي بيتعرض هنا
            // يبقى هو نفسه اللي هيتحفظ واللي هيطلع في الفاتورة.
            BigDecimal unitPrice = item.price;
            for (int row = 0; row < additionsModel.getRowCount(); row++) {
                Object checked = additionsModel.getValueAt(row, 0);
                if (Boolean.TRUE.equals(checked)) {
                    BigDecimal price = (BigDecimal) additionsModel.getValueAt(row, 2);
                    unitPrice = unitPrice.add(price.multiply(BigDecimal.valueOf(quantityOf(row))));
                }
            }

            BigDecimal total = unitPrice.multiply(BigDecimal.valueOf(quantity));
            lineTotalLabel.setText("إجمالي السطر: " + Ui.money(total) + " ج.م");
        }

        /** كمية الإضافة في صف معيّن (لو المستخدم سابها فاضية نعتبرها 1). */
        private int quantityOf(int row) {
            Object value = additionsModel.getValueAt(row, 3);
            if (value instanceof Integer) {
                int qty = (Integer) value;
                return qty > 0 ? qty : 1;
            }
            return 1;
        }

        private void onOk() {
            // لو في خلية بتتعدل، لازم نقفلها الأول عشان القيمة تتسجل
            if (additionsTable.isEditing()) {
                additionsTable.getCellEditor().stopCellEditing();
            }

            List<MenuItemRow> picked = selectedItems();
            if (picked.isEmpty()) {
                Ui.error(this, "اختار صنف من القايمة الأول (تقدر تختار أكتر من واحد بـ Ctrl).");
                return;
            }

            int quantity = (Integer) quantitySpinner.getValue();
            String notes = notesField.getText().trim();

            results.clear();

            // أكتر من صنف: كل واحد بكمية السبنر، والإضافات بتتطبق على صنف واحد بس
            if (picked.size() > 1) {
                for (MenuItemRow pickedItem : picked) {
                    results.add(new NewLine(pickedItem.menuItemId, pickedItem.name, pickedItem.price,
                            quantity, notes, new ArrayList<>()));
                }
                dispose();
                return;
            }

            MenuItemRow item = picked.get(0);
            List<Pick> picks = new ArrayList<>();
            for (int row = 0; row < additionsModel.getRowCount(); row++) {
                if (Boolean.TRUE.equals(additionsModel.getValueAt(row, 0))) {
                    String name = String.valueOf(additionsModel.getValueAt(row, 1));
                    BigDecimal price = (BigDecimal) additionsModel.getValueAt(row, 2);

                    int additionId = 0;
                    List<AdditionRow> additions = menuAdditions.get(item.menuItemId);
                    if (additions != null) {
                        for (AdditionRow addition : additions) {
                            if (addition.name.equals(name)) {
                                additionId = addition.additionId;
                                break;
                            }
                        }
                    }
                    if (additionId > 0) {
                        picks.add(new Pick(additionId, quantityOf(row), price));
                    }
                }
            }

            results.add(new NewLine(item.menuItemId, item.name, item.price, quantity, notes, picks));
            dispose();
        }
    }

    // ============================================================
    //  صفوف البيانات (بتستخدم جوه الشاشة بس)
    // ============================================================

    private static class OrderRow {
        final int orderId;
        final Integer tableId;
        final boolean takeAway;
        final BigDecimal total;
        final String dateText;

        OrderRow(int orderId, Integer tableId, boolean takeAway, BigDecimal total, String dateText) {
            this.orderId = orderId;
            this.tableId = tableId;
            this.takeAway = takeAway;
            this.total = total;
            this.dateText = dateText;
        }

        @Override
        public String toString() {
            String place = takeAway ? "تيك أواي" : ("طرابيزة " + tableId);
            return "أوردر " + orderId + "  —  " + place + "  —  " + Ui.money(total) + " ج.م";
        }
    }

    private static class MenuItemRow {
        final int menuItemId;
        final String name;
        final BigDecimal price;
        final boolean available;
        final int categoryId;
        final String categoryName;

        MenuItemRow(int menuItemId, String name, BigDecimal price,
                    boolean available, int categoryId, String categoryName) {
            this.menuItemId = menuItemId;
            this.name = name;
            this.price = price;
            this.available = available;
            this.categoryId = categoryId;
            this.categoryName = categoryName;
        }
    }

    private static class AdditionRow {
        final int additionId;
        final String name;
        final BigDecimal price;

        AdditionRow(int additionId, String name, BigDecimal price) {
            this.additionId = additionId;
            this.name = name;
            this.price = price;
        }
    }

    /** سطر جديد بيتحفظ في الداتابيز. */
    private static class NewLine {
        final int menuItemId;
        final String itemName;
        final BigDecimal mainPrice;
        final int quantity;
        final String notes;
        final List<Pick> additions;

        NewLine(int menuItemId, String itemName, BigDecimal mainPrice,
                int quantity, String notes, List<Pick> additions) {
            this.menuItemId = menuItemId;
            this.itemName = itemName;
            this.mainPrice = mainPrice;
            this.quantity = quantity;
            this.notes = notes;
            this.additions = additions;
        }
    }

    /** إضافة مختارة على السطر. */
    private static class Pick {
        final int additionId;
        final int quantity;
        final BigDecimal price;

        Pick(int additionId, int quantity, BigDecimal price) {
            this.additionId = additionId;
            this.quantity = quantity;
            this.price = price;
        }
    }
}
