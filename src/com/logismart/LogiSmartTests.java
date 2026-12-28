package com.logismart;

import com.logismart.model.Order;
import com.logismart.model.Trip;
import com.logismart.model.Vehicle;
import com.logismart.model.ZoneGraph;
import com.logismart.service.AllocationService;
import com.logismart.service.KpiCalculator;
import com.logismart.service.RouteOptimizer;
import com.logismart.service.Validator;

import java.util.ArrayList;
import java.util.List;

/**
 * Dependency-free test suite: run with {@code java com.logismart.LogiSmartTests}.
 * Each test prints PASS/FAIL; the process exits non-zero if any test fails.
 * Test evidence (this output) is part of the submission's testing evidence.
 */
public class LogiSmartTests {
    private static int passed = 0;
    private static int failed = 0;

    private static void check(String name, boolean condition, String detail) {
        if (condition) { passed++; System.out.println("PASS  " + name); }
        else { failed++; System.out.println("FAIL  " + name + " -- " + detail); }
    }

    private static void approx(String name, double actual, double expected, double tol) {
        check(name, Math.abs(actual - expected) <= tol,
                "expected " + expected + " +/- " + tol + ", got " + actual);
    }

    /** Tiny hand-checkable network: Hub - A 10, Hub - B 20, A - B 12. */
    private static ZoneGraph smallGraph() {
        ZoneGraph g = new ZoneGraph();
        g.addEdge("Hub", "A", 10); g.addEdge("A", "Hub", 10);
        g.addEdge("Hub", "B", 20); g.addEdge("B", "Hub", 20);
        g.addEdge("A", "B", 12); g.addEdge("B", "A", 12);
        return g;
    }

    private static Order order(String id, String hub, String zone, double weight,
                               String priority, String window, String type) {
        return new Order(id, hub, zone, 10, weight, priority, window, type,
                10, 12, 40, 0, "On Time");
    }

