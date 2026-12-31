package com.sdrs.fleet;

import com.sdrs.enums.CapacityType;
import com.sdrs.enums.TerrainType;
import com.sdrs.enums.UnitStatus;
import com.sdrs.enums.WeatherType;
import com.sdrs.exceptions.IncompatibleTerrainException;
import com.sdrs.exceptions.InsufficientFuelException;
import com.sdrs.exceptions.SevereWeatherGroundException;
import com.sdrs.exceptions.UnitUnderMaintenanceException;
import com.sdrs.model.DisasterZone;

public class AerialHelicopterUnit extends RescueUnit {
    private final boolean hoistEquipped;

    public AerialHelicopterUnit(String unitId, double fuelLevel, double maxFuelCapacity,
                                double fuelConsumptionPerKm, double speedKmh, int capacity,
                                String currentLocation, boolean maintenanceStatus, boolean hoistEquipped) {
        super(unitId, fuelLevel, maxFuelCapacity, fuelConsumptionPerKm, speedKmh, capacity,
                CapacityType.PASSENGER, currentLocation, maintenanceStatus);
        this.hoistEquipped = hoistEquipped;
    }

    @Override
    public boolean canOperateInTerrain(TerrainType terrain) {
        return true; 
    }

    @Override
    public boolean canOperateInWeather(WeatherType weather) {
        return weather != WeatherType.HIGH_WIND
                && weather != WeatherType.DENSE_FOG
                && weather != WeatherType.STORM;
    }

    @Override
    public void deploy(DisasterZone zone)
            throws IncompatibleTerrainException, SevereWeatherGroundException,
            InsufficientFuelException, UnitUnderMaintenanceException {
        validateDeploymentPreconditions(zone);
        changeStatus(UnitStatus.EN_ROUTE);
        setCurrentLocation("Airborne to " + zone.getZoneId() + (hoistEquipped ? " [Hoist Ready]" : ""));
    }

    public boolean isHoistEquipped() { return hoistEquipped; }
}
