package com.sdrs.ui.panels;

import com.sdrs.model.BaseInventory;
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
import javax.swing.SpinnerNumberModel;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.util.List;
import java.util.UUID;


public class InventoryPanel extends JPanel implements RefreshablePanel {
    private final UIContext ctx;
    private final JLabel titleLabel = new JLabel("Base Inventory");
    private final JLabel subtitleLabel = new JLabel("Central logistics reserve, low-stock threshold alerts (<20%), and restock controls");

    private final ProgressCard fuelCard = new ProgressCard("Central Fuel");
    private final ProgressCard foodCard = new ProgressCard("Food Rations");
    private final ProgressCard medCard = new ProgressCard("Medical Kits");
    private final ProgressCard tentsCard = new ProgressCard("Relief Tents");
    private final ProgressCard equipCard = new ProgressCard("Rescue Equipment");

    private final ModernTable table;
    private final RoundedPanel tableCard = new RoundedPanel(new BorderLayout(0, 10));
    private final JLabel tableTitle = new JLabel("Resource Stock & Consumption Summary");

    public InventoryPanel(UIContext ctx) {
        this.ctx = ctx;
        setLayout(new BorderLayout(0, 14));
        setBorder(new EmptyBorder(18, 20, 20, 20));
        setOpaque(false);

        fuelCard.setInvertAlertThreshold(true);
        foodCard.setInvertAlertThreshold(true);
        medCard.setInvertAlertThreshold(true);
        tentsCard.setInvertAlertThreshold(true);
        equipCard.setInvertAlertThreshold(true);

        ModernButton restockBtn = new ModernButton("Restock Supplies", ModernButton.Variant.PRIMARY);
        restockBtn.addActionListener(e -> restockDialog());
        ModernButton consumeBtn = new ModernButton("Decrease Stock", ModernButton.Variant.DANGER);
        consumeBtn.setName("inventory-decrease-stock");
        consumeBtn.addActionListener(e -> consumeDialog());

        ModernButton limitsBtn = new ModernButton("Set Capacity Limits", ModernButton.Variant.OUTLINE);
        limitsBtn.setName("inventory-set-limits");
        limitsBtn.addActionListener(e -> limitsDialog());

        ModernButton logBtn = new ModernButton("Consumption Log", ModernButton.Variant.OUTLINE);
        logBtn.addActionListener(e -> {
            List<String> logs = ctx.getApp().getInventory().getConsumptionLog();
            PanelSupport.showDetailsDialog(ctx.getFrame(), "Inventory Consumption Log",
                    logs.isEmpty() ? "No inventory transactions in this session yet." : String.join("\n", logs));
        });

        JPanel header = PanelSupport.createPageHeader(titleLabel, subtitleLabel, logBtn, limitsBtn, restockBtn, consumeBtn);

        JPanel cardsRow = new JPanel(new GridLayout(1, 5, 12, 12));
        cardsRow.setOpaque(false);
        cardsRow.setPreferredSize(new Dimension(0, 114));
        cardsRow.add(fuelCard);
        cardsRow.add(foodCard);
        cardsRow.add(medCard);
        cardsRow.add(tentsCard);
        cardsRow.add(equipCard);

        table = new ModernTable("Category", "Resource", "Available", "Max Capacity", "Minimum Alert",
                "Total Consumed", "Stock %", "Status");
        table.setProgressColumn(6);
        table.setStatusBadgeColumn(7);

        tableCard.setBorder(new EmptyBorder(14, 16, 14, 16));
        tableTitle.setFont(FontManager.h3());
        tableCard.add(tableTitle, BorderLayout.NORTH);
        tableCard.add(table, BorderLayout.CENTER);

        JPanel topStack = new JPanel(new BorderLayout(0, 14));
        topStack.setOpaque(false);
        topStack.add(header, BorderLayout.NORTH);
        topStack.add(cardsRow, BorderLayout.CENTER);

        add(topStack, BorderLayout.NORTH);
        add(tableCard, BorderLayout.CENTER);
        applyTheme();
    }

    @Override
    public void refreshData() {
        BaseInventory inv = ctx.getApp().getInventory();

        updateCard(fuelCard, "Central Fuel", inv.getCentralFuel(), inv.getMaxFuelCapacity(), "L", inv.getTotalFuelConsumed());
        updateCard(foodCard, "Food Rations", inv.getFoodRations(), inv.getMaxFoodRations(), "packs", inv.getTotalFoodConsumed());
        updateCard(medCard, "Medical Kits", inv.getMedicalKits(), inv.getMaxMedicalKits(), "kits", inv.getTotalMedicalKitsConsumed());
        updateCard(tentsCard, "Relief Tents", inv.getTents(), inv.getMaxTents(), "tents", inv.getTotalTentsConsumed());
        updateCard(equipCard, "Rescue Equip.", inv.getRescueEquipment(), inv.getMaxRescueEquipment(), "sets", inv.getTotalEquipmentConsumed());

        var model = table.getModel();
        model.setRowCount(0);
        addRow(model, "Energy", "Central Fuel Reserve (L)", inv.getCentralFuel(), inv.getMaxFuelCapacity(),
                inv.getMinimumFuelLevel(), inv.getTotalFuelConsumed());
        addRow(model, "Subsistence", "Food Rations", inv.getFoodRations(), inv.getMaxFoodRations(),
                inv.getMinimumFoodRations(), inv.getTotalFoodConsumed());
        addRow(model, "Medical", "Medical Trauma Kits", inv.getMedicalKits(), inv.getMaxMedicalKits(),
                inv.getMinimumMedicalKits(), inv.getTotalMedicalKitsConsumed());
        addRow(model, "Shelter", "Emergency Relief Tents", inv.getTents(), inv.getMaxTents(),
                inv.getMinimumTents(), inv.getTotalTentsConsumed());
        addRow(model, "Hardware", "Heavy Rescue Equipment", inv.getRescueEquipment(), inv.getMaxRescueEquipment(),
                inv.getMinimumRescueEquipment(), inv.getTotalEquipmentConsumed());
    }

