package com.sdrs.ui.panels;

import com.sdrs.SDRSApplication;
import com.sdrs.alerts.AlertSource;
import com.sdrs.alerts.CitizenSOSAlert;
import com.sdrs.enums.AlertStatus;
import com.sdrs.enums.DisasterType;
import com.sdrs.enums.MissionStatus;
import com.sdrs.enums.UnitStatus;
import com.sdrs.enums.ZoneStatus;
import com.sdrs.fleet.RescueUnit;
import com.sdrs.model.DisasterZone;
import com.sdrs.model.Hospital;
import com.sdrs.model.Mission;
import com.sdrs.model.ReliefShelter;
import com.sdrs.ui.components.ChartPanel;
import com.sdrs.ui.components.ModernButton;
import com.sdrs.ui.components.ModernTable;
import com.sdrs.ui.components.RoundedPanel;
import com.sdrs.ui.components.StatCard;
import com.sdrs.ui.components.StatusBadge;
import com.sdrs.ui.components.VectorIcons;
import com.sdrs.ui.theme.FontManager;
import com.sdrs.ui.theme.ThemeManager;
import com.sdrs.ui.theme.UIConstants;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

 


 
public class DashboardPanel extends JPanel implements RefreshablePanel {
    private final UIContext ctx;
    private final JPanel container = new JPanel();
    private final JScrollPane scrollPane;

    
    private final StatCard cardTotalZones;
    private final StatCard cardActiveZones;
    private final StatCard cardRescued;
    private final StatCard cardInjured;
    private final StatCard cardAvailableUnits;
    private final StatCard cardPendingAlerts;
    private final StatCard cardVerifiedAlerts;
    private final StatCard cardActiveMissions;

    
    private final ChartPanel chartDisasters;
    private final ChartPanel chartAlerts;
    private final ChartPanel chartCasualties;
    private final ChartPanel chartFleet;
    private final ChartPanel chartHospitals;
    private final ChartPanel chartShelters;

    
    private final ModernTable criticalAlertsTable;
    private final ModernTable activityTable;
    private final RoundedPanel criticalCard = new RoundedPanel(new BorderLayout(0, 10));
    private final RoundedPanel activityCard = new RoundedPanel(new BorderLayout(0, 10));
    private final JLabel criticalTitle = new JLabel("Critical Disaster Alerts & High-Risk Zones");
    private final JLabel activityTitle = new JLabel("Recent System Activity");
    private final JLabel heroTitle = new JLabel("Emergency Operations Overview");
    private final JLabel heroSub = new JLabel("Real-time disaster telemetry, fleet readiness, and medical capacity");

