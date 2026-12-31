package com.sdrs.ui.components;

import com.sdrs.ui.theme.FontManager;
import com.sdrs.ui.theme.ThemeManager;
import com.sdrs.ui.theme.UIConstants;

import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.border.EmptyBorder;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

public class ModernButton extends JButton {
    public enum Variant {
        PRIMARY, SECONDARY, SUCCESS, WARNING, DANGER, OUTLINE, GHOST
    }

    private Variant variant;
    private boolean hovered = false;
    private boolean pressed = false;
    private int radius = UIConstants.BTN_RADIUS;

    public ModernButton(String text) {
        this(text, Variant.PRIMARY, null);
    }

    public ModernButton(String text, Variant variant) {
        this(text, variant, null);
    }

    public ModernButton(String text, Variant variant, Icon icon) {
        super(text, icon);
        this.variant = variant;
        setFont(FontManager.bodyBold());
        setFocusPainted(false);
        setBorderPainted(false);
        setContentAreaFilled(false);
        setOpaque(false);
        setBorder(new EmptyBorder(8, 16, 8, 16));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setIconTextGap(8);
        addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { hovered = true; repaint(); }
            @Override public void mouseExited(MouseEvent e) { hovered = false; pressed = false; repaint(); }
            @Override public void mousePressed(MouseEvent e) { pressed = true; repaint(); }
            @Override public void mouseReleased(MouseEvent e) { pressed = false; repaint(); }
        });
    }

    public void setVariant(Variant variant) {
        this.variant = variant;
        repaint();
    }

    public void setRadius(int radius) {
        this.radius = radius;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        ThemeManager tm = ThemeManager.getInstance();
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        Color bg;
        Color fg;
        Color border = null;

        switch (variant) {
            case PRIMARY -> { bg = tm.secondary(); fg = Color.WHITE; }
            case SECONDARY -> { bg = tm.primary(); fg = Color.WHITE; }
            case SUCCESS -> { bg = tm.success(); fg = Color.WHITE; }
            case WARNING -> { bg = tm.warning(); fg = new Color(0x1E293B); }
            case DANGER -> { bg = tm.danger(); fg = Color.WHITE; }
            case OUTLINE -> {
                bg = hovered ? tm.tableHover() : tm.surface();
                fg = tm.text();
                border = tm.border();
            }
            case GHOST -> {
                bg = hovered ? tm.tableHover() : new Color(0, 0, 0, 0);
                fg = tm.text();
            }
            default -> { bg = tm.secondary(); fg = Color.WHITE; }
        }

        if (!isEnabled()) {
            bg = tm.surfaceAlt();
            fg = tm.mutedText();
        } else if (pressed && bg.getAlpha() > 0) {
            bg = darken(bg, 0.14f);
        } else if (hovered && variant != Variant.OUTLINE && variant != Variant.GHOST) {
            bg = darken(bg, 0.08f);
        }

        setForeground(fg);
        if (bg.getAlpha() > 0) {
            g2.setColor(bg);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), radius, radius);
        }
        if (border != null) {
            g2.setColor(border);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radius, radius);
        }
        g2.dispose();
        super.paintComponent(g);
    }

    private Color darken(Color c, float factor) {
        int r = Math.max(0, Math.round(c.getRed() * (1f - factor)));
        int g = Math.max(0, Math.round(c.getGreen() * (1f - factor)));
        int b = Math.max(0, Math.round(c.getBlue() * (1f - factor)));
        return new Color(r, g, b, c.getAlpha());
    }
}
