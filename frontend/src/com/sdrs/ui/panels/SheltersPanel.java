package com.sdrs.ui.panels;

import com.sdrs.model.ReliefShelter;
import com.sdrs.ui.components.ModernButton;
import com.sdrs.ui.components.ModernTable;
import com.sdrs.ui.components.ProgressCard;
import com.sdrs.ui.components.RoundedPanel;
import com.sdrs.ui.theme.FontManager;
import com.sdrs.ui.theme.ThemeManager;

import javax.swing.JComboBox;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Component;
import java.text.ParseException;
import java.util.ArrayList;
import java.util.List;

 

 
public class SheltersPanel extends JPanel implements RefreshablePanel {
    private final UIContext ctx;
    private final JLabel titleLabel = new JLabel("Relief Shelters");
    private final JLabel subtitleLabel = new JLabel("Evacuee camp capacity, occupancy levels, and checkout release controls");

    private final JPanel cardsGrid = new JPanel(new GridLayout(1, 3, 14, 14));
    private final ModernTable table;
    private final RoundedPanel tableCard = new RoundedPanel(new BorderLayout(0, 10));
    private final JLabel tableTitle = new JLabel("Relief Shelter Capacity Overview");
    private final List<ProgressCard> shelterCards = new ArrayList<>();

    public SheltersPanel(UIContext ctx) {
        this.ctx = ctx;
        setLayout(new BorderLayout(0, 14));
        setBorder(new EmptyBorder(18, 20, 20, 20));
        setOpaque(false);

        ModernButton releaseBtn = new ModernButton("Release Capacity", ModernButton.Variant.PRIMARY);
        releaseBtn.setName("shelter-release-capacity");
        releaseBtn.addActionListener(e -> releaseCapacityDialog());
        ModernButton addBtn = new ModernButton("Add Shelter", ModernButton.Variant.SUCCESS);
        addBtn.setName("shelter-add");
        addBtn.addActionListener(e -> addShelterDialog());
        ModernButton removeBtn = new ModernButton("Remove Selected", ModernButton.Variant.DANGER);
        removeBtn.setName("shelter-remove");
        removeBtn.addActionListener(e -> removeSelectedShelter());

        JPanel header = PanelSupport.createPageHeader(titleLabel, subtitleLabel, releaseBtn, addBtn, removeBtn);

        cardsGrid.setOpaque(false);
        cardsGrid.setPreferredSize(new Dimension(0, 118));

        table = new ModernTable("Shelter ID", "Shelter Name", "Location", "Distance (km)",
                "Occupied", "Available", "Total Capacity", "Occupancy %", "Status");
        table.getTable().setName("shelter-capacity-table");
        table.setProgressColumn(7);
        table.setStatusBadgeColumn(8);
        table.getTable().setAutoResizeMode(javax.swing.JTable.AUTO_RESIZE_OFF);
        int[] columnWidths = {110, 220, 150, 100, 90, 90, 110, 125, 100};
        for (int i = 0; i < columnWidths.length; i++) {
            table.getTable().getColumnModel().getColumn(i).setPreferredWidth(columnWidths[i]);
        }

        tableCard.setBorder(new EmptyBorder(14, 16, 14, 16));
        tableTitle.setFont(FontManager.h3());
        tableCard.add(tableTitle, BorderLayout.NORTH);
        tableCard.add(table, BorderLayout.CENTER);

        JPanel topStack = new JPanel(new BorderLayout(0, 14));
        topStack.setOpaque(false);
        topStack.add(header, BorderLayout.NORTH);
        topStack.add(cardsGrid, BorderLayout.CENTER);

        add(topStack, BorderLayout.NORTH);
        add(tableCard, BorderLayout.CENTER);
        applyTheme();
    }

    @Override
    public void refreshData() {
        List<ReliefShelter> shelters = ctx.getApp().getShelters();

        cardsGrid.removeAll();
        shelterCards.clear();
        cardsGrid.setLayout(new GridLayout(1, Math.max(1, Math.min(4, shelters.size())), 14, 14));
        for (ReliefShelter s : shelters) {
            int total = Math.max(1, s.getTotalCapacity());
            double ratio = (double) s.getOccupiedCapacity() / total;
            ProgressCard card = new ProgressCard(s.getName());
            card.update(s.getName(),
                    s.getOccupiedCapacity() + " / " + s.getTotalCapacity(),
                    String.format("%s | Available: %d", s.getLocation(), s.getAvailableCapacity()),
                    ratio);
            shelterCards.add(card);
            cardsGrid.add(card);
        }
        cardsGrid.revalidate();
        cardsGrid.repaint();

        var model = table.getModel();
        model.setRowCount(0);
        for (ReliefShelter s : shelters) {
            int total = Math.max(1, s.getTotalCapacity());
            double occPct = (s.getOccupiedCapacity() * 100.0) / total;
            String status = s.getAvailableCapacity() == 0 ? "FULL"
                    : (occPct >= 80.0 ? "HIGH" : "ACTIVE");
            model.addRow(new Object[]{
                    s.getShelterId(),
                    s.getName(),
                    s.getLocation(),
                    String.format("%.1f", s.getDistanceFromBase()),
                    s.getOccupiedCapacity(),
                    s.getAvailableCapacity(),
                    s.getTotalCapacity(),
                    occPct,
                    status
            });
        }
        if (shelters.isEmpty()) {
            model.addRow(new Object[]{"-", "No shelters registered", "-", "-", "-", "-", "-", 0.0, "EMPTY"});
        }
    }

