package com.sdrs.engine;

import com.sdrs.enums.DisasterType;
import com.sdrs.enums.MissionStatus;
import com.sdrs.enums.TerrainType;
import com.sdrs.enums.UnitStatus;
import com.sdrs.enums.ZoneStatus;
import com.sdrs.exceptions.HospitalCapacityExceededException;
import com.sdrs.exceptions.IncompatibleTerrainException;
import com.sdrs.exceptions.InsufficientFuelException;
import com.sdrs.exceptions.InsufficientInventoryException;
import com.sdrs.exceptions.NoUnitAvailableException;
import com.sdrs.exceptions.SevereWeatherGroundException;
import com.sdrs.exceptions.ShelterCapacityExceededException;
import com.sdrs.exceptions.UnitUnderMaintenanceException;
import com.sdrs.fleet.AerialHelicopterUnit;
import com.sdrs.fleet.BoatRescueUnit;
import com.sdrs.fleet.CardiacMedicalUnit;
import com.sdrs.fleet.HeavySearchAndRescueUnit;
import com.sdrs.fleet.ReliefSupplyTruck;
import com.sdrs.fleet.RescueUnit;
import com.sdrs.model.DisasterZone;
import com.sdrs.model.Mission;
import com.sdrs.service.HospitalRoutingService;
import com.sdrs.service.InventoryService;
import com.sdrs.service.ShelterAllocationService;
import com.sdrs.util.IdGenerator;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

public class DispatchCenter {
    private final Map<String, DisasterZone> zones;
    private final List<RescueUnit> fleet;
    private final HospitalRoutingService hospitalService;
    private final ShelterAllocationService shelterService;
    private final InventoryService inventoryService;

    private final PriorityQueue<DisasterZone> zoneQueue = new PriorityQueue<>();
    private final List<Mission> missionHistory = new ArrayList<>();
    private final List<String> dispatchLogs = new ArrayList<>();
    private boolean retryingOnHoldMissions;

    public DispatchCenter(Map<String, DisasterZone> zones, List<RescueUnit> fleet,
                          HospitalRoutingService hospitalService,
                          ShelterAllocationService shelterService,
                          InventoryService inventoryService) {
        this.zones = zones;
        this.fleet = fleet;
        this.hospitalService = hospitalService;
        this.shelterService = shelterService;
        this.inventoryService = inventoryService;
        refreshPriorityQueue();
    }

    public void refreshPriorityQueue() {
        zoneQueue.clear();
        for (DisasterZone zone : zones.values()) {
            if (zone.needsRescue()) {
                zoneQueue.offer(zone);
            }
        }
    }

    public List<DisasterZone> getPriorityLeaderboard() {
        refreshPriorityQueue();
        List<DisasterZone> ordered = new ArrayList<>();
        PriorityQueue<DisasterZone> copy = new PriorityQueue<>(zoneQueue);
        while (!copy.isEmpty()) {
            ordered.add(copy.poll());
        }
        return ordered;
    }

    public DisasterZone selectHighestPriorityEligibleZone() {
        refreshPriorityQueue();
        return zoneQueue.peek();
    }

    public List<RescueUnit> findEligibleUnitsForRescue(DisasterZone zone) {
        List<RescueUnit> eligible = new ArrayList<>();
        for (RescueUnit unit : fleet) {
            if (unit.getStatus() != UnitStatus.IDLE) continue;
            if (unit.getActiveMission() != null) continue;
            if (unit.isMaintenanceStatus()) continue;
            if (!unit.isPassengerCapable()) continue;
            if (!unit.canOperateInTerrain(zone.getTerrainType())) continue;
            if (!unit.canOperateInWeather(zone.getWeatherType())) continue;
            if (!hasFuelForDispatch(unit, zone)) continue;
            if (unit instanceof CardiacMedicalUnit cmu && zone.getCriticalInjuryCount() > 0 && cmu.getTraumaKits() <= 0) {
                continue;
            }
            eligible.add(unit);
        }

        eligible.sort(Comparator.comparingDouble(u -> scoreUnitSuitability(u, zone)));
        return eligible;
    }

