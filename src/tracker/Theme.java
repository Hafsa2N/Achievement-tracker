package tracker;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.prefs.Preferences;

/** Look-and-feel setup, colour palette and small custom-painted widgets. */
public final class Theme {
    private Theme() { }

    public static final Color ACCENT = new Color(0x4F46E5);
    public static final Color ACCENT_HOVER = new Color(0x4338CA);
    private static final Preferences PREFS = Preferences.userNodeForPackage(Theme.class);

    public static boolean isDark() { return FlatLaf.isLafDark(); }

    public static void apply(boolean dark) {
        if (dark) FlatDarkLaf.setup(); else FlatLightLaf.setup();
        UIManager.put("Component.accentColor", ACCENT);
        UIManager.put("Component.focusColor", ACCENT);
        UIManager.put("Button.arc", 10);
        UIManager.put("Component.arc", 10);
        UIManager.put("TextComponent.arc", 10);
        UIManager.put("ScrollBar.thumbArc", 999);
        UIManager.put("ScrollBar.thumbInsets", new Insets(2, 2, 2, 2));
        UIManager.put("ScrollBar.width", 10);
        UIManager.put("Table.selectionBackground", dark ? new Color(0x3A3D7A) : new Color(0xE0E7FF));
        UIManager.put("Table.selectionForeground", dark ? Color.WHITE : new Color(0x1E1B4B));
        UIManager.put("Table.selectionInactiveBackground", dark ? new Color(0x34365E) : new Color(0xEEF2FF));
        UIManager.put("Table.selectionInactiveForeground", dark ? Color.WHITE : new Color(0x1E1B4B));
        UIManager.put("Table.background", card());
        UIManager.put("TableHeader.background", card());
        UIManager.put("TableHeader.separatorColor", card());
        UIManager.put("TableHeader.bottomSeparatorColor", border());
        PREFS.putBoolean("dark", dark);
    }

    public static boolean savedDark() { return PREFS.getBoolean("dark", false); }

    // ---------- palette ----------

    public static Color page()    { return isDark() ? new Color(0x1B1C1F) : new Color(0xF4F5F8); }
    public static Color sidebar() { return isDark() ? new Color(0x222326) : Color.WHITE; }
    public static Color card()    { return isDark() ? new Color(0x26282C) : Color.WHITE; }
    public static Color border()  { return isDark() ? new Color(0x33353A) : new Color(0xE5E7EB); }
    public static Color text()    { return isDark() ? new Color(0xE6E7EA) : new Color(0x111827); }
    public static Color muted()   { return isDark() ? new Color(0x9CA0A8) : new Color(0x6B7280); }
    public static Color hover()   { return isDark() ? new Color(0x2E3035) : new Color(0xF3F4F6); }
    public static Color navSel()  { return isDark() ? new Color(0x34365E) : new Color(0xEEF2FF); }

    public static Color color(Category c) {
        return switch (c) {
            case CERTIFICATION -> new Color(0x2563EB);
            case INTERNSHIP -> new Color(0x059669);
            case COMPETITION -> new Color(0xEA580C);
            case WORKSHOP -> new Color(0x0891B2);
            case PUBLICATION -> new Color(0x7C3AED);
            case PROJECT -> new Color(0x4F46E5);
            case AWARD -> new Color(0xCA8A04);
            case LEADERSHIP -> new Color(0xDB2777);
            case EXTRACURRICULAR -> new Color(0x16A34A);
            case OTHER -> new Color(0x6B7280);
        };
    }

    /** Text colour for a category pill, readable on both themes. */
    public static Color pillText(Category c) {
        Color base = color(c);
        return isDark() ? mix(base, Color.WHITE, 0.45f) : mix(base, Color.BLACK, 0.15f);
    }

    public static Color pillBg(Category c) {
        return isDark() ? mix(color(c), card(), 0.75f) : mix(color(c), Color.WHITE, 0.88f);
    }

