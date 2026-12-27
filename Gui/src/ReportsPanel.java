import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * ============================================================
 *  ReportsPanel - شاشة التقارير
 * ============================================================
 *
 *  تابين:
 *    1) المبيعات اليومية  → من الـview dbo.vw_DailySales
 *       كل يوم فيه: عدد الأوردرات المدفوعة، الإيراد، كاش، كارت، متوسط الفاتورة.
 *    2) الأكثر مبيعًا     → من الـview dbo.vw_SalesByItem
 *       كل صنف: الكمية اللي اتباعت والإيراد بتاعه.
 *
 *  التقارير مبنية على جدول Payment، يعني الأوردرات المدفوعة بس.
 *  الأوردر المفتوح أو الملغي مش بيظهر فيها (وده المطلوب في FR-32).
 *
 *  في كل تاب: من تاريخ / إلى تاريخ، والافتراضي النهاردة.
 *  الفلترة بتتعمل في الاستعلام نفسه بـBETWEEN على عمود Sales_date.
 */
public class ReportsPanel extends JPanel implements RefreshablePanel {

    private static final String SQL_DAILY =
            "SELECT Sales_date, PaidOrders, Revenue, CashTotal, CardTotal, AvgOrderValue "
                    + "FROM dbo.vw_DailySales "
                    + "WHERE Sales_date BETWEEN ? AND ? "
                    + "ORDER BY Sales_date DESC";

    private static final String SQL_BY_ITEM =
            "SELECT Sales_date, MenuItem_name, QuantitySold, Revenue "
                    + "FROM dbo.vw_SalesByItem "
                    + "WHERE Sales_date BETWEEN ? AND ? "
                    + "ORDER BY QuantitySold DESC, Revenue DESC";

    private final MainFrame main;

