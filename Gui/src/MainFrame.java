import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * ============================================================
 *  MainFrame - الشاشة الرئيسية (بيت التنقل)
 * ============================================================
 *
 *  بعد الدخول، الشاشة دي بتفتح وبتجمع كل الشاشات في تابات:
 *
 *     الطرابيز  |  الأوردر  |  الدفع  |  المنيو  |  التقارير  |  الموظفين
 *
 *  كل تاب عبارة عن JPanel لوحده في ملف لوحده، وكلهم بيعملوا
 *  implements RefreshablePanel.
 *
 *  فكرة مهمة: لما المستخدم يفتح تاب، بننادي refreshData() بتاعته،
 *  فالبيانات بتتحمل من الداتابيز في اللحظة دي — مش مرة واحدة عند فتح
 *  البرنامج. يعني لو طرابيزة اتفتح عليها أوردر من شاشة تانية،
 *  لما ترجع لشاشة الطرابيز هتلاقيها محدّثة.
 *
 *  الشاشة دي كمان هي اللي بتعرف مين الموظف اللي داخل (رقمه واسمه ودوره)،
 *  وكل الشاشات بتاخد منه الرقم ده عشان تسجله في الأوردر والدفع.
 *
 *  الشكل:
 *    - هيدر غامق (بني محمّص) فيه اسم البرنامج + اسم الموظف + تسجيل خروج،
 *      وتحته خط ذهبي رفيع بيفصل الهيدر عن المحتوى.
 *    - التابات في النص، والتاب المفتوح تحته خط طوبي (لون العلامة).
 *    - فوتر هادي تحت فيه حالة البرنامج وآخر نتيجة.
 */
public class MainFrame extends JFrame {

    private final int employeeId;
    private final String employeeName;
    private final String role;

    private final JTabbedPane tabs = new JTabbedPane();
    private final JLabel statusBar = new JLabel(" ");
    private final JLabel statusDot = new JLabel("●");

    private final TablesPanel tablesPanel;
    private final OrderPanel orderPanel;
    private final PaymentPanel paymentPanel;
    private final MenuPanel menuPanel;
    private final ReportsPanel reportsPanel;
    private final EmployeesPanel employeesPanel;

    public MainFrame(int employeeId, String employeeName, String role) {
        super("نظام إدارة المطعم - RestaurantDB");

        this.employeeId = employeeId;
        this.employeeName = employeeName;
        this.role = role;

        // ---------- إنشاء الشاشات (كل واحدة بتاخد الشاشة الأم عشان تتنقل بينهم) ----------
        tablesPanel    = new TablesPanel(this);
        orderPanel     = new OrderPanel(this);
        paymentPanel   = new PaymentPanel(this);
        menuPanel      = new MenuPanel(this);
        reportsPanel   = new ReportsPanel(this);
        employeesPanel = new EmployeesPanel(this);

        tabs.addTab("الطرابيز", tablesPanel);
        tabs.addTab("الأوردر", orderPanel);
        tabs.addTab("الدفع", paymentPanel);
        tabs.addTab("المنيو", menuPanel);
        tabs.addTab("التقارير", reportsPanel);
        tabs.addTab("الموظفين", employeesPanel);

        // كل ما تاب يتفتح، بنحمّل بياناته من جديد
        tabs.addChangeListener(e -> {
            Component selected = tabs.getSelectedComponent();
            if (selected instanceof RefreshablePanel) {
                ((RefreshablePanel) selected).refreshData();
            }
        });

        tabs.setBorder(BorderFactory.createEmptyBorder(10, 12, 0, 12));
        tabs.setOpaque(false);
        tabs.setTabLayoutPolicy(JTabbedPane.SCROLL_TAB_LAYOUT);

        JPanel content = new JPanel(new BorderLayout());
        content.setBackground(Ui.CREAM);
        content.add(tabs, BorderLayout.CENTER);

        add(buildHeader(), BorderLayout.NORTH);
        add(content, BorderLayout.CENTER);
        add(buildFooter(), BorderLayout.SOUTH);

        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1240, 800);
        setMinimumSize(new Dimension(1080, 680));
        setLocationRelativeTo(null);

        // واجهة عربية: الاتجاه من اليمين للشمال
        // (Ui.rtl على الشاشة بتحط الاتجاه على المحتوى بس، عشان زرار
        //  الإغلاق يفضل على اليمين زي أي برنامج ويندوز)
        Ui.rtl(this);

