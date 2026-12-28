import com.formdev.flatlaf.FlatLightLaf;
import java.awt.*;
import java.awt.event.*;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.util.*;
import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;

@SuppressWarnings("serial")
public final class Ui {

    public static final Color ESPRESSO     = new Color(0x3B2A23);
    public static final Color ESPRESSO_2   = new Color(0x5B463A);
    public static final Color CREAM        = new Color(0xFAF5EC);
    public static final Color SURFACE      = new Color(0xFFFFFF);
    public static final Color SAND         = new Color(0xEFE4D2);
    public static final Color LINE         = new Color(0xE2D5C2);
    public static final Color TERRA        = new Color(0xB5502F);
    public static final Color TERRA_HOVER  = new Color(0xC25C38);
    public static final Color TERRA_DARK   = new Color(0x8E3D24);
    public static final Color GOLD         = new Color(0xC99A2E);
    public static final Color GOLD_HOVER   = new Color(0xD9AC45);
    public static final Color GOLD_DARK    = new Color(0xA87D1F);
    public static final Color OLIVE        = new Color(0x5C6B3C);
    public static final Color MUTED        = new Color(0x7A6A5C);
    public static final Color GREEN        = new Color(0x2F6B45);
    public static final Color GREEN_TEXT   = new Color(0x245B36);
    public static final Color GREEN_BG     = new Color(0xE3EFE6);
    public static final Color RED          = new Color(0xA63A28);
    public static final Color RED_TEXT     = new Color(0x8E2F1F);
    public static final Color RED_BG       = new Color(0xFAE7E2);
    public static final Color DISABLED_BG  = new Color(0xEDE4D6);
    public static final Color DISABLED_FG  = new Color(0xA2937F);
    public static final Color ROW_ALT      = new Color(0xFBF7F0);
    public static final Color GOLD_SOFT    = new Color(0xFBF1D9);

    private static final String FAMILY = java.util.Arrays.asList(
            GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames())
            .contains("Tahoma") ? "Tahoma" : Font.DIALOG;
    public static final Font FONT        = new Font(FAMILY, Font.PLAIN, 14);
    public static final Font FONT_BOLD   = new Font(FAMILY, Font.BOLD, 14);
    public static final Font FONT_SMALL  = new Font(FAMILY, Font.PLAIN, 12);
    public static final Font FONT_HEADING = new Font(FAMILY, Font.BOLD, 16);
    public static final Font FONT_TITLE  = new Font(FAMILY, Font.BOLD, 20);
    public static final Font FONT_BIG    = new Font(FAMILY, Font.BOLD, 22);

    public static final int PAD = 16;
    public static final int GAP = 10;

    private static final ThreadLocal<DecimalFormat> MONEY =
            ThreadLocal.withInitial(() -> new DecimalFormat("#,##0.00"));

    private Ui() {
    }

