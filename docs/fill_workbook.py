"""Fill the supplied Minor Project workbook (docx) with this project's answers.

Run from the project root:  python3 docs/fill_workbook.py
Input : the original workbook docx (path in main()).
Output: workbook/Completed_Workbook_Saidul_Choudhury.docx
The original wording, activity order and questions are preserved; answers are
inserted into each 'Student Research / Development Space' and the blank
underscore lines are removed. All figures are the verified Java run outputs
(see evidence/run-evidence.txt and outputs/*.csv).
"""
from pathlib import Path
from docx import Document
from docx.shared import Inches, Pt

ANSWERS = []
A = ANSWERS.append

# ---------- Activity 1 ----------
A("""Primary user problem: LogiSmart's planners assign deliveries order-by-order, so a vehicle
travels to a zone for one order and the same hub-to-zone travel is repeated for the next order.
That produces avoidable kilometres, low vehicle utilisation and delays (baseline: 77,598.98 km
planned for 1,800 orders, only 67.9% on time, average delay 8.76 minutes).
Measurable objectives: (1) Reduce total planned travel distance by at least 30% against the
supplied baseline, without dropping any valid order. (2) Allocate 100% of valid orders to a
compatible, available vehicle trip, with no trip exceeding its capacity. (3) Raise mean trip
utilisation to at least 80% (load / vehicle capacity), so vehicles run full rather than
near-empty. Result achieved: distance -41.40%, allocation 100%, mean utilisation 91.85%.""")

A("""Functional requirements: FR-01 Import/read delivery orders, vehicle master and zone distance
matrix. FR-02 Validate orders and vehicle availability before optimization, rejecting invalid
records with a reason. FR-03 Allocate orders to suitable vehicles by hub, vehicle type and
capacity. FR-04 Generate an improved route/resource plan (grouped trips, sequenced zones).
FR-05 Display baseline vs optimized KPIs (distance, cost, allocation, utilisation).
FR-06 Provide a simple web interface for viewing the data summary, the plan and the KPIs.
Non-functional requirements: NFR-01 Clear modular Java code with appropriate data structures
(lists, priority queue, maps, graph). NFR-02 Documented service/API boundaries suitable for
cloud-native deployment (see Activity 11). NFR-03 Handle invalid or missing inputs gracefully
(no crash, no silently dropped order). NFR-04 Document assumptions, constraints and algorithm
limitations honestly, including what the model does not claim.""")

A("""Scope (in): reading the three supplied datasets; validation; priority-based allocation;
grouped-trip routing with a nearest-neighbour heuristic over Dijkstra shortest paths; baseline
vs optimized KPI comparison; a Java prototype with a web dashboard; functional tests; and a
documented cloud-native design. Exclusions: (1) Enterprise-scale exact vehicle-routing
optimization and live re-routing during a shift. (2) Real-time traffic, GPS tracking, road
closures and driver-break scheduling (no such data is supplied). (3) Production guarantees
such as delivery SLAs, payments, customer notifications or a production database - the
prototype uses CSV files and an in-memory plan.""")

# ---------- Activity 2 ----------
A("""Delivery Orders (1,800 rows) are the work to be done: each row gives the origin hub,
destination zone, per-order distance, weight, priority, delivery window, required vehicle type,
service time, and the current plan's distance, estimated time, delay and status. They drive
validation, allocation, routing and every KPI. Vehicle Master (52 rows) is the resource pool:
hub, vehicle type, capacity (Bike 18 kg, Van 180 kg, Mini Truck 500 kg), cost per km
(Rs 5.50 / 11.00 / 18.50) and availability; 47 vehicles are Available and 5 are in Maintenance
and are excluded. Zone Distance Matrix (4 hubs x 8 zones, plus zone-to-zone legs) is the road
network graph: it supplies the leg distances for routing and for trip distance/cost, and it is
the input to Dijkstra's algorithm.""")

A("""Checks run before optimization (Validator.java), with the result on this dataset:
(1) Duplicate or missing Order_ID - 0 found. (2) Unknown origin hub or destination zone
(not a node in the distance graph) - 0 found. (3) Non-positive weight, distance or planned
distance, and negative service time - 0 found. (4) Weight exceeding the required vehicle
type's capacity, or exceeding the largest capacity (500 kg) - 0 found; every order's weight
is within its required class. (5) Unknown priority or vehicle type - 0 found.
(6) Missing values in any field - 0 found (all 1,800 rows complete). (7) Vehicle-side
checks: 5 vehicles in Maintenance are flagged and excluded, and every vehicle's stated
capacity matches its type standard. Result: 1,800 valid orders, 0 errors, 5 warnings.""")

