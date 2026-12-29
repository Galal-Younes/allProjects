import java.awt.*;
import java.awt.event.*;
import java.math.BigDecimal;
import java.sql.*;
import java.text.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

@SuppressWarnings("serial")
public final class PaymentPanel extends JPanel implements RefreshablePanel {

    private static final String SQL_OPEN_ORDERS =
            "SELECT o.Order_id, o.Table_id, o.Is_take_away, o.Order_date, o.Total, "
                    + "       e.Name AS Employee_name "
                    + "FROM dbo.vw_OpenOrder AS o "
                    + "JOIN dbo.Employee AS e ON e.Employee_id = o.Employee_id "
                    + "ORDER BY o.Order_date";

    private static final String SQL_LINES =
            "SELECT MenuItem_id, MenuItem_name, Quantity, Main_Price, LineTotal, Notes "
                    + "FROM dbo.vw_OrderLine WHERE Order_id = ? ORDER BY MenuItem_name";

    private static final String SQL_TOTAL =
            "SELECT Total FROM dbo.vw_OrderTotal WHERE Order_id = ?";

    private static final String SQL_ADDITIONS =
            "SELECT oia.MenuItem_id, a.Name, oia.Quantity, oia.Extra_Price "
                    + "FROM dbo.OrderItemAddition AS oia "
                    + "JOIN dbo.Addition AS a ON a.Addition_id = oia.Addition_id "
                    + "WHERE oia.Order_id = ? ORDER BY a.Name";

    private final MainFrame main;

