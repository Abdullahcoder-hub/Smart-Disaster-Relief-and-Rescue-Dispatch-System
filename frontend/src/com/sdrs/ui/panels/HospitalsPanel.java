package com.sdrs.ui.panels;

import com.sdrs.enums.BedType;
import com.sdrs.model.Hospital;
import com.sdrs.ui.components.ModernButton;
import com.sdrs.ui.components.ModernTable;
import com.sdrs.ui.components.ProgressCard;
import com.sdrs.ui.components.RoundedPanel;
import com.sdrs.ui.theme.FontManager;
import com.sdrs.ui.theme.ThemeManager;

import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;

 


 
public class HospitalsPanel extends JPanel implements RefreshablePanel {
    private final UIContext ctx;
    private final JLabel titleLabel = new JLabel("Hospitals & Critical Care");
    private final JLabel subtitleLabel = new JLabel("Hospital bed availability, ICU/Trauma capacity, and patient discharge management");

    private final JPanel cardsGrid = new JPanel(new GridLayout(1, 3, 14, 14));
    private final ModernTable table;
    private final RoundedPanel tableCard = new RoundedPanel(new BorderLayout(0, 10));
    private final JLabel tableTitle = new JLabel("Hospital Bed Allocation Matrix");
    private final List<ProgressCard> hospitalCards = new ArrayList<>();

    public HospitalsPanel(UIContext ctx) {
        this.ctx = ctx;
        setLayout(new BorderLayout(0, 14));
        setBorder(new EmptyBorder(18, 20, 20, 20));
        setOpaque(false);

        ModernButton releaseBtn = new ModernButton("Release / Discharge Beds", ModernButton.Variant.PRIMARY);
        releaseBtn.addActionListener(e -> releaseBedsDialog());

        ModernButton detailsBtn = new ModernButton("Hospital Details", ModernButton.Variant.OUTLINE);
        detailsBtn.addActionListener(e -> inspectSelected());
        ModernButton addBtn = new ModernButton("Add Hospital", ModernButton.Variant.SUCCESS);
        addBtn.setName("hospital-add");
        addBtn.addActionListener(e -> addHospitalDialog());
        ModernButton removeBtn = new ModernButton("Remove Selected", ModernButton.Variant.DANGER);
        removeBtn.setName("hospital-remove");
        removeBtn.addActionListener(e -> removeSelectedHospital());

        JPanel header = PanelSupport.createPageHeader(titleLabel, subtitleLabel,
                detailsBtn, releaseBtn, addBtn, removeBtn);

        cardsGrid.setOpaque(false);
        cardsGrid.setPreferredSize(new Dimension(0, 118));

        table = new ModernTable("Hospital ID", "Name", "Location", "Distance (km)",
                "General (Avail/Tot)", "Trauma (Avail/Tot)", "ICU (Avail/Tot)", "Occupancy %");
        table.getTable().setName("hospital-allocation-table");
        table.setProgressColumn(7);
        table.getTable().setAutoResizeMode(javax.swing.JTable.AUTO_RESIZE_OFF);
        int[] columnWidths = {115, 230, 150, 100, 145, 145, 125, 125};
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
        List<Hospital> hospitals = ctx.getApp().getHospitals();

        cardsGrid.removeAll();
        hospitalCards.clear();
        cardsGrid.setLayout(new GridLayout(1, Math.max(1, Math.min(4, hospitals.size())), 14, 14));
        for (Hospital h : hospitals) {
            int total = Math.max(1, h.getTotalCapacity());
            int occupied = h.getTotalCapacity() - h.getTotalAvailableCapacity();
            double ratio = (double) occupied / total;
            ProgressCard card = new ProgressCard(h.getName());
            card.update(h.getName(),
                    occupied + " / " + h.getTotalCapacity() + " occupied",
                    String.format("ICU Free: %d/%d  |  Trauma Free: %d/%d",
                            h.getIcuBedsAvailable(), h.getIcuBedsTotal(),
                            h.getTraumaBedsAvailable(), h.getTraumaBedsTotal()),
                    ratio);
            hospitalCards.add(card);
            cardsGrid.add(card);
        }
        cardsGrid.revalidate();
        cardsGrid.repaint();

        var model = table.getModel();
        model.setRowCount(0);
        for (Hospital h : hospitals) {
            int total = Math.max(1, h.getTotalCapacity());
            int occupied = h.getTotalCapacity() - h.getTotalAvailableCapacity();
            double occPct = (occupied * 100.0) / total;
            model.addRow(new Object[]{
                    h.getHospitalId(),
                    h.getName(),
                    h.getLocation(),
                    String.format("%.1f", h.getDistanceFromBase()),
                    h.getGeneralBedsAvailable() + " / " + h.getGeneralBedsTotal(),
                    h.getTraumaBedsAvailable() + " / " + h.getTraumaBedsTotal(),
                    h.getIcuBedsAvailable() + " / " + h.getIcuBedsTotal(),
                    occPct
            });
        }
        if (hospitals.isEmpty()) {
            model.addRow(new Object[]{"-", "No hospitals registered", "-", "-", "-", "-", "-", 0.0});
        }
    }