A("""Data mapping (input field -> module that uses it):
Order_ID -> Validation (uniqueness) and Allocation (every order appears exactly once in
outputs/order_allocation.csv). Origin_Hub -> Validation (graph node), Allocation (trip hub),
Vehicle assignment (vehicle must be at the same hub). Destination_Zone -> Routing (zone
visit order) and Validation (graph node). Distance_Km -> Baseline context only (per-order
direct distance; see Activity 8 note on distance sources). Package_Weight_Kg -> Allocation
(capacity check) and Utilisation KPI. Priority -> Priority queue ordering (High first).
Delivery_Window -> Trip grouping (compatible windows share a trip; Flexible joins any).
Required_Vehicle_Type -> Allocation (exact vehicle-type match) and Cost (rate per km).
Service_Time_Min -> Trip time (travel time + service times). Existing_Planned_Distance_Km
-> Baseline distance KPI. Existing_Estimated_Time_Min / Delay_Min / Delivery_Status ->
Baseline time, delay and on-time KPIs. Vehicle Master fields -> capacity, cost and
availability checks. Zone Distance Matrix -> Dijkstra shortest paths and route distances.""")

# ---------- Activity 3 ----------
A("""Orders: a List<Order> for the full batch plus a PriorityQueue<Order> for processing
order - the queue gives High-priority orders first without repeatedly sorting the list, and
its ordering (priority, then delivery window, then Order_ID) is deterministic and testable.
Vehicles: a List<Vehicle>, looked up by hub and type when assigning trips; a HashMap is
used inside ZoneGraph for node lookup, giving O(1) access instead of scanning the list.
Route network: a graph stored as an adjacency map (node -> neighbouring node -> distance),
which fits a road network naturally: nodes are hubs/zones, edges are the matrix distances,
and new zones or hubs can be added without changing the algorithms. Trips: a List<Trip>,
each holding its own List<Order>, so a trip's load, route, time and cost can be recomputed
independently after every insertion.""")

A("""A priority queue is used twice. First, for order processing: orders enter a
PriorityQueue ordered by priority rank (High = 0, Medium = 1, Low = 2), then by earliest
delivery window, then by Order_ID, so the allocation loop always takes the most urgent
remaining order first and high-priority work is never crowded out by low-priority work
that happened to appear earlier in the file. Second, inside Dijkstra's algorithm, a
priority queue ordered by current shortest distance always expands the closest
unsettled node first, which is what guarantees Dijkstra returns true shortest paths.
Both uses are in the code: AllocationService (order queue) and ZoneGraph (Dijkstra queue).""")

A("""Trade-off chosen deliberately: exact route optimization (Travelling Salesman Problem)
is O(z!) for z zones and is unnecessary here, because a trip visits at most 8 zones and
usually 1-4; the nearest-neighbour heuristic is O(z^2) per trip, runs instantly on 1,800
orders, and its result can be checked by hand on a small trip (see Activity 10). The price
is that nearest-neighbour is not guaranteed optimal - a different visit order could
occasionally be a few kilometres shorter - but on this network the saving from grouping
orders into trips (41.40%) dwarfs any single-trip ordering loss. A second trade-off:
HashMap lookups for graph nodes are O(1) average but use more memory than a list scan
O(n); with only 12 nodes that cost is negligible, and the O(1) lookup keeps Dijkstra fast
as the network grows. A third: sorting orders once is O(n log n) and is done implicitly
by the priority queue (each poll O(log n)), which is cheaper than re-sorting after
every allocation.""")

# ---------- Activity 4 ----------
A("""Pseudocode - validate and assign one order:
  VALIDATE(order):
    IF order.id is duplicate OR hub/zone not in graph OR weight <= 0 OR distance <= 0
       OR priority/type unknown OR weight > capacity(required type):
         REJECT order with a reason; STOP
  ALLOCATE(order):   // orders arrive from the priority queue, High first
    bestTrip = NONE; bestExtra = INFINITY
    FOR each open trip at order.hub with trip.vehicleType == order.requiredType:
      IF windows compatible (same window, or either is Flexible)
         AND trip.load + order.weight <= trip.capacity:
        trial = trip + order; recompute trial route (nearest neighbour + Dijkstra)
        IF trial.time <= 300 minutes AND (trial.distance - trip.distance) < bestExtra:
          bestTrip = trip; bestExtra = trial.distance - trip.distance
    IF bestTrip exists: add order to bestTrip; recompute its route/time/cost
    ELSE: open a new trip for this order; IF its single-order time > 300 minutes:
            record order as unallocated with the reason; ELSE keep the trip""")

A("""Route-generation heuristic (implemented in AllocationService + RouteOptimizer):
Step 1 - Take orders from the priority queue (High first, earliest window first).
Step 2 - Best-fit insertion: try every open trip at the same hub and of the same vehicle
type with a compatible window; keep the trip that adds the least extra route distance,
subject to remaining capacity and a 300-minute trip ceiling (recomputed from scratch
each time, so the check is exact, not estimated). Step 3 - If no trip fits, open a new
trip with that order. Step 4 - Sequence a trip's zones by nearest neighbour: from the
hub, repeatedly visit the closest unvisited zone (Dijkstra shortest path), then return
to the hub. Justification: it is simple, deterministic, fast (O(z^2) per trip), easy
to test by hand, and appropriate for a minor project; the large saving comes from
grouping (sharing hub-to-zone travel), not from exotic routing. Complexity for the
whole batch is dominated by insertion trials, which is easily fast enough for 1,800
orders (the Java run completes in seconds). Limitation: best-fit insertion is greedy -
an early order can take a slot a later order would have used better - and nearest
neighbour is not provably optimal for a single trip.""")

