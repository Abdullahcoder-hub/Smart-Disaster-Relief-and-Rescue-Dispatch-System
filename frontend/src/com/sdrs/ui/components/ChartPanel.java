package com.sdrs.ui.components;

import com.sdrs.ui.theme.FontManager;
import com.sdrs.ui.theme.ThemeManager;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;

 


 
public class ChartPanel extends RoundedPanel {
    public enum ChartType {
        DONUT, BAR, HORIZONTAL_PROGRESS
    }

    public record SeriesItem(String label, double value, double maxValue, Color color) {
        public SeriesItem(String label, double value, Color color) {
            this(label, value, value, color);
        }
    }

    private final ChartType chartType;
    private final JLabel titleLabel = new JLabel();
    private final JLabel subtitleLabel = new JLabel();
    private final List<SeriesItem> items = new ArrayList<>();
    private final JPanel canvas;

    public ChartPanel(String title, String subtitle, ChartType chartType) {
        this.chartType = chartType;
        setLayout(new BorderLayout(0, 8));
        setBorder(new EmptyBorder(14, 16, 14, 16));
        setPreferredSize(new Dimension(320, 230));

        titleLabel.setText(title);
        titleLabel.setFont(FontManager.h3());
        subtitleLabel.setText(subtitle);
        subtitleLabel.setFont(FontManager.caption());

        JPanel head = new JPanel(new BorderLayout(0, 2));
        head.setOpaque(false);
        head.add(titleLabel, BorderLayout.NORTH);
        head.add(subtitleLabel, BorderLayout.SOUTH);

        canvas = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                paintChart(g2, getWidth(), getHeight());
                g2.dispose();
            }
        };
        canvas.setOpaque(false);

        add(head, BorderLayout.NORTH);
        add(canvas, BorderLayout.CENTER);
        applyTheme();
    }

    public void setData(List<SeriesItem> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        applyTheme();
    }

    public void applyTheme() {
        ThemeManager tm = ThemeManager.getInstance();
        titleLabel.setForeground(tm.text());
        subtitleLabel.setForeground(tm.mutedText());
        repaint();
    }

    private void paintChart(Graphics2D g2, int w, int h) {
        ThemeManager tm = ThemeManager.getInstance();
        if (items.isEmpty()) {
            drawEmpty(g2, w, h, tm);
            return;
        }
        switch (chartType) {
            case DONUT -> paintDonut(g2, w, h, tm);
            case BAR -> paintBar(g2, w, h, tm);
            case HORIZONTAL_PROGRESS -> paintHorizontalProgress(g2, w, h, tm);
        }
    }

    private void drawEmpty(Graphics2D g2, int w, int h, ThemeManager tm) {
        g2.setFont(FontManager.body());
        g2.setColor(tm.mutedText());
        String msg = "No live records yet";
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(msg, (w - fm.stringWidth(msg)) / 2, h / 2);
    }

    private void paintDonut(Graphics2D g2, int w, int h, ThemeManager tm) {
        double total = items.stream().mapToDouble(i -> Math.max(0, i.value())).sum();
        if (total <= 0) {
            drawEmpty(g2, w, h, tm);
            return;
        }
        int diameter = Math.max(68, Math.min(h - 14, (int) (w * 0.44)));
        int cx = 10;
        int cy = (h - diameter) / 2;

        double startAngle = 90.0;
        for (SeriesItem item : items) {
            if (item.value() <= 0) continue;
            double sweep = -(item.value() / total) * 360.0;
            g2.setColor(item.color());
            g2.fillArc(cx, cy, diameter, diameter, (int) Math.round(startAngle), (int) Math.round(sweep));
            startAngle += sweep;
        }

        
        int inner = (int) (diameter * 0.56);
        int ix = cx + (diameter - inner) / 2;
        int iy = cy + (diameter - inner) / 2;
        g2.setColor(tm.surface());
        g2.fillOval(ix, iy, inner, inner);

        
        String totalStr = String.valueOf((int) Math.round(total));
        g2.setFont(FontManager.h2());
        g2.setColor(tm.text());
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(totalStr, ix + (inner - fm.stringWidth(totalStr)) / 2,
                iy + (inner + fm.getAscent() - fm.getDescent()) / 2);

        
        int lx = cx + diameter + 18;
        int ly = Math.max(16, (h - items.size() * 22) / 2 + 12);
        g2.setFont(FontManager.caption());
        for (SeriesItem item : items) {
            if (ly > h - 6) break;
            g2.setColor(item.color());
            g2.fillRoundRect(lx, ly - 9, 10, 10, 3, 3);
            g2.setColor(tm.text());
            String txt = item.label() + " (" + (int) Math.round(item.value()) + ")";
            g2.drawString(truncate(txt, w - lx - 18, g2.getFontMetrics()), lx + 16, ly);
            ly += 22;
        }
    }

    private void paintBar(Graphics2D g2, int w, int h, ThemeManager tm) {
        double max = items.stream().mapToDouble(i -> Math.max(0, i.value())).max().orElse(0.0);
        if (max <= 0) max = 1.0;

        int padLeft = 10;
        int padRight = 10;
        int padTop = 18;
        int padBottom = 26;
        int chartW = Math.max(40, w - padLeft - padRight);
        int chartH = Math.max(40, h - padTop - padBottom);

        
        g2.setColor(tm.border());
        g2.drawLine(padLeft, padTop + chartH, padLeft + chartW, padTop + chartH);

        int count = items.size();
        int slotW = chartW / Math.max(1, count);
        int barW = Math.max(14, Math.min(42, slotW - 14));

        for (int i = 0; i < count; i++) {
            SeriesItem item = items.get(i);
            int x = padLeft + i * slotW + (slotW - barW) / 2;
            int barH = (int) Math.round((Math.max(0, item.value()) / max) * (chartH - 6));
            int y = padTop + chartH - barH;

            g2.setColor(item.color());
            g2.fillRoundRect(x, y, barW, Math.max(2, barH), 6, 6);

            
            g2.setFont(FontManager.caption());
            g2.setColor(tm.text());
            String valStr = String.valueOf((int) Math.round(item.value()));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(valStr, x + (barW - fm.stringWidth(valStr)) / 2, Math.max(12, y - 4));

            
            g2.setColor(tm.mutedText());
            String lbl = truncate(item.label(), slotW - 4, fm);
            g2.drawString(lbl, x + (barW - fm.stringWidth(lbl)) / 2, padTop + chartH + 15);
        }
    }

    private void paintHorizontalProgress(Graphics2D g2, int w, int h, ThemeManager tm) {
        int count = Math.min(items.size(), 5);
        int rowH = Math.max(26, (h - 6) / Math.max(1, count));
        int y = 4;

        for (int i = 0; i < count; i++) {
            SeriesItem item = items.get(i);
            double denom = item.maxValue() > 0 ? item.maxValue() : 1.0;
            double ratio = Math.max(0.0, Math.min(1.0, item.value() / denom));

            g2.setFont(FontManager.caption());
            FontMetrics fm = g2.getFontMetrics();
            String rightTxt = String.format("%d / %d (%.0f%%)",
                    Math.round(item.value()), Math.round(item.maxValue()), ratio * 100.0);
            int rightW = fm.stringWidth(rightTxt);

            g2.setColor(tm.text());
            g2.drawString(truncate(item.label(), w - rightW - 20, fm), 4, y + 11);
            g2.setColor(tm.mutedText());
            g2.drawString(rightTxt, w - rightW - 4, y + 11);

            int barY = y + 16;
            int barW = Math.max(40, w - 8);
            g2.setColor(tm.border());
            g2.fillRoundRect(4, barY, barW, 8, 6, 6);

            Color fill = ratio >= 0.85 ? tm.danger() : (ratio >= 0.65 ? tm.warning() : item.color());
            int fw = (int) Math.round(barW * ratio);
            if (fw > 0) {
                g2.setColor(fill);
                g2.fillRoundRect(4, barY, fw, 8, 6, 6);
            }
            y += rowH;
        }
    }

    private String truncate(String text, int maxWidth, FontMetrics fm) {
        if (text == null) return "";
        if (maxWidth <= 10 || fm.stringWidth(text) <= maxWidth) return text;
        String ellipsis = "...";
        int len = text.length();
        while (len > 0 && fm.stringWidth(text.substring(0, len) + ellipsis) > maxWidth) {
            len--;
        }
        return text.substring(0, Math.max(0, len)) + ellipsis;
    }
}
