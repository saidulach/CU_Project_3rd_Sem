package com.logismart.service;

import com.logismart.model.Order;
import com.logismart.model.Vehicle;
import com.logismart.model.ZoneGraph;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Data-quality checks run BEFORE any optimization. An order that fails a hard
 * check is excluded from optimization and listed with a reason -- never silently
 * dropped. Warnings (e.g. a maintenance vehicle) do not stop the run.
 */
public class Validator {

    public static class ValidationReport {
        public final List<String> errors = new ArrayList<>();
        public final List<String> warnings = new ArrayList<>();
        public final List<Order> validOrders = new ArrayList<>();
        public final List<String> rejected = new ArrayList<>(); // "ORDER_ID: reason"
    }

    public static ValidationReport validate(List<Order> orders, List<Vehicle> vehicles, ZoneGraph graph) {
        ValidationReport report = new ValidationReport();
        Set<String> seenIds = new HashSet<>();
        Set<String> hubs = new HashSet<>();
        for (Vehicle v : vehicles) hubs.add(v.hub);

        for (Order o : orders) {
            String problem = null;
            if (o.orderId.isEmpty()) problem = "Missing Order_ID";
            else if (!seenIds.add(o.orderId)) problem = "Duplicate Order_ID";
            else if (!graph.hasNode(o.originHub)) problem = "Unknown origin hub: " + o.originHub;
            else if (!graph.hasNode(o.destinationZone)) problem = "Unknown destination zone: " + o.destinationZone;
            else if (o.weightKg <= 0) problem = "Package weight must be positive, got " + o.weightKg;
            else if (o.distanceKm <= 0) problem = "Distance must be positive, got " + o.distanceKm;
            else if (o.existingPlannedDistanceKm <= 0) problem = "Existing planned distance must be positive";
            else if (o.serviceTimeMin < 0) problem = "Negative service time";
            else if (!Set.of("High", "Medium", "Low").contains(o.priority)) problem = "Unknown priority: " + o.priority;
            else if (!Set.of("Bike", "Van", "Mini Truck").contains(o.requiredVehicleType))
                problem = "Unknown vehicle type: " + o.requiredVehicleType;
            else if (o.weightKg > Vehicle.capacityFor(o.requiredVehicleType))
                problem = "Weight " + o.weightKg + " kg exceeds " + o.requiredVehicleType
                        + " capacity " + Vehicle.capacityFor(o.requiredVehicleType) + " kg";
            else if (o.weightKg > 500) problem = "Weight exceeds largest vehicle capacity (500 kg)";

            if (problem != null) {
                report.errors.add(o.orderId + ": " + problem);
                report.rejected.add(o.orderId + ": " + problem);
            } else {
                report.validOrders.add(o);
            }
        }

        for (Vehicle v : vehicles) {
            if (!v.isAvailable()) {
                report.warnings.add(v.vehicleId + " (" + v.hub + " " + v.vehicleType
                        + ") is in Maintenance and is excluded from assignment.");
            }
            if (Math.abs(v.capacityKg - Vehicle.capacityFor(v.vehicleType)) > 0.001) {
                report.warnings.add(v.vehicleId + ": capacity " + v.capacityKg
                        + " kg does not match standard " + v.vehicleType
                        + " capacity " + Vehicle.capacityFor(v.vehicleType) + " kg.");
            }
        }
        if (!hubs.contains("North Hub") || !hubs.contains("South Hub")
                || !hubs.contains("East Hub") || !hubs.contains("West Hub")) {
            report.warnings.add("Vehicle Master does not cover all four hubs.");
        }
        return report;
    }
}