A("""An order that cannot be allocated is never silently dropped. It is written to the
result's unallocated list with a specific reason, for example 'single-order trip time
exceeds the 300-minute trip ceiling' or 'weight exceeds the largest vehicle capacity',
and it is counted in the allocation rate (allocated / total orders) so the gap is
visible in the KPIs. On this dataset the outcome is 0 unallocated orders: all 1,800
valid orders were placed, because every order passed validation and every single-order
trip fits within 300 minutes. The mechanism is still tested: test case TC-08 builds
an order 200 km from its hub whose single-order trip takes over 300 minutes and
verifies it is reported unallocated with a reason, not lost. In a live system the
unallocated list would be the dispatcher's exception queue (split the load, use a
larger vehicle, or reschedule), not an error to hide.""")


# ---------- Activity 5 ----------
A("""Objective: minimise total travelled distance (primary), and therefore operating cost,
subject to the hard constraints below. Formally, minimise SUM over trips of route
distance, where route distance is the Dijkstra shortest-path tour hub -> zones ->
hub, and cost follows as SUM over trips of (route distance x assigned vehicle type's
cost per km). Distance is chosen as the primary objective because it is measured for
both baseline and optimized plans on the same orders, it drives cost directly through
the per-km rates, and it is the quantity the client complained about (avoidable travel).
A weighted objective (distance + delay penalty) was considered and rejected: no
departure times are supplied, so any delay penalty would be invented numbers, and this
project reports only what it can measure. Priority is handled by sequencing (High
orders first), not by a weight in the objective.""")

A("""Hard constraints the optimization must respect (all enforced in code, all verified
on the output): (1) Vehicle availability - only vehicles marked Available are assigned;
the 5 Maintenance vehicles are never used. (2) Hub matching - a trip's vehicle is at
the trip's origin hub. (3) Vehicle-type matching - a trip's vehicle type equals the
orders' required type (Bike/Van/Mini Truck exactly; no upgrading). (4) Capacity - a
trip's total load never exceeds its vehicle type's capacity (18 / 180 / 500 kg);
verified: 0 violations across 527 trips. (5) Delivery-window compatibility - trips
only mix orders whose windows match, except Flexible orders, which may join any trip.
(6) Trip duration ceiling - no trip exceeds 300 minutes (travel at 30 km/h plus
service times); verified: maximum trip time is exactly 300.0 minutes, 0 violations.
(7) Completeness accounting - every valid order is either in exactly one trip or in
the unallocated list with a reason (here: 1,800 in trips, 0 unallocated).""")

A("""Comparison method: the same 1,800 orders and vehicle rates are used on both sides.
Baseline distance = SUM(Existing_Planned_Distance_Km) = 77,598.98 km, and
baseline cost = SUM(Existing_Planned_Distance_Km x required-type rate) = Rs 7,89,636.39.
Optimized distance = SUM over the 527 trips of route distance = 45,469.87 km, and
optimized cost = SUM over trips of (route distance x trip vehicle rate) = Rs 4,48,623.06.
Improvement = (Baseline - Optimized) / Baseline. Two honesty notes: (a) the optimized
figure includes the return leg to the hub while the supplied baseline apparently does
not, and the distance sources differ, so the comparison is not like-for-like; (b) as a
context check, a single-drop matrix baseline (every order as its own hub -> zone ->
hub trip on the matrix) is 1,03,670.46 km, against which the optimized plan saves
56.14% - the grouping effect alone, on one consistent distance source. Utilisation
has no baseline equivalent because the baseline assigns no vehicles, so it is
reported for the optimized plan only (mean 91.85%).""")

# ---------- Activity 6 ----------
A("""Java classes/modules (package com.logismart; no third-party dependencies, Java 17):
model/Order - one order's fields, priority rank and window rank. model/Vehicle -
vehicle fields, availability, assigned minutes/shift, and type capacity/rate tables.
model/ZoneGraph - adjacency-map graph and Dijkstra shortest paths with caching.
model/Trip - one trip: orders, route, distance, time, cost, assigned vehicle, shift.
service/DataLoader - CSV reading with file/line error messages (DataLoadException).
service/Validator - all data-quality checks; returns valid orders, errors, warnings.
service/RouteOptimizer - nearest-neighbour sequencing, route distance, 30 km/h travel
time assumption. service/AllocationService - priority queue, best-fit insertion,
trip-time ceiling, vehicle assignment (least-loaded available vehicle at the hub).
service/KpiCalculator - baseline and optimized KPIs, with source differences disclosed.
web/WebServer - JDK built-in HTTP server; JSON endpoints and static dashboard only.
Main - entry point: --cli writes outputs/*.csv; default starts the web UI on port 8080.
LogiSmartTests - dependency-free test suite (13 test cases, 19 checks).""")

