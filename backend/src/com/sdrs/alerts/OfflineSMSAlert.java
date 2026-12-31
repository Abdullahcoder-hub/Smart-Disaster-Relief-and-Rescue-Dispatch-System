package com.sdrs.alerts;

import com.sdrs.enums.AlertStatus;
import com.sdrs.enums.AlertType;
import com.sdrs.enums.DisasterType;

public class OfflineSMSAlert extends AlertSource {
    private final String senderPhone;
    private final String rawPacket;
    private final int criticalCount;
    private final String details;

    public OfflineSMSAlert(String alertId, String zoneId, DisasterType disasterType,
                           int trappedCount, int injuredCount, String senderPhone, String rawPacket) {
        this(alertId, zoneId, disasterType, trappedCount, injuredCount, 0, "",
                senderPhone, rawPacket, null);
    }

    public OfflineSMSAlert(String alertId, String zoneId, DisasterType disasterType,
                           int trappedCount, int injuredCount, int criticalCount, String details,
                           String senderPhone, String rawPacket) {
        this(alertId, zoneId, disasterType, trappedCount, injuredCount, criticalCount, details,
                senderPhone, rawPacket, null);
    }

    public OfflineSMSAlert(String alertId, String zoneId, DisasterType disasterType,
                           int trappedCount, int injuredCount, String senderPhone, String rawPacket, String timestamp) {
        this(alertId, zoneId, disasterType, trappedCount, injuredCount, 0, "",
                senderPhone, rawPacket, timestamp);
    }

    public OfflineSMSAlert(String alertId, String zoneId, DisasterType disasterType,
                           int trappedCount, int injuredCount, int criticalCount, String details,
                           String senderPhone, String rawPacket, String timestamp) {
        super(alertId, zoneId, disasterType, trappedCount, injuredCount,
                AlertStatus.UNVERIFIED, AlertType.OFFLINE_SMS, timestamp);
        if (criticalCount < 0 || criticalCount > injuredCount) {
            throw new IllegalArgumentException("Critical injuries must be between 0 and the total injured count.");
        }
        this.criticalCount = criticalCount;
        this.details = details == null ? "" : details;
        this.senderPhone = senderPhone;
        this.rawPacket = rawPacket == null ? "" : rawPacket;
    }

    @Override
    public void processAlert() {
        String note = "Offline SMS packet from " + senderPhone + " decoded and entering verification pipeline";
        setVerificationNote(details.isBlank() ? note : note + " | Details: " + details);
    }

    @Override
    public String getReporterIdentifier() {
        return senderPhone;
    }

    public String getSenderPhone() { return senderPhone; }
    public String getRawPacket() { return rawPacket; }
    public int getCriticalCount() { return criticalCount; }
    public String getDetails() { return details; }

    @Override
    public String toReportEntry() {
        return super.toReportEntry() + " | Critical:" + criticalCount
                + " | Details:" + details;
    }
}