    public DashboardPanel(UIContext ctx) {
        this.ctx = ctx;
        setLayout(new BorderLayout());
        setOpaque(false);

        container.setLayout(new BoxLayout(container, BoxLayout.Y_AXIS));
        container.setOpaque(false);
        container.setBorder(new EmptyBorder(18, 20, 22, 20));

        
        JPanel topStrip = new JPanel(new BorderLayout(12, 0));
        topStrip.setOpaque(false);
        topStrip.setAlignmentX(LEFT_ALIGNMENT);
        JPanel heroText = new JPanel();
        heroText.setOpaque(false);
        heroText.setLayout(new BoxLayout(heroText, BoxLayout.Y_AXIS));
        heroTitle.setFont(FontManager.h1());
        heroSub.setFont(FontManager.body());
        heroText.add(heroTitle);
        heroText.add(Box.createVerticalStrut(3));
        heroText.add(heroSub);

        JPanel quickActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        quickActions.setOpaque(false);
        ModernButton dispatchTopBtn = new ModernButton("Dispatch Highest Priority", ModernButton.Variant.PRIMARY,
                VectorIcons.of(VectorIcons.Kind.DISPATCH, 15, Color.WHITE));
        dispatchTopBtn.addActionListener(e -> dispatchHighestPriority());

        ModernButton dispatchCitizenBtn = new ModernButton("Dispatch Reported Incident", ModernButton.Variant.SUCCESS);
        dispatchCitizenBtn.addActionListener(e -> dispatchCitizenReport());

        quickActions.add(dispatchCitizenBtn);
        quickActions.add(dispatchTopBtn);
        topStrip.add(heroText, BorderLayout.WEST);
        topStrip.add(quickActions, BorderLayout.EAST);
        topStrip.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));

        
        ThemeManager tm = ThemeManager.getInstance();
        cardTotalZones = new StatCard("Total Disaster Zones", VectorIcons.Kind.ZONES, tm.secondary(), "TRACKED", StatusBadge.Tone.INFO);
        cardActiveZones = new StatCard("Active Disaster Zones", VectorIcons.Kind.WARNING, tm.danger(), "ACTIVE", StatusBadge.Tone.DANGER);
        cardRescued = new StatCard("Total Rescued Civilians", VectorIcons.Kind.CHECK, tm.success(), "SAVED", StatusBadge.Tone.SUCCESS);
        cardInjured = new StatCard("Active Injured Civilians", VectorIcons.Kind.HOSPITALS, tm.warning(), "TRIAGE", StatusBadge.Tone.WARNING);
        cardAvailableUnits = new StatCard("Available Rescue Units", VectorIcons.Kind.FLEET, tm.teal(), "READY", StatusBadge.Tone.SUCCESS);
        cardPendingAlerts = new StatCard("Pending Alerts", VectorIcons.Kind.ALERTS, tm.warning(), "REVIEW", StatusBadge.Tone.WARNING);
        cardVerifiedAlerts = new StatCard("Verified Alerts", VectorIcons.Kind.VERIFICATION, tm.success(), "VERIFIED", StatusBadge.Tone.SUCCESS);
        cardActiveMissions = new StatCard("Active Missions", VectorIcons.Kind.MISSIONS, tm.purple(), "OPS", StatusBadge.Tone.INFO);

        cardTotalZones.setOnClick(() -> ctx.navigateTo("zones"));
        cardActiveZones.setOnClick(() -> ctx.navigateTo("zones"));
        cardRescued.setOnClick(() -> ctx.navigateTo("missions"));
        cardInjured.setOnClick(() -> ctx.navigateTo("hospitals"));
        cardAvailableUnits.setOnClick(() -> ctx.navigateTo("fleet"));
        cardPendingAlerts.setOnClick(() -> ctx.navigateTo("alerts"));
        cardVerifiedAlerts.setOnClick(() -> ctx.navigateTo("verification"));
        cardActiveMissions.setOnClick(() -> ctx.navigateTo("missions"));

        JPanel kpiGrid = new JPanel(new GridLayout(2, 4, 14, 14));
        kpiGrid.setOpaque(false);
        kpiGrid.setAlignmentX(LEFT_ALIGNMENT);
        kpiGrid.setPreferredSize(new Dimension(900, 268));
        kpiGrid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 276));
        kpiGrid.add(cardTotalZones);
        kpiGrid.add(cardActiveZones);
        kpiGrid.add(cardRescued);
        kpiGrid.add(cardInjured);
        kpiGrid.add(cardAvailableUnits);
        kpiGrid.add(cardPendingAlerts);
        kpiGrid.add(cardVerifiedAlerts);
        kpiGrid.add(cardActiveMissions);

        
        chartDisasters = new ChartPanel("Disaster Types Distribution", "Active & historical zones by hazard", ChartPanel.ChartType.DONUT);
        chartAlerts = new ChartPanel("Alert Verification Distribution", "Verification pipeline status breakdown", ChartPanel.ChartType.DONUT);
        chartCasualties = new ChartPanel("Rescue & Casualty Statistics", "Live zone casualties vs completed rescues", ChartPanel.ChartType.BAR);
        chartFleet = new ChartPanel("Rescue Fleet Availability", "Unit operational readiness across fleet", ChartPanel.ChartType.DONUT);
        chartHospitals = new ChartPanel("Hospital Occupancy", "Occupied beds vs total bed capacity", ChartPanel.ChartType.HORIZONTAL_PROGRESS);
        chartShelters = new ChartPanel("Shelter Occupancy", "Occupied evacuee space vs capacity", ChartPanel.ChartType.HORIZONTAL_PROGRESS);

        JPanel chartsGrid = new JPanel(new GridLayout(2, 3, 14, 14));
        chartsGrid.setOpaque(false);
        chartsGrid.setAlignmentX(LEFT_ALIGNMENT);
        chartsGrid.setPreferredSize(new Dimension(900, 480));
        chartsGrid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 500));
        chartsGrid.add(chartDisasters);
        chartsGrid.add(chartAlerts);
        chartsGrid.add(chartCasualties);
        chartsGrid.add(chartFleet);
        chartsGrid.add(chartHospitals);
        chartsGrid.add(chartShelters);

        
        criticalAlertsTable = new ModernTable("Zone Name", "Disaster Type", "Severity", "Verification Status");
        criticalAlertsTable.setStatusBadgeColumn(3);
        criticalCard.setBorder(new EmptyBorder(14, 16, 14, 16));
        criticalTitle.setFont(FontManager.h3());
        criticalCard.add(criticalTitle, BorderLayout.NORTH);
        criticalCard.add(criticalAlertsTable, BorderLayout.CENTER);

        activityTable = new ModernTable("Activity", "Module", "Timestamp", "Status");
        activityTable.setStatusBadgeColumn(3);
        activityCard.setBorder(new EmptyBorder(14, 16, 14, 16));
        activityTitle.setFont(FontManager.h3());
        activityCard.add(activityTitle, BorderLayout.NORTH);
        activityCard.add(activityTable, BorderLayout.CENTER);

        JPanel bottomGrid = new JPanel(new GridLayout(1, 2, 14, 14));
        bottomGrid.setOpaque(false);
        bottomGrid.setAlignmentX(LEFT_ALIGNMENT);
        bottomGrid.setPreferredSize(new Dimension(900, 270));
        bottomGrid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 320));
        bottomGrid.add(criticalCard);
        bottomGrid.add(activityCard);

        container.add(topStrip);
        container.add(Box.createVerticalStrut(14));
        container.add(kpiGrid);
        container.add(Box.createVerticalStrut(16));
        container.add(chartsGrid);
        container.add(Box.createVerticalStrut(16));
        container.add(bottomGrid);

        scrollPane = new JScrollPane(container,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.setBorder(null);
        add(scrollPane, BorderLayout.CENTER);
        applyTheme();
    }

    @Override
    public void refreshData() {
        SDRSApplication app = ctx.getApp();
        List<DisasterZone> zones = app.getZones();
        List<RescueUnit> fleet = app.getFleet();
        List<Mission> missions = app.getDispatchCenter().getMissionHistory();
        List<AlertSource> alerts = app.getVerificationEngine().getAlertHistory();
        List<Hospital> hospitals = app.getHospitals();
        List<ReliefShelter> shelters = app.getShelters();

        int totalZones = zones.size();
        long activeZones = zones.stream().filter(z -> z.getZoneStatus() != ZoneStatus.RESOLVED).count();
        long needsRescue = zones.stream().filter(DisasterZone::needsRescue).count();
        int totalRescued = missions.stream().mapToInt(Mission::getRescuedCount).sum();
        int totalTransported = missions.stream().mapToInt(Mission::getTransportedInjuredCount).sum();
        int activeInjured = zones.stream().mapToInt(DisasterZone::getInjuredCount).sum();
        int activeTrapped = zones.stream().mapToInt(DisasterZone::getTrappedCount).sum();
        int activeCritical = zones.stream().mapToInt(DisasterZone::getCriticalInjuryCount).sum();

        long availUnits = fleet.stream()
                .filter(u -> u.getStatus() == UnitStatus.IDLE && !u.isMaintenanceStatus())
                .count();
        long maintUnits = fleet.stream().filter(RescueUnit::isMaintenanceStatus).count();

        long pendingAlerts = alerts.stream()
                .filter(a -> a.getAlertStatus() == AlertStatus.UNVERIFIED
                        || a.getAlertStatus() == AlertStatus.PROBABLE
                        || a.getAlertStatus() == AlertStatus.SUSPICIOUS)
                .count() + app.getSmsBuffer().getPendingCount();
        long verifiedAlerts = app.getVerificationEngine().countByStatus(AlertStatus.VERIFIED);

        long activeMissions = missions.stream()
                .filter(m -> m.getMissionStatus() != MissionStatus.COMPLETED
                        && m.getMissionStatus() != MissionStatus.CANCELLED)
                .count();
        long completedMissions = missions.stream()
                .filter(m -> m.getMissionStatus() == MissionStatus.COMPLETED)
                .count();

        cardTotalZones.update(String.valueOf(totalZones),
                (totalZones - activeZones) + " resolved", "MONITORED", StatusBadge.Tone.INFO);
        cardActiveZones.update(String.valueOf(activeZones),
                needsRescue + " awaiting rescue",
                activeZones > 0 ? "ACTIVE" : "CLEAR",
                activeZones > 0 ? StatusBadge.Tone.DANGER : StatusBadge.Tone.SUCCESS);
        cardRescued.update(String.valueOf(totalRescued),
                totalTransported + " injured routed", "SAVED", StatusBadge.Tone.SUCCESS);
        cardInjured.update(String.valueOf(activeInjured),
                activeCritical + " critical remaining",
                activeCritical > 0 ? "CRITICAL" : (activeInjured > 0 ? "ACTIVE" : "CLEAR"),
                activeCritical > 0 ? StatusBadge.Tone.DANGER : (activeInjured > 0 ? StatusBadge.Tone.WARNING : StatusBadge.Tone.SUCCESS));
        cardAvailableUnits.update(availUnits + " / " + fleet.size(),
                maintUnits + " in maintenance",
                availUnits > 0 ? "READY" : "BUSY",
                availUnits > 0 ? StatusBadge.Tone.SUCCESS : StatusBadge.Tone.WARNING);
        cardPendingAlerts.update(String.valueOf(pendingAlerts),
                app.getSmsBuffer().getPendingCount() + " offline SMS queued",
                pendingAlerts > 0 ? "PENDING" : "CLEAR",
                pendingAlerts > 0 ? StatusBadge.Tone.WARNING : StatusBadge.Tone.SUCCESS);
        cardVerifiedAlerts.update(String.valueOf(verifiedAlerts),
                "of " + alerts.size() + " total alerts", "VERIFIED", StatusBadge.Tone.SUCCESS);
        cardActiveMissions.update(String.valueOf(activeMissions),
                completedMissions + " completed total",
                activeMissions > 0 ? "IN PROGRESS" : "STANDBY",
                activeMissions > 0 ? StatusBadge.Tone.INFO : StatusBadge.Tone.NEUTRAL);

        
        ThemeManager tm = ThemeManager.getInstance();
        Map<DisasterType, Long> byDisaster = zones.stream()
                .collect(Collectors.groupingBy(DisasterZone::getDisasterType, () -> new EnumMap<>(DisasterType.class), Collectors.counting()));
        Color[] palette = {tm.secondary(), tm.danger(), tm.warning(), tm.teal(), tm.purple(), tm.success()};
        List<ChartPanel.SeriesItem> disasterSeries = new ArrayList<>();
        int idx = 0;
        for (DisasterType dt : DisasterType.values()) {
            long c = byDisaster.getOrDefault(dt, 0L);
            if (c > 0) {
                disasterSeries.add(new ChartPanel.SeriesItem(dt.name(), c, palette[idx % palette.length]));
            }
            idx++;
        }
        chartDisasters.setData(disasterSeries);

        
        List<ChartPanel.SeriesItem> alertSeries = new ArrayList<>();
        addIfPositive(alertSeries, "VERIFIED", app.getVerificationEngine().countByStatus(AlertStatus.VERIFIED), tm.success());
        addIfPositive(alertSeries, "PROBABLE", app.getVerificationEngine().countByStatus(AlertStatus.PROBABLE), tm.secondary());
        addIfPositive(alertSeries, "SUSPICIOUS", app.getVerificationEngine().countByStatus(AlertStatus.SUSPICIOUS), tm.warning());
        addIfPositive(alertSeries, "REJECTED", app.getVerificationEngine().countByStatus(AlertStatus.REJECTED), tm.danger());
        addIfPositive(alertSeries, "UNVERIFIED", app.getVerificationEngine().countByStatus(AlertStatus.UNVERIFIED), tm.mutedText());
        chartAlerts.setData(alertSeries);

        
        chartCasualties.setData(List.of(
                new ChartPanel.SeriesItem("Trapped", activeTrapped, tm.danger()),
                new ChartPanel.SeriesItem("Injured", activeInjured, tm.warning()),
                new ChartPanel.SeriesItem("Critical", activeCritical, UIConstants.PURPLE),
                new ChartPanel.SeriesItem("Rescued", totalRescued, tm.success()),
                new ChartPanel.SeriesItem("Hosp.", totalTransported, tm.secondary())
        ));

        
        long busyUnits = fleet.stream()
                .filter(u -> !u.isMaintenanceStatus() && u.getStatus() != UnitStatus.IDLE)
                .count();
        List<ChartPanel.SeriesItem> fleetSeries = new ArrayList<>();
        addIfPositive(fleetSeries, "IDLE / READY", availUnits, tm.success());
        addIfPositive(fleetSeries, "DEPLOYED", busyUnits, tm.secondary());
        addIfPositive(fleetSeries, "MAINTENANCE", maintUnits, tm.warning());
        chartFleet.setData(fleetSeries);

        
        List<ChartPanel.SeriesItem> hospSeries = new ArrayList<>();
        for (Hospital h : hospitals) {
            int total = h.getTotalCapacity();
            int used = total - h.getTotalAvailableCapacity();
            hospSeries.add(new ChartPanel.SeriesItem(h.getName(), used, Math.max(1, total), tm.secondary()));
        }
        chartHospitals.setData(hospSeries);

        
        List<ChartPanel.SeriesItem> shelterSeries = new ArrayList<>();
        for (ReliefShelter s : shelters) {
            shelterSeries.add(new ChartPanel.SeriesItem(
                    s.getName(), s.getOccupiedCapacity(), Math.max(1, s.getTotalCapacity()), tm.teal()));
        }
        chartShelters.setData(shelterSeries);

        
        var critModel = criticalAlertsTable.getModel();
        critModel.setRowCount(0);
        Map<String, DisasterZone> zoneMap = zones.stream()
                .collect(Collectors.toMap(DisasterZone::getZoneId, z -> z, (a, b) -> a));

        List<AlertSource> recentAlerts = new ArrayList<>(alerts);
        recentAlerts.sort(Comparator.comparing(AlertSource::getTimestamp, Comparator.nullsLast(Comparator.reverseOrder())));
        for (AlertSource a : recentAlerts) {
            DisasterZone z = zoneMap.get(a.getZoneId());
            double sev = z != null ? z.calculateSeverityScore() : Math.min(100.0, (a.getTrappedCount() + a.getInjuredCount() * 2.0));
            boolean isCritical = sev >= 45.0
                    || a.getAlertStatus() == AlertStatus.SUSPICIOUS
                    || a.getAlertStatus() == AlertStatus.PROBABLE
                    || a.getAlertStatus() == AlertStatus.UNVERIFIED
                    || (z != null && z.needsRescue());
            if (!isCritical) continue;
            String zoneName = z != null ? z.getZoneName() : a.getZoneId();
            critModel.addRow(new Object[]{
                    zoneName,
                    a.getDisasterType().name(),
                    String.format("%.1f / 100", sev),
                    a.getAlertStatus().name()
            });
            if (critModel.getRowCount() >= 15) break;
        }
        if (critModel.getRowCount() == 0) {
            for (DisasterZone z : zones) {
                if (z.needsRescue()) {
                    critModel.addRow(new Object[]{
                            z.getZoneName(),
                            z.getDisasterType().name(),
                            String.format("%.1f / 100", z.calculateSeverityScore()),
                            z.getZoneStatus().name()
                    });
                }
            }
        }

        
        var actModel = activityTable.getModel();
        actModel.setRowCount(0);
        List<UIContext.ActivityEntry> entries = ctx.getActivities();
        for (int i = entries.size() - 1; i >= 0 && actModel.getRowCount() < 25; i--) {
            UIContext.ActivityEntry e = entries.get(i);
            actModel.addRow(new Object[]{e.activity(), e.module(), e.timestamp(), e.status()});
        }
    }

    private void addIfPositive(List<ChartPanel.SeriesItem> list, String label, long value, Color color) {
        if (value > 0) {
            list.add(new ChartPanel.SeriesItem(label, value, color));
        }
    }

    private void dispatchHighestPriority() {
        ctx.runAsync("Dispatch highest priority zone", "Dispatch", () -> {
            Mission m = ctx.getApp().getDispatchCenter().dispatchHighestPriorityZone();
            ctx.getApp().saveData();
            javax.swing.SwingUtilities.invokeLater(() ->
                    ctx.showMessage("Dispatch Completed", "Dispatched: " + m.toReportEntry()));
        }, ctx::refreshAll);
    }

    private void dispatchCitizenReport() {
        SDRSApplication app = ctx.getApp();
        List<DisasterZone> reportZones = app.getZones().stream()
                .filter(DisasterZone::needsRescue)
                .filter(zone -> app.getVerificationEngine().getAlertHistory().stream()
                        .anyMatch(alert -> alert instanceof CitizenSOSAlert
                                && alert.getAlertStatus() != AlertStatus.REJECTED
                                && alert.getZoneId().equals(zone.getZoneId())))
                .toList();
        if (reportZones.isEmpty()) {
            ctx.showMessage("Citizen Dispatch", "There are no active citizen-reported incidents awaiting rescue.");
            return;
        }
        String[] labels = reportZones.stream()
                .map(z -> z.getZoneId() + " - " + z.getZoneName()
                        + " (trapped " + z.getTrappedCount() + ", injured " + z.getInjuredCount() + ")")
                .toArray(String[]::new);
        JComboBox<String> combo = new JComboBox<>(labels);
        ThemeManager.getInstance().styleInput(combo);
        int res = JOptionPane.showConfirmDialog(ctx.getFrame(), combo,
                "Select Citizen-Reported Incident", JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (res != JOptionPane.OK_OPTION) return;
        DisasterZone chosen = reportZones.get(combo.getSelectedIndex());
        List<RescueUnit> eligibleUnits = app.getDispatchCenter().findEligibleUnitsForRescue(chosen);
        if (eligibleUnits.isEmpty()) {
            ctx.runAsync("Hold citizen report " + chosen.getZoneId(), "Dispatch", () -> {
                Mission mission = app.getDispatchCenter().dispatchZone(chosen);
                app.saveData();
                javax.swing.SwingUtilities.invokeLater(() ->
                        ctx.showMessage("Dispatch On Hold",
                                "No eligible rescue team is available right now. The mission will be retried automatically.\n"
                                        + mission.toReportEntry()));
            }, ctx::refreshAll);
            return;
        }
        String[] unitLabels = eligibleUnits.stream()
                .map(unit -> unit.getUnitId() + " (" + unit.getClass().getSimpleName().replace("Unit", "")
                        + " | Capacity " + unit.getCapacity() + " | Fuel "
                        + String.format("%.0fL", unit.getFuelLevel()) + ")")
                .toArray(String[]::new);
        JComboBox<String> unitCombo = new JComboBox<>(unitLabels);
        ThemeManager.getInstance().styleInput(unitCombo);
        int unitChoice = JOptionPane.showConfirmDialog(ctx.getFrame(), unitCombo,
                "Choose Rescue Team for " + chosen.getZoneName(),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (unitChoice != JOptionPane.OK_OPTION) return;
        RescueUnit chosenUnit = eligibleUnits.get(unitCombo.getSelectedIndex());
        ctx.runAsync("Dispatch citizen report " + chosen.getZoneId(), "Dispatch", () -> {
            Mission m = app.getDispatchCenter().dispatchSpecificUnit(chosen, chosenUnit);
            app.saveData();
            javax.swing.SwingUtilities.invokeLater(() ->
                    ctx.showMessage("Rescue Dispatched",
                            chosenUnit.getUnitId() + " dispatched to " + chosen.getZoneName() + ".\n" + m.toReportEntry()));
        }, ctx::refreshAll);
    }

    @Override
    public void applyTheme() {
        ThemeManager tm = ThemeManager.getInstance();
        setBackground(tm.bg());
        container.setBackground(tm.bg());
        scrollPane.getViewport().setBackground(tm.bg());
        scrollPane.setBackground(tm.bg());
        tm.styleScrollBar(scrollPane.getVerticalScrollBar());

        heroTitle.setForeground(tm.text());
        heroSub.setForeground(tm.mutedText());
        criticalTitle.setForeground(tm.text());
        activityTitle.setForeground(tm.text());

        cardTotalZones.applyTheme();
        cardActiveZones.applyTheme();
        cardRescued.applyTheme();
        cardInjured.applyTheme();
        cardAvailableUnits.applyTheme();
        cardPendingAlerts.applyTheme();
        cardVerifiedAlerts.applyTheme();
        cardActiveMissions.applyTheme();

        chartDisasters.applyTheme();
        chartAlerts.applyTheme();
        chartCasualties.applyTheme();
        chartFleet.applyTheme();
        chartHospitals.applyTheme();
        chartShelters.applyTheme();

        criticalAlertsTable.applyTheme();
        activityTable.applyTheme();
        criticalCard.repaint();
        activityCard.repaint();
        repaint();
    }
}
