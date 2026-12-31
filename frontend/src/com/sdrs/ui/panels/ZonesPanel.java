package com.sdrs.ui.panels;

import com.sdrs.enums.DisasterType;
import com.sdrs.enums.TerrainType;
import com.sdrs.enums.WeatherType;
import com.sdrs.enums.ZoneStatus;
import com.sdrs.model.DisasterZone;
import com.sdrs.ui.components.ModernButton;
import com.sdrs.ui.components.ModernTable;
import com.sdrs.ui.components.RoundedPanel;
import com.sdrs.ui.components.SearchField;
import com.sdrs.ui.components.VectorIcons;
import com.sdrs.ui.theme.FontManager;
import com.sdrs.ui.theme.ThemeManager;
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
import java.awt.FlowLayout;
import java.awt.GridBagLayout;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

 


 
public class ZonesPanel extends JPanel implements RefreshablePanel {
    private final UIContext ctx;
    private final JLabel titleLabel = new JLabel("Disaster Zones");
    private final JLabel subtitleLabel = new JLabel("Priority-ranked disaster zones, casualty tracking, and telemetry");
    private final JLabel statsLabel = new JLabel();

    private final SearchField searchField;
    private final JComboBox<String> statusFilter = new JComboBox<>(new String[]{"All Statuses", "ACTIVE", "UNDER_RESCUE", "RESOLVED"});
    private final JComboBox<String> typeFilter = new JComboBox<>();
    private final ModernTable table;
    private final RoundedPanel tableCard = new RoundedPanel(new BorderLayout(0, 10));
    private final List<DisasterZone> visibleZones = new ArrayList<>();

    public ZonesPanel(UIContext ctx) {
        this.ctx = ctx;
        setLayout(new BorderLayout(0, 14));
        setBorder(new EmptyBorder(18, 20, 20, 20));
        setOpaque(false);

        typeFilter.addItem("All Types");
        for (DisasterType dt : DisasterType.values()) {
            typeFilter.addItem(dt.name());
        }

        ModernButton addBtn = new ModernButton("Add Zone", ModernButton.Variant.PRIMARY,
                VectorIcons.of(VectorIcons.Kind.PLUS, 14, Color.WHITE));
        addBtn.addActionListener(e -> addZoneDialog());

        ModernButton editBtn = new ModernButton("Edit Selected", ModernButton.Variant.OUTLINE);
        editBtn.addActionListener(e -> editSelectedZone());

        ModernButton detailsBtn = new ModernButton("View Details", ModernButton.Variant.OUTLINE);
        detailsBtn.addActionListener(e -> viewSelectedZone());

        JPanel header = PanelSupport.createPageHeader(titleLabel, subtitleLabel, addBtn, editBtn, detailsBtn);

        
        JPanel filterBar = new JPanel(new BorderLayout(10, 0));
        filterBar.setOpaque(false);
        JPanel filtersLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        filtersLeft.setOpaque(false);
        searchField = new SearchField("Filter zones by ID, name, or terrain...", q -> populateTable());
        statusFilter.addActionListener(e -> populateTable());
        typeFilter.addActionListener(e -> populateTable());
        filtersLeft.add(searchField);
        filtersLeft.add(statusFilter);
        filtersLeft.add(typeFilter);

        statsLabel.setFont(FontManager.label());
        filterBar.add(filtersLeft, BorderLayout.WEST);
        filterBar.add(statsLabel, BorderLayout.EAST);

        table = new ModernTable("Zone ID", "Zone Name", "Disaster Type", "Terrain", "Weather",
                "Trapped", "Injured (Crit)", "Damage", "Priority", "Status");
        table.setStatusBadgeColumn(9);
        table.getTable().addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2) viewSelectedZone();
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
        List<DisasterZone> all = ctx.getApp().getZones().stream()
                .sorted(Comparator.comparingDouble(DisasterZone::calculateSeverityScore).reversed())
                .toList();

        String q = (searchField.getText() + " " + ctx.getGlobalSearch()).trim().toLowerCase();
        String sFilter = (String) statusFilter.getSelectedItem();
        String tFilter = (String) typeFilter.getSelectedItem();

        visibleZones.clear();
        var model = table.getModel();
        model.setRowCount(0);

        int totalTrapped = 0;
        int totalInjured = 0;
        int totalCrit = 0;

