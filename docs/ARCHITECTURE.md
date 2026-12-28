# Cloud-Native Design — LogiSmart Prototype

This document describes how the prototype (a single Java process today) maps to a
cloud-native deployment. Nothing here requires a rewrite of the algorithm: the
service layer is already separated from the web layer, so each boundary below is a
real package boundary in the code, not a drawing of a hypothetical system.

## Architecture

```
                         ┌────────────────────────────┐
  Browser (web/index.html)│  Web UI container          │
  ───────────────────────▶│  static dashboard + fetch  │
                          └────────────┬───────────────┘
                                       │  HTTP /api/*
                          ┌────────────▼───────────────┐
                          │  API / Application service │
                          │  WebServer + Main          │
                          │  (JDK HttpServer)          │
                          └────────────┬───────────────┘
                                       │  in-process calls today;
                                       │  service calls when split
                 ┌─────────────────────┼─────────────────────┐
                 ▼                     ▼                     ▼
   ┌─────────────────────┐ ┌─────────────────────┐ ┌─────────────────────┐
   │ Optimization service│ │ Validation service  │ │ Data / file store   │
   │ AllocationService + │ │ Validator +         │ │ orders.csv,         │
   │ RouteOptimizer +    │ │ DataLoader          │ │ vehicles.csv,       │
   │ ZoneGraph (Dijkstra)│ │                     │ │ distance_matrix.csv│
   └─────────────────────┘ └─────────────────────┘ └─────────────────────┘
```

| Layer / service | Responsibility | Technology in this prototype | Cloud-native mapping |
| --- | --- | --- | --- |
| Web UI | Input summary, controls, plan and KPI display | Static HTML/CSS/JS served by the app | Static hosting or an nginx container; no server state |
| API / application | HTTP endpoints `/api/kpis`, `/api/trips`, `/api/validation`, `/api/baseline` | JDK `com.sun.net.httpserver` | Stateless container behind a load balancer; scale by replicas |
| Optimization service | Priority queue, best-fit allocation, nearest-neighbour routing, Dijkstra | `AllocationService`, `RouteOptimizer`, `ZoneGraph` | Separate container / function; CPU-bound, scales horizontally per batch |
| Validation service | Data-quality checks before optimization | `Validator`, `DataLoader` | Runs first in the pipeline; rejects bad batches with reasons |
| Data / storage | Orders, vehicles, distance matrix, generated plans | CSV files under `data/` and `outputs/` | Object storage for uploads/results; a database replaces CSVs at production scale |

## API boundaries (implemented)

| Endpoint | Returns |
| --- | --- |
| `GET /` | Dashboard (HTML) |
| `GET /api/kpis` | Baseline and assigned-trip KPIs, allocation rate, and savings when all valid orders are assigned |
| `GET /api/trips?hub=<hub>&limit=<n>` | Trip list with vehicle, shift, route, distance, time, cost |
| `GET /api/validation` | Valid-order count, rejection and unallocated-order details, and warnings (e.g. maintenance vehicles) |
| `GET /api/baseline` | Baseline segments by hub and by priority, fleet availability |

## Containerisation

`Dockerfile` builds the project with a JDK image and runs it on a small JRE image;
`docker-compose.yml` maps port 8080 and mounts `data/` read-only and `outputs/` for
results. Containers help this project because:

- the same JDK, code and data files run identically on a student's laptop and on a
  cloud host — no "it worked on my machine" differences in Java version or file paths;
- the web UI, API and optimizer ship as one immutable image per version, so a demo
  can be reproduced from the image tag alone;
- resource limits (CPU/memory) can be set per container, which matters because
  optimization is CPU-bound on large batches.

## Configuration and scalability concerns

1. **Configuration via environment, not code:** port (`PORT`, default 8080), data
   directory and the trip-time ceiling should be environment variables in a real
   deployment, so the same image runs in dev, staging and production. (In this
   prototype they are constants documented in code; that is the one change needed
   before a real deployment.)
2. **Stateless services:** the API holds the optimized plan in memory after one run.
   For horizontal scaling, the plan must move to shared storage (object store or
   database) so any replica can serve `/api/trips`; otherwise sticky sessions are
   required and a replica restart loses the plan.
3. **Scaling the optimizer:** trip building is per-batch and CPU-bound. Scale by
   running one optimizer replica per batch (or per hub) rather than by adding
   threads to a shared in-memory plan, and queue batches when many arrive at once.
4. **Storage growth:** 1,800 orders produce ~528 trip rows and 1,800 allocation
   rows — trivial as files, but at production volume the CSVs must be replaced by
   a database with indexes on order ID, hub and vehicle.
5. **Observability (future):** health endpoint, structured logs for validation
   rejections, and a metric for optimization runtime per batch, so a slow or
   failing batch is visible without reading console output.
