package com.logismart.service;

import com.logismart.model.Order;
import com.logismart.model.Trip;
import com.logismart.model.Vehicle;
import com.logismart.model.ZoneGraph;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Route construction for one trip.
 * <p>
 * Zones are visited in nearest-neighbour order: repeatedly go to the closest
 * unvisited zone (distance = Dijkstra shortest path on the zone graph), then
 * return to the hub. This is a heuristic, not an exact TSP solver -- it is
 * O(z^2) for z zones, which is trivial for at most 8 zones, and it is easy to
 * verify by hand on a small trip (see tests).
 */
public class RouteOptimizer {

    /** Assumed average speed 30 km/h, i.e. 2 minutes per km. Fitted to the data:
     *  regressing Existing_Estimated_Time on Existing_Planned_Distance and
     *  Service_Time gives ~1.91 min/km, so 2.0 min/km is a rounded, documented
     *  assumption, not a measured constant. */
    public static final double MINUTES_PER_KM = 2.0;

    /** Nearest-neighbour visit order for the trip's distinct zones. */
    public static List<String> nearestNeighbourOrder(String hub, List<Order> orders, ZoneGraph graph) {
        Set<String> unvisited = new HashSet<>();
        for (Order o : orders) unvisited.add(o.destinationZone);
        List<String> route = new ArrayList<>();
        String current = hub;
        while (!unvisited.isEmpty()) {
            String next = null;
            double best = Double.MAX_VALUE;
            for (String zone : unvisited) {
                double d = graph.shortestDistance(current, zone);
                if (d < best - 1e-9) { best = d; next = zone; }
            }
            route.add(next);
            unvisited.remove(next);
            current = next;
        }
        return route;
    }

    /** Hub -> zones in order -> hub, using shortest-path legs. */
    public static double routeDistanceKm(String hub, List<String> route, ZoneGraph graph) {
        double total = 0;
        String current = hub;
        for (String zone : route) {
            total += graph.shortestDistance(current, zone);
            current = zone;
        }
        total += graph.shortestDistance(current, hub);   // return leg
        return total;
    }

    /** Recompute a trip's route, distance, time and cost after its orders change. */
    public static void refreshTrip(Trip trip, ZoneGraph graph) {
        trip.route = nearestNeighbourOrder(trip.hub, trip.orders, graph);
        trip.routeDistanceKm = routeDistanceKm(trip.hub, trip.route, graph);
        trip.tripTimeMin = trip.routeDistanceKm * MINUTES_PER_KM + trip.serviceTimeMin();
        trip.costInr = trip.routeDistanceKm * Vehicle.costPerKmFor(trip.vehicleType);
    }
}