    public static void setup() {
        FlatLightLaf.setup();

        UIManager.put("Component.arc", 10);
        UIManager.put("Component.focusWidth", 2);
        UIManager.put("Button.arc", 10);
        UIManager.put("TextComponent.arc", 8);
        UIManager.put("ScrollBar.width", 12);
        UIManager.put("ScrollBar.thumbArc", 12);
        UIManager.put("ScrollBar.thumbInsets", new Insets(2, 2, 2, 2));

        for (String key : new String[]{
                "Label.font", "Button.font", "TextField.font", "PasswordField.font",
                "TextArea.font", "ComboBox.font", "CheckBox.font", "RadioButton.font",
                "Table.font", "List.font", "Spinner.font", "OptionPane.messageFont",
                "OptionPane.buttonFont", "TitledBorder.font", "FormattedTextField.font"}) {
            UIManager.put(key, FONT);
        }
        UIManager.put("TableHeader.font", FONT_BOLD);
        UIManager.put("TabbedPane.font", FONT_BOLD);

        UIManager.put("Component.accentColor", TERRA);
        UIManager.put("Component.focusColor", TERRA);
        UIManager.put("Component.focusedBorderColor", TERRA);
        UIManager.put("Component.borderColor", LINE);
        UIManager.put("Component.disabledBorderColor", SAND);
        UIManager.put("Component.selectionBackground", TERRA);
        UIManager.put("Component.selectionForeground", Color.WHITE);

        UIManager.put("Panel.background", CREAM);
        UIManager.put("OptionPane.background", CREAM);
        UIManager.put("OptionPane.messageForeground", ESPRESSO);
        UIManager.put("Label.foreground", ESPRESSO);

        UIManager.put("TextField.background", SURFACE);
        UIManager.put("TextField.foreground", ESPRESSO);
        UIManager.put("TextField.placeholderForeground", MUTED);
        UIManager.put("TextField.caretForeground", ESPRESSO);
        UIManager.put("PasswordField.background", SURFACE);
        UIManager.put("PasswordField.foreground", ESPRESSO);

        UIManager.put("ComboBox.background", SURFACE);
        UIManager.put("ComboBox.foreground", ESPRESSO);
        UIManager.put("ComboBox.buttonBackground", SAND);
        UIManager.put("ComboBox.selectionBackground", TERRA);
        UIManager.put("ComboBox.selectionForeground", Color.WHITE);

        UIManager.put("Table.background", SURFACE);
        UIManager.put("Table.foreground", ESPRESSO);
        UIManager.put("Table.selectionBackground", TERRA);
        UIManager.put("Table.selectionForeground", Color.WHITE);
        UIManager.put("Table.gridColor", LINE);
        UIManager.put("TableHeader.background", ESPRESSO);
        UIManager.put("TableHeader.foreground", CREAM);
        UIManager.put("TableHeader.separatorColor", ESPRESSO);
        UIManager.put("TableHeader.bottomSeparatorColor", ESPRESSO);
        UIManager.put("Table.showHorizontalLines", Boolean.FALSE);
        UIManager.put("Table.showVerticalLines", Boolean.FALSE);

        UIManager.put("TabbedPane.background", CREAM);
        UIManager.put("TabbedPane.tabAreaBackground", CREAM);
        UIManager.put("TabbedPane.disabledBackground", CREAM);
        UIManager.put("TabbedPane.foreground", ESPRESSO_2);
        UIManager.put("TabbedPane.selectedBackground", SURFACE);
        UIManager.put("TabbedPane.selectedForeground", ESPRESSO);
        UIManager.put("TabbedPane.underlineColor", TERRA);
        UIManager.put("TabbedPane.hoverColor", SAND);
        UIManager.put("TabbedPane.focusColor", SURFACE);
        UIManager.put("TabbedPane.tabHeight", 40);
        UIManager.put("TabbedPane.showTabSeparators", Boolean.FALSE);
        UIManager.put("TabbedPane.contentAreaColor", CREAM);
        UIManager.put("TabbedPane.tabType", "card");

        UIManager.put("ScrollPane.background", CREAM);
        UIManager.put("Viewport.background", SURFACE);
        UIManager.put("SplitPane.background", CREAM);
        UIManager.put("SplitPaneDivider.style", "plain");
        UIManager.put("SplitPaneDivider.gripColor", LINE);
        UIManager.put("Spinner.background", SURFACE);
        UIManager.put("CheckBox.foreground", ESPRESSO);
        UIManager.put("ToolTip.background", ESPRESSO);
        UIManager.put("ToolTip.foreground", CREAM);

        UIManager.put("OptionPane.okButtonText", "موافق");
        UIManager.put("OptionPane.cancelButtonText", "إلغاء");
        UIManager.put("OptionPane.yesButtonText", "أيوه");
        UIManager.put("OptionPane.noButtonText", "لأ");
    }

    public static void rtl(Component component) {
        component.applyComponentOrientation(java.awt.ComponentOrientation.RIGHT_TO_LEFT);
    }

    public static void rtl(java.awt.Window window) {
        if (window instanceof javax.swing.RootPaneContainer) {
            ((javax.swing.RootPaneContainer) window).getRootPane().getContentPane()
                    .applyComponentOrientation(java.awt.ComponentOrientation.RIGHT_TO_LEFT);
        }
    }