        // أول تحميل لشاشة الطرابيز
        SwingUtilities.invokeLater(tablesPanel::refreshData);
        SwingUtilities.invokeLater(tabs::requestFocusInWindow);
    }

    // ============================================================
    //  بيانات الموظف اللي داخل (بتستخدمها الشاشات التانية)
    // ============================================================

    public int getEmployeeId() {
        return employeeId;
    }

    public String getEmployeeName() {
        return employeeName;
    }

    public String getRole() {
        return role;
    }

    /**
     * هل الموظف اللي داخل مدير؟
     *
     * الدور جاي من عمود Role في جدول Employee وقت تسجيل الدخول،
     * والشاشات بتسأل السؤال ده بدل ما تفتكر إن كل اللي فتح البرنامج مدير.
     * القاعدة نفسها في Permissions عشان تبقى في مكان واحد.
     */
    public boolean isManager() {
        return Permissions.isManager(role);
    }

    /** اسم الدور بالعربي (مدير / ويتر) للعرض في الهيدر. */
    public String getRoleArabic() {
        return Permissions.roleArabic(role);
    }

    // ============================================================
    //  التنقل بين الشاشات
    // ============================================================

    /** يفتح تاب الأوردر على أوردر معيّن (بيتندّه من شاشة الطرابيز). */
    public void showOrderTab(int orderId) {
        orderPanel.setPendingOrder(orderId);
        if (tabs.getSelectedComponent() == orderPanel) {
            orderPanel.refreshData();
        } else {
            tabs.setSelectedComponent(orderPanel);   // الـlistener فوق هو اللي بيحمّل
        }
    }

    /** يفتح تاب الدفع على أوردر معيّن (بيتندّه من شاشة الأوردر بعد التأكيد). */
    public void showPaymentTab(int orderId) {
        paymentPanel.setPendingOrder(orderId);
        if (tabs.getSelectedComponent() == paymentPanel) {
            paymentPanel.refreshData();
        } else {
            tabs.setSelectedComponent(paymentPanel);
        }
    }

    /** شريط الحالة اللي تحت: كل شاشة بتكتب فيه آخر نتيجة. */
    public void setStatus(String text, boolean ok) {
        Ui.setStatus(statusBar, text, ok);
        statusDot.setForeground(ok ? Ui.GREEN : Ui.RED);
    }

    // ============================================================
    //  أجزاء الشاشة
    // ============================================================

    /** الهيدر: بني محمّص غامق + خط ذهبي رفيع تحت، والمحتوى كله فاتح. */
    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Ui.ESPRESSO);
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.setColor(Ui.GOLD);
                g2.fillRect(0, getHeight() - 3, getWidth(), 3);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        header.setOpaque(false);
        header.setBorder(BorderFactory.createEmptyBorder(14, 20, 17, 20));

        // اسم البرنامج (على اليمين في واجهة عربية)
        JLabel title = new JLabel("نظام إدارة المطعم");
        title.setFont(Ui.FONT_TITLE);
        title.setForeground(Ui.CREAM);

        JLabel subtitle = new JLabel("RestaurantDB  ·  الصالة والطلبات والدفع");
        subtitle.setFont(Ui.FONT_SMALL);
        subtitle.setForeground(new Color(0xD8C7B4));

        JPanel brand = new JPanel(new java.awt.GridLayout(0, 1, 0, 3));
        brand.setOpaque(false);
        brand.add(title);
        brand.add(subtitle);

        // اسم الموظف + الدور في كبسولة فاتحة
        JLabel welcome = new JLabel("  " + employeeName + "  ·  " + Permissions.roleArabic(role) + "  ");
        welcome.setFont(Ui.FONT_BOLD);
        welcome.setForeground(Ui.ESPRESSO);

        JPanel chip = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Ui.CREAM);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
                g2.dispose();
                super.paintComponent(g);
            }
        };
        chip.setOpaque(false);
        chip.setBorder(BorderFactory.createEmptyBorder(5, 14, 5, 14));
        chip.add(welcome, BorderLayout.CENTER);

        JButton logout = Ui.secondary("تسجيل خروج");
        logout.addActionListener(e -> logout());

        JPanel right = new JPanel(new FlowLayout(FlowLayout.TRAILING, 10, 0));
        right.setOpaque(false);
        right.add(chip);
        right.add(logout);

        header.add(brand, BorderLayout.EAST);
        header.add(right, BorderLayout.WEST);
        Ui.rtl(header);
        return header;
    }

    /** الفوتر: خلفية بيضا + خط رفيع فوق، فيه آخر نتيجة على اليمين ومعلومات البرنامج على الشمال. */
    private JPanel buildFooter() {
        statusDot.setFont(new Font("Dialog", Font.PLAIN, 12));
        statusDot.setForeground(Ui.GREEN);
        statusDot.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 6));

        Ui.statusLine(statusBar);

        JPanel statusWrap = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0));
        statusWrap.setOpaque(false);
        statusWrap.add(statusDot);
        statusWrap.add(statusBar);

        JLabel version = new JLabel("RestaurantDB  ·  SQL Server   ");
        version.setFont(Ui.FONT_SMALL);
        version.setForeground(Ui.MUTED);

        JPanel footer = new JPanel(new BorderLayout());
        footer.setBackground(Ui.SURFACE);
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Ui.LINE),
                BorderFactory.createEmptyBorder(6, 18, 6, 18)));
        footer.add(statusWrap, BorderLayout.EAST);
        footer.add(version, BorderLayout.WEST);
        Ui.rtl(footer);
        return footer;
    }

    private void logout() {
        if (!Ui.confirm(this, "تحب تخرج وتسجل دخول بموظف تاني؟")) {
            return;
        }
        dispose();
        new LoginFrame().setVisible(true);
    }
}