    private boolean hasFuelForDispatch(RescueUnit unit, DisasterZone zone) {
        double required = unit.calculateRoundTripFuel(zone.getDistanceFromBase());
        double refillable = Math.min(unit.getMaxFuelCapacity() - unit.getFuelLevel(),
                inventoryService.getInventory().getCentralFuel());
        return unit.getFuelLevel() + refillable >= required;
    }

     

 
    private double scoreUnitSuitability(RescueUnit unit, DisasterZone zone) {
        double etaMinutes = unit.estimateArrivalMinutes(zone.getDistanceFromBase());
        double fuelCost = unit.calculateRoundTripFuel(zone.getDistanceFromBase());
        int totalPeople = Math.max(1, zone.getTrappedCount() + zone.getInjuredCount());
        double tripsNeeded = Math.ceil((double) totalPeople / Math.max(1, unit.getCapacity()));

        double specializationBonus = 0.0;
        if (unit instanceof BoatRescueUnit && (zone.getTerrainType() == TerrainType.FLOODED || zone.getDisasterType() == DisasterType.FLOOD)) {
            specializationBonus -= 25.0;
        }
        if (unit instanceof CardiacMedicalUnit && zone.getCriticalInjuryCount() > 0) {
            specializationBonus -= 35.0;
        }
        if (unit instanceof HeavySearchAndRescueUnit && (zone.getTerrainType() == TerrainType.RUBBLE || zone.getDisasterType() == DisasterType.EARTHQUAKE || zone.getDisasterType() == DisasterType.BUILDING_COLLAPSE)) {
            specializationBonus -= 30.0;
        }
        if (unit instanceof AerialHelicopterUnit && zone.getDistanceFromBase() > 25.0) {
            specializationBonus -= 15.0;
        }
        return etaMinutes + (fuelCost * 0.25) + (tripsNeeded * 8.0) + specializationBonus;
    }

    public Mission dispatchHighestPriorityZone()
            throws NoUnitAvailableException, InsufficientInventoryException {
        DisasterZone topZone = selectHighestPriorityEligibleZone();
        if (topZone == null) {
            throw new NoUnitAvailableException("No active disaster zones currently require rescue dispatch.");
        }
        return dispatchZone(topZone);
    }

    public synchronized Mission dispatchZone(DisasterZone zone)
            throws NoUnitAvailableException, InsufficientInventoryException {
        if (zone == null || !zone.needsRescue()) {
            throw new NoUnitAvailableException("Zone does not require rescue or is invalid.");
        }

        List<RescueUnit> eligible = findEligibleUnitsForRescue(zone);
        if (eligible.isEmpty()) {
            return placeOnHold(zone, null, buildNoUnitReason(zone));
        }

        RescueUnit chosen = eligible.get(0);
        Mission mission = new Mission(IdGenerator.nextMissionId(), zone, chosen);
        missionHistory.add(mission);
        mission.transitionTo(MissionStatus.ASSIGNED);
        return executeShuttleMission(zone, chosen, mission);
    }

    public synchronized Mission dispatchSpecificUnit(DisasterZone zone, RescueUnit unit)
            throws IncompatibleTerrainException, SevereWeatherGroundException,
            InsufficientFuelException, UnitUnderMaintenanceException,
            NoUnitAvailableException, InsufficientInventoryException {
        if (zone == null || !zone.needsRescue()) {
            throw new NoUnitAvailableException("Zone does not require rescue or is invalid.");
        }
        if (unit == null) {
            throw new NoUnitAvailableException("Select a rescue unit to dispatch.");
        }
        if (unit.getStatus() != UnitStatus.IDLE || unit.getActiveMission() != null) {
            return placeOnHold(zone, unit,
                    "Waiting for rescue unit " + unit.getUnitId() + " to become available.");
        }
        if (!unit.isPassengerCapable()) {
            throw new NoUnitAvailableException("Unit " + unit.getUnitId() + " (" + unit.getCapacityType() + ") cannot transport civilians.");
        }
        if (unit.isMaintenanceStatus()) {
            return placeOnHold(zone, unit,
                    "Waiting for rescue unit " + unit.getUnitId() + " to leave maintenance.");
        }
        if (unit instanceof CardiacMedicalUnit cmu && zone.getCriticalInjuryCount() > 0
                && cmu.getTraumaKits() <= 0) {
            throw new NoUnitAvailableException("Unit " + unit.getUnitId() + " has no trauma kits for critical patients.");
        }
        if (!unit.canOperateInTerrain(zone.getTerrainType())) {
            throw new IncompatibleTerrainException(unit.getUnitId() + " cannot operate in " + zone.getTerrainType());
        }
        if (!unit.canOperateInWeather(zone.getWeatherType())) {
            throw new SevereWeatherGroundException(unit.getUnitId() + " grounded in " + zone.getWeatherType());
        }
        Mission mission = new Mission(IdGenerator.nextMissionId(), zone, unit);
        missionHistory.add(mission);
        mission.transitionTo(MissionStatus.ASSIGNED);
        return executeShuttleMission(zone, unit, mission);
    }

