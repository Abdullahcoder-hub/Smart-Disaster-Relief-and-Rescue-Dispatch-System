package com.sdrs.ui.components;

import com.sdrs.ui.theme.FontManager;
import com.sdrs.ui.theme.ThemeManager;
import com.sdrs.ui.theme.UIConstants;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;

 


 
public class HeaderPanel extends JPanel {
    private static final DateTimeFormatter CLOCK_FMT = DateTimeFormatter.ofPattern("EEE, MMM dd yyyy  HH:mm:ss");

    private final JLabel logoLabel = new JLabel();
    private final JLabel pageTitleLabel = new JLabel("SDRS Command Center");
    private final JLabel clockLabel = new JLabel();
    private final SearchField searchField;
    private final ModernButton notificationButton;
    private final ModernButton settingsButton;
    private final ModernButton saveButton;
    private final ModernButton logoutButton;
    private final JLabel profileLabel = new JLabel("Admin");
    private final JProgressBar busyBar = new JProgressBar();
    private final JLabel busyLabel = new JLabel();
    private final Timer clockTimer;

    public HeaderPanel(Consumer<String> onSearch,
                       Runnable onNotifications,
                       Runnable onSettings,
                       Runnable onSave,
                       Runnable onLogout) {
        setLayout(new BorderLayout(14, 0));
        setPreferredSize(new Dimension(0, UIConstants.HEADER_HEIGHT));
        setBorder(new EmptyBorder(10, 18, 10, 18));

        
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        left.setOpaque(false);
        JPanel titleStack = new JPanel();
        titleStack.setOpaque(false);
        titleStack.setLayout(new BoxLayout(titleStack, BoxLayout.Y_AXIS));
        pageTitleLabel.setFont(FontManager.h2());
        pageTitleLabel.setBorder(new EmptyBorder(0, 0, 0, 12));
        clockLabel.setFont(FontManager.caption());
        clockLabel.setBorder(new EmptyBorder(0, 0, 0, 12));
        updateClock();
        titleStack.add(pageTitleLabel);
        titleStack.add(clockLabel);

        left.add(logoLabel);
        left.add(titleStack);

        
        JPanel center = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        center.setOpaque(false);
        searchField = new SearchField("Search zones, alerts, units...", onSearch);
        searchField.getTextField().setName("global-search-field");
        searchField.setPreferredSize(new Dimension(210, 36));
        busyBar.setIndeterminate(true);
        busyBar.setPreferredSize(new Dimension(90, 8));
        busyBar.setVisible(false);
        busyLabel.setFont(FontManager.caption());
        busyLabel.setVisible(false);
        center.add(searchField);
        center.add(busyBar);
        center.add(busyLabel);

        
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
        right.setOpaque(false);

        notificationButton = new ModernButton("0", ModernButton.Variant.OUTLINE);
        notificationButton.setToolTipText("Review incident reports, dispatch requests, and system alerts");
        notificationButton.addActionListener(e -> { if (onNotifications != null) onNotifications.run(); });

        settingsButton = new ModernButton("", ModernButton.Variant.OUTLINE);
        settingsButton.setToolTipText("System Settings");
        settingsButton.addActionListener(e -> { if (onSettings != null) onSettings.run(); });

        profileLabel.setFont(FontManager.label());
        profileLabel.setBorder(new EmptyBorder(6, 10, 6, 10));

        saveButton = new ModernButton("Save", ModernButton.Variant.PRIMARY);
        saveButton.addActionListener(e -> { if (onSave != null) onSave.run(); });

        logoutButton = new ModernButton("Logout", ModernButton.Variant.OUTLINE);
        logoutButton.addActionListener(e -> { if (onLogout != null) onLogout.run(); });

        right.add(notificationButton);
        right.add(settingsButton);
        right.add(Box.createHorizontalStrut(2));
        right.add(profileLabel);
        right.add(saveButton);
        right.add(logoutButton);

        add(left, BorderLayout.WEST);
        add(center, BorderLayout.CENTER);
        add(right, BorderLayout.EAST);

        clockTimer = new Timer(1000, e -> updateClock());
        clockTimer.start();
        applyTheme();
    }

    private void updateClock() {
        clockLabel.setText("SDRS Operations  |  " + LocalDateTime.now().format(CLOCK_FMT));
    }

    public void setPageTitle(String title) {
        pageTitleLabel.setText(title);
    }

    public void setNotificationCount(int count) {
        notificationButton.setText(String.valueOf(Math.max(0, count)));
        if (count > 0) {
            notificationButton.setVariant(ModernButton.Variant.WARNING);
        } else {
            notificationButton.setVariant(ModernButton.Variant.OUTLINE);
        }
    }

    public void setAdminUsername(String username) {
        profileLabel.setText(username == null || username.isBlank() ? "Admin" : username.trim());
    }

    public void setBusy(boolean busy, String message) {
        busyBar.setVisible(busy);
        busyLabel.setVisible(busy && message != null && !message.isBlank());
        busyLabel.setText(message == null ? "" : message);
        saveButton.setEnabled(!busy);
    }

    public String getSearchQuery() {
        return searchField.getText();
    }

    public void clearSearch() {
        searchField.setText("");
    }

    public void dispose() {
        clockTimer.stop();
    }

    public void applyTheme() {
        ThemeManager tm = ThemeManager.getInstance();
        setBackground(tm.surface());
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, tm.border()),
                new EmptyBorder(10, 18, 10, 18)));
        logoLabel.setIcon(VectorIcons.of(VectorIcons.Kind.LOGO, 26, tm.secondary()));
        pageTitleLabel.setForeground(tm.text());
        clockLabel.setForeground(tm.mutedText());
        busyLabel.setForeground(tm.mutedText());
        profileLabel.setForeground(tm.text());
        profileLabel.setIcon(VectorIcons.of(VectorIcons.Kind.USER, 15, tm.secondary()));
        notificationButton.setIcon(VectorIcons.of(VectorIcons.Kind.BELL, 15, tm.text()));
        settingsButton.setIcon(VectorIcons.of(VectorIcons.Kind.SETTINGS, 15, tm.text()));
        searchField.applyTheme();
        repaint();
    }
}
