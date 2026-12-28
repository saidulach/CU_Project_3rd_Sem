package com.logismart.model;

/** One vehicle from the Vehicle Master sheet. */
public class Vehicle {
    public final String vehicleId;
    public final String hub;
    public final String vehicleType;   // Bike / Van / Mini Truck
    public final double capacityKg;
    public final double costPerKmInr;
    public final String availability;  // Available / Maintenance
    public final double maxWorkingMinutes;

    /** Minutes already assigned to this vehicle (across trips, across shifts). */
    public double assignedMinutes = 0;
    public int assignedTrips = 0;
    public int assignedShift = 1;
    public double minutesInShift = 0;

    public Vehicle(String vehicleId, String hub, String vehicleType,
                   double capacityKg, double costPerKmInr,
                   String availability, double maxWorkingMinutes) {
        this.vehicleId = vehicleId;
        this.hub = hub;
        this.vehicleType = vehicleType;
        this.capacityKg = capacityKg;
        this.costPerKmInr = costPerKmInr;
        this.availability = availability;
        this.maxWorkingMinutes = maxWorkingMinutes;
    }

    public boolean isAvailable() {
        return "Available".equalsIgnoreCase(availability);
    }

    public static int typeRank(String vehicleType) {
        return switch (vehicleType) {
            case "Bike" -> 0;
            case "Van" -> 1;
            case "Mini Truck" -> 2;
            default -> 99;
        };
    }

    public static double capacityFor(String vehicleType) {
        return switch (vehicleType) {
            case "Bike" -> 18;
            case "Van" -> 180;
            case "Mini Truck" -> 500;
            default -> 0;
        };
    }

    public static double costPerKmFor(String vehicleType) {
        return switch (vehicleType) {
            case "Bike" -> 5.5;
            case "Van" -> 11.0;
            case "Mini Truck" -> 18.5;
            default -> 0;
        };
    }
}
