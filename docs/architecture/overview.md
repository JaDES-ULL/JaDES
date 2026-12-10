# JaDES Architecture Overview

## 🏗️ High-level architecture

JaDES is a discrete-event simulation (DES) framework built on a multi-module
Maven architecture of six modules:

```
┌──────────────────────────────────────────────────────────────────────┐
│                         JaDES Framework v1.0                         │
├──────────────────────────────────────────────────────────────────────┤
│                                                                      │
│  ┌────────────────┐   depends on   ┌──────────────────┐              │
│  │  jades-core    │───────────────▶│   jades-utils    │              │
│  │                │                │                  │              │
│  │  Simulation    │                │  Functions       │              │
│  │  Engine        │                │  Cycles          │              │
│  │  Flows (WFP)   │                │  I/O             │              │
│  │  Resources     │                │  Ontology (OWL)  │              │
│  │  Elements      │                └──────────────────┘              │
│  └────────────────┘                         │                        │
│         │ depends on                        │ depends on             │
│         ▼                                   ▼                        │
│  ┌────────────────┐                ┌──────────────────┐              │
│  │  jades-api     │───────────────▶│  jades-random    │              │
│  │                │                │                  │              │
│  │  Interfaces    │                │  Random variates │              │
│  │  Contracts     │                │  (simkit.random) │              │
│  └────────────────┘                └──────────────────┘              │
│                                                                      │
│  ┌────────────────────────────────────────────────────────────────┐  │
│  │  jades-hta: health technology assessment on top of the core;   │  │
│  │  generates decision trees and DES models from OSDi             │  │
│  └────────────────────────────────────────────────────────────────┘  │
│  ┌────────────────────────────────────────────────────────────────┐  │
│  │  jades-examples  (not published to Maven Central)              │  │
│  │  Case 1: Emergency department (ExclusiveChoiceFlow)            │  │
│  │  Case 2: ICU (ParallelFlow + SynchronizationFlow + DoWhile)    │  │
│  └────────────────────────────────────────────────────────────────┘  │
│                                                                      │
└──────────────────────────────────────────────────────────────────────┘
```

---

## 📦 Modules

### jades-api
**Purpose**: public contracts and interfaces of the framework.

**Key components**:
- `ISimulation`: life cycle of the simulation
- `IFlow`, `IElement`, `IResource`: domain abstractions
- `ISimulationRegistry`, `IIdGenerator`: extension points (DIP)

**Why it exists**: it separates the contract (stable API) from the
implementation, so that alternative engines do not change user code.

---

### jades-core
**Purpose**: main simulation engine.

**Key components**:
- `model/`: domain models (`Simulation`, `Element`, `Resource`)
- `model/engine/`: event scheduler (`SimulationEngine`, `DiscreteEvent`)
- `model/flow/`: workflow patterns (WFP)
  - `ActivityFlow`: unit of work with resources
  - `ParallelFlow` / `SynchronizationFlow`: WFP-02/03
  - `ExclusiveChoiceFlow` / `SimpleMergeFlow`: WFP-04/05
  - `DoWhileFlow`: WFP-21
- `model/TimeDrivenElementGenerator`: generation of elements
- `condition/`: boolean conditions
- `info/`: notification of events
- `inforeceiver/`: listeners and observers

**Design patterns**:
- **Observer**: the `Info`/`InfoReceiver` system (`sim.registerListener(...)`)
- **Strategy**: implementations of `Flow`
- **Command**: execution of `DiscreteEvent`
- **DIP (Dependency Inversion)**: injection of `ISimulationRegistry` and `IIdGenerator`

---

### jades-utils
**Purpose**: reusable utilities independent of the simulation logic.

**Key components**:
- `functions/`: time functions (constant, linear, polynomial, random)
- `utils/cycle/`: time cycles (`PeriodicCycle`, etc.)
- `utils/`: general utilities (`Prioritizable`, `Statistics`, `ExcelTools`)
- `utils/concurrent/`: thread management
- `ontology/`: OWL support (heavy dependency, ~15 MB)
- `simkit/random/`: only `BetaLimitedVariate` remains; the rest moved to `jades-random`

---

### jades-random
**Purpose**: random variates, without dependencies on other JaDES modules.

**Key components**:
- The variates of the `simkit.random` package (`BernoulliVariate`, `BetaVariate`,
  `ExponentialVariate`, `NormalVariate`, `UniformVariate`, …)
- Usable from any project

**Why it exists**: it separates random number generation from the simulation
logic and replaces the Simkit dependency ([ADR-009](../adr/adr-009-jades-random-module.md)).

---

### jades-hta
**Purpose**: health technology assessment (HTA) on top of `jades-core`.

**Key components**:
- Patients, diseases, progressions, interventions and their payoffs, simulated as a DES
- `osdi/`: reading of the OSDi ontology and generation of decision trees (exported to Excel)
  and DES models from it

Its guide is [Claude.MD](../../Claude.MD), and the conventions of each generator are in
[docs/generators/](../generators/common.md).

