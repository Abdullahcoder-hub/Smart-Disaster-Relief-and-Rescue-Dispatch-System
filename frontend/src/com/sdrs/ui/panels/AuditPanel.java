package com.sdrs.ui.panels;

import com.sdrs.alerts.AlertSource;
import com.sdrs.enums.AlertStatus;
import com.sdrs.enums.MissionStatus;
import com.sdrs.model.Hospital;
import com.sdrs.model.Mission;
import com.sdrs.model.ReliefShelter;
import com.sdrs.model.ReporterProfile;
import com.sdrs.ui.components.ModernButton;
import com.sdrs.ui.components.ModernTable;
import com.sdrs.ui.components.RoundedPanel;
import com.sdrs.ui.components.StatCard;
import com.sdrs.ui.components.StatusBadge;
import com.sdrs.ui.components.VectorIcons;
import com.sdrs.ui.theme.FontManager;
import com.sdrs.ui.theme.ThemeManager;
import com.sdrs.util.TimeUtils;
import com.sdrs.util.ValidationUtils;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

 

 
public class AuditPanel extends JPanel implements RefreshablePanel {
    private final UIContext ctx;
    private final JLabel titleLabel = new JLabel("Audit Reports");
    private final JLabel subtitleLabel = new JLabel("Operational totals, inventory, missions, and audit export.");

    private final StatCard alertsCard;
    private final StatCard missionsCard;
    private final StatCard rescuedCard;
    private final StatCard fuelCard;

    private final ModernTable reportTable = new ModernTable(
            "Section", "Metric / Record", "Value", "Status", "Details");
    private final RoundedPanel reportCard = new RoundedPanel(new BorderLayout(0, 8));
    private final JLabel reportTitle = new JLabel("Formatted SDRS Audit Report");

