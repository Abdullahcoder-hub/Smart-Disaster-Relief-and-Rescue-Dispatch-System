package com.sdrs.ui.theme;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JComboBox;
import javax.swing.JList;
import javax.swing.JComponent;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JPasswordField;
import javax.swing.JFormattedTextField;
import javax.swing.JTextField;
import javax.swing.JTextArea;
import javax.swing.JButton;
import javax.swing.UIManager;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.plaf.basic.BasicArrowButton;
import javax.swing.plaf.basic.BasicFormattedTextFieldUI;
import javax.swing.plaf.basic.BasicPasswordFieldUI;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.plaf.basic.BasicTextAreaUI;
import javax.swing.plaf.basic.BasicTextFieldUI;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public final class ThemeManager {
    public enum ThemeMode {
        LIGHT, DARK
    }

    public interface ThemeListener {
        void onThemeChanged(ThemeMode mode);
    }

    private static final ThemeManager INSTANCE = new ThemeManager();

    private final List<ThemeListener> listeners = new CopyOnWriteArrayList<>();
    private ThemeMode mode;

    private ThemeManager() {
        this.mode = ThemeMode.DARK;
    }

    public static ThemeManager getInstance() {
        return INSTANCE;
    }

    public ThemeMode getMode() {
        return mode;
    }

    public boolean isDark() {
        return mode == ThemeMode.DARK;
    }

    public void setMode(ThemeMode newMode) {
        if (newMode == null) return;
        this.mode = ThemeMode.DARK;
        installDefaults();
        for (ThemeListener listener : listeners) listener.onThemeChanged(ThemeMode.DARK);
    }

    public void toggleTheme() {
        setMode(ThemeMode.DARK);
    }

    public void addListener(ThemeListener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    public void removeListener(ThemeListener listener) {
        listeners.remove(listener);
    }

    public void installDefaults() {
        UIManager.put("control", bg());
        UIManager.put("nimbusBase", primary());
        UIManager.put("nimbusBlueGrey", surfaceAlt());
        UIManager.put("nimbusLightBackground", surface());
        UIManager.put("nimbusFocus", secondary());
        UIManager.put("nimbusSelectionBackground", secondary());
        UIManager.put("nimbusSelectedText", Color.WHITE);
        UIManager.put("text", text());
        UIManager.put("Panel.background", bg());
        UIManager.put("OptionPane.background", surface());
        UIManager.put("OptionPane.messageForeground", text());
        UIManager.put("Label.foreground", text());
        UIManager.put("Button.font", FontManager.bodyBold());
        UIManager.put("Label.font", FontManager.body());
        UIManager.put("TextField.font", FontManager.body());
        UIManager.put("TextField.background", surface());
        UIManager.put("TextField.foreground", text());
        UIManager.put("TextField.selectionBackground", secondary());
        UIManager.put("TextField.selectionForeground", Color.WHITE);
        UIManager.put("FormattedTextField.background", surface());
        UIManager.put("FormattedTextField.foreground", text());
        UIManager.put("FormattedTextField.selectionBackground", secondary());
        UIManager.put("FormattedTextField.selectionForeground", Color.WHITE);
        UIManager.put("Spinner.background", surface());
        UIManager.put("Spinner.foreground", text());
        UIManager.put("TextArea.font", FontManager.body());
        UIManager.put("TextArea.background", surface());
        UIManager.put("TextArea.foreground", text());
        UIManager.put("TextArea.selectionBackground", secondary());
        UIManager.put("TextArea.selectionForeground", Color.WHITE);
        UIManager.put("ComboBox.background", surface());
        UIManager.put("ComboBox.foreground", text());
        UIManager.put("Table.background", surface());
        UIManager.put("Table.foreground", text());
        UIManager.put("ToolTipUI", "javax.swing.plaf.basic.BasicToolTipUI");
        UIManager.put("ToolTip.background", surface());
        UIManager.put("ToolTip.foreground", text());
        UIManager.put("ToolTip.font", FontManager.body());
        UIManager.put("ToolTip.border", BorderFactory.createCompoundBorder(
                new LineBorder(border(), 1), new EmptyBorder(6, 8, 6, 8)));
        UIManager.put("ScrollPane.background", surface());
    }

    public Color primary() { return isDark() ? UIConstants.DARK_PRIMARY : UIConstants.LIGHT_PRIMARY; }
    public Color secondary() { return isDark() ? UIConstants.DARK_SECONDARY : UIConstants.LIGHT_SECONDARY; }
    public Color bg() { return isDark() ? UIConstants.DARK_BG : UIConstants.LIGHT_BG; }
    public Color surface() { return isDark() ? UIConstants.DARK_SURFACE : UIConstants.LIGHT_SURFACE; }
    public Color surfaceAlt() { return isDark() ? UIConstants.DARK_SURFACE_ALT : UIConstants.LIGHT_SURFACE_ALT; }
    public Color text() { return isDark() ? UIConstants.DARK_TEXT : UIConstants.LIGHT_TEXT; }
    public Color mutedText() { return isDark() ? UIConstants.DARK_MUTED : UIConstants.LIGHT_MUTED; }
    public Color border() { return isDark() ? UIConstants.DARK_BORDER : UIConstants.LIGHT_BORDER; }
    public Color tableStripe() { return isDark() ? UIConstants.DARK_STRIPE : UIConstants.LIGHT_STRIPE; }
    public Color tableHover() { return isDark() ? UIConstants.DARK_HOVER : UIConstants.LIGHT_HOVER; }

    public Color sidebarBg() { return isDark() ? UIConstants.SIDEBAR_BG_DARK : UIConstants.SIDEBAR_BG_LIGHT; }
    public Color sidebarHover() { return UIConstants.SIDEBAR_HOVER; }
    public Color sidebarActive() { return UIConstants.SIDEBAR_ACTIVE; }
    public Color sidebarText() { return UIConstants.SIDEBAR_TEXT; }
    public Color sidebarMuted() { return UIConstants.SIDEBAR_MUTED; }

    public Color success() { return isDark() ? UIConstants.SUCCESS_DARK : UIConstants.SUCCESS; }
    public Color warning() { return isDark() ? UIConstants.WARNING_DARK : UIConstants.WARNING; }
    public Color danger() { return isDark() ? UIConstants.DANGER_DARK : UIConstants.DANGER; }
    public Color info() { return isDark() ? UIConstants.INFO_DARK : UIConstants.INFO; }
    public Color teal() { return UIConstants.TEAL; }
    public Color purple() { return UIConstants.PURPLE; }

    public Color shadow() {
        return isDark() ? new Color(0, 0, 0, 55) : new Color(15, 23, 42, 18);
    }

    public void styleInput(JComponent input) {
        input.setFont(FontManager.body());
        input.setForeground(text());
        input.setBackground(surface());
        if (input instanceof javax.swing.text.JTextComponent textComponent) {
            textComponent.setCaretColor(text());
            textComponent.setSelectionColor(secondary());
            textComponent.setSelectedTextColor(Color.WHITE);
            textComponent.setOpaque(true);
            if (textComponent instanceof JPasswordField passwordField) {
                passwordField.setUI(new BasicPasswordFieldUI());
            } else if (textComponent instanceof JFormattedTextField formattedTextField) {
                formattedTextField.setUI(new BasicFormattedTextFieldUI());
            } else if (textComponent instanceof JTextField textField) {
                textField.setUI(new BasicTextFieldUI());
            } else if (textComponent instanceof JTextArea textArea) {
                textArea.setUI(new BasicTextAreaUI());
            }
        }
        if (input instanceof JSpinner spinner) {
            spinner.setPreferredSize(new Dimension(180, 38));
            spinner.setBorder(new LineBorder(border(), 1));
            if (spinner.getEditor() instanceof JSpinner.DefaultEditor editor) {
                editor.setOpaque(true);
                editor.setBackground(surface());
                editor.getTextField().setUI(new BasicFormattedTextFieldUI());
                editor.getTextField().setFont(FontManager.body());
                editor.getTextField().setOpaque(true);
                editor.getTextField().setForeground(text());
                editor.getTextField().setBackground(surface());
                editor.getTextField().setCaretColor(text());
                editor.getTextField().setSelectionColor(secondary());
                editor.getTextField().setSelectedTextColor(Color.WHITE);
                editor.getTextField().setBorder(new EmptyBorder(6, 10, 6, 10));
            }
        } else if (input instanceof JComboBox<?> combo) {
            combo.setOpaque(true);
            combo.setPreferredSize(new Dimension(200, 38));
            combo.setBorder(new LineBorder(border(), 1));
            combo.setRenderer(new DefaultListCellRenderer() {
                @Override
                public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                              boolean isSelected, boolean cellHasFocus) {
                    Component component = super.getListCellRendererComponent(
                            list, value, index, isSelected, cellHasFocus);
                    setOpaque(true);
                    setBorder(new EmptyBorder(4, 8, 4, 8));
                    setBackground(isSelected ? secondary() : surface());
                    setForeground(isSelected ? Color.WHITE : text());
                    return component;
                }
            });
        } else if (input instanceof JTextArea area) {
            area.setBorder(new EmptyBorder(8, 10, 8, 10));
        } else {
            input.setPreferredSize(new Dimension(220, 38));
            input.setBorder(new CompoundBorder(new LineBorder(border(), 1), new EmptyBorder(6, 10, 6, 10)));
            if (input instanceof javax.swing.text.JTextComponent tc) {
                tc.setCaretColor(text());
            }
        }
    }

    public void styleScrollPane(JScrollPane scrollPane) {
        scrollPane.setBorder(BorderFactory.createLineBorder(border(), 1));
        scrollPane.getViewport().setBackground(surface());
        scrollPane.setBackground(surface());
        scrollPane.setWheelScrollingEnabled(true);
        styleScrollBar(scrollPane.getVerticalScrollBar());
        styleScrollBar(scrollPane.getHorizontalScrollBar());
    }

    public void styleScrollBar(JScrollBar bar) {
        if (bar == null) return;
        bar.setUnitIncrement(18);
        bar.setBorder(null);
        bar.setPreferredSize(bar.getOrientation() == JScrollBar.VERTICAL ? new Dimension(14, 0) : new Dimension(0, 14));
        bar.setUI(new BasicScrollBarUI() {
            @Override
            protected void configureScrollBarColors() {
                thumbColor = isDark() ? new Color(0x475569) : new Color(0xCBD5E1);
                trackColor = bg();
            }

            @Override
            protected javax.swing.JButton createDecreaseButton(int orientation) {
                return scrollButton(orientation);
            }

            @Override
            protected javax.swing.JButton createIncreaseButton(int orientation) {
                return scrollButton(orientation);
            }

            @Override
            protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
                if (r.isEmpty() || !bar.isEnabled()) return;
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(thumbColor);
                g2.fillRoundRect(r.x + 1, r.y + 1, Math.max(2, r.width - 2), Math.max(2, r.height - 2), 6, 6);
                g2.dispose();
            }
        });
    }

    private JButton scrollButton(int orientation) {
        BasicArrowButton button = new BasicArrowButton(
                orientation, surfaceAlt(), border(), mutedText(), surfaceAlt());
        button.setPreferredSize(new Dimension(14, 14));
        button.setFocusable(false);
        return button;
    }
}