    public static void fitWindow(Window window, Dimension preferred, Dimension minimum) {
        GraphicsConfiguration screen = window.getGraphicsConfiguration();
        Rectangle bounds = screen.getBounds();
        Insets insets = Toolkit.getDefaultToolkit().getScreenInsets(screen);
        int width = Math.max(1, bounds.width - insets.left - insets.right);
        int height = Math.max(1, bounds.height - insets.top - insets.bottom);
        window.setMinimumSize(new Dimension(Math.min(minimum.width, width), Math.min(minimum.height, height)));
        window.setSize(Math.min(preferred.width, width), Math.min(preferred.height, height));
        window.setLocationRelativeTo(null);
    }

    public static String money(BigDecimal value) {
        return value == null ? "0.00" : MONEY.get().format(value);
    }

    public static String money(double value) {
        return MONEY.get().format(value);
    }

    public enum Kind {

        PRIMARY,

        BRAND,

        SECONDARY,

        DANGER,

        GHOST
    }

    public static JButton primary(String text) {
        return new StyledButton(text, Kind.PRIMARY);
    }

    public static JButton brand(String text) {
        return new StyledButton(text, Kind.BRAND);
    }

    public static JButton secondary(String text) {
        return new StyledButton(text, Kind.SECONDARY);
    }

    public static JButton danger(String text) {
        return new StyledButton(text, Kind.DANGER);
    }

    public static JButton ghost(String text) {
        return new StyledButton(text, Kind.GHOST);
    }

    public static final class StyledButton extends JButton {

        private final Kind kind;
        private boolean hover;

