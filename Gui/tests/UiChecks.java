import com.formdev.flatlaf.FlatLightLaf;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.math.BigDecimal;
import java.time.LocalDate;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

public final class UiChecks {
    public static void main(String[] args) throws Exception {
        check(LocalDate.of(2024, 2, 29).equals(ReportsPanel.parseDate("29-02-2024")), "day-first date");
        check(LocalDate.of(2024, 2, 29).equals(ReportsPanel.parseDate("2024/2/29")), "year-first date");
        check(ReportsPanel.parseDate("2023-02-29") == null, "invalid date");
        check(ReportsPanel.parseDate(" ") == null, "empty date");
        check("0.00".equals(Ui.money((BigDecimal) null)), "null amount");

        SwingUtilities.invokeAndWait(() -> {
            Ui.setup();
            check(UIManager.getLookAndFeel() instanceof FlatLightLaf, "FlatLaf setup");
            JButton button = Ui.primary("دخول");
            check(button.getPreferredSize().height >= 38, "button height");

            DefaultTableModel model = new DefaultTableModel(new Object[]{"الاسم"}, 0);
            JTable table = new JTable(model);
            Ui.prepare(table);
            JScrollPane scroll = new JScrollPane(table);
            JPanel card = Ui.tableCard(scroll);
            check(scroll.getViewport().getView() == table, "table retained in card");
            card.setSize(400, 200);
            card.doLayout();
            scroll.doLayout();
            scroll.getViewport().doLayout();
            BufferedImage image = new BufferedImage(400, 200, BufferedImage.TYPE_INT_ARGB);
            Graphics2D graphics = image.createGraphics();
            try {
                card.paint(graphics);
                model.addRow(new Object[]{"عنصر"});
                card.paint(graphics);
            } finally {
                graphics.dispose();
            }
            Ui.rtl(card);
            check(!card.getComponentOrientation().isLeftToRight(), "Arabic orientation");

            JPanel[] panels = {
                    new TablesPanel(null), new OrderPanel(null), new PaymentPanel(null),
                    new MenuPanel(null), new ReportsPanel(null)
            };
            for (JPanel panel : panels) {
                check(!panel.getComponentOrientation().isLeftToRight(), "panel orientation");
                panel.setSize(1024, 640);
                layoutTree(panel);
                BufferedImage preview = new BufferedImage(1024, 640, BufferedImage.TYPE_INT_ARGB);
                Graphics2D panelGraphics = preview.createGraphics();
                try {
                    panel.paint(panelGraphics);
                } finally {
                    panelGraphics.dispose();
                }
            }
            check(!findButton(panels[1], "تأكيد الأوردر").isEnabled(), "order confirmation without selection");
            check(!findButton(panels[2], "تحصيل الدفع").isEnabled(), "payment without selection");
        });
        System.out.println("UI and date checks passed");
    }

    private static void layoutTree(Container container) {
        container.doLayout();
        for (Component child : container.getComponents()) {
            if (child instanceof Container) {
                layoutTree((Container) child);
            }
        }
    }

    private static JButton findButton(Container container, String text) {
        for (Component child : container.getComponents()) {
            if (child instanceof JButton && text.equals(((JButton) child).getText())) {
                return (JButton) child;
            }
            if (child instanceof Container) {
                JButton found = findButton((Container) child, text);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static void check(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError(description);
        }
    }
}
