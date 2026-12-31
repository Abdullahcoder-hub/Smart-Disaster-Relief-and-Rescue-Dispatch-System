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

public class ReconDroneUnit extends RescueUnit {
    private boolean thermalSensorActive;

    public ReconDroneUnit(String unitId, double fuelLevel, double maxFuelCapacity,
                          double fuelConsumptionPerKm, double speedKmh,
                          String currentLocation, boolean maintenanceStatus, boolean thermalSensorActive) {
        super(unitId, fuelLevel, maxFuelCapacity, fuelConsumptionPerKm, speedKmh, 0,
                CapacityType.RECON_ONLY, currentLocation, maintenanceStatus);
        this.thermalSensorActive = thermalSensorActive;
    }

    @Override
    public boolean canOperateInTerrain(TerrainType terrain) {
        return true; 
    }

    @Override
    public boolean canOperateInWeather(WeatherType weather) {
        return weather != WeatherType.HIGH_WIND && weather != WeatherType.STORM;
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
        setCurrentLocation("Aerial recon over " + zone.getZoneId());
    }

    public int performThermalScan(DisasterZone zone) {
        if (!thermalSensorActive || zone == null) {
            return 0;
        }
        
        return Math.max(0, zone.getTrappedCount() + (zone.getInjuredCount() / 2));
    }

    public boolean isThermalSensorActive() { return thermalSensorActive; }
    public void setThermalSensorActive(boolean thermalSensorActive) { this.thermalSensorActive = thermalSensorActive; }
}
