# Getting Started with JaDES

## 📋 Prerequisites

- **Java**: 25 ([ADR-011](../adr/adr-011-java-25.md))
- **Maven**: 3.8 or later
- **IDE**: IntelliJ IDEA, Eclipse or VS Code (optional)

## 🚀 Installation

### Option 1: Maven dependency (local install)

Clone the repository and install it in your local Maven repository:

```bash
git clone https://github.com/JaDES-ULL/JaDES.git
cd JaDES
mvn clean install -DskipTests
```

Then add the dependency to your `pom.xml`:

```xml
<dependency>
    <groupId>io.github.jades-ull.jades</groupId>
    <artifactId>jades-core</artifactId>
    <version>1.0.0</version>
</dependency>
```

If you need the built-in probability distributions, add this one too:

```xml
<dependency>
    <groupId>io.github.jades-ull.jades</groupId>
    <artifactId>jades-random</artifactId>
    <version>1.0.0</version>
</dependency>
```

### Option 2: Build from source (all in one)

```bash
# Clone the repository
git clone https://github.com/JaDES-ULL/JaDES.git
cd JaDES

# Build and install locally (with tests)
mvn clean install

# Without tests, for a quick install
mvn clean install -DskipTests
```

## 📝 Your first simulation

### Example: a simple service queue

The unit of work in JaDES is the `ActivityFlow`. It bundles the request for
resources, the service time and the release of the resources in one object.

```java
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

public class SimpleQueueExample {
    public static void main(String[] args) {
        final TimeUnit unit = TimeUnit.MINUTE;

        // 1. Create the simulation (time unit: minutes)
        final Simulation sim = new Simulation(0, "Queue Example", unit);

        // 2. Define the resource type (e.g. "Server")
        final ResourceType serverType = new ResourceType(sim, "Server Type");

        // 3. Create the resource and its availability: 100 minutes a day, from minute 0
        final SimulationPeriodicCycle dailyCycle = SimulationPeriodicCycle.newDailyCycle(unit, 0);
        new Resource(sim, "Server 1")
            .newTimeTableOrCancelEntriesAdder(serverType)
            .withDuration(dailyCycle, 100)
            .addTimeTableEntry();

        // 4. Define the element type (e.g. "Customer")
        final ElementType customerType = new ElementType(sim, "Customer");

        // 5. Create the activity and its work group
        //    ActivityFlow handles request + service + release
        final ActivityFlow service = new ActivityFlow(sim, "Service");
        service.newWorkGroupAdder(new WorkGroup(sim, serverType, 1)) // 1 server
               .withDelay(5)                                          // 5 minutes
               .add();

        // 6. Generate one customer every 10 minutes during 100 minutes
        final SimulationPeriodicCycle arrivals = new SimulationPeriodicCycle(unit,
            new TimeStamp(unit, 0),
            TimeFunctionFactory.getInstance("ConstantVariate", 10.0),
            new TimeStamp(unit, 100));
        new TimeDrivenElementGenerator(sim, 1, customerType, service, arrivals);

        // 7. Register a listener to see the events
        sim.registerListener(new StdInfoListener());

        // 8. Run the simulation (t = 0 to 100 minutes)
        sim.run(0, 100);
    }
}
```

[EmergencyDeptModel](../../jades-examples/src/main/java/es/ull/simulation/examples/emergency/EmergencyDeptModel.java)
is a complete model built the same way.

## 🔍 Key concepts

### 1. The Simulation object
```java
// With an explicit time unit
Simulation sim = new Simulation(int id, String description, TimeUnit unit);

// With the default time unit (minutes)
Simulation sim = new Simulation(int id, String description);
```
- **id**: unique identifier (usually 0, or the replication index)
- **description**: descriptive name
- **unit**: `TimeUnit.SECOND`, `MINUTE`, `HOUR`, `DAY`, …

The simulation runs with:
```java
sim.run(long startTs, long endTs);   // or run(TimeStamp, TimeStamp), run(long endTs)
```

### 2. Resources
```java
ResourceType rt = new ResourceType(sim, "Doctor");
new Resource(sim, "Dr. Smith")
    .newTimeTableOrCancelEntriesAdder(rt)
    .withDuration(cycle, durationInTimeUnits)
    .addTimeTableEntry();
```
- `ResourceType`: a category (e.g. "Physician")
- `Resource`: a concrete instance (e.g. "Dr. Smith")
- The availability is defined with a `SimulationPeriodicCycle` and `addTimeTableEntry()`

### 3. Elements
```java
ElementType et = new ElementType(sim, "Patient");
```
- Entities that move through the simulation
- They can be customers, patients, jobs, orders, etc.

