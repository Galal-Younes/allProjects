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
                        return buildInvoiceText(con, orderId, methodArabic);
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

    private String buildInvoiceText(Connection con, int orderId, String methodArabic) throws SQLException {
        String dateText = "";
        String tableText = "";
        String employeeName = "";
        BigDecimal total = BigDecimal.ZERO;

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
                    dateText = formatDate(rs.getTimestamp("Order_date"));
                    Integer tableId = (Integer) rs.getObject("Table_id");
                    boolean takeAway = rs.getBoolean("Is_take_away");
                    tableText = takeAway ? "تيك أواي" : ("طرابيزة " + tableId);
                    employeeName = rs.getString("Employee_name");
                    total = rs.getBigDecimal("Amount");
                }
            }
        }

        // الأصناف: كل صنف في سطر، وبعده ملاحظاته لو موجودة
        StringBuilder items = new StringBuilder();
        int itemCount = 0;
        try (PreparedStatement ps = con.prepareStatement(SQL_LINES)) {
            ps.setInt(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    itemCount++;
                    items.append("   ").append(rs.getString("MenuItem_name"))
                            .append(" × ").append(rs.getInt("Quantity"))
                            .append(" - ").append(Ui.money(rs.getBigDecimal("LineTotal")))
                            .append(" ج.م\n");
                    if (rs.getString("Notes") != null && !rs.getString("Notes").isEmpty()) {
                        items.append("      ملاحظات: ").append(rs.getString("Notes")).append("\n");
                    }
                }
            }
        }

        // الإضافات: متزحزة تحت الأصناف وعليها علامة زائد
        StringBuilder additions = new StringBuilder();
        try (PreparedStatement ps = con.prepareStatement(SQL_ADDITIONS)) {
            ps.setInt(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    additions.append("      + ").append(rs.getString("Name"))
                            .append(" × ").append(rs.getInt("Quantity"))
                            .append(" - ").append(Ui.money(rs.getBigDecimal("Extra_Price")))
                            .append(" ج.م\n");
                }
            }
        }

        StringBuilder text = new StringBuilder();
        text.append(LINE_DOUBLE).append("\n");
        text.append(centered("نظام إدارة المطعم")).append("\n");
        text.append(centered("فاتورة رقم " + orderId)).append("\n");
        text.append(LINE_DOUBLE).append("\n");
        text.append("التاريخ : ").append(dateText).append("\n");
        text.append("المكان : ").append(tableText).append("\n");
        text.append("الموظف : ").append(employeeName).append("\n");
        text.append(LINE_SINGLE).append("\n");
        text.append("الأصناف").append("\n");
        text.append(items);
        if (additions.length() > 0) {
            text.append(additions);
        }
        text.append(LINE_SINGLE).append("\n");
        text.append("عدد الأصناف : ").append(itemCount).append("\n");
        text.append("الإجمالي : ").append(Ui.money(total)).append(" ج.م").append("\n");
        text.append("طريقة الدفع : ").append(methodArabic).append("\n");
        text.append(LINE_DOUBLE).append("\n");
        text.append(centered("شكرًا لزيارتكم")).append("\n");

        return text.toString();
    }

    /** عرض الفاتورة بالأحرف والخطين الفاصلين، ويوسّط سطر جواه. */
    private static final int INVOICE_WIDTH = 44;
    private static final String LINE_DOUBLE = "============================================";
    private static final String LINE_SINGLE = "--------------------------------------------";

    private static String centered(String line) {
        int pad = (INVOICE_WIDTH - line.length()) / 2;
        if (pad < 0) {
            pad = 0;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < pad; i++) {
            sb.append(' ');
        }
        return sb.append(line).toString();
    }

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

        InvoiceDialog(String invoiceText, int orderId) {
            super((java.awt.Frame) javax.swing.SwingUtilities.getWindowAncestor(PaymentPanel.this),
                    "فاتورة أوردر رقم " + orderId, true);
            setLayout(new BorderLayout(0, 12));
            setSize(680, 700);
            setLocationRelativeTo(PaymentPanel.this);
            getContentPane().setBackground(Ui.CREAM);
            getRootPane().setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));

            JTextArea area = new JTextArea(invoiceText);
            area.setFont(new Font("Tahoma", Font.PLAIN, 14));
            area.setEditable(false);
            area.setBackground(Ui.SURFACE);
            area.setForeground(Ui.ESPRESSO);
            area.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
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

        private void printInvoice(JTextArea area, int orderId) {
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
