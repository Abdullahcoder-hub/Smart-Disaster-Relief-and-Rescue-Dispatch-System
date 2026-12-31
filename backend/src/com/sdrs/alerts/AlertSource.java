package com.sdrs.alerts;

import com.sdrs.enums.AlertStatus;
import com.sdrs.enums.AlertType;
import com.sdrs.enums.DisasterType;
import com.sdrs.interfaces.Reportable;
import com.sdrs.util.TimeUtils;

public abstract class AlertSource implements Reportable {
    private final String alertId;
    private final String zoneId;
    private final DisasterType disasterType;
    private final String timestamp;
    private final int trappedCount;
    private final int injuredCount;
    private AlertStatus alertStatus;
    private final AlertType sourceType;
    private String verificationNote;

    protected AlertSource(String alertId, String zoneId, DisasterType disasterType,
                          int trappedCount, int injuredCount, AlertStatus initialStatus, AlertType sourceType) {
        this(alertId, zoneId, disasterType, trappedCount, injuredCount, initialStatus, sourceType, TimeUtils.nowFormatted());
    }

    protected AlertSource(String alertId, String zoneId, DisasterType disasterType,
                          int trappedCount, int injuredCount, AlertStatus initialStatus, AlertType sourceType, String timestamp) {
        this.alertId = alertId;
        this.zoneId = zoneId;
        this.disasterType = disasterType;
        this.timestamp = (timestamp == null || timestamp.isBlank()) ? TimeUtils.nowFormatted() : timestamp;
        this.trappedCount = Math.max(0, trappedCount);
        this.injuredCount = Math.max(0, injuredCount);
        this.alertStatus = initialStatus;
        this.sourceType = sourceType;
        this.verificationNote = "Pending verification";
    }

    public abstract void processAlert();

    public String getReporterIdentifier() {
        return "SYSTEM";
    }

    public String getAlertId() { return alertId; }
    public String getZoneId() { return zoneId; }
    public DisasterType getDisasterType() { return disasterType; }
    public String getTimestamp() { return timestamp; }
    public int getTrappedCount() { return trappedCount; }
    public int getInjuredCount() { return injuredCount; }
    public AlertStatus getAlertStatus() { return alertStatus; }
    public void setAlertStatus(AlertStatus alertStatus) { this.alertStatus = alertStatus; }
    public AlertType getSourceType() { return sourceType; }
    public String getVerificationNote() { return verificationNote; }
    public void setVerificationNote(String verificationNote) { this.verificationNote = verificationNote; }

    @Override
    public String toReportEntry() {
        return String.format("%s | %s | Zone:%s | Type:%s | Trapped:%d | Injured:%d | Status:%s | Note:%s",
                alertId, sourceType, zoneId, disasterType, trappedCount, injuredCount, alertStatus, verificationNote);
    }
}
