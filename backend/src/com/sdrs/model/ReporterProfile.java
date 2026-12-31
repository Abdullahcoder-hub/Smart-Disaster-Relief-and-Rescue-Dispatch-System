package com.sdrs.model;

import com.sdrs.enums.ReporterStatus;
import com.sdrs.interfaces.Reportable;
import com.sdrs.util.ValidationUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ReporterProfile implements Reportable {
    public static final double BLACKLIST_THRESHOLD = 0.25;

    private final String reporterId;
    private final String phoneNumber;
    private double trustScore;
    private ReporterStatus reporterStatus;
    private final List<String> reportHistory = new ArrayList<>();
    private final Set<String> votedEvents = new HashSet<>();

    public ReporterProfile(String reporterId, String phoneNumber, double trustScore, ReporterStatus reporterStatus) {
        this.reporterId = reporterId;
        this.phoneNumber = phoneNumber;
        this.trustScore = ValidationUtils.clamp(trustScore, 0.0, 1.0);
        this.reporterStatus = reporterStatus == null ? ReporterStatus.ACTIVE : reporterStatus;
        evaluateStatus();
    }

    public boolean isBlacklisted() {
        return reporterStatus == ReporterStatus.BLACKLISTED;
    }

    public boolean hasVotedForZone(String zoneId) {
        return votedEvents.contains(zoneId);
    }

    public boolean registerVoteForZone(String zoneId) {
        if (zoneId == null || zoneId.isBlank()) return false;
        return votedEvents.add(zoneId);
    }

    public void addReportEntry(String entry) {
        if (entry != null && !entry.isBlank()) {
            reportHistory.add(entry);
        }
    }

    public void adjustTrustScore(double delta) {
        this.trustScore = ValidationUtils.clamp(this.trustScore + delta, 0.0, 1.0);
        evaluateStatus();
    }

    private void evaluateStatus() {
        if (this.trustScore < BLACKLIST_THRESHOLD) {
            this.reporterStatus = ReporterStatus.BLACKLISTED;
        } else if (this.trustScore < 0.45) {
            this.reporterStatus = ReporterStatus.PROBATION;
        } else {
            this.reporterStatus = ReporterStatus.ACTIVE;
        }
    }

    public String getReporterId() { return reporterId; }
    public String getPhoneNumber() { return phoneNumber; }
    public double getTrustScore() { return trustScore; }
    public ReporterStatus getReporterStatus() { return reporterStatus; }
    public List<String> getReportHistory() { return List.copyOf(reportHistory); }
    public Set<String> getVotedEvents() { return Set.copyOf(votedEvents); }

    @Override
    public String toReportEntry() {
        return String.format("%s | Phone: %s | Trust: %.2f | Status: %s | Reports: %d",
                reporterId, phoneNumber, trustScore, reporterStatus, reportHistory.size());
    }
}
