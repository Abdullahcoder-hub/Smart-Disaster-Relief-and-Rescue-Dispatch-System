package com.sdrs.io;

import com.sdrs.alerts.AlertSource;
import com.sdrs.alerts.CitizenSOSAlert;
import com.sdrs.alerts.OfficerAlert;
import com.sdrs.alerts.OfflineSMSAlert;
import com.sdrs.alerts.TelemetryAlert;
import com.sdrs.engine.OfflineAlertBuffer;
import com.sdrs.enums.AlertStatus;
import com.sdrs.enums.AlertType;
import com.sdrs.enums.DisasterType;
import com.sdrs.enums.MissionStatus;
import com.sdrs.enums.ReporterStatus;
import com.sdrs.enums.TerrainType;
import com.sdrs.enums.UnitStatus;
import com.sdrs.enums.WeatherType;
import com.sdrs.enums.ZoneStatus;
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
import com.sdrs.util.IdGenerator;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class DataLoader {
    private final List<String> loadWarnings = new ArrayList<>();

    public Map<String, DisasterZone> loadZones(Path path) {
        Map<String, DisasterZone> zones = new LinkedHashMap<>();
        if (!Files.exists(path)) return zones;
        try (BufferedReader br = Files.newBufferedReader(path)) {
            String line;
            int lineNo = 0;
            while ((line = br.readLine()) != null) {
                lineNo++;
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] p = line.split("\\|");
                if (p.length < 16) {
                    loadWarnings.add("zone_telemetry.txt line " + lineNo + " skipped: insufficient columns");
                    continue;
                }
                try {
                    String zoneId = p[0].trim();
                    String name = p[1].trim();
                    DisasterType disaster = DisasterType.valueOf(p[2].trim());
                    TerrainType terrain = TerrainType.valueOf(p[3].trim());
                    WeatherType weather = WeatherType.valueOf(p[4].trim());
                    int trapped = Integer.parseInt(p[5].trim());
                    int injured = Integer.parseInt(p[6].trim());
                    int critical = Integer.parseInt(p[7].trim());
                    int damage = Integer.parseInt(p[8].trim());
                    int waitMin = Integer.parseInt(p[9].trim());
                    double dist = Double.parseDouble(p[10].trim());
                    ZoneStatus status = ZoneStatus.valueOf(p[11].trim());
                    boolean hasTelemetry = Boolean.parseBoolean(p[12].trim());
                    double water = Double.parseDouble(p[13].trim());
                    double seismic = Double.parseDouble(p[14].trim());
                    double wind = Double.parseDouble(p[15].trim());

                    DisasterZone zone = new DisasterZone(zoneId, name, disaster, terrain, weather,
                            trapped, injured, critical, damage, waitMin, dist, status);
                    if (hasTelemetry) {
                        zone.setTelemetry(water, seismic, wind);
                    }
                    zones.put(zoneId, zone);
                } catch (Exception e) {
                    loadWarnings.add("zone_telemetry.txt line " + lineNo + " invalid: " + e.getMessage());
                }
            }
        } catch (IOException e) {
            loadWarnings.add("Failed reading zone_telemetry.txt: " + e.getMessage());
        }
        return zones;
    }

    public List<RescueUnit> loadFleet(Path path) {
        List<RescueUnit> fleet = new ArrayList<>();
        if (!Files.exists(path)) return fleet;
        try (BufferedReader br = Files.newBufferedReader(path)) {
            String line;
            int lineNo = 0;
            while ((line = br.readLine()) != null) {
                lineNo++;
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] p = line.split("\\|");
                if (p.length < 10) {
                    loadWarnings.add("fleet_data.txt line " + lineNo + " skipped: insufficient columns");
                    continue;
                }
                try {
                    String type = p[0].trim();
                    String id = p[1].trim();
                    double fuel = Double.parseDouble(p[2].trim());
                    double maxFuel = Double.parseDouble(p[3].trim());
                    double rate = Double.parseDouble(p[4].trim());
                    double speed = Double.parseDouble(p[5].trim());
                    int cap = Integer.parseInt(p[6].trim());
                    String loc = p[7].trim();
                    boolean maint = Boolean.parseBoolean(p[8].trim());
                    String extra = p[9].trim();

                    RescueUnit unit = switch (type) {
                        case "BOAT" -> new BoatRescueUnit(id, fuel, maxFuel, rate, speed, cap, loc, maint, Integer.parseInt(extra));
                        case "CARDIAC" -> new CardiacMedicalUnit(id, fuel, maxFuel, rate, speed, cap, loc, maint, Integer.parseInt(extra));
                        case "HELI" -> new AerialHelicopterUnit(id, fuel, maxFuel, rate, speed, cap, loc, maint, Boolean.parseBoolean(extra));
                        case "HEAVY" -> new HeavySearchAndRescueUnit(id, fuel, maxFuel, rate, speed, cap, loc, maint, Integer.parseInt(extra));
                        case "TRUCK" -> new ReliefSupplyTruck(id, fuel, maxFuel, rate, speed, cap, loc, maint);
                        case "DRONE" -> new ReconDroneUnit(id, fuel, maxFuel, rate, speed, loc, maint, Boolean.parseBoolean(extra));
                        default -> throw new IllegalArgumentException("Unknown unit type: " + type);
                    };
                    if (p.length > 10) {
                        unit.changeStatus(UnitStatus.valueOf(p[10].trim()));
                    }
                    fleet.add(unit);
                } catch (Exception e) {
                    loadWarnings.add("fleet_data.txt line " + lineNo + " invalid: " + e.getMessage());
                }
            }
        } catch (IOException e) {
            loadWarnings.add("Failed reading fleet_data.txt: " + e.getMessage());
        }
        return fleet;
    }

    public void loadFacilities(Path path, List<Hospital> hospitals, List<ReliefShelter> shelters) {
        if (!Files.exists(path)) return;
        try (BufferedReader br = Files.newBufferedReader(path)) {
            String line;
            int lineNo = 0;
            while ((line = br.readLine()) != null) {
                lineNo++;
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] p = line.split("\\|");
                try {
                    if ("HOSPITAL".equals(p[0].trim()) && p.length >= 11) {
                        hospitals.add(new Hospital(
                                p[1].trim(), p[2].trim(), p[3].trim(), Double.parseDouble(p[4].trim()),
                                Integer.parseInt(p[5].trim()), Integer.parseInt(p[6].trim()),
                                Integer.parseInt(p[7].trim()), Integer.parseInt(p[8].trim()),
                                Integer.parseInt(p[9].trim()), Integer.parseInt(p[10].trim())));
                    } else if ("SHELTER".equals(p[0].trim()) && p.length >= 7) {
                        shelters.add(new ReliefShelter(
                                p[1].trim(), p[2].trim(), p[3].trim(), Double.parseDouble(p[4].trim()),
                                Integer.parseInt(p[5].trim()), Integer.parseInt(p[6].trim())));
                    } else {
                        loadWarnings.add("facilities_data.txt line " + lineNo + " skipped: invalid format");
                    }
                } catch (Exception e) {
                    loadWarnings.add("facilities_data.txt line " + lineNo + " invalid: " + e.getMessage());
                }
            }
        } catch (IOException e) {
            loadWarnings.add("Failed reading facilities_data.txt: " + e.getMessage());
        }
    }

    public Map<String, ReporterProfile> loadReporters(Path path) {
        Map<String, ReporterProfile> map = new LinkedHashMap<>();
        if (!Files.exists(path)) return map;
        try (BufferedReader br = Files.newBufferedReader(path)) {
            String line;
            int lineNo = 0;
            while ((line = br.readLine()) != null) {
                lineNo++;
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] p = line.split("\\|");
                if (p.length < 4) {
                    loadWarnings.add("reporter_data.txt line " + lineNo + " skipped: insufficient columns");
                    continue;
                }
                try {
                    String id = p[0].trim();
                    String phone = p[1].trim();
                    double trust = Double.parseDouble(p[2].trim());
                    ReporterStatus status = ReporterStatus.valueOf(p[3].trim());
                    ReporterProfile rp = new ReporterProfile(id, phone, trust, status);
                    if (p.length >= 5 && !p[4].trim().isEmpty()) {
                        for (String entry : p[4].trim().split(";")) {
                            rp.addReportEntry(entry);
                            
                            if (p.length < 6) {
                                int firstColon = entry.indexOf(':');
                                if (firstColon > 0 && entry.indexOf(':', firstColon + 1) > firstColon) {
                                    rp.registerVoteForZone(entry.substring(firstColon + 1));
                                }
                            }
                        }
                    }
                    if (p.length >= 6 && !p[5].trim().isEmpty()) {
                        for (String voteKey : p[5].trim().split(";")) {
                            rp.registerVoteForZone(voteKey.trim());
                        }
                    }
                    syncSeq(id, "REP-");
                    map.put(phone, rp);
                } catch (Exception e) {
                    loadWarnings.add("reporter_data.txt line " + lineNo + " invalid: " + e.getMessage());
                }
            }
        } catch (IOException e) {
            loadWarnings.add("Failed reading reporter_data.txt: " + e.getMessage());
        }
        return map;
    }

    public BaseInventory loadInventory(Path path) {
        if (!Files.exists(path)) {
            return new BaseInventory(50000.0, 50000.0, 10000, 10000, 300, 300, 200, 200, 100, 100);
        }
        try (BufferedReader br = Files.newBufferedReader(path)) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] p = line.split("\\|");
                if (p.length >= 10) {
                    BaseInventory inv = new BaseInventory(
                            Double.parseDouble(p[0].trim()), Double.parseDouble(p[1].trim()),
                            Integer.parseInt(p[2].trim()), Integer.parseInt(p[3].trim()),
                            Integer.parseInt(p[4].trim()), Integer.parseInt(p[5].trim()),
                            Integer.parseInt(p[6].trim()), Integer.parseInt(p[7].trim()),
                            Integer.parseInt(p[8].trim()), Integer.parseInt(p[9].trim()));
                    if (p.length >= 15) {
                        inv.restoreTotals(
                                Double.parseDouble(p[10].trim()),
                                Integer.parseInt(p[11].trim()),
                                Integer.parseInt(p[12].trim()),
                                Integer.parseInt(p[13].trim()),
                                Integer.parseInt(p[14].trim()));
                    }
                    if (p.length >= 20) {
                        inv.restoreMinimumLevels(
                                Double.parseDouble(p[15].trim()),
                                Integer.parseInt(p[16].trim()),
                                Integer.parseInt(p[17].trim()),
                                Integer.parseInt(p[18].trim()),
                                Integer.parseInt(p[19].trim()));
                    }
                    return inv;
                }
            }
        } catch (Exception e) {
            loadWarnings.add("inventory_data.txt invalid, using defaults: " + e.getMessage());
        }
        return new BaseInventory(50000.0, 50000.0, 10000, 10000, 300, 300, 200, 200, 100, 100);
    }

    public List<Mission> loadMissionHistory(Path path, Map<String, DisasterZone> zones, List<RescueUnit> fleet) {
        List<Mission> list = new ArrayList<>();
        if (!Files.exists(path)) return list;
        Map<String, RescueUnit> unitMap = new LinkedHashMap<>();
        for (RescueUnit u : fleet) unitMap.put(u.getUnitId(), u);

        try (BufferedReader br = Files.newBufferedReader(path)) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] p = line.split("\\|", -1);
                if (p.length >= 11) {
                    try {
                        String id = p[0].trim();
                        DisasterZone z = zones.get(p[1].trim());
                        RescueUnit u = unitMap.get(p[2].trim());
                        MissionStatus status = MissionStatus.valueOf(p[3].trim());
                        int rescued = Integer.parseInt(p[4].trim());
                        int injured = Integer.parseInt(p[5].trim());
                        double fuel = Double.parseDouble(p[6].trim());
                        String created = p[7].trim();
                        String completed = p[8].trim();
                        int trips = Integer.parseInt(p[9].trim());
                        String summary = p[10].trim();
                        syncSeq(id, "MSN-");
                        list.add(new Mission(id, z, u, status, rescued, injured, fuel, created, completed, trips, summary));
                    } catch (Exception e) {
                        loadWarnings.add("mission_history.txt invalid entry: " + e.getMessage());
                    }
                }
            }
        } catch (IOException e) {
            loadWarnings.add("Failed reading mission_history.txt: " + e.getMessage());
        }
        return list;
    }

    public List<AlertSource> loadAlertHistory(Path path) {
        List<AlertSource> list = new ArrayList<>();
        if (!Files.exists(path)) return list;
        try (BufferedReader br = Files.newBufferedReader(path)) {
            String line;
            int lineNo = 0;
            while ((line = br.readLine()) != null) {
                lineNo++;
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] p = line.split("\\|", -1);
                if (p.length >= 8) {
                    try {
                        String id = p[0].trim();
                        AlertType type = AlertType.valueOf(p[1].trim());
                        String zoneId = p[2].trim();
                        DisasterType dType = DisasterType.valueOf(p[3].trim());
                        int trapped = Integer.parseInt(p[4].trim());
                        int injured = Integer.parseInt(p[5].trim());
                        AlertStatus status = AlertStatus.valueOf(p[6].trim());
                        String reporter = p[7].trim();
                        String note = p.length > 8 ? decodeField(p[8].trim()) : "";
                        String timestamp = p.length > 9 ? p[9].trim() : null;
                        String payload = p.length > 10 ? decodeField(p[10]) : "";
                        double water = p.length > 11 && !p[11].isBlank() ? Double.parseDouble(p[11].trim()) : 0.0;
                        double seismic = p.length > 12 && !p[12].isBlank() ? Double.parseDouble(p[12].trim()) : 0.0;
                        double wind = p.length > 13 && !p[13].isBlank() ? Double.parseDouble(p[13].trim()) : 0.0;
                        int critical = p.length > 14 && !p[14].isBlank() ? Integer.parseInt(p[14].trim()) : 0;
                        String details = p.length > 15 ? decodeField(p[15]) : "";

                        syncSeq(id, "ALT-");
                        AlertSource alert = switch (type) {
                            case CITIZEN_SOS -> new CitizenSOSAlert(id, zoneId, dType, trapped, injured, reporter, payload, timestamp);
                            case OFFICER -> new OfficerAlert(id, zoneId, dType, trapped, injured, reporter,
                                    payload.isEmpty() ? "AUTH-RESTORED" : payload, timestamp);
                            case OFFLINE_SMS -> new OfflineSMSAlert(id, zoneId, dType, trapped, injured,
                                    critical, details, reporter, payload, timestamp);
                            case TELEMETRY -> new TelemetryAlert(id, zoneId, dType, trapped, injured, reporter, water, seismic, wind, timestamp);
                        };
                        alert.setAlertStatus(status);
                        alert.setVerificationNote(note);
                        list.add(alert);
                    } catch (Exception e) {
                        loadWarnings.add("alert_history.txt line " + lineNo + " invalid: " + e.getMessage());
                    }
                }
            }
        } catch (IOException e) {
            loadWarnings.add("Failed reading alert_history.txt: " + e.getMessage());
        }
        return list;
    }

    public void loadSmsQueue(Path path, OfflineAlertBuffer smsBuffer) {
        if (smsBuffer == null || !Files.exists(path)) return;
        boolean online = false;
        int processedCount = 0;
        List<OfflineSMSAlert> pending = new ArrayList<>();
        Set<String> seenKeys = new LinkedHashSet<>();

        try (BufferedReader br = Files.newBufferedReader(path)) {
            String line;
            int lineNo = 0;
            while ((line = br.readLine()) != null) {
                lineNo++;
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] p = line.split("\\|", -1);
                try {
                    String recordType = p[0].trim();
                    switch (recordType) {
                        case "ONLINE" -> {
                            if (p.length >= 2) online = Boolean.parseBoolean(p[1].trim());
                        }
                        case "PROCESSED" -> {
                            if (p.length >= 2) processedCount = Integer.parseInt(p[1].trim());
                        }
                        case "PENDING" -> {
                            if (p.length >= 9) {
                                String id = p[1].trim();
                                String zoneId = p[2].trim();
                                DisasterType dType = DisasterType.valueOf(p[3].trim());
                                int trapped = Integer.parseInt(p[4].trim());
                                int injured = Integer.parseInt(p[5].trim());
                                boolean extended = p.length >= 11;
                                int critical = extended ? Integer.parseInt(p[6].trim()) : 0;
                                String phone = p[extended ? 7 : 6].trim();
                                String ts = p[extended ? 8 : 7].trim();
                                String raw = decodeField(p[extended ? 9 : 8]);
                                String details = extended ? decodeField(p[10]) : "";
                                syncSeq(id, "ALT-");
                                OfflineSMSAlert sms = new OfflineSMSAlert(id, zoneId, dType, trapped, injured,
                                        critical, details, phone, raw, ts);
                                sms.processAlert();
                                pending.add(sms);
                            }
                        }
                        case "SEEN" -> {
                            if (p.length >= 2) {
                                seenKeys.add(decodeField(p[1]));
                            }
                        }
                        default -> loadWarnings.add("sms_queue.txt line " + lineNo + " unknown record type: " + recordType);
                    }
                } catch (Exception e) {
                    loadWarnings.add("sms_queue.txt line " + lineNo + " invalid: " + e.getMessage());
                }
            }
        } catch (IOException e) {
            loadWarnings.add("Failed reading sms_queue.txt: " + e.getMessage());
        }
        smsBuffer.restoreState(pending, seenKeys, online, processedCount);
    }

    public static String decodeField(String value) {
        if (value == null) return "";
        return value.replace("%%PIPE%%", "|").replace("%%NL%%", "\n");
    }

    private void syncSeq(String id, String prefix) {
        if (id != null && id.startsWith(prefix)) {
            try {
                int num = Integer.parseInt(id.substring(prefix.length()));
                switch (prefix) {
                    case "ALT-" -> IdGenerator.syncAlertSeq(num);
                    case "MSN-" -> IdGenerator.syncMissionSeq(num);
                    case "REP-" -> IdGenerator.syncReporterSeq(num);
                }
            } catch (NumberFormatException ignored) {}
        }
    }

    public List<String> getLoadWarnings() {
        return List.copyOf(loadWarnings);
    }
}