    private final DefaultTableModel orderModel = new DefaultTableModel(
            new String[]{"رقم الأوردر", "الطرابيزة", "النوع", "الموظف", "التاريخ", "الإجمالي"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable orderTable = new JTable(orderModel);

    private final DefaultTableModel lineModel = new DefaultTableModel(
            new String[]{"الصنف", "الكمية", "سعر الوحدة", "إجمالي السطر"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable lineTable = new JTable(lineModel);

    private final JComboBox<String> methodCombo = new JComboBox<>(
            new String[]{"نقدي (Cash)", "كارت (Card)"});

    private final JLabel totalLabel = new JLabel("الإجمالي: 0.00 ج.م");
    private final JLabel statusLabel = new JLabel(" ");
    private final JButton refreshButton = Ui.ghost("تحديث");
    private final JButton payButton = Ui.primary("تحصيل الدفع");

    private int currentOrderId = -1;
    private int pendingOrderId = -1;
    private boolean updatingTable = false;
    private boolean busy;
    private boolean refreshRequested;
    private long detailRequest;

    public PaymentPanel(MainFrame main) {
        this.main = main;
        setLayout(new BorderLayout(0, 12));
        setBorder(BorderFactory.createEmptyBorder(18, 20, 12, 20));

        Ui.prepare(orderTable);
        orderTable.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        orderTable.getColumnModel().getColumn(0).setPreferredWidth(95);
        orderTable.getColumnModel().getColumn(1).setPreferredWidth(85);
        orderTable.getColumnModel().getColumn(2).setPreferredWidth(85);
        orderTable.getColumnModel().getColumn(3).setPreferredWidth(140);
        orderTable.getColumnModel().getColumn(4).setPreferredWidth(140);
        orderTable.getColumnModel().getColumn(5).setPreferredWidth(110);
        orderTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !updatingTable) {
                loadOrderLines(selectedOrderId());
            }
        });
        orderTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    loadOrderLines(selectedOrderId());
                }
            }
        });

        Ui.prepare(lineTable);
        lineTable.getColumnModel().getColumn(0).setPreferredWidth(200);
        lineTable.getColumnModel().getColumn(1).setPreferredWidth(70);
        lineTable.getColumnModel().getColumn(2).setPreferredWidth(100);
        lineTable.getColumnModel().getColumn(3).setPreferredWidth(110);

        JPanel left = Ui.framed(new BorderLayout(0, 8));
        left.add(Ui.sectionLabel("الأوردرات المفتوحة"), BorderLayout.NORTH);
        left.add(Ui.tableCard(new JScrollPane(orderTable)), BorderLayout.CENTER);

        JPanel right = Ui.framed(new BorderLayout(0, 8));
        right.add(Ui.sectionLabel("تفاصيل الأوردر المختار"), BorderLayout.NORTH);
        right.add(Ui.tableCard(new JScrollPane(lineTable)), BorderLayout.CENTER);

        JPanel center = new JPanel(new java.awt.GridBagLayout());
        center.setOpaque(false);
        java.awt.GridBagConstraints gc = new java.awt.GridBagConstraints();
        gc.gridx = 0; gc.gridy = 0; gc.weightx = 1; gc.weighty = 0.5;
        gc.fill = java.awt.GridBagConstraints.BOTH;
        gc.insets = new java.awt.Insets(0, 0, 7, 0);
        center.add(left, gc);
        gc.gridy = 1; gc.weighty = 0.5;
        gc.insets = new java.awt.Insets(7, 0, 0, 0);
        center.add(right, gc);

        totalLabel.setFont(new Font("Tahoma", Font.BOLD, 20));
        totalLabel.setForeground(Ui.ESPRESSO);
        totalLabel.setBorder(BorderFactory.createEmptyBorder(2, 6, 2, 6));

        JLabel methodLabel = new JLabel("طريقة الدفع:");
        methodLabel.setFont(Ui.FONT_BOLD);
        methodLabel.setForeground(Ui.ESPRESSO_2);

        methodCombo.setPreferredSize(new Dimension(170, 38));

        JPanel payRow = Ui.toolbar(methodLabel, methodCombo, Ui.separator(), payButton, refreshButton);

        JPanel payCard = Ui.framed(new BorderLayout(0, 10));
        payCard.add(payRow, BorderLayout.CENTER);
        payCard.add(Ui.highlight(totalLabel), BorderLayout.EAST);

        Ui.statusLine(statusLabel);

        JPanel south = new JPanel(new BorderLayout(0, 6));
        south.setOpaque(false);
        south.add(payCard, BorderLayout.NORTH);
        south.add(statusLabel, BorderLayout.SOUTH);

        JPanel top = new JPanel(new BorderLayout(0, 10));
        top.setOpaque(false);
        top.add(Ui.screenHeader("الدفع",
                        "اختار أوردر من القايمة، راجع أصنافه، وبعدين حصّل الدفع واطبع الفاتورة."),
                BorderLayout.CENTER);

        add(top, BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);
        add(south, BorderLayout.SOUTH);

        refreshButton.addActionListener(e -> refreshData());
        payButton.addActionListener(e -> pay());
        updateButtons();

        Ui.rtl(this);
    }

    public void setPendingOrder(int orderId) {
        this.pendingOrderId = orderId;
    }

    @Override
    public void refreshData() {
        if (busy) {
            refreshRequested = true;
            return;
        }
        detailRequest++;
        clearOrderLines();
        setBusy(true);
        Ui.setStatus(statusLabel, "بيتم تحميل الأوردرات...", true);

        new SwingWorker<List<Object[]>, Void>() {

            @Override
            protected List<Object[]> doInBackground() throws Exception {
                List<Object[]> rows = new ArrayList<>();

                try (Connection con = DBConnection.getConnection();
                     PreparedStatement ps = con.prepareStatement(SQL_OPEN_ORDERS);
                     ResultSet rs = ps.executeQuery()) {

                    while (rs.next()) {
                        Integer tableId = (Integer) rs.getObject("Table_id");
                        boolean takeAway = rs.getBoolean("Is_take_away");
                        rows.add(new Object[]{
                                rs.getInt("Order_id"),
                                takeAway ? "-" : String.valueOf(tableId),
                                takeAway ? "تيك أواي" : "صالة",
                                rs.getString("Employee_name"),
                                formatDate(rs.getTimestamp("Order_date")),
                                rs.getBigDecimal("Total")
                        });
                    }
                }
                return rows;
            }

            @Override
            protected void done() {
                setBusy(false);
                try {
                    List<Object[]> rows = get();
                    updatingTable = true;
                    orderModel.setRowCount(0);
                    for (Object[] row : rows) {
                        orderModel.addRow(new Object[]{
                                row[0], row[1], row[2], row[3], row[4],
                                Ui.money((BigDecimal) row[5])
                        });
                    }
                    updatingTable = false;

                    Ui.setStatus(statusLabel, "عدد الأوردرات المفتوحة: " + rows.size(), true);

                    int wanted = pendingOrderId > 0 ? pendingOrderId : currentOrderId;
                    pendingOrderId = -1;

                    int rowToSelect = -1;
                    for (int i = 0; i < orderModel.getRowCount(); i++) {
                        int id = (Integer) orderModel.getValueAt(i, 0);
                        if (id == wanted) {
                            rowToSelect = i;
                            break;
                        }
                    }
                    if (rowToSelect < 0 && orderModel.getRowCount() > 0) {
                        rowToSelect = 0;
                    }
                    if (rowToSelect >= 0) {

                        int viewRow = orderTable.convertRowIndexToView(rowToSelect);
                        if (viewRow >= 0) {
                            updatingTable = true;
                            orderTable.setRowSelectionInterval(viewRow, viewRow);
                            updatingTable = false;
                        }
                        loadOrderLines((Integer) orderModel.getValueAt(rowToSelect, 0));
                    } else {
                        currentOrderId = -1;
                        lineModel.setRowCount(0);
                        totalLabel.setText("الإجمالي: 0.00 ج.م");
                        updateButtons();
                    }

                } catch (Exception ex) {
                    updatingTable = true;
                    orderModel.setRowCount(0);
                    updatingTable = false;
                    clearOrderLines();
                    Ui.setStatus(statusLabel, "مش قادر أحمّل الأوردرات", false);
                    Ui.error(PaymentPanel.this, errorText(ex));
                }
            }
        }.execute();
    }

    private void loadOrderLines(int orderId) {
        long request = ++detailRequest;
        clearOrderLines();
        if (orderId <= 0) {
            return;
        }
        Ui.setStatus(statusLabel, "بيتم تحميل تفاصيل الأوردر...", true);

        new SwingWorker<Object[], Void>() {

            @Override
            protected Object[] doInBackground() throws Exception {
                List<Object[]> lines = new ArrayList<>();
                BigDecimal total = BigDecimal.ZERO;

                try (Connection con = DBConnection.getConnection()) {
                    try (PreparedStatement ps = con.prepareStatement(SQL_LINES)) {
                        ps.setInt(1, orderId);
                        try (ResultSet rs = ps.executeQuery()) {
                            while (rs.next()) {
                                lines.add(new Object[]{
                                        rs.getString("MenuItem_name"),
                                        rs.getInt("Quantity"),
                                        rs.getBigDecimal("Main_Price"),
                                        rs.getBigDecimal("LineTotal")
                                });
                            }
                        }
                    }
                    try (PreparedStatement ps = con.prepareStatement(SQL_TOTAL)) {
                        ps.setInt(1, orderId);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (rs.next()) {
                                total = rs.getBigDecimal("Total");
                            }
                        }
                    }
                }
                return new Object[]{lines, total};
            }

            @Override
            @SuppressWarnings("unchecked")
            protected void done() {
                if (request != detailRequest) {
                    return;
                }
                try {
                    Object[] result = get();
                    List<Object[]> lines = (List<Object[]>) result[0];
                    BigDecimal total = (BigDecimal) result[1];

                    currentOrderId = orderId;
                    lineModel.setRowCount(0);
                    for (Object[] line : lines) {
                        lineModel.addRow(new Object[]{
                                line[0],
                                line[1],
                                Ui.money((BigDecimal) line[2]),
                                Ui.money((BigDecimal) line[3])
                        });
                    }
                    totalLabel.setText("الإجمالي: " + Ui.money(total) + " ج.م");
                    Ui.setStatus(statusLabel, "تم تحميل تفاصيل الأوردر رقم " + orderId, true);
                    updateButtons();

                } catch (Exception ex) {
                    clearOrderLines();
                    Ui.setStatus(statusLabel, "مش قادر أحمّل تفاصيل الأوردر", false);
                    Ui.error(PaymentPanel.this, errorText(ex));
                }
            }
        }.execute();
    }

    private void clearOrderLines() {
        currentOrderId = -1;
        lineModel.setRowCount(0);
        totalLabel.setText("الإجمالي: 0.00 ج.م");
        updateButtons();
    }

    private void pay() {
        if (currentOrderId <= 0) {
            Ui.error(this, "اختار أوردر من الجدول الأول.");
            return;
        }
        if (lineModel.getRowCount() == 0) {
            Ui.error(this, "الأوردر فاضي (مفيش أصناف). ضيف أصناف من شاشة الأوردر الأول.");
            return;
        }

        final int orderId = currentOrderId;
        String method = methodCombo.getSelectedIndex() == 0 ? "Cash" : "Card";
        String methodArabic = methodCombo.getSelectedIndex() == 0 ? "نقدي" : "كارت";

        if (!Ui.confirm(this, "تحصيل الدفع للأوردر رقم " + orderId + "؟\n\n"
                + totalLabel.getText() + "\nطريقة الدفع: " + methodArabic)) {
            return;
        }

        setBusy(true);
        Ui.setStatus(statusLabel, "بيتم تسجيل الدفع...", true);

        new SwingWorker<String, Void>() {
            private boolean committed;

            @Override
            protected String doInBackground() throws Exception {
                try (Connection con = DBConnection.getConnection()) {
                    con.setAutoCommit(false);
                    try {

                        BigDecimal amount = BigDecimal.ZERO;
                        try (PreparedStatement ps = con.prepareStatement(SQL_TOTAL)) {
                            ps.setInt(1, orderId);
                            try (ResultSet rs = ps.executeQuery()) {
                                if (!rs.next()) {
                                    throw new SQLException("الأوردر فاضي، مفيش إجمالي يتدفع.");
                                }
                                amount = rs.getBigDecimal("Total");
                            }
                        }
                        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
                            throw new SQLException("إجمالي الأوردر صفر، مفيش حاجة تتدفع.");
                        }

                        try (PreparedStatement ps = con.prepareStatement(
                                "INSERT INTO dbo.Payment (Order_id, Payment_no, Method, Amount, Employee_id) "
                                        + "VALUES (?, 1, ?, ?, ?)")) {
                            ps.setInt(1, orderId);
                            ps.setString(2, method);
                            ps.setBigDecimal(3, amount);
                            ps.setInt(4, main.getEmployeeId());
                            ps.executeUpdate();
                        }

                        try (PreparedStatement ps = con.prepareStatement(
                                "UPDATE dbo.Orders SET Status = N'Paid' "
                                        + "WHERE Order_id = ? AND Status = N'Open'")) {
                            ps.setInt(1, orderId);
                            int updated = ps.executeUpdate();
                            if (updated == 0) {
                                throw new SQLException("الأوردر مش مفتوح (يمكن اتدفع قبل كده).");
                            }
                        }

                    } catch (Exception ex) {
                        con.rollback();
                        throw ex;
                    }
                    con.commit();
                    committed = true;
                    try {
                        return buildInvoiceHtml(con, orderId, methodArabic);
                    } catch (SQLException ex) {

                        return null;
                    }
                }
            }

            @Override
            protected void done() {
                setBusy(false);
                try {
                    String invoice = get();
                    Ui.setStatus(statusLabel, "تم تحصيل الدفع للأوردر رقم " + orderId, true);
                    clearOrderLines();
                    if (invoice == null) {
                        Ui.info(PaymentPanel.this, "تم تسجيل الدفع، لكن تعذر عرض الفاتورة.");
                    } else {
                        new InvoiceDialog(invoice, orderId).setVisible(true);
                    }
                    refreshData();

                } catch (Exception ex) {
                    if (committed) {
                        clearOrderLines();
                        Ui.info(PaymentPanel.this, "تم تسجيل الدفع، لكن تعذر عرض الفاتورة.");
                        refreshData();
                        return;
                    }
                    Ui.setStatus(statusLabel, "الدفع ماتمّش", false);
                    Ui.error(PaymentPanel.this, errorText(ex));
                }
            }
        }.execute();
    }

    // ==================== الفاتورة ====================
    // الفاتورة بقت بتتبني HTML وتتعرض في JEditorPane، عشان العربي يترسم صح من اليمين
    // للشمال والأعمدة تتصف مع بعضها، بدل النص العادي اللي كان بيتلخبط في الـJTextArea.

    /** سطر في الفاتورة: صنف أو إضافة. */
    private static final class InvoiceLine {

        final int menuItemId;
        final String name;
        final int quantity;
        final BigDecimal price;
        final BigDecimal lineTotal;
        final String notes;

        InvoiceLine(int menuItemId, String name, int quantity,
                    BigDecimal price, BigDecimal lineTotal, String notes) {
            this.menuItemId = menuItemId;
            this.name = name;
            this.quantity = quantity;
            this.price = price;
            this.lineTotal = lineTotal;
            this.notes = notes;
        }
    }

    /** كل اللي الفاتورة محتاجاه، بيتلم من الداتابيز الأول وبعدين بيترسم. */
    private static final class InvoiceData {

        int orderId;
        String dateText = "";
        String placeText = "";
        String employeeName = "";
        String methodArabic = "";
        BigDecimal total = BigDecimal.ZERO;
        final List<InvoiceLine> items = new ArrayList<>();
        final List<InvoiceLine> additions = new ArrayList<>();
    }

    private static final String RESTAURANT_NAME = "نظام إدارة المطعم";

    private String buildInvoiceHtml(Connection con, int orderId, String methodArabic) throws SQLException {
        InvoiceData data = new InvoiceData();
        data.orderId = orderId;
        data.methodArabic = methodArabic;

        try (PreparedStatement ps = con.prepareStatement(
                "SELECT o.Order_id, o.Table_id, o.Is_take_away, o.Order_date, "
                        + "       e.Name AS Employee_name, p.Amount "
                        + "FROM dbo.Orders AS o "
                        + "JOIN dbo.Employee AS e ON e.Employee_id = o.Employee_id "
                        + "JOIN dbo.Payment AS p ON p.Order_id = o.Order_id "
                        + "WHERE o.Order_id = ?")) {
            ps.setInt(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    data.dateText = formatDate(rs.getTimestamp("Order_date"));
                    Integer tableId = (Integer) rs.getObject("Table_id");
                    boolean takeAway = rs.getBoolean("Is_take_away");
                    data.placeText = takeAway ? "تيك أواي" : ("طرابيزة " + tableId);
                    data.employeeName = rs.getString("Employee_name");
                    data.total = rs.getBigDecimal("Amount");
                }
            }
        }

        // الأصناف: الاسم والكمية وسعر الوحدة وإجمالي السطر، وملاحظات الصنف لو موجودة
        try (PreparedStatement ps = con.prepareStatement(SQL_LINES)) {
            ps.setInt(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    data.items.add(new InvoiceLine(
                            rs.getInt("MenuItem_id"),
                            rs.getString("MenuItem_name"),
                            rs.getInt("Quantity"),
                            rs.getBigDecimal("Main_Price"),
                            rs.getBigDecimal("LineTotal"),
                            rs.getString("Notes")));
                }
            }
        }

        // الإضافات: كل إضافة معاها MenuItem_id بتاع الصنف اللي هي راكبة عليه
        try (PreparedStatement ps = con.prepareStatement(SQL_ADDITIONS)) {
            ps.setInt(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    data.additions.add(new InvoiceLine(
                            rs.getInt("MenuItem_id"),
                            rs.getString("Name"),
                            rs.getInt("Quantity"),
                            rs.getBigDecimal("Extra_Price"),
                            null,
                            null));
                }
            }
        }

        return invoiceHtml(data);
    }

    /**
     * بيرسم الفاتورة HTML. Swing بيفهم جزء من الـCSS بس، فالشكل مبني على جداول
     * وألوان خلفية وخطوط رفيعة، وكل الأعمدة مكتوبة بالترتيب اللي بتظهر بيه فعلًا.
     */
    private static String invoiceHtml(InvoiceData data) {
        StringBuilder html = new StringBuilder(2048);
        html.append("<html dir=\"rtl\"><head><style type=\"text/css\">\n");
        html.append("body { font-family: '").append(INVOICE_FONT)
                .append("'; font-size: 9pt; color: ").append(hex(Ui.ESPRESSO)).append("; }\n");
        html.append(".name  { font-size: 17pt; font-weight: bold; color: ").append(hex(Ui.CREAM)).append("; }\n");
        html.append(".num   { font-size: 11pt; font-weight: bold; color: ").append(hex(Ui.GOLD)).append("; }\n");
        html.append(".label { font-size: 8pt; color: ").append(hex(Ui.ESPRESSO_2)).append("; }\n");
        html.append(".head  { font-size: 8pt; font-weight: bold; color: ").append(hex(Ui.ESPRESSO)).append("; }\n");
        html.append(".add   { font-size: 8pt; color: ").append(hex(Ui.ESPRESSO_2)).append("; }\n");
        html.append(".note  { font-size: 8pt; color: ").append(hex(Ui.MUTED)).append("; }\n");
        html.append(".total { font-size: 12pt; font-weight: bold; color: ").append(hex(Ui.ESPRESSO)).append("; }\n");
        html.append(".foot  { font-size: 10pt; color: ").append(hex(Ui.MUTED)).append("; }\n");
        html.append("</style></head><body>\n");

        // شريط ذهبي فوق، وبعده هيدر بني محمّص فيه اسم المطعم ورقم الفاتورة
        html.append(rule(Ui.GOLD, 2));
        html.append("<table width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" bgcolor=\"")
                .append(hex(Ui.ESPRESSO)).append("\">\n");
        html.append("<tr><td align=\"center\" style=\"padding: 12px 12px 2px 12px\"><span class=\"name\">")
                .append(htmlText(RESTAURANT_NAME)).append("</span></td></tr>\n");
        html.append("<tr><td align=\"center\" style=\"padding: 0px 12px 10px 12px\"><span class=\"num\">فاتورة رقم ")
                .append(data.orderId).append("</span></td></tr>\n");
        html.append("</table>\n");
        html.append(rule(Ui.GOLD, 1));

        // التاريخ والمكان والموظف في شريط واحد: الاسم على اليمين والقيمة على شماله
        html.append("<table width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" bgcolor=\"")
                .append(hex(Ui.GOLD_SOFT)).append("\">\n");
        // الخلايا بتترسم من الشمال لليمين، فالتاريخ مكتوب في الآخر عشان يطلع على اليمين
        html.append("<tr>\n");
        html.append("<td width=\"28%\" align=\"right\" style=\"padding: 11px 10px 11px 0px\">\n");
        metaPair(html, "الموظف", data.employeeName);
        html.append("</td>\n");
        html.append("<td width=\"28%\" align=\"right\" style=\"padding: 11px 10px 11px 0px\">\n");
        metaPair(html, "المكان", data.placeText);
        html.append("</td>\n");
        html.append("<td width=\"44%\" align=\"right\" style=\"padding: 11px 16px 11px 0px\">\n");
        metaPair(html, "التاريخ", data.dateText);
        html.append("</td>\n");
        html.append("</tr>\n</table>\n");
        html.append(rule(Ui.LINE, 1));

        // رأس جدول الأصناف: الصنف على اليمين، وبعده الكمية والسعر، والإجمالي على الشمال
        html.append("<table width=\"100%\" cellspacing=\"0\" cellpadding=\"6\" bgcolor=\"")
                .append(hex(Ui.SAND)).append("\">\n");
        html.append("<tr>")
                .append("<td width=\"20%\" align=\"left\"><span class=\"head\">الإجمالي</span></td>")
                .append("<td width=\"20%\" align=\"center\"><span class=\"head\">السعر</span></td>")
                .append("<td width=\"12%\" align=\"center\"><span class=\"head\">الكمية</span></td>")
                .append("<td width=\"48%\" align=\"right\"><span class=\"head\">الصنف</span></td>")
                .append("</tr>\n");
        html.append("</table>\n");

        // سطور الأصناف: صف بلون وصف بلون تاني، وتحت كل صنف إضافاته وملاحظاته
        html.append("<table width=\"100%\" cellspacing=\"0\" cellpadding=\"8\">\n");
        int row = 0;
        for (InvoiceLine item : data.items) {
            String background = (row % 2 == 0) ? hex(Ui.SURFACE) : hex(Ui.ROW_ALT);
            html.append("<tr bgcolor=\"").append(background).append("\">")
                    .append("<td width=\"20%\" align=\"left\">").append(Ui.money(item.lineTotal)).append("</td>")
                    .append("<td width=\"20%\" align=\"center\">").append(Ui.money(item.price)).append("</td>")
                    .append("<td width=\"12%\" align=\"center\">").append(item.quantity).append("</td>")
                    .append("<td width=\"48%\" align=\"right\">").append(htmlText(item.name)).append("</td>")
                    .append("</tr>\n");

            // الإضافات: متزحزة تحت الصنف وعليها علامة زائد
            for (InvoiceLine addition : additionsOf(data, item.menuItemId)) {
                html.append(additionRow(background, addition));
            }

            // الملاحظات في سطر أصغر ولون رمادي دافي
            if (item.notes != null && !item.notes.isEmpty()) {
                html.append("<tr bgcolor=\"").append(background).append("\">")
                        .append("<td colspan=\"4\" align=\"right\"><span class=\"note\">")
                        .append("&nbsp;&nbsp;&nbsp;&nbsp;ملاحظات: ").append(htmlText(item.notes))
                        .append("</span></td></tr>\n");
            }
            row++;
        }

        // أي إضافة مش لاقية الصنف بتاعها (مش المفروض تحصل) بتتعرض برضه عشان متضيعش
        for (InvoiceLine addition : looseAdditions(data)) {
            html.append(additionRow(hex(Ui.SURFACE), addition));
        }
        html.append("</table>\n");
        html.append(rule(Ui.LINE, 1));

        // الإجماليات: بلوك صغير متسند على اليمين فوق خلفية ذهبية فاتحة
        html.append("<table width=\"100%\" cellspacing=\"0\" cellpadding=\"0\"><tr>")
                .append("<td align=\"right\" style=\"padding: 10px 16px 10px 16px\">\n");
        html.append("<table width=\"340\" cellspacing=\"0\" cellpadding=\"6\" bgcolor=\"")
                .append(hex(Ui.GOLD_SOFT)).append("\">\n");
        totalRow(html, "عدد الأصناف", String.valueOf(data.items.size()), false);
        totalRow(html, "الإجمالي", Ui.money(data.total) + " ج.م", true);
        totalRow(html, "طريقة الدفع", data.methodArabic, false);
        html.append("</table>\n");
        html.append("</td></tr></table>\n");
        html.append(rule(Ui.GOLD, 1));

        // تذييل الفاتورة
        html.append("<table width=\"100%\" cellspacing=\"0\" cellpadding=\"0\"><tr>")
                .append("<td align=\"center\" style=\"padding: 14px 0px 6px 0px\">")
                .append("<span class=\"foot\">شكرًا لزيارتكم</span></td></tr></table>\n");
        html.append("</body></html>");

        return html.toString();
    }

    /** زوج اسم/قيمة في سطر واحد: الاسم على اليمين والقيمة على شماله. */
    private static void metaPair(StringBuilder html, String label, String value) {
        html.append("<span class=\"label\">").append(label).append("</span>")
                .append("&nbsp;&nbsp;&nbsp;").append(htmlText(value));
    }

    /** سطر من سطور الإجماليات، والإجمالي نفسه بيتكتب بخط أكبر وأتقل. */
    private static void totalRow(StringBuilder html, String label, String value, boolean strong) {
        html.append("<tr><td align=\"left\"><span class=\"").append(strong ? "total" : "")
                .append("\">").append(htmlText(value)).append("</span></td>")
                .append("<td align=\"right\"><span class=\"").append(strong ? "total" : "label")
                .append("\">").append(label).append("</span></td></tr>\n");
    }

    /** سطر إضافة: متزحزح تحت الصنف وعليه علامة زائد. */
    private static String additionRow(String background, InvoiceLine addition) {
        return "<tr bgcolor=\"" + background + "\">"
                + "<td align=\"left\"></td><td align=\"center\"></td><td align=\"center\"></td>"
                + "<td align=\"right\"><span class=\"add\">&nbsp;&nbsp;&nbsp;&nbsp;+ "
                + htmlText(addition.name) + " × " + addition.quantity
                + " &nbsp;" + Ui.money(addition.price) + " ج.م</span></td></tr>\n";
    }

    /** الإضافات اللي راكبة على صنف معين. */
    private static List<InvoiceLine> additionsOf(InvoiceData data, int menuItemId) {
        List<InvoiceLine> matches = new ArrayList<>();
        for (InvoiceLine addition : data.additions) {
            if (addition.menuItemId == menuItemId) {
                matches.add(addition);
            }
        }
        return matches;
    }

    /** الإضافات اللي مفيش صنف مطابق ليها، عشان تتعرض في الآخر ومتضيعش. */
    private static List<InvoiceLine> looseAdditions(InvoiceData data) {
        List<InvoiceLine> loose = new ArrayList<>();
        for (InvoiceLine addition : data.additions) {
            boolean found = false;
            for (InvoiceLine item : data.items) {
                if (item.menuItemId == addition.menuItemId) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                loose.add(addition);
            }
        }
        return loose;
    }

    /**
     * خط أفقي رفيع: خلية خلفيتها اللون المطلوب وجواها مسافة بخط صغير جدًا.
     * (خاصية height على خلية فاضية بيتجاهلها Swing، ووسم الخط الأفقي بيتجاهل اللون،
     * فالحجم هنا هو حجم خط المسافة: 1pt بيرسم خط تخينه 2 بكسل.)
     */
    private static String rule(Color color, int size) {
        return "<table width=\"100%\" cellspacing=\"0\" cellpadding=\"0\"><tr><td bgcolor=\""
                + hex(color) + "\"><span style=\"font-size: " + size + "pt\">&nbsp;</span></td></tr></table>\n";
    }

    /** اللون بصيغة HTML. */
    private static String hex(Color color) {
        return String.format("#%02X%02X%02X", color.getRed(), color.getGreen(), color.getBlue());
    }

    /** تهريب النصوص اللي جاية من الداتابيز عشان تتعرض زي ما هي. */
    private static String htmlText(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder safe = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '&':
                    safe.append("&amp;");
                    break;
                case '<':
                    safe.append("&lt;");
                    break;
                case '>':
                    safe.append("&gt;");
                    break;
                case '\"':
                    safe.append("&quot;");
                    break;
                default:
                    safe.append(c);
            }
        }
        return safe.toString();
    }

    /** خط الفاتورة: نفس خط البرنامج لو متسطب، وإلا أول خط فيه حروف عربي. */
    private static String invoiceFont() {
        List<String> installed = Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
        for (String family : new String[]{"Tahoma", "Segoe UI", "Noto Sans Arabic", "DejaVu Sans"}) {
            if (installed.contains(family)) {
                return family;
            }
        }
        return Font.DIALOG;
    }

    private static final String INVOICE_FONT = invoiceFont();

    private int selectedOrderId() {
        int viewRow = orderTable.getSelectedRow();
        if (viewRow < 0) {
            return -1;
        }
        int row = orderTable.convertRowIndexToModel(viewRow);
        return (Integer) orderModel.getValueAt(row, 0);
    }

    private void updateButtons() {
        payButton.setEnabled(!busy && currentOrderId > 0 && lineModel.getRowCount() > 0);
    }

    private void setBusy(boolean busy) {
        this.busy = busy;
        refreshButton.setEnabled(!busy);
        orderTable.setEnabled(!busy);
        methodCombo.setEnabled(!busy);
        updateButtons();
        if (!busy && refreshRequested) {
            refreshRequested = false;
            javax.swing.SwingUtilities.invokeLater(() -> {
                if (pendingOrderId > 0) {
                    refreshData();
                }
            });
        }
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

    private class InvoiceDialog extends JDialog {

        InvoiceDialog(String invoiceHtml, int orderId) {
            super((java.awt.Frame) javax.swing.SwingUtilities.getWindowAncestor(PaymentPanel.this),
                    "فاتورة أوردر رقم " + orderId, true);
            setLayout(new BorderLayout(0, 12));
            setSize(680, 700);
            setLocationRelativeTo(PaymentPanel.this);
            getContentPane().setBackground(Ui.CREAM);
            getRootPane().setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));

            // الفاتورة بقت HTML في JEditorPane بدل JTextArea، عشان العربي يترسم صح
            JEditorPane area = new JEditorPane();
            area.setContentType("text/html");
            area.setEditable(false);
            area.setBackground(Ui.SURFACE);
            area.setBorder(BorderFactory.createEmptyBorder());
            area.setText(invoiceHtml);
            area.setCaretPosition(0);
            area.setFocusable(false);

            JButton printButton = Ui.primary("طباعة الفاتورة");
            JButton closeButton = Ui.secondary("إغلاق");

            printButton.addActionListener(e -> printInvoice(area, orderId));
            closeButton.addActionListener(e -> dispose());

            JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEADING, 10, 0));
            buttons.setOpaque(false);
            buttons.add(printButton);
            buttons.add(closeButton);

            JPanel header = new JPanel(new BorderLayout());
            header.setOpaque(false);
            header.add(Ui.screenHeader("فاتورة أوردر رقم " + orderId,
                            "راجع الفاتورة قبل الطباعة. الطرابيزة بتفضى تلقائي بعد التحصيل."),
                    BorderLayout.CENTER);

            JPanel areaCard = new JPanel(new BorderLayout());
            areaCard.setBackground(Ui.SURFACE);
            areaCard.setBorder(BorderFactory.createLineBorder(Ui.LINE));
            areaCard.add(new JScrollPane(area), BorderLayout.CENTER);

            add(header, BorderLayout.NORTH);
            add(areaCard, BorderLayout.CENTER);
            add(buttons, BorderLayout.SOUTH);

            Ui.rtl(this);
        }

        private void printInvoice(JEditorPane area, int orderId) {
            try {
                area.print(new MessageFormat("فاتورة أوردر رقم " + orderId),
                        new MessageFormat("صفحة {0}"));
            } catch (Exception ex) {
                Ui.error(InvoiceDialog.this,
                        "مش قادر أطبع الفاتورة.\n"
                                + "اتأكد إن في طابعة متصلة بالجهاز.\n\n"
                                + "تفاصيل: " + ex.getMessage());
            }
        }
    }
}
