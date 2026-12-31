package com.sdrs.fleet;

import com.sdrs.enums.CapacityType;
import com.sdrs.enums.TerrainType;
import com.sdrs.enums.UnitStatus;
import com.sdrs.exceptions.IncompatibleTerrainException;
import com.sdrs.exceptions.InsufficientFuelException;
import com.sdrs.exceptions.SevereWeatherGroundException;
import com.sdrs.exceptions.UnitUnderMaintenanceException;
import com.sdrs.model.DisasterZone;

public class BoatRescueUnit extends RescueUnit {
    private int lifeJackets;

    public BoatRescueUnit(String unitId, double fuelLevel, double maxFuelCapacity,
                          double fuelConsumptionPerKm, double speedKmh, int capacity,
                          String currentLocation, boolean maintenanceStatus, int lifeJackets) {
        super(unitId, fuelLevel, maxFuelCapacity, fuelConsumptionPerKm, speedKmh, capacity,
                CapacityType.PASSENGER, currentLocation, maintenanceStatus);
        this.lifeJackets = Math.max(capacity, lifeJackets);
    }

    @Override
    public boolean canOperateInTerrain(TerrainType terrain) {
        return terrain == TerrainType.FLOODED || terrain == TerrainType.COASTAL;
    }

    @Override
    public void deploy(DisasterZone zone)
            throws IncompatibleTerrainException, SevereWeatherGroundException,
            InsufficientFuelException, UnitUnderMaintenanceException {
        validateDeploymentPreconditions(zone);
        changeStatus(UnitStatus.EN_ROUTE);
        setCurrentLocation("En route to " + zone.getZoneId() + " (Deep floodwater ops)");
    }

    public int getLifeJackets() { return lifeJackets; }
    public void setLifeJackets(int lifeJackets) { this.lifeJackets = Math.max(0, lifeJackets); }
}
