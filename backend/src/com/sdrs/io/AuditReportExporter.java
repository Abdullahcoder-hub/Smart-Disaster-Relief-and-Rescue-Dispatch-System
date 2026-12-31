package com.sdrs.io;

import com.sdrs.alerts.AlertSource;
import com.sdrs.engine.DispatchCenter;
import com.sdrs.engine.VerificationEngine;
import com.sdrs.enums.AlertStatus;
import com.sdrs.enums.MissionStatus;
import com.sdrs.model.BaseInventory;
import com.sdrs.model.Mission;
import com.sdrs.model.ReporterProfile;
import com.sdrs.service.HospitalRoutingService;
import com.sdrs.service.ShelterAllocationService;
import com.sdrs.util.TimeUtils;
import com.sdrs.util.ValidationUtils;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;

public class AuditReportExporter {

    public String buildAuditReport(VerificationEngine verificationEngine,
                                   DispatchCenter dispatchCenter,
                                   BaseInventory inventory,
                                   HospitalRoutingService hospitalService,
                                   ShelterAllocationService shelterService,
                                   Map<String, ReporterProfile> reporters) {
        List<AlertSource> alerts = verificationEngine.getAlertHistory();
        List<Mission> missions = dispatchCenter.getMissionHistory();

        long totalAlerts = alerts.size();
        long verifiedAlerts = verificationEngine.countByStatus(AlertStatus.VERIFIED);
        long suspiciousAlerts = verificationEngine.countByStatus(AlertStatus.SUSPICIOUS);
        long rejectedAlerts = verificationEngine.countByStatus(AlertStatus.REJECTED);

        long totalMissions = missions.size();
        long completedMissions = missions.stream().filter(m -> m.getMissionStatus() == MissionStatus.COMPLETED).count();
        long onHoldMissions = missions.stream().filter(m -> m.getMissionStatus() == MissionStatus.ON_HOLD).count();
        long cancelledMissions = missions.stream().filter(m -> m.getMissionStatus() == MissionStatus.CANCELLED).count();
        int totalCiviliansRescued = missions.stream().mapToInt(Mission::getRescuedCount).sum();
        int totalInjuredTransported = missions.stream().mapToInt(Mission::getTransportedInjuredCount).sum();
        double totalMissionFuel = missions.stream().mapToDouble(Mission::getFuelConsumed).sum();

        List<ReporterProfile> blacklisted = reporters.values().stream()
                .filter(ReporterProfile::isBlacklisted)
                .toList();

        StringBuilder sb = new StringBuilder();
        sb.append("=================================================================\n");
        sb.append("       SMART DISASTER RESPONSE SYSTEM (SDRS) AUDIT REPORT        \n");
        sb.append("=================================================================\n");
        sb.append("Generated At: ").append(TimeUtils.nowFormatted()).append("\n\n");

        sb.append("--- ALERT SUMMARY ---\n");
        sb.append(String.format("Total Alerts       : %d%n", totalAlerts));
        sb.append(String.format("Verified Alerts    : %d%n", verifiedAlerts));
        sb.append(String.format("Suspicious Alerts  : %d%n", suspiciousAlerts));
        sb.append(String.format("Rejected Alerts    : %d%n", rejectedAlerts));
        sb.append("\n");

        sb.append("--- MISSION SUMMARY ---\n");
        sb.append(String.format("Total Missions     : %d%n", totalMissions));
        sb.append(String.format("Completed Missions : %d%n", completedMissions));
        sb.append(String.format("Missions On Hold  : %d%n", onHoldMissions));
        sb.append(String.format("Cancelled Missions : %d%n", cancelledMissions));
        sb.append(String.format("Civilians Rescued  : %d%n", totalCiviliansRescued));
        sb.append(String.format("Injured Transported: %d%n", totalInjuredTransported));
        sb.append(String.format("Mission Fuel Used  : %.2f L%n", totalMissionFuel));
        sb.append(String.format("Central Fuel Used  : %.2f L%n", inventory.getTotalFuelConsumed()));
        sb.append("\n");

        sb.append("--- REMAINING INVENTORY ---\n");
        sb.append(inventory.toReportEntry()).append("\n");
        List<String> warnings = inventory.getLowStockWarnings();
        if (!warnings.isEmpty()) {
            sb.append("Low Stock Warnings :\n");
            for (String w : warnings) sb.append("  * ").append(w).append("\n");
        }
        sb.append("\n");

        sb.append("--- HOSPITALS & SHELTERS USED ---\n");
        sb.append("Hospitals Used: ");
        sb.append(hospitalService.getHospitalsUsed().isEmpty() ? "None" : String.join(", ", hospitalService.getHospitalsUsed())).append("\n");
        sb.append("Shelters Used : ");
        sb.append(shelterService.getSheltersUsed().isEmpty() ? "None" : String.join(", ", shelterService.getSheltersUsed())).append("\n\n");

        sb.append("--- BLACKLISTED REPORTERS ---\n");
        if (blacklisted.isEmpty()) {
            sb.append("None\n");
        } else {
            for (ReporterProfile r : blacklisted) {
                sb.append("  * ").append(String.format("%s | Phone: %s | Trust: %.2f | Status: %s | Reports: %d",
                        r.getReporterId(), ValidationUtils.maskPhone(r.getPhoneNumber()),
                        r.getTrustScore(), r.getReporterStatus(), r.getReportHistory().size())).append("\n");
            }
        }
        sb.append("\n--- MISSION DETAILS ---\n");
        if (missions.isEmpty()) {
            sb.append("No missions recorded.\n");
        } else {
            for (Mission m : missions) {
                sb.append("  - ").append(m.toReportEntry()).append("\n");
            }
        }
        sb.append("=================================================================\n");
        return sb.toString();
    }

    public Path exportToFile(Path reportPath,
                             VerificationEngine verificationEngine,
                             DispatchCenter dispatchCenter,
                             BaseInventory inventory,
                             HospitalRoutingService hospitalService,
                             ShelterAllocationService shelterService,
                             Map<String, ReporterProfile> reporters) throws IOException {
        Files.createDirectories(reportPath.getParent());
        String content = buildAuditReport(verificationEngine, dispatchCenter, inventory,
                hospitalService, shelterService, reporters);
        Path tmp = reportPath.resolveSibling(reportPath.getFileName() + ".tmp");
        try (BufferedWriter bw = Files.newBufferedWriter(tmp)) {
            bw.write(content);
        }
        Files.move(tmp, reportPath, StandardCopyOption.REPLACE_EXISTING);
        return reportPath;
    }
}