        StyledButton(String text, Kind kind) {
            super(text);
            this.kind = kind;
            setFont(FONT_BOLD);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(BorderFactory.createEmptyBorder(9, 16, 9, 16));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hover = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hover = false;
                    repaint();
                }
            });
        }

        @Override
        public Dimension getPreferredSize() {
            Dimension d = super.getPreferredSize();
            return new Dimension(d.width, Math.max(d.height, 38));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            Color fill;
            Color text;
            Color border = null;

            if (!isEnabled()) {
                fill = DISABLED_BG;
                text = DISABLED_FG;
                border = SAND;
            } else {
                boolean down = getModel().isPressed();
                switch (kind) {
                    case PRIMARY:
                        fill = down ? GOLD_DARK : (hover ? GOLD_HOVER : GOLD);
                        text = ESPRESSO;
                        break;
                    case BRAND:
                        fill = down ? TERRA_DARK : (hover ? TERRA_HOVER : TERRA);
                        text = Color.WHITE;
                        break;
                    case DANGER:
                        fill = down ? new Color(0xF3D9D2) : (hover ? RED_BG : SURFACE);
                        text = RED;
                        border = new Color(0xE8C3BA);
                        break;
                    case GHOST:
                        fill = down ? SAND : (hover ? SAND : CREAM);
                        text = ESPRESSO_2;
                        break;
                    case SECONDARY:
                    default:
                        fill = down ? new Color(0xE5D7C1) : (hover ? SAND : SURFACE);
                        text = ESPRESSO;
                        border = LINE;
                        break;
                }
            }

            g2.setColor(fill);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);

            if (border != null) {
                g2.setColor(border);
                g2.setStroke(new BasicStroke(1f));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
            }

            if (isFocusOwner() && isEnabled()) {
                g2.setColor(new Color(0xC99A2E));
                g2.setStroke(new BasicStroke(1.6f));
                g2.drawRoundRect(2, 2, getWidth() - 5, getHeight() - 5, 8, 8);
            }
            g2.dispose();

            setForeground(text);
            super.paintComponent(g);
        }
    }

    public static JPanel card(java.awt.LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setOpaque(false);
        panel.setBorder(BorderFactory.createEmptyBorder(PAD, PAD, PAD, PAD));
        panel.putClientProperty("card", Boolean.TRUE);
        return panel;
    }

    public static JPanel framed(java.awt.LayoutManager layout) {
        JPanel panel = new JPanel(layout) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(SURFACE);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                g2.setColor(LINE);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        panel.setOpaque(false);
        panel.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        return panel;
    }

    public static JPanel screenHeader(String title, String subtitle) {
        JLabel t = new JLabel(title);
        t.setFont(FONT_TITLE);
        t.setForeground(ESPRESSO);

        JLabel s = new JLabel(subtitle);
        s.setFont(FONT_SMALL);
        s.setForeground(MUTED);

        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new javax.swing.BoxLayout(text, javax.swing.BoxLayout.Y_AXIS));
        t.setAlignmentX(Component.RIGHT_ALIGNMENT);
        s.setAlignmentX(Component.RIGHT_ALIGNMENT);
        text.add(t);
        text.add(javax.swing.Box.createVerticalStrut(3));
        text.add(s);

        JPanel wrap = new JPanel(new java.awt.BorderLayout());
        wrap.setOpaque(false);
        wrap.setBorder(BorderFactory.createEmptyBorder(0, 0, GAP, 0));

        wrap.add(text, java.awt.BorderLayout.EAST);
        return wrap;
    }

    public static JLabel sectionLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(FONT_HEADING);
        label.setForeground(ESPRESSO);
        label.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));
        return label;
    }

    public static JPanel toolbar(JComponent... items) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 0));
        row.setOpaque(false);
        for (JComponent item : items) {
            row.add(item);
        }
        return row;
    }

    public static JComponent separator() {
        JPanel sep = new JPanel();
        sep.setOpaque(false);
        sep.setPreferredSize(new Dimension(10, 1));
        return sep;
    }

    public static JPanel highlight(JComponent content) {
        JPanel panel = new JPanel(new java.awt.BorderLayout());
        panel.setOpaque(false);
        panel.setBorder(BorderFactory.createEmptyBorder(10, 18, 10, 18));
        panel.putClientProperty("highlight", Boolean.TRUE);
        panel.add(content, java.awt.BorderLayout.CENTER);
        JPanel painted = new JPanel(new java.awt.BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(GOLD_SOFT);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                g2.setColor(new Color(0xE7D9B8));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        painted.setOpaque(false);
        painted.add(panel, java.awt.BorderLayout.CENTER);
        return painted;
    }

    public static JPanel tableCard(javax.swing.JScrollPane scroll) {
        scroll.setBorder(BorderFactory.createEmptyBorder());

        scroll.setMinimumSize(new Dimension(120, 70));
        scroll.getViewport().setBackground(SURFACE);
        Component view = scroll.getViewport().getView();
        if (view instanceof JTable) {
            JTable table = (JTable) view;
            JViewport viewport = new JViewport() {
                @Override
                protected void paintChildren(Graphics g) {
                    super.paintChildren(g);
                    if (table.getRowCount() == 0) {
                        Graphics copy = g.create();
                        copy.setFont(FONT);
                        copy.setColor(MUTED);
                        String message = "لا توجد بيانات للعرض";
                        FontMetrics metrics = copy.getFontMetrics();
                        copy.drawString(message, Math.max(8, (getWidth() - metrics.stringWidth(message)) / 2),
                                Math.max(metrics.getAscent(), getHeight() / 2));
                        copy.dispose();
                    }
                }
            };
            viewport.setBackground(SURFACE);
            scroll.setViewport(viewport);
            scroll.setViewportView(table);
        }
        scroll.setBackground(SURFACE);
        JPanel panel = new JPanel(new java.awt.BorderLayout());
        panel.setBackground(SURFACE);
        panel.setBorder(BorderFactory.createLineBorder(LINE));
        panel.add(scroll, java.awt.BorderLayout.CENTER);
        return panel;
    }

    public static void field(JTextField field) {
        field.setFont(FONT);
        field.setMargin(new Insets(8, 10, 8, 10));
    }

    public static void prepare(JTable table) {
        table.setRowHeight(34);
        table.setFont(FONT);
        table.setForeground(ESPRESSO);
        table.setBackground(SURFACE);
        table.setSelectionBackground(TERRA);
        table.setSelectionForeground(Color.WHITE);
        table.setShowGrid(false);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setAutoCreateRowSorter(true);
        table.setFillsViewportHeight(true);
        table.setFocusable(true);

        table.getTableHeader().setFont(FONT_BOLD);
        table.getTableHeader().setBackground(ESPRESSO);
        table.getTableHeader().setForeground(CREAM);
        table.getTableHeader().setPreferredSize(
                new Dimension(table.getTableHeader().getPreferredSize().width, 40));
        table.getTableHeader().setReorderingAllowed(false);

        BodyRenderer body = new BodyRenderer();
        table.setDefaultRenderer(Object.class, body);
        table.setDefaultRenderer(Number.class, body);
        table.setDefaultRenderer(String.class, body);
    }

    public static void statusColumn(JTable table, int column, Map<String, Color[]> palette) {
        if (column < 0 || column >= table.getColumnModel().getColumnCount()) {
            return;
        }
        table.getColumnModel().getColumn(column).setCellRenderer(new BadgeRenderer(palette));
    }

    private static final class BodyRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                       boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(table, value, selected, false, row, column);
            setFont(FONT);
            setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
            if (selected) {
                setBackground(TERRA);
                setForeground(Color.WHITE);
            } else {
                setBackground(row % 2 == 0 ? SURFACE : ROW_ALT);
                setForeground(ESPRESSO);
            }
            setOpaque(true);
            return this;
        }
    }

    private static final class BadgeRenderer extends DefaultTableCellRenderer {

        private final Map<String, Color[]> palette;
        private String pillText = "";
        private Color pillBg = SAND;
        private Color pillFg = ESPRESSO_2;
        private Color rowBackground = SURFACE;

        BadgeRenderer(Map<String, Color[]> palette) {
            this.palette = palette == null ? Collections.<String, Color[]>emptyMap() : palette;
            setHorizontalAlignment(SwingConstants.CENTER);
            setOpaque(false);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                       boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(table, value, selected, false, row, column);
            pillText = value == null ? "" : value.toString();
            Color[] colors = palette.get(pillText);
            pillBg = colors != null ? colors[0] : SAND;
            pillFg = colors != null ? colors[1] : ESPRESSO_2;
            rowBackground = selected ? TERRA : (row % 2 == 0 ? SURFACE : ROW_ALT);
            setFont(FONT_BOLD);
            setOpaque(false);
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            g2.setColor(rowBackground);
            g2.fillRect(0, 0, getWidth(), getHeight());

            FontMetrics fm = g2.getFontMetrics(getFont());
            int textWidth = fm.stringWidth(pillText);
            int pillW = Math.max(0, Math.min(getWidth() - 12, textWidth + 26));
            int pillH = 24;
            int x = (getWidth() - pillW) / 2;
            int y = (getHeight() - pillH) / 2;

            g2.setColor(pillBg);
            g2.fillRoundRect(x, y, pillW, pillH, pillH, pillH);
            g2.dispose();

            setForeground(pillFg);
            setHorizontalAlignment(SwingConstants.CENTER);
            super.paintComponent(g);
        }
    }

    public static void error(Component parent, String message) {
        showLong(parent, message, "خطأ", JOptionPane.ERROR_MESSAGE);
    }

    public static void info(Component parent, String message) {
        showLong(parent, message, "تم", JOptionPane.INFORMATION_MESSAGE);
    }

    public static boolean confirm(Component parent, String message) {
        JTextArea area = wrap(message);
        int answer = JOptionPane.showConfirmDialog(parent, area, "تأكيد",
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
        return answer == JOptionPane.YES_OPTION;
    }

    public static void setStatus(JLabel label, String text, boolean ok) {
        label.setFont(FONT_SMALL);
        label.setForeground(ok ? GREEN : RED);
        label.setText(text == null ? " " : text);
    }

    public static void statusLine(JLabel label) {
        label.setFont(FONT_SMALL);
        label.setForeground(MUTED);
        label.setBorder(BorderFactory.createEmptyBorder(8, 4, 2, 4));
    }

    private static void showLong(Component parent, String message, String title, int type) {
        JOptionPane.showMessageDialog(parent, wrap(message), title, type);
    }

    private static JTextArea wrap(String text) {
        JTextArea area = new JTextArea(text, 0, 40);
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setOpaque(false);
        area.setFont(FONT);
        area.setForeground(ESPRESSO);
        rtl(area);
        return area;
    }
}