---

### jades-examples *(not published to Maven Central)*
**Purpose**: reference case studies that show how to use the framework.

**Scenarios**:
1. **Emergency department** (`EmergencyDeptModel`): periodic arrivals and triage with
   `ExclusiveChoiceFlow`, an 8-hour shift, a single replication
2. **ICU** (`ICUModel`): parallel therapies with `ParallelFlow`/`SynchronizationFlow`,
   discharge conditioned with `DoWhileFlow`, a 7-day horizon, several replications

**Coverage**: 6 tests: smoke tests that run the experiments, and checks that the patients
are actually served (activity counts, discharges, utilisation).

---

## 🔄 Execution flow of a simulation

```
1. Create a Simulation
   ↓
2. Define ResourceType + Resource (with a timetable)
   ↓
3. Define ElementType
   ↓
4. Build the graph of ActivityFlows
   ↓
5. Connect a TimeDrivenElementGenerator to the initial flow
   ↓
6. sim.registerListener(...)  ← observers
   ↓
7. sim.run(startTime, endTime)
   ↓
8. SimulationEngine schedules DiscreteEvents
   ↓
9. Events change the state (seize / release / delay)
   ↓
10. Listeners receive notifications
    ↓
11. The simulation finishes; the listeners hold the results
```

---

## 🎯 Domain concepts

| Concept | Class | Description |
|----------|-------|-------------|
| **Simulation** | `Simulation` | Main orchestrator; manages time and entities |
| **Element** | `Element` + `ElementType` | Entities that go through the system |
| **Resource** | `Resource` + `ResourceType` | Resources with limited capacity |
| **Flow** | `ActivityFlow`, `ParallelFlow`, … | Behaviour of the elements (WFP) |
| **WorkGroup** | `WorkGroup` | Resources required by an activity |
| **SimulationEngine** | `SimulationEngine` | Event scheduler; advances time |

---

## 🧩 Workflow pattern support

JaDES implements the patterns of [workflowpatterns.com](http://www.workflowpatterns.com):

| Pattern | Class | Status |
|--------|-------|--------|
| WFP-01 Sequence | Chaining with `link()` | ✅ Implemented |
| WFP-02 Parallel Split | `ParallelFlow` | ✅ Implemented |
| WFP-03 Synchronization | `SynchronizationFlow` | ✅ Implemented |
| WFP-04 Exclusive Choice | `ExclusiveChoiceFlow` | ✅ Implemented |
| WFP-05 Simple Merge | `SimpleMergeFlow` | ✅ Implemented |
| WFP-21 Structured Loop | `DoWhileFlow` | ✅ Implemented |

---

## 🔌 Extension points

### Custom flow
Extend `AbstractSingleSuccessorFlow` (or `BasicFlow`), implement `request(ElementInstance)`
and `addPredecessor(IFlow)`, and call `next(ei)` to pass the element on.
`DelayFlow` is a short example.

### Custom listener
```java
public class MyListener extends BasicListener {
    public MyListener() {
        super("My listener");
        addTargetInformation(ElementInfo.class);  // the information it wants to receive
    }

    @Override
    public void infoEmited(IPieceOfInformation info) {
        // handle the events of the simulation
    }
}
sim.registerListener(new MyListener());
```

### Custom time function
```java
public class MyTimeFunction extends AbstractTimeFunction {
    @Override
    public double getValue(TimeFunctionParams params) {
        return /* your computation */;
    }

    @Override
    public void setParameters(Object... params) {
        // read the parameters of the function
    }
}
```

---

## 🚧 Known architectural issues

### 1. God object: `Simulation.java`
- **Problem**: 666 lines, too many responsibilities
- **Impact**: hard to test, maintain and extend
- **Proposed solution**: split into `SimulationCore`, `SimulationConfiguration`,
  `SimulationLifecycle` and `SimulationEventBus` (planned for v2.0). Other god classes
  of the core are P-57 in [pending.md](../pending.md).

### 2. Monolithic `jades-utils`
- **Problem**: I/O, mathematics, ontology and threading in one module
- **Impact**: heavy dependencies (~25 MB) for every user
- **Solution**: split into `jades-functions`, `jades-io` and `jades-ontology`
  ([ADR-008](../adr/adr-008-modularize-jades-utils.md))

### 3. Remains of `simkit/` in `jades-utils`
- **Problem**: `simkit.random.BetaLimitedVariate` is still in `jades-utils`, although the
  rest of the variates moved to `jades-random`
- **Solution**: move it to `jades-random` and remove the `simkit/random` package from `jades-utils`

---

## 📚 Further reading

- [Getting started](../guides/getting-started.md)
- [Workflow pattern examples](../examples/workflow-patterns.md)
- [Health care case studies](../../jades-examples/README.md)
- [Architecture decision records (ADR)](../adr/README.md)
- [Pending work](../pending.md)
- API documentation: generate the Javadoc with `mvn javadoc:javadoc`