A("""Exception handling is layered, not generic try/catch everywhere. DataLoader throws
a checked DataLoadException naming the file, line and column when a number cannot be
parsed or a file cannot be read, so a corrupt CSV fails fast with a usable message
instead of producing wrong KPIs. Validator does not throw for bad orders: it collects
them as errors with reasons and excludes them from optimization, because one bad row
must not discard 1,799 good rows. ZoneGraph throws IllegalArgumentException only for
a genuinely impossible route (a node with no path), which validation already prevents.
AllocationService never throws for an unplaceable order: it records it as unallocated
with a reason. The web layer serves whatever the last successful run produced; it does
not catch and hide algorithm errors. No exception is ever swallowed silently, and no
user-facing number is produced from partially loaded data.""")

A("""Algorithm logic is kept separate from UI logic by package: model and service
contain every rule (validation, allocation, routing, KPIs) and know nothing about
HTTP or HTML; web contains only presentation (WebServer serves web/index.html and
serialises the already-computed RunResult to JSON). Main wires them together: it
runs validation -> optimization -> vehicle assignment -> KPIs, then either writes
CSVs (--cli) or starts the web server. Because of this split, the optimizer can be
tested without a browser (LogiSmartTests calls the service classes directly, and
the CLI run produces the same KPIs as the dashboard), and the dashboard can be
redesigned without touching a single allocation rule. This is also what makes the
cloud-native split in Activity 11 real: service packages map directly to services.""")

# ---------- Activity 7 ----------
A("""Minimum web screens (one dashboard page, web/index.html, with four main sections):
(1) KPI cards - orders, baseline distance/cost, baseline on-time, optimized distance/
cost with savings, trips/allocated, mean utilisation, fleet availability. (2) Baseline
vs Optimized comparison - paired bars for distance and cost, with a note on what
each figure includes. (3) Baseline segments - on-time rate and average delay by hub
and by priority, so the challenging segments are visible before optimization.
(4) Optimized trips - a filterable table (by hub) showing trip, vehicle, shift,
window, order count, load, utilisation, route, distance, time and cost; the full
plan is also written to outputs/optimized_trips.csv and outputs/order_allocation.csv.
When orders are rejected or unallocated, an additional section lists the reasons.
There is deliberately no separate 'input upload' screen in this prototype: the data
files are fixed project inputs under data/, and changing them means re-running the
program, which keeps the demo reproducible.""")

A("""User interaction, end to end: (1) Start the program (java -cp out com.logismart.Main)
- it loads and validates the data, runs the optimization, prints the KPIs to the
console and writes outputs/*.csv. (2) Open http://localhost:8080 - the dashboard
loads KPI cards, the baseline-vs-optimized bars and the baseline segment tables
from /api/kpis and /api/baseline. (3) Use the hub filter and 'Show trips' to inspect
trips for one hub from /api/trips, checking route, load, utilisation, time and cost
for any trip. (4) Validation feedback is visible in the KPI cards (valid orders,
error count) and in the console log (the 5 Maintenance warnings with vehicle IDs).
If a data file were corrupt, step (1) would fail fast with a file/line error and
the dashboard would not show stale results, because the server only starts after
a successful run. No sign-in is needed for this local prototype.""")

A("""Usability consideration: when all valid orders have an assigned vehicle,
baseline and optimized figures are shown as a pair, with the saving percentage next
to the optimized figure. Incomplete plans display a warning instead of a saving.
Bars are used for distance and cost (lower is better,
labelled as such), tables for trips (exact numbers matter there), and plain-language
labels ('Baseline distance', 'Assigned-trip distance') instead of internal names.
A second consideration: the dashboard states what it does NOT claim - the on-time
figure is labelled baseline-only, with the reason (no departure-time data) written
under the comparison, so a reader cannot mistake a baseline observation for an
optimized result.""")

# ---------- Activity 8 ----------
A("""Baseline total planned distance = SUM(Existing_Planned_Distance_Km) over all 1,800
orders = 77,598.98 km (average 43.11 km per order). It represents the distance of the
current/basic plan as supplied: for each order, the distance the existing planning
process would travel for that order on its own, including an inefficiency factor -
the supplied planned distances average 25.1% above the per-order direct distances
(SUM Distance_Km = 62,006.41 km), which in turn average 19.6% above the hub-to-zone
matrix distances (SUM = 51,835.23 km). Two scope notes: the baseline is a sum over
orders, not a fleet total (it counts no shared travel and no return legs), and it is
computed over all 1,800 orders with no filters, because the file has no date or
other scope field to filter by. By hub: South 20,277.22 km, East 19,536.06 km,
North 19,182.91 km, West 18,602.79 km.""")

A("""Baseline on-time performance: 1,222 of 1,800 orders are 'On Time', so the on-time
rate is 1,222 / 1,800 = 67.89%. The remaining orders are 'At Risk' 487 (27.06%) and
'Delayed' 91 (5.06%). Average delay = AVERAGE(Delay_Min) = 8.76 minutes overall
(median 5.75 minutes). By status, average delay is 3.01 minutes for On Time orders
(612 of them still carry a small delay), 18.75 minutes for At Risk, and 32.45 minutes
for Delayed. Denominators are stated: the on-time rate uses all 1,800 orders, and
the average delay uses all 1,800 orders (not only delayed ones). Baseline total
estimated time, SUM(Existing_Estimated_Time_Min), is 1,76,138.6 minutes, but that
is a sum over orders, not fleet working time, and it is not compared with optimized
trip time for that reason.""")

