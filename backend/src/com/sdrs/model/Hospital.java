package com.sdrs.model;

import com.sdrs.enums.BedType;
import com.sdrs.exceptions.HospitalCapacityExceededException;
import com.sdrs.interfaces.Reportable;

public class Hospital implements Reportable {
    private final String hospitalId;
    private final String name;
    private final String location;
    private final double distanceFromBase;
    private final int generalBedsTotal;
    private int generalBedsAvailable;
    private final int traumaBedsTotal;
    private int traumaBedsAvailable;
    private final int icuBedsTotal;
    private int icuBedsAvailable;
    private int totalPatientsAdmitted;

    public Hospital(String hospitalId, String name, String location, double distanceFromBase,
                    int generalBedsTotal, int generalBedsAvailable,
                    int traumaBedsTotal, int traumaBedsAvailable,
                    int icuBedsTotal, int icuBedsAvailable) {
        this.hospitalId = hospitalId;
        this.name = name;
        this.location = location;
        this.distanceFromBase = Math.max(0.5, distanceFromBase);
        this.generalBedsTotal = Math.max(0, generalBedsTotal);
        this.generalBedsAvailable = Math.max(0, Math.min(generalBedsAvailable, this.generalBedsTotal));
        this.traumaBedsTotal = Math.max(0, traumaBedsTotal);
        this.traumaBedsAvailable = Math.max(0, Math.min(traumaBedsAvailable, this.traumaBedsTotal));
        this.icuBedsTotal = Math.max(0, icuBedsTotal);
        this.icuBedsAvailable = Math.max(0, Math.min(icuBedsAvailable, this.icuBedsTotal));
        this.totalPatientsAdmitted = (this.generalBedsTotal - this.generalBedsAvailable)
                + (this.traumaBedsTotal - this.traumaBedsAvailable)
                + (this.icuBedsTotal - this.icuBedsAvailable);
    }

    public boolean hasAvailableBeds(BedType bedType, int count) {
        return getAvailableBeds(bedType) >= count;
    }

    public int getAvailableBeds(BedType bedType) {
        return switch (bedType) {
            case GENERAL -> generalBedsAvailable;
            case TRAUMA -> traumaBedsAvailable;
            case ICU -> icuBedsAvailable;
        };
    }

    public void allocateBeds(BedType bedType, int count) throws HospitalCapacityExceededException {
        if (count <= 0) {
            throw new IllegalArgumentException("Bed allocation count must be positive.");
        }
        int available = getAvailableBeds(bedType);
        if (available < count) {
            throw new HospitalCapacityExceededException(
                    "Hospital " + hospitalId + " (" + name + ") lacks " + count + " " + bedType + " beds (available: " + available + ")");
        }
        switch (bedType) {
            case GENERAL -> generalBedsAvailable -= count;
            case TRAUMA -> traumaBedsAvailable -= count;
            case ICU -> icuBedsAvailable -= count;
        }
        totalPatientsAdmitted += count;
    }

    public void releaseBeds(BedType bedType, int count) {
        if (count <= 0) return;
        switch (bedType) {
            case GENERAL -> generalBedsAvailable = Math.min(generalBedsTotal, generalBedsAvailable + count);
            case TRAUMA -> traumaBedsAvailable = Math.min(traumaBedsTotal, traumaBedsAvailable + count);
            case ICU -> icuBedsAvailable = Math.min(icuBedsTotal, icuBedsAvailable + count);
        }
    }

    public void rollbackBeds(BedType bedType, int count) {
        if (count <= 0) return;
        int currentAvail = getAvailableBeds(bedType);
        releaseBeds(bedType, count);
        int restored = getAvailableBeds(bedType) - currentAvail;
        totalPatientsAdmitted = Math.max(0, totalPatientsAdmitted - restored);
    }

    public int getTotalCapacity() {
        return generalBedsTotal + traumaBedsTotal + icuBedsTotal;
    }

    public int getTotalAvailableCapacity() {
        return generalBedsAvailable + traumaBedsAvailable + icuBedsAvailable;
    }

    public String getHospitalId() { return hospitalId; }
    public String getName() { return name; }
    public String getLocation() { return location; }
    public double getDistanceFromBase() { return distanceFromBase; }
    public int getGeneralBedsTotal() { return generalBedsTotal; }
    public int getGeneralBedsAvailable() { return generalBedsAvailable; }
    public int getTraumaBedsTotal() { return traumaBedsTotal; }
    public int getTraumaBedsAvailable() { return traumaBedsAvailable; }
    public int getIcuBedsTotal() { return icuBedsTotal; }
    public int getIcuBedsAvailable() { return icuBedsAvailable; }
    public int getTotalPatientsAdmitted() { return totalPatientsAdmitted; }

    @Override
    public String toReportEntry() {
        return String.format("%s (%s) | Loc: %s | Gen: %d/%d | Trauma: %d/%d | ICU: %d/%d | Admitted: %d",
                hospitalId, name, location,
                generalBedsAvailable, generalBedsTotal,
                traumaBedsAvailable, traumaBedsTotal,
                icuBedsAvailable, icuBedsTotal,
                totalPatientsAdmitted);
    }
}
