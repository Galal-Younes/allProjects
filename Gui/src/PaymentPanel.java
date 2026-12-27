import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.text.MessageFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;

/**
 * ============================================================
 *  PaymentPanel - شاشة الدفع والفاتورة
 * ============================================================
 *
 *  الشاشة بتحصّل فلوس أوردر مفتوح:
 *    - بتعرض الأوردرات المفتوحة وإجمالي كل واحد (vw_OpenOrder)
 *    - لما تختار أوردر، بتعرض أصنافه من vw_OrderLine والإجمالي من vw_OrderTotal
 *    - بتختار طريقة الدفع (نقدي / كارت) وتضغط "تحصيل الدفع"
 *    - بعد الدفع بتطلع فاتورة قابلة للطباعة
 *
 *  اللي بيحصل في الداتابيز عند التحصيل (في transaction واحدة):
 *      1) INSERT INTO dbo.Payment  (دفعة واحدة لكل أوردر، Payment_no = 1)
 *      2) UPDATE dbo.Orders SET Status = 'Paid'
 *
 *  ولأن vw_TableStatus بتحسب الحالة من الأوردر المفتوح، الطرابيزة بتبقى
 *  فاضية تلقائيًا بعد الدفع — مفيش أي UPDATE على جدول Tables.
 *
 *  الموظف اللي حصّل الدفع بيتسجل في Payment.Employee_id (BR-09).
 */
public class PaymentPanel extends JPanel implements RefreshablePanel {

    /** الأوردرات المفتوحة مع اسم الموظف صاحب الأوردر. */
    private static final String SQL_OPEN_ORDERS =
            "SELECT o.Order_id, o.Table_id, o.Is_take_away, o.Order_date, o.Total, "
                    + "       e.Name AS Employee_name "
                    + "FROM dbo.vw_OpenOrder AS o "
                    + "JOIN dbo.Employee AS e ON e.Employee_id = o.Employee_id "
                    + "ORDER BY o.Order_date";

    /** سطور الأوردر لعرضها قبل الدفع. */
    private static final String SQL_LINES =
            "SELECT MenuItem_id, MenuItem_name, Quantity, Main_Price, LineTotal, Notes "
                    + "FROM dbo.vw_OrderLine WHERE Order_id = ? ORDER BY MenuItem_name";

    /** إجمالي الأوردر. */
    private static final String SQL_TOTAL =
            "SELECT Total FROM dbo.vw_OrderTotal WHERE Order_id = ?";

    /** إضافات كل سطر (بتظهر في الفاتورة). */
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

    public PaymentPanel(MainFrame main) {
        this.main = main;
        setLayout(new BorderLayout(0, 12));
        setBorder(BorderFactory.createEmptyBorder(18, 20, 12, 20));

        // ---------- جدول الأوردرات المفتوحة ----------
        Ui.prepare(orderTable);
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

        // ---------- جدول سطور الأوردر ----------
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

        // الكارتين فوق بعض بنسبة ثابتة (مش split) عشان الارتفاع يبقى مضمون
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

        // ---------- التحصيل ----------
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

        Ui.rtl(this);   // واجهة عربية: من اليمين للشمال
    }

    /** يفتح الشاشة على أوردر معيّن (بيتندّه من شاشة الأوردر). */
    public void setPendingOrder(int orderId) {
        this.pendingOrderId = orderId;
    }

    // ============================================================
    //  تحميل الأوردرات المفتوحة
    // ============================================================