A("""Two operationally challenging segments, from calculated evidence:
(1) Bike deliveries: 344 orders, the lowest on-time rate of any vehicle class
(65.12%) and the highest average delay (9.76 minutes), against 68.42% / 8.53 minutes
for Van orders. Bike capacity is only 18 kg, so these are small parcels, yet they
perform worst - the problem is not weight, it is how small, scattered orders are
planned. The optimizer groups them into 168 Bike trips (about 2 orders per trip),
which is the best grouping this capacity allows. (2) West Hub: the lowest on-time
rate of any hub (64.60%, against 70.14% for East Hub) on 435 orders, and the
second-lowest fleet availability at its hub (11 available vehicles, vs 12 at every
other hub, after 2 West Hub vehicles went into Maintenance). By zone, Zone F is
also notable: the largest baseline distance (10,669.78 km over 247 orders, the
most orders of any zone) and the highest average delay (9.35 minutes).""")

# ---------- Activity 9 ----------
A("""Optimized results from the actual Java run (outputs/optimized_trips.csv,
outputs/order_allocation.csv): 527 trips covering 1,800 orders, allocation rate
1,800 / 1,800 = 100.0%, optimized total distance 45,469.87 km, optimized estimated
cost Rs 4,48,623.06, mean trip utilisation 91.85% (median 95.7%), average 3.42
orders per trip, average trip distance 86.28 km, average trip time 217.3 minutes.
By vehicle type: Bike 168 trips / 344 orders / 12,203.61 km; Van 332 trips /
1,406 orders / 31,189.68 km; Mini Truck 27 trips / 50 orders / 2,076.58 km.
By hub: East 128 trips / 442 orders / 11,298.21 km; North 128 / 444 / 11,230.00 km;
South 139 / 479 / 11,810.50 km; West 132 / 435 / 11,131.16 km. All 47 available
vehicles are used; the 5 Maintenance vehicles are used by none. Total optimized
trip time is 1,14,506 minutes (see the shift note in Activity 12).""")

A("""Percentage improvements, using (Baseline - Optimized) / Baseline for
lower-is-better metrics: distance (77,598.98 - 45,469.87) / 77,598.98 = 41.40%
saving (32,129.11 km saved). Cost (7,89,636.39 - 4,48,623.06) / 7,89,636.39 =
43.19% saving (Rs 3,41,013.33 saved). Baseline cost uses planned distance x
required-type rate, the same rate table as the optimized cost, so the cost
comparison is like-for-like on rates. For context on a single consistent distance
source: against the single-drop matrix baseline (1,03,670.46 km), the optimized
plan saves 56.14% in distance and 57.46% in cost - the pure grouping effect.
Utilisation improves in the sense that the baseline has no vehicle plan at all,
so no baseline utilisation exists to compare with; the optimized mean of 91.85%
is reported on its own. No improvement is claimed for delay or on-time rate,
for the reason given in Activity 5 (no departure-time data).""")

A("""One KPI improves while another worsens: filling trips to near-100% utilisation
cuts distance per order but lengthens trip time. Example from the output: Trip 328
(West Hub, Van) carries 6 orders at 100.0% utilisation (179.99 / 180 kg) over
104.86 km, which is only 17.48 km per order, but it takes 271.3 minutes because it
visits four zones (A -> B -> C -> D) and pays six service times. Contrast Trip 161
(North Hub, Mini Truck): a single heavy order, 85.76 km for 1 order and Rs 1,586.56,
but only 193.0 minutes. Grouping therefore trades time for distance: the fullest
trips are the most distance-efficient and the slowest, and the 300-minute trip
ceiling exists precisely to stop that trade from running away (one trip in the
output sits exactly at 300.0 minutes). A related trade: prioritising High orders
first can open a new trip for a High order to a far zone, leaving a later order
that could have filled an existing trip to open its own - priority fulfilment
can cost a little distance, and that is accepted deliberately.""")


# ---------- Activity 10 ----------
A("""Functional test cases (implemented in LogiSmartTests.java; all pass - see
evidence/test-evidence.txt). TC-01 Dijkstra: on a hand-built Hub-A-B graph,
Hub->B = 20 (not the indirect 22 via A), Hub->A = 10, A->B = 12. TC-02 Nearest
neighbour: zones visited A before B, route Hub-A-B-Hub = 42 km as computed by hand.
TC-03 Valid allocation: two 5 kg Bike orders share one 18 kg trip. TC-04 Capacity:
a 5 kg + 15 kg Bike pair cannot share 18 kg, so it splits into 2 trips and no trip
exceeds capacity. TC-05 Priority: with a High and a Low order to the same zone,
the High order is processed first. TC-06 Validator: duplicate ID, unknown zone
and a 999 kg Bike order are all rejected (1 valid, 3 errors). TC-07 Maintenance:
a Maintenance-only fleet leaves the order unallocated. TC-08 Over-ceiling trip: a single
order 200 km away is reported unallocated, not dropped. TC-09 Windows: two
different fixed windows stay in separate trips; a Flexible order joins one.
TC-10 Cost: trip cost equals route distance x vehicle rate, to within rounding.
TC-11 Shift boundaries: trips are not split across working shifts. TC-12 A trip
longer than a vehicle's working limit is unallocated. TC-13 An unknown hub is
rejected and excluded from baseline calculations.
Full-data checks (run on the real output): 1,800 unique orders allocated exactly
once, 0 capacity violations, 0 trips over 300 minutes, 0 trips assigned to a
Maintenance vehicle, and no vehicle/shift group exceeds its working limit.""")