        for (DisasterZone z : all) {
            if (!"All Statuses".equals(sFilter) && !z.getZoneStatus().name().equals(sFilter)) continue;
            if (!"All Types".equals(tFilter) && !z.getDisasterType().name().equals(tFilter)) continue;
            if (!q.isEmpty()) {
                String hay = (z.getZoneId() + " " + z.getZoneName() + " " + z.getDisasterType() + " " + z.getTerrainType()).toLowerCase();
                boolean matchesAny = true;
                for (String token : q.split("\\s+")) {
                    if (!token.isEmpty() && !hay.contains(token)) {
                        matchesAny = false;
                        break;
                    }
                }
                if (!matchesAny) continue;
            }
            visibleZones.add(z);
            totalTrapped += z.getTrappedCount();
            totalInjured += z.getInjuredCount();
            totalCrit += z.getCriticalInjuryCount();

            String sevLabel = String.format("%.1f (%s)", z.calculateSeverityScore(),
                    z.calculateSeverityScore() >= 70 ? "CRITICAL" : (z.calculateSeverityScore() >= 40 ? "HIGH" : "MODERATE"));
            model.addRow(new Object[]{
                    z.getZoneId(),
                    z.getZoneName(),
                    z.getDisasterType().name(),
                    z.getTerrainType().name(),
                    z.getWeatherType().name(),
                    z.getTrappedCount(),
                    z.getInjuredCount() + " (" + z.getCriticalInjuryCount() + ")",
                    z.getDamageLevel() + "/10",
                    sevLabel,
                    z.getZoneStatus().name()
            });
        }
        if (visibleZones.isEmpty()) {
            model.addRow(new Object[]{
                    "-", all.isEmpty() ? "No incidents reported yet" : "No incidents match this filter",
                    "-", "-", "-", "-", "-", "-", "-", "EMPTY"
            });
        }
        statsLabel.setText(String.format("Showing %d zone(s) | Trapped: %d | Injured: %d (Critical: %d)",
                visibleZones.size(), totalTrapped, totalInjured, totalCrit));
    }

    private DisasterZone getSelectedZone() {
        int row = table.getSelectedModelRow();
        if (row < 0 || row >= visibleZones.size()) {
            ctx.showMessage("Select Zone", "Please select a disaster zone from the table first.");
            return null;
        }
        return visibleZones.get(row);
    }

    private void addZoneDialog() {
        JTextField idField = new JTextField();
        JTextField nameField = new JTextField();
        JComboBox<DisasterType> typeCombo = new JComboBox<>(DisasterType.values());
        JComboBox<TerrainType> terrainCombo = new JComboBox<>(TerrainType.values());
        JComboBox<WeatherType> weatherCombo = new JComboBox<>(WeatherType.values());
        JSpinner trappedSpin = new JSpinner(new SpinnerNumberModel(0, 0, 10000, 1));
        JSpinner injuredSpin = new JSpinner(new SpinnerNumberModel(0, 0, 10000, 1));
        JSpinner criticalSpin = new JSpinner(new SpinnerNumberModel(0, 0, 10000, 1));
        JSpinner damageSpin = new JSpinner(new SpinnerNumberModel(5, 1, 10, 1));
        JSpinner waitSpin = new JSpinner(new SpinnerNumberModel(0, 0, 10000, 5));
        JSpinner distSpin = new JSpinner(new SpinnerNumberModel(10.0, 0.5, 1000.0, 0.5));

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        PanelSupport.addGridRow(form, 0, "Zone ID (e.g. ZONE_E):", idField);
        PanelSupport.addGridRow(form, 1, "Zone Name:", nameField);
        PanelSupport.addGridRow(form, 2, "Disaster Type:", typeCombo);
        PanelSupport.addGridRow(form, 3, "Terrain Type:", terrainCombo);
        PanelSupport.addGridRow(form, 4, "Weather:", weatherCombo);
        PanelSupport.addGridRow(form, 5, "Trapped Count:", trappedSpin);
        PanelSupport.addGridRow(form, 6, "Injured Count:", injuredSpin);
        PanelSupport.addGridRow(form, 7, "Critical Injuries:", criticalSpin);
        PanelSupport.addGridRow(form, 8, "Damage Level (1-10):", damageSpin);
        PanelSupport.addGridRow(form, 9, "Waiting Time (min):", waitSpin);
        PanelSupport.addGridRow(form, 10, "Distance (km):", distSpin);

        if (!PanelSupport.showFormDialog(ctx.getFrame(), "Add Disaster Zone", form)) return;

        ctx.runSync("Add Zone", "Disaster Zones", () -> {
            String id = ValidationUtils.sanitizeText(idField.getText()).toUpperCase();
            String name = ValidationUtils.sanitizeText(nameField.getText());
            if (id.isEmpty() || name.isEmpty()) {
                throw new IllegalArgumentException("Zone ID and Zone Name are required.");
            }
            int trapped = (Integer) trappedSpin.getValue();
            int injured = (Integer) injuredSpin.getValue();
            int critical = (Integer) criticalSpin.getValue();
            if (critical > injured) {
                throw new IllegalArgumentException("Critical injuries (" + critical + ") cannot exceed injured count (" + injured + ").");
            }
            DisasterZone z = new DisasterZone(id, name,
                    (DisasterType) typeCombo.getSelectedItem(),
                    (TerrainType) terrainCombo.getSelectedItem(),
                    (WeatherType) weatherCombo.getSelectedItem(),
                    trapped, injured, critical,
                    (Integer) damageSpin.getValue(),
                    (Integer) waitSpin.getValue(),
                    ((Number) distSpin.getValue()).doubleValue(),
                    (trapped > 0 || injured > 0) ? ZoneStatus.ACTIVE : ZoneStatus.RESOLVED);
            ctx.getApp().addZone(z);
        });
    }

    private void editSelectedZone() {
        DisasterZone z = getSelectedZone();
        if (z == null) return;

        JSpinner trappedSpin = new JSpinner(new SpinnerNumberModel(z.getTrappedCount(), 0, 10000, 1));
        JSpinner injuredSpin = new JSpinner(new SpinnerNumberModel(z.getInjuredCount(), 0, 10000, 1));
        JSpinner criticalSpin = new JSpinner(new SpinnerNumberModel(z.getCriticalInjuryCount(), 0, 10000, 1));
        JSpinner damageSpin = new JSpinner(new SpinnerNumberModel(z.getDamageLevel(), 1, 10, 1));
        JComboBox<WeatherType> weatherCombo = new JComboBox<>(WeatherType.values());
        weatherCombo.setSelectedItem(z.getWeatherType());

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        PanelSupport.addGridRow(form, 0, "Zone:", new JLabel(z.getZoneId() + " - " + z.getZoneName()));
        PanelSupport.addGridRow(form, 1, "Trapped Count:", trappedSpin);
        PanelSupport.addGridRow(form, 2, "Injured Count:", injuredSpin);
        PanelSupport.addGridRow(form, 3, "Critical Injuries:", criticalSpin);
        PanelSupport.addGridRow(form, 4, "Damage Level (1-10):", damageSpin);
        PanelSupport.addGridRow(form, 5, "Weather:", weatherCombo);

        if (!PanelSupport.showFormDialog(ctx.getFrame(), "Update Zone " + z.getZoneId(), form)) return;

        ctx.runSync("Update Zone " + z.getZoneId(), "Disaster Zones", () -> {
            int trapped = (Integer) trappedSpin.getValue();
            int injured = (Integer) injuredSpin.getValue();
            int critical = (Integer) criticalSpin.getValue();
            z.updateCasualties(trapped, injured, critical);
            z.setDamageLevel((Integer) damageSpin.getValue());
            z.setWeatherType((WeatherType) weatherCombo.getSelectedItem());
            if (trapped > 0 || injured > 0) {
                z.setZoneStatus(ZoneStatus.ACTIVE);
            } else {
                z.setZoneStatus(ZoneStatus.RESOLVED);
            }
            ctx.getApp().getDispatchCenter().refreshPriorityQueue();
        });
    }

    private void viewSelectedZone() {
        DisasterZone z = getSelectedZone();
        if (z == null) return;
        StringBuilder sb = new StringBuilder();
        sb.append("Zone ID         : ").append(z.getZoneId()).append("\n");
        sb.append("Zone Name       : ").append(z.getZoneName()).append("\n");
        sb.append("Disaster Type   : ").append(z.getDisasterType()).append("\n");
        sb.append("Terrain         : ").append(z.getTerrainType()).append("\n");
        sb.append("Weather         : ").append(z.getWeatherType()).append("\n");
        sb.append("Status          : ").append(z.getZoneStatus()).append("\n");
        sb.append("Severity Score  : ").append(String.format("%.2f / 100", z.calculateSeverityScore())).append("\n\n");
        sb.append("--- CASUALTIES ---\n");
        sb.append("Trapped         : ").append(z.getTrappedCount()).append("\n");
        sb.append("Injured         : ").append(z.getInjuredCount()).append("\n");
        sb.append("Critical Injured: ").append(z.getCriticalInjuryCount()).append("\n");
        sb.append("Damage Level    : ").append(z.getDamageLevel()).append(" / 10\n");
        sb.append("Waiting Time    : ").append(z.getWaitingTime()).append(" min\n");
        sb.append("Distance Base   : ").append(String.format("%.1f km", z.getDistanceFromBase())).append("\n\n");
        sb.append("--- TELEMETRY ---\n");
        if (z.isHasTelemetry()) {
            sb.append("Water Level     : ").append(String.format("%.2f m", z.getWaterLevelMeters())).append("\n");
            sb.append("Seismic Mag.    : ").append(String.format("%.2f", z.getSeismicMagnitude())).append("\n");
            sb.append("Wind Speed      : ").append(String.format("%.1f km/h", z.getWindSpeedKmh())).append("\n");
        } else {
            sb.append("No environmental telemetry recorded for this zone.\n");
        }
        PanelSupport.showDetailsDialog(ctx.getFrame(), "Zone Details - " + z.getZoneId(), sb.toString());
    }

    @Override
    public void applyTheme() {
        ThemeManager tm = ThemeManager.getInstance();
        setBackground(tm.bg());
        titleLabel.setForeground(tm.text());
        subtitleLabel.setForeground(tm.mutedText());
        statsLabel.setForeground(tm.mutedText());
        searchField.applyTheme();
        tm.styleInput(statusFilter);
        tm.styleInput(typeFilter);
        statusFilter.setPreferredSize(new java.awt.Dimension(150, 36));
        typeFilter.setPreferredSize(new java.awt.Dimension(165, 36));
        table.applyTheme();
        tableCard.repaint();
        repaint();
    }
}