    private Mission executeShuttleMission(DisasterZone zone, RescueUnit unit, Mission mission) {
        if (mission.getMissionStatus() == MissionStatus.ON_HOLD) {
            mission.transitionTo(MissionStatus.ASSIGNED);
        } else if (mission.getMissionStatus() == MissionStatus.CREATED) {
            mission.transitionTo(MissionStatus.ASSIGNED);
        }
        mission.setRescueUnit(unit);
        unit.setActiveMission(mission);
        unit.changeStatus(UnitStatus.ASSIGNED);
        zone.setZoneStatus(ZoneStatus.UNDER_RESCUE);

        StringBuilder routeLog = new StringBuilder();
        boolean abortedDueToFacilityOrResource = false;

        try {
            while (zone.needsRescue()) {
                
                if (!unit.hasEnoughFuel(zone.getDistanceFromBase())) {
                    unit.changeStatus(UnitStatus.REFUELING);
                    double added = inventoryService.refuelUnitFromBase(
                            unit, mission.getMissionId() + ":REFUEL:T" + mission.getTripNumber()
                                    + ":F" + Double.toString(unit.getFuelLevel()));
                    dispatchLogs.add(mission.getMissionId() + " refueled " + unit.getUnitId() + " +" + String.format("%.1f L", added));
                    if (!unit.hasEnoughFuel(zone.getDistanceFromBase())) {
                        abortedDueToFacilityOrResource = true;
                        double shortfall = Math.max(0.0,
                                unit.calculateRoundTripFuel(zone.getDistanceFromBase()) - unit.getFuelLevel());
                        routeLog.append("RESTOCK REQUIRED: fuel (need ")
                                .append(String.format("%.1f L", shortfall))
                                .append(" more for the next round trip). ");
                        break;
                    }
                }

                
                int batchCapacity = unit.getCapacity();
                int criticalToMove = Math.min(zone.getCriticalInjuryCount(), batchCapacity);
                int otherInjuredToMove = Math.min(
                        Math.max(0, zone.getInjuredCount() - criticalToMove),
                        Math.max(0, batchCapacity - criticalToMove));

                int availableMedicalKits = inventoryService.getInventory().getMedicalKits();
                int suppliedCriticalToMove = Math.min(criticalToMove, availableMedicalKits);
                int suppliedOtherInjuredToMove = Math.min(otherInjuredToMove,
                        Math.max(0, availableMedicalKits - suppliedCriticalToMove));

                
                HospitalRoutingService.AllocationResult hospRes = null;
                int actualHospAllocated = 0;
                int actualCriticalAllocated = 0;
                if (suppliedCriticalToMove + suppliedOtherInjuredToMove > 0) {
                    try {
                        hospRes = hospitalService.routePatients(zone,
                                suppliedCriticalToMove, suppliedOtherInjuredToMove);
                        actualCriticalAllocated = hospRes.criticalAllocated();
                        actualHospAllocated = hospRes.totalAllocated();
                        if (!hospRes.routeSummary().isEmpty()) {
                            routeLog.append("[T").append(mission.getTripNumber()).append(" Hosp: ").append(hospRes.routeSummary()).append("] ");
                        }
                    } catch (HospitalCapacityExceededException e) {
                        routeLog.append("[T").append(mission.getTripNumber()).append(" Hosp FULL] ");
                    }
                }

                
                int remainingSeats = Math.max(0, batchCapacity - actualHospAllocated);
                int availableFood = inventoryService.getInventory().getFoodRations();
                int evacueesToMove = Math.min(Math.min(zone.getTrappedCount(), remainingSeats), availableFood);

                
                ShelterAllocationService.ShelterResult shRes = null;
                int actualShelterAllocated = 0;
                if (evacueesToMove > 0) {
                    try {
                        shRes = shelterService.allocateEvacuees(zone, evacueesToMove);
                        actualShelterAllocated = shRes.allocatedCount();
                        if (!shRes.routeSummary().isEmpty()) {
                            routeLog.append("[T").append(mission.getTripNumber()).append(" Shelter: ").append(shRes.routeSummary()).append("] ");
                        }
                    } catch (ShelterCapacityExceededException e) {
                        routeLog.append("[T").append(mission.getTripNumber()).append(" Shelter FULL] ");
                    }
                }

                int totalMovedThisTrip = actualHospAllocated + actualShelterAllocated;
                if (totalMovedThisTrip == 0) {
                    abortedDueToFacilityOrResource = true;
                    routeLog.append("Halted: no civilians could be transported. ");
                    if (zone.getInjuredCount() > 0 && availableMedicalKits == 0) {
                        routeLog.append("RESTOCK REQUIRED: medical kits (at least 1 kit). ");
                    }
                    if (zone.getTrappedCount() > 0 && availableFood == 0) {
                        routeLog.append("RESTOCK REQUIRED: food rations (at least 1 ration). ");
                    }
                    if (zone.getInjuredCount() > 0 && availableMedicalKits > 0 && hospRes == null) {
                        routeLog.append("RESTOCK REQUIRED: hospital beds for injured patients. ");
                    }
                    if (zone.getTrappedCount() > 0 && availableFood > 0 && shRes == null) {
                        routeLog.append("RESTOCK REQUIRED: shelter capacity for evacuees. ");
                    }
                    break;
                }

                
                String tripKey = mission.getMissionId() + ":TRIP" + mission.getTripNumber();
                int medKitsNeeded = Math.min(inventoryService.getInventory().getMedicalKits(), actualHospAllocated);
                int foodNeeded = Math.min(inventoryService.getInventory().getFoodRations(), actualShelterAllocated);
                int equipNeeded = (zone.getTerrainType() == TerrainType.RUBBLE && mission.getTripNumber() == 1)
                        ? Math.min(1, inventoryService.getInventory().getRescueEquipment()) : 0;

                boolean suppliesIssued = false;
                int traumaKitsUsed = 0;
                try {
                    
                    unit.deploy(zone); 
                    mission.transitionTo(MissionStatus.EN_ROUTE);

                    unit.changeStatus(UnitStatus.ON_SITE);
                    unit.setCurrentLocation(zone.getZoneId());
                    mission.transitionTo(MissionStatus.ON_SITE_RESCUING);

                    
                    inventoryService.issueMissionSupplies(foodNeeded, medKitsNeeded, 0, equipNeeded, tripKey);
                    suppliesIssued = true;
                    if (unit instanceof CardiacMedicalUnit cmu && actualCriticalAllocated > 0) {
                        int availableTrauma = cmu.getTraumaKits();
                        traumaKitsUsed = Math.min(availableTrauma, actualCriticalAllocated);
                        cmu.useTraumaKits(traumaKitsUsed);
                    }

                    
                    unit.changeStatus(UnitStatus.RETURNING);
                    unit.setCurrentLocation("Returning from " + zone.getZoneId());
                    mission.transitionTo(MissionStatus.RETURNING_TO_BASE);

                    double tripFuel = unit.calculateBaseRoundTripFuel(zone.getDistanceFromBase());
                    unit.consumeFuel(tripFuel);
                    mission.addFuelConsumed(tripFuel);
                } catch (IncompatibleTerrainException | SevereWeatherGroundException |
                         InsufficientFuelException | UnitUnderMaintenanceException |
                         InsufficientInventoryException tripEx) {
                    
                    hospitalService.rollbackAllocations(hospRes);
                    shelterService.rollbackAllocations(shRes);
                    if (suppliesIssued) {
                        inventoryService.rollbackMissionSupplies(foodNeeded, medKitsNeeded, 0, equipNeeded, tripKey);
                    }
                    if (traumaKitsUsed > 0 && unit instanceof CardiacMedicalUnit cmu) {
                        cmu.restockTraumaKits(traumaKitsUsed);
                    }
                    routeLog.append("[T").append(mission.getTripNumber()).append(" Rolled back: ").append(tripEx.getMessage()).append("] ");
                    if (tripEx instanceof InsufficientInventoryException) {
                        abortedDueToFacilityOrResource = true;
                        routeLog.append("[T").append(mission.getTripNumber())
                                .append(" waiting for inventory: ").append(tripEx.getMessage()).append("] ");
                    } else if (mission.getRescuedCount() == 0 && mission.getTransportedInjuredCount() == 0) {
                        mission.cancel(tripEx.getMessage());
                    } else {
                        abortedDueToFacilityOrResource = true;
                    }
                    break;
                }

                
                zone.applyRescuedCivilians(actualShelterAllocated, actualHospAllocated, actualCriticalAllocated);
                mission.addRescued(totalMovedThisTrip);
                mission.addTransportedInjured(actualHospAllocated);

                
                unit.changeStatus(UnitStatus.REFUELING);
                if (zone.needsRescue() && inventoryService.getInventory().getCentralFuel() > 0) {
                    inventoryService.refuelUnitFromBase(unit, tripKey + ":POST_REFUEL");
                }
                unit.changeStatus(UnitStatus.RESTOCKING);
                unit.setCurrentLocation("CENTRAL_BASE");

                if (zone.needsRescue()) {
                    mission.incrementTripNumber();
                } else {
                    break;
                }
            }

            if (mission.getMissionStatus() != MissionStatus.CANCELLED) {
                if (abortedDueToFacilityOrResource && mission.getRescuedCount() == 0 && mission.getTransportedInjuredCount() == 0) {
                    mission.hold("Waiting for hospital, shelter, or response resources: " + routeLog);
                } else if (abortedDueToFacilityOrResource) {
                    mission.hold("Waiting for additional hospital, shelter, or response resources: " + routeLog);
                } else if (mission.getMissionStatus() == MissionStatus.ASSIGNED) {
                    mission.cancel("Aborted before departure: " + routeLog);
                } else {
                    mission.transitionTo(MissionStatus.COMPLETED);
                }
            }
        } catch (InsufficientInventoryException e) {
            if (mission.getRescuedCount() == 0 && mission.getTransportedInjuredCount() == 0) {
                if (mission.getMissionStatus() != MissionStatus.CANCELLED) {
                    mission.hold("Waiting for inventory: " + e.getMessage());
                }
            } else if (mission.getMissionStatus() == MissionStatus.RETURNING_TO_BASE) {
                routeLog.append("Halted on subsequent trip: ").append(e.getMessage());
                mission.hold("Waiting for inventory: " + e.getMessage());
            }
        } finally {
            unit.setActiveMission(null);
            if (!unit.isMaintenanceStatus()) {
                unit.changeStatus(UnitStatus.IDLE);
                unit.setCurrentLocation("CENTRAL_BASE");
            }
            if (!zone.needsRescue()) {
                zone.setZoneStatus(ZoneStatus.RESOLVED);
            } else {
                zone.setZoneStatus(ZoneStatus.ACTIVE);
            }
            String routeSummary = routeLog.toString().trim();
            if (mission.getMissionStatus() == MissionStatus.ON_HOLD) {
                mission.setRoutingSummary("ON HOLD: " + buildReadableHoldSummary(mission));
            } else {
                mission.setRoutingSummary(routeSummary);
            }
            refreshPriorityQueue();
            dispatchLogs.add(mission.toReportEntry());
            if (!retryingOnHoldMissions && mission.getMissionStatus() != MissionStatus.ON_HOLD) {
                retryOnHoldMissions();
            }
        }
        return mission;
    }

