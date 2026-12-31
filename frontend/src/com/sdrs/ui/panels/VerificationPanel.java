package com.sdrs.ui.panels;

import com.sdrs.alerts.AlertSource;
import com.sdrs.enums.AlertStatus;
import com.sdrs.model.DisasterZone;
import com.sdrs.ui.components.ModernButton;
import com.sdrs.ui.components.ModernTable;
import com.sdrs.ui.components.ProgressCard;
import com.sdrs.ui.components.RoundedPanel;
import com.sdrs.ui.components.StatCard;
import com.sdrs.ui.components.StatusBadge;
import com.sdrs.ui.components.VectorIcons;
import com.sdrs.ui.theme.FontManager;
import com.sdrs.ui.theme.ThemeManager;
import com.sdrs.util.ValidationUtils;

import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.util.List;
import java.util.ArrayList;

 


 
public class VerificationPanel extends JPanel implements RefreshablePanel {
    private final UIContext ctx;
    private final JLabel titleLabel = new JLabel("Verification Engine");
    private final JLabel subtitleLabel = new JLabel("4-layer telemetry cross-check, crowd consensus, trust scoring, and recon drone outcomes");

    private final StatCard verifiedCard;
    private final StatCard probableCard;
    private final StatCard suspiciousCard;
    private final StatCard rejectedCard;

    private final ModernTable outcomesTable;
    private final ModernTable consensusTable;
    private final JTextArea logArea = new JTextArea();
    private final JScrollPane logScroll;
    private final RoundedPanel outcomesCard = new RoundedPanel(new BorderLayout(0, 8));
    private final RoundedPanel consensusCard = new RoundedPanel(new BorderLayout(0, 8));
    private final RoundedPanel logCard = new RoundedPanel(new BorderLayout(0, 8));
    private final JLabel outcomesTitle = new JLabel("Verification Outcomes");
    private final JLabel consensusTitle = new JLabel("Crowd Consensus Progress (Threshold: 3 Unique Reporters)");
    private final JLabel logTitle = new JLabel("Live Verification Decision Log");
    private final List<AlertSource> visibleAlerts = new ArrayList<>();

