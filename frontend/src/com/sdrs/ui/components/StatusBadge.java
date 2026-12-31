package com.sdrs.ui.components;

import com.sdrs.ui.theme.FontManager;
import com.sdrs.ui.theme.ThemeManager;
import com.sdrs.ui.theme.UIConstants;

import javax.swing.JLabel;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

public class StatusBadge extends JLabel {
    public enum Tone {
        SUCCESS, WARNING, DANGER, INFO, NEUTRAL
    }

    private Tone tone;

    public StatusBadge(String text, Tone tone) {
        super(text, SwingConstants.CENTER);
        this.tone = tone;
        setFont(FontManager.sectionTag());
        setBorder(new EmptyBorder(4, 10, 4, 10));
        setOpaque(false);
    }

    public void setStatus(String text, Tone tone) {
        setText(text);
        this.tone = tone;
        repaint();
    }

    public static Tone toneForStatus(String raw) {
        if (raw == null) return Tone.NEUTRAL;
        String s = raw.trim().toUpperCase();
        if (s.contains("VERIFIED") || s.contains("COMPLETED") || s.contains("RESOLVED")
                || s.contains("IDLE") || s.contains("ACTIVE") || s.contains("ONLINE")
                || s.contains("HEALTHY") || s.contains("OK")) {
            return Tone.SUCCESS;
        }
        if (s.contains("PROBABLE") || s.contains("EN_ROUTE") || s.contains("ON_SITE")
                || s.contains("ASSIGNED") || s.contains("UNDER_RESCUE") || s.contains("REFUEL")
                || s.contains("RESTOCK") || s.contains("RETURNING") || s.contains("PENDING")) {
            return Tone.INFO;
        }
        if (s.contains("SUSPICIOUS") || s.contains("UNVERIFIED") || s.contains("PROBATION")
                || s.contains("LOW") || s.contains("MAINTENANCE") || s.contains("WARNING")
                || s.contains("ON_HOLD")) {
            return Tone.WARNING;
        }
        if (s.contains("REJECTED") || s.contains("CANCELLED") || s.contains("BLACKLISTED")
                || s.contains("CRITICAL") || s.contains("OFFLINE") || s.contains("FULL")
                || s.contains("FAILED") || s.contains("HIGH")) {
            return Tone.DANGER;
        }
        return Tone.NEUTRAL;
    }

    @Override
    protected void paintComponent(Graphics g) {
        ThemeManager tm = ThemeManager.getInstance();
        Color base = switch (tone) {
            case SUCCESS -> tm.success();
            case WARNING -> tm.warning();
            case DANGER -> tm.danger();
            case INFO -> tm.secondary();
            case NEUTRAL -> tm.mutedText();
        };
        Color bg = tm.isDark()
                ? new Color(base.getRed(), base.getGreen(), base.getBlue(), 45)
                : new Color(base.getRed(), base.getGreen(), base.getBlue(), 26);
        setForeground(tm.isDark() ? brighten(base) : darken(base));

        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(bg);
        g2.fillRoundRect(0, 0, getWidth(), getHeight(), UIConstants.BADGE_RADIUS * 2, UIConstants.BADGE_RADIUS * 2);
        g2.dispose();
        super.paintComponent(g);
    }

    private Color darken(Color c) {
        return new Color(Math.max(0, (int) (c.getRed() * 0.78)),
                Math.max(0, (int) (c.getGreen() * 0.78)),
                Math.max(0, (int) (c.getBlue() * 0.78)));
    }

    private Color brighten(Color c) {
        return new Color(Math.min(255, c.getRed() + 40),
                Math.min(255, c.getGreen() + 40),
                Math.min(255, c.getBlue() + 40));
    }
}