    private String buildReadableHoldSummary(Mission mission) {
        String requirement;
        try {
            requirement = getMissionRestockPlan(mission.getMissionId()).toDisplayText();
        } catch (HospitalCapacityExceededException | ShelterCapacityExceededException
                 | InsufficientFuelException | NoUnitAvailableException | IllegalStateException e) {
            requirement = e.getMessage();
        }
        return requirement + " The rescue team will automatically dispatch when the required resources and capacity are available.";
    }

    private Mission placeOnHold(DisasterZone zone, RescueUnit preferredUnit, String reason) {
        Mission held = missionHistory.stream()
                .filter(mission -> mission.getMissionStatus() == MissionStatus.ON_HOLD
                        && mission.getDisasterZone() == zone)
                .findFirst().orElse(null);
        if (held == null) {
            held = new Mission(IdGenerator.nextMissionId(), zone, preferredUnit);
            missionHistory.add(held);
            held.transitionTo(MissionStatus.ON_HOLD);
        } else if (preferredUnit != null) {
            held.setRescueUnit(preferredUnit);
        }
        held.hold(reason + " The rescue team will automatically dispatch when the required resource or team becomes available.");
        zone.setZoneStatus(ZoneStatus.ACTIVE);
        refreshPriorityQueue();
        dispatchLogs.add(held.toReportEntry());
        return held;
    }

