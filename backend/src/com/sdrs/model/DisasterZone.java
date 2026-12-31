package com.sdrs.model;

import com.sdrs.enums.DisasterType;
import com.sdrs.enums.TerrainType;
import com.sdrs.enums.WeatherType;
import com.sdrs.enums.ZoneStatus;
import com.sdrs.interfaces.Prioritizable;
import com.sdrs.interfaces.Reportable;
import com.sdrs.util.ValidationUtils;

public class DisasterZone implements Prioritizable, Reportable {
    private final String zoneId;
    private String zoneName;
    private DisasterType disasterType;
    private TerrainType terrainType;
    private WeatherType weatherType;
    private int trappedCount;
    private int injuredCount;
    private int criticalInjuryCount;
    private int damageLevel; 
    private int waitingTime; 
    private double distanceFromBase; 
    private ZoneStatus zoneStatus;

    
    private boolean hasTelemetry;
    private double waterLevelMeters;
    private double seismicMagnitude;
    private double windSpeedKmh;

    public DisasterZone(String zoneId, String zoneName, DisasterType disasterType,
                        TerrainType terrainType, WeatherType weatherType,
                        int trappedCount, int injuredCount, int criticalInjuryCount,
                        int damageLevel, int waitingTime, double distanceFromBase, ZoneStatus zoneStatus) {
        this.zoneId = zoneId;
        this.zoneName = zoneName;
        this.disasterType = disasterType;
        this.terrainType = terrainType;
        this.weatherType = weatherType;
        this.trappedCount = Math.max(0, trappedCount);
        this.injuredCount = Math.max(0, injuredCount);
        if (criticalInjuryCount < 0 || criticalInjuryCount > this.injuredCount) {
            throw new IllegalArgumentException("Critical injuries must be between 0 and the total injured count.");
        }
        this.criticalInjuryCount = criticalInjuryCount;
        this.damageLevel = ValidationUtils.clamp(damageLevel, 1, 10);
        this.waitingTime = Math.max(0, waitingTime);
        this.distanceFromBase = Math.max(0.5, distanceFromBase);
        this.zoneStatus = zoneStatus == null ? ZoneStatus.ACTIVE : zoneStatus;
    }

    @Override
    public double calculateSeverityScore() {
        double trappedScore = Math.min(1.0, trappedCount / 100.0);
        double criticalInjuryScore = Math.min(1.0, criticalInjuryCount / 30.0);
        double damageScore = ValidationUtils.clamp(damageLevel / 10.0, 0.0, 1.0);
        double waitingScore = Math.min(1.0, waitingTime / 240.0);

        double raw = 100.0 * (
                0.35 * trappedScore +
                0.30 * criticalInjuryScore +
                0.20 * damageScore +
                0.15 * waitingScore
        );
        return ValidationUtils.clamp(raw, 1.0, 100.0);
    }

    public void setTelemetry(double waterLevelMeters, double seismicMagnitude, double windSpeedKmh) {
        this.hasTelemetry = true;
        this.waterLevelMeters = Math.max(0.0, waterLevelMeters);
        this.seismicMagnitude = Math.max(0.0, seismicMagnitude);
        this.windSpeedKmh = Math.max(0.0, windSpeedKmh);
    }

    public void applyRescuedCivilians(int rescued, int injuredTransported) {
        applyRescuedCivilians(rescued, injuredTransported, 0);
    }

    public void applyRescuedCivilians(int rescued, int injuredTransported, int criticalTransported) {
        int actualRescued = Math.min(this.trappedCount, Math.max(0, rescued));
        this.trappedCount -= actualRescued;
        int actualInjured = Math.min(this.injuredCount, Math.max(0, injuredTransported));
        this.injuredCount -= actualInjured;
        int actualCriticalTransported = Math.min(actualInjured, Math.max(0, criticalTransported));
        this.criticalInjuryCount = Math.max(0, this.criticalInjuryCount - actualCriticalTransported);
        this.criticalInjuryCount = Math.max(0, Math.min(this.criticalInjuryCount, this.injuredCount));
        if (this.trappedCount == 0 && this.injuredCount == 0) {
            this.zoneStatus = ZoneStatus.RESOLVED;
        }
    }

