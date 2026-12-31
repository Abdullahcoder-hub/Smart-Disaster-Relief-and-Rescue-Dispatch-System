package com.sdrs.fleet;

import com.sdrs.enums.CapacityType;
import com.sdrs.enums.TerrainType;
import com.sdrs.enums.UnitStatus;
import com.sdrs.exceptions.IncompatibleTerrainException;
import com.sdrs.exceptions.InsufficientFuelException;
import com.sdrs.exceptions.SevereWeatherGroundException;
import com.sdrs.exceptions.UnitUnderMaintenanceException;
import com.sdrs.model.DisasterZone;

public class HeavySearchAndRescueUnit extends RescueUnit {
    private int heavyEquipmentUnits;

    public HeavySearchAndRescueUnit(String unitId, double fuelLevel, double maxFuelCapacity,
                                    double fuelConsumptionPerKm, double speedKmh, int capacity,
                                    String currentLocation, boolean maintenanceStatus, int heavyEquipmentUnits) {
        super(unitId, fuelLevel, maxFuelCapacity, fuelConsumptionPerKm, speedKmh, capacity,
                CapacityType.PASSENGER, currentLocation, maintenanceStatus);
        this.heavyEquipmentUnits = Math.max(1, heavyEquipmentUnits);
    }

    @Override
    public boolean canOperateInTerrain(TerrainType terrain) {
        return terrain == TerrainType.URBAN || terrain == TerrainType.RUBBLE
                || terrain == TerrainType.MOUNTAINOUS || terrain == TerrainType.HIGHWAY;
    }

    @Override
    public void deploy(DisasterZone zone)
            throws IncompatibleTerrainException, SevereWeatherGroundException,
            InsufficientFuelException, UnitUnderMaintenanceException {
        validateDeploymentPreconditions(zone);
        changeStatus(UnitStatus.EN_ROUTE);
        setCurrentLocation("En route to " + zone.getZoneId() + " (Heavy USAR Extraction)");
    }

    public int getHeavyEquipmentUnits() { return heavyEquipmentUnits; }
    public void setHeavyEquipmentUnits(int heavyEquipmentUnits) {
        this.heavyEquipmentUnits = Math.max(0, heavyEquipmentUnits);
    }
}
