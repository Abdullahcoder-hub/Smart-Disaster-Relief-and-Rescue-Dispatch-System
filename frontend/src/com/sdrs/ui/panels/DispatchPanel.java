package com.sdrs.ui.panels;

import com.sdrs.enums.UnitStatus;
import com.sdrs.exceptions.HospitalCapacityExceededException;
import com.sdrs.exceptions.InsufficientFuelException;
import com.sdrs.exceptions.NoUnitAvailableException;
import com.sdrs.exceptions.ShelterCapacityExceededException;
import com.sdrs.fleet.ReliefSupplyTruck;
import com.sdrs.fleet.RescueUnit;
import com.sdrs.model.DisasterZone;
import com.sdrs.model.Hospital;
import com.sdrs.model.Mission;
import com.sdrs.model.ReliefShelter;
import com.sdrs.ui.components.ModernButton;
import com.sdrs.ui.components.ModernTable;
import com.sdrs.ui.components.RoundedPanel;
import com.sdrs.ui.components.SearchField;
import com.sdrs.ui.components.StatusBadge;
import com.sdrs.ui.components.VectorIcons;
import com.sdrs.ui.theme.FontManager;
import com.sdrs.ui.theme.ThemeManager;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.Callable;

 


 
public class DispatchPanel extends JPanel implements RefreshablePanel {
    private final UIContext ctx;
    private final JLabel titleLabel = new JLabel("Dispatch Center");
    private final JLabel subtitleLabel = new JLabel("Review available resources and coordinate incident response.");
    private final ModernButton chooseZoneButton = new ModernButton("Search incidents", ModernButton.Variant.OUTLINE);
    private final JLabel selectedZoneName = new JLabel("No incident selected");
    private final JLabel selectedZoneDetails = new JLabel("Select a reported disaster zone to view its details.");
    private final StatusBadge selectedZoneStatus = new StatusBadge("—", StatusBadge.Tone.NEUTRAL);
    private final JComboBox<String> unitCombo = new JComboBox<>();
    private final JLabel progressCaption = new JLabel("Ready to dispatch");
    private final JProgressBar dispatchProgress = new JProgressBar(0, 100);
    private final ModernTable logTable;
    private final RoundedPanel controlCard = new RoundedPanel(new BorderLayout(12, 12));
    private final RoundedPanel capacityCard = new RoundedPanel(new BorderLayout(0, 12));
    private final RoundedPanel logCard = new RoundedPanel(new BorderLayout(0, 10));
    private final JPanel logContent = new JPanel(new java.awt.CardLayout());
    private final JLabel emptyLogLabel = new JLabel(
            "<html><div style='text-align:center'><b>No dispatch records yet</b><br>"
                    + "Select an active incident and dispatch a suitable rescue team to see mission activity here.</div></html>",
            SwingConstants.CENTER);
    private final JLabel controlTitle = new JLabel("Mission Dispatch Console");
    private final JLabel capacityTitle = new JLabel("Hospital, Shelter & Supply Readiness");
    private final JLabel logTitle = new JLabel("Dispatch Execution Log");

    private final List<DisasterZone> activeZones = new ArrayList<>();
    private final List<RescueUnit> fleetUnits = new ArrayList<>();
    private final ReadinessMetric hospitalMetric = new ReadinessMetric("Hospital beds available");
    private final ReadinessMetric shelterMetric = new ReadinessMetric("Shelter spaces");
    private final ReadinessMetric fleetMetric = new ReadinessMetric("Rescue teams ready");
    private final ReadinessMetric fuelMetric = new ReadinessMetric("Central fuel");
    private final ReadinessMetric medicalMetric = new ReadinessMetric("Medical supplies");
    private final ReadinessMetric reliefMetric = new ReadinessMetric("Food & equipment");
    private DisasterZone selectedZone;