    // ---------- تاب المبيعات اليومية ----------
    private final JTextField dailyFromField = new JTextField(today(), 10);
    private final JTextField dailyToField = new JTextField(today(), 10);
    private final DefaultTableModel dailyModel = new DefaultTableModel(
            new String[]{"التاريخ", "عدد الأوردرات", "الإيراد", "كاش", "كارت", "متوسط الفاتورة"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable dailyTable = new JTable(dailyModel);
    private final JLabel dailySummary = new JLabel(" ");
    private final JButton dailyRefresh = Ui.primary("عرض");

    // ---------- تاب الأكثر مبيعًا ----------
    private final JTextField itemFromField = new JTextField(today(), 10);
    private final JTextField itemToField = new JTextField(today(), 10);
    private final DefaultTableModel itemModel = new DefaultTableModel(
            new String[]{"التاريخ", "الصنف", "الكمية المبيعة", "الإيراد"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable itemTable = new JTable(itemModel);
    private final JLabel itemSummary = new JLabel(" ");
    private final JButton itemRefresh = Ui.primary("عرض");

    private final JLabel statusLabel = new JLabel(" ");

    public ReportsPanel(MainFrame main) {
        this.main = main;
        setLayout(new BorderLayout(0, 12));
        setBorder(BorderFactory.createEmptyBorder(18, 20, 12, 20));

        // ---------- تاب المبيعات اليومية ----------
        Ui.prepare(dailyTable);
        for (int i = 0; i < 6; i++) {
            dailyTable.getColumnModel().getColumn(i).setPreferredWidth(120);
        }
        dailySummary.setFont(new Font("Tahoma", Font.BOLD, 15));
        dailySummary.setForeground(Ui.ESPRESSO);

        JPanel dailyTab = new JPanel(new BorderLayout(0, 12));
        dailyTab.setOpaque(false);
        dailyTab.setBorder(BorderFactory.createEmptyBorder(14, 2, 2, 2));
        dailyTab.add(buildDateRow(dailyFromField, dailyToField, dailyRefresh), BorderLayout.NORTH);
        dailyTab.add(Ui.tableCard(new JScrollPane(dailyTable)), BorderLayout.CENTER);
        dailyTab.add(Ui.highlight(dailySummary), BorderLayout.SOUTH);

        // ---------- تاب الأكثر مبيعًا ----------
        Ui.prepare(itemTable);
        itemTable.getColumnModel().getColumn(0).setPreferredWidth(110);
        itemTable.getColumnModel().getColumn(1).setPreferredWidth(240);
        itemTable.getColumnModel().getColumn(2).setPreferredWidth(120);
        itemTable.getColumnModel().getColumn(3).setPreferredWidth(120);
        itemSummary.setFont(new Font("Tahoma", Font.BOLD, 15));
        itemSummary.setForeground(Ui.ESPRESSO);

        JPanel itemTab = new JPanel(new BorderLayout(0, 12));
        itemTab.setOpaque(false);
        itemTab.setBorder(BorderFactory.createEmptyBorder(14, 2, 2, 2));
        itemTab.add(buildDateRow(itemFromField, itemToField, itemRefresh), BorderLayout.NORTH);
        itemTab.add(Ui.tableCard(new JScrollPane(itemTable)), BorderLayout.CENTER);
        itemTab.add(Ui.highlight(itemSummary), BorderLayout.SOUTH);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("المبيعات اليومية", dailyTab);
        tabs.addTab("الأكثر مبيعًا", itemTab);
        tabs.setOpaque(false);
        // شكل "كارت" للتابات الداخلية: أوضح إنها فلتر جوه الشاشة،
        // وبيمنع الخط الأزرق الافتراضي اللي كان بيطلع مع الشكل العادي.
        tabs.putClientProperty("JTabbedPane.tabType", "card");

        Ui.statusLine(statusLabel);

        JPanel top = new JPanel(new BorderLayout(0, 6));
        top.setOpaque(false);
        top.add(Ui.screenHeader("التقارير",
                        "المبيعات اليومية والأصناف الأكثر مبيعًا. التقارير بتتحسب من المدفوع بس."),
                BorderLayout.CENTER);

        add(top, BorderLayout.NORTH);
        add(tabs, BorderLayout.CENTER);
        add(statusLabel, BorderLayout.SOUTH);

        dailyRefresh.addActionListener(e -> loadDailySales());
        itemRefresh.addActionListener(e -> loadSalesByItem());

        Ui.rtl(this);   // واجهة عربية: من اليمين للشمال
    }

    /** صف التاريخ + زرار العرض. */
    private JPanel buildDateRow(JTextField fromField, JTextField toField, JButton refresh) {
        JLabel fromLabel = new JLabel("من تاريخ:");
        fromLabel.setFont(Ui.FONT_BOLD);
        fromLabel.setForeground(Ui.ESPRESSO_2);
        JLabel toLabel = new JLabel("إلى:");
        toLabel.setFont(Ui.FONT_BOLD);
        toLabel.setForeground(Ui.ESPRESSO_2);

        Ui.field(fromField);
        Ui.field(toField);
        fromField.setPreferredSize(new Dimension(140, 38));
        toField.setPreferredSize(new Dimension(140, 38));

        JLabel hint = new JLabel("سنة-شهر-يوم، مثال: " + today() + "  (أو 27-12-2026)");
        hint.setForeground(Ui.MUTED);
        hint.setFont(Ui.FONT_SMALL);

        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 0));
        row.setOpaque(false);
        row.add(fromLabel);
        row.add(fromField);
        row.add(toLabel);
        row.add(toField);
        row.add(refresh);
        row.add(hint);

        JPanel card = Ui.framed(new BorderLayout());
        card.add(row, BorderLayout.EAST);
        return card;
    }

    @Override
    public void refreshData() {
        loadDailySales();
        loadSalesByItem();
    }

    // ============================================================
    //  تقرير المبيعات اليومية
    // ============================================================

    private void loadDailySales() {
        LocalDate from = parseDate(dailyFromField.getText());
        LocalDate to = parseDate(dailyToField.getText());
        if (from == null || to == null) {
            Ui.error(this, "التاريخ لازم يكون بالشكل: سنة-شهر-يوم\nمثال: " + today()
                    + "  أو  27-12-2026");
            return;
        }
        if (from.isAfter(to)) {
            Ui.error(this, "تاريخ البداية بعد تاريخ النهاية.");
            return;
        }

        dailyRefresh.setEnabled(false);
        Ui.setStatus(statusLabel, "بيتم تحميل تقرير المبيعات...", true);

        new SwingWorker<List<Object[]>, Void>() {

            @Override
            protected List<Object[]> doInBackground() throws Exception {
                List<Object[]> rows = new ArrayList<>();

                try (Connection con = DBConnection.getConnection();
                     PreparedStatement ps = con.prepareStatement(SQL_DAILY)) {
                    ps.setDate(1, Date.valueOf(from));
                    ps.setDate(2, Date.valueOf(to));

                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            rows.add(new Object[]{
                                    String.valueOf(rs.getDate("Sales_date")),
                                    rs.getInt("PaidOrders"),
                                    rs.getBigDecimal("Revenue"),
                                    rs.getBigDecimal("CashTotal"),
                                    rs.getBigDecimal("CardTotal"),
                                    rs.getBigDecimal("AvgOrderValue")
                            });
                        }
                    }
                }
                return rows;
            }

            @Override
            protected void done() {
                dailyRefresh.setEnabled(true);
                try {
                    List<Object[]> rows = get();
                    dailyModel.setRowCount(0);

                    BigDecimal revenueSum = BigDecimal.ZERO;
                    int ordersSum = 0;

                    for (Object[] row : rows) {
                        BigDecimal revenue = (BigDecimal) row[2];
                        revenueSum = revenueSum.add(revenue);
                        ordersSum += (Integer) row[1];

                        dailyModel.addRow(new Object[]{
                                row[0],
                                row[1],
                                Ui.money(revenue),
                                Ui.money((BigDecimal) row[3]),
                                Ui.money((BigDecimal) row[4]),
                                Ui.money((BigDecimal) row[5])
                        });
                    }

                    dailySummary.setText("إجمالي الفترة: " + Ui.money(revenueSum)
                            + " ج.م   —   عدد الأوردرات المدفوعة: " + ordersSum);
                    Ui.setStatus(statusLabel, "تقرير المبيعات: " + rows.size() + " يوم", true);

                } catch (Exception ex) {
                    Ui.setStatus(statusLabel, "مش قادر أحمّل التقرير", false);
                    Ui.error(ReportsPanel.this, errorText(ex));
                }
            }
        }.execute();
    }

