package com.sdrs.alerts;

import com.sdrs.enums.AlertStatus;
import com.sdrs.enums.AlertType;
import com.sdrs.enums.DisasterType;

public class OfficerAlert extends AlertSource {
    private final String officerId;
    private final String authToken;
    private boolean authorized;

    public OfficerAlert(String alertId, String zoneId, DisasterType disasterType,
                        int trappedCount, int injuredCount, String officerId, String authToken) {
        super(alertId, zoneId, disasterType, trappedCount, injuredCount, AlertStatus.UNVERIFIED, AlertType.OFFICER);
        this.officerId = officerId;
        this.authToken = authToken;
        this.authorized = false;
    }

    public OfficerAlert(String alertId, String zoneId, DisasterType disasterType,
                        int trappedCount, int injuredCount, String officerId, String authToken, String timestamp) {
        super(alertId, zoneId, disasterType, trappedCount, injuredCount, AlertStatus.UNVERIFIED, AlertType.OFFICER, timestamp);
        this.officerId = officerId;
        this.authToken = authToken;
        this.authorized = validateAuthorization();
    }

    public boolean validateAuthorization() {
        this.authorized = officerId != null && officerId.startsWith("OFF-")
                && authToken != null && authToken.startsWith("AUTH-") && authToken.length() >= 8;
        return this.authorized;
    }

    @Override
    public void processAlert() {
        if (validateAuthorization()) {
            setVerificationNote("Officer " + officerId + " authorization validated; entering verification pipeline");
        } else {
            setVerificationNote("Officer " + officerId + " authorization validation failed");
        }
    }

    @Override
    public String getReporterIdentifier() {
        return officerId;
    }

    public String getOfficerId() { return officerId; }
    public String getAuthToken() { return authToken; }
    public boolean isAuthorized() { return authorized; }
}
