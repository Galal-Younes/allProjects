import java.awt.*;
import java.awt.event.*;
import java.sql.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

@SuppressWarnings("serial")
public final class TablesPanel extends JPanel implements RefreshablePanel {

    private static final String SQL_TABLES =
            "SELECT Table_id, Capacity, IsOccupied "
                    + "FROM dbo.vw_TableStatus "
                    + "ORDER BY Table_id";

    private static final String SQL_CUSTOMERS =
            "SELECT Customer_id, Name, Phone FROM dbo.Customer ORDER BY Name";

    private final MainFrame main;

    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"رقم الطرابيزة", "عدد الكراسي", "الحالة"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };

    private final JTable table;
    private final JLabel statusLabel = new JLabel(" ");
    private final JButton refreshButton = Ui.ghost("تحديث");
    private final JButton openButton = Ui.primary("فتح أوردر");
    private final JButton viewButton = Ui.secondary("عرض الأوردر المفتوح");
    private final JButton takeAwayButton = Ui.secondary("أوردر تيك أواي");

    private List<CustomerRow> customers = new ArrayList<>();

    public TablesPanel(MainFrame main) {
        this.main = main;
        setLayout(new BorderLayout(0, 12));
        setBorder(BorderFactory.createEmptyBorder(18, 20, 12, 20));

        table = new JTable(model);
        Ui.prepare(table);

        java.util.Map<String, Color[]> stateColors = new java.util.HashMap<>();
        stateColors.put("فاضية", new Color[]{Ui.GREEN_BG, Ui.GREEN_TEXT});
        stateColors.put("مشغولة", new Color[]{Ui.RED_BG, Ui.RED_TEXT});
        Ui.statusColumn(table, 2, stateColors);

        table.getColumnModel().getColumn(0).setPreferredWidth(110);
        table.getColumnModel().getColumn(1).setPreferredWidth(110);
        table.getColumnModel().getColumn(2).setPreferredWidth(140);

        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    onTableDoubleClick();
                }
            }
        });

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.add(Ui.screenHeader("الطرابيز",
                        "اختار طرابيزة فاضية وافتح عليها أوردر، أو ابدأ أوردر تيك أواي."),
                BorderLayout.CENTER);
        header.add(buildLegend(), BorderLayout.EAST);

        JLabel hint = new JLabel("دبل كليك على الطرابيزة بيفتح الأوردر بتاعها");
        hint.setFont(Ui.FONT_SMALL);
        hint.setForeground(Ui.MUTED);

        JPanel bar = Ui.framed(new BorderLayout());
        bar.add(Ui.toolbar(openButton, takeAwayButton, viewButton, Ui.separator(), refreshButton),
                BorderLayout.EAST);
        bar.add(hint, BorderLayout.WEST);

        JPanel top = new JPanel(new BorderLayout(0, 10));
        top.setOpaque(false);
        top.add(header, BorderLayout.NORTH);
        top.add(bar, BorderLayout.CENTER);

        Ui.statusLine(statusLabel);

        add(top, BorderLayout.NORTH);
        add(Ui.tableCard(new JScrollPane(table)), BorderLayout.CENTER);
        add(statusLabel, BorderLayout.SOUTH);

        refreshButton.addActionListener(e -> refreshData());
        openButton.addActionListener(e -> openOrderOnSelectedTable());
        viewButton.addActionListener(e -> viewOpenOrderOfSelectedTable());
        takeAwayButton.addActionListener(e -> openTakeAwayOrder());

        Ui.rtl(this);
    }

    private JPanel buildLegend() {
        JPanel legend = new JPanel(new FlowLayout(FlowLayout.TRAILING, 10, 0));
        legend.setOpaque(false);

        legend.setBorder(BorderFactory.createEmptyBorder(2, 18, 10, 0));

        legend.add(dot("مشغولة", Ui.RED));
        legend.add(dot("فاضية", Ui.GREEN));
        return legend;
    }

    private JLabel dot(String text, Color color) {
        JLabel label = new JLabel("●  " + text);
        label.setFont(Ui.FONT_SMALL);
        label.setForeground(color);
        return label;
    }

    @Override
    public void refreshData() {
        setButtonsEnabled(false);
        Ui.setStatus(statusLabel, "بيتم تحميل الطرابيز...", true);

        new SwingWorker<Object[], Void>() {

            @Override
            protected Object[] doInBackground() throws Exception {
                List<Object[]> rows = new ArrayList<>();
                List<CustomerRow> customerRows = new ArrayList<>();

                try (Connection con = DBConnection.getConnection()) {

                    try (PreparedStatement ps = con.prepareStatement(SQL_TABLES);
                         ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            rows.add(new Object[]{
                                    rs.getInt("Table_id"),
                                    rs.getInt("Capacity"),
                                    rs.getBoolean("IsOccupied")
                            });
                        }
                    }

                    try (PreparedStatement ps = con.prepareStatement(SQL_CUSTOMERS);
                         ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            customerRows.add(new CustomerRow(
                                    rs.getInt("Customer_id"),
                                    rs.getString("Name"),
                                    rs.getString("Phone")));
                        }
                    }
                }
                return new Object[]{rows, customerRows};
            }

            @Override
            @SuppressWarnings("unchecked")
            protected void done() {
                setButtonsEnabled(true);
                try {
                    Object[] result = get();
                    List<Object[]> rows = (List<Object[]>) result[0];
                    customers = (List<CustomerRow>) result[1];

                    model.setRowCount(0);
                    int free = 0;
                    for (Object[] row : rows) {
                        boolean occupied = (Boolean) row[2];
                        model.addRow(new Object[]{
                                row[0],
                                row[1],
                                occupied ? "مشغولة" : "فاضية"
                        });
                        if (!occupied) {
                            free++;
                        }
                    }
                    Ui.setStatus(statusLabel,
                            "عدد الطرابيز: " + rows.size() + "   —   فاضية: " + free
                                    + "   —   مشغولة: " + (rows.size() - free), true);

                } catch (Exception ex) {
                    Ui.setStatus(statusLabel, "مش قادر أحمّل الطرابيز", false);
                    Ui.error(TablesPanel.this, errorText(ex));
                }
            }
        }.execute();
    }

    private void openOrderOnSelectedTable() {
        int row = selectedModelRow();
        if (row < 0) {
            Ui.error(this, "اختار طرابيزة من الجدول الأول.");
            return;
        }
        int tableId = (Integer) model.getValueAt(row, 0);
        int capacity = (Integer) model.getValueAt(row, 1);
        String state = String.valueOf(model.getValueAt(row, 2));

        if ("مشغولة".equals(state)) {
            Ui.error(this, "الطرابيزة رقم " + tableId + " عليها أوردر مفتوح بالفعل.\n"
                    + "اضغط \"عرض الأوردر المفتوح\" عشان تكمّل عليه، أو ادفعه الأول.");
            return;
        }

        CustomerRow customer = askCustomer("طرابيزة رقم " + tableId + " — عدد الكراسي: " + capacity);
        if (customer == null) {
            return;
        }

        createOrder(tableId, customer.customerId, false);
    }

    private void openTakeAwayOrder() {
        CustomerRow customer = askCustomer("أوردر تيك أواي (بدون طرابيزة)");
        if (customer == null) {
            return;
        }
        createOrder(-1, customer.customerId, true);
    }

    private void createOrder(int tableId, int customerId, boolean takeAway) {
        setButtonsEnabled(false);
        Ui.setStatus(statusLabel, "بيتم فتح أوردر جديد...", true);

        new SwingWorker<Integer, Void>() {

            @Override
            protected Integer doInBackground() throws Exception {

                String sql = "INSERT INTO dbo.Orders "
                        + "  (Customer_id, Table_id, Employee_id, Is_take_away, Status) "
                        + "VALUES (?, ?, ?, ?, N'Open')";

                try (Connection con = DBConnection.getConnection();
                     PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

                    if (customerId > 0) {
                        ps.setInt(1, customerId);
                    } else {
                        ps.setNull(1, Types.INTEGER);
                    }

                    if (tableId > 0) {
                        ps.setInt(2, tableId);
                    } else {
                        ps.setNull(2, Types.INTEGER);
                    }

                    ps.setInt(3, main.getEmployeeId());
                    ps.setBoolean(4, takeAway);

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
                setButtonsEnabled(true);
                try {
                    int orderId = get();
                    if (orderId <= 0) {
                        Ui.error(TablesPanel.this, "الأوردر اتسجل بس مش عارف أقرا رقمه، اضغط تحديث.");
                        return;
                    }
                    Ui.setStatus(statusLabel, "تم فتح أوردر رقم " + orderId, true);
                    refreshData();
                    main.showOrderTab(orderId);

                } catch (Exception ex) {
                    Ui.setStatus(statusLabel, "مش قادر أفتح الأوردر", false);
                    Ui.error(TablesPanel.this, errorText(ex));
                }
            }
        }.execute();
    }

    private void viewOpenOrderOfSelectedTable() {
        int row = selectedModelRow();
        if (row < 0) {
            Ui.error(this, "اختار طرابيزة من الجدول الأول.");
            return;
        }
        int tableId = (Integer) model.getValueAt(row, 0);
        String state = String.valueOf(model.getValueAt(row, 2));

        if (!"مشغولة".equals(state)) {
            Ui.error(this, "الطرابيزة رقم " + tableId + " فاضية، مفيش عليها أوردر مفتوح.");
            return;
        }

        new SwingWorker<Integer, Void>() {

            @Override
            protected Integer doInBackground() throws Exception {
                String sql = "SELECT Order_id FROM dbo.Orders "
                        + "WHERE Table_id = ? AND Status = N'Open'";

                try (Connection con = DBConnection.getConnection();
                     PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setInt(1, tableId);
                    try (ResultSet rs = ps.executeQuery()) {
                        return rs.next() ? rs.getInt("Order_id") : -1;
                    }
                }
            }

            @Override
            protected void done() {
                try {
                    int orderId = get();
                    if (orderId <= 0) {
                        Ui.error(TablesPanel.this,
                                "مفيش أوردر مفتوح على الطرابيزة دي. اضغط تحديث وجرب تاني.");
                        return;
                    }
                    main.showOrderTab(orderId);

                } catch (Exception ex) {
                    Ui.error(TablesPanel.this, errorText(ex));
                }
            }
        }.execute();
    }

    private void onTableDoubleClick() {
        int row = selectedModelRow();
        if (row < 0) {
            return;
        }
        String state = String.valueOf(model.getValueAt(row, 2));
        if ("مشغولة".equals(state)) {
            viewOpenOrderOfSelectedTable();
        } else {
            openOrderOnSelectedTable();
        }
    }

    private CustomerRow askCustomer(String title) {
        JComboBox<CustomerRow> combo = new JComboBox<>();

        CustomerRow walkIn = null;
        for (CustomerRow c : customers) {
            if ("walk-in".equalsIgnoreCase(c.name)) {
                walkIn = c;
            }
        }
        if (walkIn == null) {
            combo.addItem(new CustomerRow(0, "بدون عميل (زائر)", null));
        }
        for (CustomerRow c : customers) {
            combo.addItem(c);
        }
        if (walkIn != null) {
            combo.setSelectedItem(walkIn);
        }

        JPanel panel = new JPanel(new GridLayout(0, 1, 4, 8));
        panel.add(new JLabel(title));
        panel.add(new JLabel("العميل (اختياري):"));

        JPanel comboRow = new JPanel(new BorderLayout(6, 0));
        comboRow.setOpaque(false);
        comboRow.add(combo, BorderLayout.CENTER);

        JButton newCustomerButton = Ui.secondary("عميل جديد");
        comboRow.add(newCustomerButton, BorderLayout.EAST);
        panel.add(comboRow);

        newCustomerButton.addActionListener(e -> {
            CustomerRow added = addNewCustomer(panel);
            if (added != null) {
                customers = new ArrayList<>(customers);
                customers.add(added);
                combo.addItem(added);
                combo.setSelectedItem(added);
            }
        });

        int answer = JOptionPane.showConfirmDialog(this, panel, "فتح أوردر جديد",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);

        if (answer != JOptionPane.OK_OPTION) {
            return null;
        }
        return (CustomerRow) combo.getSelectedItem();
    }

    private CustomerRow addNewCustomer(Component parent) {
        JTextField nameField = new JTextField(16);
        JTextField phoneField = new JTextField(16);
        Ui.field(nameField);
        Ui.field(phoneField);

        JPanel form = new JPanel(new GridLayout(0, 1, 4, 8));
        form.add(new JLabel("اسم العميل:"));
        form.add(nameField);
        form.add(new JLabel("رقم التليفون (اختياري):"));
        form.add(phoneField);

        int answer = JOptionPane.showConfirmDialog(parent, form, "عميل جديد",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (answer != JOptionPane.OK_OPTION) {
            return null;
        }

        String name = nameField.getText().trim();
        String phone = phoneField.getText().trim();
        if (name.isEmpty()) {
            Ui.error(parent, "اسم العميل مطلوب.");
            return null;
        }

        final CustomerRow[] saved = {null};
        final JDialog progress = buildProgressDialog(parent, "بيتم حفظ العميل...");

        new SwingWorker<CustomerRow, Void>() {

            @Override
            protected CustomerRow doInBackground() throws Exception {
                return insertCustomer(name, phone);
            }

            @Override
            protected void done() {
                try {
                    saved[0] = get();
                } catch (Exception ex) {
                    saved[0] = null;
                    Throwable cause = (ex.getCause() != null) ? ex.getCause() : ex;
                    if (cause instanceof java.sql.SQLException) {
                        Ui.error(parent, errorText(ex));
                    } else {
                        Ui.error(parent, String.valueOf(cause.getMessage()));
                    }
                }
                progress.dispose();
            }
        }.execute();

        progress.setVisible(true);
        return saved[0];
    }

    private CustomerRow insertCustomer(String name, String phone) throws SQLException {
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     "INSERT INTO dbo.Customer (Name, Phone) VALUES (?, ?)",
                     Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, name);
            if (phone.isEmpty()) {
                ps.setNull(2, Types.NVARCHAR);
            } else {
                ps.setString(2, phone);
            }
            ps.executeUpdate();

            int newId = 0;
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    newId = keys.getInt(1);
                }
            }
            if (newId <= 0) {
                try (PreparedStatement idPs = con.prepareStatement(
                        "SELECT CAST(SCOPE_IDENTITY() AS INT) AS New_id");
                     ResultSet rs = idPs.executeQuery()) {
                    if (rs.next()) {
                        newId = rs.getInt("New_id");
                    }
                }
            }
            if (newId <= 0) {
                throw new IllegalStateException("العميل اتضاف بس مش قادر أقرا رقمه، اضغط تحديث.");
            }
            return new CustomerRow(newId, name, phone);
        }
    }

    private JDialog buildProgressDialog(Component parent, String text) {
        java.awt.Window owner = (parent == null) ? null : SwingUtilities.getWindowAncestor(parent);
        JDialog dialog = new JDialog(owner, JDialog.ModalityType.APPLICATION_MODAL);
        dialog.setUndecorated(true);

        JLabel label = new JLabel(text);
        label.setFont(Ui.FONT_BOLD);
        label.setForeground(Ui.ESPRESSO);

        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(Ui.CREAM);
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Ui.LINE),
                BorderFactory.createEmptyBorder(14, 26, 14, 26)));
        panel.add(label, BorderLayout.CENTER);

        dialog.setContentPane(panel);
        dialog.pack();
        dialog.setLocationRelativeTo(parent);
        return dialog;
    }

    private int selectedModelRow() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            return -1;
        }
        return table.convertRowIndexToModel(viewRow);
    }

    private void setButtonsEnabled(boolean enabled) {
        refreshButton.setEnabled(enabled);
        openButton.setEnabled(enabled);
        viewButton.setEnabled(enabled);
        takeAwayButton.setEnabled(enabled);
    }

    private String errorText(Exception ex) {
        Throwable cause = (ex.getCause() != null) ? ex.getCause() : ex;
        if (cause instanceof java.sql.SQLException) {
            return DbErrors.toArabic((java.sql.SQLException) cause);
        }
        return "مشكلة غير متوقعة: " + cause.getMessage();
    }

    private static class CustomerRow {
        final int customerId;
        final String name;
        final String phone;

        CustomerRow(int customerId, String name, String phone) {
            this.customerId = customerId;
            this.name = name;
            this.phone = phone;
        }

        @Override
        public String toString() {
            if (phone == null || phone.isEmpty()) {
                return name;
            }
            return name + " - " + phone;
        }
    }
}
