package com.sdrs.alerts;

import com.sdrs.enums.AlertStatus;
import com.sdrs.enums.AlertType;
import com.sdrs.enums.DisasterType;

public class CitizenSOSAlert extends AlertSource {
    private final String phoneNumber;
    private final String message;

    public CitizenSOSAlert(String alertId, String zoneId, DisasterType disasterType,
                           int trappedCount, int injuredCount, String phoneNumber, String message) {
        super(alertId, zoneId, disasterType, trappedCount, injuredCount, AlertStatus.UNVERIFIED, AlertType.CITIZEN_SOS);
        this.phoneNumber = phoneNumber;
        this.message = message == null ? "" : message;
    }

    public CitizenSOSAlert(String alertId, String zoneId, DisasterType disasterType,
                           int trappedCount, int injuredCount, String phoneNumber, String message, String timestamp) {
        super(alertId, zoneId, disasterType, trappedCount, injuredCount, AlertStatus.UNVERIFIED, AlertType.CITIZEN_SOS, timestamp);
        this.phoneNumber = phoneNumber;
        this.message = message == null ? "" : message;
    }

    @Override
    public void processAlert() {
        setAlertStatus(AlertStatus.UNVERIFIED); 
        setVerificationNote("Citizen SOS from " + phoneNumber + " awaiting multi-layer verification");
    }

    @Override
    public String getReporterIdentifier() {
        return phoneNumber;
    }

    public String getPhoneNumber() { return phoneNumber; }
    public String getMessage() { return message; }
}
