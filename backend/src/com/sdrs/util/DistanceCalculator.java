package com.sdrs.util;

public final class DistanceCalculator {
    private DistanceCalculator() {}

    public static double calculateEstimatedMinutes(double distanceKm, double speedKmh) {
        if (speedKmh <= 0) {
            return Double.MAX_VALUE;
        }
        return (distanceKm / speedKmh) * 60.0;
    }

    public static double calculateRouteDistance(double zoneDistanceFromBase, double facilityDistanceFromBase) {
        
        return Math.max(1.0, Math.abs(zoneDistanceFromBase - facilityDistanceFromBase) + 0.35 * Math.min(zoneDistanceFromBase, facilityDistanceFromBase));
    }
}