    public synchronized MissionRestockPlan getMissionRestockPlan(String missionId)
            throws HospitalCapacityExceededException, ShelterCapacityExceededException,
            InsufficientFuelException, NoUnitAvailableException {
        Mission mission = findMission(missionId);
        if (mission.getMissionStatus() != MissionStatus.ON_HOLD) {
            throw new IllegalStateException("Mission " + missionId + " is not on hold.");
        }

        DisasterZone zone = mission.getDisasterZone();
        RescueUnit unit = mission.getRescueUnit();
        if (zone == null || !zone.needsRescue()) {
            throw new IllegalStateException("Mission " + missionId + " has no remaining civilians to rescue.");
        }
        if (unit == null || !fleet.contains(unit) || unit.getStatus() != UnitStatus.IDLE
                || unit.getActiveMission() != null
                || unit.isMaintenanceStatus() || !unit.isPassengerCapable()
                || !unit.canOperateInTerrain(zone.getTerrainType())
                || !unit.canOperateInWeather(zone.getWeatherType())
                || unit.getCapacity() <= 0) {
            throw new NoUnitAvailableException("The assigned rescue unit is not available to resume mission " + missionId + ".");
        }
        if (unit instanceof CardiacMedicalUnit cmu && zone.getCriticalInjuryCount() > 0
                && cmu.getTraumaKits() <= 0) {
            throw new NoUnitAvailableException("Unit " + unit.getUnitId()
                    + " needs trauma kits before it can resume this mission.");
        }

        hospitalService.ensureCapacityForPatients(zone, zone.getCriticalInjuryCount(),
                Math.max(0, zone.getInjuredCount() - zone.getCriticalInjuryCount()));
        shelterService.ensureCapacityForEvacuees(zone, zone.getTrappedCount());

        int peopleRemaining = zone.getTrappedCount() + zone.getInjuredCount();
        int tripsRemaining = (peopleRemaining + unit.getCapacity() - 1) / unit.getCapacity();
        double tripFuel = unit.calculateBaseRoundTripFuel(zone.getDistanceFromBase());
        double safeFuelForFirstTrip = unit.calculateRoundTripFuel(zone.getDistanceFromBase());
        if (safeFuelForFirstTrip > unit.getMaxFuelCapacity()) {
            throw new InsufficientFuelException(String.format(
                    "Unit %s cannot carry enough fuel for this route (needs %.1f L including reserve; "
                            + "tank capacity is %.1f L). Assign a unit with a larger fuel capacity.",
                    unit.getUnitId(), safeFuelForFirstTrip, unit.getMaxFuelCapacity()));
        }

        double fuelNeeded = Math.max(0.0, safeFuelForFirstTrip
                + Math.max(0, tripsRemaining - 1) * tripFuel
                - unit.getFuelLevel() - inventoryService.getInventory().getCentralFuel());
        int foodNeeded = Math.max(0,
                zone.getTrappedCount() - inventoryService.getInventory().getFoodRations());
        int medicalKitsNeeded = Math.max(0,
                zone.getInjuredCount() - inventoryService.getInventory().getMedicalKits());
        return new MissionRestockPlan(fuelNeeded, foodNeeded, medicalKitsNeeded);
    }

