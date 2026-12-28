package com.logismart.service;

import com.logismart.model.Order;
import com.logismart.model.Trip;
import com.logismart.model.Vehicle;
import com.logismart.model.ZoneGraph;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

/**
 * Greedy allocation + trip building.
 * <p>
 * Orders are taken from a priority queue (High first, then earliest delivery
 * window, then Order_ID) so high-priority work is never crowded out by low
 * priority work. Each order is inserted into the existing open trip, at the
 * same hub and of the same vehicle type, that adds the least extra route
 * distance -- best-fit insertion -- provided that:
 * <ul>
 *   <li>the trip's remaining capacity fits the order's weight,</li>
 *   <li>the delivery windows are compatible (a Flexible order, or a Flexible
 *       trip, joins any window; otherwise windows must match), and</li>
 *   <li>the recomputed trip time stays within MAX_TRIP_MINUTES.</li>
 * </ul>
 * If no open trip fits, a new trip is opened. An order that cannot be placed
 * at all is recorded in {@link OptimizationResult#unallocated} with a reason.
 * <p>
 * Vehicle type is matched exactly to the order's required type. Upgrading a
 * small order to a larger vehicle would save a little distance in some cases
 * but costs more per km and consumes capacity needed by heavier orders, so
 * exact matching is the documented, auditable choice (see workbook Activity 9,
 * trade-off discussion).
 */
public class AllocationService {

    /** Per-trip duration ceiling (minutes). Sensitivity: raising it to 480
     *  changes total optimized distance by only ~0.2% on this dataset. */
    public static final double MAX_TRIP_MINUTES = 300;

    public static class OptimizationResult {
        public final List<Trip> trips = new ArrayList<>();
        public final List<String> unallocated = new ArrayList<>(); // "ORDER_ID: reason"
        public int ordersAllocated = 0;
    }

    public static OptimizationResult optimize(List<Order> validOrders, ZoneGraph graph) {
        OptimizationResult result = new OptimizationResult();
        PriorityQueue<Order> queue = new PriorityQueue<>(
                Comparator.comparingInt(Order::priorityRank)
                        .thenComparingInt(Order::windowRank)
                        .thenComparing(o -> o.orderId));
        queue.addAll(validOrders);

        int nextTripId = 1;
        while (!queue.isEmpty()) {
            Order order = queue.poll();
            Trip best = null;
            double bestExtra = Double.MAX_VALUE;

            for (Trip trip : result.trips) {
                if (!trip.hub.equals(order.originHub)) continue;
                if (!trip.vehicleType.equals(order.requiredVehicleType)) continue;
                if (!windowsCompatible(trip.window, order.deliveryWindow)) continue;
                if (trip.loadKg() + order.weightKg > Vehicle.capacityFor(trip.vehicleType) + 1e-9) continue;

                // Trial trip: orders + candidate, route recomputed from scratch.
                Trip trial = new Trip(0, trip.hub, trip.vehicleType, trip.window);
                trial.orders.addAll(trip.orders);
                trial.orders.add(order);
                RouteOptimizer.refreshTrip(trial, graph);
                if (trial.tripTimeMin > MAX_TRIP_MINUTES + 1e-9) continue;

                double extra = trial.routeDistanceKm - trip.routeDistanceKm;
                if (extra < bestExtra - 1e-9) {   // strict: earliest-created trip wins ties
                    best = trip;
                    bestExtra = extra;
                }
            }

            if (best != null) {
                best.orders.add(order);
                if ("Flexible".equals(best.window) && !"Flexible".equals(order.deliveryWindow)) {
                    best.window = order.deliveryWindow;
                }
                RouteOptimizer.refreshTrip(best, graph);
                result.ordersAllocated++;
            } else {
                Trip trip = new Trip(nextTripId++, order.originHub,
                        order.requiredVehicleType, order.deliveryWindow);
                trip.orders.add(order);
                RouteOptimizer.refreshTrip(trip, graph);
                if (trip.tripTimeMin > MAX_TRIP_MINUTES + 1e-9) {
                    result.unallocated.add(order.orderId
                            + ": single-order trip time " + String.format("%.1f", trip.tripTimeMin)
                            + " min exceeds the " + (int) MAX_TRIP_MINUTES + " min trip ceiling");
                } else {
                    result.trips.add(trip);
                    result.ordersAllocated++;
                }
            }
        }
        return result;
    }

    static boolean windowsCompatible(String tripWindow, String orderWindow) {
        return "Flexible".equals(tripWindow) || "Flexible".equals(orderWindow)
                || tripWindow.equals(orderWindow);
    }

    /** Assign trips to matching available vehicles without splitting trips across shifts. */
    public static void assignVehicles(OptimizationResult result, List<Vehicle> vehicles) {
        List<Vehicle> available = new ArrayList<>();
        for (Vehicle v : vehicles) if (v.isAvailable()) available.add(v);

        var trips = result.trips.iterator();
        while (trips.hasNext()) {
            Trip trip = trips.next();
            Vehicle best = null;
            for (Vehicle v : available) {
                if (!v.hub.equals(trip.hub)) continue;
                if (!v.vehicleType.equals(trip.vehicleType)) continue;
                if (v.maxWorkingMinutes <= 0 || trip.tripTimeMin > v.maxWorkingMinutes + 1e-9) continue;
                if (best == null || v.assignedMinutes < best.assignedMinutes - 1e-9) best = v;
            }
            if (best != null) {
                if (best.minutesInShift + trip.tripTimeMin > best.maxWorkingMinutes + 1e-9) {
                    best.assignedShift++;
                    best.minutesInShift = 0;
                }
                trip.assignedVehicleId = best.vehicleId;
                trip.shift = best.assignedShift;
                best.minutesInShift += trip.tripTimeMin;
                best.assignedMinutes += trip.tripTimeMin;
                best.assignedTrips++;
            } else {
                for (Order order : trip.orders) {
                    result.unallocated.add(order.orderId
                            + ": no available matching vehicle can complete the trip within its working limit");
                }
                result.ordersAllocated -= trip.orders.size();
                trips.remove();
            }
        }
    }
}
