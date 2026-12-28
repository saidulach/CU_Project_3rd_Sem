package com.logismart.service;

import com.logismart.model.Order;
import com.logismart.model.Trip;
import com.logismart.model.Vehicle;

import java.util.List;

/**
 * Baseline figures use validated orders; optimized figures use assigned trips.
 * The supplied baseline and optimized distances come from different sources.
 * <p>
 * NOTE on delay/on-time: the optimized plan does not invent a new Delay_Min.
 * No departure times or traffic data are supplied, so no optimized on-time
 * rate is claimed. The baseline on-time rate is reported as an observation,
 * and the mechanism (priority-first sequencing, fewer trips) is discussed
 * qualitatively in the workbook instead.
 */
public class KpiCalculator {

    public static class Kpis {
        public int totalOrders;
        public double baselineDistanceKm;
        public double baselineCostInr;      // planned distance x required-type rate
        public double baselineAvgDelayMin;
        public double baselineOnTimeRate;   // fraction with Delivery_Status = On Time
        public int trips;
        public int ordersAllocated;
        public double allocationRate;
        public double optimizedDistanceKm;
        public double optimizedCostInr;
        public double optimizedTripTimeMin;
        public double meanUtilisation;
        public double distanceSavingPct;
        public double costSavingPct;
        public boolean comparisonComplete;
        public double singleDropMatrixDistanceKm; // hub->zone->hub per order, for context
        public double singleDropMatrixCostInr;
    }

    public static Kpis calculate(List<Order> orders, int totalOrders, AllocationService.OptimizationResult result,
                                 com.logismart.model.ZoneGraph graph) {
        Kpis k = new Kpis();
        k.totalOrders = totalOrders;
        double delaySum = 0;
        int onTime = 0;
        for (Order o : orders) {
            k.baselineDistanceKm += o.existingPlannedDistanceKm;
            k.baselineCostInr += o.existingPlannedDistanceKm * Vehicle.costPerKmFor(o.requiredVehicleType);
            delaySum += o.delayMin;
            if ("On Time".equals(o.deliveryStatus)) onTime++;
            k.singleDropMatrixDistanceKm += 2 * graph.shortestDistance(o.originHub, o.destinationZone);
            k.singleDropMatrixCostInr += 2 * graph.shortestDistance(o.originHub, o.destinationZone)
                    * Vehicle.costPerKmFor(o.requiredVehicleType);
        }
        k.baselineAvgDelayMin = orders.isEmpty() ? 0 : delaySum / orders.size();
        k.baselineOnTimeRate = orders.isEmpty() ? 0 : (double) onTime / orders.size();

        k.trips = result.trips.size();
        k.ordersAllocated = result.ordersAllocated;
        k.allocationRate = k.totalOrders == 0 ? 0 : (double) k.ordersAllocated / k.totalOrders;
        double utilSum = 0;
        for (Trip t : result.trips) {
            k.optimizedDistanceKm += t.routeDistanceKm;
            k.optimizedCostInr += t.costInr;
            k.optimizedTripTimeMin += t.tripTimeMin;
            utilSum += t.utilisation();
        }
        k.meanUtilisation = k.trips == 0 ? 0 : utilSum / k.trips;
        k.comparisonComplete = !orders.isEmpty() && k.ordersAllocated == orders.size();
        k.distanceSavingPct = k.baselineDistanceKm == 0 ? 0
                : (k.baselineDistanceKm - k.optimizedDistanceKm) / k.baselineDistanceKm * 100;
        k.costSavingPct = k.baselineCostInr == 0 ? 0
                : (k.baselineCostInr - k.optimizedCostInr) / k.baselineCostInr * 100;
        return k;
    }
}
