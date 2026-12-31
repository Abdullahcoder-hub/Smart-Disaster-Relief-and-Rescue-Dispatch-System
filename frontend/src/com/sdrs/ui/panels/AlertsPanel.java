package com.sdrs.ui.panels;

import com.sdrs.alerts.AlertSource;
import com.sdrs.alerts.CitizenSOSAlert;
import com.sdrs.alerts.OfficerAlert;
import com.sdrs.alerts.OfflineSMSAlert;
import com.sdrs.alerts.TelemetryAlert;
import com.sdrs.enums.AlertStatus;
import com.sdrs.enums.AlertType;
import com.sdrs.enums.DisasterType;
import com.sdrs.model.DisasterZone;
import com.sdrs.ui.components.ModernButton;
import com.sdrs.ui.components.ModernTable;
import com.sdrs.ui.components.RoundedPanel;
import com.sdrs.ui.components.SearchField;
import com.sdrs.ui.components.VectorIcons;
import com.sdrs.ui.theme.FontManager;
import com.sdrs.ui.theme.ThemeManager;
import com.sdrs.util.IdGenerator;
import com.sdrs.util.ValidationUtils;

import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagLayout;
import java.util.ArrayList;
import java.util.List;

 


 
public class AlertsPanel extends JPanel implements RefreshablePanel {
    private final UIContext ctx;
    private final JLabel titleLabel = new JLabel("Alert Management");
    private final JLabel subtitleLabel = new JLabel("Multi-source emergency alerts across citizen SOS, SMS, officers, and sensors");
    private final JLabel summaryLabel = new JLabel();

    private final SearchField searchField;
    private final JComboBox<String> sourceFilter = new JComboBox<>();
    private final JComboBox<String> statusFilter = new JComboBox<>();
    private final ModernTable table;
    private final RoundedPanel tableCard = new RoundedPanel(new BorderLayout(0, 10));
    private final List<AlertSource> visibleAlerts = new ArrayList<>();

