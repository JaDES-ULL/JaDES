# Example: basic server simulation

## Scenario

A single server serves customers who arrive at regular intervals.
Each service takes **5 minutes** and a customer arrives every **10 minutes**.

The simulation runs from $t = 0$ to $t = 100$ min, which produces **10 customers**.
Since $\rho = 5/10 = 0.5$, the server is never saturated.

---

## Full code

```java
package examples;

import es.ull.simulation.functions.TimeFunctionFactory;
import es.ull.simulation.inforeceiver.StdInfoListener;
import es.ull.simulation.model.ElementType;
import es.ull.simulation.model.Resource;
import es.ull.simulation.model.ResourceType;
import es.ull.simulation.model.Simulation;
import es.ull.simulation.model.SimulationPeriodicCycle;
import es.ull.simulation.model.TimeDrivenElementGenerator;
import es.ull.simulation.model.TimeStamp;
import es.ull.simulation.model.TimeUnit;
import es.ull.simulation.model.WorkGroup;
import es.ull.simulation.model.flow.ActivityFlow;

/**
 * Basic JaDES simulation: one server, periodic arrivals.
 *
 * Shows:
 *  - building a Simulation with a TimeUnit
 *  - a resource with a timetable (SimulationPeriodicCycle)
 *  - ActivityFlow: request + service + release in one object
 *  - TimeDrivenElementGenerator for the arrivals
 *  - sim.registerListener() to observe the events
 *  - sim.run(start, end) to bound the horizon
 */
public class BasicServerSimulation {

    public static void main(String[] args) {
        final TimeUnit unit = TimeUnit.MINUTE;

        // ── 1. Simulation ────────────────────────────────────────────────
        final Simulation sim = new Simulation(0, "Basic Server", unit);

        // ── 2. Resource type and instance with a timetable ───────────────
        final ResourceType serverType = new ResourceType(sim, "Server Type");

        // The server is available 100 minutes a day, from t = 0
        final SimulationPeriodicCycle available = SimulationPeriodicCycle.newDailyCycle(unit, 0);
        new Resource(sim, "Server-1")
            .newTimeTableOrCancelEntriesAdder(serverType)
            .withDuration(available, 100)
            .addTimeTableEntry();

        // ── 3. Element type ──────────────────────────────────────────────
        final ElementType customerType = new ElementType(sim, "Customer");

        // ── 4. Service activity (ActivityFlow bundles
        //       request + delay + release) ───────────────────────────────
        final ActivityFlow service = new ActivityFlow(sim, "Service");
        final WorkGroup wg = new WorkGroup(sim, serverType, 1);   // needs 1 server
        service.newWorkGroupAdder(wg)
               .withDelay(5)                                      // 5 min of service
               .add();

        // ── 5. Generator: 1 customer every 10 min until t = 100 ─────────
        final SimulationPeriodicCycle arrivals = new SimulationPeriodicCycle(unit,
            new TimeStamp(unit, 0),
            TimeFunctionFactory.getInstance("ConstantVariate", 10.0),
            new TimeStamp(unit, 100));
        new TimeDrivenElementGenerator(sim, 1, customerType, service, arrivals);

        // ── 6. Console listener ──────────────────────────────────────────
        sim.registerListener(new StdInfoListener());

        // ── 7. Run t = [0, 100] ──────────────────────────────────────────
        sim.run(0, 100);
    }
}
```

---

## Output

`StdInfoListener` prints one line per event: the time, the entity and the event.
Each customer seizes the server on arrival, holds it for 5 minutes and leaves:

```
0 Minutes	[SIM]	SIMULATION STARTS
0 Minutes	[E0]	ELEMENT START	ET: Customer
0 Minutes	[RES0]	RESOURCE START	Server-1
0 Minutes	[RES0]	ROLE ON	Server-1	RT: Server Type
0 Minutes	[E0]	REQUEST RESOURCES	ACT: Service
0 Minutes	[E0]	CAUGHT RESOURCE	[RES0]	Server-1	ROLE: Server Type	ACT: Service
0 Minutes	[E0]	ACQUIRE RESOURCES	ACT: Service	WG: WG1 [[RT0],1]
0 Minutes	[E0]	START DELAY	ACT: Service	WG: WG1 [[RT0],1]
5 Minutes	[E0]	END DELAY	ACT: Service	WG: WG1 [[RT0],1]
5 Minutes	[E0]	RELEASED RESOURCE	[RES0]	Server-1	ROLE: Server Type	ACT: Service
5 Minutes	[E0]	RELEASE RESOURCES	ACT: Service
5 Minutes	[E0]	ELEMENT FINISH	ET: Customer
10 Minutes	[E1]	ELEMENT START	ET: Customer
...
95 Minutes	[E9]	ELEMENT FINISH	ET: Customer
100 Minutes	[SIM]	SIMULATION ENDS
```

---

## Key concepts

### 1. `ActivityFlow`: the central unit of work

Earlier versions of JaDES used `RequestResourcesFlow`, `DelayFlow` and
`ReleaseResourcesFlow` separately, managed by an `ActivityManager`.
The current API merges them in **`ActivityFlow`**:

```java
ActivityFlow act = new ActivityFlow(sim, "Name");
WorkGroup wg = new WorkGroup(sim, resourceType, amount);
act.newWorkGroupAdder(wg)
   .withDelay(timeFunction)   // an AbstractTimeFunction or a constant long
   .add();
```

### 2. Resource timetables

Resources expose their availability through a timetable
associated with a cycle (`SimulationPeriodicCycle`):

```java
new Resource(sim, "Name")
    .newTimeTableOrCancelEntriesAdder(resourceType)
    .withDuration(cycle, durationInTimeUnits)
    .addTimeTableEntry();
```

### 3. Registering listeners

```java
sim.registerListener(listener);
```

### 4. Bounding the horizon

```java
sim.run(long startTs, long endTs);
```

Times are expressed in the `TimeUnit` given when the `Simulation` was built.

---

## Variations

### Several servers

```java
for (int i = 1; i <= 3; i++) {
    new Resource(sim, "Server-" + i)
        .newTimeTableOrCancelEntriesAdder(serverType)
        .withDuration(available, 100)
        .addTimeTableEntry();
}
// With 3 servers ρ = 5/(10·3) ≈ 0.17 → practically no queue
```

### Random service time

```java
// Exponential service with a mean of 5 min (a variate of jades-random)
service.newWorkGroupAdder(wg)
       .withDelay(TimeFunctionFactory.getInstance("ExponentialVariate", 5.0))
       .add();
```

### Random arrivals (Poisson process)

```java
// Exponential inter-arrival times with a mean of 10 min → λ = 6 customers/hour
final SimulationPeriodicCycle poissonArrivals = new SimulationPeriodicCycle(unit,
    new TimeStamp(unit, 0),
    TimeFunctionFactory.getInstance("ExponentialVariate", 10.0),
    new TimeStamp(unit, 100));
new TimeDrivenElementGenerator(sim, 1, customerType, service, poissonArrivals);
```

---

## Next steps

- [Workflow patterns](workflow-patterns.md): branching, synchronization, loops
- [Healthcare examples](../../jades-examples/README.md): full case studies
- [Architecture](../architecture/overview.md): overview of the framework
