package com.sdrs.model;

import com.sdrs.exceptions.InsufficientInventoryException;
import com.sdrs.interfaces.Reportable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class BaseInventory implements Reportable {
    private double centralFuel;
    private double maxFuelCapacity;
    private int foodRations;
    private int maxFoodRations;
    private int medicalKits;
    private int maxMedicalKits;
    private int tents;
    private int maxTents;
    private int rescueEquipment;
    private int maxRescueEquipment;

    private double minimumFuelLevel;
    private int minimumFoodRations;
    private int minimumMedicalKits;
    private int minimumTents;
    private int minimumRescueEquipment;

    private double totalFuelConsumed;
    private int totalFoodConsumed;
    private int totalMedicalKitsConsumed;
    private int totalTentsConsumed;
    private int totalEquipmentConsumed;

    private final Set<String> processedDeductionKeys = new HashSet<>();
    private final List<String> consumptionLog = new ArrayList<>();

    public BaseInventory(double centralFuel, double maxFuelCapacity,
                         int foodRations, int maxFoodRations,
                         int medicalKits, int maxMedicalKits,
                         int tents, int maxTents,
                         int rescueEquipment, int maxRescueEquipment) {
        this.maxFuelCapacity = Math.max(100.0, maxFuelCapacity);
        this.centralFuel = Math.max(0.0, Math.min(centralFuel, this.maxFuelCapacity));
        this.maxFoodRations = Math.max(10, maxFoodRations);
        this.foodRations = Math.max(0, Math.min(foodRations, this.maxFoodRations));
        this.maxMedicalKits = Math.max(10, maxMedicalKits);
        this.medicalKits = Math.max(0, Math.min(medicalKits, this.maxMedicalKits));
        this.maxTents = Math.max(10, maxTents);
        this.tents = Math.max(0, Math.min(tents, this.maxTents));
        this.maxRescueEquipment = Math.max(5, maxRescueEquipment);
        this.rescueEquipment = Math.max(0, Math.min(rescueEquipment, this.maxRescueEquipment));
        this.minimumFuelLevel = this.maxFuelCapacity * 0.20;
        this.minimumFoodRations = (int) Math.ceil(this.maxFoodRations * 0.20);
        this.minimumMedicalKits = (int) Math.ceil(this.maxMedicalKits * 0.20);
        this.minimumTents = (int) Math.ceil(this.maxTents * 0.20);
        this.minimumRescueEquipment = (int) Math.ceil(this.maxRescueEquipment * 0.20);
    }

    public boolean markDeductionKey(String key) {
        if (key == null || key.isBlank()) return true;
        return processedDeductionKeys.add(key);
    }

    public void consumeFuel(double liters, String reasonKey) throws InsufficientInventoryException {
        if (liters < 0) throw new IllegalArgumentException("Fuel consumption cannot be negative.");
        if (liters == 0) return;
        if (reasonKey != null && processedDeductionKeys.contains(reasonKey)) return;
        if (centralFuel < liters) {
            throw new InsufficientInventoryException(String.format("Insufficient central fuel: need %.1f L, available %.1f L", liters, centralFuel));
        }
        centralFuel -= liters;
        totalFuelConsumed += liters;
        if (reasonKey != null) processedDeductionKeys.add(reasonKey);
        consumptionLog.add(String.format("FUEL -%.1f L [%s]", liters, reasonKey == null ? "OP" : reasonKey));
    }

    public void consumeFoodRations(int count, String reasonKey) throws InsufficientInventoryException {
        if (count < 0) throw new IllegalArgumentException("Food rations count cannot be negative.");
        if (count == 0) return;
        if (reasonKey != null && processedDeductionKeys.contains(reasonKey)) return;
        if (foodRations < count) {
            throw new InsufficientInventoryException("Insufficient food rations: need " + count + ", available " + foodRations);
        }
        foodRations -= count;
        totalFoodConsumed += count;
        if (reasonKey != null) processedDeductionKeys.add(reasonKey);
        consumptionLog.add("FOOD -" + count + " [" + (reasonKey == null ? "OP" : reasonKey) + "]");
    }

    public void consumeMedicalKits(int count, String reasonKey) throws InsufficientInventoryException {
        if (count < 0) throw new IllegalArgumentException("Medical kits count cannot be negative.");
        if (count == 0) return;
        if (reasonKey != null && processedDeductionKeys.contains(reasonKey)) return;
        if (medicalKits < count) {
            throw new InsufficientInventoryException("Insufficient medical kits: need " + count + ", available " + medicalKits);
        }
        medicalKits -= count;
        totalMedicalKitsConsumed += count;
        if (reasonKey != null) processedDeductionKeys.add(reasonKey);
        consumptionLog.add("MEDICAL_KITS -" + count + " [" + (reasonKey == null ? "OP" : reasonKey) + "]");
    }

    public void consumeTents(int count, String reasonKey) throws InsufficientInventoryException {
        if (count < 0) throw new IllegalArgumentException("Tents count cannot be negative.");
        if (count == 0) return;
        if (reasonKey != null && processedDeductionKeys.contains(reasonKey)) return;
        if (tents < count) {
            throw new InsufficientInventoryException("Insufficient tents: need " + count + ", available " + tents);
        }
        tents -= count;
        totalTentsConsumed += count;
        if (reasonKey != null) processedDeductionKeys.add(reasonKey);
        consumptionLog.add("TENTS -" + count + " [" + (reasonKey == null ? "OP" : reasonKey) + "]");
    }

    public void consumeRescueEquipment(int count, String reasonKey) throws InsufficientInventoryException {
        if (count < 0) throw new IllegalArgumentException("Rescue equipment count cannot be negative.");
        if (count == 0) return;
        if (reasonKey != null && processedDeductionKeys.contains(reasonKey)) return;
        if (rescueEquipment < count) {
            throw new InsufficientInventoryException("Insufficient rescue equipment: need " + count + ", available " + rescueEquipment);
        }
        rescueEquipment -= count;
        totalEquipmentConsumed += count;
        if (reasonKey != null) processedDeductionKeys.add(reasonKey);
        consumptionLog.add("EQUIPMENT -" + count + " [" + (reasonKey == null ? "OP" : reasonKey) + "]");
    }

    public void restockFuel(double liters) {
        if (liters <= 0) throw new IllegalArgumentException("Restock amount must be positive.");
        centralFuel = Math.min(maxFuelCapacity, centralFuel + liters);
    }

    public void restockFoodRations(int count) {
        if (count <= 0) throw new IllegalArgumentException("Restock amount must be positive.");
        foodRations = Math.min(maxFoodRations, foodRations + count);
    }

    public void restockMedicalKits(int count) {
        if (count <= 0) throw new IllegalArgumentException("Restock amount must be positive.");
        medicalKits = Math.min(maxMedicalKits, medicalKits + count);
    }

    public void restockTents(int count) {
        if (count <= 0) throw new IllegalArgumentException("Restock amount must be positive.");
        tents = Math.min(maxTents, tents + count);
    }

    public void restockRescueEquipment(int count) {
        if (count <= 0) throw new IllegalArgumentException("Restock amount must be positive.");
        rescueEquipment = Math.min(maxRescueEquipment, rescueEquipment + count);
    }

    public void setFuelLimits(double maxCapacity, double minimumLevel) {
        if (!Double.isFinite(maxCapacity) || maxCapacity < 100.0) {
            throw new IllegalArgumentException("Fuel capacity must be at least 100 liters.");
        }
        if (!Double.isFinite(minimumLevel) || minimumLevel < 0 || minimumLevel > maxCapacity) {
            throw new IllegalArgumentException("Minimum fuel level must be between 0 and the maximum capacity.");
        }
        maxFuelCapacity = maxCapacity;
        minimumFuelLevel = minimumLevel;
        centralFuel = Math.min(centralFuel, maxFuelCapacity);
    }

    public void setFoodLimits(int maxCapacity, int minimumLevel) {
        setIntegerLimits("Food ration", maxCapacity, minimumLevel);
        maxFoodRations = maxCapacity;
        minimumFoodRations = minimumLevel;
        foodRations = Math.min(foodRations, maxFoodRations);
    }

    public void setMedicalLimits(int maxCapacity, int minimumLevel) {
        setIntegerLimits("Medical kit", maxCapacity, minimumLevel);
        maxMedicalKits = maxCapacity;
        minimumMedicalKits = minimumLevel;
        medicalKits = Math.min(medicalKits, maxMedicalKits);
    }

    public void setTentLimits(int maxCapacity, int minimumLevel) {
        setIntegerLimits("Tent", maxCapacity, minimumLevel);
        maxTents = maxCapacity;
        minimumTents = minimumLevel;
        tents = Math.min(tents, maxTents);
    }

    public void setEquipmentLimits(int maxCapacity, int minimumLevel) {
        if (maxCapacity < 5) {
            throw new IllegalArgumentException("Rescue equipment capacity must be at least 5.");
        }
        if (minimumLevel < 0 || minimumLevel > maxCapacity) {
            throw new IllegalArgumentException("Rescue equipment minimum level must be between 0 and the maximum capacity.");
        }
        maxRescueEquipment = maxCapacity;
        minimumRescueEquipment = minimumLevel;
        rescueEquipment = Math.min(rescueEquipment, maxRescueEquipment);
    }

    private void setIntegerLimits(String itemName, int maxCapacity, int minimumLevel) {
        if (maxCapacity < 10) {
            throw new IllegalArgumentException(itemName + " capacity must be at least 10.");
        }
        if (minimumLevel < 0 || minimumLevel > maxCapacity) {
            throw new IllegalArgumentException(itemName + " minimum level must be between 0 and the maximum capacity.");
        }
    }

    public void rollbackFuel(double liters, String reasonKey) {
        if (reasonKey != null && !processedDeductionKeys.remove(reasonKey)) return;
        if (liters <= 0) return;
        centralFuel = Math.min(maxFuelCapacity, centralFuel + liters);
        totalFuelConsumed = Math.max(0.0, totalFuelConsumed - liters);
        consumptionLog.add(String.format("ROLLBACK FUEL +%.1f L [%s]", liters, reasonKey == null ? "OP" : reasonKey));
    }

    public void rollbackFoodRations(int count, String reasonKey) {
        if (reasonKey != null && !processedDeductionKeys.remove(reasonKey)) return;
        if (count <= 0) return;
        foodRations = Math.min(maxFoodRations, foodRations + count);
        totalFoodConsumed = Math.max(0, totalFoodConsumed - count);
        consumptionLog.add("ROLLBACK FOOD +" + count + " [" + (reasonKey == null ? "OP" : reasonKey) + "]");
    }

    public void rollbackMedicalKits(int count, String reasonKey) {
        if (reasonKey != null && !processedDeductionKeys.remove(reasonKey)) return;
        if (count <= 0) return;
        medicalKits = Math.min(maxMedicalKits, medicalKits + count);
        totalMedicalKitsConsumed = Math.max(0, totalMedicalKitsConsumed - count);
        consumptionLog.add("ROLLBACK MEDICAL_KITS +" + count + " [" + (reasonKey == null ? "OP" : reasonKey) + "]");
    }

    public void rollbackTents(int count, String reasonKey) {
        if (reasonKey != null && !processedDeductionKeys.remove(reasonKey)) return;
        if (count <= 0) return;
        tents = Math.min(maxTents, tents + count);
        totalTentsConsumed = Math.max(0, totalTentsConsumed - count);
        consumptionLog.add("ROLLBACK TENTS +" + count + " [" + (reasonKey == null ? "OP" : reasonKey) + "]");
    }

    public void rollbackRescueEquipment(int count, String reasonKey) {
        if (reasonKey != null && !processedDeductionKeys.remove(reasonKey)) return;
        if (count <= 0) return;
        rescueEquipment = Math.min(maxRescueEquipment, rescueEquipment + count);
        totalEquipmentConsumed = Math.max(0, totalEquipmentConsumed - count);
        consumptionLog.add("ROLLBACK EQUIPMENT +" + count + " [" + (reasonKey == null ? "OP" : reasonKey) + "]");
    }

    public List<String> getLowStockWarnings() {
        List<String> warnings = new ArrayList<>();
        if (centralFuel < minimumFuelLevel) {
            warnings.add(String.format("LOW FUEL: %.1f / %.1f L (%.1f%%)", centralFuel, maxFuelCapacity, (centralFuel / maxFuelCapacity) * 100.0));
        }
        if (foodRations < minimumFoodRations) {
            warnings.add(String.format("LOW FOOD RATIONS: %d / %d (%.1f%%)", foodRations, maxFoodRations, (foodRations * 100.0) / maxFoodRations));
        }
        if (medicalKits < minimumMedicalKits) {
            warnings.add(String.format("LOW MEDICAL KITS: %d / %d (%.1f%%)", medicalKits, maxMedicalKits, (medicalKits * 100.0) / maxMedicalKits));
        }
        if (tents < minimumTents) {
            warnings.add(String.format("LOW TENTS: %d / %d (%.1f%%)", tents, maxTents, (tents * 100.0) / maxTents));
        }
        if (rescueEquipment < minimumRescueEquipment) {
            warnings.add(String.format("LOW RESCUE EQUIPMENT: %d / %d (%.1f%%)", rescueEquipment, maxRescueEquipment, (rescueEquipment * 100.0) / maxRescueEquipment));
        }
        return warnings;
    }

    public double getCentralFuel() { return centralFuel; }
    public double getMaxFuelCapacity() { return maxFuelCapacity; }
    public double getMinimumFuelLevel() { return minimumFuelLevel; }
    public int getFoodRations() { return foodRations; }
    public int getMaxFoodRations() { return maxFoodRations; }
    public int getMinimumFoodRations() { return minimumFoodRations; }
    public int getMedicalKits() { return medicalKits; }
    public int getMaxMedicalKits() { return maxMedicalKits; }
    public int getMinimumMedicalKits() { return minimumMedicalKits; }
    public int getTents() { return tents; }
    public int getMaxTents() { return maxTents; }
    public int getMinimumTents() { return minimumTents; }
    public int getRescueEquipment() { return rescueEquipment; }
    public int getMaxRescueEquipment() { return maxRescueEquipment; }
    public int getMinimumRescueEquipment() { return minimumRescueEquipment; }
    public double getTotalFuelConsumed() { return totalFuelConsumed; }
    public int getTotalFoodConsumed() { return totalFoodConsumed; }
    public int getTotalMedicalKitsConsumed() { return totalMedicalKitsConsumed; }
    public int getTotalTentsConsumed() { return totalTentsConsumed; }
    public int getTotalEquipmentConsumed() { return totalEquipmentConsumed; }
    public List<String> getConsumptionLog() { return List.copyOf(consumptionLog); }

    public void restoreTotals(double fuelConsumed, int foodConsumed, int medConsumed, int tentsConsumed, int eqConsumed) {
        this.totalFuelConsumed = Math.max(0.0, fuelConsumed);
        this.totalFoodConsumed = Math.max(0, foodConsumed);
        this.totalMedicalKitsConsumed = Math.max(0, medConsumed);
        this.totalTentsConsumed = Math.max(0, tentsConsumed);
        this.totalEquipmentConsumed = Math.max(0, eqConsumed);
    }

    public void restoreMinimumLevels(double fuel, int food, int medical, int tents, int equipment) {
        setFuelLimits(maxFuelCapacity, fuel);
        setFoodLimits(maxFoodRations, food);
        setMedicalLimits(maxMedicalKits, medical);
        setTentLimits(maxTents, tents);
        setEquipmentLimits(maxRescueEquipment, equipment);
    }

    @Override
    public String toReportEntry() {
        return String.format("Fuel: %.1f/%.1f L | Food: %d/%d | MedKits: %d/%d | Tents: %d/%d | Equipment: %d/%d",
                centralFuel, maxFuelCapacity, foodRations, maxFoodRations,
                medicalKits, maxMedicalKits, tents, maxTents, rescueEquipment, maxRescueEquipment);
    }
}
