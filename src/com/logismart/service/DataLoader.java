package com.logismart.service;

import com.logismart.model.Order;
import com.logismart.model.Vehicle;
import com.logismart.model.ZoneGraph;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Reads the CSV exports of the supplied workbooks. No external libraries. */
public class DataLoader {

    public static class DataLoadException extends Exception {
        public DataLoadException(String message) { super(message); }
        public DataLoadException(String message, Throwable cause) { super(message, cause); }
    }

    private static List<String[]> readCsv(Path path) throws DataLoadException {
        try {
            List<String[]> rows = new ArrayList<>();
            List<String> lines = Files.readAllLines(path);
            for (int i = 1; i < lines.size(); i++) {           // skip header
                String line = lines.get(i).trim();
                if (line.isEmpty()) continue;
                rows.add(line.split(",", -1));
            }
            return rows;
        } catch (IOException e) {
            throw new DataLoadException("Cannot read " + path + ": " + e.getMessage(), e);
        }
    }

    private static double num(String[] row, int i, String file, int lineNo) throws DataLoadException {
        try {
            return Double.parseDouble(row[i].trim());
        } catch (NumberFormatException | ArrayIndexOutOfBoundsException e) {
            throw new DataLoadException("Invalid number in " + file + " line " + lineNo
                    + " column " + (i + 1) + ": '" + (i < row.length ? row[i] : "") + "'");
        }
    }

    private static String str(String[] row, int i) {
        return i < row.length ? row[i].trim() : "";
    }

    public static List<Order> loadOrders(Path path) throws DataLoadException {
        List<Order> orders = new ArrayList<>();
        List<String[]> rows = readCsv(path);
        for (int i = 0; i < rows.size(); i++) {
            String[] r = rows.get(i);
            int lineNo = i + 2;
            orders.add(new Order(
                    str(r, 0), str(r, 1), str(r, 2),
                    num(r, 3, "orders.csv", lineNo), num(r, 4, "orders.csv", lineNo),
                    str(r, 5), str(r, 6), str(r, 7),
                    num(r, 8, "orders.csv", lineNo), num(r, 9, "orders.csv", lineNo),
                    num(r, 10, "orders.csv", lineNo), num(r, 11, "orders.csv", lineNo),
                    str(r, 12)));
        }
        return orders;
    }

    public static List<Vehicle> loadVehicles(Path path) throws DataLoadException {
        List<Vehicle> vehicles = new ArrayList<>();
        List<String[]> rows = readCsv(path);
        for (int i = 0; i < rows.size(); i++) {
            String[] r = rows.get(i);
            int lineNo = i + 2;
            vehicles.add(new Vehicle(
                    str(r, 0), str(r, 1), str(r, 2),
                    num(r, 3, "vehicles.csv", lineNo), num(r, 4, "vehicles.csv", lineNo),
                    str(r, 5), num(r, 6, "vehicles.csv", lineNo)));
        }
        return vehicles;
    }

    /** First column is the "From" node; remaining columns are the "To" nodes. */
    public static ZoneGraph loadGraph(Path path) throws DataLoadException {
        try {
            List<String> lines = Files.readAllLines(path);
            if (lines.isEmpty()) throw new DataLoadException("distance_matrix.csv is empty");
            String[] header = lines.get(0).split(",", -1);
            ZoneGraph graph = new ZoneGraph();
            for (int i = 1; i < lines.size(); i++) {
                String line = lines.get(i).trim();
                if (line.isEmpty()) continue;
                String[] r = line.split(",", -1);
                String from = r[0].trim();
                for (int j = 1; j < r.length && j < header.length; j++) {
                    if (r[j].trim().isEmpty()) continue;
                    graph.addEdge(from, header[j].trim(), Double.parseDouble(r[j].trim()));
                }
            }
            return graph;
        } catch (IOException | NumberFormatException e) {
            throw new DataLoadException("Cannot read distance_matrix.csv: " + e.getMessage(), e);
        }
    }
}
