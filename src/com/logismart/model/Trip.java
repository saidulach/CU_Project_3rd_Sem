package com.logismart.model;

import java.util.ArrayList;
import java.util.List;

/**
 * One vehicle trip: a set of orders leaving one hub, visiting their zones in
 * nearest-neighbour order, and returning to the hub. A trip is NOT one order;
 * sharing the hub -> zone travel across several orders is where the saving comes from.
 */
public class Trip {
    public final int tripId;
    public final String hub;
    public final String vehicleType;
    public String window;               // window of the first non-Flexible order, else Flexible
    public final List<Order> orders = new ArrayList<>();
    public List<String> route = new ArrayList<>();  // zone visit order, hub excluded
    public double routeDistanceKm = 0;
    public double tripTimeMin = 0;
    public double costInr = 0;
    public String assignedVehicleId = null;
    public int shift = 1;

    public Trip(int tripId, String hub, String vehicleType, String window) {
        this.tripId = tripId;
        this.hub = hub;
        this.vehicleType = vehicleType;
        this.window = window;
    }

    public double loadKg() {
        double sum = 0;
        for (Order o : orders) sum += o.weightKg;
        return sum;
    }

    public double utilisation() {
        double cap = Vehicle.capacityFor(vehicleType);
        return cap <= 0 ? 0 : loadKg() / cap;
    }

    public double serviceTimeMin() {
        double sum = 0;
        for (Order o : orders) sum += o.serviceTimeMin;
        return sum;
    }
}
