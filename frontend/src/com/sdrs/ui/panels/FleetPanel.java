package com.sdrs.ui.panels;

import com.sdrs.fleet.AerialHelicopterUnit;
import com.sdrs.fleet.BoatRescueUnit;
import com.sdrs.fleet.CardiacMedicalUnit;
import com.sdrs.fleet.HeavySearchAndRescueUnit;
import com.sdrs.fleet.ReconDroneUnit;
import com.sdrs.fleet.ReliefSupplyTruck;
import com.sdrs.fleet.RescueUnit;
import com.sdrs.ui.components.ModernButton;
import com.sdrs.ui.components.ModernTable;
import com.sdrs.ui.components.RoundedPanel;
import com.sdrs.ui.components.SearchField;
import com.sdrs.ui.theme.FontManager;
import com.sdrs.ui.theme.ThemeManager;

import javax.swing.JLabel;
import javax.swing.JComboBox;
import javax.swing.JSpinner;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

 


 
public class FleetPanel extends JPanel implements RefreshablePanel {
    private final UIContext ctx;
    private final JLabel titleLabel = new JLabel("Rescue Fleet");
    private final JLabel subtitleLabel = new JLabel("Unit readiness, fuel reserves, specializations, and active assignments");
    private final JLabel summaryLabel = new JLabel();
    private final SearchField searchField;
    private final ModernTable table;
    private final RoundedPanel tableCard = new RoundedPanel(new BorderLayout(0, 10));
    private final List<RescueUnit> visibleUnits = new ArrayList<>();

    public FleetPanel(UIContext ctx) {
        this.ctx = ctx;
        setLayout(new BorderLayout(0, 14));
        setBorder(new EmptyBorder(18, 20, 20, 20));
        setOpaque(false);

        ModernButton refuelBtn = new ModernButton("Refuel Selected", ModernButton.Variant.PRIMARY);
        refuelBtn.addActionListener(e -> refuelSelected());

        ModernButton maintBtn = new ModernButton("Toggle Maintenance", ModernButton.Variant.WARNING);
        maintBtn.addActionListener(e -> toggleMaintenance());

        ModernButton detailsBtn = new ModernButton("Unit Telemetry", ModernButton.Variant.OUTLINE);
        detailsBtn.addActionListener(e -> viewDetails());
        ModernButton addBtn = new ModernButton("Add Rescue Unit", ModernButton.Variant.SUCCESS);
        addBtn.setName("fleet-add-unit");
        addBtn.addActionListener(e -> addUnitDialog());
        ModernButton removeBtn = new ModernButton("Remove Selected", ModernButton.Variant.DANGER);
        removeBtn.setName("fleet-remove-unit");
        removeBtn.addActionListener(e -> removeSelected());

        JPanel header = PanelSupport.createPageHeader(titleLabel, subtitleLabel,
                refuelBtn, maintBtn, detailsBtn, addBtn, removeBtn);

        JPanel filterBar = new JPanel(new BorderLayout(10, 0));
        filterBar.setOpaque(false);
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        left.setOpaque(false);
        searchField = new SearchField("Filter fleet by ID, type, specialization...", q -> populateTable());
        left.add(searchField);
        summaryLabel.setFont(FontManager.label());
        filterBar.add(left, BorderLayout.WEST);
        filterBar.add(summaryLabel, BorderLayout.EAST);

        table = new ModernTable("Unit ID", "Unit Type", "Specialization", "Fuel Level", "Fuel %",
                "Capacity", "Assignment / Location", "Status");
        table.setProgressColumn(4, true);
        table.setStatusBadgeColumn(7);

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
        visibleUnits.clear();
        var model = table.getModel();
        model.setRowCount(0);

        int idle = 0;
        for (RescueUnit u : ctx.getApp().getFleet()) {
            String spec = describeSpecialization(u);
            String type = u.getClass().getSimpleName().replace("Unit", "");
            if (!q.isEmpty()) {
                String hay = (u.getUnitId() + " " + type + " " + spec + " " + u.getStatus() + " " + u.getCurrentLocation()).toLowerCase();
                boolean ok = true;
                for (String tok : q.split("\\s+")) {
                    if (!tok.isEmpty() && !hay.contains(tok)) {
                        ok = false;
                        break;
                    }
                }
                if (!ok) continue;
            }
            if (!u.isMaintenanceStatus() && u.getStatus().name().equals("IDLE")) idle++;
            visibleUnits.add(u);

            double pct = u.getMaxFuelCapacity() > 0 ? (u.getFuelLevel() * 100.0) / u.getMaxFuelCapacity() : 0.0;
            String assignment = u.getActiveMission() != null
                    ? u.getActiveMission().getMissionId() + " (" + u.getCurrentLocation() + ")"
                    : u.getCurrentLocation();
            model.addRow(new Object[]{
                    u.getUnitId(),
                    type,
                    spec,
                    String.format("%.1f / %.1f L", u.getFuelLevel(), u.getMaxFuelCapacity()),
                    pct,
                    u.getCapacity() + " (" + u.getCapacityType() + ")",
                    assignment,
                    u.getStatus().name()
            });
        }
        if (visibleUnits.isEmpty()) {
            model.addRow(new Object[]{"-", "No rescue units registered", "-", "-", "-", "-", "-", "EMPTY"});
        }
        summaryLabel.setText(visibleUnits.size() + " unit(s) | Available IDLE: " + idle);
    }

