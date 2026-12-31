package com.sdrs.ui.panels;

import com.sdrs.ui.components.ModernButton;
import com.sdrs.ui.components.RoundedPanel;
import com.sdrs.ui.theme.FontManager;
import com.sdrs.ui.theme.ThemeManager;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.List;

 

 
public class SettingsPanel extends JPanel implements RefreshablePanel {
    private final UIContext ctx;
    private final JLabel titleLabel = new JLabel("System Settings & Diagnostics");
    private final JLabel subtitleLabel = new JLabel("Appearance theme persistence, data storage controls, and startup load diagnostics");

    private final RoundedPanel themeCard = new RoundedPanel(new BorderLayout(0, 10));
    private final RoundedPanel dataCard = new RoundedPanel(new BorderLayout(0, 10));
    private final RoundedPanel warningsCard = new RoundedPanel(new BorderLayout(0, 8));

    private final JLabel themeTitle = new JLabel("Interface Theme");
    private final JLabel themeStatusLabel = new JLabel();
    private final JLabel dataTitle = new JLabel("Persistence & Session Activity");
    private final JLabel dataInfoLabel = new JLabel();
    private final JLabel warningsTitle = new JLabel("Data Load Warnings & Diagnostics");
    private final JTextArea warningsArea = new JTextArea();
    private final JScrollPane warningsScroll;

    public SettingsPanel(UIContext ctx) {
        this.ctx = ctx;
        setLayout(new BorderLayout(0, 14));
        setBorder(new EmptyBorder(18, 20, 20, 20));
        setOpaque(false);

        JPanel header = PanelSupport.createPageHeader(titleLabel, subtitleLabel);

        
        themeCard.setBorder(new EmptyBorder(16, 18, 16, 18));
        themeTitle.setFont(FontManager.h3());
        themeStatusLabel.setFont(FontManager.body());
        themeCard.add(themeTitle, BorderLayout.NORTH);
        themeCard.add(themeStatusLabel, BorderLayout.CENTER);

        
        dataCard.setBorder(new EmptyBorder(16, 18, 16, 18));
        dataTitle.setFont(FontManager.h3());
        dataInfoLabel.setFont(FontManager.body());
        JPanel dataBtns = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        dataBtns.setOpaque(false);
        ModernButton saveNowBtn = new ModernButton("Save All Data Now", ModernButton.Variant.SUCCESS);
        saveNowBtn.addActionListener(e -> ctx.runAsync("Save All Data", "Settings",
                () -> ctx.getApp().saveData(),
                () -> {
                    ctx.refreshAll();
                    ctx.showMessage("Data Saved", "All SDRS TXT files, SMS buffer, and audit report saved.");
                }));
        ModernButton clearActBtn = new ModernButton("Clear Session Activity Log", ModernButton.Variant.OUTLINE);
        clearActBtn.addActionListener(e -> {
            ctx.clearActivities();
            ctx.refreshAll();
        });
        dataBtns.add(saveNowBtn);
        dataBtns.add(clearActBtn);
        dataCard.add(dataTitle, BorderLayout.NORTH);
        dataCard.add(dataInfoLabel, BorderLayout.CENTER);
        dataCard.add(dataBtns, BorderLayout.SOUTH);

        JPanel topCards = new JPanel(new GridLayout(1, 2, 14, 14));
        topCards.setOpaque(false);
        topCards.setPreferredSize(new Dimension(0, 155));
        topCards.add(themeCard);
        topCards.add(dataCard);

        
        warningsCard.setBorder(new EmptyBorder(14, 16, 14, 16));
        warningsTitle.setFont(FontManager.h3());
        warningsArea.setEditable(false);
        warningsArea.setFont(FontManager.mono());
        warningsScroll = new JScrollPane(warningsArea);
        warningsCard.add(warningsTitle, BorderLayout.NORTH);
        warningsCard.add(warningsScroll, BorderLayout.CENTER);

        JPanel topStack = new JPanel(new BorderLayout(0, 14));
        topStack.setOpaque(false);
        topStack.add(header, BorderLayout.NORTH);
        topStack.add(topCards, BorderLayout.CENTER);

        add(topStack, BorderLayout.NORTH);
        add(warningsCard, BorderLayout.CENTER);
        applyTheme();
    }

    @Override
    public void refreshData() {
        var app = ctx.getApp();
        ThemeManager tm = ThemeManager.getInstance();
        themeStatusLabel.setText("Dark Navy theme is fixed for the entire application.");
        dataInfoLabel.setText(String.format(
                "<html>Zones: %d &nbsp;|&nbsp; Fleet: %d &nbsp;|&nbsp; Alerts: %d &nbsp;|&nbsp; Missions: %d &nbsp;|&nbsp; Buffered SMS: %d</html>",
                app.getZones().size(), app.getFleet().size(),
                app.getVerificationEngine().getAlertHistory().size(),
                app.getDispatchCenter().getMissionHistory().size(),
                app.getSmsBuffer().getPendingCount()));

        List<String> warnings = app.getLoadWarnings();
        if (warnings.isEmpty()) {
            warningsArea.setText("No data load warnings. All TXT data files loaded cleanly.\n"
                    + "Java Version: " + System.getProperty("java.version") + "\n"
                    + "Data Files: zone_telemetry.txt, fleet_data.txt, facilities_data.txt, reporter_data.txt, "
                    + "inventory_data.txt, mission_history.txt, alert_history.txt, sms_queue.txt");
        } else {
            warningsArea.setText("DATA LOAD WARNINGS:\n" + String.join("\n", warnings));
        }
        warningsArea.setCaretPosition(0);
    }

    @Override
    public void applyTheme() {
        ThemeManager tm = ThemeManager.getInstance();
        setBackground(tm.bg());
        titleLabel.setForeground(tm.text());
        subtitleLabel.setForeground(tm.mutedText());
        themeTitle.setForeground(tm.text());
        themeStatusLabel.setForeground(tm.mutedText());
        dataTitle.setForeground(tm.text());
        dataInfoLabel.setForeground(tm.mutedText());
        warningsTitle.setForeground(tm.text());
        warningsArea.setBackground(tm.surface());
        warningsArea.setForeground(tm.text());
        tm.styleScrollPane(warningsScroll);
        themeCard.repaint();
        dataCard.repaint();
        warningsCard.repaint();
        repaint();
    }
}
