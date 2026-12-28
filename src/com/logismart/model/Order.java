package com.logismart.model;

/** One delivery order, exactly as supplied in the dataset. */
public class Order {
    public final String orderId;
    public final String originHub;
    public final String destinationZone;
    public final double distanceKm;            // per-order road-adjusted hub -> zone distance
    public final double weightKg;
    public final String priority;              // High / Medium / Low
    public final String deliveryWindow;        // 08:00-11:00, 11:00-14:00, 14:00-17:00, Flexible
    public final String requiredVehicleType;   // Bike / Van / Mini Truck
    public final double serviceTimeMin;
    public final double existingPlannedDistanceKm;
    public final double existingEstimatedTimeMin;
    public final double delayMin;
    public final String deliveryStatus;        // On Time / At Risk / Delayed

    public Order(String orderId, String originHub, String destinationZone,
                 double distanceKm, double weightKg, String priority,
                 String deliveryWindow, String requiredVehicleType,
                 double serviceTimeMin, double existingPlannedDistanceKm,
                 double existingEstimatedTimeMin, double delayMin, String deliveryStatus) {
        this.orderId = orderId;
        this.originHub = originHub;
        this.destinationZone = destinationZone;
        this.distanceKm = distanceKm;
        this.weightKg = weightKg;
        this.priority = priority;
        this.deliveryWindow = deliveryWindow;
        this.requiredVehicleType = requiredVehicleType;
        this.serviceTimeMin = serviceTimeMin;
        this.existingPlannedDistanceKm = existingPlannedDistanceKm;
        this.existingEstimatedTimeMin = existingEstimatedTimeMin;
        this.delayMin = delayMin;
        this.deliveryStatus = deliveryStatus;
    }

    /** Priority rank for the priority queue: High first. */
    public int priorityRank() {
        return switch (priority) {
            case "High" -> 0;
            case "Medium" -> 1;
            case "Low" -> 2;
            default -> 3;
        };
    }

    /** Delivery-window rank: earliest window first; Flexible last (it can join any trip). */
    public int windowRank() {
        return switch (deliveryWindow) {
            case "08:00-11:00" -> 0;
            case "11:00-14:00" -> 1;
            case "14:00-17:00" -> 2;
            case "Flexible" -> 3;
            default -> 4;
        };
    }
}
