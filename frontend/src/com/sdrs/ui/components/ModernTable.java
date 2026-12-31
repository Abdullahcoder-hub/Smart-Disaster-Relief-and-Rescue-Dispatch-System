package com.sdrs.ui.components;

import com.sdrs.ui.theme.FontManager;
import com.sdrs.ui.theme.ThemeManager;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableRowSorter;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.awt.RenderingHints;

 

 
public class ModernTable extends JPanel {
    private final DefaultTableModel model;
    private final JTable table;
    private final JScrollPane scrollPane;
    private final TableRowSorter<DefaultTableModel> sorter;

    public ModernTable(String... columns) {
        setLayout(new BorderLayout());
        setOpaque(false);

        this.model = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        this.table = new JTable(model) {
            @Override
            public String getToolTipText(MouseEvent event) {
                int row = rowAtPoint(event.getPoint());
                int column = columnAtPoint(event.getPoint());
                if (row < 0 || column < 0) return null;
                Object value = getValueAt(row, column);
                if (value == null) return null;
                String text = value.toString();
                return getFontMetrics(getFont()).stringWidth(text) > getColumnModel().getColumn(column).getWidth() - 20
                        ? text : null;
            }
        };
        this.table.setToolTipText("");
        this.sorter = new TableRowSorter<>(model);
        this.table.setRowSorter(sorter);
        this.table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        this.table.setRowHeight(36);
        this.table.setShowVerticalLines(false);
        this.table.setIntercellSpacing(new Dimension(0, 1));
        this.table.setFillsViewportHeight(true);
        this.table.setDefaultRenderer(Object.class, new StripedCellRenderer());

        this.scrollPane = new JScrollPane(table);
        add(scrollPane, BorderLayout.CENTER);
        applyTheme();
    }

    public DefaultTableModel getModel() { return model; }
    public JTable getTable() { return table; }
    public TableRowSorter<DefaultTableModel> getSorter() { return sorter; }
    public JScrollPane getScrollPane() { return scrollPane; }

    public int getSelectedModelRow() {
        int viewRow = table.getSelectedRow();
        return viewRow < 0 ? -1 : table.convertRowIndexToModel(viewRow);
    }

    public void setStatusBadgeColumn(int colIndex) {
        table.getColumnModel().getColumn(colIndex).setCellRenderer(new BadgeCellRenderer());
    }

    public void setProgressColumn(int colIndex) {
        setProgressColumn(colIndex, false);
    }

    public void setProgressColumn(int colIndex, boolean highIsGood) {
        table.getColumnModel().getColumn(colIndex).setCellRenderer(new ProgressCellRenderer(highIsGood));
    }

    public void applyTheme() {
        ThemeManager tm = ThemeManager.getInstance();
        table.setBackground(tm.surface());
        table.setForeground(tm.text());
        table.setGridColor(tm.border());
        table.setSelectionBackground(tm.tableHover());
        table.setSelectionForeground(tm.text());
        table.setFont(FontManager.body());

        JTableHeader header = table.getTableHeader();
        header.setBackground(tm.primary());
        header.setForeground(Color.WHITE);
        header.setFont(FontManager.label());
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, tm.border()));
        header.setReorderingAllowed(false);
        header.setPreferredSize(new Dimension(0, 36));
        header.setDefaultRenderer(new TableHeaderRenderer());

        tm.styleScrollPane(scrollPane);
        repaint();
    }

    private static class StripedCellRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            ThemeManager tm = ThemeManager.getInstance();
            setBorder(new EmptyBorder(0, 10, 0, 10));
            setFont(FontManager.body());
            if (isSelected) {
                c.setBackground(tm.tableHover());
                c.setForeground(tm.text());
            } else {
                c.setBackground(row % 2 == 0 ? tm.surface() : tm.tableStripe());
                c.setForeground(tm.text());
            }

            return c;
        }
    }

    private static class TableHeaderRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            Component component = super.getTableCellRendererComponent(
                    table, value, isSelected, hasFocus, row, column);
            ThemeManager tm = ThemeManager.getInstance();
            setOpaque(true);
            setHorizontalAlignment(JLabel.LEFT);
            setBorder(new EmptyBorder(0, 10, 0, 10));
            setFont(FontManager.label());
            setBackground(tm.primary());
            setForeground(Color.WHITE);
            return component;
        }
    }

    private static class BadgeCellRenderer extends JPanel implements TableCellRenderer {
        private final StatusBadge badge = new StatusBadge("", StatusBadge.Tone.NEUTRAL);

        BadgeCellRenderer() {
            setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 8, 6));
            add(badge);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            ThemeManager tm = ThemeManager.getInstance();
            String text = value == null ? "" : value.toString();
            badge.setStatus(text, StatusBadge.toneForStatus(text));
            setBackground(isSelected ? tm.tableHover() : (row % 2 == 0 ? tm.surface() : tm.tableStripe()));
            return this;
        }
    }

    private static class ProgressCellRenderer extends JPanel implements TableCellRenderer {
        private final boolean highIsGood;
        private double pct = 0.0;
        private String labelText = "";

        ProgressCellRenderer(boolean highIsGood) {
            this.highIsGood = highIsGood;
            setOpaque(true);
            setBorder(new EmptyBorder(6, 10, 6, 10));
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            ThemeManager tm = ThemeManager.getInstance();
            setBackground(isSelected ? tm.tableHover() : (row % 2 == 0 ? tm.surface() : tm.tableStripe()));
            if (value instanceof Number n) {
                pct = Math.max(0.0, Math.min(100.0, n.doubleValue()));
                labelText = String.format("%.0f%%", pct);
            } else {
                String raw = value == null ? "0%" : value.toString();
                labelText = raw;
                try {
                    String num = raw.replaceAll("[^0-9.]", "");
                    pct = num.isEmpty() ? 0.0 : Math.max(0.0, Math.min(100.0, Double.parseDouble(num)));
                } catch (NumberFormatException e) {
                    pct = 0.0;
                }
            }
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            ThemeManager tm = ThemeManager.getInstance();
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int barW = Math.max(40, getWidth() - 72);
            int barH = 8;
            int barX = 10;
            int barY = (getHeight() - barH) / 2;
            g2.setColor(tm.border());
            g2.fillRoundRect(barX, barY, barW, barH, 6, 6);

            Color fill;
            if (highIsGood) {
                fill = pct < 20 ? tm.danger() : (pct < 50 ? tm.warning() : tm.success());
            } else {
                fill = pct >= 85 ? tm.danger() : (pct >= 60 ? tm.warning() : tm.success());
            }
            int fillW = (int) Math.round(barW * (pct / 100.0));
            if (fillW > 0) {
                g2.setColor(fill);
                g2.fillRoundRect(barX, barY, fillW, barH, 6, 6);
            }

            g2.setFont(FontManager.caption());
            g2.setColor(tm.text());
            g2.drawString(labelText, barX + barW + 8, barY + barH);
            g2.dispose();
        }
    }
}
