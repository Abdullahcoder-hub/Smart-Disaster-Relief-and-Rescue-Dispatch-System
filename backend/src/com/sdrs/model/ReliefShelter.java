package com.sdrs.model;

import com.sdrs.exceptions.ShelterCapacityExceededException;
import com.sdrs.interfaces.Reportable;

public class ReliefShelter implements Reportable {
    private final String shelterId;
    private final String name;
    private final String location;
    private final double distanceFromBase;
    private final int totalCapacity;
    private int occupiedCapacity;

    public ReliefShelter(String shelterId, String name, String location, double distanceFromBase,
                         int totalCapacity, int occupiedCapacity) {
        this.shelterId = shelterId;
        this.name = name;
        this.location = location;
        this.distanceFromBase = Math.max(0.5, distanceFromBase);
        this.totalCapacity = Math.max(0, totalCapacity);
        this.occupiedCapacity = Math.max(0, Math.min(occupiedCapacity, this.totalCapacity));
    }

    public int getAvailableCapacity() {
        return totalCapacity - occupiedCapacity;
    }

    public boolean hasSpace(int count) {
        return getAvailableCapacity() >= count;
    }

    public void allocateCapacity(int count) throws ShelterCapacityExceededException {
        if (count <= 0) {
            throw new IllegalArgumentException("Shelter allocation count must be positive.");
        }
        if (!hasSpace(count)) {
            throw new ShelterCapacityExceededException(
                    "Shelter " + shelterId + " (" + name + ") cannot accommodate " + count + " evacuees (available: " + getAvailableCapacity() + ")");
        }
        occupiedCapacity += count;
    }

    public void releaseCapacity(int count) {
        if (count <= 0) {
            throw new IllegalArgumentException("Shelter release count must be positive.");
        }
        if (count > occupiedCapacity) {
            throw new IllegalArgumentException("Cannot release " + count + " evacuees from shelter "
                    + shelterId + " (" + name + "); only " + occupiedCapacity + " are occupied.");
        }
        occupiedCapacity -= count;
    }

    public String getShelterId() { return shelterId; }
    public String getName() { return name; }
    public String getLocation() { return location; }
    public double getDistanceFromBase() { return distanceFromBase; }
    public int getTotalCapacity() { return totalCapacity; }
    public int getOccupiedCapacity() { return occupiedCapacity; }

    @Override
    public String toReportEntry() {
        return String.format("%s (%s) | Loc: %s | Occupied: %d/%d | Available: %d",
                shelterId, name, location, occupiedCapacity, totalCapacity, getAvailableCapacity());
    }
}