    private String describeSpecialization(RescueUnit u) {
        if (u instanceof BoatRescueUnit b) return "Flood / Coastal (" + b.getLifeJackets() + " life jackets)";
        if (u instanceof CardiacMedicalUnit c) return "Critical Medical (" + c.getTraumaKits() + " trauma kits)";
        if (u instanceof AerialHelicopterUnit h) return "Aerial Hoist: " + (h.isHoistEquipped() ? "Yes" : "No");
        if (u instanceof HeavySearchAndRescueUnit hr) return "Heavy USAR (" + hr.getHeavyEquipmentUnits() + " rigs)";
        if (u instanceof ReliefSupplyTruck) return "Cargo & Relief Supplies";
        if (u instanceof ReconDroneUnit d) return "Thermal Recon (" + (d.isThermalSensorActive() ? "Active" : "Off") + ")";
        return u.getCapacityType().name();
    }

    private RescueUnit selectedUnit() {
        int row = table.getSelectedModelRow();
        if (row < 0 || row >= visibleUnits.size()) {
            ctx.showMessage("Select Unit", "Please select a rescue unit from the table first.");
            return null;
        }
        return visibleUnits.get(row);
    }

    private void refuelSelected() {
        RescueUnit u = selectedUnit();
        if (u == null) return;
        ctx.runSync("Refuel " + u.getUnitId(), "Rescue Fleet", () -> {
            double added = ctx.getApp().getInventoryService().refuelUnitFromBase(
                    u, "MANUAL_REFUEL:" + u.getUnitId() + ":" + UUID.randomUUID());
            ctx.getApp().retryOnHoldMissions();
            ctx.getApp().saveData();
            ctx.showMessage("Unit Refueled", String.format("Transferred %.1f L from base reserve to %s.", added, u.getUnitId()));
        });
    }

    private void toggleMaintenance() {
        RescueUnit u = selectedUnit();
        if (u == null) return;
        ctx.runSync("Toggle Maintenance " + u.getUnitId(), "Rescue Fleet", () -> {
            if (u.getActiveMission() != null) {
                throw new IllegalStateException("Cannot place " + u.getUnitId() + " into maintenance while assigned to an active mission.");
            }
            u.setMaintenance(!u.isMaintenanceStatus());
            ctx.getApp().retryOnHoldMissions();
            ctx.getApp().saveData();
            ctx.showMessage("Maintenance Updated", u.getUnitId() + " maintenance status: " + u.isMaintenanceStatus());
        });
    }