    public void updateCasualties(int trappedCount, int injuredCount, int criticalInjuryCount) {
        if (trappedCount < 0 || injuredCount < 0 || criticalInjuryCount < 0) {
            throw new IllegalArgumentException("Casualty counts cannot be negative.");
        }
        if (criticalInjuryCount > injuredCount) {
            throw new IllegalArgumentException("Critical injuries cannot exceed total injured civilians.");
        }
        this.trappedCount = trappedCount;
        this.injuredCount = injuredCount;
        this.criticalInjuryCount = criticalInjuryCount;
    }

    public void incrementWaitingTime(int minutes) {
        if (minutes > 0 && zoneStatus != ZoneStatus.RESOLVED) {
            this.waitingTime += minutes;
        }
    }

    public boolean needsRescue() {
        return (trappedCount > 0 || injuredCount > 0) && zoneStatus != ZoneStatus.RESOLVED;
    }

    public String getZoneId() { return zoneId; }
    public String getZoneName() { return zoneName; }
    public void setZoneName(String zoneName) { this.zoneName = zoneName; }
    public DisasterType getDisasterType() { return disasterType; }
    public void setDisasterType(DisasterType disasterType) { this.disasterType = disasterType; }
    public TerrainType getTerrainType() { return terrainType; }
    public void setTerrainType(TerrainType terrainType) { this.terrainType = terrainType; }
    public WeatherType getWeatherType() { return weatherType; }
    public void setWeatherType(WeatherType weatherType) { this.weatherType = weatherType; }
    public int getTrappedCount() { return trappedCount; }
    public void setTrappedCount(int trappedCount) { this.trappedCount = Math.max(0, trappedCount); }
    public int getInjuredCount() { return injuredCount; }
    public void setInjuredCount(int injuredCount) {
        this.injuredCount = Math.max(0, injuredCount);
        this.criticalInjuryCount = Math.min(this.criticalInjuryCount, this.injuredCount);
    }
    public int getCriticalInjuryCount() { return criticalInjuryCount; }
    public void setCriticalInjuryCount(int criticalInjuryCount) {
        if (criticalInjuryCount < 0 || criticalInjuryCount > this.injuredCount) {
            throw new IllegalArgumentException("Critical injuries must be between 0 and the total injured count.");
        }
        this.criticalInjuryCount = criticalInjuryCount;
    }
    public int getDamageLevel() { return damageLevel; }
    public void setDamageLevel(int damageLevel) { this.damageLevel = ValidationUtils.clamp(damageLevel, 1, 10); }
    public int getWaitingTime() { return waitingTime; }
    public void setWaitingTime(int waitingTime) { this.waitingTime = Math.max(0, waitingTime); }
    public double getDistanceFromBase() { return distanceFromBase; }
    public void setDistanceFromBase(double distanceFromBase) { this.distanceFromBase = Math.max(0.5, distanceFromBase); }
    public ZoneStatus getZoneStatus() { return zoneStatus; }
    public void setZoneStatus(ZoneStatus zoneStatus) { this.zoneStatus = zoneStatus; }
    public boolean isHasTelemetry() { return hasTelemetry; }
    public double getWaterLevelMeters() { return waterLevelMeters; }
    public double getSeismicMagnitude() { return seismicMagnitude; }
    public double getWindSpeedKmh() { return windSpeedKmh; }

    @Override
    public String toReportEntry() {
        return String.format("%s (%s) | %s | Terrain:%s | Weather:%s | Trapped:%d | Injured:%d (Crit:%d) | Dmg:%d | Wait:%dm | Dist:%.1fkm | Priority:%.1f | %s",
                zoneId, zoneName, disasterType, terrainType, weatherType,
                trappedCount, injuredCount, criticalInjuryCount, damageLevel,
                waitingTime, distanceFromBase, calculateSeverityScore(), zoneStatus);
    }
}
