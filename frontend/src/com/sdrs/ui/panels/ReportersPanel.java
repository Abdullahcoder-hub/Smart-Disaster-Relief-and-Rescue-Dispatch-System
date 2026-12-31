package com.sdrs.ui.panels;

import com.sdrs.enums.ReporterStatus;
import com.sdrs.model.ReporterProfile;
import com.sdrs.ui.components.ModernButton;
import com.sdrs.ui.components.ModernTable;
import com.sdrs.ui.components.RoundedPanel;
import com.sdrs.ui.components.SearchField;
import com.sdrs.ui.theme.FontManager;
import com.sdrs.ui.theme.ThemeManager;
import com.sdrs.util.ValidationUtils;

import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagLayout;
import java.util.ArrayList;
import java.util.List;

 


 
public class ReportersPanel extends JPanel implements RefreshablePanel {
    private final UIContext ctx;
    private final JLabel titleLabel = new JLabel("Reporter Management");
    private final JLabel subtitleLabel = new JLabel("Citizen reporter trust scores, consensus votes, and blacklist enforcement");
    private final JLabel summaryLabel = new JLabel();

    private final SearchField searchField;
    private final JComboBox<String> statusFilter = new JComboBox<>(new String[]{"All", "ACTIVE", "PROBATION", "BLACKLISTED"});
    private final JCheckBox unmaskToggle = new JCheckBox("Show Full Phone Numbers");
    private final ModernTable table;
    private final RoundedPanel tableCard = new RoundedPanel(new BorderLayout(0, 10));
    private final List<ReporterProfile> visibleReporters = new ArrayList<>();

    public ReportersPanel(UIContext ctx) {
        this.ctx = ctx;
        setLayout(new BorderLayout(0, 14));
        setBorder(new EmptyBorder(18, 20, 20, 20));
        setOpaque(false);

        ModernButton penalizeBtn = new ModernButton("Penalize Selected", ModernButton.Variant.DANGER);
        penalizeBtn.addActionListener(e -> penalizeSelected());

        ModernButton detailsBtn = new ModernButton("View History", ModernButton.Variant.OUTLINE);
        detailsBtn.addActionListener(e -> viewSelected());

        JPanel header = PanelSupport.createPageHeader(titleLabel, subtitleLabel, detailsBtn, penalizeBtn);

        JPanel filterBar = new JPanel(new BorderLayout(10, 0));
        filterBar.setOpaque(false);
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        left.setOpaque(false);
        searchField = new SearchField("Search by reporter ID or phone...", q -> populateTable());
        statusFilter.addActionListener(e -> populateTable());
        unmaskToggle.setOpaque(false);
        unmaskToggle.addActionListener(e -> populateTable());
        left.add(searchField);
        left.add(statusFilter);
        left.add(unmaskToggle);

        summaryLabel.setFont(FontManager.label());
        filterBar.add(left, BorderLayout.WEST);
        filterBar.add(summaryLabel, BorderLayout.EAST);

        table = new ModernTable("Reporter ID", "Phone Number", "Trust Score", "Reports", "Consensus Votes", "Status");
        table.setProgressColumn(2, true);
        table.setStatusBadgeColumn(5);

        tableCard.setBorder(new EmptyBorder(14, 16, 14, 16));
        tableCard.add(filterBar, BorderLayout.NORTH);
        tableCard.add(table, BorderLayout.CENTER);

        add(header, BorderLayout.NORTH);
        add(tableCard, BorderLayout.CENTER);
        applyTheme();
    }

    @Override
    public void refreshData() {
        populateTable();
    }