    private void releaseCapacityDialog() {
        List<ReliefShelter> shelters = ctx.getApp().getShelters();
        if (shelters.isEmpty()) return;

        int selRow = table.getSelectedModelRow();
        JComboBox<ReliefShelter> shBox = new JComboBox<>(shelters.toArray(new ReliefShelter[0]));
        if (selRow >= 0 && selRow < shelters.size()) shBox.setSelectedIndex(selRow);

        JSpinner countSpin = new JSpinner(new SpinnerNumberModel(1, 1, Integer.MAX_VALUE, 1));
        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        PanelSupport.addGridRow(form, 0, "Shelter:", shBox);
        shBox.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value instanceof ReliefShelter shelter) {
                    setText(shelter.getShelterId() + " - " + shelter.getName()
                            + " (Occupied: " + shelter.getOccupiedCapacity() + ")");
                }
                return this;
            }
        });
        PanelSupport.addGridRow(form, 1, "Evacuees to Release:", countSpin);

        if (!PanelSupport.showFormDialog(ctx.getFrame(), "Release Shelter Capacity", form)) return;
        ReliefShelter target = (ReliefShelter) shBox.getSelectedItem();
        if (target == null) {
            ctx.showMessage("Select Shelter", "Select a shelter to release capacity.");
            return;
        }
        int count;
        try {
            countSpin.commitEdit();
            count = (Integer) countSpin.getValue();
        } catch (ParseException | ClassCastException e) {
            ctx.showError("Invalid Release Quantity", e);
            return;
        }
        int occupiedBeforeRelease = target.getOccupiedCapacity();
        boolean[] released = {false};

        ctx.runSync("Release " + count + " capacity from " + target.getShelterId(), "Relief Shelters", () -> {
            target.releaseCapacity(count);
            ctx.getApp().retryOnHoldMissions();
            ctx.getApp().saveData();
            released[0] = true;
        });
        if (released[0]) {
            int spaceUsedAgain = Math.max(0, target.getOccupiedCapacity() - (occupiedBeforeRelease - count));
            if (spaceUsedAgain > 0) {
                ctx.showMessage("Capacity Reallocated",
                        count + " spaces were released. An on-hold mission immediately assigned "
                                + spaceUsedAgain + " evacuees; currently available: "
                                + target.getAvailableCapacity() + ".");
            }
        }
    }

    private void addShelterDialog() {
        JTextField id = new JTextField();
        JTextField name = new JTextField();
        JTextField location = new JTextField();
        JSpinner distance = new JSpinner(new SpinnerNumberModel(10.0, 0.5, 1000.0, 0.5));
        JSpinner capacity = new JSpinner(new SpinnerNumberModel(100, 1, 100000, 10));

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        PanelSupport.addGridRow(form, 0, "Shelter ID:", id);
        PanelSupport.addGridRow(form, 1, "Shelter Name:", name);
        PanelSupport.addGridRow(form, 2, "Location:", location);
        PanelSupport.addGridRow(form, 3, "Distance from Base (km):", distance);
        PanelSupport.addGridRow(form, 4, "Total Capacity:", capacity);
        if (!PanelSupport.showFormDialog(ctx.getFrame(), "Add Relief Shelter", form)) return;

        String shelterId = com.sdrs.util.ValidationUtils.sanitizeText(id.getText()).toUpperCase();
        String shelterName = com.sdrs.util.ValidationUtils.sanitizeText(name.getText());
        String shelterLocation = com.sdrs.util.ValidationUtils.sanitizeText(location.getText());
        if (shelterId.isBlank() || shelterName.isBlank() || shelterLocation.isBlank()) {
            ctx.showMessage("Shelter details required", "Enter an ID, name, and location.");
            return;
        }
        double distanceKm = ((Number) distance.getValue()).doubleValue();
        int totalCapacity = (Integer) capacity.getValue();
        ReliefShelter newShelter = new ReliefShelter(
                shelterId, shelterName, shelterLocation, distanceKm, totalCapacity, 0);
        boolean[] added = {false};
        ctx.runSync("Add Shelter " + shelterId, "Relief Shelters", () -> {
            ctx.getApp().addShelter(newShelter);
            ctx.getApp().saveData();
            added[0] = true;
        });
        if (added[0] && newShelter.getOccupiedCapacity() > 0) {
            ctx.showMessage("Shelter Added",
                    newShelter.getOccupiedCapacity() + " evacuees were assigned automatically from on-hold missions.");
        }
    }

    private void removeSelectedShelter() {
        int row = table.getSelectedModelRow();
        List<ReliefShelter> shelters = ctx.getApp().getShelters();
        if (row < 0 || row >= shelters.size()) {
            ctx.showMessage("Select Shelter", "Select a shelter row to remove.");
            return;
        }
        ReliefShelter shelter = shelters.get(row);
        ctx.runSync("Remove Shelter " + shelter.getShelterId(), "Relief Shelters", () -> {
            ctx.getApp().removeShelter(shelter.getShelterId());
            ctx.getApp().saveData();
        });
    }

    @Override
    public void applyTheme() {
        ThemeManager tm = ThemeManager.getInstance();
        setBackground(tm.bg());
        titleLabel.setForeground(tm.text());
        subtitleLabel.setForeground(tm.mutedText());
        tableTitle.setForeground(tm.text());
        for (ProgressCard pc : shelterCards) pc.applyTheme();
        table.applyTheme();
        tableCard.repaint();
        repaint();
    }
}
