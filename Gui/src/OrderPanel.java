import java.awt.*;
import java.math.BigDecimal;
import java.sql.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

@SuppressWarnings("serial")
public final class OrderPanel extends JPanel implements RefreshablePanel {

    private static final String SQL_OPEN_ORDERS =
            "SELECT Order_id, Table_id, Customer_id, Employee_id, Is_take_away, Order_date, Total "
                    + "FROM dbo.vw_OpenOrder ORDER BY Order_date DESC";

    private static final String SQL_ORDER_HEADER =
            "SELECT Order_id, Status, Table_id, Is_take_away, Order_date "
                    + "FROM dbo.Orders WHERE Order_id = ?";

    private static final String SQL_LINES =
            "SELECT Order_id, MenuItem_id, MenuItem_name, Quantity, Main_Price, "
                    + "       ExtraTotal, LineTotal, Notes "
                    + "FROM dbo.vw_OrderLine WHERE Order_id = ? ORDER BY MenuItem_name";

    private static final String SQL_LINE_ADDITIONS =
            "SELECT oia.MenuItem_id, a.Name, oia.Quantity, oia.Extra_Price "
                    + "FROM dbo.OrderItemAddition AS oia "
                    + "JOIN dbo.Addition AS a ON a.Addition_id = oia.Addition_id "
                    + "WHERE oia.Order_id = ? ORDER BY a.Name";

    private static final String SQL_ORDER_TOTAL =
            "SELECT Total FROM dbo.vw_OrderTotal WHERE Order_id = ?";

    private static final String SQL_MENU =
            "SELECT mi.MenuItem_id, mi.Name, mi.MenuItem_price, mi.Is_available, "
                    + "       mi.Category_id, c.Name AS Category_name "
                    + "FROM dbo.MenuItem AS mi "
                    + "JOIN dbo.Category AS c ON c.Category_id = mi.Category_id "
                    + "ORDER BY c.Name, mi.Name";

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

    private int currentOrderId = -1;

    private String currentStatus = "";

    private int pendingOrderId = -1;

    private final List<MenuItemRow> menuItems = new ArrayList<>();
    private final Map<Integer, List<AdditionRow>> menuAdditions = new HashMap<>();

    private boolean updatingCombo = false;
    private boolean busy;
    private boolean refreshRequested;
    private long detailRequest;

    public OrderPanel(MainFrame main) {
        this.main = main;
        setLayout(new BorderLayout(0, 12));
        setBorder(BorderFactory.createEmptyBorder(18, 20, 12, 20));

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

        Ui.prepare(lineTable);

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

        Ui.rtl(this);
    }

    @Override
    public void refreshData() {
        if (busy) {
            refreshRequested = true;
            return;
        }
        detailRequest++;
        currentStatus = "";
        clearOrderDetails();
        setBusy(true);
        Ui.setStatus(statusLabel, "بيتم تحميل الأوردرات...", true);

        new SwingWorker<Object[], Void>() {

            @Override
            protected Object[] doInBackground() throws Exception {
                List<OrderRow> orders = new ArrayList<>();
                List<MenuItemRow> items = new ArrayList<>();
                Map<Integer, List<AdditionRow>> additions = new HashMap<>();

                try (Connection con = DBConnection.getConnection()) {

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
                    currentOrderId = -1;
                    currentStatus = "";
                    updatingCombo = true;
                    orderCombo.removeAllItems();
                    updatingCombo = false;
                    clearOrderDetails();
                    updateButtons();
                    Ui.setStatus(statusLabel, "مش قادر أحمّل الأوردرات", false);
                    Ui.error(OrderPanel.this, errorText(ex));
                }
            }
        }.execute();
    }

