package com.sdrs.service;

import com.sdrs.exceptions.ShelterCapacityExceededException;
import com.sdrs.model.DisasterZone;
import com.sdrs.model.ReliefShelter;
import com.sdrs.util.DistanceCalculator;

import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class ShelterAllocationService {
    private final List<ReliefShelter> shelters;
    private final Set<String> sheltersUsed = new LinkedHashSet<>();

    public ShelterAllocationService(List<ReliefShelter> shelters) {
        this.shelters = shelters;
    }

    public ReliefShelter findNearestAvailableShelter(DisasterZone zone, int evacuees)
            throws ShelterCapacityExceededException {
        if (evacuees <= 0) {
            throw new IllegalArgumentException("Evacuee count must be positive.");
        }
        return shelters.stream()
                .filter(s -> s.hasSpace(evacuees))
                .min(Comparator.comparingDouble(s ->
                        DistanceCalculator.calculateRouteDistance(zone.getDistanceFromBase(), s.getDistanceFromBase())))
                .orElseThrow(() -> new ShelterCapacityExceededException(
                        "No single shelter can accommodate " + evacuees + " evacuees."));
    }

     


 
    public ShelterResult allocateEvacuees(DisasterZone zone, int evacuees)
            throws ShelterCapacityExceededException {
        int remaining = Math.max(0, evacuees);
        int allocated = 0;
        StringBuilder details = new StringBuilder();
        List<ShelterAllocation> allocations = new java.util.ArrayList<>();

        List<ReliefShelter> sorted = shelters.stream()
                .filter(s -> s.getAvailableCapacity() > 0)
                .sorted(Comparator.comparingDouble(s ->
                        DistanceCalculator.calculateRouteDistance(zone.getDistanceFromBase(), s.getDistanceFromBase())))
                .toList();

        for (ReliefShelter shelter : sorted) {
            if (remaining == 0) break;
            int space = shelter.getAvailableCapacity();
            if (space <= 0) continue;
            int take = Math.min(remaining, space);
            shelter.allocateCapacity(take);
            allocations.add(new ShelterAllocation(shelter, take));
            sheltersUsed.add(shelter.getShelterId() + " (" + shelter.getName() + ")");
            remaining -= take;
            allocated += take;
            if (details.length() > 0) details.append("; ");
            details.append(take).append("->").append(shelter.getShelterId());
        }

        if (allocated == 0 && evacuees > 0) {
            throw new ShelterCapacityExceededException("All relief shelters are full for zone " + zone.getZoneId());
        }
        return new ShelterResult(allocated, details.toString(), List.copyOf(allocations));
    }

    public void ensureCapacityForEvacuees(DisasterZone zone, int evacuees)
            throws ShelterCapacityExceededException {
        int available = shelters.stream().mapToInt(ReliefShelter::getAvailableCapacity).sum();
        if (available < evacuees) {
            throw new ShelterCapacityExceededException(String.format(
                    "Mission cannot complete yet. Increase shelter capacity by %d space(s) for %s.",
                    evacuees - available, zone.getZoneId()));
        }
    }

    public void rollbackAllocations(ShelterResult result) {
        if (result == null || result.allocations() == null) return;
        for (ShelterAllocation alloc : result.allocations()) {
            alloc.shelter().releaseCapacity(alloc.count());
        }
    }

    public List<ReliefShelter> getShelters() { return List.copyOf(shelters); }
    public Set<String> getSheltersUsed() { return Set.copyOf(sheltersUsed); }

    public record ShelterAllocation(ReliefShelter shelter, int count) {}

    public record ShelterResult(int allocatedCount, String routeSummary, List<ShelterAllocation> allocations) {
        public ShelterResult(int allocatedCount, String routeSummary) {
            this(allocatedCount, routeSummary, List.of());
        }
    }
}
