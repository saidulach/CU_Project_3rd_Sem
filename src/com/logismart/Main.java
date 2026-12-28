package com.logismart;

import com.logismart.model.Order;
import com.logismart.model.Trip;
import com.logismart.model.Vehicle;
import com.logismart.model.ZoneGraph;
import com.logismart.service.AllocationService;
import com.logismart.service.DataLoader;
import com.logismart.service.KpiCalculator;
import com.logismart.service.Validator;
import com.logismart.web.WebServer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Entry point.
 * <ul>
 *   <li>{@code java com.logismart.Main} -- run optimization, print KPIs, start the web UI on port 8080.</li>
 *   <li>{@code java com.logismart.Main --cli} -- run optimization, print KPIs and write
 *       outputs/optimized_trips.csv and outputs/order_allocation.csv, then exit.</li>
 *   <li>{@code java com.logismart.Main --test} -- run the built-in test suite (also available
 *       as {@code java com.logismart.LogiSmartTests}).</li>
 * </ul>
 * Data files are read from ./data (orders.csv, vehicles.csv, distance_matrix.csv).
 * No third-party dependencies; Java 17+ and the JDK's built-in HTTP server only.
 */
public class Main {

    public static class RunResult {
        public List<Order> orders;
        public List<Vehicle> vehicles;
        public ZoneGraph graph;
        public Validator.ValidationReport validation;
        public AllocationService.OptimizationResult optimization;
        public KpiCalculator.Kpis kpis;
    }

    public static RunResult run() throws Exception {
        Path dataDir = Path.of("data");
        List<Order> orders = DataLoader.loadOrders(dataDir.resolve("orders.csv"));
        List<Vehicle> vehicles = DataLoader.loadVehicles(dataDir.resolve("vehicles.csv"));
        ZoneGraph graph = DataLoader.loadGraph(dataDir.resolve("distance_matrix.csv"));

        RunResult r = new RunResult();
        r.orders = orders;
        r.vehicles = vehicles;
        r.graph = graph;
        r.validation = Validator.validate(orders, vehicles, graph);
        r.optimization = AllocationService.optimize(r.validation.validOrders, graph);
        AllocationService.assignVehicles(r.optimization, vehicles);
        r.kpis = KpiCalculator.calculate(r.validation.validOrders, orders.size(), r.optimization, graph);
        return r;
    }

    public static void printKpis(KpiCalculator.Kpis k) {
        System.out.println("=== LogiSmart India: Smart Delivery Route and Resource Optimization ===");
        System.out.printf("Orders: %d | Valid: see validation report%n", k.totalOrders);
        System.out.printf("Baseline distance: %.2f km%n", k.baselineDistanceKm);
        System.out.printf("Baseline cost (planned distance x required-type rate): Rs %.2f%n", k.baselineCostInr);
        System.out.printf("Baseline average delay: %.2f min | Baseline on-time rate: %.1f%%%n",
                k.baselineAvgDelayMin, k.baselineOnTimeRate * 100);
        System.out.printf("Optimized trips: %d | Orders allocated: %d (%.1f%%)%n",
                k.trips, k.ordersAllocated, k.allocationRate * 100);
        if (k.comparisonComplete) {
            System.out.printf("Optimized distance: %.2f km (saving %.2f%%)%n",
                    k.optimizedDistanceKm, k.distanceSavingPct);
            System.out.printf("Optimized cost: Rs %.2f (saving %.2f%%)%n",
                    k.optimizedCostInr, k.costSavingPct);
        } else {
            System.out.printf("Assigned-trip distance: %.2f km | cost: Rs %.2f%n",
                    k.optimizedDistanceKm, k.optimizedCostInr);
            System.out.println("Savings unavailable: not all valid orders have an assigned vehicle.");
        }
        System.out.printf("Optimized total trip time: %.0f min | Mean trip utilisation: %.1f%%%n",
                k.optimizedTripTimeMin, k.meanUtilisation * 100);
        System.out.printf("Context - single-drop matrix baseline (hub->zone->hub per order): %.2f km, Rs %.2f%n",
                k.singleDropMatrixDistanceKm, k.singleDropMatrixCostInr);
    }

    private static void writeOutputs(RunResult r) throws IOException {
        Path out = Path.of("outputs");
        Files.createDirectories(out);
        StringBuilder tripsCsv = new StringBuilder(
                "Trip_ID,Hub,Vehicle_Type,Assigned_Vehicle,Shift,Window,Orders,Load_Kg,Capacity_Kg,Utilisation_Pct,Route,Distance_Km,Trip_Time_Min,Cost_INR\n");
        for (Trip t : r.optimization.trips) {
            tripsCsv.append(t.tripId).append(",").append(t.hub).append(",").append(t.vehicleType)
                    .append(",").append(t.assignedVehicleId).append(",").append(t.shift)
                    .append(",").append(t.window).append(",").append(t.orders.size())
                    .append(",").append(String.format("%.2f", t.loadKg()))
                    .append(",").append(String.format("%.0f", Vehicle.capacityFor(t.vehicleType)))
                    .append(",").append(String.format("%.1f", t.utilisation() * 100))
                    .append(",\"").append(String.join(" -> ", t.route)).append("\"")
                    .append(",").append(String.format("%.2f", t.routeDistanceKm))
                    .append(",").append(String.format("%.1f", t.tripTimeMin))
                    .append(",").append(String.format("%.2f", t.costInr)).append("\n");
        }
        Files.writeString(out.resolve("optimized_trips.csv"), tripsCsv.toString());

        StringBuilder allocCsv = new StringBuilder("Order_ID,Trip_ID,Vehicle,Hub,Destination_Zone,Weight_Kg,Priority\n");
        for (Trip t : r.optimization.trips) {
            for (Order o : t.orders) {
                allocCsv.append(o.orderId).append(",").append(t.tripId).append(",")
                        .append(t.assignedVehicleId).append(",").append(t.hub).append(",")
                        .append(o.destinationZone).append(",").append(o.weightKg).append(",")
                        .append(o.priority).append("\n");
            }
        }
        Files.writeString(out.resolve("order_allocation.csv"), allocCsv.toString());
        System.out.println("Wrote outputs/optimized_trips.csv and outputs/order_allocation.csv");
    }

    public static void main(String[] args) throws Exception {
        boolean cli = false;
        for (String a : args) {
            if ("--test".equals(a)) { LogiSmartTests.main(new String[0]); return; }
            if ("--cli".equals(a)) cli = true;
        }
        RunResult r = run();
        System.out.println("Validation: " + r.validation.validOrders.size() + " valid orders, "
                + r.validation.errors.size() + " errors, "
                + r.validation.warnings.size() + " warnings.");
        for (String e : r.validation.errors) System.out.println("  error: " + e);
        for (String w : r.validation.warnings) System.out.println("  warning: " + w);
        for (String u : r.optimization.unallocated) System.out.println("  unallocated: " + u);
        printKpis(r.kpis);
        if (cli) {
            writeOutputs(r);
            return;
        }
        writeOutputs(r);
        WebServer.start(r, 8080);
        System.out.println("Web UI: http://localhost:8080  (press Ctrl+C to stop)");
        Thread.currentThread().join();
    }
}