    private void viewDetails() {
        RescueUnit u = selectedUnit();
        if (u == null) return;
        PanelSupport.showDetailsDialog(ctx.getFrame(), "Unit Telemetry - " + u.getUnitId(),
                u.getTelemetrySummary() + "\nSpecialization: " + describeSpecialization(u)
                        + "\nFuel Consumption: " + String.format("%.2f L/km", u.getFuelConsumptionPerKm())
                        + "\nSafety Reserve: " + String.format("%.0f%%", u.getSafetyReserveRatio() * 100.0));
    }

    private void addUnitDialog() {
        String[] types = {"Boat rescue", "Cardiac medical", "Aerial helicopter",
                "Heavy search and rescue", "Relief supply truck", "Recon drone"};
        JComboBox<String> typeBox = new JComboBox<>(types);
        JTextField idField = new JTextField("UNIT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        JSpinner capacitySpin = new JSpinner(new SpinnerNumberModel(12, 1, 50000, 1));
        JSpinner fuelSpin = new JSpinner(new SpinnerNumberModel(250.0, 10.0, 50000.0, 10.0));
        typeBox.addActionListener(e -> capacitySpin.setEnabled(!"Recon drone".equals(typeBox.getSelectedItem())));

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        PanelSupport.addGridRow(form, 0, "Unit Type:", typeBox);
        PanelSupport.addGridRow(form, 1, "Unit ID:", idField);
        PanelSupport.addGridRow(form, 2, "Capacity (passengers / cargo kg):", capacitySpin);
        PanelSupport.addGridRow(form, 3, "Full Fuel Capacity (L):", fuelSpin);
        if (!PanelSupport.showFormDialog(ctx.getFrame(), "Add Rescue Unit", form)) return;

        String type = (String) typeBox.getSelectedItem();
        String id = com.sdrs.util.ValidationUtils.sanitizeText(idField.getText()).toUpperCase();
        int capacity = (Integer) capacitySpin.getValue();
        double fuel = ((Number) fuelSpin.getValue()).doubleValue();
        ctx.runSync("Add Rescue Unit " + id, "Rescue Fleet", () -> {
            if (id.isBlank()) throw new IllegalArgumentException("Unit ID is required.");
            RescueUnit unit = switch (type) {
                case "Boat rescue" -> new BoatRescueUnit(id, fuel, fuel, 1.8, 45, capacity,
                        "CENTRAL_BASE", false, capacity);
                case "Cardiac medical" -> new CardiacMedicalUnit(id, fuel, fuel, 0.9, 85, capacity,
                        "CENTRAL_BASE", false, 10);
                case "Aerial helicopter" -> new AerialHelicopterUnit(id, fuel, fuel, 4.5, 220, capacity,
                        "CENTRAL_BASE", false, true);
                case "Heavy search and rescue" -> new HeavySearchAndRescueUnit(id, fuel, fuel, 1.5, 65, capacity,
                        "CENTRAL_BASE", false, 8);
                case "Relief supply truck" -> new ReliefSupplyTruck(id, fuel, fuel, 1.2, 70, capacity,
                        "CENTRAL_BASE", false);
                case "Recon drone" -> new ReconDroneUnit(id, fuel, fuel, 0.2, 95,
                        "CENTRAL_BASE", false, true);
                default -> throw new IllegalArgumentException("Select a supported rescue-unit type.");
            };
            ctx.getApp().addRescueUnit(unit);
            ctx.getApp().saveData();
        });
    }

    private void removeSelected() {
        RescueUnit unit = selectedUnit();
        if (unit == null) return;
        ctx.runSync("Remove Rescue Unit " + unit.getUnitId(), "Rescue Fleet", () -> {
            ctx.getApp().removeRescueUnit(unit.getUnitId());
            ctx.getApp().saveData();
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
        table.applyTheme();
        tableCard.repaint();
        repaint();
    }
}
