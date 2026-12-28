package com.logismart.web;

import com.logismart.Main;
import com.logismart.model.Order;
import com.logismart.model.Trip;
import com.logismart.model.Vehicle;
import com.logismart.service.KpiCalculator;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Minimal web UI on the JDK's built-in HTTP server -- no framework, no dependencies.
 *  The algorithm lives in the service layer; this class only presents its results. */
public class WebServer {

    public static void start(Main.RunResult r, int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", ex -> {
            Path html = Path.of("web/index.html");
            String page = Files.exists(html) ? Files.readString(html)
                    : "<h1>LogiSmart</h1><p>web/index.html not found. Run from the project root.</p>";
            send(ex, page, "text/html");
        });
        server.createContext("/api/kpis", ex -> send(ex, kpisJson(r), "application/json"));
        server.createContext("/api/validation", ex -> send(ex, validationJson(r), "application/json"));
        server.createContext("/api/trips", ex -> {
            String query = ex.getRequestURI().getRawQuery();
            String hub = param(query, "hub");
            int limit = 100;
            try { limit = Integer.parseInt(param(query, "limit")); } catch (Exception ignored) { }
            send(ex, tripsJson(r, hub, limit), "application/json");
        });
        server.createContext("/api/baseline", ex -> send(ex, baselineJson(r), "application/json"));
        server.setExecutor(null);
        server.start();
    }

    private static String param(String query, String key) {
        if (query == null) return "";
        for (String pair : query.split("&")) {
            String[] kv = pair.split("=", 2);
            if (kv.length == 2 && kv[0].equals(key)) return kv[1].replace("%20", " ");
        }
        return "";
    }

    private static void send(HttpExchange ex, String body, String type) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", type + "; charset=utf-8");
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(bytes); }
    }

    private static String esc(String s) {
        if (s == null) return "";
        StringBuilder escaped = new StringBuilder();
        for (char c : s.toCharArray()) {
            if (c == '"' || c == '\\') escaped.append('\\').append(c);
            else if (c < 0x20) escaped.append(String.format("\\u%04x", (int) c));
            else escaped.append(c);
        }
        return escaped.toString();
    }

    private static String kpisJson(Main.RunResult r) {
        KpiCalculator.Kpis k = r.kpis;
        return "{"
                + "\"totalOrders\":" + k.totalOrders
                + ",\"baselineDistanceKm\":" + fmt(k.baselineDistanceKm)
                + ",\"baselineCostInr\":" + fmt(k.baselineCostInr)
                + ",\"baselineAvgDelayMin\":" + fmt(k.baselineAvgDelayMin)
                + ",\"baselineOnTimeRate\":" + fmt(k.baselineOnTimeRate * 100)
                + ",\"trips\":" + k.trips
                + ",\"ordersAllocated\":" + k.ordersAllocated
                + ",\"allocationRate\":" + fmt(k.allocationRate * 100)
                + ",\"optimizedDistanceKm\":" + fmt(k.optimizedDistanceKm)
                + ",\"optimizedCostInr\":" + fmt(k.optimizedCostInr)
                + ",\"optimizedTripTimeMin\":" + fmt(k.optimizedTripTimeMin)
                + ",\"meanUtilisation\":" + fmt(k.meanUtilisation * 100)
                + ",\"comparisonComplete\":" + k.comparisonComplete
                + ",\"distanceSavingPct\":" + (k.comparisonComplete ? fmt(k.distanceSavingPct) : "null")
                + ",\"costSavingPct\":" + (k.comparisonComplete ? fmt(k.costSavingPct) : "null")
                + ",\"singleDropMatrixDistanceKm\":" + fmt(k.singleDropMatrixDistanceKm)
                + ",\"singleDropMatrixCostInr\":" + fmt(k.singleDropMatrixCostInr)
                + "}";
    }

    private static String validationJson(Main.RunResult r) {
        StringBuilder sb = new StringBuilder("{\"validOrders\":")
                .append(r.validation.validOrders.size())
                .append(",\"errors\":").append(r.validation.errors.size())
                .append(",\"unallocated\":").append(r.optimization.unallocated.size())
                .append(",\"errorDetails\":");
        appendStrings(sb, r.validation.errors);
        sb.append(",\"unallocatedDetails\":");
        appendStrings(sb, r.optimization.unallocated);
        sb.append(",\"warnings\":");
        appendStrings(sb, r.validation.warnings);
        return sb.append("}").toString();
    }

    private static void appendStrings(StringBuilder sb, List<String> values) {
        sb.append("[");
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append("\"").append(esc(values.get(i))).append("\"");
        }
        sb.append("]");
    }

    private static String tripsJson(Main.RunResult r, String hubFilter, int limit) {
        List<Trip> trips = new ArrayList<>();
        for (Trip t : r.optimization.trips) {
            if (hubFilter == null || hubFilter.isEmpty() || hubFilter.equals("All") || t.hub.equals(hubFilter)) {
                trips.add(t);
            }
            if (trips.size() >= limit) break;
        }
        StringBuilder sb = new StringBuilder("{\"count\":").append(trips.size())
                .append(",\"total\":").append(r.optimization.trips.size()).append(",\"trips\":[");
        for (int i = 0; i < trips.size(); i++) {
            Trip t = trips.get(i);
            if (i > 0) sb.append(",");
            sb.append("{\"id\":").append(t.tripId)
                    .append(",\"hub\":\"").append(esc(t.hub)).append("\"")
                    .append(",\"vehicleType\":\"").append(esc(t.vehicleType)).append("\"")
                    .append(",\"vehicle\":\"").append(esc(t.assignedVehicleId)).append("\"")
                    .append(",\"shift\":").append(t.shift)
                    .append(",\"window\":\"").append(esc(t.window)).append("\"")
                    .append(",\"orders\":").append(t.orders.size())
                    .append(",\"loadKg\":").append(fmt(t.loadKg()))
                    .append(",\"utilisation\":").append(fmt(t.utilisation() * 100))
                    .append(",\"route\":\"").append(esc(String.join(" -> ", t.route))).append("\"")
                    .append(",\"distanceKm\":").append(fmt(t.routeDistanceKm))
                    .append(",\"timeMin\":").append(fmt(t.tripTimeMin))
                    .append(",\"costInr\":").append(fmt(t.costInr))
                    .append("}");
        }
        return sb.append("]}").toString();
    }

    private static String baselineJson(Main.RunResult r) {
        // Baseline segments: hub, priority and zone breakdowns, computed from the orders.
        java.util.Map<String, int[]> byHub = new java.util.TreeMap<>();
        java.util.Map<String, int[]> byPriority = new java.util.TreeMap<>();
        for (Order o : r.validation.validOrders) {
            byHub.computeIfAbsent(o.originHub, k -> new int[3]);
            int[] h = byHub.get(o.originHub);
            h[0]++; if ("On Time".equals(o.deliveryStatus)) h[1]++;
            byPriority.computeIfAbsent(o.priority, k -> new int[3]);
            int[] p = byPriority.get(o.priority);
            p[0]++; if ("On Time".equals(o.deliveryStatus)) p[1]++;
        }
        // Delay sums need a second pass (kept simple and explicit).
        java.util.Map<String, Double> delayHub = new java.util.TreeMap<>();
        java.util.Map<String, Double> delayPrio = new java.util.TreeMap<>();
        for (Order o : r.validation.validOrders) {
            delayHub.merge(o.originHub, o.delayMin, Double::sum);
            delayPrio.merge(o.priority, o.delayMin, Double::sum);
        }
        StringBuilder sb = new StringBuilder("{\"byHub\":[");
        boolean first = true;
        for (var e : byHub.entrySet()) {
            if (!first) sb.append(",");
            first = false;
            sb.append("{\"name\":\"").append(esc(e.getKey())).append("\",\"orders\":").append(e.getValue()[0])
                    .append(",\"onTimePct\":").append(fmt(e.getValue()[0] == 0 ? 0 : e.getValue()[1] * 100.0 / e.getValue()[0]))
                    .append(",\"avgDelay\":").append(fmt(delayHub.get(e.getKey()) / e.getValue()[0])).append("}");
        }
        sb.append("],\"byPriority\":[");
        first = true;
        for (var e : byPriority.entrySet()) {
            if (!first) sb.append(",");
            first = false;
            sb.append("{\"name\":\"").append(esc(e.getKey())).append("\",\"orders\":").append(e.getValue()[0])
                    .append(",\"onTimePct\":").append(fmt(e.getValue()[0] == 0 ? 0 : e.getValue()[1] * 100.0 / e.getValue()[0]))
                    .append(",\"avgDelay\":").append(fmt(delayPrio.get(e.getKey()) / e.getValue()[0])).append("}");
        }
        sb.append("],\"vehiclesAvailable\":");
        long avail = r.vehicles.stream().filter(Vehicle::isAvailable).count();
        sb.append(avail).append(",\"vehiclesTotal\":").append(r.vehicles.size()).append("}");
        return sb.toString();
    }

    private static String fmt(double d) {
        return String.format(java.util.Locale.US, "%.2f", d);
    }
}
