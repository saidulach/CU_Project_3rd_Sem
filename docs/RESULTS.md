# Results — LogiSmart India (MSDS-MINOR-OPT-001)

All figures are from the verified Java run (`evidence/run-evidence.txt`).
Source data: 1,800 delivery orders, 52 vehicles, 12-node distance matrix
(Competitor_Beta_Dataset_for_Students.xlsx, converted to `data/*.csv`).

## Validation

| Check | Result |
| --- | --- |
| Orders read | 1,800 |
| Valid orders | 1,800 |
| Errors (duplicate ID, unknown hub/zone, bad weight/distance, unknown type) | 0 |
| Missing values in any field | 0 |
| Orders heavier than their required vehicle class | 0 |
| Vehicles available | 47 / 52 |
| Warnings | 5 Maintenance vehicles excluded: VEH-013, VEH-014, VEH-032, VEH-041, VEH-049 |

## Baseline (supplied plan)

| KPI | Value |
| --- | --- |
| Total planned distance, SUM(Existing_Planned_Distance_Km) | 77,598.98 km |
| Baseline cost, planned distance × required-type rate | Rs 7,89,636.39 |
| On-time rate (1,222 / 1,800) | 67.89% |
| At Risk / Delayed | 487 (27.06%) / 91 (5.06%) |
| Average delay (all orders) | 8.76 min (median 5.75 min) |
| Average delay: On Time / At Risk / Delayed | 3.01 / 18.75 / 32.45 min |
| Total estimated time, SUM(Existing_Estimated_Time_Min) | 1,76,138.6 min (sum over orders, not fleet time) |
| Total weight | 70,347.13 kg |

### Baseline by hub

| Hub | Orders | Baseline distance (km) | On-time | Avg delay (min) |
| --- | --- | --- | --- | --- |
| East Hub | 442 | 19,536.06 | 70.14% | 8.96 |
| North Hub | 444 | 19,182.91 | 67.34% | 8.85 |
| South Hub | 479 | 20,277.22 | 69.31% | 8.53 |
| West Hub | 435 | 18,602.79 | 64.60% | 8.72 |

### Baseline by priority / vehicle type

| Segment | Orders | On-time | Avg delay (min) |
| --- | --- | --- | --- |
| High | 392 | 69.39% | 8.81 |
| Medium | 863 | 67.79% | 8.51 |
| Low | 545 | 66.97% | 9.11 |
| Bike | 344 | 65.12% | 9.76 |
| Van | 1,406 | 68.42% | 8.53 |
| Mini Truck | 50 | 72.00% | 8.36 |

## Optimized plan (Java prototype)

| KPI | Value |
| --- | --- |
| Trips | 527 |
| Orders allocated | 1,800 / 1,800 (100.0%) |
| Unallocated | 0 |
| Optimized distance | 45,469.87 km |
| Distance saving vs supplied baseline | 32,129.11 km = **41.40%** |
| Optimized cost | Rs 4,48,623.06 |
| Cost saving vs supplied baseline | Rs 3,41,013.33 = **43.19%** |
| Mean trip utilisation (median) | 91.85% (95.7%) |
| Average orders / trip | 3.42 (min 1, max 8) |
| Average trip distance / time | 86.28 km / 217.3 min |
| Total trip time | 114,506 min |
| Single-drop matrix baseline (context) | 103,670.46 km, Rs 10,54,447.19 |
| Saving vs single-drop matrix baseline | 56.14% distance, 57.46% cost |

### Optimized by vehicle type

| Vehicle type | Trips | Orders | Distance (km) | Cost (Rs) |
| --- | --- | --- | --- | --- |
| Bike (18 kg, Rs 5.50/km) | 168 | 344 | 12,203.61 | 67,119.99 |
| Van (180 kg, Rs 11.00/km) | 332 | 1,406 | 31,189.68 | 3,43,086.48 |
| Mini Truck (500 kg, Rs 18.50/km) | 27 | 50 | 2,076.58 | 38,416.76 |

(By-type costs are rounded per trip in the CSV; the headline total Rs 4,48,623.06
is computed before rounding, so rounded parts may differ by under Rs 1.)

### Optimized by hub

| Hub | Trips | Orders | Distance (km) |
| --- | --- | --- | --- |
| East Hub | 128 | 442 | 11,298.21 |
| North Hub | 128 | 444 | 11,230.00 |
| South Hub | 139 | 479 | 11,810.50 |
| West Hub | 132 | 435 | 11,131.16 |

### Full-data verification of the output files

- `outputs/order_allocation.csv`: 1,800 rows, 1,800 unique Order_IDs (each order in exactly one trip).
- `outputs/optimized_trips.csv`: 527 trips, 0 trips over capacity, 0 trips over 300 minutes
  (maximum exactly 300.0 min), 0 trips assigned to a Maintenance vehicle.
- The 344 vehicle/shift groups all respect their vehicle's 480-minute limit.
- Trip-file distance sum = 45,469.87 km; the sum of individually rounded trip
  costs is Rs 4,48,623.23. The headline cost Rs 4,48,623.06 uses unrounded costs.
- An unknown-hub order is reported and excluded from calculations. If no vehicle
  is available, the affected orders are unallocated and savings are not reported.

## What is NOT claimed

- No optimized on-time rate or delay improvement: no departure times or traffic data
  are supplied, so a new delay figure would be invented.
- The plan is a multi-shift batch, not a single shift: 114,506 trip-minutes against
  47 available vehicles × 480 minutes = 22,560 minutes per fleet-shift, i.e. about
  5.1 fleet-shifts as a lower bound. Per-vehicle pools are small (e.g. 4 available
  East Hub Vans); the highest shift number is 16. A trip starts a new shift when
  it does not fit in the remaining working minutes. Dates, departure times and
  delivery-window feasibility are not modelled.
- Distance sources differ and are disclosed: baseline uses supplied planned
  distances (on average 25.1% above per-order direct distances, which are 19.6%
  above matrix distances). The optimized figure includes the return leg to the
  hub; the supplied baseline does not. The headline comparison is not like-for-like.
