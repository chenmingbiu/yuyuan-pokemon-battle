package common.ui;

import common.model.Element;

import javax.swing.JScrollBar;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.Color;
import java.awt.Font;
import java.awt.Toolkit;

public final class Theme {

    public static final Color BG = new Color(23, 28, 38);
    public static final Color PANEL = new Color(33, 42, 56);
    public static final Color CARD = new Color(42, 53, 70);
    public static final Color CARD_HOVER = new Color(52, 66, 90);
    public static final Color ACCENT = new Color(79, 140, 255);
    public static final Color ACCENT_DARK = new Color(58, 111, 208);
    public static final Color TEXT = new Color(232, 237, 247);
    public static final Color MUTED = new Color(143, 155, 179);
    public static final Color DANGER = new Color(224, 91, 91);
    public static final Color SUCCESS = new Color(79, 191, 106);
    public static final Color WARNING = new Color(224, 184, 79);

    public static final Color ELEMENT_METAL = new Color(159, 179, 200);
    public static final Color ELEMENT_MOOD = new Color(111, 207, 122);
    public static final Color ELEMENT_WATER = new Color(90, 169, 230);
    public static final Color ELEMENT_FIRE = new Color(232, 115, 79);
    public static final Color ELEMENT_TERRA = new Color(196, 160, 106);

    public static final double SCALE = computeScale();

    public static final Font FONT = font(Font.PLAIN, 14);
    public static final Font FONT_SMALL = font(Font.PLAIN, 12);
    public static final Font FONT_BOLD = font(Font.BOLD, 14);
    public static final Font FONT_TITLE = font(Font.BOLD, 24);
    public static final Font FONT_SUBTITLE = font(Font.BOLD, 18);

    private Theme() {
    }

    public static int scale(int value) {
        return (int) Math.round(value * SCALE);
    }

    public static void styleScrollBar(JScrollBar bar) {
        bar.setUI(new BasicScrollBarUI() {
            @Override
            protected void configureScrollBarColors() {
                this.thumbColor = CARD_HOVER;
                this.trackColor = PANEL;
            }
        });
    }

    public static Color elementColor(Element element) {
        if (element == null) {
            return TEXT;
        }
        switch (element) {
            case METAL:
                return ELEMENT_METAL;
            case MOOD:
                return ELEMENT_MOOD;
            case WATER:
                return ELEMENT_WATER;
            case FIRE:
                return ELEMENT_FIRE;
            case TERRA:
                return ELEMENT_TERRA;
            default:
                return TEXT;
        }
    }

    private static Font font(int style, int size) {
        return new Font("Microsoft YaHei UI", style, (int) Math.round(size * SCALE));
    }

    private static double computeScale() {
        try {
            int dpi = Toolkit.getDefaultToolkit().getScreenResolution();
            return Math.max(1.0, dpi / 96.0);
        } catch (Throwable t) {
            return 1.0;
        }
    }
}
