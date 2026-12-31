package com.sdrs.service;

import com.sdrs.exceptions.InsufficientInventoryException;
import com.sdrs.fleet.RescueUnit;
import com.sdrs.model.BaseInventory;

import java.util.List;

public class InventoryService {
    private final BaseInventory inventory;

    public InventoryService(BaseInventory inventory) {
        this.inventory = inventory;
    }

    public double refuelUnitFromBase(RescueUnit unit, String operationKey) throws InsufficientInventoryException {
        double needed = unit.getMaxFuelCapacity() - unit.getFuelLevel();
        if (needed <= 0.01) {
            return 0.0;
        }
        double available = inventory.getCentralFuel();
        if (available <= 0) {
            throw new InsufficientInventoryException("Central fuel reserve is empty.");
        }
        double toTransfer = Math.min(needed, available);
        inventory.consumeFuel(toTransfer, operationKey);
        unit.refuelDirect(toTransfer);
        return toTransfer;
    }

    public void deductMissionFuelFromCentral(double liters, String operationKey) throws InsufficientInventoryException {
        inventory.consumeFuel(liters, operationKey);
    }

    public void issueMissionSupplies(int foodRations, int medicalKits, int tents, int rescueEquipment, String missionKey)
            throws InsufficientInventoryException {
        if (foodRations > inventory.getFoodRations()) {
            throw new InsufficientInventoryException("Insufficient food rations for mission " + missionKey);
        }
        if (medicalKits > inventory.getMedicalKits()) {
            throw new InsufficientInventoryException("Insufficient medical kits for mission " + missionKey);
        }
        if (tents > inventory.getTents()) {
            throw new InsufficientInventoryException("Insufficient tents for mission " + missionKey);
        }
        if (rescueEquipment > inventory.getRescueEquipment()) {
            throw new InsufficientInventoryException("Insufficient rescue equipment for mission " + missionKey);
        }
        inventory.consumeFoodRations(foodRations, missionKey + ":FOOD");
        inventory.consumeMedicalKits(medicalKits, missionKey + ":MED");
        inventory.consumeTents(tents, missionKey + ":TENT");
        inventory.consumeRescueEquipment(rescueEquipment, missionKey + ":EQ");
    }

    public void restockForMission(double fuelLiters, int foodRations, int medicalKits, String missionKey)
            throws InsufficientInventoryException {
        if (!Double.isFinite(fuelLiters) || fuelLiters < 0 || foodRations < 0 || medicalKits < 0) {
            throw new IllegalArgumentException("Mission restock amounts must be finite and non-negative.");
        }
        if (fuelLiters > inventory.getMaxFuelCapacity() - inventory.getCentralFuel() + 0.000001) {
            throw new InsufficientInventoryException(String.format(
                    "Mission %s needs %.1f L of fuel, but base storage has room for only %.1f L. "
                            + "Increase base fuel storage capacity.",
                    missionKey, fuelLiters, inventory.getMaxFuelCapacity() - inventory.getCentralFuel()));
        }
        if (foodRations > inventory.getMaxFoodRations() - inventory.getFoodRations()) {
            throw new InsufficientInventoryException(String.format(
                    "Mission %s needs %d food rations, but base storage has room for only %d. "
                            + "Increase food storage capacity.",
                    missionKey, foodRations, inventory.getMaxFoodRations() - inventory.getFoodRations()));
        }
        if (medicalKits > inventory.getMaxMedicalKits() - inventory.getMedicalKits()) {
            throw new InsufficientInventoryException(String.format(
                    "Mission %s needs %d medical kits, but base storage has room for only %d. "
                            + "Increase medical-kit storage capacity.",
                    missionKey, medicalKits, inventory.getMaxMedicalKits() - inventory.getMedicalKits()));
        }

        if (fuelLiters > 0) inventory.restockFuel(fuelLiters);
        if (foodRations > 0) inventory.restockFoodRations(foodRations);
        if (medicalKits > 0) inventory.restockMedicalKits(medicalKits);
    }

    public void rollbackMissionSupplies(int foodRations, int medicalKits, int tents, int rescueEquipment, String missionKey) {
        inventory.rollbackFoodRations(foodRations, missionKey + ":FOOD");
        inventory.rollbackMedicalKits(medicalKits, missionKey + ":MED");
        inventory.rollbackTents(tents, missionKey + ":TENT");
        inventory.rollbackRescueEquipment(rescueEquipment, missionKey + ":EQ");
    }

    public List<String> getLowStockWarnings() {
        return inventory.getLowStockWarnings();
    }

    public BaseInventory getInventory() {
        return inventory;
    }
}
