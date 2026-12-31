package com.sdrs.ui.components;

import com.sdrs.ui.theme.FontManager;
import com.sdrs.ui.theme.ThemeManager;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;

public class ProgressCard extends RoundedPanel {
    private final JLabel titleLabel = new JLabel();
    private final JLabel metricLabel = new JLabel();
    private final JLabel subLabel = new JLabel();
    private final JPanel barCanvas;
    private double ratio = 0.0;
    private boolean invertAlertThreshold = false;

    public ProgressCard(String title) {
        setLayout(new BorderLayout(0, 8));
        setBorder(new EmptyBorder(14, 16, 14, 16));

        titleLabel.setText(title);
        titleLabel.setFont(FontManager.h3());
        metricLabel.setFont(FontManager.bodyBold());
        subLabel.setFont(FontManager.caption());

        JPanel top = new JPanel(new GridLayout(2, 1, 0, 2));
        top.setOpaque(false);
        top.add(titleLabel);
        top.add(metricLabel);

        barCanvas = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                ThemeManager tm = ThemeManager.getInstance();
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth();
                int h = 10;
                int y = (getHeight() - h) / 2;
                g2.setColor(tm.border());
                g2.fillRoundRect(0, y, w, h, 8, 8);

                Color fill;
                if (invertAlertThreshold) {
                    
                    fill = ratio < 0.20 ? tm.danger() : (ratio < 0.45 ? tm.warning() : tm.success());
                } else {
                    
                    fill = ratio >= 0.85 ? tm.danger() : (ratio >= 0.65 ? tm.warning() : tm.secondary());
                }
                int fw = (int) Math.round(w * Math.max(0.0, Math.min(1.0, ratio)));
                if (fw > 0) {
                    g2.setColor(fill);
                    g2.fillRoundRect(0, y, fw, h, 8, 8);
                }
                g2.dispose();
            }
        };
        barCanvas.setOpaque(false);
        barCanvas.setPreferredSize(new Dimension(100, 14));

        add(top, BorderLayout.NORTH);
        add(barCanvas, BorderLayout.CENTER);
        add(subLabel, BorderLayout.SOUTH);
        applyTheme();
    }

    public void setInvertAlertThreshold(boolean invert) {
        this.invertAlertThreshold = invert;
    }

    public void update(String title, String metricText, String subtitle, double ratio) {
        titleLabel.setText(title);
        metricLabel.setText(metricText);
        subLabel.setText(subtitle);
        this.ratio = Math.max(0.0, Math.min(1.0, ratio));
        applyTheme();
    }

    public void applyTheme() {
        ThemeManager tm = ThemeManager.getInstance();
        titleLabel.setForeground(tm.text());
        metricLabel.setForeground(tm.text());
        subLabel.setForeground(tm.mutedText());
        repaint();
    }
}