    private void populateTable() {
        String q = (searchField.getText() + " " + ctx.getGlobalSearch()).trim().toLowerCase();
        String sf = (String) statusFilter.getSelectedItem();
        boolean showFull = unmaskToggle.isSelected();

        visibleReporters.clear();
        var model = table.getModel();
        model.setRowCount(0);

        long blacklisted = 0;
        for (ReporterProfile rp : ctx.getApp().getReporters().values()) {
            if (rp.isBlacklisted()) blacklisted++;
            if (!"All".equals(sf) && !rp.getReporterStatus().name().equals(sf)) continue;
            String masked = ValidationUtils.maskPhone(rp.getPhoneNumber());
            if (!q.isEmpty()) {
                String hay = (rp.getReporterId() + " " + masked + " " + rp.getPhoneNumber() + " " + rp.getReporterStatus()).toLowerCase();
                boolean ok = true;
                for (String tok : q.split("\\s+")) {
                    if (!tok.isEmpty() && !hay.contains(tok)) {
                        ok = false;
                        break;
                    }
                }
                if (!ok) continue;
            }
            visibleReporters.add(rp);
            model.addRow(new Object[]{
                    rp.getReporterId(),
                    showFull ? rp.getPhoneNumber() : masked,
                    rp.getTrustScore() * 100.0,
                    rp.getReportHistory().size(),
                    rp.getVotedEvents().size(),
                    rp.getReporterStatus().name()
            });
        }
        summaryLabel.setText(visibleReporters.size() + " reporter(s) | Blacklisted: " + blacklisted);
    }

    private void penalizeSelected() {
        int row = table.getSelectedModelRow();
        if (row < 0 || row >= visibleReporters.size()) {
            ctx.showMessage("Select Reporter", "Select a reporter row first.");
            return;
        }
        ReporterProfile rp = visibleReporters.get(row);
        JTextField reasonField = new JTextField("Unverified or false claim");
        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        PanelSupport.addGridRow(form, 0, "Reporter:", new JLabel(rp.getReporterId() + " (" + ValidationUtils.maskPhone(rp.getPhoneNumber()) + ")"));
        PanelSupport.addGridRow(form, 1, "Penalty Reason:", reasonField);

        if (!PanelSupport.showFormDialog(ctx.getFrame(), "Apply Trust Penalty (-0.35)", form)) return;

        ctx.runSync("Penalize Reporter " + rp.getReporterId(), "Reporter Management", () -> {
            String reason = ValidationUtils.sanitizeText(reasonField.getText());
            if (reason.isEmpty()) throw new IllegalArgumentException("Reason is required.");
            ctx.getApp().getVerificationEngine().markReportFalse(rp.getPhoneNumber(), reason);
        });
    }

    private void viewSelected() {
        int row = table.getSelectedModelRow();
        if (row < 0 || row >= visibleReporters.size()) {
            ctx.showMessage("Select Reporter", "Select a reporter row first.");
            return;
        }
        ReporterProfile rp = visibleReporters.get(row);
        StringBuilder sb = new StringBuilder();
        sb.append("Reporter ID    : ").append(rp.getReporterId()).append("\n");
        sb.append("Phone (Masked) : ").append(ValidationUtils.maskPhone(rp.getPhoneNumber())).append("\n");
        sb.append("Trust Score    : ").append(String.format("%.2f", rp.getTrustScore())).append("\n");
        sb.append("Status         : ").append(rp.getReporterStatus()).append("\n\n");
        sb.append("--- REPORT HISTORY ---\n");
        if (rp.getReportHistory().isEmpty()) sb.append("None\n");
        else rp.getReportHistory().forEach(h -> sb.append("  * ").append(h).append("\n"));
        sb.append("\n--- PERSISTED CONSENSUS VOTES ---\n");
        if (rp.getVotedEvents().isEmpty()) sb.append("None\n");
        else rp.getVotedEvents().forEach(v -> sb.append("  * ").append(v).append("\n"));
        PanelSupport.showDetailsDialog(ctx.getFrame(), "Reporter Profile - " + rp.getReporterId(), sb.toString());
    }

    @Override
    public void applyTheme() {
        ThemeManager tm = ThemeManager.getInstance();
        setBackground(tm.bg());
        titleLabel.setForeground(tm.text());
        subtitleLabel.setForeground(tm.mutedText());
        summaryLabel.setForeground(tm.mutedText());
        unmaskToggle.setForeground(tm.text());
        unmaskToggle.setFont(FontManager.body());
        searchField.applyTheme();
        tm.styleInput(statusFilter);
        statusFilter.setPreferredSize(new Dimension(145, 36));
        table.applyTheme();
        tableCard.repaint();
        repaint();
    }
}
