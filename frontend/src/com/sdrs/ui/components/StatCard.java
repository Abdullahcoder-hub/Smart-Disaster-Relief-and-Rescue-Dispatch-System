package com.sdrs.ui.components;

import com.sdrs.ui.theme.FontManager;
import com.sdrs.ui.theme.ThemeManager;
import com.sdrs.ui.theme.UIConstants;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

 

 
public class StatCard extends RoundedPanel {
    private final VectorIcons.Kind iconKind;
    private final Color accentColor;
    private final JLabel valueLabel = new JLabel("0");
    private final JLabel titleLabel = new JLabel();
    private final JLabel subtitleLabel = new JLabel();
    private final StatusBadge statusBadge;
    private final JPanel iconContainer;

    public StatCard(String title, VectorIcons.Kind iconKind, Color accentColor, String initialStatus, StatusBadge.Tone tone) {
        this.iconKind = iconKind;
        this.accentColor = accentColor;
        setLayout(new BorderLayout(6, 2));
        setBorder(new EmptyBorder(6, 14, 6, 14));
        setMinimumSize(new Dimension(150, 122));
        setPreferredSize(new Dimension(200, 126));

        titleLabel.setText(title);
        titleLabel.setFont(FontManager.label());
        valueLabel.setFont(FontManager.statValue());
        valueLabel.setVerticalAlignment(javax.swing.SwingConstants.CENTER);
        subtitleLabel.setFont(FontManager.caption());
        statusBadge = new StatusBadge(initialStatus, tone);

        iconContainer = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(accentColor.getRed(), accentColor.getGreen(), accentColor.getBlue(), 28));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                VectorIcons.of(StatCard.this.iconKind, 18, accentColor).paintIcon(this, g2, 8, 8);
                g2.dispose();
            }
        };
        iconContainer.setOpaque(false);
        iconContainer.setPreferredSize(new Dimension(28, 28));

        JPanel top = new JPanel(new BorderLayout(8, 0));
        top.setOpaque(false);
        top.add(titleLabel, BorderLayout.CENTER);
        top.add(iconContainer, BorderLayout.EAST);

        JPanel bottom = new JPanel(new BorderLayout(8, 0));
        bottom.setOpaque(false);
        bottom.add(subtitleLabel, BorderLayout.CENTER);
        bottom.add(statusBadge, BorderLayout.EAST);

        add(top, BorderLayout.NORTH);
        add(valueLabel, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);

        applyTheme();
    }

    public void update(String value, String subtitle, String statusText, StatusBadge.Tone tone) {
        valueLabel.setText(value);
        subtitleLabel.setText(subtitle);
        statusBadge.setStatus(statusText, tone);
        applyTheme();
    }

    public void setOnClick(Runnable action) {
        if (action == null) return;
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                action.run();
            }
        });
    }

    public void applyTheme() {
        ThemeManager tm = ThemeManager.getInstance();
        titleLabel.setForeground(tm.mutedText());
        valueLabel.setForeground(tm.text());
        subtitleLabel.setForeground(tm.mutedText());
        repaint();
    }
}