    public DispatchPanel(UIContext ctx) {
        this.ctx = ctx;
        setLayout(new BorderLayout(0, 14));
        setBorder(new EmptyBorder(18, 20, 20, 20));
        setOpaque(false);

        ModernButton topPriorityButton = new ModernButton("Dispatch Highest Priority",
                ModernButton.Variant.PRIMARY,
                VectorIcons.of(VectorIcons.Kind.DISPATCH, 15, Color.WHITE));
        topPriorityButton.addActionListener(e -> dispatchHighest());
        JPanel header = PanelSupport.createPageHeader(titleLabel, subtitleLabel, topPriorityButton);

        controlCard.setBorder(new EmptyBorder(16, 18, 16, 18));
        controlTitle.setFont(FontManager.h3());
        unitCombo.setName("dispatch-unit-selection");
        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        addFormRow(form, 0, "Target disaster zone", createZoneSelection());
        PanelSupport.addGridRow(form, 1, "Specific rescue unit", unitCombo);

        ModernButton autoButton = new ModernButton("Auto-dispatch selected zone", ModernButton.Variant.SUCCESS);
        autoButton.setName("dispatch-auto-selected-zone");
        autoButton.addActionListener(e -> dispatchSelectedZone());
        ModernButton specificButton = new ModernButton("Dispatch selected unit", ModernButton.Variant.SECONDARY);
        specificButton.setName("dispatch-selected-unit");
        specificButton.addActionListener(e -> dispatchSpecificUnit());
        ModernButton supplyButton = new ModernButton("Send supply truck", ModernButton.Variant.OUTLINE);
        supplyButton.addActionListener(e -> dispatchSupplyTruckDialog());
        JPanel actions = new JPanel(new GridLayout(1, 3, 8, 8));
        actions.setOpaque(false);
        actions.add(autoButton);
        actions.add(specificButton);
        actions.add(supplyButton);

        JPanel progressBox = new JPanel(new BorderLayout(0, 5));
        progressBox.setOpaque(false);
        progressCaption.setFont(FontManager.caption());
        dispatchProgress.setStringPainted(true);
        dispatchProgress.setPreferredSize(new Dimension(240, 18));
        progressBox.add(progressCaption, BorderLayout.NORTH);
        progressBox.add(dispatchProgress, BorderLayout.CENTER);

        JPanel controlBody = new JPanel();
        controlBody.setOpaque(false);
        controlBody.setLayout(new BoxLayout(controlBody, BoxLayout.Y_AXIS));
        controlBody.add(form);
        controlBody.add(Box.createVerticalStrut(10));
        controlBody.add(actions);
        controlBody.add(Box.createVerticalStrut(12));
        controlBody.add(progressBox);
        controlCard.add(controlTitle, BorderLayout.NORTH);
        controlCard.add(controlBody, BorderLayout.CENTER);

        capacityCard.setBorder(new EmptyBorder(16, 18, 16, 18));
        capacityTitle.setFont(FontManager.h3());
        JPanel metrics = new JPanel(new GridLayout(2, 3, 10, 10));
        metrics.setOpaque(false);
        metrics.add(hospitalMetric);
        metrics.add(shelterMetric);
        metrics.add(fleetMetric);
        metrics.add(fuelMetric);
        metrics.add(medicalMetric);
        metrics.add(reliefMetric);
        capacityCard.add(capacityTitle, BorderLayout.NORTH);
        capacityCard.add(metrics, BorderLayout.CENTER);

        logTable = new ModernTable("Event", "Mission ID", "Incident", "Rescue Unit",
                "Status", "People transported", "Injured routed", "Summary");
        logTable.getTable().setName("dispatch-execution-log");
        logTable.setStatusBadgeColumn(4);
        logTable.getTable().setAutoResizeMode(javax.swing.JTable.AUTO_RESIZE_OFF);
        int[] widths = {105, 110, 230, 150, 115, 135, 115, 360};
        for (int i = 0; i < widths.length; i++) {
            logTable.getTable().getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        logTable.getTable().setRowHeight(38);
        logCard.setBorder(new EmptyBorder(16, 18, 16, 18));
        logTitle.setFont(FontManager.h3());
        logCard.add(logTitle, BorderLayout.NORTH);
        logContent.setOpaque(false);
        emptyLogLabel.setFont(FontManager.body());
        emptyLogLabel.setBorder(new EmptyBorder(30, 20, 30, 20));
        logContent.add(logTable, "records");
        logContent.add(emptyLogLabel, "empty");
        logCard.add(logContent, BorderLayout.CENTER);

        JPanel content = new JPanel();
        content.setOpaque(false);
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        controlCard.setAlignmentX(LEFT_ALIGNMENT);
        capacityCard.setAlignmentX(LEFT_ALIGNMENT);
        logCard.setAlignmentX(LEFT_ALIGNMENT);
        content.add(controlCard);
        content.add(Box.createVerticalStrut(14));
        content.add(capacityCard);
        content.add(Box.createVerticalStrut(14));
        content.add(logCard);
        content.add(Box.createVerticalGlue());

        JScrollPane contentScroll = new JScrollPane(content,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        contentScroll.setBorder(null);
        contentScroll.setOpaque(false);
        contentScroll.getViewport().setOpaque(false);
        contentScroll.getVerticalScrollBar().setUnitIncrement(18);

        add(header, BorderLayout.NORTH);
        add(contentScroll, BorderLayout.CENTER);
        applyTheme();
    }

    private JPanel createZoneSelection() {
        JPanel selection = new JPanel(new BorderLayout(10, 0));
        selection.setOpaque(false);
        chooseZoneButton.setPreferredSize(new Dimension(170, 38));
        chooseZoneButton.setName("dispatch-zone-select");
        chooseZoneButton.addActionListener(e -> showZoneSelector());

        RoundedPanel summary = new RoundedPanel(new BorderLayout(8, 2));
        summary.setBorder(new EmptyBorder(8, 12, 8, 12));
        selectedZoneName.setFont(FontManager.bodyBold());
        selectedZoneName.setName("dispatch-selected-zone-name");
        selectedZoneDetails.setFont(FontManager.caption());
        JPanel labels = new JPanel();
        labels.setOpaque(false);
        labels.setLayout(new BoxLayout(labels, BoxLayout.Y_AXIS));
        labels.add(selectedZoneName);
        labels.add(Box.createVerticalStrut(2));
        labels.add(selectedZoneDetails);
        summary.add(labels, BorderLayout.CENTER);
        summary.add(selectedZoneStatus, BorderLayout.EAST);

        selection.add(chooseZoneButton, BorderLayout.WEST);
        selection.add(summary, BorderLayout.CENTER);
        return selection;
    }

    private void showZoneSelector() {
        if (activeZones.isEmpty()) {
            ctx.showMessage("No Disaster Zones", "There are no disaster zones available to select.");
            return;
        }

        JDialog dialog = new JDialog(ctx.getFrame(), "Search and Select Incident",
                java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setLayout(new BorderLayout(12, 12));
        JPanel body = new JPanel(new BorderLayout(0, 12));
        body.setBorder(new EmptyBorder(16, 16, 12, 16));
        body.setBackground(ThemeManager.getInstance().bg());
        JLabel instruction = new JLabel("Search by zone name, ID, disaster type, status, or trapped count.");
        instruction.setFont(FontManager.body());
        SearchField search = new SearchField("Search disaster zones...", q -> {});
        ModernTable zonesTable = new ModernTable("Zone ID", "Disaster zone name", "Disaster type", "Status", "Trapped");
        zonesTable.setStatusBadgeColumn(3);
        zonesTable.getTable().setAutoResizeMode(javax.swing.JTable.AUTO_RESIZE_OFF);
        int zoneNameWidth = activeZones.stream().mapToInt(zone -> zone.getZoneName().length())
                .max().orElse(35) * 9 + 30;
        int[] widths = {120, Math.min(700, Math.max(330, zoneNameWidth)), 170, 125, 100};
        for (int i = 0; i < widths.length; i++) {
            zonesTable.getTable().getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        List<DisasterZone> visible = new ArrayList<>();
        Runnable filterZones = () -> {
            String query = search.getText().trim().toLowerCase();
            visible.clear();
            var model = zonesTable.getModel();
            model.setRowCount(0);
            for (DisasterZone zone : activeZones) {
                String haystack = (zone.getZoneId() + " " + zone.getZoneName() + " "
                        + zone.getDisasterType() + " " + zone.getZoneStatus() + " "
                        + zone.getTrappedCount()).toLowerCase();
                if (!query.isEmpty() && !haystack.contains(query)) continue;
                visible.add(zone);
                model.addRow(new Object[]{zone.getZoneId(), zone.getZoneName(),
                        zone.getDisasterType().name(), zone.getZoneStatus().name(), zone.getTrappedCount()});
            }
        };
        search.getTextField().getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { filterZones.run(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { filterZones.run(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { filterZones.run(); }
        });
        search.getTextField().setName("dispatch-zone-search-field");
        filterZones.run();

        ModernButton cancelButton = new ModernButton("Cancel", ModernButton.Variant.OUTLINE);
        ModernButton selectButton = new ModernButton("Select incident", ModernButton.Variant.PRIMARY);
        zonesTable.getTable().setName("dispatch-zone-results-table");
        selectButton.setName("dispatch-zone-confirm-selection");
        Runnable selectZone = () -> {
            int row = zonesTable.getSelectedModelRow();
            if (row >= 0 && row < visible.size()) {
                setSelectedZone(visible.get(row));
                dialog.dispose();
            } else {
                ctx.showMessage("Select Incident", "Choose a disaster zone from the results first.");
            }
        };
        selectButton.addActionListener(e -> selectZone.run());
        cancelButton.addActionListener(e -> dialog.dispose());
        zonesTable.getTable().addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) selectZone.run();
            }
        });
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setOpaque(false);
        buttons.add(cancelButton);
        buttons.add(selectButton);

        JPanel searchHeader = new JPanel(new BorderLayout(0, 8));
        searchHeader.setOpaque(false);
        searchHeader.add(instruction, BorderLayout.NORTH);
        searchHeader.add(search, BorderLayout.SOUTH);
        body.add(searchHeader, BorderLayout.NORTH);
        body.add(zonesTable, BorderLayout.CENTER);
        dialog.add(body, BorderLayout.CENTER);
        dialog.add(buttons, BorderLayout.SOUTH);
        dialog.setMinimumSize(new Dimension(760, 480));
        dialog.setSize(new Dimension(900, 520));
        dialog.setResizable(true);
        dialog.setLocationRelativeTo(ctx.getFrame());
        dialog.setVisible(true);
    }

    private void setSelectedZone(DisasterZone zone) {
        selectedZone = zone;
        String safeName = zone.getZoneName().replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        selectedZoneName.setText("<html><div style='width:360px'>" + safeName + "</div></html>");
        selectedZoneName.setToolTipText(zone.getZoneName());
        selectedZoneDetails.setText(zone.getZoneId() + " · " + zone.getDisasterType()
                + " · " + zone.getTrappedCount() + " trapped");
        selectedZoneStatus.setStatus(zone.getZoneStatus().name(),
                StatusBadge.toneForStatus(zone.getZoneStatus().name()));
    }

    private void addFormRow(JPanel form, int row, String labelText, java.awt.Component component) {
        GridBagConstraints label = new GridBagConstraints();
        label.gridx = 0;
        label.gridy = row;
        label.anchor = GridBagConstraints.NORTHWEST;
        label.insets = new Insets(8, 4, 8, 14);
        JLabel fieldLabel = new JLabel(labelText);
        fieldLabel.setFont(FontManager.label());
        fieldLabel.setForeground(ThemeManager.getInstance().text());
        form.add(fieldLabel, label);

        GridBagConstraints input = new GridBagConstraints();
        input.gridx = 1;
        input.gridy = row;
        input.weightx = 1.0;
        input.fill = GridBagConstraints.HORIZONTAL;
        input.insets = new Insets(5, 4, 5, 4);
        form.add(component, input);
    }

    @Override
    public void refreshData() {
        var app = ctx.getApp();
        String selectedId = selectedZone == null ? null : selectedZone.getZoneId();
        activeZones.clear();
        activeZones.addAll(app.getZones());
        activeZones.sort(Comparator.comparingDouble(DisasterZone::calculateSeverityScore).reversed());
        selectedZone = activeZones.stream()
                .filter(zone -> zone.getZoneId().equals(selectedId))
                .findFirst().orElse(activeZones.isEmpty() ? null : activeZones.get(0));
        if (selectedZone == null) {
            selectedZoneName.setText("No incident selected");
            selectedZoneDetails.setText("Create or receive an incident report to begin dispatch.");
            selectedZoneStatus.setStatus("—", StatusBadge.Tone.NEUTRAL);
        } else {
            setSelectedZone(selectedZone);
        }

        String oldUnitId = unitCombo.getSelectedIndex() >= 0
                && unitCombo.getSelectedIndex() < fleetUnits.size()
                ? fleetUnits.get(unitCombo.getSelectedIndex()).getUnitId() : null;
        fleetUnits.clear();
        fleetUnits.addAll(app.getFleet());
        unitCombo.removeAllItems();
        for (RescueUnit unit : fleetUnits) {
            unitCombo.addItem(unit.getUnitId() + " · " + unit.getClass().getSimpleName().replace("Unit", "")
                    + " · " + unit.getStatus() + " · " + String.format("%.0f L · cap %d",
                    unit.getFuelLevel(), unit.getCapacity()));
        }
        if (oldUnitId != null) {
            for (int i = 0; i < fleetUnits.size(); i++) {
                if (fleetUnits.get(i).getUnitId().equals(oldUnitId)) {
                    unitCombo.setSelectedIndex(i);
                    break;
                }
            }
        }

        int totalHospAvail = app.getHospitals().stream().mapToInt(Hospital::getTotalAvailableCapacity).sum();
        int totalHospCap = app.getHospitals().stream().mapToInt(Hospital::getTotalCapacity).sum();
        int totalIcuAvail = app.getHospitals().stream().mapToInt(Hospital::getIcuBedsAvailable).sum();
        int totalShelterAvail = app.getShelters().stream().mapToInt(ReliefShelter::getAvailableCapacity).sum();
        int totalShelterCap = app.getShelters().stream().mapToInt(ReliefShelter::getTotalCapacity).sum();
        long idleUnits = app.getFleet().stream()
                .filter(unit -> unit.getStatus() == UnitStatus.IDLE && !unit.isMaintenanceStatus()).count();
        hospitalMetric.update(totalHospAvail + " / " + totalHospCap,
                "beds free · " + totalIcuAvail + " ICU free");
        shelterMetric.update(totalShelterAvail + " / " + totalShelterCap, "spaces available");
        fleetMetric.update(idleUnits + " / " + app.getFleet().size(), "units idle and operational");

        var inventory = app.getInventory();
        fuelMetric.update(String.format("%.0f L", inventory.getCentralFuel()), "central fuel available");
        medicalMetric.update(String.valueOf(inventory.getMedicalKits()), "medical kits available");
        reliefMetric.update(inventory.getFoodRations() + " food · " + inventory.getTents() + " tents",
                inventory.getRescueEquipment() + " rescue equipment");

        populateLog();
    }

    private void populateLog() {
        var app = ctx.getApp();
        var model = logTable.getModel();
        model.setRowCount(0);
        List<String> logs = app.getDispatchCenter().getDispatchLogs();
        List<Mission> missions = app.getDispatchCenter().getMissionHistory();
        if (!logs.isEmpty()) {
            for (int i = logs.size() - 1; i >= 0 && model.getRowCount() < 100; i--) {
                String entry = logs.get(i);
                Mission mission = missions.stream()
                        .filter(item -> entry.contains(item.getMissionId()))
                        .findFirst().orElse(null);
                String type = entry.startsWith("CANCELLED") ? "CANCELLATION"
                        : entry.contains(" refueled ") ? "REFUEL"
                        : mission != null && mission.getRescueUnit() instanceof ReliefSupplyTruck ? "SUPPLY"
                        : "RESCUE";
                model.addRow(new Object[]{
                        type,
                        mission == null ? "—" : mission.getMissionId(),
                        mission == null || mission.getDisasterZone() == null
                                ? "—" : zoneLabel(mission.getDisasterZone()),
                        mission == null || mission.getRescueUnit() == null
                                ? "—" : mission.getRescueUnit().getUnitId(),
                        mission == null ? (type.equals("CANCELLATION") ? "CANCELLED" : "RECORDED")
                                : mission.getMissionStatus().name(),
                        mission == null ? "—" : mission.getRescuedCount(),
                        mission == null ? "—" : mission.getTransportedInjuredCount(),
                        entry
                });
            }
        } else {
            for (int i = missions.size() - 1; i >= 0 && model.getRowCount() < 100; i--) {
                Mission mission = missions.get(i);
                model.addRow(new Object[]{
                        mission.getRescueUnit() instanceof ReliefSupplyTruck ? "SUPPLY" : "MISSION",
                        mission.getMissionId(),
                        mission.getDisasterZone() == null ? "—" : zoneLabel(mission.getDisasterZone()),
                        mission.getRescueUnit() == null ? "—" : mission.getRescueUnit().getUnitId(),
                        mission.getMissionStatus().name(),
                        mission.getRescuedCount(), mission.getTransportedInjuredCount(),
                        mission.getRoutingSummary()
                });
            }
        }
        java.awt.CardLayout cards = (java.awt.CardLayout) logContent.getLayout();
        cards.show(logContent, model.getRowCount() == 0 ? "empty" : "records");
    }

    private String zoneLabel(DisasterZone zone) {
        return zone.getZoneName() + " (" + zone.getZoneId() + ")";
    }

    private void dispatchHighest() {
        runDispatch("Dispatch Highest Priority", () -> {
            Mission mission = ctx.getApp().getDispatchCenter().dispatchHighestPriorityZone();
            return formatMissionConfirmation(mission);
        });
    }

    private void dispatchSelectedZone() {
        if (selectedZone == null) {
            ctx.showMessage("Select Incident", "Search for and select a disaster zone first.");
            return;
        }
        DisasterZone zone = selectedZone;
        runDispatch("Auto-Dispatch " + zone.getZoneId(), () -> {
            Mission mission = ctx.getApp().getDispatchCenter().dispatchZone(zone);
            return formatMissionConfirmation(mission);
        });
    }

    private void dispatchSpecificUnit() {
        int unitIndex = unitCombo.getSelectedIndex();
        if (selectedZone == null || unitIndex < 0 || unitIndex >= fleetUnits.size()) {
            ctx.showMessage("Selection Required", "Select both a disaster zone and a rescue unit.");
            return;
        }
        DisasterZone zone = selectedZone;
        RescueUnit unit = fleetUnits.get(unitIndex);
        runDispatch("Dispatch " + unit.getUnitId() + " -> " + zone.getZoneId(), () -> {
            Mission mission = ctx.getApp().getDispatchCenter().dispatchSpecificUnit(zone, unit);
            return formatMissionConfirmation(mission);
        });
    }

    private String formatMissionConfirmation(Mission mission) {
        String zoneName = mission.getDisasterZone() == null
                ? "Unknown incident"
                : zoneLabel(mission.getDisasterZone());
        String unitId = mission.getRescueUnit() == null ? "Not assigned" : mission.getRescueUnit().getUnitId();
        String summary = String.format("Mission %s\nIncident: %s\nRescue team: %s\nStatus: %s\n"
                        + "People rescued: %d\nInjured patients transported: %d",
                mission.getMissionId(), zoneName, unitId, mission.getMissionStatus(),
                mission.getRescuedCount(), mission.getTransportedInjuredCount());
        if (mission.getMissionStatus() != com.sdrs.enums.MissionStatus.ON_HOLD) {
            return summary;
        }

        String requirement;
        try {
            requirement = ctx.getApp().getDispatchCenter()
                    .getMissionRestockPlan(mission.getMissionId()).toDisplayText();
        } catch (HospitalCapacityExceededException | ShelterCapacityExceededException
                 | InsufficientFuelException | NoUnitAvailableException | IllegalStateException e) {
            requirement = e.getMessage();
        }
        return summary + "\n\n" + requirement
                + "\nThe rescue team will automatically dispatch again as soon as the required resources and capacity are available.";
    }

    private void dispatchSupplyTruckDialog() {
        if (selectedZone == null) {
            ctx.showMessage("Select Incident", "Search for and select a target zone first.");
            return;
        }
        DisasterZone zone = selectedZone;
        JSpinner foodSpin = new JSpinner(new SpinnerNumberModel(40, 1, 1000, 10));
        JSpinner tentSpin = new JSpinner(new SpinnerNumberModel(10, 0, 200, 5));
        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        PanelSupport.addGridRow(form, 0, "Target zone:", new JLabel(zoneLabel(zone)));
        PanelSupport.addGridRow(form, 1, "Food packs:", foodSpin);
        PanelSupport.addGridRow(form, 2, "Tents:", tentSpin);
        if (!PanelSupport.showFormDialog(ctx.getFrame(), "Dispatch Relief Supply Truck", form)) return;

        int food = (Integer) foodSpin.getValue();
        int tents = (Integer) tentSpin.getValue();
        runDispatch("Supply Truck -> " + zone.getZoneId(), () -> {
            Mission mission = ctx.getApp().getDispatchCenter().dispatchSupplyTruck(zone, food, tents);
            return "Supply mission " + mission.getMissionId() + ": " + mission.toReportEntry();
        });
    }

    private void runDispatch(String label, Callable<String> task) {
        dispatchProgress.setIndeterminate(true);
        progressCaption.setText("Executing: " + label + "...");
        final String[] resultHolder = new String[1];
        ctx.runAsync(label, "Dispatch Center", () -> {
            resultHolder[0] = task.call();
            ctx.getApp().saveData();
        }, () -> {
            dispatchProgress.setIndeterminate(false);
            dispatchProgress.setValue(100);
            progressCaption.setText("Completed: " + label);
            ctx.refreshAll();
            if (resultHolder[0] != null) {
                ctx.showMessage("Dispatch Confirmation", resultHolder[0]);
            }
        });
    }

    @Override
    public void applyTheme() {
        ThemeManager theme = ThemeManager.getInstance();
        setBackground(theme.bg());
        titleLabel.setForeground(theme.text());
        subtitleLabel.setForeground(theme.mutedText());
        controlTitle.setForeground(theme.text());
        capacityTitle.setForeground(theme.text());
        logTitle.setForeground(theme.text());
        selectedZoneName.setForeground(theme.text());
        selectedZoneDetails.setForeground(theme.mutedText());
        progressCaption.setForeground(theme.mutedText());
        theme.styleInput(unitCombo);
        logTable.applyTheme();
        hospitalMetric.applyTheme();
        shelterMetric.applyTheme();
        fleetMetric.applyTheme();
        fuelMetric.applyTheme();
        medicalMetric.applyTheme();
        reliefMetric.applyTheme();
        emptyLogLabel.setForeground(theme.mutedText());
        controlCard.repaint();
        capacityCard.repaint();
        logCard.repaint();
        repaint();
    }

    private static final class ReadinessMetric extends RoundedPanel {
        private final JLabel title = new JLabel();
        private final JLabel value = new JLabel("—");
        private final JLabel detail = new JLabel();

        private ReadinessMetric(String label) {
            super(new BorderLayout(0, 4), 10);
            setBorder(new EmptyBorder(10, 12, 10, 12));
            title.setText(label);
            title.setFont(FontManager.caption());
            value.setFont(FontManager.bodyBold());
            detail.setFont(FontManager.caption());
            add(title, BorderLayout.NORTH);
            add(value, BorderLayout.CENTER);
            add(detail, BorderLayout.SOUTH);
        }

        private void update(String metric, String explanation) {
            value.setText(metric);
            detail.setText(explanation);
        }

        private void applyTheme() {
            ThemeManager theme = ThemeManager.getInstance();
            title.setForeground(theme.mutedText());
            value.setForeground(theme.text());
            detail.setForeground(theme.mutedText());
            repaint();
        }
    }
}
