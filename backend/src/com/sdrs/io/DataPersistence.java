package com.sdrs.io;

import com.sdrs.alerts.AlertSource;
import com.sdrs.alerts.CitizenSOSAlert;
import com.sdrs.alerts.OfficerAlert;
import com.sdrs.alerts.OfflineSMSAlert;
import com.sdrs.alerts.TelemetryAlert;
import com.sdrs.engine.OfflineAlertBuffer;
import com.sdrs.fleet.AerialHelicopterUnit;
import com.sdrs.fleet.BoatRescueUnit;
import com.sdrs.fleet.CardiacMedicalUnit;
import com.sdrs.fleet.HeavySearchAndRescueUnit;
import com.sdrs.fleet.ReconDroneUnit;
import com.sdrs.fleet.ReliefSupplyTruck;
import com.sdrs.fleet.RescueUnit;
import com.sdrs.model.BaseInventory;
import com.sdrs.model.DisasterZone;
import com.sdrs.model.Hospital;
import com.sdrs.model.Mission;
import com.sdrs.model.ReliefShelter;
import com.sdrs.model.ReporterProfile;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class DataPersistence {

    public void saveAll(Path dataDir,
                        Map<String, DisasterZone> zones,
                        List<RescueUnit> fleet,
                        List<Hospital> hospitals,
                        List<ReliefShelter> shelters,
                        Map<String, ReporterProfile> reporters,
                        BaseInventory inventory,
                        List<Mission> missions,
                        List<AlertSource> alerts) throws IOException {
        saveAll(dataDir, zones, fleet, hospitals, shelters, reporters, inventory, missions, alerts, null);
    }

    public void saveAll(Path dataDir,
                        Map<String, DisasterZone> zones,
                        List<RescueUnit> fleet,
                        List<Hospital> hospitals,
                        List<ReliefShelter> shelters,
                        Map<String, ReporterProfile> reporters,
                        BaseInventory inventory,
                        List<Mission> missions,
                        List<AlertSource> alerts,
                        OfflineAlertBuffer smsBuffer) throws IOException {
        Files.createDirectories(dataDir);
        saveZones(dataDir.resolve("zone_telemetry.txt"), zones);
        saveFleet(dataDir.resolve("fleet_data.txt"), fleet);
        saveFacilities(dataDir.resolve("facilities_data.txt"), hospitals, shelters);
        saveReporters(dataDir.resolve("reporter_data.txt"), reporters);
        saveInventory(dataDir.resolve("inventory_data.txt"), inventory);
        saveMissions(dataDir.resolve("mission_history.txt"), missions);
        saveAlerts(dataDir.resolve("alert_history.txt"), alerts);
        if (smsBuffer != null) {
            saveSmsQueue(dataDir.resolve("sms_queue.txt"), smsBuffer);
        }
    }

    private void writeAtomically(Path target, List<String> lines) throws IOException {
        Files.createDirectories(target.getParent());
        Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
        try (BufferedWriter bw = Files.newBufferedWriter(tmp)) {
            for (String line : lines) {
                bw.write(line);
                bw.newLine();
            }
        }
        Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
    }

    public void saveZones(Path path, Map<String, DisasterZone> zones) throws IOException {
        List<String> lines = new java.util.ArrayList<>();
        lines.add("# zoneId|zoneName|disasterType|terrainType|weatherType|trapped|injured|critical|damage|waitMin|distance|status|hasTelemetry|waterM|seismicMag|windKmh");
        for (DisasterZone z : zones.values()) {
            lines.add(String.join("|",
                    z.getZoneId(), z.getZoneName(), z.getDisasterType().name(), z.getTerrainType().name(),
                    z.getWeatherType().name(), String.valueOf(z.getTrappedCount()), String.valueOf(z.getInjuredCount()),
                    String.valueOf(z.getCriticalInjuryCount()), String.valueOf(z.getDamageLevel()),
                    String.valueOf(z.getWaitingTime()), String.valueOf(z.getDistanceFromBase()),
                    z.getZoneStatus().name(), String.valueOf(z.isHasTelemetry()),
                    String.valueOf(z.getWaterLevelMeters()), String.valueOf(z.getSeismicMagnitude()),
                    String.valueOf(z.getWindSpeedKmh())));
        }
        writeAtomically(path, lines);
    }

    public void saveFleet(Path path, List<RescueUnit> fleet) throws IOException {
        List<String> lines = new java.util.ArrayList<>();
        lines.add("# type|unitId|fuel|maxFuel|consumptionPerKm|speedKmh|capacity|location|maintenance|extra|status");
        for (RescueUnit u : fleet) {
            String type;
            String extra;
            if (u instanceof BoatRescueUnit b) {
                type = "BOAT";
                extra = String.valueOf(b.getLifeJackets());
            } else if (u instanceof CardiacMedicalUnit c) {
                type = "CARDIAC";
                extra = String.valueOf(c.getTraumaKits());
            } else if (u instanceof AerialHelicopterUnit h) {
                type = "HELI";
                extra = String.valueOf(h.isHoistEquipped());
            } else if (u instanceof HeavySearchAndRescueUnit hr) {
                type = "HEAVY";
                extra = String.valueOf(hr.getHeavyEquipmentUnits());
            } else if (u instanceof ReliefSupplyTruck) {
                type = "TRUCK";
                extra = "0";
            } else if (u instanceof ReconDroneUnit d) {
                type = "DRONE";
                extra = String.valueOf(d.isThermalSensorActive());
            } else {
                continue;
            }
            lines.add(String.join("|",
                    type, u.getUnitId(), String.valueOf(u.getFuelLevel()), String.valueOf(u.getMaxFuelCapacity()),
                    String.valueOf(u.getFuelConsumptionPerKm()), String.valueOf(u.getSpeedKmh()),
                    String.valueOf(u.getCapacity()), u.getCurrentLocation(),
                    String.valueOf(u.isMaintenanceStatus()), extra, u.getStatus().name()));
        }
        writeAtomically(path, lines);
    }

    public void saveFacilities(Path path, List<Hospital> hospitals, List<ReliefShelter> shelters) throws IOException {
        List<String> lines = new java.util.ArrayList<>();
        lines.add("# HOSPITAL|id|name|loc|dist|genTot|genAvail|trTot|trAvail|icuTot|icuAvail");
        lines.add("# SHELTER|id|name|loc|dist|totalCap|occupiedCap");
        for (Hospital h : hospitals) {
            lines.add(String.join("|",
                    "HOSPITAL", h.getHospitalId(), h.getName(), h.getLocation(),
                    String.valueOf(h.getDistanceFromBase()),
                    String.valueOf(h.getGeneralBedsTotal()), String.valueOf(h.getGeneralBedsAvailable()),
                    String.valueOf(h.getTraumaBedsTotal()), String.valueOf(h.getTraumaBedsAvailable()),
                    String.valueOf(h.getIcuBedsTotal()), String.valueOf(h.getIcuBedsAvailable())));
        }
        for (ReliefShelter s : shelters) {
            lines.add(String.join("|",
                    "SHELTER", s.getShelterId(), s.getName(), s.getLocation(),
                    String.valueOf(s.getDistanceFromBase()),
                    String.valueOf(s.getTotalCapacity()), String.valueOf(s.getOccupiedCapacity())));
        }
        writeAtomically(path, lines);
    }

    public void saveReporters(Path path, Map<String, ReporterProfile> reporters) throws IOException {
        List<String> lines = new java.util.ArrayList<>();
        lines.add("# reporterId|phone|trustScore|status|historySemicolonSeparated|votedEventsSemicolonSeparated");
        for (ReporterProfile r : reporters.values()) {
            String hist = String.join(";", r.getReportHistory());
            String votes = String.join(";", r.getVotedEvents());
            lines.add(String.join("|",
                    r.getReporterId(), r.getPhoneNumber(),
                    String.format(Locale.ROOT, "%.2f", r.getTrustScore()),
                    r.getReporterStatus().name(), hist, votes));
        }
        writeAtomically(path, lines);
    }

    public void saveInventory(Path path, BaseInventory inv) throws IOException {
        List<String> lines = new java.util.ArrayList<>();
        lines.add("# fuel|maxFuel|food|maxFood|med|maxMed|tents|maxTents|eq|maxEq|totFuel|totFood|totMed|totTents|totEq|minFuel|minFood|minMed|minTents|minEq");
        lines.add(String.join("|",
                String.valueOf(inv.getCentralFuel()), String.valueOf(inv.getMaxFuelCapacity()),
                String.valueOf(inv.getFoodRations()), String.valueOf(inv.getMaxFoodRations()),
                String.valueOf(inv.getMedicalKits()), String.valueOf(inv.getMaxMedicalKits()),
                String.valueOf(inv.getTents()), String.valueOf(inv.getMaxTents()),
                String.valueOf(inv.getRescueEquipment()), String.valueOf(inv.getMaxRescueEquipment()),
                String.valueOf(inv.getTotalFuelConsumed()), String.valueOf(inv.getTotalFoodConsumed()),
                String.valueOf(inv.getTotalMedicalKitsConsumed()), String.valueOf(inv.getTotalTentsConsumed()),
                String.valueOf(inv.getTotalEquipmentConsumed()),
                String.valueOf(inv.getMinimumFuelLevel()), String.valueOf(inv.getMinimumFoodRations()),
                String.valueOf(inv.getMinimumMedicalKits()), String.valueOf(inv.getMinimumTents()),
                String.valueOf(inv.getMinimumRescueEquipment())));
        writeAtomically(path, lines);
    }

    public void saveMissions(Path path, List<Mission> missions) throws IOException {
        List<String> lines = new java.util.ArrayList<>();
        lines.add("# missionId|zoneId|unitId|status|rescued|injured|fuel|createdAt|completedAt|tripNumber|routingSummary");
        for (Mission m : missions) {
            lines.add(String.join("|",
                    m.getMissionId(),
                    m.getDisasterZone() != null ? m.getDisasterZone().getZoneId() : "N/A",
                    m.getRescueUnit() != null ? m.getRescueUnit().getUnitId() : "N/A",
                    m.getMissionStatus().name(),
                    String.valueOf(m.getRescuedCount()),
                    String.valueOf(m.getTransportedInjuredCount()),
                    String.valueOf(m.getFuelConsumed()),
                    m.getCreatedAt(),
                    m.getCompletedAt() == null ? "" : m.getCompletedAt(),
                    String.valueOf(m.getTripNumber()),
                    m.getRoutingSummary().replace("|", "/")));
        }
        writeAtomically(path, lines);
    }

    public void saveAlerts(Path path, List<AlertSource> alerts) throws IOException {
        List<String> lines = new java.util.ArrayList<>();
        lines.add("# alertId|type|zoneId|disasterType|trapped|injured|status|reporter|note|timestamp|payload|waterM|seismicMag|windKmh|critical|details");
        for (AlertSource a : alerts) {
            String payload = "";
            String water = "0.0";
            String seismic = "0.0";
            String wind = "0.0";
            String critical = "0";
            String details = "";
            if (a instanceof CitizenSOSAlert c) {
                payload = encodeField(c.getMessage());
            } else if (a instanceof OfflineSMSAlert s) {
                payload = encodeField(s.getRawPacket());
                critical = String.valueOf(s.getCriticalCount());
                details = encodeField(s.getDetails());
            } else if (a instanceof OfficerAlert o) {
                payload = encodeField(o.getAuthToken());
            } else if (a instanceof TelemetryAlert t) {
                water = String.valueOf(t.getWaterLevelMeters());
                seismic = String.valueOf(t.getSeismicMagnitude());
                wind = String.valueOf(t.getWindSpeedKmh());
            }
            lines.add(String.join("|",
                    a.getAlertId(), a.getSourceType().name(), a.getZoneId(), a.getDisasterType().name(),
                    String.valueOf(a.getTrappedCount()), String.valueOf(a.getInjuredCount()),
                    a.getAlertStatus().name(), a.getReporterIdentifier(),
                    encodeField(a.getVerificationNote()), a.getTimestamp(),
                    payload, water, seismic, wind, critical, details));
        }
        writeAtomically(path, lines);
    }

    public void saveSmsQueue(Path path, OfflineAlertBuffer smsBuffer) throws IOException {
        List<String> lines = new java.util.ArrayList<>();
        lines.add("# SDRS Offline SMS Buffer State");
        lines.add("ONLINE|" + smsBuffer.isNetworkOnline());
        lines.add("PROCESSED|" + smsBuffer.getProcessedCount());
        for (OfflineSMSAlert packet : smsBuffer.getPendingPackets()) {
            lines.add(String.join("|",
                    "PENDING",
                    packet.getAlertId(),
                    packet.getZoneId(),
                    packet.getDisasterType().name(),
                    String.valueOf(packet.getTrappedCount()),
                    String.valueOf(packet.getInjuredCount()),
                    String.valueOf(packet.getCriticalCount()),
                    packet.getSenderPhone(),
                    packet.getTimestamp(),
                    encodeField(packet.getRawPacket()),
                    encodeField(packet.getDetails())));
        }
        Set<String> seen = smsBuffer.getSeenPacketKeys();
        for (String key : seen) {
            lines.add("SEEN|" + encodeField(key));
        }
        writeAtomically(path, lines);
    }

    public static String encodeField(String value) {
        if (value == null) return "";
        return value.replace("|", "%%PIPE%%")
                .replace("\r", "")
                .replace("\n", "%%NL%%");
    }
}
