package com.sdrs.ui.components;

import com.sdrs.ui.theme.FontManager;
import com.sdrs.ui.theme.ThemeManager;
import com.sdrs.ui.theme.UIConstants;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicTextFieldUI;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.function.Consumer;

public class SearchField extends JPanel {
    private final JTextField field = new JTextField();
    private final JLabel iconLabel = new JLabel();
    private final String placeholder;

    public SearchField(String placeholder, Consumer<String> onChange) {
        this.placeholder = placeholder;
        setLayout(new BorderLayout(8, 0));
        setOpaque(false);
        setBorder(new EmptyBorder(4, 10, 4, 10));
        setPreferredSize(new Dimension(240, 36));

        field.setBorder(null);
        field.setOpaque(false);
        field.setUI(new BasicTextFieldUI());
        field.setFont(FontManager.body());
        field.setToolTipText(placeholder);

        if (onChange != null) {
            field.getDocument().addDocumentListener(new DocumentListener() {
                @Override public void insertUpdate(DocumentEvent e) { onChange.accept(field.getText()); }
                @Override public void removeUpdate(DocumentEvent e) { onChange.accept(field.getText()); }
                @Override public void changedUpdate(DocumentEvent e) { onChange.accept(field.getText()); }
            });
        }

        add(iconLabel, BorderLayout.WEST);
        add(field, BorderLayout.CENTER);
        applyTheme();
    }

    public JTextField getTextField() { return field; }
    public String getText() { return field.getText(); }
    public void setText(String text) { field.setText(text); }

    public void applyTheme() {
        ThemeManager tm = ThemeManager.getInstance();
        iconLabel.setIcon(VectorIcons.of(VectorIcons.Kind.SEARCH, 15, tm.mutedText()));
        field.setForeground(tm.text());
        field.setBackground(tm.surfaceAlt());
        field.setCaretColor(tm.text());
        field.setSelectionColor(tm.secondary());
        field.setSelectedTextColor(Color.WHITE);
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        ThemeManager tm = ThemeManager.getInstance();
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(tm.surfaceAlt());
        g2.fillRoundRect(0, 0, getWidth(), getHeight(), UIConstants.INPUT_RADIUS, UIConstants.INPUT_RADIUS);
        g2.setColor(tm.border());
        g2.setStroke(new BasicStroke(1f));
        g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, UIConstants.INPUT_RADIUS, UIConstants.INPUT_RADIUS);
        g2.dispose();
        super.paintComponent(g);
    }

    @Override
    protected void paintChildren(Graphics g) {
        super.paintChildren(g);
        if (field.getText().isEmpty() && placeholder != null && !placeholder.isEmpty()) {
            ThemeManager tm = ThemeManager.getInstance();
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setFont(FontManager.body());
            g2.setColor(tm.mutedText());
            int x = iconLabel.getX() + iconLabel.getWidth() + 8;
            int y = (getHeight() + g2.getFontMetrics().getAscent() - g2.getFontMetrics().getDescent()) / 2;
            g2.drawString(placeholder, x, y);
            g2.dispose();
        }
    }
}
