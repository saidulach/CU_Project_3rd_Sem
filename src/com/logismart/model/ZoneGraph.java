package com.logismart.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * The location network: 4 hubs + 8 zones, with the supplied Zone Distance Matrix
 * as edge weights. The matrix is symmetric with a zero diagonal and satisfies the
 * triangle inequality on this dataset (verified in tests), so Dijkstra's shortest
 * path between two nodes is the direct edge wherever one exists -- Dijkstra is
 * still run, rather than assumed, so the code stays correct if the matrix changes.
 */
public class ZoneGraph {
    private final List<String> nodes = new ArrayList<>();
    private final Map<String, Integer> index = new HashMap<>();
    private final Map<String, Map<String, Double>> edges = new HashMap<>();
    private final Map<String, Map<String, Double>> shortestCache = new HashMap<>();

    public void addNode(String node) {
        if (!index.containsKey(node)) {
            index.put(node, nodes.size());
            nodes.add(node);
            edges.put(node, new HashMap<>());
        }
    }

    public void addEdge(String from, String to, double distanceKm) {
        addNode(from);
        addNode(to);
        edges.get(from).put(to, distanceKm);
    }

    public boolean hasNode(String node) {
        return index.containsKey(node);
    }

    public List<String> nodes() {
        return List.copyOf(nodes);
    }

    /** Dijkstra shortest distance between two nodes. */
    public double shortestDistance(String from, String to) {
        if (from.equals(to)) return 0;
        Map<String, Double> fromCache = shortestCache.computeIfAbsent(from, this::dijkstraFrom);
        Double d = fromCache.get(to);
        if (d == null) throw new IllegalArgumentException("No route from " + from + " to " + to);
        return d;
    }

    private Map<String, Double> dijkstraFrom(String source) {
        Map<String, Double> dist = new HashMap<>();
        Set<String> done = new HashSet<>();
        PriorityQueue<String> pq = new PriorityQueue<>(
                (a, b) -> Double.compare(dist.getOrDefault(a, Double.MAX_VALUE),
                                          dist.getOrDefault(b, Double.MAX_VALUE)));
        dist.put(source, 0.0);
        pq.add(source);
        while (!pq.isEmpty()) {
            String u = pq.poll();
            if (!done.add(u)) continue;
            for (Map.Entry<String, Double> e : edges.getOrDefault(u, Map.of()).entrySet()) {
                double nd = dist.get(u) + e.getValue();
                if (nd < dist.getOrDefault(e.getKey(), Double.MAX_VALUE) - 1e-9) {
                    dist.put(e.getKey(), nd);
                    pq.add(e.getKey());
                }
            }
        }
        return dist;
    }
}
