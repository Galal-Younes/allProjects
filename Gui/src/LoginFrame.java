import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * ============================================================
 *  LoginFrame - شاشة تسجيل الدخول
 * ============================================================
 *
 *  بتسأل على Username و Password، وتتأكد منهم من جدول Employee.
 *
 *  الباسورد في الداتابيز مش مخزّن كنص عادي، مخزّن كـhash.
 *  فبنعمل hash للباسورد اللي المستخدم كتبه، ونقارن الـhash بالـhash
 *  المخزّن (SHA-256، حساب الهاش نفسه في PasswordUtil).
 *
 *  الاستعلام:
 *      SELECT Employee_id, Name, Role, Password_hash
 *      FROM dbo.Employee WHERE Username = ?
 *
 *  ليه بنختار Employee_id؟
 *  لأن كل العمليات بعد كده محتاجة تعرف مين الموظف اللي بيعملها:
 *  الأوردر بيتسجل باسمه (Orders.Employee_id) والدفعة كذلك (Payment.Employee_id).
 *
 *  بعد نجاح الدخول بنقفل الشاشة دي ونفتح MainFrame.
 *
 *  ملحوظة: كل استعلام الداتابيز هنا جوه SwingWorker، فالواجهة ما بتتجمّدش
 *  حتى لو السيرفر واقف أو بطيء.
 *
 *  الشكل: الشاشة مقسومة نصين — يمين لوحة غامقة باسم المطعم،
 *  وشمال كارت دخول فاتح. العين بتروح على الكارت على طول،
 *  واللوحة الغامقة بتدّي إحساس المكان.
 */
public class LoginFrame extends JFrame {

    private final JTextField usernameField = new JTextField(16);
    private final JPasswordField passwordField = new JPasswordField(16);
    private final JButton loginButton = Ui.primary("دخول");

    // JTextArea بدل JLabel عشان الرسائل الطويلة تتقسّم على أكتر من سطر
    private final JTextArea messageArea = new JTextArea(2, 30);

    public LoginFrame() {
        super("تسجيل الدخول - RestaurantDB");

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Ui.CREAM);

        root.add(buildBrandPanel(), BorderLayout.EAST);   // في RTL بيظهر على اليمين
        root.add(buildFormPanel(), BorderLayout.CENTER);

        setContentPane(root);

        // زرار الدخول وكمان Enter في خانة الباسورد
        loginButton.addActionListener(e -> doLogin());
        passwordField.addActionListener(e -> doLogin());

        Ui.rtl(this);   // واجهة عربية: من اليمين للشمال

        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(920, 560);
        setMinimumSize(new Dimension(820, 520));
        setLocationRelativeTo(null);
        getRootPane().setDefaultButton(loginButton);