    public static Color mix(Color a, Color b, float t) {
        return new Color(
                Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    // ---------- widgets ----------

    public static JLabel label(String text, String styleClass, Color fg) {
        JLabel l = new JLabel(text);
        if (styleClass != null) l.putClientProperty("FlatLaf.styleClass", styleClass);
        if (fg != null) l.setForeground(fg);
        return l;
    }

    public static JButton primaryButton(String text) {
        JButton b = new JButton(text);
        b.putClientProperty("FlatLaf.style",
                "background: #4F46E5; foreground: #FFFFFF; hoverBackground: #4338CA; pressedBackground: #3730A3;"
                        + "borderWidth: 0; focusWidth: 0; innerFocusWidth: 0; font: bold; margin: 6,16,6,16");
        b.setFocusable(false);
        return b;
    }

    public static JButton ghostButton(String text) {
        JButton b = new JButton(text);
        b.putClientProperty("JButton.buttonType", "borderless");
        b.setFocusable(false);
        return b;
    }

    public static JButton outlineButton(String text) {
        JButton b = new JButton(text);
        b.putClientProperty("FlatLaf.style", "focusWidth: 0; innerFocusWidth: 0; margin: 4,14,4,14");
        b.setFocusable(false);
        return b;
    }

    /** Panel with rounded corners, a fill and a hairline border. */
    public static class RoundedPanel extends JPanel {
        private final int arc;
        private Color fill;

        public RoundedPanel(LayoutManager lm, int arc, Color fill) {
            super(lm);
            this.arc = arc;
            this.fill = fill;
            setOpaque(false);
            setBorder(new EmptyBorder(16, 18, 16, 18));
        }

        public void setFill(Color c) { fill = c; repaint(); }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            RoundRectangle2D r = new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1, getHeight() - 1, arc, arc);
            g2.setColor(fill);
            g2.fill(r);
            g2.setColor(border());
            g2.draw(r);
            g2.dispose();
        }
    }

    /** Small coloured "pill" label for a category. */
    public static class Pill extends JComponent {
        private String text = "";
        private Category cat = Category.OTHER;

        public void set(Category c) { cat = c; text = c.label(); repaint(); }

        @Override public Dimension getPreferredSize() {
            FontMetrics fm = getFontMetrics(pillFont());
            return new Dimension(fm.stringWidth(text) + 20, fm.getHeight() + 6);
        }

        private Font pillFont() { return UIManager.getFont("defaultFont").deriveFont(Font.BOLD, 11.5f); }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB);
            g2.setFont(pillFont());
            FontMetrics fm = g2.getFontMetrics();
            int w = fm.stringWidth(text) + 20, h = fm.getHeight() + 6;
            int y = (getHeight() - h) / 2;
            g2.setColor(pillBg(cat));
            g2.fillRoundRect(0, y, w, h, h, h);
            g2.setColor(pillText(cat));
            g2.drawString(text, 10, y + (h - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }
    }

    /** Filled circle icon (category dots). */
    public static Icon dot(Color c, int size) {
        return new Icon() {
            public void paintIcon(Component comp, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(c);
                g2.fillOval(x, y, size, size);
                g2.dispose();
            }
            public int getIconWidth() { return size; }
            public int getIconHeight() { return size; }
        };
    }

    /** App logo: rounded accent square with a white star. */
    public static Icon logo(int size) {
        return new Icon() {
            public void paintIcon(Component comp, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setPaint(new GradientPaint(x, y, new Color(0x6366F1), x + size, y + size, new Color(0x7C3AED)));
                g2.fillRoundRect(x, y, size, size, size / 3, size / 3);
                g2.setColor(Color.WHITE);
                double cx = x + size / 2.0, cy = y + size / 2.0 + size * 0.03, R = size * 0.32, r = R * 0.45;
                Path2D star = new Path2D.Double();
                for (int i = 0; i < 10; i++) {
                    double ang = -Math.PI / 2 + i * Math.PI / 5, rad = i % 2 == 0 ? R : r;
                    double px = cx + Math.cos(ang) * rad, py = cy + Math.sin(ang) * rad;
                    if (i == 0) star.moveTo(px, py); else star.lineTo(px, py);
                }
                star.closePath();
                g2.fill(star);
                g2.dispose();
            }
            public int getIconWidth() { return size; }
            public int getIconHeight() { return size; }
        };
    }

    public static Image windowIcon() {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(64, 64, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        logo(64).paintIcon(null, g, 0, 0);
        g.dispose();
        return img;
    }
}