    public static void main(String[] args) {
        ZoneGraph g = smallGraph();

        // TC-01 Dijkstra: direct edge is shortest here; indirect Hub->A->B = 22 > 20.
        approx("TC-01 Dijkstra Hub->B = 20", g.shortestDistance("Hub", "B"), 20, 1e-9);
        approx("TC-01 Dijkstra Hub->A = 10", g.shortestDistance("Hub", "A"), 10, 1e-9);
        approx("TC-01 Dijkstra A->B via direct edge = 12", g.shortestDistance("A", "B"), 12, 1e-9);

        // TC-02 Nearest neighbour: from Hub, A (10) is nearer than B (20); route Hub-A-B-Hub = 10+12+20 = 42.
        List<Order> two = List.of(order("O1", "Hub", "B", 5, "Low", "Flexible", "Bike"),
                                  order("O2", "Hub", "A", 5, "Low", "Flexible", "Bike"));
        List<String> route = RouteOptimizer.nearestNeighbourOrder("Hub", two, g);
        check("TC-02 Nearest neighbour visits A before B", route.equals(List.of("A", "B")), route.toString());
        approx("TC-02 Route distance Hub-A-B-Hub = 42",
                RouteOptimizer.routeDistanceKm("Hub", route, g), 42, 1e-9);

        // TC-03 Valid allocation: two Bike orders (5 kg each) share one 18 kg Bike trip.
        var res = AllocationService.optimize(two, g);
        check("TC-03 Two compatible orders share one trip", res.trips.size() == 1, "trips=" + res.trips.size());
        check("TC-03 Both orders allocated", res.ordersAllocated == 2, "");

        // TC-04 Capacity: 5 kg + 15 kg Bike orders cannot share an 18 kg Bike (20 > 18).
        var res2 = AllocationService.optimize(List.of(
                order("O1", "Hub", "A", 5, "High", "Flexible", "Bike"),
                order("O2", "Hub", "A", 15, "High", "Flexible", "Bike")), g);
        check("TC-04 Capacity respected: overweight pair split into 2 trips",
                res2.trips.size() == 2, "trips=" + res2.trips.size());
        boolean capOk = res2.trips.stream().allMatch(t -> t.loadKg() <= 18 + 1e-9);
        check("TC-04 No trip exceeds capacity", capOk, "");

        // TC-05 Priority queue: a High order is allocated before a Low order (first trip's
        // first order must be the High one when only one trip slot is contested).
        // Verified via ordering: optimize a High and a Low order to the same zone and
        // confirm the High order is processed first by checking trip composition order.
        List<Order> prio = List.of(order("LOW1", "Hub", "A", 5, "Low", "Flexible", "Bike"),
                                   order("HIGH1", "Hub", "A", 5, "High", "Flexible", "Bike"));
        var res3 = AllocationService.optimize(prio, g);
        check("TC-05 Priority orders share trip, High processed first",
                res3.trips.size() == 1 && res3.trips.get(0).orders.get(0).orderId.equals("HIGH1"),
                res3.trips.isEmpty() ? "no trips" : res3.trips.get(0).orders.get(0).orderId);

        // TC-06 Validator: duplicate ID rejected, unknown zone rejected, overweight rejected.
        List<Vehicle> vehicles = List.of(new Vehicle("V1", "Hub", "Bike", 18, 5.5, "Available", 480));
        List<Order> bad = List.of(
                order("DUP", "Hub", "A", 5, "High", "Flexible", "Bike"),
                order("DUP", "Hub", "A", 5, "High", "Flexible", "Bike"),
                order("BADZONE", "Hub", "Nowhere", 5, "High", "Flexible", "Bike"),
                order("HEAVY", "Hub", "A", 999, "High", "Flexible", "Bike"));
        var report = Validator.validate(bad, vehicles, g);
        check("TC-06 Validator rejects duplicate, unknown zone and overweight orders",
                report.validOrders.size() == 1 && report.errors.size() == 3,
                "valid=" + report.validOrders.size() + " errors=" + report.errors.size());

        // TC-07 Unavailable vehicle: a Maintenance vehicle is never assigned.
        List<Vehicle> maintOnly = List.of(new Vehicle("V9", "Hub", "Bike", 18, 5.5, "Maintenance", 480));
        var res4 = AllocationService.optimize(List.of(order("O1", "Hub", "A", 5, "High", "Flexible", "Bike")), g);
        AllocationService.assignVehicles(res4, maintOnly);
        check("TC-07 Unavailable vehicle leaves the order unallocated",
                res4.trips.isEmpty() && res4.ordersAllocated == 0
                        && res4.unallocated.size() == 1 && res4.unallocated.get(0).contains("O1"),
                "allocated=" + res4.ordersAllocated + " unallocated=" + res4.unallocated);
        var noVehicleKpis = KpiCalculator.calculate(
                List.of(order("O1", "Hub", "A", 5, "High", "Flexible", "Bike")), 1, res4, g);
        check("TC-07 Incomplete plan has no comparable saving",
                !noVehicleKpis.comparisonComplete && noVehicleKpis.allocationRate == 0,
                "allocation=" + noVehicleKpis.allocationRate);

        // TC-08 Trip time ceiling: a single order whose trip exceeds 300 min is unallocated, not dropped silently.
        ZoneGraph far = new ZoneGraph();
        far.addEdge("Hub", "Far", 200); far.addEdge("Far", "Hub", 200);
        var res5 = AllocationService.optimize(
                List.of(new Order("FAR1", "Hub", "Far", 10, 5, "High", "Flexible", "Bike",
                        10, 12, 40, 0, "On Time")), far);
        check("TC-08 Over-ceiling single trip is reported unallocated",
                res5.trips.isEmpty() && res5.unallocated.size() == 1,
                "trips=" + res5.trips.size() + " unallocated=" + res5.unallocated.size());

        // TC-09 Window compatibility: different fixed windows do not share a trip; Flexible joins either.
        var res6 = AllocationService.optimize(List.of(
                order("W1", "Hub", "A", 5, "High", "08:00-11:00", "Bike"),
                order("W2", "Hub", "A", 5, "High", "14:00-17:00", "Bike"),
                order("W3", "Hub", "A", 5, "High", "Flexible", "Bike")), g);
        check("TC-09 Fixed windows stay separate, Flexible joins one of them",
                res6.trips.size() == 2 && res6.ordersAllocated == 3,
                "trips=" + res6.trips.size() + " allocated=" + res6.ordersAllocated);

        // TC-10 Cost formula: trip cost = route distance x vehicle rate.
        Trip t = res.trips.get(0);
        approx("TC-10 Trip cost = distance x rate", t.costInr,
                t.routeDistanceKm * Vehicle.costPerKmFor(t.vehicleType), 1e-6);

        var shiftResult = new AllocationService.OptimizationResult();
        for (double duration : new double[]{300, 200, 280, 1}) {
            Trip trip = new Trip(shiftResult.trips.size() + 1, "Hub", "Bike", "Flexible");
            trip.tripTimeMin = duration;
            shiftResult.trips.add(trip);
        }
        Vehicle shiftVehicle = new Vehicle("SHIFT", "Hub", "Bike", 18, 5.5, "Available", 480);
        AllocationService.assignVehicles(shiftResult, List.of(shiftVehicle));
        check("TC-11 Trips start a new shift before exceeding the working limit",
                shiftResult.trips.stream().map(trip -> trip.shift).toList().equals(List.of(1, 2, 2, 3)),
                "shifts=" + shiftResult.trips.stream().map(trip -> trip.shift).toList());

        var shortShift = AllocationService.optimize(
                List.of(order("SHORT", "Hub", "A", 5, "High", "Flexible", "Bike")), g);
        AllocationService.assignVehicles(shortShift,
                List.of(new Vehicle("SHORT-V", "Hub", "Bike", 18, 5.5, "Available", 40)));
        check("TC-12 Trip longer than a vehicle shift is unallocated",
                shortShift.trips.isEmpty() && shortShift.ordersAllocated == 0
                        && shortShift.unallocated.size() == 1,
                "allocated=" + shortShift.ordersAllocated + " unallocated=" + shortShift.unallocated);

        List<Order> mixed = List.of(
                order("GOOD", "Hub", "A", 5, "High", "Flexible", "Bike"),
                order("BAD", "Unknown Hub", "A", 5, "High", "Flexible", "Bike"));
        var mixedReport = Validator.validate(mixed, vehicles, g);
        var mixedResult = AllocationService.optimize(mixedReport.validOrders, g);
        AllocationService.assignVehicles(mixedResult, vehicles);
        var mixedKpis = KpiCalculator.calculate(mixedReport.validOrders, mixed.size(), mixedResult, g);
        check("TC-13 Rejected hub is excluded from baseline and allocation",
                mixedReport.errors.size() == 1 && mixedKpis.totalOrders == 2
                        && mixedKpis.ordersAllocated == 1 && mixedKpis.allocationRate == 0.5
                        && mixedKpis.baselineDistanceKm == 12 && mixedKpis.comparisonComplete,
                "errors=" + mixedReport.errors + " allocated=" + mixedKpis.ordersAllocated);

        System.out.println("\nTests: " + passed + " passed, " + failed + " failed.");
        if (failed > 0) System.exit(1);
    }
}
