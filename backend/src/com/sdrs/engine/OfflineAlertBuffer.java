package com.sdrs.engine;

import com.sdrs.alerts.OfflineSMSAlert;
import com.sdrs.enums.DisasterType;
import com.sdrs.exceptions.BlacklistedReporterException;
import com.sdrs.exceptions.DuplicateAlertException;
import com.sdrs.exceptions.InvalidSMSFormatException;
import com.sdrs.model.DisasterZone;
import com.sdrs.util.IdGenerator;
import com.sdrs.util.ValidationUtils;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

public class OfflineAlertBuffer {
    private final Queue<OfflineSMSAlert> offlineQueue = new ArrayDeque<>();
    private final Set<String> seenPackets = new HashSet<>();
    private boolean networkOnline = false;
    private int processedCount = 0;

    public OfflineSMSAlert receiveRawSMS(String rawSms, Map<String, DisasterZone> zones)
            throws InvalidSMSFormatException, DuplicateAlertException {
        if (rawSms == null || rawSms.isBlank()) {
            throw new InvalidSMSFormatException("SMS payload cannot be empty.");
        }
        String trimmed = rawSms.trim();
        String[] parts = trimmed.split("#");
        if ((parts.length != 6 && parts.length != 8) || !"SOS".equals(parts[0])) {
            throw new InvalidSMSFormatException(
                    "Invalid SMS format. Expected legacy SOS packet or "
                            + "SOS#<ZONE>#<DISASTER>#TRAPPED:<n>#INJURED:<n>#CRITICAL:<n>#DETAILS64:<text>#USER:<phone>");
        }

        String zoneId = parts[1].trim();
        if (zones == null || !zones.containsKey(zoneId)) {
            throw new InvalidSMSFormatException("Unknown zone ID in SMS: " + zoneId);
        }

        DisasterType disasterType;
        try {
            disasterType = DisasterType.valueOf(parts[2].trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new InvalidSMSFormatException("Invalid disaster type in SMS: " + parts[2]);
        }

        int trapped = parseCountField(parts[3], "TRAPPED");
        int injured = parseCountField(parts[4], "INJURED");
        int critical = 0;
        String details = "";
        int userIndex = 5;
        if (parts.length == 8) {
            critical = parseCountField(parts[5], "CRITICAL");
            if (critical > injured) {
                throw new InvalidSMSFormatException("Critical injuries cannot exceed injured count.");
            }
            if (!parts[6].startsWith("DETAILS64:")) {
                throw new InvalidSMSFormatException("Missing DETAILS64: field in SMS.");
            }
            try {
                details = ValidationUtils.sanitizeText(new String(
                        Base64.getUrlDecoder().decode(parts[6].substring("DETAILS64:".length())),
                        StandardCharsets.UTF_8));
            } catch (IllegalArgumentException e) {
                throw new InvalidSMSFormatException("Invalid encoded incident details in SMS.");
            }
            userIndex = 7;
        }

        if (!parts[userIndex].startsWith("USER:")) {
            throw new InvalidSMSFormatException("Missing USER: prefix in SMS.");
        }
        String phone = parts[userIndex].substring("USER:".length()).trim();
        if (!ValidationUtils.isValidPhone(phone)) {
            throw new InvalidSMSFormatException("Invalid phone number in SMS: " + phone);
        }

        String dedupKey = dedupKey(zoneId, disasterType, trapped, injured, critical, phone);
        if (!seenPackets.add(dedupKey)) {
            throw new DuplicateAlertException("Duplicate SMS packet detected from " + phone + " for " + zoneId);
        }

        OfflineSMSAlert alert = new OfflineSMSAlert(
                IdGenerator.nextAlertId(), zoneId, disasterType, trapped, injured,
                critical, details, phone, trimmed);
        alert.processAlert();
        offlineQueue.offer(alert);
        return alert;
    }

    private String dedupKey(String zoneId, DisasterType disasterType, int trapped,
                             int injured, int critical, String phone) {
        String legacy = zoneId + "|" + disasterType + "|" + trapped + "|" + injured + "|";
        return critical == 0 ? legacy + phone
                : zoneId + "|" + disasterType + "|" + trapped + "|" + injured + "|" + critical + "|" + phone;
    }

    private int parseCountField(String token, String expectedPrefix) throws InvalidSMSFormatException {
        String prefix = expectedPrefix + ":";
        if (!token.startsWith(prefix)) {
            throw new InvalidSMSFormatException("Expected field " + prefix + " in SMS token: " + token);
        }
        String numStr = token.substring(prefix.length()).trim();
        int value;
        try {
            value = Integer.parseInt(numStr);
        } catch (NumberFormatException e) {
            throw new InvalidSMSFormatException("Non-numeric value for " + expectedPrefix + ": " + numStr);
        }
        if (value < 0) {
            throw new InvalidSMSFormatException(expectedPrefix + " count cannot be negative: " + value);
        }
        return value;
    }

    public List<OfflineSMSAlert> processBatch(int batchSize, VerificationEngine verificationEngine) {
        List<OfflineSMSAlert> processed = new ArrayList<>();
        if (batchSize <= 0 || verificationEngine == null) {
            return processed;
        }
        int count = 0;
        while (count < batchSize && !offlineQueue.isEmpty()) {
            OfflineSMSAlert alert = offlineQueue.poll();
            try {
                verificationEngine.verifyAlert(alert);
            } catch (BlacklistedReporterException ignored) {
                
            }
            processed.add(alert);
            processedCount++;
            count++;
        }
        return processed;
    }

    public List<OfflineSMSAlert> synchronizeWhenOnline(VerificationEngine verificationEngine) {
        if (!networkOnline) {
            return List.of();
        }
        return processBatch(offlineQueue.size(), verificationEngine);
    }

    public int getPendingCount() { return offlineQueue.size(); }
    public int getProcessedCount() { return processedCount; }
    public List<OfflineSMSAlert> getPendingPackets() { return new ArrayList<>(offlineQueue); }
    public Set<String> getSeenPacketKeys() { return Set.copyOf(seenPackets); }
    public boolean isNetworkOnline() { return networkOnline; }
    public void setNetworkOnline(boolean networkOnline) { this.networkOnline = networkOnline; }

    public void restoreState(List<OfflineSMSAlert> pending, Set<String> seenKeys, boolean networkOnline, int processedCount) {
        offlineQueue.clear();
        seenPackets.clear();
        if (pending != null) {
            for (OfflineSMSAlert alert : pending) {
                offlineQueue.offer(alert);
                seenPackets.add(dedupKey(alert.getZoneId(), alert.getDisasterType(),
                        alert.getTrappedCount(), alert.getInjuredCount(),
                        alert.getCriticalCount(), alert.getSenderPhone()));
            }
        }
        if (seenKeys != null) {
            seenPackets.addAll(seenKeys);
        }
        this.networkOnline = networkOnline;
        this.processedCount = Math.max(0, processedCount);
    }
}