A("""Algorithm validation test, small and hand-verifiable: take the tiny network
Hub-A = 10 km, Hub-B = 20 km, A-B = 12 km, and two Bike orders (one to A, one to B).
Expected by hand: nearest neighbour from the Hub visits A first (10 < 20), then
A->B (12), then B->Hub (20), total 42 km; Dijkstra gives Hub->B = 20, which is
shorter than Hub->A->B = 22, so no indirect shortcut exists. The generated route
from the code is A -> B at 42 km, exactly matching the hand calculation (TC-01
and TC-02). A second, full-data validation: the optimized totals were recomputed
independently from outputs/optimized_trips.csv (sum of trip distances =
45,469.87 km; sum of individually rounded trip costs = Rs 4,48,623.23, versus
Rs 4,48,623.06 before rounding), and the allocation file was checked for duplicates
(1,800 rows, 1,800 unique Order_IDs). If either check had failed, the KPIs
would not have been reported.""")

A("""Defects and retests are recorded in the test suite itself, which is the
permanent record: each test has an ID (TC-01 to TC-13), a named condition, an
expected result, the actual result printed as PASS/FAIL, and the code that
produces it, so a failure can be reproduced by running one command
(java -cp out com.logismart.LogiSmartTests) and the suite exits non-zero on any
failure. The process used here was: reproduce the failures, fix the service code,
add regression cases, re-run the whole suite (not just the changed test), and
re-run the full CLI optimization so the outputs and KPIs are
regenerated from the fixed code rather than edited by hand. Evidence kept:
evidence/test-evidence.txt (19 checks, 0 failures) and evidence/run-evidence.txt
(the full run's console output). No defect is recorded as fixed on the basis of
a single passing test - the full suite and the full run are the retest.""")

# ---------- Activity 11 ----------
A("""Cloud-native architecture (full description in docs/ARCHITECTURE.md):
Browser -> Web UI (static HTML/CSS/JS dashboard) -> API / application service
(JDK HttpServer, endpoints GET /api/kpis, /api/trips, /api/validation,
/api/baseline) -> Optimization service (AllocationService, RouteOptimizer,
ZoneGraph/Dijkstra) and Validation service (Validator, DataLoader), with data
in CSV files today (orders, vehicles, distance matrix) and generated plans in
outputs/*.csv. In a cloud deployment the same boundaries become containers:
a static-hosting or nginx container for the UI, a stateless API container
behind a load balancer, a separate optimizer container (CPU-bound, one replica
per batch or per hub), and object storage or a database replacing the CSVs.
The diagram in docs/ARCHITECTURE.md shows these layers and the API table;
the Dockerfile and docker-compose.yml in the project build and run exactly
this shape (one container today, ready to split along the package boundaries).
Configuration that is currently a constant (port 8080, data directory, the
300-minute trip ceiling) is identified in the architecture document as the
change needed to make the image environment-configurable.""")

A("""Containerisation helps this project in three concrete ways. First,
reproducibility: the Dockerfile pins a JDK 17 image and compiles the same
source, so the demo runs identically on a student's laptop and on a cloud
host, with no differences in Java version, classpath or file layout - the
classic 'it worked on my machine' failure disappears, and a marker can
reproduce the exact result from the image. Second, packaging: the code,
the web UI and the data layout ship as one immutable image per version, so
the submitted artefact is the runnable system, not just source files that
may or may not compile in the marker's environment. Third, isolation and
limits: the optimizer is CPU-bound on large batches, so running it in its
own container lets the host cap its CPU and memory without affecting the
web UI, and lets it be restarted independently if a batch fails. The
prototype's zero-dependency design makes the image small: a JDK build stage
and a JRE run stage, with no downloaded libraries to go stale.""")

A("""Configuration/scalability concerns: (1) Environment-based configuration -
port, data directory and trip-time ceiling must come from environment
variables, not constants, so one image can run in development, staging and
production; today they are documented constants, which is acceptable for a
prototype but is the first change before a real deployment. (2) Statelessness
and shared storage - the API currently holds the optimized plan in memory
after one run, so adding a second replica would require sticky sessions and
a restart would lose the plan; the plan must move to shared storage (object
store or database) before horizontal scaling is real. (3) Optimizer scaling
and storage growth - scale the optimizer by one replica per batch (or per
hub) with a queue for concurrent batches, rather than by threads sharing one
in-memory plan; and replace CSV files with a database indexed on Order_ID,
hub and vehicle once order volumes grow, since the current 1,800-order plan
already produces 527 trip rows and 1,800 allocation rows.""")

