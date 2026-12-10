# Workflow Patterns in JaDES

JaDES implements the catalogue of [workflow patterns](http://www.workflowpatterns.com)
by van der Aalst & ter Hofstede (WFP).
All the examples use the current API of the framework.

> **Known issue ([P-58](../pending.md))**: today the elements never get the resources they
> request, so these models compile and run but serve nobody. The patterns are still the
> way to build the models.

---

## Common setup

The examples assume these imports and this helper, which generates one element every
`period` time units from 0 until `end`:

```java
import es.ull.simulation.condition.ElementTypeCondition;
import es.ull.simulation.condition.PercentageCondition;
import es.ull.simulation.functions.TimeFunctionFactory;
import es.ull.simulation.inforeceiver.StdInfoListener;
import es.ull.simulation.model.*;
import es.ull.simulation.model.flow.*;

static SimulationPeriodicCycle every(TimeUnit unit, double period, long end) {
    return new SimulationPeriodicCycle(unit, new TimeStamp(unit, 0),
        TimeFunctionFactory.getInstance("ConstantVariate", period), new TimeStamp(unit, end));
}
```

Each resource is available for a block of time every day, from minute 0:
`SimulationPeriodicCycle.newDailyCycle(unit, 0)` plus `withDuration(cycle, length)`.

---

## WFP-01: Sequence

Activities in strict order: A → B → C

```java
final TimeUnit unit = TimeUnit.MINUTE;
final Simulation sim = new Simulation(0, "WFP-01 Sequence", unit);

final ElementType et = new ElementType(sim, "Element");
final ResourceType rt = new ResourceType(sim, "Worker");

final SimulationPeriodicCycle c = SimulationPeriodicCycle.newDailyCycle(unit, 0);
new Resource(sim, "W-1")
    .newTimeTableOrCancelEntriesAdder(rt).withDuration(c, 100).addTimeTableEntry();

final WorkGroup wg = new WorkGroup(sim, rt, 1);

final ActivityFlow actA = new ActivityFlow(sim, "Activity A");
actA.newWorkGroupAdder(wg).withDelay(5).add();

final ActivityFlow actB = new ActivityFlow(sim, "Activity B");
actB.newWorkGroupAdder(wg).withDelay(3).add();

final ActivityFlow actC = new ActivityFlow(sim, "Activity C");
actC.newWorkGroupAdder(wg).withDelay(4).add();

// WFP-01: plain chaining
actA.link(actB);
actB.link(actC);

new TimeDrivenElementGenerator(sim, 1, et, actA, every(unit, 20, 100));
sim.registerListener(new StdInfoListener());
sim.run(0, 100);
// Total time per element: A(5) + B(3) + C(4) = 12 min
```

---

## WFP-02: Parallel Split + WFP-03: Synchronization

A parallel split followed by a synchronization barrier.

```java
final TimeUnit unit = TimeUnit.MINUTE;
final Simulation sim = new Simulation(0, "WFP-02/03 Parallel", unit);

final ElementType et = new ElementType(sim, "Element");
final ResourceType rt = new ResourceType(sim, "Worker");

final SimulationPeriodicCycle c = SimulationPeriodicCycle.newDailyCycle(unit, 0);
// 2 workers, so that B and C can run in parallel
for (int i = 1; i <= 2; i++) {
    new Resource(sim, "W-" + i)
        .newTimeTableOrCancelEntriesAdder(rt).withDuration(c, 200).addTimeTableEntry();
}
final WorkGroup wg = new WorkGroup(sim, rt, 1);

final ActivityFlow actB = new ActivityFlow(sim, "Branch B");
actB.newWorkGroupAdder(wg).withDelay(5).add();

final ActivityFlow actC = new ActivityFlow(sim, "Branch C");
actC.newWorkGroupAdder(wg).withDelay(8).add();

final ActivityFlow actD = new ActivityFlow(sim, "After Sync");
actD.newWorkGroupAdder(wg).withDelay(2).add();

// WFP-02: ParallelFlow splits into B and C at the same time
final ParallelFlow parallel = new ParallelFlow(sim);
parallel.link(actB);
parallel.link(actC);

// WFP-03: SynchronizationFlow waits until BOTH branches finish
final SynchronizationFlow sync = new SynchronizationFlow(sim);
actB.link(sync);
actC.link(sync);
sync.link(actD);

new TimeDrivenElementGenerator(sim, 1, et, parallel, every(unit, 30, 200));
sim.registerListener(new StdInfoListener());
sim.run(0, 200);
// Parallel time: max(B = 5, C = 8) = 8 min; total = 8 + 2 = 10 min
```

> **Note**: there are no `ForkFlow` or `JoinFlow` classes: use `ParallelFlow` and
> `SynchronizationFlow` (a subclass of `ANDJoinFlow`).

---

## WFP-04: Exclusive Choice

Exactly one branch is taken, chosen by a condition.

```java
final TimeUnit unit = TimeUnit.MINUTE;
final Simulation sim = new Simulation(0, "WFP-04 Exclusive Choice", unit);

final ElementType urgentType  = new ElementType(sim, "Urgent");
final ElementType regularType = new ElementType(sim, "Regular");

final ResourceType rt = new ResourceType(sim, "Doctor");
final SimulationPeriodicCycle c = SimulationPeriodicCycle.newDailyCycle(unit, 0);
new Resource(sim, "Dr. Smith")
    .newTimeTableOrCancelEntriesAdder(rt).withDuration(c, 480).addTimeTableEntry();
final WorkGroup wg = new WorkGroup(sim, rt, 1);

final ActivityFlow urgentService = new ActivityFlow(sim, "Urgent Service");
urgentService.newWorkGroupAdder(wg).withDelay(10).add();

final ActivityFlow regularService = new ActivityFlow(sim, "Regular Service");
regularService.newWorkGroupAdder(wg).withDelay(20).add();

// WFP-04: ExclusiveChoiceFlow takes the first branch whose condition holds;
// a branch linked without a condition always holds
final ExclusiveChoiceFlow choice = new ExclusiveChoiceFlow(sim);
choice.link(urgentService, new ElementTypeCondition(urgentType));
choice.link(regularService);

new TimeDrivenElementGenerator(sim, 1, urgentType,  choice, every(unit, 15, 480));
new TimeDrivenElementGenerator(sim, 1, regularType, choice, every(unit, 12, 480));

sim.registerListener(new StdInfoListener());
sim.run(0, 480);
```

Other conditions live in `es.ull.simulation.condition`: `PercentageCondition`,
`AndCondition`, `OrCondition`, `NotCondition`, …

---

## WFP-05: Simple Merge

Several branches meet at a common point without synchronization.

```java
final TimeUnit unit = TimeUnit.MINUTE;
final Simulation sim = new Simulation(0, "WFP-05 Simple Merge", unit);

final ElementType typeA = new ElementType(sim, "Type-A");
final ElementType typeB = new ElementType(sim, "Type-B");

final ResourceType rt = new ResourceType(sim, "Processor");
final SimulationPeriodicCycle c = SimulationPeriodicCycle.newDailyCycle(unit, 0);
new Resource(sim, "CPU-1")
    .newTimeTableOrCancelEntriesAdder(rt).withDuration(c, 200).addTimeTableEntry();
final WorkGroup wg = new WorkGroup(sim, rt, 1);

final ActivityFlow pathA = new ActivityFlow(sim, "Path A");
pathA.newWorkGroupAdder(wg).withDelay(3).add();

final ActivityFlow pathB = new ActivityFlow(sim, "Path B");
pathB.newWorkGroupAdder(wg).withDelay(7).add();

final ActivityFlow shared = new ActivityFlow(sim, "Shared Step");
shared.newWorkGroupAdder(wg).withDelay(2).add();

// WFP-05: each branch continues on its own, without waiting for the others
final SimpleMergeFlow merge = new SimpleMergeFlow(sim);
pathA.link(merge);
pathB.link(merge);
merge.link(shared);

new TimeDrivenElementGenerator(sim, 1, typeA, pathA, every(unit, 20, 200));
new TimeDrivenElementGenerator(sim, 1, typeB, pathB, every(unit, 25, 200));

sim.registerListener(new StdInfoListener());
sim.run(0, 200);
```

Linking both branches straight to `shared` behaves the same way.

---

## WFP-21: Structured Loop

A block repeats until an exit condition holds.

```java
final TimeUnit unit = TimeUnit.MINUTE;
final Simulation sim = new Simulation(0, "WFP-21 Do-While", unit);

final ElementType et = new ElementType(sim, "Patient");
final ResourceType rt = new ResourceType(sim, "Nurse");
final SimulationPeriodicCycle c = SimulationPeriodicCycle.newDailyCycle(unit, 0);
new Resource(sim, "Nurse-1")
    .newTimeTableOrCancelEntriesAdder(rt).withDuration(c, 1440).addTimeTableEntry();
final WorkGroup wg = new WorkGroup(sim, rt, 1);

// A treatment that can be repeated several times
final ActivityFlow treatment = new ActivityFlow(sim, "Treatment Round");
treatment.newWorkGroupAdder(wg).withDelay(60).add();

// Evaluation after each round
final ActivityFlow evaluation = new ActivityFlow(sim, "Evaluation");
evaluation.newWorkGroupAdder(wg).withDelay(10).add();
treatment.link(evaluation);

// WFP-21: DoWhileFlow runs { treatment → evaluation } and repeats it while the
// condition holds: 60 % of the time, so the patient leaves with p = 0.40 after
// each round (2.5 rounds on average)
final DoWhileFlow loop = new DoWhileFlow(sim, treatment, evaluation,
    new PercentageCondition<ElementInstance>(60));

final ActivityFlow discharge = new ActivityFlow(sim, "Discharge");
discharge.newWorkGroupAdder(wg).withDelay(5).add();
loop.link(discharge);  // what comes after the loop

new TimeDrivenElementGenerator(sim, 1, et, loop, every(unit, 120, 1440));
sim.registerListener(new StdInfoListener());
sim.run(0, 1440);
```

---

## Summary table

| WFP pattern | Description | JaDES class | Notes |
|-------------|-------------|-------------|-------|
| WFP-01 | Sequence | `flow.link(next)` | Direct chaining |
| WFP-02 | Parallel Split | `ParallelFlow` | |
| WFP-03 | Synchronization | `SynchronizationFlow` | Waits for every branch |
| WFP-04 | Exclusive Choice | `ExclusiveChoiceFlow` | `link(flow, condition)` |
| WFP-05 | Simple Merge | `SimpleMergeFlow` | No barrier |
| WFP-21 | Structured Loop | `DoWhileFlow` | Repeats while the condition holds |

---

## Full case studies

The `jades-examples` module combines these patterns in realistic scenarios:

- **Emergency department** → WFP-04 (`ExclusiveChoiceFlow` after the consultation)
- **ICU** → WFP-02 + WFP-03 + WFP-21 (parallel assessments and a treatment loop)

See [`jades-examples/README.md`](../../jades-examples/README.md) for the full models,
with their formal metrics.

---

## Next steps

- [Basic simulation](basic-simulation.md): a single server, step by step
- [Getting started](../guides/getting-started.md): installation and first steps
- [Architecture](../architecture/overview.md): overview of the framework
