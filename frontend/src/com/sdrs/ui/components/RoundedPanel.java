package com.sdrs.ui.components;

import com.sdrs.ui.theme.ThemeManager;
import com.sdrs.ui.theme.UIConstants;

import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.RenderingHints;

 

 
public class RoundedPanel extends JPanel {
    private int radius = UIConstants.CARD_RADIUS;
    private boolean elevated = true;
    private Color customBackground;

    public RoundedPanel() {
        setOpaque(false);
    }

    public RoundedPanel(LayoutManager layout) {
        super(layout);
        setOpaque(false);
    }

    public RoundedPanel(LayoutManager layout, int radius) {
        super(layout);
        this.radius = radius;
        setOpaque(false);
    }

    public void setRadius(int radius) {
        this.radius = radius;
        repaint();
    }

    public void setElevated(boolean elevated) {
        this.elevated = elevated;
        repaint();
    }

    public void setCustomBackground(Color customBackground) {
        this.customBackground = customBackground;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        ThemeManager tm = ThemeManager.getInstance();
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int pad = elevated ? 2 : 0;
        int w = getWidth() - pad * 2;
        int h = getHeight() - pad * 2;
        if (w > 0 && h > 0) {
            if (elevated) {
                g2.setColor(tm.shadow());
                g2.fillRoundRect(pad, pad + 2, w, h, radius, radius);
            }
            g2.setColor(customBackground != null ? customBackground : tm.surface());
            g2.fillRoundRect(pad, pad, w, h, radius, radius);
            g2.setColor(tm.border());
            g2.setStroke(new BasicStroke(1f));
            g2.drawRoundRect(pad, pad, w - 1, h - 1, radius, radius);
        }
        g2.dispose();
        super.paintComponent(g);
    }
}