    public VerificationPanel(UIContext ctx) {
        this.ctx = ctx;
        setLayout(new BorderLayout(0, 14));
        setBorder(new EmptyBorder(18, 20, 20, 20));
        setOpaque(false);

        ModernButton flagBtn = new ModernButton("Flag False Report", ModernButton.Variant.DANGER);
        flagBtn.addActionListener(e -> flagFalseReportDialog());
        ModernButton verifyBtn = new ModernButton("Verify Citizen Report", ModernButton.Variant.SUCCESS);
        verifyBtn.setName("verification-verify-citizen");
        verifyBtn.addActionListener(e -> verifyCitizenReport());
        JPanel header = PanelSupport.createPageHeader(titleLabel, subtitleLabel, flagBtn, verifyBtn);

        ThemeManager tm = ThemeManager.getInstance();
        verifiedCard = new StatCard("Verified Alerts", VectorIcons.Kind.CHECK, tm.success(), "VERIFIED", StatusBadge.Tone.SUCCESS);
        probableCard = new StatCard("Probable (Awaiting)", VectorIcons.Kind.ALERTS, tm.secondary(), "PROBABLE", StatusBadge.Tone.INFO);
        suspiciousCard = new StatCard("Suspicious Claims", VectorIcons.Kind.WARNING, tm.warning(), "SUSPICIOUS", StatusBadge.Tone.WARNING);
        rejectedCard = new StatCard("Rejected Claims", VectorIcons.Kind.WARNING, tm.danger(), "REJECTED", StatusBadge.Tone.DANGER);

        JPanel statsRow = new JPanel(new GridLayout(1, 4, 14, 14));
        statsRow.setOpaque(false);
        statsRow.setPreferredSize(new Dimension(0, 132));
        statsRow.add(verifiedCard);
        statsRow.add(probableCard);
        statsRow.add(suspiciousCard);
        statsRow.add(rejectedCard);

        outcomesTable = new ModernTable("Alert ID", "Source", "Zone", "Disaster", "Verification Note", "Outcome");
        outcomesTable.setStatusBadgeColumn(5);
        outcomesCard.setBorder(new EmptyBorder(12, 14, 12, 14));
        outcomesTitle.setFont(FontManager.h3());
        outcomesCard.add(outcomesTitle, BorderLayout.NORTH);
        outcomesCard.add(outcomesTable, BorderLayout.CENTER);

        consensusTable = new ModernTable("Zone ID", "Zone Name", "Disaster Type", "Votes", "Consensus %");
        consensusTable.setProgressColumn(4);
        consensusCard.setBorder(new EmptyBorder(12, 14, 12, 14));
        consensusTitle.setFont(FontManager.h3());
        consensusCard.add(consensusTitle, BorderLayout.NORTH);
        consensusCard.add(consensusTable, BorderLayout.CENTER);

        JPanel middleGrid = new JPanel(new GridLayout(1, 2, 14, 14));
        middleGrid.setOpaque(false);
        middleGrid.add(outcomesCard);
        middleGrid.add(consensusCard);

        logArea.setEditable(false);
        logArea.setFont(FontManager.mono());
        logScroll = new JScrollPane(logArea);
        logCard.setBorder(new EmptyBorder(12, 14, 12, 14));
        logCard.setPreferredSize(new Dimension(0, 175));
        logTitle.setFont(FontManager.h3());
        logCard.add(logTitle, BorderLayout.NORTH);
        logCard.add(logScroll, BorderLayout.CENTER);

        JPanel topBlock = new JPanel(new BorderLayout(0, 14));
        topBlock.setOpaque(false);
        topBlock.add(header, BorderLayout.NORTH);
        topBlock.add(statsRow, BorderLayout.CENTER);

        add(topBlock, BorderLayout.NORTH);
        add(middleGrid, BorderLayout.CENTER);
        add(logCard, BorderLayout.SOUTH);
        applyTheme();
    }

    @Override
    public void refreshData() {
        var ve = ctx.getApp().getVerificationEngine();
        long ver = ve.countByStatus(AlertStatus.VERIFIED);
        long prob = ve.countByStatus(AlertStatus.PROBABLE);
        long susp = ve.countByStatus(AlertStatus.SUSPICIOUS);
        long rej = ve.countByStatus(AlertStatus.REJECTED);
        int total = ve.getAlertHistory().size();

        verifiedCard.update(String.valueOf(ver), "of " + total + " alerts", "VERIFIED", StatusBadge.Tone.SUCCESS);
        probableCard.update(String.valueOf(prob), "pending consensus", "PROBABLE", StatusBadge.Tone.INFO);
        suspiciousCard.update(String.valueOf(susp), "telemetry conflict", "SUSPICIOUS", StatusBadge.Tone.WARNING);
        rejectedCard.update(String.valueOf(rej), "blocked / refuted", "REJECTED", StatusBadge.Tone.DANGER);

        var oModel = outcomesTable.getModel();
        oModel.setRowCount(0);
        visibleAlerts.clear();
        List<AlertSource> alerts = ve.getAlertHistory();
        for (int i = alerts.size() - 1; i >= 0; i--) {
            AlertSource a = alerts.get(i);
            visibleAlerts.add(a);
            oModel.addRow(new Object[]{
                    a.getAlertId(), a.getSourceType().name(), a.getZoneId(),
                    a.getDisasterType().name(), a.getVerificationNote(), a.getAlertStatus().name()
            });
        }

        var cModel = consensusTable.getModel();
        cModel.setRowCount(0);
        for (DisasterZone z : ctx.getApp().getZones()) {
            int votes = ve.getConsensusCount(z.getZoneId(), z.getDisasterType());
            double pct = Math.min(100.0, (votes * 100.0) / 3.0);
            cModel.addRow(new Object[]{
                    z.getZoneId(), z.getZoneName(), z.getDisasterType().name(),
                    votes + " / 3", pct
            });
        }

        List<String> logs = ve.getVerificationLogs();
        logArea.setText(logs.isEmpty()
                ? "No verification log events in this session yet. Submit an alert to see verification activity."
                : String.join("\n", logs));
        logArea.setCaretPosition(logArea.getDocument().getLength());
    }