    public AuditPanel(UIContext ctx) {
        this.ctx = ctx;
        setLayout(new BorderLayout(0, 14));
        setBorder(new EmptyBorder(18, 20, 20, 20));
        setOpaque(false);

        ModernButton exportBtn = new ModernButton("Export Audit Report (.txt)", ModernButton.Variant.PRIMARY);
        exportBtn.addActionListener(e -> exportReport());
        ModernButton refreshBtn = new ModernButton("Regenerate Preview", ModernButton.Variant.OUTLINE);
        refreshBtn.addActionListener(e -> refreshData());
        JPanel header = PanelSupport.createPageHeader(titleLabel, subtitleLabel, refreshBtn, exportBtn);

        ThemeManager tm = ThemeManager.getInstance();
        alertsCard = new StatCard("Total Alerts Audited", VectorIcons.Kind.ALERTS, tm.secondary(), "RECORDED", StatusBadge.Tone.INFO);
        missionsCard = new StatCard("Completed Missions", VectorIcons.Kind.MISSIONS, tm.success(), "DONE", StatusBadge.Tone.SUCCESS);
        rescuedCard = new StatCard("Total Civilians Rescued", VectorIcons.Kind.USER, tm.teal(), "SAVED", StatusBadge.Tone.SUCCESS);
        fuelCard = new StatCard("Central Fuel Consumed", VectorIcons.Kind.FLEET, tm.warning(), "LITERS", StatusBadge.Tone.NEUTRAL);

        JPanel statsRow = new JPanel(new GridLayout(1, 4, 14, 14));
        statsRow.setOpaque(false);
        statsRow.setPreferredSize(new Dimension(0, 114));
        statsRow.add(alertsCard);
        statsRow.add(missionsCard);
        statsRow.add(rescuedCard);
        statsRow.add(fuelCard);

        reportTable.getTable().setAutoResizeMode(javax.swing.JTable.AUTO_RESIZE_OFF);
        reportTable.getTable().setName("audit-report-table");
        int[] widths = {125, 190, 140, 110, 340};
        for (int i = 0; i < widths.length; i++) {
            reportTable.getTable().getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        reportCard.setBorder(new EmptyBorder(14, 16, 14, 16));
        reportTitle.setFont(FontManager.h3());
        reportCard.add(reportTitle, BorderLayout.NORTH);
        reportCard.add(reportTable, BorderLayout.CENTER);

        JPanel topStack = new JPanel(new BorderLayout(0, 14));
        topStack.setOpaque(false);
        topStack.add(header, BorderLayout.NORTH);
        topStack.add(statsRow, BorderLayout.CENTER);
        add(topStack, BorderLayout.NORTH);
        add(reportCard, BorderLayout.CENTER);
        applyTheme();
    }

    @Override
    public void refreshData() {
        var app = ctx.getApp();
        List<AlertSource> alerts = app.getVerificationEngine().getAlertHistory();
        List<Mission> missions = app.getDispatchCenter().getMissionHistory();
        List<ReporterProfile> blacklisted = app.getReporters().values().stream()
                .filter(ReporterProfile::isBlacklisted)
                .sorted(java.util.Comparator.comparing(ReporterProfile::getReporterId))
                .toList();
        var inventory = app.getInventory();

        long verified = app.getVerificationEngine().countByStatus(AlertStatus.VERIFIED);
        long completed = missions.stream().filter(m -> m.getMissionStatus() == MissionStatus.COMPLETED).count();
        int rescued = missions.stream().mapToInt(Mission::getRescuedCount).sum();
        alertsCard.update(String.valueOf(alerts.size()), verified + " verified", "AUDITED", StatusBadge.Tone.INFO);
        missionsCard.update(String.valueOf(completed), "of " + missions.size() + " total", "COMPLETED", StatusBadge.Tone.SUCCESS);
        rescuedCard.update(String.valueOf(rescued), "evacuated & treated", "SAVED", StatusBadge.Tone.SUCCESS);
        fuelCard.update(String.format("%.1f L", inventory.getTotalFuelConsumed()),
                "central reserve used", "LOGGED", StatusBadge.Tone.NEUTRAL);

        var model = reportTable.getModel();
        model.setRowCount(0);
        addRow("Report", "Generated at", TimeUtils.nowFormatted(), "", "");

        addRow("Alert Summary", "Total alerts", String.valueOf(alerts.size()), "", "");
        addRow("Alert Summary", "Verified alerts", String.valueOf(verified), AlertStatus.VERIFIED.name(), "");
        addRow("Alert Summary", "Suspicious alerts",
                String.valueOf(app.getVerificationEngine().countByStatus(AlertStatus.SUSPICIOUS)),
                AlertStatus.SUSPICIOUS.name(), "");
        addRow("Alert Summary", "Rejected alerts",
                String.valueOf(app.getVerificationEngine().countByStatus(AlertStatus.REJECTED)),
                AlertStatus.REJECTED.name(), "");

        addRow("Mission Summary", "Total missions", String.valueOf(missions.size()), "", "");
        addRow("Mission Summary", "Completed missions", String.valueOf(completed), MissionStatus.COMPLETED.name(), "");
        addRow("Mission Summary", "Missions on hold",
                String.valueOf(missions.stream().filter(m -> m.getMissionStatus() == MissionStatus.ON_HOLD).count()),
                MissionStatus.ON_HOLD.name(), "");
        addRow("Mission Summary", "Cancelled missions",
                String.valueOf(missions.stream().filter(m -> m.getMissionStatus() == MissionStatus.CANCELLED).count()),
                MissionStatus.CANCELLED.name(), "");
        addRow("Mission Summary", "Civilians rescued", String.valueOf(rescued), "", "");
        addRow("Mission Summary", "Injured transported",
                String.valueOf(missions.stream().mapToInt(Mission::getTransportedInjuredCount).sum()), "", "");
        addRow("Mission Summary", "Mission fuel used",
                String.format("%.2f L", missions.stream().mapToDouble(Mission::getFuelConsumed).sum()), "", "");
        addRow("Mission Summary", "Central fuel consumed",
                String.format("%.2f L", inventory.getTotalFuelConsumed()), "", "");

        addRow("Inventory", "Fuel", String.format("%.1f / %.1f L",
                        inventory.getCentralFuel(), inventory.getMaxFuelCapacity()), "",
                String.format("%.1f L consumed", inventory.getTotalFuelConsumed()));
        addRow("Inventory", "Food rations", inventory.getFoodRations() + " / " + inventory.getMaxFoodRations(),
                "", inventory.getTotalFoodConsumed() + " consumed");
        addRow("Inventory", "Medical kits", inventory.getMedicalKits() + " / " + inventory.getMaxMedicalKits(),
                "", inventory.getTotalMedicalKitsConsumed() + " consumed");
        addRow("Inventory", "Tents", inventory.getTents() + " / " + inventory.getMaxTents(),
                "", inventory.getTotalTentsConsumed() + " consumed");
        addRow("Inventory", "Rescue equipment",
                inventory.getRescueEquipment() + " / " + inventory.getMaxRescueEquipment(),
                "", inventory.getTotalEquipmentConsumed() + " consumed");
        List<String> warnings = inventory.getLowStockWarnings();
        if (warnings.isEmpty()) {
            addRow("Inventory", "Low-stock warnings", "None", "HEALTHY", "");
        } else {
            for (String warning : warnings) {
                addRow("Inventory", "Low-stock warning", warning, "LOW STOCK", "");
            }
        }

        Set<String> routedFacilities = missionRoutingTokens(missions);
        String hospitals = app.getHospitals().stream()
                .filter(hospital -> routedFacilities.contains(hospital.getHospitalId()))
                .map(this::hospitalLabel).collect(Collectors.joining(", "));
        String shelters = app.getShelters().stream()
                .filter(shelter -> routedFacilities.contains(shelter.getShelterId()))
                .map(this::shelterLabel).collect(Collectors.joining(", "));
        addRow("Facilities Used", "Hospitals", hospitals.isEmpty() ? "None" : hospitals, "", "");
        addRow("Facilities Used", "Relief shelters", shelters.isEmpty() ? "None" : shelters, "", "");

        if (blacklisted.isEmpty()) {
            addRow("Blacklisted Reporters", "Reporters", "None", "", "");
        } else {
            for (ReporterProfile reporter : blacklisted) {
                addRow("Blacklisted Reporters", reporter.getReporterId(),
                        ValidationUtils.maskPhone(reporter.getPhoneNumber()), reporter.getReporterStatus().name(),
                        String.format("Trust %.2f · %d report(s)", reporter.getTrustScore(),
                                reporter.getReportHistory().size()));
            }
        }

        if (missions.isEmpty()) {
            addRow("Mission Details", "Missions", "None recorded", "", "");
        } else {
            for (Mission mission : missions) {
                String zone = mission.getDisasterZone() == null ? "N/A"
                        : mission.getDisasterZone().getZoneName() + " (" + mission.getDisasterZone().getZoneId() + ")";
                String unit = mission.getRescueUnit() == null ? "N/A" : mission.getRescueUnit().getUnitId();
                addRow("Mission Details", mission.getMissionId(), zone, mission.getMissionStatus().name(),
                        String.format("Unit %s · trips %d · rescued %d · injured %d · fuel %.1f L · %s",
                                unit, mission.getTripNumber(), mission.getRescuedCount(),
                                mission.getTransportedInjuredCount(), mission.getFuelConsumed(),
                                mission.getRoutingSummary()));
            }
        }
        reportTable.getTable().scrollRectToVisible(new java.awt.Rectangle(0, 0, 1, 1));
        reportTable.getScrollPane().getHorizontalScrollBar().setValue(0);
    }

    private Set<String> missionRoutingTokens(List<Mission> missions) {
        Set<String> tokens = new HashSet<>();
        for (Mission mission : missions) {
            for (String token : mission.getRoutingSummary().split("[^A-Za-z0-9_-]+")) {
                if (!token.isBlank()) tokens.add(token);
            }
        }
        return tokens;
    }

    private String hospitalLabel(Hospital hospital) {
        return hospital.getName() + " (" + hospital.getHospitalId() + ")";
    }

    private String shelterLabel(ReliefShelter shelter) {
        return shelter.getName() + " (" + shelter.getShelterId() + ")";
    }

    private void addRow(String section, String record, String value, String status, String details) {
        reportTable.getModel().addRow(new Object[]{section, record, value, status, details});
    }

    private void exportReport() {
        final Path[] out = new Path[1];
        ctx.runAsync("Export Audit Report", "Audit Reports",
                () -> out[0] = ctx.getApp().exportAuditReport(),
                () -> ctx.showMessage("Report Exported", "Saved formatted audit report to:\n" + out[0].toAbsolutePath()));
    }

    @Override
    public void applyTheme() {
        ThemeManager tm = ThemeManager.getInstance();
        setBackground(tm.bg());
        titleLabel.setForeground(tm.text());
        subtitleLabel.setForeground(tm.mutedText());
        reportTitle.setForeground(tm.text());
        alertsCard.applyTheme();
        missionsCard.applyTheme();
        rescuedCard.applyTheme();
        fuelCard.applyTheme();
        reportTable.applyTheme();
        reportCard.repaint();
        repaint();
    }
}
