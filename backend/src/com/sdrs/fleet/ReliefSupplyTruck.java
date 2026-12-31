package com.sdrs.fleet;

import com.sdrs.enums.CapacityType;
import com.sdrs.enums.TerrainType;
import com.sdrs.enums.UnitStatus;
import com.sdrs.exceptions.IncompatibleTerrainException;
import com.sdrs.exceptions.InsufficientFuelException;
import com.sdrs.exceptions.SevereWeatherGroundException;
import com.sdrs.exceptions.UnitUnderMaintenanceException;
import com.sdrs.model.DisasterZone;

public class ReliefSupplyTruck extends RescueUnit {
    private int foodLoadPacks;
    private int tentLoadCount;

    public ReliefSupplyTruck(String unitId, double fuelLevel, double maxFuelCapacity,
                             double fuelConsumptionPerKm, double speedKmh, int cargoCapacityKg,
                             String currentLocation, boolean maintenanceStatus) {
        super(unitId, fuelLevel, maxFuelCapacity, fuelConsumptionPerKm, speedKmh, cargoCapacityKg,
                CapacityType.CARGO_KG, currentLocation, maintenanceStatus);
    }

    @Override
    public boolean canOperateInTerrain(TerrainType terrain) {
        return terrain == TerrainType.URBAN || terrain == TerrainType.HIGHWAY || terrain == TerrainType.COASTAL;
    }

    @Override
    public boolean isPassengerCapable() {
        return false; 
    }

    @Override
    public void deploy(DisasterZone zone)
            throws IncompatibleTerrainException, SevereWeatherGroundException,
            InsufficientFuelException, UnitUnderMaintenanceException {
        validateDeploymentPreconditions(zone);
        changeStatus(UnitStatus.EN_ROUTE);
        setCurrentLocation("Delivering relief cargo to " + zone.getZoneId());
    }

    public void loadSupplies(int foodPacks, int tents) {
        this.foodLoadPacks = Math.max(0, foodPacks);
        this.tentLoadCount = Math.max(0, tents);
    }

    public int getFoodLoadPacks() { return foodLoadPacks; }
    public int getTentLoadCount() { return tentLoadCount; }
}