    private void updateCard(ProgressCard card, String title, double avail, double max, String unit, double consumed) {
        double ratio = max > 0 ? avail / max : 0.0;
        String availStr = unit.equals("L") ? String.format("%.1f / %.0f %s", avail, max, unit)
                : String.format("%d / %d %s", Math.round(avail), Math.round(max), unit);
        String subStr = unit.equals("L") ? String.format("Used: %.1f L", consumed)
                : String.format("Used: %d", Math.round(consumed));
        card.update(title, availStr, subStr, ratio);
    }

    private void addRow(javax.swing.table.DefaultTableModel model, String category, String name,
                        double avail, double max, double minimum, double consumed) {
        double pct = max > 0 ? (avail * 100.0) / max : 0.0;
        String status = avail < minimum ? "LOW_STOCK" : (pct < 45.0 ? "WARNING" : "OK");
        model.addRow(new Object[]{
                category,
                name,
                (avail == Math.floor(avail)) ? String.valueOf((long) avail) : String.format("%.1f", avail),
                (max == Math.floor(max)) ? String.valueOf((long) max) : String.format("%.1f", max),
                (minimum == Math.floor(minimum)) ? String.valueOf((long) minimum) : String.format("%.1f", minimum),
                (consumed == Math.floor(consumed)) ? String.valueOf((long) consumed) : String.format("%.1f", consumed),
                pct,
                status
        });
    }

    private void limitsDialog() {
        BaseInventory inv = ctx.getApp().getInventory();
        JSpinner fuelMax = new JSpinner(new SpinnerNumberModel(inv.getMaxFuelCapacity(), 100.0, 1000000.0, 100.0));
        JSpinner fuelMin = new JSpinner(new SpinnerNumberModel(inv.getMinimumFuelLevel(), 0.0, 1000000.0, 100.0));
        JSpinner foodMax = new JSpinner(new SpinnerNumberModel(inv.getMaxFoodRations(), 10, 1000000, 100));
        JSpinner foodMin = new JSpinner(new SpinnerNumberModel(inv.getMinimumFoodRations(), 0, 1000000, 100));
        JSpinner medMax = new JSpinner(new SpinnerNumberModel(inv.getMaxMedicalKits(), 10, 1000000, 100));
        JSpinner medMin = new JSpinner(new SpinnerNumberModel(inv.getMinimumMedicalKits(), 0, 1000000, 100));
        JSpinner tentMax = new JSpinner(new SpinnerNumberModel(inv.getMaxTents(), 10, 1000000, 100));
        JSpinner tentMin = new JSpinner(new SpinnerNumberModel(inv.getMinimumTents(), 0, 1000000, 100));
        JSpinner equipmentMax = new JSpinner(new SpinnerNumberModel(inv.getMaxRescueEquipment(), 5, 1000000, 100));
        JSpinner equipmentMin = new JSpinner(new SpinnerNumberModel(inv.getMinimumRescueEquipment(), 0, 1000000, 100));

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        PanelSupport.addGridRow(form, 0, "Fuel Maximum (L):", fuelMax);
        PanelSupport.addGridRow(form, 1, "Fuel Minimum Alert (L):", fuelMin);
        PanelSupport.addGridRow(form, 2, "Food Maximum:", foodMax);
        PanelSupport.addGridRow(form, 3, "Food Minimum Alert:", foodMin);
        PanelSupport.addGridRow(form, 4, "Medical Kits Maximum:", medMax);
        PanelSupport.addGridRow(form, 5, "Medical Kits Minimum Alert:", medMin);
        PanelSupport.addGridRow(form, 6, "Tents Maximum:", tentMax);
        PanelSupport.addGridRow(form, 7, "Tents Minimum Alert:", tentMin);
        PanelSupport.addGridRow(form, 8, "Rescue Equipment Maximum:", equipmentMax);
        PanelSupport.addGridRow(form, 9, "Rescue Equipment Minimum Alert:", equipmentMin);

        if (!PanelSupport.showFormDialog(ctx.getFrame(), "Set Inventory Capacity Limits", form)) return;

        double newFuelMax = ((Number) fuelMax.getValue()).doubleValue();
        double newFuelMin = ((Number) fuelMin.getValue()).doubleValue();
        int newFoodMax = (Integer) foodMax.getValue();
        int newFoodMin = (Integer) foodMin.getValue();
        int newMedMax = (Integer) medMax.getValue();
        int newMedMin = (Integer) medMin.getValue();
        int newTentMax = (Integer) tentMax.getValue();
        int newTentMin = (Integer) tentMin.getValue();
        int newEquipmentMax = (Integer) equipmentMax.getValue();
        int newEquipmentMin = (Integer) equipmentMin.getValue();

        ctx.runSync("Set Inventory Capacity Limits", "Base Inventory", () -> {
            BaseInventory inventory = ctx.getApp().getInventory();
            inventory.setFuelLimits(newFuelMax, newFuelMin);
            inventory.setFoodLimits(newFoodMax, newFoodMin);
            inventory.setMedicalLimits(newMedMax, newMedMin);
            inventory.setTentLimits(newTentMax, newTentMin);
            inventory.setEquipmentLimits(newEquipmentMax, newEquipmentMin);
            ctx.getApp().saveData();
        });
    }

