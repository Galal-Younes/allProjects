import java.awt.*;
import java.math.BigDecimal;
import java.sql.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

@SuppressWarnings("serial")
public final class EmployeesPanel extends JPanel implements RefreshablePanel {

    private static final String SQL_EMPLOYEES =
            "SELECT Employee_id, Name, Role, Username, Phone, Salary "
                    + "FROM dbo.Employee ORDER BY Name";

    private final MainFrame main;

    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"الكود", "الاسم", "الدور", "اسم المستخدم", "الهاتف", "الراتب"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(model);
    private final JLabel statusLabel = new JLabel(" ");
    private final JButton refreshButton = Ui.ghost("تحديث");
    private final JButton addButton = Ui.primary("إضافة موظف");
    private final JButton deleteButton = Ui.danger("حذف موظف");
    private final JLabel permissionLabel = new JLabel(" ");

    public EmployeesPanel(MainFrame main) {
        this.main = main;
        setLayout(new BorderLayout(0, 12));
        setBorder(BorderFactory.createEmptyBorder(18, 20, 12, 20));

        if (!main.isManager()) {
            buildDeniedView();
            return;
        }

        Ui.prepare(table);
        table.getColumnModel().getColumn(0).setPreferredWidth(60);
        table.getColumnModel().getColumn(1).setPreferredWidth(200);
        table.getColumnModel().getColumn(2).setPreferredWidth(90);
        table.getColumnModel().getColumn(3).setPreferredWidth(160);
        table.getColumnModel().getColumn(4).setPreferredWidth(130);
        table.getColumnModel().getColumn(5).setPreferredWidth(110);

        JLabel hint = new JLabel("الباسورد بيتخزن SHA-256، ومش بيظهر في الشاشة ولا في الداتابيز كنص.");
        hint.setForeground(Ui.MUTED);
        hint.setFont(Ui.FONT_SMALL);

        permissionLabel.setFont(Ui.FONT_SMALL);
        permissionLabel.setForeground(Ui.MUTED);
        permissionLabel.setText("صلاحيتك: مدير — تقدر تضيف موظف جديد وتحذف موظف.");

        JPanel bar = Ui.framed(new BorderLayout(0, 6));
        bar.add(permissionLabel, BorderLayout.NORTH);
        bar.add(Ui.toolbar(addButton, deleteButton, refreshButton), BorderLayout.EAST);
        bar.add(hint, BorderLayout.SOUTH);

        Ui.statusLine(statusLabel);

        JPanel top = new JPanel(new BorderLayout(0, 10));
        top.setOpaque(false);
        top.add(Ui.screenHeader("الموظفين",
                        "كل الموظفين المسجلين في النظام. أي موظف جديد بيدخل بنفس شاشة الدخول."),
                BorderLayout.CENTER);
        top.add(bar, BorderLayout.SOUTH);

        add(top, BorderLayout.NORTH);
        add(Ui.tableCard(new JScrollPane(table)), BorderLayout.CENTER);
        add(statusLabel, BorderLayout.SOUTH);

        refreshButton.addActionListener(e -> refreshData());
        addButton.addActionListener(e -> addEmployeeDialog());
        deleteButton.addActionListener(e -> deleteSelectedEmployee());

        Ui.rtl(this);
    }

