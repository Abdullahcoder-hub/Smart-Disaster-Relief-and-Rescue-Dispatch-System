package com.sdrs;

import com.sdrs.alerts.AlertSource;
import com.sdrs.alerts.OfflineSMSAlert;
import com.sdrs.engine.DispatchCenter;
import com.sdrs.engine.OfflineAlertBuffer;
import com.sdrs.engine.VerificationEngine;
import com.sdrs.enums.MissionStatus;
import com.sdrs.fleet.RescueUnit;
import com.sdrs.io.AuditReportExporter;
import com.sdrs.io.DataLoader;
import com.sdrs.io.DataPersistence;
import com.sdrs.model.BaseInventory;
import com.sdrs.model.DisasterZone;
import com.sdrs.model.Hospital;
import com.sdrs.model.Mission;
import com.sdrs.model.ReliefShelter;
import com.sdrs.model.ReporterProfile;
import com.sdrs.service.HospitalRoutingService;
import com.sdrs.service.InventoryService;
import com.sdrs.service.ShelterAllocationService;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class SDRSApplication {
    private final Path dataDir;
    private final Path reportsDir;

    private final Map<String, DisasterZone> zones;
    private final List<RescueUnit> fleet;
    private final List<Hospital> hospitals = new ArrayList<>();
    private final List<ReliefShelter> shelters = new ArrayList<>();
    private final Map<String, ReporterProfile> reporters;
    private final BaseInventory inventory;

    private final HospitalRoutingService hospitalService;
    private final ShelterAllocationService shelterService;
    private final InventoryService inventoryService;
    private final VerificationEngine verificationEngine;
    private final OfflineAlertBuffer smsBuffer;
    private final DispatchCenter dispatchCenter;
    private final DataPersistence persistence;
    private final AuditReportExporter auditExporter;
    private final List<String> loadWarnings;

    public SDRSApplication(Path dataDir, Path reportsDir) {
        this.dataDir = dataDir;
        this.reportsDir = reportsDir;
        DataLoader loader = new DataLoader();

        this.zones = loader.loadZones(dataDir.resolve("zone_telemetry.txt"));
        this.fleet = loader.loadFleet(dataDir.resolve("fleet_data.txt"));
        loader.loadFacilities(dataDir.resolve("facilities_data.txt"), hospitals, shelters);
        this.reporters = loader.loadReporters(dataDir.resolve("reporter_data.txt"));
        this.inventory = loader.loadInventory(dataDir.resolve("inventory_data.txt"));

        this.hospitalService = new HospitalRoutingService(hospitals);
        this.shelterService = new ShelterAllocationService(shelters);
        this.inventoryService = new InventoryService(inventory);
        this.verificationEngine = new VerificationEngine(zones, reporters, fleet);
        this.smsBuffer = new OfflineAlertBuffer();
        this.dispatchCenter = new DispatchCenter(zones, fleet, hospitalService, shelterService, inventoryService);
        this.persistence = new DataPersistence();
        this.auditExporter = new AuditReportExporter();

        List<Mission> loadedMissions = loader.loadMissionHistory(dataDir.resolve("mission_history.txt"), zones, fleet);
        dispatchCenter.restoreMissionHistory(loadedMissions);
        List<AlertSource> loadedAlerts = loader.loadAlertHistory(dataDir.resolve("alert_history.txt"));
        verificationEngine.restoreAlertHistory(loadedAlerts);
        loader.loadSmsQueue(dataDir.resolve("sms_queue.txt"), smsBuffer);
        this.loadWarnings = loader.getLoadWarnings();
    }

    public List<DisasterZone> getZones() {
        return List.copyOf(zones.values());
    }

    public List<String> getLoadWarnings() {
        return loadWarnings;
    }

    public List<RescueUnit> getFleet() {
        return List.copyOf(fleet);
    }

    public List<Hospital> getHospitals() {
        return List.copyOf(hospitals);
    }

    public List<ReliefShelter> getShelters() {
        return List.copyOf(shelters);
    }

    public Map<String, ReporterProfile> getReporters() {
        return Map.copyOf(reporters);
    }

    public BaseInventory getInventory() {
        return inventory;
    }

    public VerificationEngine getVerificationEngine() {
        return verificationEngine;
    }

    public OfflineAlertBuffer getSmsBuffer() {
        return smsBuffer;
    }

    public DispatchCenter getDispatchCenter() {
        return dispatchCenter;
    }

    public InventoryService getInventoryService() {
        return inventoryService;
    }

    public void addZone(DisasterZone zone) {
        if (zones.putIfAbsent(zone.getZoneId(), zone) != null) {
            throw new IllegalArgumentException("Zone already exists: " + zone.getZoneId());
        }
        dispatchCenter.refreshPriorityQueue();
    }

    public void addRescueUnit(RescueUnit unit) {
        if (unit == null || unit.getUnitId() == null || unit.getUnitId().isBlank()) {
            throw new IllegalArgumentException("Rescue unit ID is required.");
        }
        if (fleet.stream().anyMatch(existing ->
                existing.getUnitId().equalsIgnoreCase(unit.getUnitId()))) {
            throw new IllegalArgumentException("A rescue unit with that ID already exists.");
        }
        fleet.add(unit);
        dispatchCenter.refreshPriorityQueue();
        dispatchCenter.retryOnHoldMissions();
    }

    public void removeRescueUnit(String unitId) {
        RescueUnit unit = fleet.stream()
                .filter(existing -> existing.getUnitId().equalsIgnoreCase(unitId))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Rescue unit not found: " + unitId));
        if (unit.getActiveMission() != null) {
            throw new IllegalStateException("Cannot remove a rescue unit assigned to an active mission.");
        }
        if (dispatchCenter.getMissionHistory().stream().anyMatch(mission ->
                mission.getMissionStatus() == MissionStatus.ON_HOLD
                        && mission.getRescueUnit() == unit)) {
            throw new IllegalStateException("Cannot remove a rescue unit reserved for an on-hold mission.");
        }
        fleet.remove(unit);
        dispatchCenter.refreshPriorityQueue();
    }

    public void addHospital(Hospital hospital) {
        if (hospital == null || hospital.getHospitalId() == null || hospital.getHospitalId().isBlank()) {
            throw new IllegalArgumentException("Hospital ID is required.");
        }
        if (hospitals.stream().anyMatch(existing ->
                existing.getHospitalId().equalsIgnoreCase(hospital.getHospitalId()))) {
            throw new IllegalArgumentException("A hospital with that ID already exists.");
        }
        hospitals.add(hospital);
        dispatchCenter.retryOnHoldMissions();
    }

    public void removeHospital(String hospitalId) {
        Hospital hospital = hospitals.stream()
                .filter(existing -> existing.getHospitalId().equalsIgnoreCase(hospitalId))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Hospital not found: " + hospitalId));
        if (hospital.getTotalAvailableCapacity() != hospital.getTotalCapacity()) {
            throw new IllegalStateException("Cannot remove a hospital with admitted patients.");
        }
        hospitals.remove(hospital);
    }

    public void addShelter(ReliefShelter shelter) {
        if (shelter == null || shelter.getShelterId() == null || shelter.getShelterId().isBlank()) {
            throw new IllegalArgumentException("Shelter ID is required.");
        }
        if (shelters.stream().anyMatch(existing ->
                existing.getShelterId().equalsIgnoreCase(shelter.getShelterId()))) {
            throw new IllegalArgumentException("A shelter with that ID already exists.");
        }
        shelters.add(shelter);
        dispatchCenter.retryOnHoldMissions();
    }

    public void retryOnHoldMissions() {
        dispatchCenter.retryOnHoldMissions();
    }

    public void removeShelter(String shelterId) {
        ReliefShelter shelter = shelters.stream()
                .filter(existing -> existing.getShelterId().equalsIgnoreCase(shelterId))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Shelter not found: " + shelterId));
        if (shelter.getOccupiedCapacity() > 0) {
            throw new IllegalStateException("Cannot remove a shelter with evacuees still registered.");
        }
        shelters.remove(shelter);
    }

    public String buildAuditReport() {
        return auditExporter.buildAuditReport(
                verificationEngine, dispatchCenter, inventory, hospitalService, shelterService, reporters);
    }

    public Path exportAuditReport() throws IOException {
        return auditExporter.exportToFile(
                reportsDir.resolve("mission_audit_report.txt"),
                verificationEngine, dispatchCenter, inventory, hospitalService, shelterService, reporters);
    }

    public void saveData() throws IOException {
        persistence.saveAll(dataDir, zones, fleet, hospitals, shelters, reporters,
                inventory, dispatchCenter.getMissionHistory(), verificationEngine.getAlertHistory(), smsBuffer);
        exportAuditReport();
    }
}
