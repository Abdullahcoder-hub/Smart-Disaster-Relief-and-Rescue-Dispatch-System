package com.sdrs.util;

import java.util.concurrent.atomic.AtomicInteger;

public final class IdGenerator {
    private static final AtomicInteger ALERT_SEQ = new AtomicInteger(100);
    private static final AtomicInteger MISSION_SEQ = new AtomicInteger(100);
    private static final AtomicInteger REPORTER_SEQ = new AtomicInteger(100);
    private static final AtomicInteger ZONE_SEQ = new AtomicInteger(10);

    private IdGenerator() {}

    public static String nextAlertId() {
        return "ALT-" + ALERT_SEQ.incrementAndGet();
    }

    public static String nextMissionId() {
        return "MSN-" + MISSION_SEQ.incrementAndGet();
    }

    public static String nextReporterId() {
        return "REP-" + REPORTER_SEQ.incrementAndGet();
    }

    public static String nextZoneId() {
        return "ZONE_" + ZONE_SEQ.incrementAndGet();
    }

    public static void syncAlertSeq(int value) {
        ALERT_SEQ.updateAndGet(cur -> Math.max(cur, value));
    }

    public static void syncMissionSeq(int value) {
        MISSION_SEQ.updateAndGet(cur -> Math.max(cur, value));
    }

    public static void syncReporterSeq(int value) {
        REPORTER_SEQ.updateAndGet(cur -> Math.max(cur, value));
    }
}
