package com.sdrs.service;

import com.sdrs.enums.BedType;
import com.sdrs.exceptions.HospitalCapacityExceededException;
import com.sdrs.model.DisasterZone;
import com.sdrs.model.Hospital;
import com.sdrs.util.DistanceCalculator;

import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class HospitalRoutingService {
    private final List<Hospital> hospitals;
    private final Set<String> hospitalsUsed = new LinkedHashSet<>();

    public HospitalRoutingService(List<Hospital> hospitals) {
        this.hospitals = hospitals;
    }

    public Hospital findNearestAvailableHospital(DisasterZone zone, BedType bedType, int requiredBeds)
            throws HospitalCapacityExceededException {
        if (requiredBeds <= 0) {
            throw new IllegalArgumentException("Required beds must be positive.");
        }
        return hospitals.stream()
                .filter(h -> h.hasAvailableBeds(bedType, requiredBeds))
                .min(Comparator.comparingDouble(h ->
                        DistanceCalculator.calculateRouteDistance(zone.getDistanceFromBase(), h.getDistanceFromBase())))
                .orElseThrow(() -> new HospitalCapacityExceededException(
                        "No hospital has " + requiredBeds + " available " + bedType + " beds."));
    }

     


 
    public AllocationResult routePatients(DisasterZone zone, int criticalCount, int nonCriticalCount)
            throws HospitalCapacityExceededException {
        int remainingCritical = Math.max(0, criticalCount);
        int remainingGeneral = Math.max(0, nonCriticalCount);
        int allocatedCritical = 0;
        int allocatedGeneral = 0;
        StringBuilder details = new StringBuilder();
        List<BedAllocation> allocations = new java.util.ArrayList<>();

        
        while (remainingCritical > 0) {
            Hospital target = findAnyHospitalWithOneBed(zone, BedType.ICU);
            BedType chosenType = BedType.ICU;
            if (target == null) {
                target = findAnyHospitalWithOneBed(zone, BedType.TRAUMA);
                chosenType = BedType.TRAUMA;
            }
            if (target == null) {
                break;
            }
            int take = Math.min(remainingCritical, target.getAvailableBeds(chosenType));
            target.allocateBeds(chosenType, take);
            allocations.add(new BedAllocation(target, chosenType, take));
            hospitalsUsed.add(target.getHospitalId() + " (" + target.getName() + ")");
            remainingCritical -= take;
            allocatedCritical += take;
            if (details.length() > 0) details.append("; ");
            details.append(take).append(" ").append(chosenType).append("->").append(target.getHospitalId());
        }

        
        while (remainingGeneral > 0) {
            Hospital target = findAnyHospitalWithOneBed(zone, BedType.GENERAL);
            BedType chosenType = BedType.GENERAL;
            if (target == null) {
                target = findAnyHospitalWithOneBed(zone, BedType.TRAUMA);
                chosenType = BedType.TRAUMA;
            }
            if (target == null) {
                break;
            }
            int take = Math.min(remainingGeneral, target.getAvailableBeds(chosenType));
            target.allocateBeds(chosenType, take);
            allocations.add(new BedAllocation(target, chosenType, take));
            hospitalsUsed.add(target.getHospitalId() + " (" + target.getName() + ")");
            remainingGeneral -= take;
            allocatedGeneral += take;
            if (details.length() > 0) details.append("; ");
            details.append(take).append(" ").append(chosenType).append("->").append(target.getHospitalId());
        }

        int totalAllocated = allocatedCritical + allocatedGeneral;
        if (totalAllocated == 0 && (criticalCount + nonCriticalCount) > 0) {
            throw new HospitalCapacityExceededException("All hospitals are at full capacity for zone " + zone.getZoneId());
        }
        return new AllocationResult(allocatedCritical, allocatedGeneral, details.toString(), List.copyOf(allocations));
    }

    public void ensureCapacityForPatients(DisasterZone zone, int criticalCount, int nonCriticalCount)
            throws HospitalCapacityExceededException {
        int icuBeds = hospitals.stream().mapToInt(Hospital::getIcuBedsAvailable).sum();
        int traumaBeds = hospitals.stream().mapToInt(Hospital::getTraumaBedsAvailable).sum();
        int generalBeds = hospitals.stream().mapToInt(Hospital::getGeneralBedsAvailable).sum();

        int criticalTraumaNeeded = Math.max(0, criticalCount - icuBeds);
        int criticalShortfall = Math.max(0, criticalTraumaNeeded - traumaBeds);
        int traumaLeftForGeneral = Math.max(0, traumaBeds - criticalTraumaNeeded);
        int generalShortfall = Math.max(0, nonCriticalCount - generalBeds - traumaLeftForGeneral);

        if (criticalShortfall > 0 || generalShortfall > 0) {
            List<String> shortages = new java.util.ArrayList<>();
            if (criticalShortfall > 0) {
                shortages.add(criticalShortfall + " ICU/trauma bed" + (criticalShortfall == 1 ? "" : "s"));
            }
            if (generalShortfall > 0) {
                shortages.add(generalShortfall + " general/trauma bed" + (generalShortfall == 1 ? "" : "s"));
            }
            throw new HospitalCapacityExceededException("Mission cannot complete yet. Increase hospital bed capacity by "
                    + String.join(" and ", shortages) + " for " + zone.getZoneId() + ".");
        }
    }

    public void rollbackAllocations(AllocationResult result) {
        if (result == null || result.allocations() == null) return;
        for (BedAllocation alloc : result.allocations()) {
            alloc.hospital().rollbackBeds(alloc.bedType(), alloc.count());
        }
    }

    private Hospital findAnyHospitalWithOneBed(DisasterZone zone, BedType bedType) {
        return hospitals.stream()
                .filter(h -> h.hasAvailableBeds(bedType, 1))
                .min(Comparator.comparingDouble(h ->
                        DistanceCalculator.calculateRouteDistance(zone.getDistanceFromBase(), h.getDistanceFromBase())))
                .orElse(null);
    }

    public List<Hospital> getHospitals() { return List.copyOf(hospitals); }
    public Set<String> getHospitalsUsed() { return Set.copyOf(hospitalsUsed); }

    public record BedAllocation(Hospital hospital, BedType bedType, int count) {}

    public record AllocationResult(int criticalAllocated, int generalAllocated, String routeSummary,
                                   List<BedAllocation> allocations) {
        public AllocationResult(int criticalAllocated, int generalAllocated, String routeSummary) {
            this(criticalAllocated, generalAllocated, routeSummary, List.of());
        }

        public int totalAllocated() {
            return criticalAllocated + generalAllocated;
        }
    }
}