    // ============================================================
    //  تقرير الأكثر مبيعًا
    // ============================================================

    private void loadSalesByItem() {
        LocalDate from = parseDate(itemFromField.getText());
        LocalDate to = parseDate(itemToField.getText());
        if (from == null || to == null) {
            Ui.error(this, "التاريخ لازم يكون بالشكل: سنة-شهر-يوم\nمثال: " + today()
                    + "  أو  27-12-2026");
            return;
        }
        if (from.isAfter(to)) {
            Ui.error(this, "تاريخ البداية بعد تاريخ النهاية.");
            return;
        }

        itemRefresh.setEnabled(false);

        new SwingWorker<List<Object[]>, Void>() {

            @Override
            protected List<Object[]> doInBackground() throws Exception {
                List<Object[]> rows = new ArrayList<>();

                try (Connection con = DBConnection.getConnection();
                     PreparedStatement ps = con.prepareStatement(SQL_BY_ITEM)) {
                    ps.setDate(1, Date.valueOf(from));
                    ps.setDate(2, Date.valueOf(to));

                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            rows.add(new Object[]{
                                    String.valueOf(rs.getDate("Sales_date")),
                                    rs.getString("MenuItem_name"),
                                    rs.getInt("QuantitySold"),
                                    rs.getBigDecimal("Revenue")
                            });
                        }
                    }
                }
                return rows;
            }

            @Override
            protected void done() {
                itemRefresh.setEnabled(true);
                try {
                    List<Object[]> rows = get();
                    itemModel.setRowCount(0);

                    int quantitySum = 0;
                    for (Object[] row : rows) {
                        quantitySum += (Integer) row[2];
                        itemModel.addRow(new Object[]{
                                row[0],
                                row[1],
                                row[2],
                                Ui.money((BigDecimal) row[3])
                        });
                    }

                    itemSummary.setText("عدد الأصناف: " + rows.size()
                            + "   —   إجمالي الكميات المبيعة: " + quantitySum);

                } catch (Exception ex) {
                    Ui.error(ReportsPanel.this, errorText(ex));
                }
            }
        }.execute();
    }

    // ============================================================
    //  أدوات مساعدة
    // ============================================================

    private static String today() {
        return LocalDate.now().toString();   // بالشكل 2026-12-22
    }

    /**
     * الأشكال المقبولة للتاريخ. أول واحد هو الرسمي (سنة-شهر-يوم)،
     * والباقي عشان لو المستخدم كتب يوم-شهر-سنة أو استخدم "/" بدل "-"
     * أو كتب الشهر/اليوم برقم واحد (2026-12-1).
     */
    private static final DateTimeFormatter[] DATE_FORMATS = {
            strict("uuuu-M-d"),
            strict("uuuu/M/d"),
            strict("d-M-uuuu"),
            strict("d/M/uuuu")
    };

    /** STRICT عشان تاريخ زي 31-02 ما يتحولش لآخر يوم في الشهر بالسكوت. */
    private static DateTimeFormatter strict(String pattern) {
        return DateTimeFormatter.ofPattern(pattern)
                .withResolverStyle(java.time.format.ResolverStyle.STRICT);
    }

    /** بتحوّل النص لتاريخ، وبترجّع null لو الشكل غلط. */
    private static LocalDate parseDate(String text) {
        if (text == null) {
            return null;
        }
        String value = text.trim().replace(" ", "");
        if (value.isEmpty()) {
            return null;
        }
        for (DateTimeFormatter format : DATE_FORMATS) {
            try {
                return LocalDate.parse(value, format);
            } catch (DateTimeParseException ignored) {
                // الشكل ده مش ماشي، بنجرّب اللي بعده
            }
        }
        return null;
    }

    private String errorText(Exception ex) {
        Throwable cause = (ex.getCause() != null) ? ex.getCause() : ex;
        if (cause instanceof java.sql.SQLException) {
            return DbErrors.toArabic((java.sql.SQLException) cause);
        }
        return "مشكلة غير متوقعة: " + cause.getMessage();
    }
}