    public AlertsPanel(UIContext ctx) {
        this.ctx = ctx;
        setLayout(new BorderLayout(0, 14));
        setBorder(new EmptyBorder(18, 20, 20, 20));
        setOpaque(false);

        sourceFilter.addItem("All Sources");
        for (AlertType t : AlertType.values()) sourceFilter.addItem(t.name());
        statusFilter.addItem("All Statuses");
        for (AlertStatus s : AlertStatus.values()) statusFilter.addItem(s.name());

        ModernButton officerBtn = new ModernButton("Officer Alert", ModernButton.Variant.PRIMARY,
                VectorIcons.of(VectorIcons.Kind.PLUS, 14, Color.WHITE));
        officerBtn.addActionListener(e -> submitOfficerDialog());

        ModernButton telemetryBtn = new ModernButton("Telemetry Alert", ModernButton.Variant.SECONDARY);
        telemetryBtn.addActionListener(e -> submitTelemetryDialog());

        ModernButton inspectBtn = new ModernButton("Inspect Alert", ModernButton.Variant.OUTLINE);
        inspectBtn.addActionListener(e -> inspectSelected());

        ModernButton verifyCitizenBtn = new ModernButton("Verify Citizen Report", ModernButton.Variant.SUCCESS);
        verifyCitizenBtn.setName("verify-citizen-report");
        verifyCitizenBtn.addActionListener(e -> verifyCitizenSelected());

        JPanel header = PanelSupport.createPageHeader(titleLabel, subtitleLabel,
                officerBtn, telemetryBtn, inspectBtn, verifyCitizenBtn);

        JPanel filterBar = new JPanel(new BorderLayout(10, 0));
        filterBar.setOpaque(false);
        JPanel filtersLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        filtersLeft.setOpaque(false);
        searchField = new SearchField("Search alerts by ID, zone, reporter...", q -> populateTable());
        sourceFilter.addActionListener(e -> populateTable());
        statusFilter.addActionListener(e -> populateTable());
        filtersLeft.add(searchField);
        filtersLeft.add(sourceFilter);
        filtersLeft.add(statusFilter);
        summaryLabel.setFont(FontManager.label());
        filterBar.add(filtersLeft, BorderLayout.WEST);
        filterBar.add(summaryLabel, BorderLayout.EAST);

        table = new ModernTable("Alert ID", "Source", "Zone", "Disaster", "Trapped", "Injured", "Reporter", "Timestamp", "Status");
        table.setStatusBadgeColumn(8);
        table.getTable().addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2) inspectSelected();
            }
        });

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
        List<AlertSource> all = ctx.getApp().getVerificationEngine().getAlertHistory();
        String q = (searchField.getText() + " " + ctx.getGlobalSearch()).trim().toLowerCase();
        String src = (String) sourceFilter.getSelectedItem();
        String st = (String) statusFilter.getSelectedItem();

        visibleAlerts.clear();
        var model = table.getModel();
        model.setRowCount(0);

        for (int i = all.size() - 1; i >= 0; i--) {
            AlertSource a = all.get(i);
            if (!"All Sources".equals(src) && !a.getSourceType().name().equals(src)) continue;
            if (!"All Statuses".equals(st) && !a.getAlertStatus().name().equals(st)) continue;
            if (!q.isEmpty()) {
                String hay = (a.getAlertId() + " " + a.getZoneId() + " " + a.getDisasterType() + " "
                        + a.getReporterIdentifier() + " " + a.getVerificationNote()).toLowerCase();
                boolean ok = true;
                for (String tok : q.split("\\s+")) {
                    if (!tok.isEmpty() && !hay.contains(tok)) {
                        ok = false;
                        break;
                    }
                }
                if (!ok) continue;
            }
            visibleAlerts.add(a);
            model.addRow(new Object[]{
                    a.getAlertId(),
                    a.getSourceType().name(),
                    a.getZoneId(),
                    a.getDisasterType().name(),
                    a.getTrappedCount(),
                    a.getInjuredCount(),
                    ValidationUtils.maskPhone(a.getReporterIdentifier()),
                    a.getTimestamp(),
                    a.getAlertStatus().name()
            });
        }
        summaryLabel.setText(visibleAlerts.size() + " alert(s) shown (total " + all.size() + ")");
    }

    private void inspectSelected() {
        AlertSource a = selectedAlert();
        if (a == null) return;
        StringBuilder sb = new StringBuilder();
        sb.append("Alert ID          : ").append(a.getAlertId()).append("\n");
        sb.append("Source Type       : ").append(a.getSourceType()).append("\n");
        sb.append("Zone ID           : ").append(a.getZoneId()).append("\n");
        sb.append("Disaster Type     : ").append(a.getDisasterType()).append("\n");
        sb.append("Timestamp         : ").append(a.getTimestamp()).append("\n");
        sb.append("Reported Trapped  : ").append(a.getTrappedCount()).append("\n");
        sb.append("Reported Injured  : ").append(a.getInjuredCount()).append("\n");
        sb.append("Reporter ID       : ").append(ValidationUtils.maskPhone(a.getReporterIdentifier())).append("\n");
        sb.append("Verification Stat : ").append(a.getAlertStatus()).append("\n");
        sb.append("Verification Note : ").append(a.getVerificationNote()).append("\n\n");

        if (a instanceof CitizenSOSAlert c) {
            sb.append("--- CITIZEN MESSAGE ---\n").append(c.getMessage().isEmpty() ? "(No message recorded)" : c.getMessage()).append("\n");
        } else if (a instanceof OfflineSMSAlert s) {
            sb.append("--- RAW SMS PACKET ---\n").append(s.getRawPacket().isEmpty() ? "(No raw packet)" : s.getRawPacket()).append("\n");
        } else if (a instanceof OfficerAlert o) {
            sb.append("--- OFFICER AUTHORIZATION ---\n");
            sb.append("Officer ID        : ").append(o.getOfficerId()).append("\n");
            sb.append("Authorized        : ").append(o.isAuthorized()).append("\n");
        } else if (a instanceof TelemetryAlert t) {
            sb.append("--- TELEMETRY READINGS ---\n");
            sb.append("Sensor ID         : ").append(t.getSensorId()).append("\n");
            sb.append("Water Level       : ").append(String.format("%.2f m", t.getWaterLevelMeters())).append("\n");
            sb.append("Seismic Magnitude : ").append(String.format("%.2f", t.getSeismicMagnitude())).append("\n");
            sb.append("Wind Speed        : ").append(String.format("%.1f km/h", t.getWindSpeedKmh())).append("\n");
        }
        PanelSupport.showDetailsDialog(ctx.getFrame(), "Alert Inspection - " + a.getAlertId(), sb.toString());
    }

    private AlertSource selectedAlert() {
        int row = table.getSelectedModelRow();
        if (row < 0 || row >= visibleAlerts.size()) {
            ctx.showMessage("Select Alert", "Select an alert from the table first.");
            return null;
        }
        return visibleAlerts.get(row);
    }

    private void verifyCitizenSelected() {
        AlertSource alert = selectedAlert();
        if (alert == null) return;
        if (!(alert instanceof CitizenSOSAlert) && !(alert instanceof OfflineSMSAlert)) {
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

        ctx.runSync("Verify Citizen Report " + alert.getAlertId(), "Alerts", () -> {
            ctx.getApp().getVerificationEngine().verifyCitizenReportByAdmin(alert);
            ctx.notifyIncidentReport(alert);
            ctx.getApp().saveData();
        });
    }

    private void submitOfficerDialog() {
        List<DisasterZone> zones = ctx.getApp().getZones();
        if (zones.isEmpty()) {
            ctx.showMessage("No Zones", "Create a disaster zone first.");
            return;
        }
        JComboBox<String> zoneBox = new JComboBox<>(zones.stream()
                .map(z -> z.getZoneId() + " - " + z.getZoneName()).toArray(String[]::new));
        JComboBox<DisasterType> typeBox = new JComboBox<>(DisasterType.values());
        JSpinner trappedSpin = new JSpinner(new SpinnerNumberModel(10, 0, 10000, 1));
        JSpinner injuredSpin = new JSpinner(new SpinnerNumberModel(2, 0, 10000, 1));
        JTextField officerField = new JTextField("OFF-101");
        JTextField tokenField = new JTextField("AUTH-99881");

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        PanelSupport.addGridRow(form, 0, "Zone:", zoneBox);
        PanelSupport.addGridRow(form, 1, "Disaster Type:", typeBox);
        PanelSupport.addGridRow(form, 2, "Trapped:", trappedSpin);
        PanelSupport.addGridRow(form, 3, "Injured:", injuredSpin);
        PanelSupport.addGridRow(form, 4, "Officer ID (OFF-...):", officerField);
        PanelSupport.addGridRow(form, 5, "Auth Token (AUTH-...):", tokenField);

        if (!PanelSupport.showFormDialog(ctx.getFrame(), "Submit Officer Alert", form)) return;

        DisasterZone z = zones.get(zoneBox.getSelectedIndex());
        ctx.runSync("Submit Officer Alert", "Alerts", () -> {
            OfficerAlert alert = new OfficerAlert(
                    IdGenerator.nextAlertId(), z.getZoneId(),
                    (DisasterType) typeBox.getSelectedItem(),
                    (Integer) trappedSpin.getValue(), (Integer) injuredSpin.getValue(),
                    ValidationUtils.sanitizeText(officerField.getText()),
                    ValidationUtils.sanitizeText(tokenField.getText()));
            AlertStatus status = ctx.getApp().getVerificationEngine().verifyAlert(alert);
            ctx.getApp().getDispatchCenter().refreshPriorityQueue();
            ctx.notifyIncidentReport(alert);
            ctx.showMessage("Officer Alert Processed", "Status: " + status + "\n" + alert.toReportEntry());
        });
    }

    private void submitTelemetryDialog() {
        List<DisasterZone> zones = ctx.getApp().getZones();
        if (zones.isEmpty()) {
            ctx.showMessage("No Zones", "Create a disaster zone first.");
            return;
        }
        JComboBox<String> zoneBox = new JComboBox<>(zones.stream()
                .map(z -> z.getZoneId() + " - " + z.getZoneName()).toArray(String[]::new));
        JComboBox<DisasterType> typeBox = new JComboBox<>(DisasterType.values());
        JSpinner trappedSpin = new JSpinner(new SpinnerNumberModel(0, 0, 10000, 1));
        JSpinner injuredSpin = new JSpinner(new SpinnerNumberModel(0, 0, 10000, 1));
        JTextField sensorField = new JTextField("SENS-01");
        JSpinner waterSpin = new JSpinner(new SpinnerNumberModel(0.0, 0.0, 50.0, 0.2));
        JSpinner seismicSpin = new JSpinner(new SpinnerNumberModel(0.0, 0.0, 12.0, 0.2));
        JSpinner windSpin = new JSpinner(new SpinnerNumberModel(0.0, 0.0, 400.0, 5.0));

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        PanelSupport.addGridRow(form, 0, "Zone:", zoneBox);
        PanelSupport.addGridRow(form, 1, "Disaster Type:", typeBox);
        PanelSupport.addGridRow(form, 2, "Trapped:", trappedSpin);
        PanelSupport.addGridRow(form, 3, "Injured:", injuredSpin);
        PanelSupport.addGridRow(form, 4, "Sensor ID:", sensorField);
        PanelSupport.addGridRow(form, 5, "Water Level (m):", waterSpin);
        PanelSupport.addGridRow(form, 6, "Seismic Magnitude:", seismicSpin);
        PanelSupport.addGridRow(form, 7, "Wind Speed (km/h):", windSpin);

        if (!PanelSupport.showFormDialog(ctx.getFrame(), "Submit Telemetry Alert", form)) return;

        DisasterZone z = zones.get(zoneBox.getSelectedIndex());
        ctx.runSync("Submit Telemetry Alert", "Alerts", () -> {
            TelemetryAlert alert = new TelemetryAlert(
                    IdGenerator.nextAlertId(), z.getZoneId(),
                    (DisasterType) typeBox.getSelectedItem(),
                    (Integer) trappedSpin.getValue(), (Integer) injuredSpin.getValue(),
                    ValidationUtils.sanitizeText(sensorField.getText()),
                    ((Number) waterSpin.getValue()).doubleValue(),
                    ((Number) seismicSpin.getValue()).doubleValue(),
                    ((Number) windSpin.getValue()).doubleValue());
            AlertStatus status = ctx.getApp().getVerificationEngine().verifyAlert(alert);
            ctx.getApp().getDispatchCenter().refreshPriorityQueue();
            ctx.notifyIncidentReport(alert);
            ctx.showMessage("Telemetry Alert Processed", "Status: " + status + "\n" + alert.toReportEntry());
        });
    }

    @Override
    public void applyTheme() {
        ThemeManager tm = ThemeManager.getInstance();
        setBackground(tm.bg());
        titleLabel.setForeground(tm.text());
        subtitleLabel.setForeground(tm.mutedText());
        summaryLabel.setForeground(tm.mutedText());
        searchField.applyTheme();
        tm.styleInput(sourceFilter);
        tm.styleInput(statusFilter);
        sourceFilter.setPreferredSize(new Dimension(150, 36));
        statusFilter.setPreferredSize(new Dimension(150, 36));
        table.applyTheme();
        tableCard.repaint();
        repaint();
    }
}