    private void loadOrderDetails(int orderId) {
        long request = ++detailRequest;
        currentOrderId = orderId;
        currentStatus = "";
        clearOrderDetails();
        updateButtons();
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
                if (request != detailRequest) {
                    return;
                }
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
                                line[0],
                                line[1],
                                line[2],
                                Ui.money((BigDecimal) line[3]),
                                line[7],
                                Ui.money((BigDecimal) line[5]),
                                line[6] == null ? "" : line[6]
                        });
                    }

                    String place = takeAway ? "تيك أواي" : ("طرابيزة " + tableId);
                    orderInfoLabel.setText("أوردر رقم " + orderId + "   —   " + place
                            + "   —   " + statusArabic(currentStatus)
                            + "   —   " + dateText);

                    orderInfoLabel.setForeground("Open".equals(currentStatus) ? Ui.GREEN
                            : ("Cancelled".equals(currentStatus) ? Ui.RED : Ui.ESPRESSO_2));

                    totalLabel.setText("الإجمالي: " + Ui.money(total) + " ج.م");

                    Ui.setStatus(statusLabel, "عدد الأصناف في الأوردر: " + lines.size(), true);
                    updateButtons();

                } catch (Exception ex) {
                    currentOrderId = -1;
                    currentStatus = "";
                    clearOrderDetails();
                    updateButtons();
                    Ui.setStatus(statusLabel, "مش قادر أحمّل تفاصيل الأوردر", false);
                    Ui.error(OrderPanel.this, errorText(ex));
                }
            }
        }.execute();
    }

    private void clearOrderDetails() {
        lineModel.setRowCount(0);
        orderInfoLabel.setText("مفيش تفاصيل أوردر معروضة");
        orderInfoLabel.setForeground(Ui.MUTED);
        totalLabel.setText("الإجمالي: 0.00 ج.م");
    }

    public void setPendingOrder(int orderId) {
        this.pendingOrderId = orderId;
    }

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

    private void saveLineRow(Connection con, NewLine line) throws Exception {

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

        runUpdate("UPDATE dbo.OrderItem SET Quantity = ? WHERE Order_id = ? AND MenuItem_id = ? "
                        + "AND EXISTS (SELECT 1 FROM dbo.Orders WHERE Order_id = ? AND Status = N'Open')",
                ps -> {
                    ps.setInt(1, newQuantity);
                    ps.setInt(2, currentOrderId);
                    ps.setInt(3, menuItemId);
                    ps.setInt(4, currentOrderId);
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

        runUpdate("DELETE FROM dbo.OrderItem WHERE Order_id = ? AND MenuItem_id = ? "
                        + "AND EXISTS (SELECT 1 FROM dbo.Orders WHERE Order_id = ? AND Status = N'Open')",
                ps -> {
                    ps.setInt(1, currentOrderId);
                    ps.setInt(2, menuItemId);
                    ps.setInt(3, currentOrderId);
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
                    if (ps.executeUpdate() == 0) {
                        throw new SQLException("الأوردر لم يعد مفتوحًا أو السطر لم يعد موجودًا. حدّث البيانات.");
                    }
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

                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (keys.next()) {
                            return keys.getInt(1);
                        }
                    }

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
        boolean editable = !busy && currentOrderId > 0 && "Open".equals(currentStatus);
        addItemButton.setEnabled(editable);
        editQuantityButton.setEnabled(editable);
        deleteLineButton.setEnabled(editable);
        confirmOrderButton.setEnabled(editable);
        cancelOrderButton.setEnabled(editable);
    }

    private void setBusy(boolean busy) {
        this.busy = busy;
        orderCombo.setEnabled(!busy);
        lineTable.setEnabled(!busy);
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
            if (refreshRequested) {
                refreshRequested = false;
                javax.swing.SwingUtilities.invokeLater(() -> {
                    if (pendingOrderId > 0) {
                        refreshData();
                    }
                });
            }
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

        private final List<NewLine> results = new ArrayList<>();

        AddItemDialog(int orderId) {
            super((java.awt.Frame) javax.swing.SwingUtilities.getWindowAncestor(OrderPanel.this),
                    "إضافة صنف للأوردر رقم " + orderId, true);
            setLayout(new BorderLayout(0, 12));
            setSize(940, 620);
            setLocationRelativeTo(OrderPanel.this);
            getContentPane().setBackground(Ui.CREAM);
            getRootPane().setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));

            Ui.prepare(itemsTable);

            itemsTable.setSelectionMode(javax.swing.ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
            itemsTable.getColumnModel().getColumn(0).setPreferredWidth(50);
            itemsTable.getColumnModel().getColumn(1).setPreferredWidth(220);
            itemsTable.getColumnModel().getColumn(2).setPreferredWidth(90);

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
                    return column == 0 || column == 3;
                }
            };
            additionsTable = new JTable(additionsModel);
            Ui.prepare(additionsTable);
            additionsTable.getColumnModel().getColumn(0).setPreferredWidth(35);
            additionsTable.getColumnModel().getColumn(1).setPreferredWidth(180);
            additionsTable.getColumnModel().getColumn(2).setPreferredWidth(80);
            additionsTable.getColumnModel().getColumn(3).setPreferredWidth(60);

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

            quantitySpinner.addChangeListener(e -> updateLineTotal());
            additionsModel.addTableModelListener(e -> updateLineTotal());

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

            JPanel header = new JPanel(new BorderLayout());
            header.setOpaque(false);
            header.add(Ui.screenHeader("إضافة صنف للأوردر رقم " + orderId,
                            "اختار التصنيف، واختار صنف أو أكتر (Ctrl أو Shift)، حدد الكمية والملاحظات، وعلّم على الإضافات اللي العميل طلبها."),
                    BorderLayout.CENTER);

            add(header, BorderLayout.NORTH);
            add(middle, BorderLayout.CENTER);
            add(buildItemControls(), BorderLayout.SOUTH);

            Ui.rtl(this);

            if (categoryCombo.getItemCount() > 0) {
                categoryCombo.setSelectedIndex(0);
            }
            fillItems();
        }

        private JPanel buildItemControls() {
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

            okButton.addActionListener(e -> onOk());
            cancelButton.addActionListener(e -> dispose());

            JPanel card = Ui.framed(new BorderLayout());
            card.add(bottomPanel, BorderLayout.CENTER);
            return card;
        }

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

        private int quantityOf(int row) {
            Object value = additionsModel.getValueAt(row, 3);
            if (value instanceof Integer) {
                int qty = (Integer) value;
                return qty > 0 ? qty : 1;
            }
            return 1;
        }

        private void onOk() {

            if (additionsTable.isEditing()) {
                if (!additionsTable.getCellEditor().stopCellEditing()) {
                    return;
                }
            }
            try {
                quantitySpinner.commitEdit();
            } catch (java.text.ParseException ex) {
                Ui.error(this, "الكمية لازم تكون رقم صحيح من 1 إلى 99.");
                return;
            }

            List<MenuItemRow> picked = selectedItems();
            if (picked.isEmpty()) {
                Ui.error(this, "اختار صنف من القايمة الأول (تقدر تختار أكتر من واحد بـ Ctrl).");
                return;
            }

            int quantity = (Integer) quantitySpinner.getValue();
            String notes = notesField.getText().trim();

            results.clear();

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
            List<AdditionRow> additions = menuAdditions.get(item.menuItemId);
            for (int row = 0; row < additionsModel.getRowCount(); row++) {
                if (Boolean.TRUE.equals(additionsModel.getValueAt(row, 0))) {
                    Object quantityValue = additionsModel.getValueAt(row, 3);
                    if (!(quantityValue instanceof Integer) || (Integer) quantityValue < 1) {
                        Ui.error(this, "كمية الإضافة لازم تكون رقم صحيح أكبر من صفر.");
                        return;
                    }
                    AdditionRow addition = additions.get(row);
                    picks.add(new Pick(addition.additionId, (Integer) quantityValue, addition.price));
                }
            }

            results.add(new NewLine(item.menuItemId, item.name, item.price, quantity, notes, picks));
            dispose();
        }
    }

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