    private void releaseBedsDialog() {
        List<Hospital> hospitals = ctx.getApp().getHospitals();
        if (hospitals.isEmpty()) return;

        int selRow = table.getSelectedModelRow();
        JComboBox<String> hospBox = new JComboBox<>(hospitals.stream()
                .map(h -> h.getHospitalId() + " - " + h.getName()).toArray(String[]::new));
        if (selRow >= 0 && selRow < hospitals.size()) hospBox.setSelectedIndex(selRow);

        JComboBox<BedType> typeBox = new JComboBox<>(BedType.values());
        JSpinner countSpin = new JSpinner(new SpinnerNumberModel(5, 1, 200, 1));

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        PanelSupport.addGridRow(form, 0, "Hospital:", hospBox);
        PanelSupport.addGridRow(form, 1, "Bed Type:", typeBox);
        PanelSupport.addGridRow(form, 2, "Beds to Release:", countSpin);

        if (!PanelSupport.showFormDialog(ctx.getFrame(), "Release Hospital Beds", form)) return;
        Hospital target = hospitals.get(hospBox.getSelectedIndex());
        BedType bedType = (BedType) typeBox.getSelectedItem();
        int count = (Integer) countSpin.getValue();

        ctx.runSync("Release " + count + " " + bedType + " beds at " + target.getHospitalId(), "Hospitals", () -> {
            target.releaseBeds(bedType, count);
            ctx.getApp().retryOnHoldMissions();
            ctx.getApp().saveData();
        });
    }

    private void inspectSelected() {
        List<Hospital> hospitals = ctx.getApp().getHospitals();
        int row = table.getSelectedModelRow();
        if (row < 0 || row >= hospitals.size()) {
            ctx.showMessage("Select Hospital", "Select a hospital row to view full details.");
            return;
        }
        Hospital h = hospitals.get(row);
        PanelSupport.showDetailsDialog(ctx.getFrame(), "Hospital Details - " + h.getHospitalId(),
                h.toReportEntry() + "\nDistance from Base: " + h.getDistanceFromBase() + " km"
                        + "\nTotal Capacity: " + h.getTotalCapacity()
                        + "\nAvailable Capacity: " + h.getTotalAvailableCapacity());
    }

    private void addHospitalDialog() {
        JTextField id = new JTextField();
        JTextField name = new JTextField();
        JTextField location = new JTextField();
        JSpinner distance = new JSpinner(new SpinnerNumberModel(10.0, 0.5, 1000.0, 0.5));
        JSpinner general = new JSpinner(new SpinnerNumberModel(50, 0, 10000, 5));
        JSpinner trauma = new JSpinner(new SpinnerNumberModel(20, 0, 10000, 5));
        JSpinner icu = new JSpinner(new SpinnerNumberModel(10, 0, 10000, 1));

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        PanelSupport.addGridRow(form, 0, "Hospital ID:", id);
        PanelSupport.addGridRow(form, 1, "Hospital Name:", name);
        PanelSupport.addGridRow(form, 2, "Location:", location);
        PanelSupport.addGridRow(form, 3, "Distance from Base (km):", distance);
        PanelSupport.addGridRow(form, 4, "General Beds:", general);
        PanelSupport.addGridRow(form, 5, "Trauma Beds:", trauma);
        PanelSupport.addGridRow(form, 6, "ICU Beds:", icu);
        if (!PanelSupport.showFormDialog(ctx.getFrame(), "Add Hospital", form)) return;

        String hospitalId = com.sdrs.util.ValidationUtils.sanitizeText(id.getText()).toUpperCase();
        String hospitalName = com.sdrs.util.ValidationUtils.sanitizeText(name.getText());
        String hospitalLocation = com.sdrs.util.ValidationUtils.sanitizeText(location.getText());
        if (hospitalId.isBlank() || hospitalName.isBlank() || hospitalLocation.isBlank()) {
            ctx.showMessage("Hospital details required", "Enter an ID, name, and location.");
            return;
        }
        int generalBeds = (Integer) general.getValue();
        int traumaBeds = (Integer) trauma.getValue();
        int icuBeds = (Integer) icu.getValue();
        double distanceKm = ((Number) distance.getValue()).doubleValue();
        ctx.runSync("Add Hospital " + hospitalId, "Hospitals", () -> {
            ctx.getApp().addHospital(new Hospital(hospitalId, hospitalName, hospitalLocation, distanceKm,
                    generalBeds, generalBeds, traumaBeds, traumaBeds, icuBeds, icuBeds));
            ctx.getApp().saveData();
        });
    }

    private void removeSelectedHospital() {
        int row = table.getSelectedModelRow();
        List<Hospital> hospitals = ctx.getApp().getHospitals();
        if (row < 0 || row >= hospitals.size()) {
            ctx.showMessage("Select Hospital", "Select a hospital row to remove.");
            return;
        }
        Hospital hospital = hospitals.get(row);
        ctx.runSync("Remove Hospital " + hospital.getHospitalId(), "Hospitals", () -> {
            ctx.getApp().removeHospital(hospital.getHospitalId());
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
        for (ProgressCard pc : hospitalCards) pc.applyTheme();
        table.applyTheme();
        tableCard.repaint();
        repaint();
    }
}