    private void buildDeniedView() {
        Ui.statusLine(statusLabel);
        Ui.setStatus(statusLabel, "مرفوض: شاشة الموظفين من صلاحيات المدير بس", false);

        JPanel top = new JPanel(new BorderLayout(0, 10));
        top.setOpaque(false);
        top.add(Ui.screenHeader("الموظفين",
                        "كل الموظفين المسجلين في النظام. أي موظف جديد بيدخل بنفس شاشة الدخول."),
                BorderLayout.CENTER);

        JLabel title = new JLabel("مش مسموح");
        title.setFont(Ui.FONT_HEADING);
        title.setForeground(Ui.RED);

        JTextArea message = new JTextArea(Permissions.screenDeniedMessage(main.getRole(), "الموظفين"));
        message.setEditable(false);
        message.setLineWrap(true);
        message.setWrapStyleWord(true);
        message.setOpaque(false);
        message.setFont(Ui.FONT);
        message.setForeground(Ui.ESPRESSO_2);

        JPanel card = Ui.framed(new BorderLayout(0, 8));
        card.add(title, BorderLayout.NORTH);
        card.add(message, BorderLayout.CENTER);

        JPanel center = new JPanel(new BorderLayout());
        center.setOpaque(false);
        center.add(card, BorderLayout.NORTH);

        add(top, BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);
        add(statusLabel, BorderLayout.SOUTH);

        Ui.rtl(this);
    }

    @Override
    public void refreshData() {

        if (!allowedToViewEmployees()) {
            return;
        }

        refreshButton.setEnabled(false);
        Ui.setStatus(statusLabel, "بيتم تحميل الموظفين...", true);

        new SwingWorker<List<Object[]>, Void>() {

            @Override
            protected List<Object[]> doInBackground() throws Exception {
                List<Object[]> rows = new ArrayList<>();

                try (Connection con = DBConnection.getConnection();
                     PreparedStatement ps = con.prepareStatement(SQL_EMPLOYEES);
                     ResultSet rs = ps.executeQuery()) {

                    while (rs.next()) {
                        rows.add(new Object[]{
                                rs.getInt("Employee_id"),
                                rs.getString("Name"),
                                rs.getString("Role"),
                                rs.getString("Username"),
                                rs.getString("Phone"),
                                rs.getBigDecimal("Salary")
                        });
                    }
                }
                return rows;
            }

            @Override
            protected void done() {
                refreshButton.setEnabled(true);
                try {
                    List<Object[]> rows = get();
                    model.setRowCount(0);
                    for (Object[] row : rows) {
                        model.addRow(new Object[]{
                                row[0],
                                row[1],
                                Permissions.roleArabic((String) row[2]),
                                row[3],
                                row[4] == null ? "" : row[4],
                                Ui.money((BigDecimal) row[5])
                        });
                    }
                    Ui.setStatus(statusLabel, "عدد الموظفين: " + rows.size(), true);

                } catch (Exception ex) {
                    Ui.setStatus(statusLabel, "مش قادر أحمّل الموظفين", false);
                    Ui.error(EmployeesPanel.this, errorText(ex));
                }
            }
        }.execute();
    }

    private boolean allowedToViewEmployees() {
        if (main.isManager()) {
            return true;
        }
        Ui.setStatus(statusLabel, "مرفوض: شاشة الموظفين من صلاحيات المدير بس", false);
        return false;
    }

    private boolean allowedToManageEmployees(String action) {
        if (main.isManager()) {
            return true;
        }
        Ui.setStatus(statusLabel, "مرفوض: " + action + " من صلاحيات المدير بس", false);
        Ui.error(this, Permissions.managerOnlyMessage(main.getRole(), action));
        return false;
    }

