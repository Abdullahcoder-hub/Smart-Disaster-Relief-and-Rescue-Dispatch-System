package com.sdrs.fleet;

import com.sdrs.enums.CapacityType;
import com.sdrs.enums.TerrainType;
import com.sdrs.enums.UnitStatus;
import com.sdrs.exceptions.IncompatibleTerrainException;
import com.sdrs.exceptions.InsufficientFuelException;
import com.sdrs.exceptions.SevereWeatherGroundException;
import com.sdrs.exceptions.UnitUnderMaintenanceException;
import com.sdrs.model.DisasterZone;

public class CardiacMedicalUnit extends RescueUnit {
    private int traumaKits;

    public CardiacMedicalUnit(String unitId, double fuelLevel, double maxFuelCapacity,
                              double fuelConsumptionPerKm, double speedKmh, int capacity,
                              String currentLocation, boolean maintenanceStatus, int traumaKits) {
        super(unitId, fuelLevel, maxFuelCapacity, fuelConsumptionPerKm, speedKmh, capacity,
                CapacityType.PATIENT, currentLocation, maintenanceStatus);
        this.traumaKits = Math.max(0, traumaKits);
    }

    @Override
    public boolean canOperateInTerrain(TerrainType terrain) {
        return terrain == TerrainType.URBAN || terrain == TerrainType.HIGHWAY || terrain == TerrainType.COASTAL;
    }

    @Override
    public void deploy(DisasterZone zone)
            throws IncompatibleTerrainException, SevereWeatherGroundException,
            InsufficientFuelException, UnitUnderMaintenanceException {
        validateDeploymentPreconditions(zone);
        changeStatus(UnitStatus.EN_ROUTE);
        setCurrentLocation("En route to " + zone.getZoneId() + " (Critical Medical Triage)");
    }

    public void useTraumaKits(int count) {
        if (count > 0) {
            traumaKits = Math.max(0, traumaKits - count);
        }
    }

    public int getTraumaKits() { return traumaKits; }
    public void restockTraumaKits(int count) { if (count > 0) traumaKits += count; }
}