# ---------- Activity 12 ----------
A("""Summary: LogiSmart's problem was order-by-order planning that repeated
hub-to-zone travel: 1,800 orders, 77,598.98 km planned, 67.9% on time. The
solution is a Java prototype (zero dependencies) that validates all 1,800
orders (0 errors; 5 Maintenance vehicles excluded), allocates them from a
priority queue (High first) by best-fit insertion into grouped trips of the
same hub, vehicle type and compatible window, sequences each trip's zones
nearest-neighbour using Dijkstra shortest paths, and assigns trips to the
least-loaded available vehicle at the hub. Result: 527 trips, 100% allocation,
45,469.87 km (-41.40%), Rs 4,48,623.06 (-43.19%), mean utilisation 91.85%.
What did not improve, honestly: no delay/on-time improvement is claimed
(no departure-time data), and the plan is a multi-shift batch, not a single
shift (see limitations). The web dashboard, the full trip/allocation CSVs,
the test suite (19 checks, 0 failures) and the cloud-native design are all
part of the submission.""")

A("""Project evidence prepared: (1) This completed Workbook
(MSDS-MINOR-OPT-001). (2) Source code / project repository export: the full
project folder (src/, web/, data/, docs/, Dockerfile, docker-compose.yml,
README.md), runnable with javac/java and no dependencies. (3) Working
prototype screenshots / demonstration evidence: screenshots appended to this
workbook and stored in evidence/screenshots/, plus evidence/
run-evidence.txt (console output of the verified run). (4) Optimization result
comparison: outputs/optimized_trips.csv (527 trips), outputs/order_allocation.csv
(1,800 orders, each exactly once) and docs/RESULTS.md (baseline, optimized and
segment tables). (5) Testing evidence: evidence/test-evidence.txt (TC-01 to
TC-13, 19 checks, 0 failures) and the test source LogiSmartTests.java.
(6) Cloud-native architecture/design evidence: docs/ARCHITECTURE.md,
Dockerfile and docker-compose.yml. Source code, CSV results and logs are
referenced but not embedded in this workbook.""")

A("""Limitations: (1) Multi-shift batch, not a single shift - total optimized trip
time is 1,14,506 minutes against 47 available vehicles x 480 minutes (22,560
minutes per shift), i.e. a lower bound of about 5.1 fleet-shifts; the highest assigned
shift is 16. The dataset has no delivery date, so a single-shift
claim would be false. (2) Travel time assumes a flat 30 km/h (2 min/km, fitted
at ~1.91 min/km from the supplied estimates) with no traffic, road closures,
driver breaks or loading/unloading variation beyond service time. (3) Vehicle
type is matched exactly, windows are grouping constraints rather than
time-feasibility checks against departure times, and nearest-neighbour routing
is a heuristic, not a proven optimum. Future enhancements: (1) Allow upgrading
a small order to a larger vehicle when it demonstrably saves distance, with a
capacity-reservation rule so heavy orders are not crowded out. (2) Add real
departure times and time-window feasibility, so delay and on-time rate can be
modelled and claimed rather than only observed at baseline. (3) Replace CSVs
with a database, add live traffic/GPS re-routing, and split the API and
optimizer into separate containers behind a queue, as designed in Activity 11.""")


def set_paragraph_text(para, text):
    """Replace a paragraph's content with multi-line text (real line breaks)."""
    para.clear()
    lines = text.split("\n")
    for i, line in enumerate(lines):
        if line:
            para.add_run(line)
        if i < len(lines) - 1:
            para.add_run().add_break()


def append_screenshots(doc):
    doc.add_page_break()
    doc.add_heading("Prototype screenshots", level=1)
    doc.add_heading("Dashboard and KPI comparison", level=2)
    doc.add_picture(str(Path("evidence", "screenshots", "01-dashboard.png")), width=Inches(6.8))
    doc.add_page_break()
    doc.add_heading("North Hub trip filter", level=2)
    doc.add_picture(str(Path("evidence", "screenshots", "02-trips-north-hub.png")), width=Inches(6.8))


