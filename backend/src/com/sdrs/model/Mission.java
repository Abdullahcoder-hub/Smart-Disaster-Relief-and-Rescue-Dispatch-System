package com.sdrs.model;

import com.sdrs.enums.MissionStatus;
import com.sdrs.exceptions.InvalidMissionStateException;
import com.sdrs.fleet.RescueUnit;
import com.sdrs.interfaces.Reportable;
import com.sdrs.util.TimeUtils;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class Mission implements Reportable {
    private static final Map<MissionStatus, Set<MissionStatus>> VALID_TRANSITIONS = new EnumMap<>(MissionStatus.class);

    static {
        VALID_TRANSITIONS.put(MissionStatus.CREATED, EnumSet.of(MissionStatus.ASSIGNED, MissionStatus.ON_HOLD, MissionStatus.CANCELLED));
        VALID_TRANSITIONS.put(MissionStatus.ASSIGNED, EnumSet.of(MissionStatus.EN_ROUTE, MissionStatus.ON_HOLD, MissionStatus.CANCELLED));
        VALID_TRANSITIONS.put(MissionStatus.EN_ROUTE, EnumSet.of(MissionStatus.ON_SITE_RESCUING, MissionStatus.CANCELLED));
        VALID_TRANSITIONS.put(MissionStatus.ON_SITE_RESCUING, EnumSet.of(MissionStatus.RETURNING_TO_BASE, MissionStatus.CANCELLED));
        VALID_TRANSITIONS.put(MissionStatus.RETURNING_TO_BASE, EnumSet.of(MissionStatus.COMPLETED, MissionStatus.EN_ROUTE, MissionStatus.ON_HOLD, MissionStatus.CANCELLED));
        VALID_TRANSITIONS.put(MissionStatus.ON_HOLD, EnumSet.of(MissionStatus.ASSIGNED, MissionStatus.COMPLETED, MissionStatus.CANCELLED));
        VALID_TRANSITIONS.put(MissionStatus.COMPLETED, EnumSet.noneOf(MissionStatus.class));
        VALID_TRANSITIONS.put(MissionStatus.CANCELLED, EnumSet.noneOf(MissionStatus.class));
    }

    private final String missionId;
    private final DisasterZone disasterZone;
    private RescueUnit rescueUnit;
    private MissionStatus missionStatus;
    private int rescuedCount;
    private int transportedInjuredCount;
    private double fuelConsumed;
    private final String createdAt;
    private String updatedAt;
    private String completedAt;
    private int tripNumber;
    private String routingSummary;
    private String cancellationReason;
    private final List<String> stateHistory = new ArrayList<>();

    public Mission(String missionId, DisasterZone disasterZone, RescueUnit rescueUnit) {
        this.missionId = missionId;
        this.disasterZone = disasterZone;
        this.rescueUnit = rescueUnit;
        this.missionStatus = MissionStatus.CREATED;
        this.createdAt = TimeUtils.nowFormatted();
        this.updatedAt = this.createdAt;
        this.tripNumber = 1;
        this.routingSummary = "Pending";
        this.stateHistory.add(this.createdAt + " -> CREATED");
    }

    public Mission(String missionId, DisasterZone disasterZone, RescueUnit rescueUnit,
                   MissionStatus status, int rescuedCount, int transportedInjuredCount,
                   double fuelConsumed, String createdAt, String completedAt, int tripNumber, String routingSummary) {
        this.missionId = missionId;
        this.disasterZone = disasterZone;
        this.rescueUnit = rescueUnit;
        this.missionStatus = status;
        this.rescuedCount = rescuedCount;
        this.transportedInjuredCount = transportedInjuredCount;
        this.fuelConsumed = fuelConsumed;
        this.createdAt = createdAt;
        this.updatedAt = createdAt;
        this.completedAt = completedAt;
        this.tripNumber = Math.max(1, tripNumber);
        this.routingSummary = routingSummary == null ? "" : routingSummary;
        this.stateHistory.add(createdAt + " -> RESTORED:" + status);
    }

    public void transitionTo(MissionStatus nextStatus) {
        Set<MissionStatus> allowed = VALID_TRANSITIONS.getOrDefault(this.missionStatus, EnumSet.noneOf(MissionStatus.class));
        if (!allowed.contains(nextStatus)) {
            throw new InvalidMissionStateException(
                    "Invalid mission transition for " + missionId + ": " + this.missionStatus + " -> " + nextStatus);
        }
        this.missionStatus = nextStatus;
        this.updatedAt = TimeUtils.nowFormatted();
        if (nextStatus == MissionStatus.COMPLETED || nextStatus == MissionStatus.CANCELLED) {
            this.completedAt = this.updatedAt;
        }
        this.stateHistory.add(this.updatedAt + " -> " + nextStatus + " (Trip " + tripNumber + ")");
    }

    public void cancel(String reason) {
        transitionTo(MissionStatus.CANCELLED);
        this.cancellationReason = reason == null ? "Cancelled by operator" : reason;
    }

    public void hold(String reason) {
        if (missionStatus != MissionStatus.ON_HOLD) {
            transitionTo(MissionStatus.ON_HOLD);
        }
        this.routingSummary = reason == null || reason.isBlank() ? "Waiting for resources" : reason;
    }

    public void addRescued(int count) {
        if (count > 0) this.rescuedCount += count;
    }

    public void addTransportedInjured(int count) {
        if (count > 0) this.transportedInjuredCount += count;
    }

    public void addFuelConsumed(double liters) {
        if (liters > 0) this.fuelConsumed += liters;
    }

    public void incrementTripNumber() {
        this.tripNumber++;
    }

    public String getMissionId() { return missionId; }
    public DisasterZone getDisasterZone() { return disasterZone; }
    public RescueUnit getRescueUnit() { return rescueUnit; }
    public void setRescueUnit(RescueUnit rescueUnit) { this.rescueUnit = rescueUnit; }
    public MissionStatus getMissionStatus() { return missionStatus; }
    public int getRescuedCount() { return rescuedCount; }
    public int getTransportedInjuredCount() { return transportedInjuredCount; }
    public double getFuelConsumed() { return fuelConsumed; }
    public String getCreatedAt() { return createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public String getCompletedAt() { return completedAt; }
    public int getTripNumber() { return tripNumber; }
    public String getRoutingSummary() { return routingSummary; }
    public void setRoutingSummary(String routingSummary) { this.routingSummary = routingSummary; }
    public String getCancellationReason() { return cancellationReason; }
    public List<String> getStateHistory() { return List.copyOf(stateHistory); }

    @Override
    public String toReportEntry() {
        return String.format("%s | Zone: %s | Unit: %s | Status: %s | Trips: %d | Rescued: %d | Injured: %d | Fuel: %.1f L | Routing: %s",
                missionId,
                disasterZone != null ? disasterZone.getZoneId() : "N/A",
                rescueUnit != null ? rescueUnit.getUnitId() : "N/A",
                missionStatus, tripNumber, rescuedCount, transportedInjuredCount, fuelConsumed, routingSummary);
    }
}