    public synchronized Mission restockAndResumeHeldMission(String missionId)
            throws HospitalCapacityExceededException, ShelterCapacityExceededException,
            InsufficientFuelException, NoUnitAvailableException, InsufficientInventoryException {
        MissionRestockPlan plan = getMissionRestockPlan(missionId);
        Mission mission = findMission(missionId);
        inventoryService.restockForMission(plan.fuelLiters(), plan.foodRations(),
                plan.medicalKits(), missionId);

        List<RescueUnit> eligible = findEligibleUnitsForRescue(mission.getDisasterZone());
        RescueUnit unit = eligible.stream()
                .filter(candidate -> candidate == mission.getRescueUnit())
                .findFirst()
                .orElseThrow(() -> new NoUnitAvailableException(
                        "The assigned rescue unit is not ready to resume mission " + missionId + "."));

        boolean wasRetrying = retryingOnHoldMissions;
        retryingOnHoldMissions = true;
        try {
            executeShuttleMission(mission.getDisasterZone(), unit, mission);
        } finally {
            retryingOnHoldMissions = wasRetrying;
        }
        return mission;
    }

    private Mission findMission(String missionId) {
        return missionHistory.stream()
                .filter(mission -> mission.getMissionId().equals(missionId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Mission not found: " + missionId));
    }

    public synchronized List<Mission> retryOnHoldMissions() {
        if (retryingOnHoldMissions) return List.of();
        retryingOnHoldMissions = true;
        List<Mission> attempted = new ArrayList<>();
        try {
            List<Mission> heldMissions = missionHistory.stream()
                    .filter(mission -> mission.getMissionStatus() == MissionStatus.ON_HOLD)
                    .sorted(Comparator.comparingDouble(
                            (Mission mission) -> mission.getDisasterZone() == null
                                    ? 0.0 : mission.getDisasterZone().calculateSeverityScore()).reversed())
                    .toList();
            for (Mission mission : heldMissions) {
                DisasterZone zone = mission.getDisasterZone();
                if (zone == null || !zone.needsRescue()) {
                    mission.transitionTo(MissionStatus.COMPLETED);
                    mission.setRoutingSummary("Incident no longer requires rescue.");
                    continue;
                }

                List<RescueUnit> eligible = findEligibleUnitsForRescue(zone);
                RescueUnit preferred = mission.getRescueUnit();
                RescueUnit unit = preferred != null && fleet.contains(preferred)
                        ? eligible.stream().filter(candidate -> candidate == preferred).findFirst().orElse(null)
                        : eligible.stream().findFirst().orElse(null);
                if (unit == null) continue;

                attempted.add(mission);
                executeShuttleMission(zone, unit, mission);
            }
        } finally {
            retryingOnHoldMissions = false;
            refreshPriorityQueue();
        }
        return List.copyOf(attempted);
    }

    public Mission dispatchSupplyTruck(DisasterZone zone, int foodPacks, int tents)
            throws NoUnitAvailableException, InsufficientInventoryException {
        ReliefSupplyTruck truck = null;
        for (RescueUnit unit : fleet) {
            if (unit instanceof ReliefSupplyTruck t
                    && t.getStatus() == UnitStatus.IDLE
                    && t.getActiveMission() == null
                    && !t.isMaintenanceStatus()
                    && t.canOperateInTerrain(zone.getTerrainType())
                    && t.canOperateInWeather(zone.getWeatherType())
                    && t.hasEnoughFuel(zone.getDistanceFromBase())) {
                truck = t;
                break;
            }
        }
        if (truck == null) {
            throw new NoUnitAvailableException("No eligible ReliefSupplyTruck available for " + zone.getZoneId());
        }

        Mission mission = new Mission(IdGenerator.nextMissionId(), zone, truck);
        missionHistory.add(mission);
        String key = mission.getMissionId() + ":SUPPLY";

        inventoryService.issueMissionSupplies(foodPacks, 0, tents, 0, key);
        truck.loadSupplies(foodPacks, tents);
        truck.setActiveMission(mission);
        mission.transitionTo(MissionStatus.ASSIGNED);
        truck.changeStatus(UnitStatus.ASSIGNED);

        try {
            truck.deploy(zone);
            mission.transitionTo(MissionStatus.EN_ROUTE);
            truck.changeStatus(UnitStatus.ON_SITE);
            mission.transitionTo(MissionStatus.ON_SITE_RESCUING);
            truck.changeStatus(UnitStatus.RETURNING);
            mission.transitionTo(MissionStatus.RETURNING_TO_BASE);

            double fuel = truck.calculateBaseRoundTripFuel(zone.getDistanceFromBase());
            truck.consumeFuel(fuel);
            mission.addFuelConsumed(fuel);
            mission.setRoutingSummary("Delivered " + foodPacks + " food packs & " + tents + " tents to " + zone.getZoneId());
            mission.transitionTo(MissionStatus.COMPLETED);
        } catch (IncompatibleTerrainException | SevereWeatherGroundException |
                 InsufficientFuelException | UnitUnderMaintenanceException e) {
            inventoryService.rollbackMissionSupplies(foodPacks, 0, tents, 0, key);
            truck.loadSupplies(0, 0);
            mission.setRoutingSummary("Cancelled & supplies rolled back: " + e.getMessage());
            mission.cancel(e.getMessage());
        } finally {
            truck.setActiveMission(null);
            if (!truck.isMaintenanceStatus()) {
                truck.changeStatus(UnitStatus.IDLE);
                truck.setCurrentLocation("CENTRAL_BASE");
            }
            dispatchLogs.add(mission.toReportEntry());
        }
        return mission;
    }

    public synchronized void cancelMission(String missionId, String reason) {
        if (missionId == null || missionId.isBlank()) {
            throw new IllegalArgumentException("Mission ID cannot be blank.");
        }
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Cancellation reason is required.");
        }
        for (Mission m : missionHistory) {
            if (m.getMissionId().equalsIgnoreCase(missionId.trim())) {
                m.cancel(reason.trim());
                RescueUnit u = m.getRescueUnit();
                if (u != null && u.getActiveMission() == m) {
                    u.setActiveMission(null);
                    if (!u.isMaintenanceStatus()) {
                        u.changeStatus(UnitStatus.IDLE);
                        u.setCurrentLocation("CENTRAL_BASE");
                    }
                }
                if (m.getDisasterZone() != null && m.getDisasterZone().needsRescue()) {
                    m.getDisasterZone().setZoneStatus(ZoneStatus.MONITORING);
                }
                refreshPriorityQueue();
                dispatchLogs.add("CANCELLED " + missionId + ": " + reason.trim());
                retryOnHoldMissions();
                return;
            }
        }
        throw new IllegalArgumentException("Mission not found: " + missionId);
    }

    private String buildNoUnitReason(DisasterZone zone) {
        boolean anyIdle = fleet.stream().anyMatch(u -> u.getStatus() == UnitStatus.IDLE && u.isPassengerCapable());
        if (!anyIdle) return "All passenger-capable rescue units are currently busy or in maintenance.";
        boolean anyTerrain = fleet.stream().anyMatch(u -> u.getStatus() == UnitStatus.IDLE && u.isPassengerCapable() && u.canOperateInTerrain(zone.getTerrainType()));
        if (!anyTerrain) return "No idle unit is compatible with terrain " + zone.getTerrainType();
        boolean anyWeather = fleet.stream().anyMatch(u -> u.getStatus() == UnitStatus.IDLE && u.isPassengerCapable() && u.canOperateInTerrain(zone.getTerrainType()) && u.canOperateInWeather(zone.getWeatherType()));
        if (!anyWeather) return "Eligible units grounded due to severe weather: " + zone.getWeatherType();
        return String.format("RESTOCK REQUIRED: central fuel for a %.1f km round trip; available reserve %.1f L.",
                zone.getDistanceFromBase(), inventoryService.getInventory().getCentralFuel());
    }

    public List<Mission> getMissionHistory() { return List.copyOf(missionHistory); }
    public List<String> getDispatchLogs() { return List.copyOf(dispatchLogs); }
    public void restoreMissionHistory(List<Mission> loaded) {
        if (loaded != null) {
            missionHistory.clear();
            missionHistory.addAll(loaded);
        }
    }

    public record MissionRestockPlan(double fuelLiters, int foodRations, int medicalKits) {
        public String toDisplayText() {
            List<String> shortages = new ArrayList<>();
            if (fuelLiters > 0.000001) shortages.add(String.format("%.1f L of fuel", fuelLiters));
            if (foodRations > 0) {
                shortages.add(foodRations + (foodRations == 1 ? " food ration" : " food rations"));
            }
            if (medicalKits > 0) {
                shortages.add(medicalKits + (medicalKits == 1 ? " medical kit" : " medical kits"));
            }
            return shortages.isEmpty()
                    ? "Current base supplies are sufficient for the remaining mission."
                    : "To complete the remaining mission, provide: " + String.join(", ", shortages) + ".";
        }
    }
}
