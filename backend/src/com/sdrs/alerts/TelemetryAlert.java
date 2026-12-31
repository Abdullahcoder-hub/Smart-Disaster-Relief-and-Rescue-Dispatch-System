package com.sdrs.alerts;

import com.sdrs.enums.AlertStatus;
import com.sdrs.enums.AlertType;
import com.sdrs.enums.DisasterType;

public class TelemetryAlert extends AlertSource {
    private final String sensorId;
    private final double waterLevelMeters;
    private final double seismicMagnitude;
    private final double windSpeedKmh;

    public TelemetryAlert(String alertId, String zoneId, DisasterType disasterType,
                          int trappedCount, int injuredCount, String sensorId,
                          double waterLevelMeters, double seismicMagnitude, double windSpeedKmh) {
        super(alertId, zoneId, disasterType, trappedCount, injuredCount, AlertStatus.UNVERIFIED, AlertType.TELEMETRY);
        this.sensorId = sensorId;
        this.waterLevelMeters = waterLevelMeters;
        this.seismicMagnitude = seismicMagnitude;
        this.windSpeedKmh = windSpeedKmh;
    }

    public TelemetryAlert(String alertId, String zoneId, DisasterType disasterType,
                          int trappedCount, int injuredCount, String sensorId,
                          double waterLevelMeters, double seismicMagnitude, double windSpeedKmh, String timestamp) {
        super(alertId, zoneId, disasterType, trappedCount, injuredCount, AlertStatus.UNVERIFIED, AlertType.TELEMETRY, timestamp);
        this.sensorId = sensorId;
        this.waterLevelMeters = waterLevelMeters;
        this.seismicMagnitude = seismicMagnitude;
        this.windSpeedKmh = windSpeedKmh;
    }

    @Override
    public void processAlert() {
        setVerificationNote("Sensor " + sensorId + " reading queued for pipeline verification");
    }

    @Override
    public String getReporterIdentifier() {
        return sensorId;
    }

    public String getSensorId() { return sensorId; }
    public double getWaterLevelMeters() { return waterLevelMeters; }
    public double getSeismicMagnitude() { return seismicMagnitude; }
    public double getWindSpeedKmh() { return windSpeedKmh; }
}