### 4. ActivityFlow: the central unit of work
```java
ActivityFlow act = new ActivityFlow(sim, "Consultation");
WorkGroup wg = new WorkGroup(sim, doctorType, 1);
act.newWorkGroupAdder(wg)
   .withDelay(15)  // 15 minutes of service
   .add();
act.link(nextFlow);  // chain to the next activity
```
`withDelay` takes a constant (`long`) or an `AbstractTimeFunction`, such as
`TimeFunctionFactory.getInstance("UniformVariate", 8.0, 15.0)`.

Internally, an `ActivityFlow`:
1. Requests the resources of the `WorkGroup`
2. Waits for the service time
3. Releases the resources

### 5. Element generators
```java
// Arrivals every 8 minutes (constant)
SimulationPeriodicCycle every8 = new SimulationPeriodicCycle(unit, new TimeStamp(unit, 0),
    TimeFunctionFactory.getInstance("ConstantVariate", 8.0), new TimeStamp(unit, endTs));
new TimeDrivenElementGenerator(sim, 1, et, firstFlow, every8);

// Exponential inter-arrival times (mean 10 minutes)
SimulationPeriodicCycle poisson = new SimulationPeriodicCycle(unit, new TimeStamp(unit, 0),
    TimeFunctionFactory.getInstance("ExponentialVariate", 10.0), new TimeStamp(unit, endTs));
new TimeDrivenElementGenerator(sim, 1, et, firstFlow, poisson);
```
The cycle sets when elements arrive; the second argument is how many arrive each time.

### 6. Listeners / observers
```java
sim.registerListener(new StdInfoListener());  // console output
```
They receive notifications of the events during the simulation.

## 🔀 Workflow patterns

JaDES implements van der Aalst's workflow patterns:

| Pattern | JaDES class | Description |
|---------|-------------|-------------|
| WFP-01 Sequence | `flow1.link(flow2)` | Run in order |
| WFP-02 Parallel Split | `ParallelFlow` | Parallel branching |
| WFP-03 Synchronization | `SynchronizationFlow` | Waits for all branches |
| WFP-04 Exclusive Choice | `ExclusiveChoiceFlow` | A single branch chosen by condition |
| WFP-05 Simple Merge | `SimpleMergeFlow` | Merge without waiting |
| WFP-21 Structured Loop | `DoWhileFlow` | Loop with an exit condition |

See [docs/examples/workflow-patterns.md](../examples/workflow-patterns.md) for the full code.

## 🏥 Reference examples

The `jades-examples` module contains two complete, tested health care simulations:

- **Emergency department** (`EmergencyDeptModel`): periodic arrivals + `ExclusiveChoiceFlow`
- **ICU** (`ICUModel`): `ParallelFlow` + `SynchronizationFlow` + `DoWhileFlow` + several replications

```bash
# Run an example (after mvn install)
mvn -pl jades-examples compile exec:java \
  -Dexec.mainClass=es.ull.simulation.examples.emergency.EmergencyDeptMain
```

See [`jades-examples/README.md`](../../jades-examples/README.md) for the full documentation.

## 🧪 Running the tests

```bash
# All tests
mvn test

# A single test class
mvn test -Dtest=TestName
```

The modules that enable JaCoCo write their coverage report to `target/site/jacoco/index.html`
during the test phase ([ADR-005](../adr/adr-005-jacoco-by-default.md)).

## 📊 Viewing the results

### Built-in listeners
- `StdInfoListener`: prints the events to the console
- `ProgressListener`: shows the progress of the simulation
- `CpuTimeView`: CPU time used

### Custom listener
```java
public class MyListener extends BasicListener {
    public MyListener() {
        super("My listener");
        addTargetInformation(ElementInfo.class);  // the information it wants to receive
    }

    @Override
    public void infoEmited(IPieceOfInformation info) {
        if (info instanceof ElementInfo ei) {
            System.out.println("Element " + ei.getElement().getIdentifier()
                + " event: " + ei.getType());
        }
    }
}

sim.registerListener(new MyListener());
```

## 🎯 Next steps

1. Explore the [examples](../examples/)
2. Read the [architecture overview](../architecture/overview.md)
3. Study the [workflow patterns](../examples/workflow-patterns.md)
4. See the health care examples in [`jades-examples/README.md`](../../jades-examples/README.md)

## ❓ Common problems

### Java version error
```
error: release version 25 not supported
```
**Solution**: install a JDK 25 or point `JAVA_HOME` to it

### The build fails
```bash
mvn clean install -U
```

### The tests fail
```bash
# Skip the tests temporarily to install
mvn install -DskipTests
# Then look into the failure
```

## 💬 Getting help

- [GitHub Issues](https://github.com/JaDES-ULL/JaDES/issues)
- [Discussions](https://github.com/JaDES-ULL/JaDES/discussions)
- See [CONTRIBUTING.md](../../CONTRIBUTING.md)
