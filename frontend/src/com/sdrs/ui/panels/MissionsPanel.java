package com.sdrs.ui.panels;

import com.sdrs.engine.DispatchCenter;
import com.sdrs.enums.MissionStatus;
import com.sdrs.exceptions.HospitalCapacityExceededException;
import com.sdrs.exceptions.InsufficientFuelException;
import com.sdrs.exceptions.NoUnitAvailableException;
import com.sdrs.exceptions.ShelterCapacityExceededException;
import com.sdrs.model.Mission;
import com.sdrs.ui.components.ModernButton;
import com.sdrs.ui.components.ModernTable;
import com.sdrs.ui.components.RoundedPanel;
import com.sdrs.ui.components.SearchField;
import com.sdrs.ui.components.StatCard;
import com.sdrs.ui.components.StatusBadge;
import com.sdrs.ui.components.VectorIcons;
import com.sdrs.ui.theme.FontManager;
import com.sdrs.ui.theme.ThemeManager;
import com.sdrs.util.ValidationUtils;

import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;

 


 
public class MissionsPanel extends JPanel implements RefreshablePanel {
    private final UIContext ctx;
    private final boolean historyMode;
    private final JLabel titleLabel = new JLabel();
    private final JLabel subtitleLabel = new JLabel();

    private final StatCard totalCard;
    private final StatCard completedCard;
    private final StatCard rescuedCard;
    private final StatCard fuelCard;

    private final SearchField searchField;
    private final JComboBox<String> statusFilter = new JComboBox<>();
    private final ModernTable table;
    private final RoundedPanel tableCard = new RoundedPanel(new BorderLayout(0, 10));
    private final List<Mission> visibleMissions = new ArrayList<>();

    public MissionsPanel(UIContext ctx, boolean historyMode) {
        this.ctx = ctx;
        this.historyMode = historyMode;
        setLayout(new BorderLayout(0, 14));
        setBorder(new EmptyBorder(18, 20, 20, 20));
        setOpaque(false);

        titleLabel.setText(historyMode ? "Mission History" : "Active & Recent Missions");
        subtitleLabel.setText(historyMode
                ? "Complete historical mission archive, state timelines, and hospital/shelter routing"
                : "Mission status overview, rescue yields, unit assignments, and cancellation controls");

        statusFilter.addItem("All Statuses");
        for (MissionStatus ms : MissionStatus.values()) statusFilter.addItem(ms.name());

        ModernButton inspectBtn = new ModernButton("Mission Details & Timeline", ModernButton.Variant.PRIMARY);
        inspectBtn.addActionListener(e -> inspectSelected());

        ModernButton cancelBtn = new ModernButton("Cancel Mission", ModernButton.Variant.DANGER);
        cancelBtn.addActionListener(e -> cancelSelected());

        ModernButton resumeBtn = new ModernButton("Restock & Resume", ModernButton.Variant.SUCCESS);
        resumeBtn.setName("mission-restock-resume");
        resumeBtn.addActionListener(e -> restockAndResumeSelected());

        JPanel header = PanelSupport.createPageHeader(titleLabel, subtitleLabel, inspectBtn, cancelBtn, resumeBtn);

        ThemeManager tm = ThemeManager.getInstance();
        totalCard = new StatCard("Total Missions", VectorIcons.Kind.MISSIONS, tm.secondary(), "TRACKED", StatusBadge.Tone.INFO);
        completedCard = new StatCard("Completed Missions", VectorIcons.Kind.CHECK, tm.success(), "DONE", StatusBadge.Tone.SUCCESS);
        rescuedCard = new StatCard("Civilians Rescued", VectorIcons.Kind.USER, tm.teal(), "SAVED", StatusBadge.Tone.SUCCESS);
        fuelCard = new StatCard("Total Mission Fuel", VectorIcons.Kind.FLEET, tm.warning(), "LITERS", StatusBadge.Tone.NEUTRAL);

        JPanel statsRow = new JPanel(new GridLayout(1, 4, 14, 14));
        statsRow.setOpaque(false);
        statsRow.setPreferredSize(new Dimension(0, 132));
        statsRow.add(totalCard);
        statsRow.add(completedCard);
        statsRow.add(rescuedCard);
        statsRow.add(fuelCard);

        JPanel filterBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        filterBar.setOpaque(false);
        searchField = new SearchField("Search missions", q -> populateTable());
        statusFilter.addActionListener(e -> populateTable());
        filterBar.add(searchField);
        filterBar.add(statusFilter);

        table = new ModernTable("Mission ID", "Zone", "Unit", "Trips", "Rescued", "Injured",
                "Fuel (L)", "Destinations / Routing", "Status");
        table.getTable().setName(historyMode ? "mission-history-table" : "active-missions-table");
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

        JPanel topStack = new JPanel(new BorderLayout(0, 14));
        topStack.setOpaque(false);
        topStack.add(header, BorderLayout.NORTH);
        topStack.add(statsRow, BorderLayout.CENTER);

        add(topStack, BorderLayout.NORTH);
        add(tableCard, BorderLayout.CENTER);
        applyTheme();
    }