        // أول حاجة المستخدم بيكتب فيها: اسم المستخدم
        SwingUtilities.invokeLater(usernameField::requestFocusInWindow);
    }

    // ============================================================
    //  اللوحة الغامقة (يمين)
    // ============================================================

    private JPanel buildBrandPanel() {
        JPanel panel = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Ui.ESPRESSO);
                g2.fillRect(0, 0, getWidth(), getHeight());
                // شريط طوبي رفيع على الحد الفاصل، وشريط ذهبي رفيع تحته
                g2.setColor(Ui.TERRA);
                g2.fillRect(0, 0, 6, getHeight());
                g2.setColor(Ui.GOLD);
                g2.fillRect(6, 0, 2, getHeight());
                g2.dispose();
                super.paintComponent(g);
            }
        };
        panel.setOpaque(false);
        panel.setPreferredSize(new Dimension(360, 560));
        panel.setLayout(new GridBagLayout());

        JPanel inner = new JPanel();
        inner.setOpaque(false);
        inner.setLayout(new BoxLayout(inner, BoxLayout.Y_AXIS));

        JLabel title = new JLabel("نظام إدارة المطعم");
        title.setFont(new Font("Tahoma", Font.BOLD, 26));
        title.setForeground(Ui.CREAM);
        title.setAlignmentX(LEFT_ALIGNMENT);

        JLabel sub = new JLabel("RestaurantDB");
        sub.setFont(new Font("Tahoma", Font.BOLD, 15));
        sub.setForeground(Ui.GOLD);
        sub.setAlignmentX(LEFT_ALIGNMENT);

        JLabel tagline = new JLabel("الصالة · الأوردرات · الدفع · التقارير");
        tagline.setFont(Ui.FONT_SMALL);
        tagline.setForeground(new Color(0xD8C7B4));
        tagline.setAlignmentX(LEFT_ALIGNMENT);

        inner.add(title);
        inner.add(Box.createVerticalStrut(6));
        inner.add(sub);
        inner.add(Box.createVerticalStrut(22));
        inner.add(tagline);

        GridBagConstraints c = new GridBagConstraints();
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(0, 40, 0, 40);
        panel.add(inner, c);
        return panel;
    }

    // ============================================================
    //  كارت الدخول (شمال)
    // ============================================================

    private JPanel buildFormPanel() {
        JPanel holder = new JPanel(new GridBagLayout());
        holder.setBackground(Ui.CREAM);

        JPanel card = Ui.framed(new GridBagLayout());
        card.setPreferredSize(new Dimension(380, 400));

        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(0, 0, 0, 0);
        c.gridx = 0;
        c.gridy = 0;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.anchor = GridBagConstraints.WEST;

        JLabel heading = new JLabel("تسجيل الدخول");
        heading.setFont(Ui.FONT_TITLE);
        heading.setForeground(Ui.ESPRESSO);
        card.add(heading, c);

        JLabel hint = new JLabel("ادخل ببيانات الموظف عشان تبدأ الشيفت");
        hint.setFont(Ui.FONT_SMALL);
        hint.setForeground(Ui.MUTED);
        c.gridy = 1;
        c.insets = new Insets(4, 0, 22, 0);
        card.add(hint, c);

        // اسم المستخدم
        c.gridy = 2;
        c.insets = new Insets(0, 0, 6, 0);
        card.add(fieldLabel("اسم المستخدم"), c);
        Ui.field(usernameField);
        c.gridy = 3;
        c.insets = new Insets(0, 0, 16, 0);
        card.add(usernameField, c);

        // الباسورد
        c.gridy = 4;
        c.insets = new Insets(0, 0, 6, 0);
        card.add(fieldLabel("الباسورد"), c);
        Ui.field(passwordField);
        c.gridy = 5;
        c.insets = new Insets(0, 0, 22, 0);
        card.add(passwordField, c);

        // زرار الدخول بعرض الكارت
        loginButton.setPreferredSize(new Dimension(200, 44));
        c.gridy = 6;
        c.insets = new Insets(0, 0, 10, 0);
        card.add(loginButton, c);

        // رسائل الخطأ / التحقق
        messageArea.setEditable(false);
        messageArea.setLineWrap(true);
        messageArea.setWrapStyleWord(true);
        messageArea.setOpaque(false);          // شفاف، بياخد لون خلفية الكارت
        messageArea.setForeground(Ui.RED);
        messageArea.setFont(Ui.FONT_SMALL);
        c.gridy = 7;
        c.insets = new Insets(0, 0, 0, 0);
        card.add(messageArea, c);

        GridBagConstraints hc = new GridBagConstraints();
        holder.add(card, hc);
        return holder;
    }

    private JLabel fieldLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(Ui.FONT_BOLD);
        label.setForeground(Ui.ESPRESSO_2);
        return label;
    }

    // ============================================================
    //  الدخول
    // ============================================================

    /** بنقرا البيانات ونتأكد منها من الداتابيز. */
    private void doLogin() {
        String username = usernameField.getText().trim();
        String password = new String(passwordField.getPassword());

        if (username.isEmpty() || password.isEmpty()) {
            showMessage("اكتب اسم المستخدم والباسورد", Ui.RED);
            return;
        }

        loginButton.setEnabled(false);
        showMessage("بيتم التحقق...", Ui.MUTED);

        new SwingWorker<Object[], Void>() {

            @Override
            protected Object[] doInBackground() throws Exception {
                try (Connection con = DBConnection.getConnection()) {
                    String storedHash;
                    Object[] employee;

                    // (1) الطريقة الأساسية: CONVERT(..., 2) بتحوّل العمود الثنائي
                    //     (varbinary) لنص Hex عشان نقدر نقارنه في الجافا.
                    String sqlHex = "SELECT Employee_id, Name, Role, "
                                  + "       CONVERT(VARCHAR(64), Password_hash, 2) AS HashHex "
                                  + "FROM dbo.Employee "
                                  + "WHERE Username = ?";
                    try (PreparedStatement ps = con.prepareStatement(sqlHex)) {
                        ps.setString(1, username);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (!rs.next()) {
                                return null;              // مفيش موظف بالاسم ده
                            }
                            storedHash = rs.getString("HashHex");
                            employee = new Object[]{
                                    rs.getInt("Employee_id"),
                                    rs.getString("Name"),
                                    rs.getString("Role")
                            };
                        }
                    } catch (SQLException convertFailed) {
                        // (2) لو العمود نص (NVARCHAR) والـCONVERT رفض النوع ده،
                        //     بنقرا العمود زي ما هو — القيمة أصلاً نص Hex.
                        String sqlText = "SELECT Employee_id, Name, Role, "
                                       + "       Password_hash "
                                       + "FROM dbo.Employee "
                                       + "WHERE Username = ?";
                        try (PreparedStatement ps = con.prepareStatement(sqlText)) {
                            ps.setString(1, username);
                            try (ResultSet rs = ps.executeQuery()) {
                                if (!rs.next()) {
                                    return null;
                                }
                                storedHash = rs.getString("Password_hash");
                                employee = new Object[]{
                                        rs.getInt("Employee_id"),
                                        rs.getString("Name"),
                                        rs.getString("Role")
                                };
                            }
                        }
                    }

                    if (storedHash == null) {
                        return null;
                    }
                    if (!storedHash.trim().equalsIgnoreCase(PasswordUtil.sha256Hex(password))) {
                        return null;              // الباسورد غلط
                    }
                    return employee;              // صح: رقم الموظف واسمه ودوره
                }
            }

            @Override
            protected void done() {
                loginButton.setEnabled(true);
                try {
                    Object[] employee = get();   // هنا بتطلع أي exception حصلت فوق
                    if (employee == null) {
                        showMessage("اسم المستخدم أو الباسورد غلط", Ui.RED);
                        return;
                    }
                    // نجح: نفتح الشاشة الرئيسية ونقفل شاشة الدخول
                    int employeeId = (Integer) employee[0];
                    String name = (String) employee[1];
                    String role = (String) employee[2];

                    new MainFrame(employeeId, name, role).setVisible(true);
                    dispose();

                } catch (Exception ex) {
                    Throwable cause = (ex.getCause() != null) ? ex.getCause() : ex;
                    if (cause instanceof java.sql.SQLException) {
                        showMessage(DbErrors.toArabic((java.sql.SQLException) cause), Ui.RED);
                    } else {
                        showMessage("مشكلة غير متوقعة:\n" + cause.getMessage(), Ui.RED);
                    }
                }
            }
        }.execute();
    }

    private void showMessage(String message, Color color) {
        messageArea.setForeground(color);
        messageArea.setText(message);
    }

    public static void main(String[] args) {
        Ui.setup();
        SwingUtilities.invokeLater(() -> new LoginFrame().setVisible(true));
    }
}
