package com.sdrs.ui.panels;

import com.sdrs.ui.components.RoundedPanel;
import com.sdrs.ui.theme.FontManager;
import com.sdrs.ui.theme.ThemeManager;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

 

 
public final class PanelSupport {
    private PanelSupport() {}

    public static JPanel createPageHeader(JLabel titleLabel, JLabel subtitleLabel, JComponent... rightActions) {
        JPanel bar = new JPanel(new BorderLayout(12, 0));
        bar.setOpaque(false);
        bar.setBorder(new EmptyBorder(0, 0, 12, 0));

        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        titleLabel.setFont(FontManager.h1());
        titleLabel.setBorder(new EmptyBorder(0, 0, 0, 10));
        subtitleLabel.setFont(FontManager.body());
        subtitleLabel.setBorder(new EmptyBorder(0, 0, 0, 10));
        left.add(titleLabel);
        left.add(Box.createVerticalStrut(3));
        left.add(subtitleLabel);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
        right.setOpaque(false);
        for (JComponent c : rightActions) {
            if (c != null) right.add(c);
        }

        bar.add(left, BorderLayout.WEST);
        bar.add(right, BorderLayout.EAST);
        return bar;
    }

    public static RoundedPanel createFormCard(String[][] labeledInputs, JComponent[] inputs) {
        RoundedPanel panel = new RoundedPanel(new GridBagLayout());
        panel.setElevated(false);
        panel.setBorder(new EmptyBorder(14, 16, 14, 16));
        return panel;
    }

    public static void addGridRow(JPanel form, int row, String labelText, JComponent input) {
        ThemeManager tm = ThemeManager.getInstance();
        GridBagConstraints lc = new GridBagConstraints();
        lc.gridx = 0;
        lc.gridy = row;
        lc.anchor = GridBagConstraints.WEST;
        lc.insets = new Insets(6, 4, 6, 12);
        JLabel label = new JLabel(labelText);
        label.setFont(FontManager.label());
        label.setForeground(tm.text());
        form.add(label, lc);

        GridBagConstraints ic = new GridBagConstraints();
        ic.gridx = 1;
        ic.gridy = row;
        ic.weightx = 1.0;
        ic.fill = GridBagConstraints.HORIZONTAL;
        ic.insets = new Insets(6, 4, 6, 4);
        tm.styleInput(input);
        form.add(input, ic);
    }

    public static boolean showFormDialog(Component parent, String title, JPanel form) {
        int res = JOptionPane.showConfirmDialog(parent, form, title,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        return res == JOptionPane.OK_OPTION;
    }

    public static void showDetailsDialog(Component parent, String title, String content) {
        ThemeManager tm = ThemeManager.getInstance();
        JTextArea area = new JTextArea(content, 18, 62);
        area.setEditable(false);
        area.setFont(FontManager.mono());
        area.setForeground(tm.text());
        area.setBackground(tm.surface());
        area.setBorder(new EmptyBorder(10, 12, 10, 12));
        area.setCaretPosition(0);
        JScrollPane sp = new JScrollPane(area);
        sp.setPreferredSize(new Dimension(620, 380));
        tm.styleScrollPane(sp);
        JOptionPane.showMessageDialog(parent, sp, title, JOptionPane.INFORMATION_MESSAGE);
    }
}