    @Override
    public void refreshData() {
        List<Mission> all = ctx.getApp().getDispatchCenter().getMissionHistory();
        long completed = all.stream().filter(m -> m.getMissionStatus() == MissionStatus.COMPLETED).count();
        long cancelled = all.stream().filter(m -> m.getMissionStatus() == MissionStatus.CANCELLED).count();
        long onHold = all.stream().filter(m -> m.getMissionStatus() == MissionStatus.ON_HOLD).count();
        long active = all.size() - completed - cancelled - onHold;
        int rescued = all.stream().mapToInt(Mission::getRescuedCount).sum();
        int injured = all.stream().mapToInt(Mission::getTransportedInjuredCount).sum();
        double fuel = all.stream().mapToDouble(Mission::getFuelConsumed).sum();

        totalCard.update(String.valueOf(all.size()), active + " active / " + onHold + " on hold / " + cancelled + " cancelled",
                active > 0 ? "ACTIVE" : "ARCHIVE", active > 0 ? StatusBadge.Tone.INFO : StatusBadge.Tone.NEUTRAL);
        completedCard.update(String.valueOf(completed), "missions finished", "COMPLETED", StatusBadge.Tone.SUCCESS);
        rescuedCard.update(String.valueOf(rescued), injured + " injured transported", "SAVED", StatusBadge.Tone.SUCCESS);
        fuelCard.update(String.format("%.1f L", fuel), "total mission fuel", "CONSUMED", StatusBadge.Tone.INFO);

        populateTable();
    }

    private void populateTable() {
        List<Mission> all = ctx.getApp().getDispatchCenter().getMissionHistory();
        String q = (searchField.getText() + " " + ctx.getGlobalSearch()).trim().toLowerCase();
        String sf = (String) statusFilter.getSelectedItem();

        visibleMissions.clear();
        var model = table.getModel();
        model.setRowCount(0);

        for (int i = all.size() - 1; i >= 0; i--) {
            Mission m = all.get(i);
            if (!historyMode && m.getMissionStatus() == MissionStatus.CANCELLED) continue;
            if (!"All Statuses".equals(sf) && !m.getMissionStatus().name().equals(sf)) continue;
            String zoneStr = m.getDisasterZone() != null
                    ? m.getDisasterZone().getZoneName() + " (" + m.getDisasterZone().getZoneId() + ")"
                    : "N/A";
            String unitStr = m.getRescueUnit() != null ? m.getRescueUnit().getUnitId() : "N/A";
            if (!q.isEmpty()) {
                String hay = (m.getMissionId() + " " + zoneStr + " " + unitStr + " "
                        + m.getMissionStatus() + " " + m.getRoutingSummary()).toLowerCase();
                boolean ok = true;
                for (String tok : q.split("\\s+")) {
                    if (!tok.isEmpty() && !hay.contains(tok)) {
                        ok = false;
                        break;
                    }
                }
                if (!ok) continue;
            }
            visibleMissions.add(m);
            model.addRow(new Object[]{
                    m.getMissionId(),
                    zoneStr,
                    unitStr,
                    m.getTripNumber(),
                    m.getRescuedCount(),
                    m.getTransportedInjuredCount(),
                    String.format("%.1f", m.getFuelConsumed()),
                    m.getRoutingSummary().isEmpty() ? "N/A" : m.getRoutingSummary(),
                    m.getMissionStatus().name()
            });
        }
        if (visibleMissions.isEmpty()) {
            model.addRow(new Object[]{"-", "No missions recorded", "-", "-", "-", "-", "-", "-", "EMPTY"});
        }
    }

    private Mission selectedMission() {
        int row = table.getSelectedModelRow();
        if (row < 0 || row >= visibleMissions.size()) {
            ctx.showMessage("Select Mission", "Please select a mission row first.");
            return null;
        }
        return visibleMissions.get(row);
    }

