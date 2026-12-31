package com.sdrs.fleet;

import com.sdrs.enums.CapacityType;
import com.sdrs.enums.TerrainType;
import com.sdrs.enums.UnitStatus;
import com.sdrs.enums.WeatherType;
import com.sdrs.exceptions.IncompatibleTerrainException;
import com.sdrs.exceptions.InsufficientFuelException;
import com.sdrs.exceptions.SevereWeatherGroundException;
import com.sdrs.exceptions.UnitUnderMaintenanceException;
import com.sdrs.interfaces.Reportable;
import com.sdrs.interfaces.Trackable;
import com.sdrs.model.DisasterZone;
import com.sdrs.model.Mission;

public abstract class RescueUnit implements Trackable, Reportable {
    private final String unitId;
    private double fuelLevel;
    private final double maxFuelCapacity;
    private final double fuelConsumptionPerKm;
    private final double speedKmh;
    private final int capacity;
    private final CapacityType capacityType;
    private UnitStatus status;
    private String currentLocation;
    private boolean maintenanceStatus;
    private Mission activeMission;
    private double safetyReserveRatio = 0.10; 

    protected RescueUnit(String unitId, double fuelLevel, double maxFuelCapacity,
                         double fuelConsumptionPerKm, double speedKmh, int capacity,
                         CapacityType capacityType, String currentLocation, boolean maintenanceStatus) {
        this.unitId = unitId;
        this.maxFuelCapacity = Math.max(10.0, maxFuelCapacity);
        this.fuelLevel = Math.max(0.0, Math.min(fuelLevel, this.maxFuelCapacity));
        this.fuelConsumptionPerKm = Math.max(0.05, fuelConsumptionPerKm);
        this.speedKmh = Math.max(5.0, speedKmh);
        this.capacity = Math.max(0, capacity);
        this.capacityType = capacityType;
        this.currentLocation = currentLocation == null ? "CENTRAL_BASE" : currentLocation;
        this.maintenanceStatus = maintenanceStatus;
        this.status = maintenanceStatus ? UnitStatus.MAINTENANCE : UnitStatus.IDLE;
    }

    public abstract void deploy(DisasterZone zone)
            throws IncompatibleTerrainException, SevereWeatherGroundException,
            InsufficientFuelException, UnitUnderMaintenanceException;

    public abstract boolean canOperateInTerrain(TerrainType terrain);

    public boolean canOperateInWeather(WeatherType weather) {
        return true;
    }

    protected void validateDeploymentPreconditions(DisasterZone zone)
            throws UnitUnderMaintenanceException, IncompatibleTerrainException,
            SevereWeatherGroundException, InsufficientFuelException {
        if (maintenanceStatus || status == UnitStatus.MAINTENANCE) {
            throw new UnitUnderMaintenanceException("Unit " + unitId + " is currently under maintenance.");
        }
        if (!canOperateInTerrain(zone.getTerrainType())) {
            throw new IncompatibleTerrainException(
                    getClass().getSimpleName() + " (" + unitId + ") cannot operate in terrain: " + zone.getTerrainType());
        }
        if (!canOperateInWeather(zone.getWeatherType())) {
            throw new SevereWeatherGroundException(
                    getClass().getSimpleName() + " (" + unitId + ") grounded due to weather: " + zone.getWeatherType());
        }
        if (!hasEnoughFuel(zone.getDistanceFromBase())) {
            throw new InsufficientFuelException(
                    String.format("Unit %s needs %.1f L (incl. reserve) for %.1f km round trip, has %.1f L",
                            unitId, calculateRoundTripFuel(zone.getDistanceFromBase()), zone.getDistanceFromBase(), fuelLevel));
        }
    }

    public double calculateBaseRoundTripFuel(double distanceKm) {
        return Math.max(0.0, distanceKm) * 2.0 * fuelConsumptionPerKm;
    }

    public double calculateRoundTripFuel(double distanceKm) {
        double base = calculateBaseRoundTripFuel(distanceKm);
        return base * (1.0 + safetyReserveRatio);
    }

    public boolean hasEnoughFuel(double distanceKm) {
        return fuelLevel >= calculateRoundTripFuel(distanceKm);
    }

    public void consumeFuel(double liters) throws InsufficientFuelException {
        if (liters < 0) throw new IllegalArgumentException("Fuel amount cannot be negative.");
        if (fuelLevel < liters) {
            throw new InsufficientFuelException(
                    String.format("Unit %s has insufficient fuel: %.1f L available, %.1f L required.", unitId, fuelLevel, liters));
        }
        fuelLevel -= liters;
    }

    public double refuel(double availableCentralFuel) {
        double needed = maxFuelCapacity - fuelLevel;
        double added = Math.min(needed, Math.max(0.0, availableCentralFuel));
        fuelLevel += added;
        return added;
    }

    public void refuelDirect(double liters) {
        if (liters > 0) {
            fuelLevel = Math.min(maxFuelCapacity, fuelLevel + liters);
        }
    }

    public void changeStatus(UnitStatus newStatus) {
        if (newStatus != null) {
            this.status = newStatus;
            this.maintenanceStatus = (newStatus == UnitStatus.MAINTENANCE);
        }
    }

    public void setMaintenance(boolean underMaintenance) {
        this.maintenanceStatus = underMaintenance;
        this.status = underMaintenance ? UnitStatus.MAINTENANCE : UnitStatus.IDLE;
    }

    public boolean isPassengerCapable() {
        return capacityType == CapacityType.PASSENGER || capacityType == CapacityType.PATIENT;
    }

    public double estimateArrivalMinutes(double distanceKm) {
        return (distanceKm / speedKmh) * 60.0;
    }

    @Override
    public String getCurrentStatus() {
        return status.name();
    }

    @Override
    public String getTelemetrySummary() {
        return String.format("%s [%s] | Status: %s | Loc: %s | Fuel: %.1f/%.1f L | Cap: %d (%s) | Speed: %.0f km/h",
                unitId, getClass().getSimpleName(), status, currentLocation,
                fuelLevel, maxFuelCapacity, capacity, capacityType, speedKmh);
    }

    @Override
    public String toReportEntry() {
        return getTelemetrySummary();
    }

    public String getUnitId() { return unitId; }
    public double getFuelLevel() { return fuelLevel; }
    public double getMaxFuelCapacity() { return maxFuelCapacity; }
    public double getFuelConsumptionPerKm() { return fuelConsumptionPerKm; }
    public double getSpeedKmh() { return speedKmh; }
    public int getCapacity() { return capacity; }
    public CapacityType getCapacityType() { return capacityType; }
    public UnitStatus getStatus() { return status; }
    public String getCurrentLocation() { return currentLocation; }
    public void setCurrentLocation(String currentLocation) { this.currentLocation = currentLocation; }
    public boolean isMaintenanceStatus() { return maintenanceStatus; }
    public Mission getActiveMission() { return activeMission; }
    public void setActiveMission(Mission activeMission) { this.activeMission = activeMission; }
    public double getSafetyReserveRatio() { return safetyReserveRatio; }
    public void setSafetyReserveRatio(double safetyReserveRatio) {
        this.safetyReserveRatio = Math.max(0.0, Math.min(0.5, safetyReserveRatio));
    }
}