    private void addEmployeeDialog() {
        if (!allowedToManageEmployees("إضافة موظف")) {
            return;
        }

        JTextField nameField = new JTextField(18);
        JTextField usernameField = new JTextField(18);
        JTextField phoneField = new JTextField(18);
        JTextField salaryField = new JTextField(10);
        JComboBox<String> roleCombo = new JComboBox<>(new String[]{"Waiter", "Admin"});
        JPasswordField passwordField = new JPasswordField(18);
        JPasswordField confirmField = new JPasswordField(18);

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(5, 5, 5, 5);
        c.anchor = GridBagConstraints.WEST;
        c.fill = GridBagConstraints.HORIZONTAL;

        int row = 0;
        c.gridx = 0; c.gridy = row; form.add(new JLabel("الاسم:"), c);
        c.gridx = 1;                 form.add(nameField, c);

        c.gridx = 0; c.gridy = ++row; form.add(new JLabel("اسم المستخدم:"), c);
        c.gridx = 1;                  form.add(usernameField, c);

        c.gridx = 0; c.gridy = ++row; form.add(new JLabel("الهاتف:"), c);
        c.gridx = 1;                  form.add(phoneField, c);

        c.gridx = 0; c.gridy = ++row; form.add(new JLabel("الدور:"), c);
        c.gridx = 1;                  form.add(roleCombo, c);

        c.gridx = 0; c.gridy = ++row; form.add(new JLabel("الراتب:"), c);
        c.gridx = 1;                  form.add(salaryField, c);

        c.gridx = 0; c.gridy = ++row; form.add(new JLabel("الباسورد:"), c);
        c.gridx = 1;                  form.add(passwordField, c);

        c.gridx = 0; c.gridy = ++row; form.add(new JLabel("تأكيد الباسورد:"), c);
        c.gridx = 1;                  form.add(confirmField, c);

        JLabel note = new JLabel("الباسورد لازم 6 حروف/أرقام على الأقل.");
        note.setForeground(Color.GRAY);
        c.gridx = 1; c.gridy = ++row; form.add(note, c);

        int answer = JOptionPane.showConfirmDialog(this, form, "إضافة موظف جديد",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (answer != JOptionPane.OK_OPTION) {
            return;
        }

        String name = nameField.getText().trim();
        String username = usernameField.getText().trim();
        String phone = phoneField.getText().trim();
        String role = (String) roleCombo.getSelectedItem();
        String password = new String(passwordField.getPassword());
        String confirm = new String(confirmField.getPassword());

        if (name.isEmpty() || username.isEmpty()) {
            Ui.error(this, "الاسم واسم المستخدم مطلوبين.");
            return;
        }
        if (username.length() > 50) {
            Ui.error(this, "اسم المستخدم أطول من 50 حرف.");
            return;
        }
        if (password.length() < 6) {
            Ui.error(this, "الباسورد لازم 6 حروف/أرقام على الأقل.");
            return;
        }
        if (!password.equals(confirm)) {
            Ui.error(this, "الباسورد وتأكيده مش زي بعض.");
            return;
        }

        BigDecimal salary;
        try {
            salary = new BigDecimal(salaryField.getText().trim());
        } catch (NumberFormatException ex) {
            Ui.error(this, "الراتب لازم يكون رقم، مثال: 5500 أو 5500.50");
            return;
        }
        if (salary.compareTo(BigDecimal.ZERO) < 0) {
            Ui.error(this, "الراتب مش ممكن يكون بالسالب.");
            return;
        }

        String hash = PasswordUtil.sha256Hex(password);

        addButton.setEnabled(false);
        Ui.setStatus(statusLabel, "بيتم حفظ الموظف...", true);

        new SwingWorker<Void, Void>() {

            @Override
            protected Void doInBackground() throws Exception {
                String sql = "INSERT INTO dbo.Employee "
                        + "(Name, Role, Salary, Username, Password_hash, Phone) "
                        + "VALUES (?, ?, ?, ?, ?, ?)";

                try (Connection con = DBConnection.getConnection();
                     PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setString(1, name);
                    ps.setString(2, role);
                    ps.setBigDecimal(3, salary);
                    ps.setString(4, username);
                    ps.setString(5, hash);
                    if (phone.isEmpty()) {
                        ps.setNull(6, java.sql.Types.NVARCHAR);
                    } else {
                        ps.setString(6, phone);
                    }
                    ps.executeUpdate();
                }
                return null;
            }

            @Override
            protected void done() {
                addButton.setEnabled(true);
                try {
                    get();
                    Ui.setStatus(statusLabel, "تمت إضافة الموظف: " + name, true);
                    Ui.info(EmployeesPanel.this, "تمت إضافة الموظف " + name + ".\n"
                            + "يقدر يدخل بـ: " + username);
                    refreshData();
                } catch (Exception ex) {
                    Ui.setStatus(statusLabel, "مش قادر أضيف الموظف", false);
                    Ui.error(EmployeesPanel.this, errorText(ex));
                }
            }
        }.execute();
    }

    private void deleteSelectedEmployee() {
        if (!allowedToManageEmployees("حذف موظف")) {
            return;
        }

        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            Ui.error(this, "اختار الموظف من الجدول الأول، وبعدها اضغط حذف موظف.");
            return;
        }

        int row = table.convertRowIndexToModel(viewRow);
        final int employeeId = ((Number) model.getValueAt(row, 0)).intValue();
        final String name = String.valueOf(model.getValueAt(row, 1));
        final String roleArabic = String.valueOf(model.getValueAt(row, 2));

        if (employeeId == main.getEmployeeId()) {
            Ui.error(this, "مش ممكن تحذف الحساب اللي إنت داخل بيه دلوقتي.\n"
                    + "سجّل خروج وادخل بحساب مدير تاني لو محتاج تحذفه.");
            return;
        }

        if (!Ui.confirm(this, "تحذف الموظف " + name + " (" + roleArabic + ")؟\n"
                + "الحذف نهائي، ومش ممكن ترجع فيه.")) {
            return;
        }

        deleteButton.setEnabled(false);
        addButton.setEnabled(false);
        Ui.setStatus(statusLabel, "بيتم حذف الموظف...", true);

        new SwingWorker<Void, Void>() {

            @Override
            protected Void doInBackground() throws Exception {
                try (Connection con = DBConnection.getConnection();
                     PreparedStatement ps = con.prepareStatement(
                             "DELETE FROM dbo.Employee WHERE Employee_id = ?")) {
                    ps.setInt(1, employeeId);
                    if (ps.executeUpdate() == 0) {
                        throw new java.sql.SQLException("الموظف مش موجود في الداتابيز", "S0002", 0);
                    }
                }
                return null;
            }

            @Override
            protected void done() {
                deleteButton.setEnabled(true);
                addButton.setEnabled(true);
                try {
                    get();
                    Ui.setStatus(statusLabel, "تم حذف الموظف: " + name, true);
                    Ui.info(EmployeesPanel.this, "تم حذف الموظف " + name + ".");
                    refreshData();
                } catch (Exception ex) {
                    Ui.setStatus(statusLabel, "مش قادر أحذف الموظف", false);
                    Ui.error(EmployeesPanel.this, deleteErrorText(ex, name));
                }
            }
        }.execute();
    }

    private String deleteErrorText(Exception ex, String name) {
        Throwable cause = (ex.getCause() != null) ? ex.getCause() : ex;
        if (cause instanceof java.sql.SQLException) {
            java.sql.SQLException sql = (java.sql.SQLException) cause;

            String state = sql.getSQLState();
            boolean foreignKey = sql.getErrorCode() == 547
                    || (state != null && state.startsWith("23"));
            if (foreignKey) {
                return "مش ممكن أحذف " + name + " لأنه مرتبط بأوردرات أو دفعات مسجلة.\n"
                        + "الداتابيز بترفض الحذف عشان الفواتير القديمة تفضل باسم موظف معروف.\n"
                        + "الحذف متاح بس للموظف اللي لسه ملهوش أي حركة في النظام.";
            }
            return DbErrors.toArabic(sql);
        }
        return "مشكلة غير متوقعة: " + cause.getMessage();
    }

    private String errorText(Exception ex) {
        Throwable cause = (ex.getCause() != null) ? ex.getCause() : ex;
        if (cause instanceof java.sql.SQLException) {
            return DbErrors.toArabic((java.sql.SQLException) cause);
        }
        return "مشكلة غير متوقعة: " + cause.getMessage();
    }
}