    @Override
    public void refreshData() {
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

                    // نختار الأوردر المطلوب أو أول أوردر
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
                        // rowToSelect رقم صف في الموديل، والاختيار في الجدول بالـview.
                        // الفرق بيبان لما المستخدم يرتّب الجدول بالضغط على عنوان عمود:
                        // قبل كده كان بيختار صف تاني، والـlistener كان يحمّل أوردر غير
                        // اللي إحنا عايزينه، فتظهر أصناف أوردر تاني تحت الإجمالي.
                        int viewRow = orderTable.convertRowIndexToView(rowToSelect);
                        if (viewRow >= 0) {
                            updatingTable = true;   // نمنع الـlistener من التحميل المكرر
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
                    Ui.setStatus(statusLabel, "مش قادر أحمّل الأوردرات", false);
                    Ui.error(PaymentPanel.this, errorText(ex));
                }
            }
        }.execute();
    }

    /** تحميل سطور أوردر وإجماليه. */
    private void loadOrderLines(int orderId) {
        if (orderId <= 0) {
            currentOrderId = -1;
            lineModel.setRowCount(0);
            totalLabel.setText("الإجمالي: 0.00 ج.م");
            updateButtons();
            return;
        }
        currentOrderId = orderId;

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
                try {
                    Object[] result = get();
                    List<Object[]> lines = (List<Object[]>) result[0];
                    BigDecimal total = (BigDecimal) result[1];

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
                    updateButtons();

                } catch (Exception ex) {
                    Ui.error(PaymentPanel.this, errorText(ex));
                }
            }
        }.execute();
    }

    // ============================================================
    //  التحصيل
    // ============================================================

    private void pay() {
        if (currentOrderId <= 0) {
            Ui.error(this, "اختار أوردر من الجدول الأول.");
            return;
        }
        if (lineModel.getRowCount() == 0) {
            Ui.error(this, "الأوردر فاضي (مفيش أصناف). ضيف أصناف من شاشة الأوردر الأول.");
            return;
        }

        String method = methodCombo.getSelectedIndex() == 0 ? "Cash" : "Card";
        String methodArabic = methodCombo.getSelectedIndex() == 0 ? "نقدي" : "كارت";

        if (!Ui.confirm(this, "تحصيل الدفع للأوردر رقم " + currentOrderId + "؟\n\n"
                + totalLabel.getText() + "\nطريقة الدفع: " + methodArabic)) {
            return;
        }

        setBusy(true);
        Ui.setStatus(statusLabel, "بيتم تسجيل الدفع...", true);

        new SwingWorker<String, Void>() {

            @Override
            protected String doInBackground() throws Exception {
                try (Connection con = DBConnection.getConnection()) {
                    con.setAutoCommit(false);
                    try {
                        // (1) نجيب الإجمالي من الـview (مش من الشاشة، عشان مايتغشش)
                        BigDecimal amount = BigDecimal.ZERO;
                        try (PreparedStatement ps = con.prepareStatement(SQL_TOTAL)) {
                            ps.setInt(1, currentOrderId);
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

                        // (2) نسجل الدفعة. Payment_no = 1 لأن كل أوردر له دفعة واحدة (FR-26)
                        try (PreparedStatement ps = con.prepareStatement(
                                "INSERT INTO dbo.Payment (Order_id, Payment_no, Method, Amount, Employee_id) "
                                        + "VALUES (?, 1, ?, ?, ?)")) {
                            ps.setInt(1, currentOrderId);
                            ps.setString(2, method);
                            ps.setBigDecimal(3, amount);
                            ps.setInt(4, main.getEmployeeId());   // الموظف اللي حصّل
                            ps.executeUpdate();
                        }

                        // (3) نخلي الأوردر مدفوع. الشرط Status = 'Open' بيمنع دفع نفس الأوردر مرتين
                        try (PreparedStatement ps = con.prepareStatement(
                                "UPDATE dbo.Orders SET Status = N'Paid' "
                                        + "WHERE Order_id = ? AND Status = N'Open'")) {
                            ps.setInt(1, currentOrderId);
                            int updated = ps.executeUpdate();
                            if (updated == 0) {
                                throw new SQLException("الأوردر مش مفتوح (يمكن اتدفع قبل كده).");
                            }
                        }

                        con.commit();
                        return buildInvoiceText(con, currentOrderId, methodArabic);

                    } catch (Exception ex) {
                        con.rollback();
                        throw ex;
                    }
                }
            }

            @Override
            protected void done() {
                setBusy(false);
                try {
                    String invoice = get();
                    Ui.setStatus(statusLabel, "تم تحصيل الدفع للأوردر رقم " + currentOrderId, true);
                    new InvoiceDialog(invoice, currentOrderId).setVisible(true);

                    currentOrderId = -1;
                    refreshData();   // الأوردر مش هيظهر تاني في القائمة لأنه بقى مدفوع

                } catch (Exception ex) {
                    Ui.setStatus(statusLabel, "الدفع ماتمّش", false);
                    Ui.error(PaymentPanel.this, errorText(ex));
                }
            }
        }.execute();
    }

    /**
     * بتبني نص الفاتورة: بيانات الأوردر + الأصناف + الإضافات + الإجمالي.
     * بتتنفذ على نفس الاتصال بعد الـcommit عشان تشوف الدفعة اللي لسه متسجلة.
     */
    private String buildInvoiceText(Connection con, int orderId, String methodArabic) throws SQLException {
        StringBuilder text = new StringBuilder();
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

        text.append("==============================================\n");
        text.append("              نظام إدارة المطعم\n");
        text.append("                فاتورة رقم ").append(orderId).append("\n");
        text.append("==============================================\n");
        text.append("التاريخ: ").append(dateText).append("\n");
        text.append("المكان: ").append(tableText).append("\n");
        text.append("الموظف: ").append(employeeName).append("\n");
        text.append("----------------------------------------------\n");

        // سطور الأوردر
        try (PreparedStatement ps = con.prepareStatement(SQL_LINES)) {
            ps.setInt(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    text.append(rs.getString("MenuItem_name"))
                            .append("   ×").append(rs.getInt("Quantity"))
                            .append("   ").append(Ui.money(rs.getBigDecimal("LineTotal")))
                            .append(" ج.م\n");

                    if (rs.getString("Notes") != null && !rs.getString("Notes").isEmpty()) {
                        text.append("      ملاحظات: ").append(rs.getString("Notes")).append("\n");
                    }
                }
            }
        }

        // الإضافات
        try (PreparedStatement ps = con.prepareStatement(SQL_ADDITIONS)) {
            ps.setInt(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                boolean headerWritten = false;
                while (rs.next()) {
                    if (!headerWritten) {
                        text.append("----------------------------------------------\n");
                        text.append("الإضافات:\n");
                        headerWritten = true;
                    }
                    text.append("   + ").append(rs.getString("Name"))
                            .append(" ×").append(rs.getInt("Quantity"))
                            .append("   (").append(Ui.money(rs.getBigDecimal("Extra_Price")))
                            .append(" ج.م)\n");
                }
            }
        }

        text.append("----------------------------------------------\n");
        text.append("الإجمالي: ").append(Ui.money(total)).append(" ج.م\n");
        text.append("طريقة الدفع: ").append(methodArabic).append("\n");
        text.append("==============================================\n");
        text.append("            شكرًا لزيارتكم\n");

        return text.toString();
    }

    // ============================================================
    //  أدوات مساعدة
    // ============================================================

    private int selectedOrderId() {
        int viewRow = orderTable.getSelectedRow();
        if (viewRow < 0) {
            return -1;
        }
        int row = orderTable.convertRowIndexToModel(viewRow);
        return (Integer) orderModel.getValueAt(row, 0);
    }

    private void updateButtons() {
        payButton.setEnabled(currentOrderId > 0);
    }

    private void setBusy(boolean busy) {
        refreshButton.setEnabled(!busy);
        payButton.setEnabled(!busy && currentOrderId > 0);
    }

    private static String formatDate(Timestamp timestamp) {
        if (timestamp == null) {
            return "";
        }
        // \u200E بيثبّت التاريخ والوقت من الشمال لليمين جوه نص عربي،
        // فمش بيتقلبوا لما يظهروا في الشاشة أو في الفاتورة.
        return "\u200E" + new SimpleDateFormat("dd/MM/yyyy HH:mm").format(timestamp);
    }

    private String errorText(Exception ex) {
        Throwable cause = (ex.getCause() != null) ? ex.getCause() : ex;
        if (cause instanceof SQLException) {
            return DbErrors.toArabic((SQLException) cause);
        }
        return "مشكلة غير متوقعة: " + cause.getMessage();
    }

    // ============================================================
    //  دايلوج الفاتورة
    // ============================================================

    /** بيعرض الفاتورة في مربع نص، وفيه زرار طباعة. */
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
            area.setFocusable(false);   // مفيش إطار تركيز على نص الفاتورة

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

        /**
         * الطباعة: JTextArea.print() بتفتح دايلوج الطابعة بتاع الويندوز،
         * فالمستخدم يختار الطابعة ويطبع على طول.
         */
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