    private void verifyCitizenReport() {
        int row = outcomesTable.getSelectedModelRow();
        if (row < 0 || row >= visibleAlerts.size()) {
            ctx.showMessage("Select Report", "Select a citizen report from Verification Outcomes.");
            return;
        }
        AlertSource alert = visibleAlerts.get(row);
        if (alert.getSourceType() != com.sdrs.enums.AlertType.CITIZEN_SOS
                && alert.getSourceType() != com.sdrs.enums.AlertType.OFFLINE_SMS) {
            ctx.showMessage("Citizen Report Required",
                    "Select a citizen SOS or offline-SMS report to verify.");
            return;
        }
        if (alert.getAlertStatus() == AlertStatus.VERIFIED) {
            ctx.showMessage("Already Verified", "This citizen report is already verified.");
            return;
        }
        int choice = JOptionPane.showConfirmDialog(ctx.getFrame(),
                "Verify this citizen report manually?\nAlert: " + alert.getAlertId(),
                "Verify Citizen Report", JOptionPane.YES_NO_OPTION);
        if (choice != JOptionPane.YES_OPTION) return;

        ctx.runSync("Verify Citizen Report " + alert.getAlertId(), "Verification", () -> {
            ctx.getApp().getVerificationEngine().verifyCitizenReportByAdmin(alert);
            ctx.notifyIncidentReport(alert);
            ctx.getApp().saveData();
        });
    }

    private void flagFalseReportDialog() {
        JTextField phoneField = new JTextField();
        JTextField reasonField = new JTextField();
        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        PanelSupport.addGridRow(form, 0, "Reporter Phone (11 digits):", phoneField);
        PanelSupport.addGridRow(form, 1, "Penalty Reason:", reasonField);

        if (!PanelSupport.showFormDialog(ctx.getFrame(), "Flag False Report", form)) return;

        ctx.runSync("Flag False Report", "Verification", () -> {
            String phone = phoneField.getText().trim();
            String reason = ValidationUtils.sanitizeText(reasonField.getText());
            if (!ValidationUtils.isValidPhone(phone)) {
                throw new IllegalArgumentException("Enter an exact 11-digit reporter phone number.");
            }
            if (reason.isEmpty()) {
                throw new IllegalArgumentException("A penalty reason is required.");
            }
            if (!ctx.getApp().getReporters().containsKey(phone)) {
                throw new IllegalArgumentException("No reporter profile found for that phone number.");
            }
            ctx.getApp().getVerificationEngine().markReportFalse(phone, reason);
        });
    }

    @Override
    public void applyTheme() {
        ThemeManager tm = ThemeManager.getInstance();
        setBackground(tm.bg());
        titleLabel.setForeground(tm.text());
        subtitleLabel.setForeground(tm.mutedText());
        outcomesTitle.setForeground(tm.text());
        consensusTitle.setForeground(tm.text());
        logTitle.setForeground(tm.text());
        verifiedCard.applyTheme();
        probableCard.applyTheme();
        suspiciousCard.applyTheme();
        rejectedCard.applyTheme();
        outcomesTable.applyTheme();
        consensusTable.applyTheme();
        logArea.setBackground(tm.surface());
        logArea.setForeground(tm.text());
        tm.styleScrollPane(logScroll);
        outcomesCard.repaint();
        consensusCard.repaint();
        logCard.repaint();
        repaint();
    }
}