    private void inspectSelected() {
        Mission m = selectedMission();
        if (m == null) return;
        StringBuilder sb = new StringBuilder();
        sb.append("Mission ID     : ").append(m.getMissionId()).append("\n");
        sb.append("Zone           : ").append(m.getDisasterZone() != null
        ? m.getDisasterZone().getZoneName() + " (" + m.getDisasterZone().getZoneId() + ")" : "N/A").append("\n");
        sb.append("Rescue Unit    : ").append(m.getRescueUnit() != null ? m.getRescueUnit().getUnitId() : "N/A").append("\n");
        sb.append("Status         : ").append(m.getMissionStatus()).append("\n");
        sb.append("Trips          : ").append(m.getTripNumber()).append("\n");
        sb.append("Rescued        : ").append(m.getRescuedCount()).append("\n");
        sb.append("Injured Transp.: ").append(m.getTransportedInjuredCount()).append("\n");
        sb.append("Fuel Consumed  : ").append(String.format("%.2f L", m.getFuelConsumed())).append("\n");
        sb.append("Created At     : ").append(m.getCreatedAt()).append("\n");
        sb.append("Completed At   : ").append(m.getCompletedAt() == null || m.getCompletedAt().isEmpty() ? "N/A" : m.getCompletedAt()).append("\n");
        sb.append("Routing/Dest   : ").append(m.getRoutingSummary()).append("\n");
        if (m.getCancellationReason() != null) {
            sb.append("Cancel Reason  : ").append(m.getCancellationReason()).append("\n");
        }
        sb.append("\n--- STATE TRANSITION HISTORY ---\n");
        for (String step : m.getStateHistory()) {
            sb.append("  * ").append(step).append("\n");
        }
        PanelSupport.showDetailsDialog(ctx.getFrame(),
                (historyMode ? "Mission Archive - " : "Mission Details - ") + m.getMissionId(), sb.toString());
    }

    private void cancelSelected() {
        Mission m = selectedMission();
        if (m == null) return;
        JTextField reasonField = new JTextField();
        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        PanelSupport.addGridRow(form, 0, "Mission:", new JLabel(m.getMissionId() + " (" + m.getMissionStatus() + ")"));
        PanelSupport.addGridRow(form, 1, "Cancellation Reason:", reasonField);

        if (!PanelSupport.showFormDialog(ctx.getFrame(), "Cancel Mission", form)) return;

        ctx.runSync("Cancel Mission " + m.getMissionId(), "Missions", () -> {
            String reason = ValidationUtils.sanitizeText(reasonField.getText());
            if (reason.isEmpty()) throw new IllegalArgumentException("Cancellation reason is required.");
            ctx.getApp().getDispatchCenter().cancelMission(m.getMissionId(), reason);
            ctx.getApp().saveData();
        });
    }

    private void restockAndResumeSelected() {
        Mission mission = selectedMission();
        if (mission == null) return;
        if (mission.getMissionStatus() != MissionStatus.ON_HOLD) {
            ctx.showMessage("Mission Not On Hold", "Select an ON_HOLD mission to restock and resume.");
            return;
        }

        DispatchCenter dispatchCenter = ctx.getApp().getDispatchCenter();
        DispatchCenter.MissionRestockPlan plan;
        try {
            plan = dispatchCenter.getMissionRestockPlan(mission.getMissionId());
        } catch (HospitalCapacityExceededException | ShelterCapacityExceededException
                 | InsufficientFuelException | NoUnitAvailableException
                 | IllegalStateException | IllegalArgumentException e) {
            ctx.showMessage("Mission Cannot Resume", e.getMessage());
            return;
        }

        int choice = JOptionPane.showConfirmDialog(ctx.getFrame(), plan.toDisplayText(),
                "Exact Restock Required", JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (choice != JOptionPane.OK_OPTION) return;

        ctx.runSync("Restock and Resume " + mission.getMissionId(), "Missions", () -> {
            Mission resumed = dispatchCenter.restockAndResumeHeldMission(mission.getMissionId());
            if (resumed.getMissionStatus() != MissionStatus.COMPLETED) {
                throw new IllegalStateException("Mission still requires resources: " + resumed.getRoutingSummary());
            }
            ctx.getApp().saveData();
        });
    }

    @Override
    public void applyTheme() {
        ThemeManager tm = ThemeManager.getInstance();
        setBackground(tm.bg());
        titleLabel.setForeground(tm.text());
        subtitleLabel.setForeground(tm.mutedText());
        totalCard.applyTheme();
        completedCard.applyTheme();
        rescuedCard.applyTheme();
        fuelCard.applyTheme();
        searchField.applyTheme();
        tm.styleInput(statusFilter);
        statusFilter.setPreferredSize(new Dimension(155, 36));
        table.applyTheme();
        tableCard.repaint();
        repaint();
    }
}