def main():
    import sys
    src = sys.argv[1] if len(sys.argv) > 1 else "workbook-original.docx"
    out = sys.argv[2] if len(sys.argv) > 2 else "workbook/Completed_Workbook_Saidul_Choudhury.docx"
    doc = Document(src)
    paras = doc.paragraphs

    for p in paras:
        t = p.text.strip()
        if t.startswith("Student Name:"):
            set_paragraph_text(p, "Student Name: Saidul Choudhury")
        elif t.startswith("Enrolment Number:"):
            set_paragraph_text(p, "Enrolment Number: CUOL1098134")
        elif t.startswith("Program / Batch:"):
            set_paragraph_text(p, "Program / Batch: M.Sc (Data Science)-V2 July_2025")
        elif t.startswith("Date:"):
            set_paragraph_text(p, "Date: 28th Dec 2026")

    for p in paras:
        if p.text.startswith("This project is based on a realistic"):
            p.insert_paragraph_before(
                "Validation update: Shift assignment now respects each vehicle's working "
                "limit, invalid hubs are reported and excluded, and orders without an "
                "available vehicle are unallocated. All 19 checks pass. Dates and delivery "
                "window feasibility are not modelled; this is not a complete dispatch schedule.")
            break

    anchors = [p for p in paras if p.text.strip() == "Student Research / Development Space"]
    print(f"Found {len(anchors)} answer spaces; answers supplied: {len(ANSWERS)}")
    assert len(anchors) == len(ANSWERS), "Answer count must match the workbook's question count"

    for anchor, answer in zip(anchors, ANSWERS):
        # Find underscore-only paragraphs following the anchor (the blank writing lines).
        parent = anchor._element.getparent()
        idx = list(parent).index(anchor._element)
        blanks = []
        j = idx + 1
        while j < len(parent):
            el = parent[j]
            if el.tag.endswith("}p"):
                from docx.text.paragraph import Paragraph
                txt = Paragraph(el, doc).text.strip()
                if txt and set(txt) <= set("_ "):
                    blanks.append(el)
                    j += 1
                    continue
            break
        if blanks:
            from docx.text.paragraph import Paragraph
            set_paragraph_text(Paragraph(blanks[0], doc), answer)
            for el in blanks[1:]:
                parent.remove(el)
        else:
            # No blank lines: insert a new paragraph after the anchor.
            from docx.oxml import OxmlElement
            from docx.oxml.ns import qn
            new_p = OxmlElement("w:p")
            anchor._element.addnext(new_p)
            from docx.text.paragraph import Paragraph
            set_paragraph_text(Paragraph(new_p, doc), answer)

    # Submission evidence table: fill the 'Student Reference / File Name' column.
    refs = {
        "Completed Student Project Workbook": "workbook/Completed_Workbook_Saidul_Choudhury.docx",
        "Source code / project repository export": "LogiSmart project folder (src/, web/, data/, docs/, Dockerfile, docker-compose.yml)",
        "Working prototype screenshots or demonstration evidence": "Screenshots appended to workbook; evidence/run-evidence.txt (external)",
        "Optimization result comparison": "outputs/optimized_trips.csv, outputs/order_allocation.csv, docs/RESULTS.md",
        "Testing evidence": "evidence/test-evidence.txt + src/com/logismart/LogiSmartTests.java",
        "Cloud-native architecture/design evidence": "docs/ARCHITECTURE.md, Dockerfile, docker-compose.yml",
    }
    for table in doc.tables:
        for row in table.rows:
            cells = [c.text.strip() for c in row.cells]
            if len(cells) >= 3 and cells[0] in refs:
                set_paragraph_text(row.cells[2].paragraphs[0], refs[cells[0]])

    # Results annex appended after the original content.
    doc.add_heading("Results Annex (appended evidence - figures from the verified Java run)", level=1)
    doc.add_paragraph(
        "Baseline: 77,598.98 km; Rs 7,89,636.39; on-time 67.89% (1,222 / 1,800); average delay 8.76 minutes. "
        "Optimized: 527 trips; 45,469.87 km (-41.40%); Rs 4,48,623.06 (-43.19%); allocation 100.0% (1,800 / 1,800); "
        "mean trip utilisation 91.85%; total trip time 1,14,506 minutes. Validation: 1,800 valid orders, "
        "0 errors, 5 warnings (VEH-013, VEH-014, VEH-032, VEH-041, VEH-049 in Maintenance). "
        "Tests: TC-01 to TC-13, 19 checks, 0 failures. Full trip and allocation tables are in "
        "outputs/optimized_trips.csv and outputs/order_allocation.csv; the first 10 trips are listed below.")
    table = doc.add_table(rows=1, cols=7)
    table.style = "Table Grid"
    hdr = ["Trip", "Hub", "Vehicle", "Orders", "Route", "Distance (km)", "Cost (Rs)"]
    for i, h in enumerate(hdr):
        table.rows[0].cells[i].text = h
    import csv
    with open("outputs/optimized_trips.csv", newline="") as f:
        for n, row in enumerate(csv.DictReader(f)):
            if n >= 10:
                break
            cells = table.add_row().cells
            cells[0].text = row["Trip_ID"]
            cells[1].text = row["Hub"]
            cells[2].text = f"{row['Assigned_Vehicle']} ({row['Vehicle_Type']})"
            cells[3].text = row["Orders"]
            cells[4].text = row["Route"]
            cells[5].text = row["Distance_Km"]
            cells[6].text = row["Cost_INR"]
    doc.add_paragraph(
        "No optimized on-time rate is claimed, for the reason given in "
        "Activities 5 and 9 (no departure-time data is supplied).")

    append_screenshots(doc)

    import os
    os.makedirs(os.path.dirname(out), exist_ok=True)
    doc.save(out)
    print(f"Saved {out}")


if __name__ == "__main__":
    main()
