# ADR 0003: Activity- & Speed-Aware Duty Cycling Bounded by a Mathematical Safety Ceiling

- **Status**: Accepted
- **Date**: 2026-12-11
- **Context**: Continuous high-accuracy GPS (`1–2 s`) drains battery unnecessarily on a 3-hour intercity coach ride, yet relaxing intervals purely on Activity Recognition (`STILL`) is unsafe in Dhaka: buses stuck in severe congestion repeatedly report `STILL` and then surge onto flyovers or highways toward a stop.
- **Options Considered**:
  1. **Static distance tiers only (`30 s / 10 s / 1.5 s`)**: Simple, but misses opportunities to relax when genuinely stationary 20 km out and lacks hysteresis against flapping near tier boundaries.
  2. **Activity-only gating (pause GPS on `STILL`)**: High risk of missed stops in stop-and-go Dhaka traffic.
  3. **Pure Kotlin `LocationPolicy` state machine with safety ceiling & hysteresis**: Uses `ACTIVITY_RECOGNITION` when granted (falling back cleanly to speed + distance if declined), never turns tracking off on `STILL`, requires 2 consecutive steps to downgrade precision (instant upgrade), and clamps `intervalMs <= maxSafeIntervalMs` assuming `100 km/h * 2` (`~55.56 m/s`) worst-case speed across `[d + R]`.
- **Decision**: Choose Option 3, proven by table-driven tests, 1,500-trial randomized property tests (`LocationPolicyTest`), and CSV trip replay (`SimulatedPolicyCsvReplayTest`).
- **Consequences**: `LocationPolicy` mathematically guarantees a bus cannot jump from outside the radius to past the far edge between two fixes; battery savings on physical devices await hardware verification per `docs/BATTERY_BENCHMARK.md` (`[MEASURE ME]`).