    private void restockDialog() {
        JSpinner fuelSpin = new JSpinner(new SpinnerNumberModel(0.0, 0.0, 1000000.0, 100.0));
        JSpinner foodSpin = new JSpinner(new SpinnerNumberModel(0, 0, 1000000, 100));
        JSpinner medicalSpin = new JSpinner(new SpinnerNumberModel(0, 0, 1000000, 100));
        JSpinner tentsSpin = new JSpinner(new SpinnerNumberModel(0, 0, 1000000, 100));
        JSpinner equipmentSpin = new JSpinner(new SpinnerNumberModel(0, 0, 1000000, 100));
        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        PanelSupport.addGridRow(form, 0, "Fuel to Add (L):", fuelSpin);
        PanelSupport.addGridRow(form, 1, "Food Rations to Add:", foodSpin);
        PanelSupport.addGridRow(form, 2, "Medical Kits to Add:", medicalSpin);
        PanelSupport.addGridRow(form, 3, "Tents to Add:", tentsSpin);
        PanelSupport.addGridRow(form, 4, "Rescue Equipment to Add:", equipmentSpin);

        if (!PanelSupport.showFormDialog(ctx.getFrame(), "Restock Base Inventory", form)) return;

        double fuel = ((Number) fuelSpin.getValue()).doubleValue();
        int food = (Integer) foodSpin.getValue();
        int medical = (Integer) medicalSpin.getValue();
        int tents = (Integer) tentsSpin.getValue();
        int equipment = (Integer) equipmentSpin.getValue();
        if (fuel == 0 && food == 0 && medical == 0 && tents == 0 && equipment == 0) {
            ctx.showMessage("No Supplies Added", "Enter a quantity for at least one supply item.");
            return;
        }

        ctx.runSync("Restock Multiple Supplies", "Base Inventory", () -> {
            BaseInventory inv = ctx.getApp().getInventory();
            if (fuel > 0) inv.restockFuel(fuel);
            if (food > 0) inv.restockFoodRations(food);
            if (medical > 0) inv.restockMedicalKits(medical);
            if (tents > 0) inv.restockTents(tents);
            if (equipment > 0) inv.restockRescueEquipment(equipment);
            ctx.getApp().retryOnHoldMissions();
            ctx.getApp().saveData();
        });
    }

    private void consumeDialog() {
        String[] items = {"Fuel", "Food rations", "Medical kits", "Tents", "Rescue equipment"};
        JComboBox<String> itemBox = new JComboBox<>(items);
        JSpinner amountSpin = new JSpinner(new SpinnerNumberModel(10, 1, 10000, 1));
        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        PanelSupport.addGridRow(form, 0, "Supply Item:", itemBox);
        PanelSupport.addGridRow(form, 1, "Quantity to Remove:", amountSpin);
        if (!PanelSupport.showFormDialog(ctx.getFrame(), "Decrease Base Inventory", form)) return;

        String item = (String) itemBox.getSelectedItem();
        int amount = (Integer) amountSpin.getValue();
        String reasonKey = "MANUAL_CONSUMPTION:" + item + ":" + UUID.randomUUID();
        ctx.runSync("Decrease " + item + " (-" + amount + ")", "Base Inventory", () -> {
            BaseInventory inv = ctx.getApp().getInventory();
            switch (item) {
                case "Fuel" -> inv.consumeFuel(amount, reasonKey);
                case "Food rations" -> inv.consumeFoodRations(amount, reasonKey);
                case "Medical kits" -> inv.consumeMedicalKits(amount, reasonKey);
                case "Tents" -> inv.consumeTents(amount, reasonKey);
                case "Rescue equipment" -> inv.consumeRescueEquipment(amount, reasonKey);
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
        tableTitle.setForeground(tm.text());
        fuelCard.applyTheme();
        foodCard.applyTheme();
        medCard.applyTheme();
        tentsCard.applyTheme();
        equipCard.applyTheme();
        table.applyTheme();
        tableCard.repaint();
        repaint();
    }
}
