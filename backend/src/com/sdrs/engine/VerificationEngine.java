package com.sdrs.engine;

import com.sdrs.alerts.AlertSource;
import com.sdrs.alerts.OfflineSMSAlert;
import com.sdrs.alerts.OfficerAlert;
import com.sdrs.alerts.TelemetryAlert;
import com.sdrs.enums.AlertStatus;
import com.sdrs.enums.AlertType;
import com.sdrs.enums.DisasterType;
import com.sdrs.enums.UnitStatus;
import com.sdrs.enums.ZoneStatus;
import com.sdrs.exceptions.BlacklistedReporterException;
import com.sdrs.exceptions.IncompatibleTerrainException;
import com.sdrs.exceptions.InsufficientFuelException;
import com.sdrs.exceptions.SevereWeatherGroundException;
import com.sdrs.exceptions.UnitUnderMaintenanceException;
import com.sdrs.fleet.ReconDroneUnit;
import com.sdrs.fleet.RescueUnit;
import com.sdrs.model.DisasterZone;
import com.sdrs.model.ReporterProfile;
import com.sdrs.util.IdGenerator;
import com.sdrs.util.TimeUtils;
import com.sdrs.util.ValidationUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class VerificationEngine {
    public static final int CROWD_CONSENSUS_THRESHOLD = 3;

    private final Map<String, DisasterZone> zones;
    private final Map<String, ReporterProfile> reporters;
    private final List<RescueUnit> fleet;

    private final List<AlertSource> alertHistory = new ArrayList<>();
    private final List<String> verificationLogs = new ArrayList<>();
    private final Map<String, Set<String>> consensusVotes = new HashMap<>();

    public VerificationEngine(Map<String, DisasterZone> zones,
                              Map<String, ReporterProfile> reporters,
                              List<RescueUnit> fleet) {
        this.zones = zones;
        this.reporters = reporters;
        this.fleet = fleet;
        rebuildConsensusVotes();
    }

    public void rebuildConsensusVotes() {
        consensusVotes.clear();
        if (reporters == null) return;
        for (ReporterProfile reporter : reporters.values()) {
            for (String eventKey : reporter.getVotedEvents()) {
                consensusVotes.computeIfAbsent(eventKey, k -> new HashSet<>())
                        .add(reporter.getPhoneNumber());
            }
        }
    }

    public AlertStatus verifyAlert(AlertSource alert) throws BlacklistedReporterException {
        alert.processAlert();
        alertHistory.add(alert);

        DisasterZone zone = zones.get(alert.getZoneId());
        if (zone == null) {
            alert.setAlertStatus(AlertStatus.REJECTED);
            alert.setVerificationNote("Unknown zone ID: " + alert.getZoneId());
            logDecision(alert, "REJECTED - Unknown zone");
            return AlertStatus.REJECTED;
        }

        if (alert instanceof OfficerAlert officerAlert) {
            return verifyOfficerAlert(officerAlert, zone);
        }
        if (alert instanceof TelemetryAlert telemetryAlert) {
            return verifyTelemetryAlert(telemetryAlert, zone);
        }
        return verifyCitizenOrSmsAlert(alert, zone);
    }

    public AlertStatus verifyCitizenReportByAdmin(AlertSource alert) {
        if (alert == null) {
            throw new IllegalArgumentException("Select a citizen report to verify.");
        }
        if (alert.getSourceType() != AlertType.CITIZEN_SOS
                && alert.getSourceType() != AlertType.OFFLINE_SMS) {
            throw new IllegalArgumentException("Only citizen or offline-SMS reports can be verified here.");
        }
        boolean recorded = alertHistory.stream().anyMatch(recordedAlert ->
                recordedAlert == alert || recordedAlert.getAlertId().equals(alert.getAlertId()));
        if (!recorded) {
            throw new IllegalArgumentException("The selected citizen report is not in the alert history.");
        }
        DisasterZone zone = zones.get(alert.getZoneId());
        if (zone == null) {
            throw new IllegalArgumentException("The selected citizen report has an unknown zone.");
        }
        alert.setAlertStatus(AlertStatus.VERIFIED);
        alert.setVerificationNote("Verified manually by an administrator");
        updateZoneFromVerifiedAlert(zone, alert);
        logDecision(alert, "VERIFIED - Manual administrator verification");
        return alert.getAlertStatus();
    }

    private AlertStatus verifyOfficerAlert(OfficerAlert alert, DisasterZone zone) {
        if (alert.validateAuthorization()) {
            alert.setAlertStatus(AlertStatus.VERIFIED);
            alert.setVerificationNote("Authorized officer confirmation (" + alert.getOfficerId() + ")");
            updateZoneFromVerifiedAlert(zone, alert);
            logDecision(alert, "VERIFIED - Officer authorization validated");
        } else {
            alert.setAlertStatus(AlertStatus.REJECTED);
            alert.setVerificationNote("Officer authorization failed");
            logDecision(alert, "REJECTED - Invalid officer credentials");
        }
        return alert.getAlertStatus();
    }

    private AlertStatus verifyTelemetryAlert(TelemetryAlert alert, DisasterZone zone) {
        zone.setTelemetry(alert.getWaterLevelMeters(), alert.getSeismicMagnitude(), alert.getWindSpeedKmh());
        boolean significant = isTelemetryConsistent(alert.getDisasterType(), zone);
        if (significant) {
            alert.setAlertStatus(AlertStatus.VERIFIED);
            alert.setVerificationNote("Environmental sensor threshold exceeded (" + alert.getSensorId() + ")");
            updateZoneFromVerifiedAlert(zone, alert);
            logDecision(alert, "VERIFIED - Sensor reading confirmed threshold");
        } else {
            alert.setAlertStatus(AlertStatus.PROBABLE);
            alert.setVerificationNote("Telemetry logged; readings below critical threshold");
            logDecision(alert, "PROBABLE - Telemetry below critical threshold");
        }
        return alert.getAlertStatus();
    }

    private AlertStatus verifyCitizenOrSmsAlert(AlertSource alert, DisasterZone zone)
            throws BlacklistedReporterException {
        String phone = alert.getReporterIdentifier();
        ReporterProfile reporter = getOrCreateReporter(phone);

        if (reporter.isBlacklisted()) {
            alert.setAlertStatus(AlertStatus.REJECTED);
            alert.setVerificationNote("Reporter blacklisted (trust " + String.format("%.2f", reporter.getTrustScore()) + ")");
            logDecision(alert, "REJECTED - Blacklisted reporter " + ValidationUtils.maskPhone(phone));
            throw new BlacklistedReporterException("Reporter " + ValidationUtils.maskPhone(phone) + " is blacklisted.");
        }

        
        boolean telemetryMismatch = false;
        if (zone.isHasTelemetry() && !isTelemetryConsistent(alert.getDisasterType(), zone)) {
            telemetryMismatch = true;
        }

        
        String eventKey = alert.getZoneId() + ":" + alert.getDisasterType();
        Set<String> voters = consensusVotes.computeIfAbsent(eventKey, k -> new HashSet<>());
        boolean newVote = reporter.registerVoteForZone(eventKey) && voters.add(reporter.getPhoneNumber());
        reporter.addReportEntry(alert.getAlertId() + ":" + eventKey);
        int independentCount = voters.size();

        if (telemetryMismatch) {
            alert.setAlertStatus(AlertStatus.SUSPICIOUS);
            alert.setVerificationNote("Telemetry mismatch detected for " + alert.getDisasterType() + "; dispatching recon check if available");
            logDecision(alert, "SUSPICIOUS - Telemetry contradicts " + alert.getDisasterType() + " claim");

            
            AlertStatus droneResult = verifyWithReconDrone(alert, zone, reporter);
            if (droneResult == AlertStatus.VERIFIED) {
                return AlertStatus.VERIFIED;
            }
            
            if (droneResult == AlertStatus.REJECTED) {
                return AlertStatus.REJECTED;
            }
            reporter.adjustTrustScore(-0.20);
            logDecision(alert, "Trust penalized (-0.20) for " + ValidationUtils.maskPhone(phone) + " -> " + String.format("%.2f", reporter.getTrustScore()));
            return AlertStatus.SUSPICIOUS;
        }

        if (independentCount >= CROWD_CONSENSUS_THRESHOLD) {
            alert.setAlertStatus(AlertStatus.VERIFIED);
            alert.setVerificationNote("Verified via crowd consensus (" + independentCount + " independent reporters)");
            reporter.adjustTrustScore(0.10);
            updateZoneFromVerifiedAlert(zone, alert);
            logDecision(alert, "VERIFIED - Crowd consensus reached (" + independentCount + " votes)" +
                    (newVote ? "" : " [repeat vote ignored]"));
            return AlertStatus.VERIFIED;
        }

        if (zone.isHasTelemetry() && isTelemetryConsistent(alert.getDisasterType(), zone)) {
            alert.setAlertStatus(AlertStatus.VERIFIED);
            alert.setVerificationNote("Verified via telemetry cross-check");
            reporter.adjustTrustScore(0.10);
            updateZoneFromVerifiedAlert(zone, alert);
            logDecision(alert, "VERIFIED - Telemetry cross-check confirmed report");
            return AlertStatus.VERIFIED;
        }

        
        alert.setAlertStatus(AlertStatus.PROBABLE);
        alert.setVerificationNote("Awaiting consensus (" + independentCount + "/" + CROWD_CONSENSUS_THRESHOLD + "); telemetry absent");
        logDecision(alert, "PROBABLE - Missing telemetry; " + independentCount + "/" + CROWD_CONSENSUS_THRESHOLD + " votes");
        return AlertStatus.PROBABLE;
    }

    public AlertStatus verifyWithReconDrone(AlertSource alert, DisasterZone zone, ReporterProfile reporter) {
        ReconDroneUnit drone = findAvailableDrone(zone);
        if (drone == null) {
            logDecision(alert, "RECON SKIPPED - No idle/weather-safe ReconDroneUnit available");
            return alert.getAlertStatus();
        }
        try {
            double fuelNeeded = drone.calculateBaseRoundTripFuel(zone.getDistanceFromBase());
            drone.deploy(zone);
            drone.changeStatus(UnitStatus.ON_SITE);
            int thermalDetections = drone.performThermalScan(zone);
            drone.consumeFuel(Math.min(drone.getFuelLevel(), fuelNeeded));
            drone.changeStatus(UnitStatus.IDLE);
            drone.setCurrentLocation("CENTRAL_BASE");

            boolean confirmed = thermalDetections > 0 && zone.getDisasterType() == alert.getDisasterType();
            if (confirmed) {
                alert.setAlertStatus(AlertStatus.VERIFIED);
                alert.setVerificationNote("Confirmed by ReconDrone " + drone.getUnitId() + " (thermal hits: " + thermalDetections + ")");
                if (reporter != null) {
                    reporter.adjustTrustScore(0.10);
                }
                updateZoneFromVerifiedAlert(zone, alert);
                logDecision(alert, "VERIFIED - ReconDrone " + drone.getUnitId() + " detected " + thermalDetections + " thermal signatures");
                return AlertStatus.VERIFIED;
            } else {
                alert.setAlertStatus(AlertStatus.REJECTED);
                alert.setVerificationNote("Refuted by ReconDrone " + drone.getUnitId() + " (thermal hits: " + thermalDetections + ")");
                if (reporter != null) {
                    reporter.adjustTrustScore(-0.35);
                }
                logDecision(alert, "REJECTED - ReconDrone " + drone.getUnitId() + " found conflict; reporter trust reduced to " +
                        (reporter != null ? String.format("%.2f", reporter.getTrustScore()) : "N/A"));
                return AlertStatus.REJECTED;
            }
        } catch (IncompatibleTerrainException | SevereWeatherGroundException |
                 InsufficientFuelException | UnitUnderMaintenanceException e) {
            drone.changeStatus(UnitStatus.IDLE);
            logDecision(alert, "RECON FAILED - " + e.getMessage());
            return alert.getAlertStatus();
        }
    }

    private ReconDroneUnit findAvailableDrone(DisasterZone zone) {
        if (fleet == null) return null;
        for (RescueUnit unit : fleet) {
            if (unit instanceof ReconDroneUnit drone
                    && drone.getStatus() == UnitStatus.IDLE
                    && !drone.isMaintenanceStatus()
                    && drone.canOperateInWeather(zone.getWeatherType())
                    && drone.hasEnoughFuel(zone.getDistanceFromBase())) {
                return drone;
            }
        }
        return null;
    }

    public boolean isTelemetryConsistent(DisasterType claimed, DisasterZone zone) {
        return switch (claimed) {
            case FLOOD -> zone.getWaterLevelMeters() >= 0.8;
            case EARTHQUAKE -> zone.getSeismicMagnitude() >= 3.5;
            case SEVERE_STORM -> zone.getWindSpeedKmh() >= 55.0;
            case BUILDING_COLLAPSE -> zone.getSeismicMagnitude() >= 2.0 || zone.getDamageLevel() >= 5;
            case LANDSLIDE, FIRE -> zone.getDamageLevel() >= 3;
        };
    }

    public void markReportFalse(String phone, String reason) {
        ReporterProfile reporter = reporters.get(phone);
        if (reporter != null) {
            reporter.adjustTrustScore(-0.35);
            verificationLogs.add(TimeUtils.nowFormatted() + " | PENALTY | " + ValidationUtils.maskPhone(phone) + " | " + reason
                    + " | Trust=" + String.format("%.2f", reporter.getTrustScore())
                    + " | Status=" + reporter.getReporterStatus());
        }
    }

    public ReporterProfile getOrCreateReporter(String phone) {
        return reporters.computeIfAbsent(phone, p ->
                new ReporterProfile(IdGenerator.nextReporterId(), p, 0.50, null));
    }

    private void updateZoneFromVerifiedAlert(DisasterZone zone, AlertSource alert) {
        if (alert.getTrappedCount() > zone.getTrappedCount()) {
            zone.setTrappedCount(alert.getTrappedCount());
        }
        if (alert.getInjuredCount() > zone.getInjuredCount()) {
            zone.setInjuredCount(alert.getInjuredCount());
        }
        if (alert instanceof OfflineSMSAlert sms && sms.getCriticalCount() > zone.getCriticalInjuryCount()) {
            zone.setCriticalInjuryCount(Math.min(sms.getCriticalCount(), zone.getInjuredCount()));
        }
        if (zone.getZoneStatus() == ZoneStatus.RESOLVED && (zone.getTrappedCount() > 0 || zone.getInjuredCount() > 0)) {
            zone.setZoneStatus(ZoneStatus.ACTIVE);
        }
    }

    private void logDecision(AlertSource alert, String reason) {
        verificationLogs.add(String.format("%s | %s (%s) | Zone:%s | %s",
                TimeUtils.nowFormatted(), alert.getAlertId(), alert.getSourceType(), alert.getZoneId(), reason));
    }

    public int getConsensusCount(String zoneId, DisasterType type) {
        return consensusVotes.getOrDefault(zoneId + ":" + type, Set.of()).size();
    }

    public List<AlertSource> getAlertHistory() { return List.copyOf(alertHistory); }
    public List<String> getVerificationLogs() { return List.copyOf(verificationLogs); }
    public long countByStatus(AlertStatus status) {
        return alertHistory.stream().filter(a -> a.getAlertStatus() == status).count();
    }

    public void restoreAlertHistory(List<AlertSource> loaded) {
        if (loaded != null) {
            alertHistory.clear();
            alertHistory.addAll(loaded);
        }
        rebuildConsensusVotes();
    }
}
