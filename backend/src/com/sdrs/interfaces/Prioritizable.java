package com.sdrs.interfaces;

public interface Prioritizable extends Comparable<Prioritizable> {
    double calculateSeverityScore();

    @Override
    default int compareTo(Prioritizable other) {
        return Double.compare(other.calculateSeverityScore(), this.calculateSeverityScore());
    }
}
