package com.sdrs.test;

import com.sdrs.SDRSApplication;
import com.sdrs.alerts.AlertSource;
import com.sdrs.alerts.CitizenSOSAlert;
import com.sdrs.alerts.OfficerAlert;
import com.sdrs.alerts.OfflineSMSAlert;
import com.sdrs.alerts.TelemetryAlert;
import com.sdrs.engine.DispatchCenter;
import com.sdrs.engine.OfflineAlertBuffer;
import com.sdrs.engine.VerificationEngine;
import com.sdrs.enums.AlertStatus;
import com.sdrs.enums.BedType;
import com.sdrs.enums.DisasterType;
import com.sdrs.enums.MissionStatus;
import com.sdrs.enums.ReporterStatus;
import com.sdrs.enums.TerrainType;
import com.sdrs.enums.UnitStatus;
import com.sdrs.enums.WeatherType;
import com.sdrs.enums.ZoneStatus;
import com.sdrs.exceptions.BlacklistedReporterException;
import com.sdrs.exceptions.DuplicateAlertException;
import com.sdrs.exceptions.HospitalCapacityExceededException;
import com.sdrs.exceptions.IncompatibleTerrainException;
import com.sdrs.exceptions.InsufficientFuelException;
import com.sdrs.exceptions.InsufficientInventoryException;
import com.sdrs.exceptions.InvalidMissionStateException;
import com.sdrs.exceptions.InvalidSMSFormatException;
import com.sdrs.exceptions.NoUnitAvailableException;
import com.sdrs.exceptions.SevereWeatherGroundException;
import com.sdrs.exceptions.ShelterCapacityExceededException;
import com.sdrs.fleet.AerialHelicopterUnit;
import com.sdrs.fleet.BoatRescueUnit;
import com.sdrs.fleet.CardiacMedicalUnit;
import com.sdrs.fleet.HeavySearchAndRescueUnit;
import com.sdrs.fleet.ReconDroneUnit;
import com.sdrs.fleet.ReliefSupplyTruck;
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
import com.sdrs.service.AdminAuthService;
import com.sdrs.service.HospitalRoutingService;
import com.sdrs.service.InventoryService;
import com.sdrs.service.ShelterAllocationService;
import com.sdrs.util.ValidationUtils;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class SDRSTestSuite {
    private static int passed = 0;
    private static int failed = 0;

    private static void assertTrue(boolean cond, String name) {
        if (cond) {
            passed++;
            System.out.println("[PASS] " + name);
        } else {
            failed++;
            System.out.println("[FAIL] " + name);
        }
    }

    private static void assertThrows(Class<? extends Throwable> expected, ThrowingRunnable action, String name) {
        try {
            action.run();
            failed++;
            System.out.println("[FAIL] " + name + " (no exception thrown)");
        } catch (Throwable t) {
            if (expected.isInstance(t)) {
                passed++;
                System.out.println("[PASS] " + name + " (" + t.getClass().getSimpleName() + ")");
            } else {
                failed++;
                System.out.println("[FAIL] " + name + " (expected " + expected.getSimpleName() + ", got " + t.getClass().getSimpleName() + ": " + t.getMessage() + ")");
            }
        }
    }

    @FunctionalInterface
    interface ThrowingRunnable {
        void run() throws Exception;
    }

    public static void main(String[] args) throws Exception {
        test1_CorrectTerrainDispatch();
        test2_IncompatibleTerrainException();
        test3_HelicopterWeatherRestriction();
        test4_InsufficientFuelException();
        test5_InvalidSMS();
        test6_DuplicateSMS();
        test7_ReporterBlacklisting();
        test8_CrowdConsensus();
        test9_TelemetryMismatch();
        test10_ReconDroneVerification();
        test11_PriorityQueueUpdates();
        test12_HospitalCapacity();
        test13_ShelterCapacity();
        test14_MultiTripRescue();
        test15_InventoryDeduction();
        test16_InvalidMissionTransitions();
        test17_DuplicateUnitAssignment();
        test18_DataPersistenceAfterRestart();
        test19_AuditReportAccuracy();
        test20_MultipleDisasterZoneDispatch();
        test21_PhoneNumberRequiresExactlyElevenDigits();
        test22_RescueAndCasualtyAccounting();
        test23_CriticalInjuryValidationConsistency();
        test24_ConsensusPersistenceAndDuplicateVotingAfterRestart();
        test25_AlertAndTelemetryRestoration();
        test26_SmsQueuePersistenceAndDedupAfterRestart();
        test27_DispatchRollbackRestoresResources();
        test28_MissionCancellationValidation();
        test29_FullApplicationRestartRecovery();
        test30_AdminAuthLockoutAndConstantTime();
        test31_OfflineSmsCriticalDetails();
        test32_ResourceManagementPersistence();
        test33_OnHoldMissionsRetryWhenResourcesReturn();
        test34_ResourceShortagesPauseAndResumeMissions();
        test35_DefaultInventoryCapacity();
        test36_AdminVerificationAndInventoryLimits();

        System.out.printf("%n=== TEST SUMMARY: %d PASSED, %d FAILED ===%n", passed, failed);
        if (failed > 0) System.exit(1);
    }

    private static BaseInventory defaultInventory() {
        return new BaseInventory(50000.0, 50000.0, 10000, 10000, 300, 300, 200, 200, 100, 100);
    }

    private static List<Hospital> defaultHospitals() {
        List<Hospital> list = new ArrayList<>();
        list.add(new Hospital("H1", "Central", "Downtown", 5.0, 50, 50, 20, 20, 10, 10));
        return list;
    }

    private static List<ReliefShelter> defaultShelters() {
        List<ReliefShelter> list = new ArrayList<>();
        list.add(new ReliefShelter("S1", "MainCamp", "Center", 6.0, 200, 0));
        return list;
    }

    private static void test1_CorrectTerrainDispatch() throws Exception {
        Map<String, DisasterZone> zones = new LinkedHashMap<>();
        DisasterZone z = new DisasterZone("Z1", "FloodZone", DisasterType.FLOOD, TerrainType.FLOODED,
                WeatherType.RAIN, 10, 0, 0, 7, 20, 10.0, ZoneStatus.ACTIVE);
        zones.put("Z1", z);

        List<RescueUnit> fleet = List.of(
                new BoatRescueUnit("BOAT-1", 200, 250, 1.5, 45, 15, "BASE", false, 20),
                new HeavySearchAndRescueUnit("USAR-1", 300, 400, 1.5, 65, 12, "BASE", false, 6),
                new ReliefSupplyTruck("TRK-1", 300, 400, 1.2, 70, 2000, "BASE", false)
        );
        DispatchCenter dc = new DispatchCenter(zones, fleet,
                new HospitalRoutingService(defaultHospitals()),
                new ShelterAllocationService(defaultShelters()),
                new InventoryService(defaultInventory()));

        Mission m = dc.dispatchZone(z);
        assertTrue(m.getRescueUnit() instanceof BoatRescueUnit && m.getMissionStatus() == MissionStatus.COMPLETED,
                "1. Correct terrain dispatch selects BoatRescueUnit for FLOODED");
    }

    private static void test2_IncompatibleTerrainException() {
        DisasterZone z = new DisasterZone("Z2", "FloodZone", DisasterType.FLOOD,
                TerrainType.FLOODED, WeatherType.CLEAR, 10, 0, 0, 5, 10, 5.0, ZoneStatus.ACTIVE);
        HeavySearchAndRescueUnit usar = new HeavySearchAndRescueUnit("USAR-T", 300, 400, 1.5, 60, 12, "BASE", false, 5);
        assertThrows(IncompatibleTerrainException.class, () -> usar.deploy(z),
                "2. Incompatible terrain throws IncompatibleTerrainException");
    }

    private static void test3_HelicopterWeatherRestriction() {
        DisasterZone windy = new DisasterZone("Z3", "Ridge", DisasterType.EARTHQUAKE,
                TerrainType.MOUNTAINOUS, WeatherType.HIGH_WIND, 5, 0, 0, 6, 10, 10.0, ZoneStatus.ACTIVE);
        DisasterZone foggy = new DisasterZone("Z3B", "Harbor", DisasterType.SEVERE_STORM,
                TerrainType.COASTAL, WeatherType.DENSE_FOG, 5, 0, 0, 6, 10, 10.0, ZoneStatus.ACTIVE);
        AerialHelicopterUnit heli = new AerialHelicopterUnit("HELI-T", 600, 800, 4.0, 220, 12, "BASE", false, true);

        assertThrows(SevereWeatherGroundException.class, () -> heli.deploy(windy),
                "3a. Helicopter grounded in HIGH_WIND");
        assertThrows(SevereWeatherGroundException.class, () -> heli.deploy(foggy),
                "3b. Helicopter grounded in DENSE_FOG");
    }

    private static void test4_InsufficientFuelException() {
        DisasterZone farZone = new DisasterZone("Z4", "Remote", DisasterType.FLOOD,
                TerrainType.FLOODED, WeatherType.CLEAR, 5, 0, 0, 5, 10, 50.0, ZoneStatus.ACTIVE);
        BoatRescueUnit lowFuelBoat = new BoatRescueUnit("BOAT-LOW", 10.0, 250.0, 2.0, 40, 15, "BASE", false, 20);
        assertThrows(InsufficientFuelException.class, () -> lowFuelBoat.deploy(farZone),
                "4. Insufficient fuel throws InsufficientFuelException");
    }

    private static void test5_InvalidSMS() {
        Map<String, DisasterZone> zones = Map.of("ZONE_A",
                new DisasterZone("ZONE_A", "A", DisasterType.FLOOD, TerrainType.FLOODED, WeatherType.CLEAR, 10, 0, 0, 5, 10, 5, ZoneStatus.ACTIVE));
        OfflineAlertBuffer buf = new OfflineAlertBuffer();
        assertThrows(InvalidSMSFormatException.class,
                () -> buf.receiveRawSMS("BAD#ZONE_A#FLOOD#TRAPPED:-5#INJURED:1#USER:123", zones),
                "5a. Malformed SMS rejected");
        assertThrows(InvalidSMSFormatException.class,
                () -> buf.receiveRawSMS("SOS#ZONE_A#FLOOD#TRAPPED:-2#INJURED:1#USER:03001234567", zones),
                "5b. Negative count in SMS rejected");
    }

    private static void test6_DuplicateSMS() throws Exception {
        Map<String, DisasterZone> zones = Map.of("ZONE_A",
                new DisasterZone("ZONE_A", "A", DisasterType.FLOOD, TerrainType.FLOODED, WeatherType.CLEAR, 10, 0, 0, 5, 10, 5, ZoneStatus.ACTIVE));
        OfflineAlertBuffer buf = new OfflineAlertBuffer();
        buf.receiveRawSMS("SOS#ZONE_A#FLOOD#TRAPPED:18#INJURED:5#USER:03001234567", zones);
        assertThrows(DuplicateAlertException.class,
                () -> buf.receiveRawSMS("SOS#ZONE_A#FLOOD#TRAPPED:18#INJURED:5#USER:03001234567", zones),
                "6. Duplicate SMS packet throws DuplicateAlertException");
    }

    private static void test7_ReporterBlacklisting() {
        Map<String, DisasterZone> zones = Map.of("ZONE_A",
                new DisasterZone("ZONE_A", "A", DisasterType.FLOOD, TerrainType.FLOODED, WeatherType.CLEAR, 10, 0, 0, 5, 10, 5, ZoneStatus.ACTIVE));
        Map<String, ReporterProfile> reporters = new LinkedHashMap<>();
        ReporterProfile rp = new ReporterProfile("REP-1", "03005551111", 0.50, ReporterStatus.ACTIVE);
        reporters.put(rp.getPhoneNumber(), rp);
        VerificationEngine ve = new VerificationEngine(zones, reporters, List.of());

        ve.markReportFalse("03005551111", "Prank call");
        assertTrue(rp.getTrustScore() < 0.25 && rp.isBlacklisted(), "7a. Reporter auto-blacklisted below 0.25");

        CitizenSOSAlert blocked = new CitizenSOSAlert("ALT-X", "ZONE_A", DisasterType.FLOOD, 5, 1, "03005551111", "Help");
        assertThrows(BlacklistedReporterException.class, () -> ve.verifyAlert(blocked),
                "7b. Blacklisted reporter alert throws BlacklistedReporterException");
    }

    private static void test8_CrowdConsensus() throws Exception {
        Map<String, DisasterZone> zones = new LinkedHashMap<>();
        DisasterZone z = new DisasterZone("ZONE_C", "C", DisasterType.EARTHQUAKE, TerrainType.RUBBLE,
                WeatherType.CLEAR, 0, 0, 0, 6, 10, 5, ZoneStatus.ACTIVE);
        zones.put("ZONE_C", z);
        Map<String, ReporterProfile> reporters = new LinkedHashMap<>();
        VerificationEngine ve = new VerificationEngine(zones, reporters, List.of());

        AlertStatus s1 = ve.verifyAlert(new CitizenSOSAlert("A1", "ZONE_C", DisasterType.EARTHQUAKE, 10, 2, "03001110001", "Shake"));
        AlertStatus s1Dup = ve.verifyAlert(new CitizenSOSAlert("A1b", "ZONE_C", DisasterType.EARTHQUAKE, 10, 2, "03001110001", "Repeat"));
        AlertStatus s2 = ve.verifyAlert(new CitizenSOSAlert("A2", "ZONE_C", DisasterType.EARTHQUAKE, 10, 2, "03001110002", "Collapse"));
        AlertStatus s3 = ve.verifyAlert(new CitizenSOSAlert("A3", "ZONE_C", DisasterType.EARTHQUAKE, 12, 3, "03001110003", "Help"));

        assertTrue(s1 == AlertStatus.PROBABLE && s1Dup == AlertStatus.PROBABLE
                        && s2 == AlertStatus.PROBABLE && s3 == AlertStatus.VERIFIED
                        && ve.getConsensusCount("ZONE_C", DisasterType.EARTHQUAKE) == 3,
                "8. Crowd consensus requires 3 distinct reporters (duplicate vote ignored)");
    }

    private static void test9_TelemetryMismatch() throws Exception {
        Map<String, DisasterZone> zones = new LinkedHashMap<>();
        DisasterZone dryZone = new DisasterZone("ZONE_DRY", "Dry", DisasterType.EARTHQUAKE, TerrainType.URBAN,
                WeatherType.CLEAR, 5, 0, 0, 5, 10, 5, ZoneStatus.ACTIVE);
        dryZone.setTelemetry(0.0, 4.5, 10.0); 
        zones.put("ZONE_DRY", dryZone);

        VerificationEngine ve = new VerificationEngine(zones, new LinkedHashMap<>(), List.of());
        CitizenSOSAlert fakeFlood = new CitizenSOSAlert("A9", "ZONE_DRY", DisasterType.FLOOD, 20, 5, "03009991111", "Flood!");
        AlertStatus status = ve.verifyAlert(fakeFlood);
        assertTrue(status == AlertStatus.SUSPICIOUS, "9. Telemetry mismatch marks claim SUSPICIOUS");
    }

    private static void test10_ReconDroneVerification() throws Exception {
        Map<String, DisasterZone> zones = new LinkedHashMap<>();
        DisasterZone z = new DisasterZone("ZONE_DRN", "Urban", DisasterType.FLOOD, TerrainType.URBAN,
                WeatherType.CLEAR, 12, 2, 0, 6, 10, 8.0, ZoneStatus.ACTIVE);
        z.setTelemetry(0.1, 0.0, 5.0); 
        zones.put("ZONE_DRN", z);

        ReconDroneUnit drone = new ReconDroneUnit("DRN-1", 40, 50, 0.2, 95, "BASE", false, true);
        VerificationEngine ve = new VerificationEngine(zones, new LinkedHashMap<>(), List.of(drone));

        CitizenSOSAlert claim = new CitizenSOSAlert("A10", "ZONE_DRN", DisasterType.FLOOD, 12, 2, "03008887777", "Water rising");
        AlertStatus status = ve.verifyAlert(claim);
        assertTrue(status == AlertStatus.VERIFIED && drone.getStatus() == UnitStatus.IDLE,
                "10. ReconDroneUnit inspects conflict and verifies thermal signatures");
    }

    private static void test11_PriorityQueueUpdates() {
        Map<String, DisasterZone> zones = new LinkedHashMap<>();
        DisasterZone zLow = new DisasterZone("ZL", "Low", DisasterType.FLOOD, TerrainType.FLOODED, WeatherType.CLEAR, 5, 0, 0, 2, 5, 5, ZoneStatus.ACTIVE);
        DisasterZone zHigh = new DisasterZone("ZH", "High", DisasterType.FLOOD, TerrainType.FLOODED, WeatherType.CLEAR, 10, 0, 0, 5, 10, 5, ZoneStatus.ACTIVE);
        zones.put("ZL", zLow);
        zones.put("ZH", zHigh);

        DispatchCenter dc = new DispatchCenter(zones, List.of(),
                new HospitalRoutingService(defaultHospitals()),
                new ShelterAllocationService(defaultShelters()),
                new InventoryService(defaultInventory()));
        assertTrue(dc.selectHighestPriorityEligibleZone() == zHigh, "11a. Initial highest priority is ZH");

        zLow.setTrappedCount(95);
        zLow.setInjuredCount(25);
        zLow.setCriticalInjuryCount(25);
        zLow.setDamageLevel(10);
        zLow.setWaitingTime(200);
        dc.refreshPriorityQueue();
        assertTrue(dc.selectHighestPriorityEligibleZone() == zLow, "11b. PriorityQueue reorders after zone update + refresh");
    }

    private static void test12_HospitalCapacity() {
        Hospital h = new Hospital("H-CAP", "Small", "Loc", 5.0, 2, 2, 1, 1, 1, 1);
        assertThrows(HospitalCapacityExceededException.class, () -> h.allocateBeds(BedType.ICU, 2),
                "12. Hospital capacity exceeded throws HospitalCapacityExceededException");
    }

    private static void test13_ShelterCapacity() {
        ReliefShelter s = new ReliefShelter("S-CAP", "Tiny", "Loc", 5.0, 10, 8);
        assertThrows(ShelterCapacityExceededException.class, () -> s.allocateCapacity(5),
                "13. Shelter capacity exceeded throws ShelterCapacityExceededException");
        s.releaseCapacity(3);
        assertTrue(s.getOccupiedCapacity() == 5 && s.getAvailableCapacity() == 5,
                "13a. Releasing evacuees updates the selected shelter's capacity");
        assertThrows(IllegalArgumentException.class, () -> s.releaseCapacity(6),
                "13b. Releasing more than occupied capacity is rejected");
    }

    private static void test14_MultiTripRescue() throws Exception {
        Map<String, DisasterZone> zones = new LinkedHashMap<>();
        DisasterZone z = new DisasterZone("Z14", "River", DisasterType.FLOOD, TerrainType.FLOODED,
                WeatherType.CLEAR, 45, 0, 0, 8, 30, 10.0, ZoneStatus.ACTIVE);
        zones.put("Z14", z);
        BoatRescueUnit boat = new BoatRescueUnit("BOAT-15", 200, 250, 1.5, 45, 15, "BASE", false, 20);
        DispatchCenter dc = new DispatchCenter(zones, List.of(boat),
                new HospitalRoutingService(defaultHospitals()),
                new ShelterAllocationService(defaultShelters()),
                new InventoryService(defaultInventory()));

        Mission m = dc.dispatchZone(z);
        assertTrue(m.getTripNumber() == 3 && m.getRescuedCount() == 45 && z.getTrappedCount() == 0,
                "14. Multi-trip shuttle rescue (45 civilians / cap 15 = 3 trips)");
    }

    private static void test15_InventoryDeduction() throws Exception {
        BaseInventory inv = new BaseInventory(100, 1000, 150, 1000, 300, 300, 200, 200, 100, 100);
        inv.consumeFoodRations(50, "KEY-1");
        inv.consumeFoodRations(50, "KEY-1"); 
        assertTrue(inv.getFoodRations() == 100 && !inv.getLowStockWarnings().isEmpty(),
                "15. Inventory prevents duplicate deductions and flags <20% low stock warnings");
    }

    private static void test16_InvalidMissionTransitions() {
        DisasterZone z = new DisasterZone("Z16", "A", DisasterType.FLOOD, TerrainType.FLOODED, WeatherType.CLEAR, 5, 0, 0, 5, 5, 5, ZoneStatus.ACTIVE);
        BoatRescueUnit b = new BoatRescueUnit("B16", 200, 250, 1.5, 45, 15, "BASE", false, 15);
        Mission m = new Mission("M16", z, b);
        assertThrows(InvalidMissionStateException.class, () -> m.transitionTo(MissionStatus.COMPLETED),
                "16. Invalid mission transition CREATED -> COMPLETED throws InvalidMissionStateException");
    }

    private static void test17_DuplicateUnitAssignment() throws Exception {
        Map<String, DisasterZone> zones = new LinkedHashMap<>();
        DisasterZone z = new DisasterZone("Z17", "A", DisasterType.FLOOD, TerrainType.FLOODED, WeatherType.CLEAR, 5, 0, 0, 5, 5, 5, ZoneStatus.ACTIVE);
        zones.put("Z17", z);
        BoatRescueUnit busy = new BoatRescueUnit("B17", 200, 250, 1.5, 45, 15, "BASE", false, 15);
        busy.changeStatus(UnitStatus.EN_ROUTE);
        busy.setActiveMission(new Mission("OLD-M", z, busy));

        DispatchCenter dc = new DispatchCenter(zones, List.of(busy),
                new HospitalRoutingService(defaultHospitals()),
                new ShelterAllocationService(defaultShelters()),
                new InventoryService(defaultInventory()));
        Mission held = dc.dispatchSpecificUnit(z, busy);
        assertTrue(held.getMissionStatus() == MissionStatus.ON_HOLD
                        && busy.getActiveMission() != null && busy.getStatus() == UnitStatus.EN_ROUTE,
                "17. Busy unit is not reassigned and the mission waits on hold");
    }

    private static void test18_DataPersistenceAfterRestart() throws Exception {
        Path tmpDir = Files.createTempDirectory("sdrs_persist_test");
        Map<String, DisasterZone> zones = new LinkedHashMap<>();
        zones.put("ZP", new DisasterZone("ZP", "Persist", DisasterType.FLOOD, TerrainType.FLOODED, WeatherType.CLEAR, 12, 2, 1, 6, 15, 8.0, ZoneStatus.ACTIVE));
        List<RescueUnit> fleet = List.of(new BoatRescueUnit("BP", 180, 250, 1.5, 45, 15, "BASE", false, 20));
        List<Hospital> hosps = defaultHospitals();
        List<ReliefShelter> shls = defaultShelters();
        Map<String, ReporterProfile> reps = new LinkedHashMap<>();
        reps.put("03001112222", new ReporterProfile("REP-9", "03001112222", 0.20, ReporterStatus.BLACKLISTED));
        BaseInventory inv = defaultInventory();

        DataPersistence dp = new DataPersistence();
        dp.saveAll(tmpDir, zones, fleet, hosps, shls, reps, inv, List.of(), List.of());

        DataLoader dl = new DataLoader();
        Map<String, DisasterZone> loadedZones = dl.loadZones(tmpDir.resolve("zone_telemetry.txt"));
        List<RescueUnit> loadedFleet = dl.loadFleet(tmpDir.resolve("fleet_data.txt"));
        Map<String, ReporterProfile> loadedReps = dl.loadReporters(tmpDir.resolve("reporter_data.txt"));

        assertTrue(loadedZones.containsKey("ZP") && loadedZones.get("ZP").getTrappedCount() == 12
                        && loadedFleet.size() == 1 && loadedReps.get("03001112222").isBlacklisted(),
                "18. Data persistence restores zones, fleet, and blacklisted reporters");
    }

    private static void test19_AuditReportAccuracy() throws Exception {
        Map<String, DisasterZone> zones = new LinkedHashMap<>();
        DisasterZone z = new DisasterZone("Z19", "AuditZone", DisasterType.FLOOD, TerrainType.FLOODED, WeatherType.CLEAR, 10, 2, 1, 7, 20, 10.0, ZoneStatus.ACTIVE);
        zones.put("Z19", z);
        List<RescueUnit> fleet = List.of(new BoatRescueUnit("B19", 200, 250, 1.5, 45, 15, "BASE", false, 20));
        HospitalRoutingService hrs = new HospitalRoutingService(defaultHospitals());
        ShelterAllocationService sas = new ShelterAllocationService(defaultShelters());
        BaseInventory inv = defaultInventory();
        InventoryService is = new InventoryService(inv);
        Map<String, ReporterProfile> reps = new LinkedHashMap<>();
        VerificationEngine ve = new VerificationEngine(zones, reps, fleet);
        ve.verifyAlert(new OfficerAlert("ALT-19", "Z19", DisasterType.FLOOD, 10, 2, "OFF-1", "AUTH-12345"));

        DispatchCenter dc = new DispatchCenter(zones, fleet, hrs, sas, is);
        dc.dispatchZone(z);

        AuditReportExporter exporter = new AuditReportExporter();
        String report = exporter.buildAuditReport(ve, dc, inv, hrs, sas, reps);
        assertTrue(report.contains("Total Alerts       : 1")
                        && report.contains("Verified Alerts    : 1")
                        && report.contains("Completed Missions : 1")
                        && report.contains("Civilians Rescued  : 12")
                        && report.contains("Injured Transported: 2"),
                "19. Audit report reflects exact alerts, missions, rescued, and injured counts");
    }

    private static void test20_MultipleDisasterZoneDispatch() throws Exception {
        Map<String, DisasterZone> zones = new LinkedHashMap<>();
        DisasterZone z1 = new DisasterZone("ZM1", "Flood", DisasterType.FLOOD, TerrainType.FLOODED, WeatherType.RAIN, 20, 0, 0, 8, 40, 10.0, ZoneStatus.ACTIVE);
        DisasterZone z2 = new DisasterZone("ZM2", "Rubble", DisasterType.EARTHQUAKE, TerrainType.RUBBLE, WeatherType.CLEAR, 12, 4, 2, 9, 50, 8.0, ZoneStatus.ACTIVE);
        zones.put("ZM1", z1);
        zones.put("ZM2", z2);

        List<RescueUnit> fleet = List.of(
                new BoatRescueUnit("BM1", 200, 250, 1.5, 45, 15, "BASE", false, 20),
                new HeavySearchAndRescueUnit("HM2", 300, 400, 1.5, 65, 15, "BASE", false, 6)
        );
        DispatchCenter dc = new DispatchCenter(zones, fleet,
                new HospitalRoutingService(defaultHospitals()),
                new ShelterAllocationService(defaultShelters()),
                new InventoryService(defaultInventory()));

        Mission m1 = dc.dispatchHighestPriorityZone();
        Mission m2 = dc.dispatchHighestPriorityZone();
        assertTrue(m1.getMissionStatus() == MissionStatus.COMPLETED
                        && m2.getMissionStatus() == MissionStatus.COMPLETED
                        && !z1.needsRescue() && !z2.needsRescue(),
                "20. Multiple disaster zone dispatch resolves both zones in priority order");
    }

    private static void test21_PhoneNumberRequiresExactlyElevenDigits() {
        assertTrue(ValidationUtils.isValidPhone("03012345678"),
                "21a. Eleven-digit phone number is accepted");
        assertTrue(!ValidationUtils.isValidPhone("0301234567"),
                "21b. Ten-digit phone number is rejected");
        assertTrue(!ValidationUtils.isValidPhone("030123456789"),
                "21c. Twelve-digit phone number is rejected");
        assertTrue(!ValidationUtils.isValidPhone("+923012345678"),
                "21d. Non-digit phone formatting is rejected");
    }

    private static void test22_RescueAndCasualtyAccounting() throws Exception {
        Map<String, DisasterZone> zones = new LinkedHashMap<>();
        
        DisasterZone z = new DisasterZone("Z22", "AccountZone", DisasterType.FLOOD, TerrainType.FLOODED,
                WeatherType.CLEAR, 18, 6, 3, 7, 15, 5.0, ZoneStatus.ACTIVE);
        zones.put("Z22", z);
        BoatRescueUnit boat = new BoatRescueUnit("B22", 200, 250, 1.5, 45, 6, "BASE", false, 10);
        DispatchCenter dc = new DispatchCenter(zones, List.of(boat),
                new HospitalRoutingService(defaultHospitals()),
                new ShelterAllocationService(defaultShelters()),
                new InventoryService(defaultInventory()));

        Mission m = dc.dispatchZone(z);
        assertTrue(m.getRescuedCount() == 24 && m.getTransportedInjuredCount() == 6
                        && z.getTrappedCount() == 0 && z.getInjuredCount() == 0 && z.getCriticalInjuryCount() == 0,
                "22a. Injured hospital transports do not reduce trapped-person totals");

        
        DisasterZone zPartial = new DisasterZone("Z22B", "Partial", DisasterType.EARTHQUAKE, TerrainType.RUBBLE,
                WeatherType.CLEAR, 10, 6, 4, 5, 10, 5.0, ZoneStatus.ACTIVE);
        zPartial.applyRescuedCivilians(4, 4, 4);
        assertTrue(zPartial.getTrappedCount() == 6 && zPartial.getInjuredCount() == 2 && zPartial.getCriticalInjuryCount() == 0,
                "22b. Critical injury count decrements accurately when critical patients are transported");

        DisasterZone cappedCritical = new DisasterZone("Z22C", "Critical", DisasterType.FLOOD, TerrainType.FLOODED,
                WeatherType.CLEAR, 10, 5, 4, 5, 10, 5.0, ZoneStatus.ACTIVE);
        cappedCritical.applyRescuedCivilians(0, 1, 4);
        assertTrue(cappedCritical.getTrappedCount() == 10 && cappedCritical.getInjuredCount() == 4
                        && cappedCritical.getCriticalInjuryCount() == 3,
                "22c. Critical injuries removed cannot exceed injured patients transported");

        Map<String, DisasterZone> separateCounts = new LinkedHashMap<>();
        DisasterZone separateZone = new DisasterZone("Z22D", "SeparateCounts", DisasterType.FLOOD, TerrainType.FLOODED,
                WeatherType.CLEAR, 10, 6, 2, 7, 15, 5.0, ZoneStatus.ACTIVE);
        separateCounts.put(separateZone.getZoneId(), separateZone);
        BoatRescueUnit selectedBoat = new BoatRescueUnit("B22D", 200, 250, 1.5, 45, 6, "BASE", false, 10);
        DispatchCenter separateDispatch = new DispatchCenter(separateCounts, List.of(selectedBoat),
                new HospitalRoutingService(defaultHospitals()),
                new ShelterAllocationService(defaultShelters()),
                new InventoryService(defaultInventory()));
        Mission separateMission = separateDispatch.dispatchSpecificUnit(separateZone, selectedBoat);
        assertTrue(separateMission.getRescuedCount() == 16 && separateMission.getTransportedInjuredCount() == 6
                        && separateZone.getTrappedCount() == 0 && separateZone.getInjuredCount() == 0,
                "22d. Manually selected team transports trapped and injured people as separate counts");
    }

    private static void test23_CriticalInjuryValidationConsistency() {
        DisasterZone z = new DisasterZone("Z23", "ValZone", DisasterType.EARTHQUAKE, TerrainType.RUBBLE,
                WeatherType.CLEAR, 10, 4, 4, 5, 10, 5.0, ZoneStatus.ACTIVE);
        assertThrows(IllegalArgumentException.class, () -> new DisasterZone(
                        "Z23A", "Invalid", DisasterType.EARTHQUAKE, TerrainType.RUBBLE,
                        WeatherType.CLEAR, 10, 4, 5, 5, 10, 5.0, ZoneStatus.ACTIVE),
                "23a. Constructor rejects critical count greater than injured count");

        assertThrows(IllegalArgumentException.class, () -> z.setCriticalInjuryCount(9),
                "23b. Setter rejects critical count greater than injured count");
        assertTrue(z.getCriticalInjuryCount() == 4,
                "23c. Rejected critical count leaves the existing value unchanged");

        z.setInjuredCount(2);
        assertTrue(z.getCriticalInjuryCount() == 2,
                "23d. Reducing injuredCount keeps critical count within the total");

        assertThrows(IllegalArgumentException.class, () -> z.updateCasualties(5, 3, 4),
                "23e. updateCasualties rejects critical > injured");
    }

    private static void test24_ConsensusPersistenceAndDuplicateVotingAfterRestart() throws Exception {
        Path tmpDir = Files.createTempDirectory("sdrs_consensus_test");
        Map<String, DisasterZone> zones = new LinkedHashMap<>();
        zones.put("ZC", new DisasterZone("ZC", "ConsensusZone", DisasterType.EARTHQUAKE, TerrainType.RUBBLE,
                WeatherType.CLEAR, 0, 0, 0, 6, 10, 5.0, ZoneStatus.ACTIVE));
        Map<String, ReporterProfile> reporters = new LinkedHashMap<>();
        VerificationEngine ve = new VerificationEngine(zones, reporters, List.of());

        ve.verifyAlert(new CitizenSOSAlert("ALT-201", "ZC", DisasterType.EARTHQUAKE, 10, 2, "03001112201", "Tremor 1"));
        ve.verifyAlert(new CitizenSOSAlert("ALT-202", "ZC", DisasterType.EARTHQUAKE, 10, 2, "03001112202", "Tremor 2"));

        DataPersistence dp = new DataPersistence();
        dp.saveAll(tmpDir, zones, List.of(), defaultHospitals(), defaultShelters(),
                reporters, defaultInventory(), List.of(), ve.getAlertHistory());

        DataLoader dl = new DataLoader();
        Map<String, DisasterZone> loadedZones = dl.loadZones(tmpDir.resolve("zone_telemetry.txt"));
        Map<String, ReporterProfile> loadedReporters = dl.loadReporters(tmpDir.resolve("reporter_data.txt"));
        VerificationEngine veRestored = new VerificationEngine(loadedZones, loadedReporters, List.of());
        veRestored.restoreAlertHistory(dl.loadAlertHistory(tmpDir.resolve("alert_history.txt")));

        
        AlertStatus dupStatus = veRestored.verifyAlert(
                new CitizenSOSAlert("ALT-203", "ZC", DisasterType.EARTHQUAKE, 10, 2, "03001112201", "Repeat"));
        assertTrue(dupStatus == AlertStatus.PROBABLE
                        && veRestored.getConsensusCount("ZC", DisasterType.EARTHQUAKE) == 2,
                "24a. Duplicate reporter vote ignored after restart");

        
        AlertStatus thirdStatus = veRestored.verifyAlert(
                new CitizenSOSAlert("ALT-204", "ZC", DisasterType.EARTHQUAKE, 12, 3, "03001112203", "Third report"));
        assertTrue(thirdStatus == AlertStatus.VERIFIED
                        && veRestored.getConsensusCount("ZC", DisasterType.EARTHQUAKE) == 3,
                "24b. Consensus state restored across restart and completed by 3rd unique reporter");
    }

    private static void test25_AlertAndTelemetryRestoration() throws Exception {
        Path tmpDir = Files.createTempDirectory("sdrs_alert_restore_test");
        CitizenSOSAlert citizen = new CitizenSOSAlert("ALT-301", "Z1", DisasterType.FLOOD, 12, 3,
                "03001119999", "Bridge submerged | water rising", "2026-12-07 10:00:00");
        citizen.setAlertStatus(AlertStatus.VERIFIED);
        citizen.setVerificationNote("Verified via telemetry");

        TelemetryAlert telemetry = new TelemetryAlert("ALT-302", "Z1", DisasterType.FLOOD, 12, 3,
                "SENS-W1", 3.75, 1.25, 42.5, "2026-12-07 10:01:00");
        telemetry.setAlertStatus(AlertStatus.VERIFIED);

        OfflineSMSAlert sms = new OfflineSMSAlert("ALT-303", "Z1", DisasterType.FLOOD, 5, 1,
                "03002229999", "SOS#Z1#FLOOD#TRAPPED:5#INJURED:1#USER:03002229999", "2026-12-07 10:02:00");

        DataPersistence dp = new DataPersistence();
        dp.saveAlerts(tmpDir.resolve("alert_history.txt"), List.of(citizen, telemetry, sms));

        DataLoader dl = new DataLoader();
        List<AlertSource> loaded = dl.loadAlertHistory(tmpDir.resolve("alert_history.txt"));
        CitizenSOSAlert rCit = (CitizenSOSAlert) loaded.get(0);
        TelemetryAlert rTel = (TelemetryAlert) loaded.get(1);
        OfflineSMSAlert rSms = (OfflineSMSAlert) loaded.get(2);

        assertTrue("Bridge submerged | water rising".equals(rCit.getMessage())
                        && "2026-12-07 10:00:00".equals(rCit.getTimestamp())
                        && "03001119999".equals(rCit.getPhoneNumber()),
                "25a. Citizen message, timestamp, and phone preserved across restart");
        assertTrue(Math.abs(rTel.getWaterLevelMeters() - 3.75) < 0.001
                        && Math.abs(rTel.getSeismicMagnitude() - 1.25) < 0.001
                        && Math.abs(rTel.getWindSpeedKmh() - 42.5) < 0.001,
                "25b. Telemetry sensor readings preserved across restart");
        assertTrue("SOS#Z1#FLOOD#TRAPPED:5#INJURED:1#USER:03002229999".equals(rSms.getRawPacket()),
                "25c. Offline SMS raw packet preserved across restart");
    }

    private static void test26_SmsQueuePersistenceAndDedupAfterRestart() throws Exception {
        Path tmpDir = Files.createTempDirectory("sdrs_sms_persist_test");
        Map<String, DisasterZone> zones = Map.of("ZA",
                new DisasterZone("ZA", "Zone A", DisasterType.FLOOD, TerrainType.FLOODED,
                        WeatherType.CLEAR, 10, 2, 0, 5, 10, 5.0, ZoneStatus.ACTIVE));
        OfflineAlertBuffer buf = new OfflineAlertBuffer();
        buf.receiveRawSMS("SOS#ZA#FLOOD#TRAPPED:10#INJURED:2#USER:03001234567", zones);
        buf.receiveRawSMS("SOS#ZA#FLOOD#TRAPPED:4#INJURED:1#USER:03001234568", zones);
        
        buf.processBatch(1, new VerificationEngine(zones, new LinkedHashMap<>(), List.of()));

        DataPersistence dp = new DataPersistence();
        dp.saveSmsQueue(tmpDir.resolve("sms_queue.txt"), buf);

        OfflineAlertBuffer restored = new OfflineAlertBuffer();
        new DataLoader().loadSmsQueue(tmpDir.resolve("sms_queue.txt"), restored);

        assertTrue(restored.getPendingCount() == 1 && restored.getProcessedCount() == 1,
                "26a. Pending SMS queue and processed count restored");
        assertThrows(DuplicateAlertException.class,
                () -> restored.receiveRawSMS("SOS#ZA#FLOOD#TRAPPED:10#INJURED:2#USER:03001234567", zones),
                "26b. Duplicate detection preserved for already-processed packet after restart");
        assertThrows(DuplicateAlertException.class,
                () -> restored.receiveRawSMS("SOS#ZA#FLOOD#TRAPPED:4#INJURED:1#USER:03001234568", zones),
                "26c. Duplicate detection preserved for pending packet after restart");
    }

    private static void test27_DispatchRollbackRestoresResources() throws Exception {
        
        Map<String, DisasterZone> zones = new LinkedHashMap<>();
        DisasterZone z = new DisasterZone("ZR", "RollbackZone", DisasterType.FLOOD, TerrainType.FLOODED,
                WeatherType.CLEAR, 10, 4, 2, 7, 20, 10.0, ZoneStatus.ACTIVE);
        zones.put("ZR", z);
        Hospital h = new Hospital("HR", "RollbackHosp", "Loc", 5.0, 20, 20, 10, 10, 10, 10);
        ReliefShelter s = new ReliefShelter("SR", "RollbackShelter", "Loc", 5.0, 50, 0);
        BaseInventory inv = defaultInventory();

        
        BoatRescueUnit failingBoat = new BoatRescueUnit("BOAT-R", 200, 250, 1.5, 45, 14, "BASE", false, 20) {
            @Override
            public void deploy(DisasterZone zone) throws InsufficientFuelException {
                throw new InsufficientFuelException("Simulated fuel leak at launch");
            }
        };

        DispatchCenter dc = new DispatchCenter(zones, List.of(failingBoat),
                new HospitalRoutingService(List.of(h)),
                new ShelterAllocationService(List.of(s)),
                new InventoryService(inv));

        Mission m = dc.dispatchSpecificUnit(z, failingBoat);
        assertTrue(m.getMissionStatus() == MissionStatus.CANCELLED
                        && h.getTotalAvailableCapacity() == h.getTotalCapacity()
                        && h.getTotalPatientsAdmitted() == 0
                        && s.getOccupiedCapacity() == 0
                        && failingBoat.getStatus() == UnitStatus.IDLE
                        && failingBoat.getActiveMission() == null,
                "27a. Failed dispatch rolls back hospital beds, shelter space, and restores unit IDLE");

        
        DisasterZone urban = new DisasterZone("ZF", "Urban", DisasterType.FIRE, TerrainType.URBAN,
                WeatherType.CLEAR, 5, 0, 0, 5, 10, 10.0, ZoneStatus.ACTIVE);
        ReliefSupplyTruck failingTruck = new ReliefSupplyTruck("TRK-R", 300, 400, 1.2, 70, 2000, "BASE", false) {
            @Override
            public void deploy(DisasterZone zone) throws InsufficientFuelException {
                throw new InsufficientFuelException("Simulated truck launch failure");
            }
        };
        DispatchCenter dc2 = new DispatchCenter(Map.of("ZF", urban), List.of(failingTruck),
                new HospitalRoutingService(List.of(h)),
                new ShelterAllocationService(List.of(s)),
                new InventoryService(inv));
        int foodBefore = inv.getFoodRations();
        int tentsBefore = inv.getTents();
        Mission supplyMission = dc2.dispatchSupplyTruck(urban, 50, 10);
        assertTrue(supplyMission.getMissionStatus() == MissionStatus.CANCELLED
                        && inv.getFoodRations() == foodBefore
                        && inv.getTents() == tentsBefore
                        && failingTruck.getStatus() == UnitStatus.IDLE,
                "27b. Failed supply truck rolls back inventory deductions and restores truck availability");
    }

    private static void test28_MissionCancellationValidation() throws Exception {
        Map<String, DisasterZone> zones = new LinkedHashMap<>();
        DisasterZone z = new DisasterZone("Z28", "CancelZone", DisasterType.FLOOD, TerrainType.FLOODED,
                WeatherType.CLEAR, 5, 0, 0, 5, 10, 5.0, ZoneStatus.ACTIVE);
        zones.put("Z28", z);
        BoatRescueUnit boat = new BoatRescueUnit("B28", 200, 250, 1.5, 45, 15, "BASE", false, 20);
        DispatchCenter dc = new DispatchCenter(zones, List.of(boat),
                new HospitalRoutingService(defaultHospitals()),
                new ShelterAllocationService(defaultShelters()),
                new InventoryService(defaultInventory()));

        Mission completed = dc.dispatchZone(z);
        assertThrows(InvalidMissionStateException.class,
                () -> dc.cancelMission(completed.getMissionId(), "Late cancel"),
                "28a. Completed mission cancellation prevented");

        
        z.setTrappedCount(5);
        z.setZoneStatus(ZoneStatus.ACTIVE);
        Mission active = new Mission("MSN-ACTIVE-28", z, boat);
        active.transitionTo(MissionStatus.ASSIGNED);
        boat.setActiveMission(active);
        boat.changeStatus(UnitStatus.ASSIGNED);
        dc.restoreMissionHistory(List.of(completed, active));
        dc.cancelMission("MSN-ACTIVE-28", "Operator abort");
        assertTrue(active.getMissionStatus() == MissionStatus.CANCELLED
                        && boat.getStatus() == UnitStatus.IDLE
                        && boat.getActiveMission() == null
                        && z.getZoneStatus() == ZoneStatus.MONITORING,
                "28b. Active mission cancelled cleanly, unit restored, and zone set to monitoring");
    }

    private static void test29_FullApplicationRestartRecovery() throws Exception {
        Path tmpData = Files.createTempDirectory("sdrs_app_data");
        Path tmpReports = Files.createTempDirectory("sdrs_app_reports");

        
        DataPersistence seed = new DataPersistence();
        Map<String, DisasterZone> zones = new LinkedHashMap<>();
        zones.put("Z_REC", new DisasterZone("Z_REC", "Recovery Sector", DisasterType.FLOOD, TerrainType.FLOODED,
                WeatherType.CLEAR, 10, 2, 1, 7, 15, 8.0, ZoneStatus.ACTIVE));
        List<RescueUnit> fleet = List.of(new BoatRescueUnit("B_REC", 200, 250, 1.5, 45, 15, "CENTRAL_BASE", false, 20));
        seed.saveAll(tmpData, zones, fleet, defaultHospitals(), defaultShelters(),
                new LinkedHashMap<>(), defaultInventory(), List.of(), List.of());

        SDRSApplication app1 = new SDRSApplication(tmpData, tmpReports);
        app1.getSmsBuffer().receiveRawSMS("SOS#Z_REC#FLOOD#TRAPPED:10#INJURED:2#USER:03007778888",
                Map.of("Z_REC", app1.getZones().get(0)));
        app1.getVerificationEngine().verifyAlert(
                new CitizenSOSAlert("ALT-REC1", "Z_REC", DisasterType.FLOOD, 10, 2, "03007779999", "Need boat rescue"));
        app1.saveData();

        
        SDRSApplication app2 = new SDRSApplication(tmpData, tmpReports);
        assertTrue(app2.getZones().size() == 1
                        && app2.getSmsBuffer().getPendingCount() == 1
                        && app2.getVerificationEngine().getAlertHistory().size() == 1
                        && app2.getVerificationEngine().getConsensusCount("Z_REC", DisasterType.FLOOD) == 1,
                "29. Full SDRSApplication restart recovers zones, alerts, SMS queue, and consensus votes");
    }

    private static void test30_AdminAuthLockoutAndConstantTime() throws Exception {
        Path tmpEnv = Files.createTempFile("sdrs_test_env", ".env");
        Files.writeString(tmpEnv, "SDRS_ADMIN_USERNAME=ops_admin\nSDRS_ADMIN_PASSWORD=SafePass#99\n");
        AdminAuthService auth = new AdminAuthService(tmpEnv);

        for (int i = 0; i < AdminAuthService.MAX_FAILED_ATTEMPTS; i++) {
            AdminAuthService.AuthResult r = auth.authenticate("ops_admin", "wrong".toCharArray());
            assertTrue(!r.authenticated(), "30a-" + (i + 1) + ". Wrong password rejected");
        }
        AdminAuthService.AuthResult locked = auth.authenticate("ops_admin", "SafePass#99".toCharArray());
        assertTrue(!locked.authenticated() && locked.lockedOut(),
                "30b. Account locks out after max failed attempts even with valid password");

        
        AdminAuthService fresh = new AdminAuthService(tmpEnv);
        AdminAuthService.AuthResult ok = fresh.authenticate("ops_admin", "SafePass#99".toCharArray());
        assertTrue(ok.authenticated() && !ok.lockedOut(),
                "30c. Valid .env credentials authenticate successfully");
        Files.deleteIfExists(tmpEnv);
    }

    private static void test31_OfflineSmsCriticalDetails() throws Exception {
        DisasterZone zone = new DisasterZone("Z_SMS", "SMS Zone", DisasterType.FLOOD,
                TerrainType.FLOODED, WeatherType.CLEAR, 0, 0, 0, 5, 0, 5.0, ZoneStatus.RESOLVED);
        zone.setTelemetry(3.2, 0.0, 0.0);
        Map<String, DisasterZone> zones = new LinkedHashMap<>();
        zones.put(zone.getZoneId(), zone);

        String details = "Bridge # collapsed";
        String encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(
                details.getBytes(StandardCharsets.UTF_8));
        String packet = "SOS#Z_SMS#FLOOD#TRAPPED:5#INJURED:3#CRITICAL:2#DETAILS64:"
                + encoded + "#USER:03001234567";
        OfflineAlertBuffer buffer = new OfflineAlertBuffer();
        OfflineSMSAlert queued = buffer.receiveRawSMS(packet, zones);
        assertTrue(queued.getCriticalCount() == 2 && details.equals(queued.getDetails()),
                "31a. Extended SMS preserves critical injuries and incident details");

        Path tmpDir = Files.createTempDirectory("sdrs_sms_extended_test");
        DataPersistence persistence = new DataPersistence();
        persistence.saveSmsQueue(tmpDir.resolve("sms_queue.txt"), buffer);
        OfflineAlertBuffer restored = new OfflineAlertBuffer();
        new DataLoader().loadSmsQueue(tmpDir.resolve("sms_queue.txt"), restored);
        OfflineSMSAlert restoredPending = restored.getPendingPackets().get(0);
        assertTrue(restoredPending.getCriticalCount() == 2 && details.equals(restoredPending.getDetails()),
                "31b. Extended SMS fields survive pending-queue restart");

        VerificationEngine verification = new VerificationEngine(zones, new LinkedHashMap<>(), List.of());
        buffer.processBatch(1, verification);
        assertTrue(zone.getZoneStatus() == ZoneStatus.ACTIVE && zone.getTrappedCount() == 5
                        && zone.getInjuredCount() == 3 && zone.getCriticalInjuryCount() == 2,
                "31c. Verified SMS updates incident casualties and reactivates the zone");
        persistence.saveAlerts(tmpDir.resolve("alert_history.txt"), verification.getAlertHistory());
        OfflineSMSAlert restoredHistory = (OfflineSMSAlert) new DataLoader()
                .loadAlertHistory(tmpDir.resolve("alert_history.txt")).get(0);
        assertTrue(restoredHistory.getCriticalCount() == 2 && details.equals(restoredHistory.getDetails()),
                "31d. Extended SMS fields survive alert-history restart");
    }

    private static void test32_ResourceManagementPersistence() throws Exception {
        Path dataDir = Files.createTempDirectory("sdrs_resource_management_test");
        Path reportsDir = Files.createTempDirectory("sdrs_resource_reports_test");
        new DataPersistence().saveAll(dataDir, new LinkedHashMap<>(), new ArrayList<>(),
                new ArrayList<>(), new ArrayList<>(), new LinkedHashMap<>(), defaultInventory(),
                new ArrayList<>(), new ArrayList<>());

        SDRSApplication app = new SDRSApplication(dataDir, reportsDir);
        assertTrue(app.getZones().isEmpty(), "32a. Empty zone file starts without seeded incidents");
        app.addRescueUnit(new BoatRescueUnit("BOAT-NEW", 100, 100, 1.5, 45, 10, "BASE", false, 10));
        app.addHospital(new Hospital("H-NEW", "New Hospital", "North", 5.0, 10, 10, 5, 5, 2, 2));
        app.addShelter(new ReliefShelter("S-NEW", "New Shelter", "East", 6.0, 100, 0));
        assertTrue(app.getFleet().size() == 1 && app.getHospitals().size() == 1 && app.getShelters().size() == 1,
                "32b. Rescue units, hospitals, and shelters can be added");
        assertTrue(app.getShelters().get(0).getOccupiedCapacity() == 0,
                "32b1. Newly added shelters start with empty capacity");
        app.saveData();

        SDRSApplication restored = new SDRSApplication(dataDir, reportsDir);
        assertTrue(restored.getFleet().size() == 1 && restored.getHospitals().size() == 1
                        && restored.getShelters().size() == 1,
                "32c. Added resources persist across restart");
        restored.removeRescueUnit("BOAT-NEW");
        restored.removeHospital("H-NEW");
        restored.removeShelter("S-NEW");
        assertTrue(restored.getFleet().isEmpty() && restored.getHospitals().isEmpty()
                        && restored.getShelters().isEmpty(),
                "32d. Idle/unused resources can be removed");
    }

    private static void test33_OnHoldMissionsRetryWhenResourcesReturn() throws Exception {
        Map<String, DisasterZone> zones = new LinkedHashMap<>();
        DisasterZone injuredZone = new DisasterZone("Z-HOLD", "Waiting Hospital", DisasterType.FLOOD,
                TerrainType.FLOODED, WeatherType.CLEAR, 0, 1, 1, 5, 10, 5.0, ZoneStatus.ACTIVE);
        zones.put(injuredZone.getZoneId(), injuredZone);
        BoatRescueUnit boat = new BoatRescueUnit("B-HOLD", 200, 250, 1.5, 45, 15, "BASE", false, 20);
        List<Hospital> hospitals = new ArrayList<>();
        DispatchCenter dc = new DispatchCenter(zones, List.of(boat),
                new HospitalRoutingService(hospitals), new ShelterAllocationService(new ArrayList<>()),
                new InventoryService(defaultInventory()));

        Mission held = dc.dispatchZone(injuredZone);
        assertTrue(held.getMissionStatus() == MissionStatus.ON_HOLD
                        && boat.getStatus() == UnitStatus.IDLE && held.getCompletedAt() == null,
                "33a. Facility capacity shortage leaves mission on hold and releases the rescue unit");

        Path missionFile = Files.createTempFile("sdrs_on_hold_mission", ".txt");
        new DataPersistence().saveMissions(missionFile, List.of(held));
        Mission restored = new DataLoader().loadMissionHistory(missionFile, zones, List.of(boat)).get(0);
        Files.deleteIfExists(missionFile);
        assertTrue(restored.getMissionStatus() == MissionStatus.ON_HOLD,
                "33b. On-hold status survives mission-history persistence");

        hospitals.add(new Hospital("H-HOLD", "Ready ICU", "North", 3.0, 0, 0, 0, 0, 1, 1));
        dc.retryOnHoldMissions();
        assertTrue(held.getMissionStatus() == MissionStatus.COMPLETED
                        && injuredZone.getInjuredCount() == 0 && dc.getMissionHistory().size() == 1,
                "33c. Releasing hospital capacity retries the same mission automatically");

        DisasterZone rescueZone = new DisasterZone("Z-TEAM-HOLD", "Waiting Team", DisasterType.FLOOD,
                TerrainType.FLOODED, WeatherType.CLEAR, 1, 0, 0, 5, 10, 5.0, ZoneStatus.ACTIVE);
        DisasterZone currentZone = new DisasterZone("Z-BUSY", "Current Mission", DisasterType.FLOOD,
                TerrainType.FLOODED, WeatherType.CLEAR, 0, 0, 0, 0, 0, 1.0, ZoneStatus.RESOLVED);
        Mission busyMission = new Mission("MSN-BUSY-HOLD", currentZone, boat);
        busyMission.transitionTo(MissionStatus.ASSIGNED);
        boat.setActiveMission(busyMission);
        boat.changeStatus(UnitStatus.ASSIGNED);
        DispatchCenter teamDispatch = new DispatchCenter(Map.of(rescueZone.getZoneId(), rescueZone),
                List.of(boat), new HospitalRoutingService(defaultHospitals()),
                new ShelterAllocationService(defaultShelters()), new InventoryService(defaultInventory()));
        Mission waitingForTeam = teamDispatch.dispatchSpecificUnit(rescueZone, boat);
        teamDispatch.restoreMissionHistory(List.of(busyMission, waitingForTeam));
        teamDispatch.cancelMission(busyMission.getMissionId(), "Release team for pending dispatch");
        assertTrue(waitingForTeam.getMissionStatus() == MissionStatus.COMPLETED
                        && rescueZone.getTrappedCount() == 0,
                "33d. A held dispatch starts automatically when its selected team becomes available");
    }

    private static void test34_ResourceShortagesPauseAndResumeMissions() throws Exception {
        DisasterZone foodZone = new DisasterZone("Z-FOOD-HOLD", "Limited Food", DisasterType.FLOOD,
                TerrainType.FLOODED, WeatherType.CLEAR, 5, 0, 0, 5, 10, 5.0, ZoneStatus.ACTIVE);
        BoatRescueUnit foodBoat = new BoatRescueUnit("B-FOOD-HOLD", 100, 100, 1.5, 45, 3,
                "BASE", false, 5);
        BaseInventory foodInventory = new BaseInventory(500, 500, 2, 100, 100, 100, 10, 100, 10, 10);
        DispatchCenter foodDispatch = new DispatchCenter(Map.of(foodZone.getZoneId(), foodZone),
                List.of(foodBoat), new HospitalRoutingService(new ArrayList<>()),
                new ShelterAllocationService(List.of(new ReliefShelter("S-FOOD", "Food Camp", "Center", 4, 20, 0))),
                new InventoryService(foodInventory));

        Mission foodMission = foodDispatch.dispatchZone(foodZone);
        assertTrue(foodMission.getMissionStatus() == MissionStatus.ON_HOLD
                        && foodMission.getRescuedCount() == 2 && foodZone.getTrappedCount() == 3
                        && foodBoat.getStatus() == UnitStatus.IDLE
                        && foodMission.getRoutingSummary().contains("3 food rations")
                        && foodMission.getRoutingSummary().contains("automatically dispatch"),
                "34a. Rescue uses available food, returns the team, and states the exact shortage");
        DispatchCenter.MissionRestockPlan foodPlan = foodDispatch.getMissionRestockPlan(foodMission.getMissionId());
        assertTrue(foodPlan.foodRations() == 3 && foodPlan.medicalKits() == 0
                        && foodPlan.fuelLiters() == 0.0,
                "34b. Restock plan reports only the exact food shortage");
        foodDispatch.restockAndResumeHeldMission(foodMission.getMissionId());
        assertTrue(foodMission.getMissionStatus() == MissionStatus.COMPLETED
                        && foodMission.getRescuedCount() == 5 && foodZone.getTrappedCount() == 0
                        && foodInventory.getFoodRations() == 0,
                "34c. Exact restock resumes the same mission and completes the rescue");

        DisasterZone bedZone = new DisasterZone("Z-BED-HOLD", "Limited Beds", DisasterType.FLOOD,
                TerrainType.FLOODED, WeatherType.CLEAR, 0, 4, 0, 5, 10, 5.0, ZoneStatus.ACTIVE);
        BoatRescueUnit bedBoat = new BoatRescueUnit("B-BED-HOLD", 100, 100, 1.5, 45, 3,
                "BASE", false, 5);
        List<Hospital> bedHospitals = new ArrayList<>();
        bedHospitals.add(new Hospital("H-BED-1", "First Bed", "North", 4, 1, 1, 0, 0, 0, 0));
        DispatchCenter bedDispatch = new DispatchCenter(Map.of(bedZone.getZoneId(), bedZone),
                List.of(bedBoat), new HospitalRoutingService(bedHospitals),
                new ShelterAllocationService(new ArrayList<>()),
                new InventoryService(new BaseInventory(500, 500, 100, 100, 10, 10,
                        10, 10, 10, 10)));

        Mission bedMission = bedDispatch.dispatchZone(bedZone);
        assertTrue(bedMission.getMissionStatus() == MissionStatus.ON_HOLD
                        && bedMission.getTransportedInjuredCount() == 1 && bedZone.getInjuredCount() == 3
                        && bedMission.getRoutingSummary().contains("Increase hospital bed capacity by 3")
                        && bedMission.getRoutingSummary().contains("automatically dispatch"),
                "34d. Mission states the additional hospital bed capacity required");
        assertThrows(HospitalCapacityExceededException.class,
                () -> bedDispatch.getMissionRestockPlan(bedMission.getMissionId()),
                "34e. Mission restock reports that hospital bed capacity must increase first");
        assertTrue(bedMission.getMissionStatus() == MissionStatus.ON_HOLD
                        && bedMission.getTransportedInjuredCount() == 1,
                "34f. Bed-capacity error does not change or partially restock the held mission");
        bedHospitals.add(new Hospital("H-BED-2", "Overflow Ward", "South", 6, 3, 3, 0, 0, 0, 0));
        bedDispatch.restockAndResumeHeldMission(bedMission.getMissionId());
        assertTrue(bedMission.getMissionStatus() == MissionStatus.COMPLETED
                        && bedMission.getTransportedInjuredCount() == 4 && bedZone.getInjuredCount() == 0,
                "34g. Increasing hospital bed capacity allows the held patient transport to complete");

        DisasterZone medicalZone = new DisasterZone("Z-MED-HOLD", "Limited Kits", DisasterType.FLOOD,
                TerrainType.FLOODED, WeatherType.CLEAR, 0, 4, 0, 5, 10, 5.0, ZoneStatus.ACTIVE);
        BoatRescueUnit medicalBoat = new BoatRescueUnit("B-MED-HOLD", 100, 100, 1.5, 45, 3,
                "BASE", false, 5);
        BaseInventory medicalInventory = new BaseInventory(500, 500, 100, 100, 2, 10,
                10, 10, 10, 10);
        DispatchCenter medicalDispatch = new DispatchCenter(Map.of(medicalZone.getZoneId(), medicalZone),
                List.of(medicalBoat),
                new HospitalRoutingService(List.of(new Hospital("H-MED", "Medical Ward", "North", 4,
                        4, 4, 0, 0, 0, 0))),
                new ShelterAllocationService(new ArrayList<>()),
                new InventoryService(medicalInventory));

        Mission medicalMission = medicalDispatch.dispatchZone(medicalZone);
        assertTrue(medicalMission.getMissionStatus() == MissionStatus.ON_HOLD
                        && medicalMission.getTransportedInjuredCount() == 2 && medicalZone.getInjuredCount() == 2
                        && medicalMission.getRoutingSummary().contains("2 medical kits")
                        && medicalMission.getRoutingSummary().contains("automatically dispatch"),
                "34h. Mission states the exact medical-kit shortage");
        DispatchCenter.MissionRestockPlan medicalPlan =
                medicalDispatch.getMissionRestockPlan(medicalMission.getMissionId());
        medicalDispatch.restockAndResumeHeldMission(medicalMission.getMissionId());
        assertTrue(medicalMission.getMissionStatus() == MissionStatus.COMPLETED
                        && medicalMission.getTransportedInjuredCount() == 4 && medicalZone.getInjuredCount() == 0
                        && medicalPlan.medicalKits() == 2 && medicalInventory.getMedicalKits() == 0,
                "34i. Restocking only the exact medical-kit shortage completes the patient transport");

        DisasterZone fuelZone = new DisasterZone("Z-FUEL-HOLD", "Limited Fuel", DisasterType.FLOOD,
                TerrainType.FLOODED, WeatherType.CLEAR, 1, 0, 0, 5, 10, 5.0, ZoneStatus.ACTIVE);
        BoatRescueUnit fuelBoat = new BoatRescueUnit("B-FUEL-HOLD", 0, 100, 1.5, 45, 3,
                "BASE", false, 5);
        BaseInventory fuelInventory = new BaseInventory(0, 500, 100, 100, 10, 10,
                10, 10, 10, 10);
        DispatchCenter fuelDispatch = new DispatchCenter(Map.of(fuelZone.getZoneId(), fuelZone),
                List.of(fuelBoat),
                new HospitalRoutingService(new ArrayList<>()),
                new ShelterAllocationService(List.of(new ReliefShelter("S-FUEL", "Fuel Camp", "Center", 4, 20, 0))),
                new InventoryService(fuelInventory));

        Mission fuelMission = fuelDispatch.dispatchSpecificUnit(fuelZone, fuelBoat);
        assertTrue(fuelMission.getMissionStatus() == MissionStatus.ON_HOLD
                        && fuelBoat.getFuelLevel() == 0 && fuelMission.getRescuedCount() == 0,
                "34j. A mission waits when base fuel cannot safely complete a round trip");
        DispatchCenter.MissionRestockPlan fuelPlan = fuelDispatch.getMissionRestockPlan(fuelMission.getMissionId());
        fuelDispatch.restockAndResumeHeldMission(fuelMission.getMissionId());
        assertTrue(fuelMission.getMissionStatus() == MissionStatus.COMPLETED
                        && fuelMission.getRescuedCount() == 1 && fuelInventory.getCentralFuel() == 0
                        && Math.abs(fuelPlan.fuelLiters() - 16.5) < 0.000001
                        && Math.abs(fuelInventory.getTotalFuelConsumed() - 16.5) < 0.000001,
                "34k. Exact fuel shortfall enables the held dispatch without over-restocking");
    }

    private static void test35_DefaultInventoryCapacity() throws Exception {
        Path inventoryPath = Files.createTempFile("sdrs-inventory", ".txt");
        Files.delete(inventoryPath);
        BaseInventory inventory = new DataLoader().loadInventory(inventoryPath);
        assertTrue(inventory.getMaxFuelCapacity() == 50000.0
                        && inventory.getMaxFoodRations() == 10000,
                "35. Missing inventory data uses the configured fuel and food capacities");
    }

    private static void test36_AdminVerificationAndInventoryLimits() throws Exception {
        Map<String, DisasterZone> zones = new LinkedHashMap<>();
        DisasterZone zone = new DisasterZone("Z36", "Admin Verify", DisasterType.FLOOD,
                TerrainType.FLOODED, WeatherType.CLEAR, 0, 0, 0, 5, 0, 5.0, ZoneStatus.ACTIVE);
        zones.put(zone.getZoneId(), zone);
        VerificationEngine verification = new VerificationEngine(zones, new LinkedHashMap<>(), List.of());
        CitizenSOSAlert alert = new CitizenSOSAlert("A36", zone.getZoneId(), DisasterType.FLOOD,
                5, 2, "03001234567", "Citizens need rescue");
        verification.verifyAlert(alert);
        assertTrue(alert.getAlertStatus() == AlertStatus.PROBABLE,
                "36a. Citizen report begins in the normal verification pipeline");
        verification.verifyCitizenReportByAdmin(alert);
        assertTrue(alert.getAlertStatus() == AlertStatus.VERIFIED
                        && zone.getTrappedCount() == 5 && zone.getInjuredCount() == 2,
                "36b. Administrator verification verifies the citizen report and updates the zone");

        BaseInventory inventory = new BaseInventory(5000, 5000, 1000, 1000, 300, 300,
                200, 200, 100, 100);
        inventory.setMedicalLimits(500, 50);
        inventory.restockMedicalKits(250);
        inventory.setMedicalLimits(250, 25);
        assertTrue(inventory.getMaxMedicalKits() == 250
                        && inventory.getMinimumMedicalKits() == 25
                        && inventory.getMedicalKits() == 250,
                "36c. Administrator can increase or decrease medical-kit capacity");
        assertThrows(IllegalArgumentException.class,
                () -> inventory.setMedicalLimits(20, 30),
                "36d. Inventory limits reject a minimum level above maximum capacity");
    }
}
