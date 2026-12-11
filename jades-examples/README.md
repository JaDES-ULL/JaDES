# JaDES Examples: Healthcare Simulation Case Studies

> **Reproducible companion material** for the JaDES discrete-event simulation framework.
> This module is **not published to Maven Central**; it is provided as executable documentation and as a continuous integration check.

> **Note on the ICU model**: with the parameters of Table 3 the ICU is overloaded on purpose (the
> nurses and intensivists receive more work than they can do on duty), so its queues grow during
> the whole horizon. See Section 4.5.

---

## Abstract

This module provides two reference implementations of healthcare facility models built with the JaDES (*Java Discrete-Event Simulation*) framework. The models serve two purposes: (i) to show the correct use of the JaDES API through workflow patterns of increasing complexity, and (ii) to act as executable regression tests run on every continuous integration cycle. Both models rest on the discrete-event simulation (DES) paradigm [Banks et al., 2010] and use workflow patterns formally catalogued by van der Aalst et al. [2003].

---

## 1. Theoretical background

### 1.1 Discrete-event simulation

A discrete-event simulation system is characterised by a state vector $\mathbf{S}(t)$ that changes only at a countable set of instants, the *event times* $\{t_1, t_2, \ldots\}$. Between consecutive events the state of the system stays constant [Law, 2015]. Formally, a DES model can be written as the tuple

$$\mathcal{M} = \langle S,\; E,\; X,\; \delta,\; \lambda,\; s_0 \rangle$$

where $S$ is the state space, $E$ the set of events, $X$ the space of input trajectories, $\delta : S \times X \to S$ the state transition function, $\lambda : S \to Y$ the output function and $s_0$ the initial state [Zeigler et al., 2000].

Healthcare systems are a canonical application domain for DES [Günal & Pidd, 2010]: patient pathways are naturally represented as sequences of activities with resource constraints, stochastic service times and arrival processes that are often well approximated by Poisson or Erlang distributions.

### 1.2 The JaDES framework

JaDES models a system as a set of *elements* (entities) that go through a directed *flow* graph while they consume *resources*. The execution semantics follow the *activity-scanning* view [Pidd, 2004]: at each simulated instant the engine evaluates the pending resource requests and grants them according to the configured work groups. Stochastic behaviour comes from interchangeable time functions (`AbstractTimeFunction`) backed by the random variates of the `jades-random` module, derived from the SimKit library [Buss, 2002].

### 1.3 Workflow patterns

The control structures used in both models correspond to patterns of the reference *Workflow Patterns* catalogue [van der Aalst et al., 2003; Russell et al., 2006]. Table 1 maps each pattern to its JaDES class.

**Table 1.** Workflow patterns used in the case studies.

| WFP id | Pattern name | JaDES class | Case study |
|--------|--------------|-------------|------------|
| WFP-1  | Sequence | `ActivityFlow.link()` | 1 and 2 |
| WFP-4  | Exclusive choice | `ExclusiveChoiceFlow` | 1 |
| WFP-2  | Parallel split | `ParallelFlow` | 2 |
| WFP-3  | Synchronization | `SynchronizationFlow` | 2 |
| WFP-21 | Structured loop (do-while) | `DoWhileFlow` | 2 |

---

## 2. Output metrics

Let $n$ be the number of patients processed in a replication of length $T$. The listener classes compute the following performance indicators, and the experiment entry points report them.

**Waiting time** $W_q^{(a)}$ for activity $a$: the interval between the resource request event and the resource acquisition event:

$$W_q^{(a)} = \frac{1}{n_a} \sum_{i=1}^{n_a} \left( t_{\mathrm{acq},i}^{(a)} - t_{\mathrm{req},i}^{(a)} \right)$$

**Sojourn time** $W$: the total time each element stays in the system, from its creation to its removal:

$$W = \frac{1}{n} \sum_{i=1}^{n} \left( t_{\mathrm{end},i} - t_{\mathrm{start},i} \right)$$

**Resource utilisation** $\rho^{(r)}$ for resource type $r$ with $c_r$ units:

$$\rho^{(r)} = \frac{\displaystyle\sum_{j=1}^{c_r} b_j^{(r)}}{\displaystyle\sum_{j=1}^{c_r} a_j^{(r)}}$$

where $b_j^{(r)}$ is the total busy time of unit $j$ and $a_j^{(r)}$ its time on duty (between the ROLE ON and ROLE OFF events). When every unit is on duty during the whole horizon $T$, the denominator is $c_r \cdot T$. An activity that started before the end of a shift runs to completion, so $\rho^{(r)}$ can exceed 100 % when resources work overtime.

For experiments with several replications ($R$ independent replications), the point estimators are the sample mean $\bar{x}$ and the sample standard deviation $s$. A classical confidence interval at level $(1-\alpha)$ has the form

$$\bar{x} \pm t_{\alpha/2,\; R-1} \cdot \frac{s}{\sqrt{R}}$$

where $t_{\alpha/2,\; R-1}$ is the critical value of Student's $t$ distribution with $R-1$ degrees of freedom [Law, 2015, Ch. 9].

---

## 3. Case study 1: emergency department

### 3.1 Conceptual model

The model represents a single emergency department working one **8-hour shift** ($T = 480\ \mathrm{min}$). Patients arrive at a constant inter-arrival time of one every 5 minutes, which gives a nominal throughput of 96 patients per shift. A deterministic arrival process is used on purpose, instead of the Poisson process usually reported in the literature [Günal & Pidd, 2010], to produce fully reproducible reference results, suitable for verifying the model through trace analysis.

On arrival, each patient goes through triage and a medical consultation. With probability $p_{\mathrm{diag}} = 0.20$, the physician orders diagnostic tests followed by a second evaluation (WFP-4, exclusive choice); the remaining 80 % are discharged right after the consultation.

```
Patient
  └─[Triage]                    WG: {Triage nurse × 1}
       └─[Medical consultation]  WG: {Emergency physician × 1}
            └─ ExclusiveChoiceFlow
                 ├─ p = 0.20 ──► [Diagnostic tests]     WG: {Diagnostic technician × 1}
                 │                    └─[Second evaluation]  WG: {Emergency physician × 1}
                 │                         └─ Discharge
                 └─ p = 0.80 ──► Discharge
```

### 3.2 Model parameters

**Table 2.** Input parameters of the emergency department model.

| Parameter | Symbol | Value | Distribution |
|-----------|--------|-------|--------------|
| Shift length | $T$ | 480 min | — |
| Inter-arrival time | $1/\lambda$ | 5 min | Constant |
| Triage duration | $s_{\mathrm{triage}}$ | 3 min | Constant |
| Consultation duration | $s_{\mathrm{cons}}$ | $\mathcal{U}[8, 15]$ min | Uniform |
| Diagnostic tests duration | $s_{\mathrm{diag}}$ | 20 min | Constant |
| Second evaluation duration | $s_{\mathrm{eval}}$ | 5 min | Constant |
| Probability of the diagnostic branch | $p_{\mathrm{diag}}$ | 0.20 | Bernoulli |
| Triage nurses | $c_{\mathrm{nurse}}$ | 2 | — |
| Emergency physicians | $c_{\mathrm{phys}}$ | 3 | — |
| Diagnostic technicians | $c_{\mathrm{tech}}$ | 2 | — |

### 3.3 Implementation notes

- **Resource availability:** modelled with `SimulationPeriodicCycle.newDailyCycle(unit, 0)` and a duration equal to `SHIFT_DURATION_MIN`, which ties the resource timetable to the simulation horizon without an explicit cancellation event.
- **Stochastic routing:** an `ExclusiveChoiceFlow` guarded by `PercentageCondition<ElementInstance>(20.0)`, evaluated once per element instance at the choice point.
- **Statistics collection:** decoupled from the model through the observer pattern: `EmergencyStatsListener` subscribes to `ElementActionInfo` (waiting times), `ElementInfo` (sojourn times) and `ResourceUsageInfo` (utilisation), which keeps performance measurement independent of the model logic.

### 3.4 Running it

```bash
# Single replication: full event trace on stdout
mvn -pl jades-examples compile exec:java \
    -Dexec.mainClass=es.ull.simulation.examples.emergency.EmergencyDeptMain \
    -Dexec.args="-r 1"

# Five replications with a fixed seed, for reproducibility
mvn -pl jades-examples compile exec:java \
    -Dexec.mainClass=es.ull.simulation.examples.emergency.EmergencyDeptMain \
    -Dexec.args="-r 5 -s 12345"
```

The options come from `CommonArguments` in `jades-core`:

| Option | Default | Description |
|--------|---------|-------------|
| `-r`, `--runs <n>` | 1 (10 in `ICUMain`) | Number of independent replications; the event trace is printed only with `-r 1` |
| `-s`, `--seed <n>` | the default seed of `IExperiment` | Seed of the pseudo-random generator; the same seed gives the same results, and each replication draws from streams of its own, so it gives the same results sequentially or in parallel |
| `-p`, `--parallel` | false | Run the replications in parallel |
| `-th`, `--nthreads <n>` | available processors | Number of threads for parallel runs |

### 3.5 Output

`EmergencyDeptMain` prints a report with the shift length, the patients processed, the average sojourn time, the average and maximum waiting time and the count of each activity, and the utilisation of each resource type.

With the parameters of Table 2, all 96 patients should go through triage, nearly all of them should start their consultation before the end of the shift, and about 19 should go through the diagnostic branch. As a face validity check, the physician utilisation can be compared with the offered load of an M/D/3 approximation: with $\lambda = 12\ \mathrm{patients/h}$, $\mu_{\mathrm{cons}}^{-1} \approx 11.5\ \mathrm{min}$ and $c = 3$ servers, the consultations alone give $\rho = \lambda / (c \cdot \mu) \approx 0.77$.

A single replication with seed 12345 (`-r 1 -s 12345`) gives this: all 96 patients go through triage and consultation, 16 of them need diagnostic tests, and 92 have left by the end of the shift with an average sojourn of 18.9 min. Utilisation is 30.0 % for the nurses (exactly $96 \cdot 3 / (2 \cdot 480)$), 79.4 % for the physicians (consultations plus second evaluations) and 31.3 % for the technicians.

---

## 4. Case study 2: intensive care unit

### 4.1 Conceptual model

The ICU model runs continuously for **7 days** ($T = 10\,080\ \mathrm{min}$), with one patient admitted every 120 minutes (about 84 admissions per replication). The pathway extends case study 1 with three more workflow patterns:

1. **Parallel split / synchronization (WFP-2 / WFP-3):** the laboratory analysis and the specialist consultation start concurrently right after admission. The *Treatment plan* activity cannot start until both branches have finished, which enforces a synchronizing join.

2. **Structured loop, do-while (WFP-21):** each treatment round can be repeated because of a complication, modelled as a Bernoulli trial with $p_{\mathrm{comp}} = 0.30$. The expected number of rounds per patient is

$$\mathbb{E}[\text{rounds}] = \frac{1}{1 - p_{\mathrm{comp}}} = \frac{1}{0.70} \approx 1.43$$

3. **Resource availability with several shifts:** intensivists rotate in two 12-hour shifts; nurses rotate in three 8-hour shifts with two nurses per shift. Each cycle is a separate `SimulationPeriodicCycle.newDailyCycle` instance with the matching offset.

```
Patient
  └─[ICU admission]                WG: {Intensivist × 1, ICU nurse × 1}
       └─ ParallelFlow (WFP-2)
           ├─[Lab analysis]             WG: {Lab technician × 1}
           └─[Specialist consultation]  WG: {Intensivist × 1}
       └─ SynchronizationFlow (WFP-3)
       └─[Treatment plan]          WG: {Intensivist × 1}
       └─ DoWhileFlow (WFP-21, p_comp = 0.30)
           └─[Treatment round]      WG: {ICU nurse × 1}
       └─[Recovery monitoring]      WG: {ICU nurse × 1}
       └─ Discharge
```

### 4.2 Model parameters

**Table 3.** Input parameters of the ICU model.

| Parameter | Symbol | Value | Distribution |
|-----------|--------|-------|--------------|
| Simulation horizon | $T$ | 10 080 min (7 days) | — |
| Inter-arrival time | $1/\lambda$ | 120 min | Constant |
| Admission duration | $s_{\mathrm{adm}}$ | $\mathcal{U}[60, 120]$ min | Uniform |
| Lab analysis duration | $s_{\mathrm{lab}}$ | 30 min | Constant |
| Specialist consultation duration | $s_{\mathrm{spec}}$ | $\mathcal{U}[20, 40]$ min | Uniform |
| Treatment plan duration | $s_{\mathrm{plan}}$ | 30 min | Constant |
| Treatment round duration | $s_{\mathrm{round}}$ | $\mathcal{U}[90, 150]$ min | Uniform |
| Recovery monitoring duration | $s_{\mathrm{rec}}$ | $\mathcal{U}[180, 360]$ min | Uniform |
| Complication probability | $p_{\mathrm{comp}}$ | 0.30 | Bernoulli |
| Intensivists | $c_{\mathrm{int}}$ | 2 (1 per 12-h shift) | — |
| ICU nurses | $c_{\mathrm{nurse}}$ | 6 (2 per 8-h shift) | — |
| Lab technicians | $c_{\mathrm{lab}}$ | 1 (24 h/day) | — |
| Independent replications | $R$ | 10 (default) | — |

### 4.3 Implementation notes

- **`DoWhileFlow` semantics:** the loop condition is evaluated *after* each run of the body (`actRound`). `PercentageCondition<ElementInstance>(30.0)` returns `true` with probability 0.30, which triggers one more iteration. This implements the *do-while* (post-test) semantics of WFP-21, unlike the *while-do* (pre-test) pattern.
- **Aggregation across replications:** `ICUStatsListener` exposes typed accessors (`getAverageWaitTime`, `getUtilization`, etc.) so that `ICUMain.afterFinalize()` can iterate over the per-replication listener instances and compute $\bar{x}$ and $s$ without coupling observation and aggregation.
- **Thread safety:** by default replications run sequentially (one at a time). `BaseExperiment` supports parallel runs through the `-p` flag, which needs the listener state to be local to each thread; that holds here, because each replication creates its own `ICUStatsListener`.

### 4.4 Running it

```bash
# 10 replications (the default; recommended for output analysis)
mvn -pl jades-examples compile exec:java \
    -Dexec.mainClass=es.ull.simulation.examples.icu.ICUMain

# Single replication with the full event trace
mvn -pl jades-examples compile exec:java \
    -Dexec.mainClass=es.ull.simulation.examples.icu.ICUMain \
    -Dexec.args="-r 1"
```

### 4.5 Output

`ICUMain` prints an aggregated report over the replications: the mean average wait, mean maximum wait and standard deviation of each activity; the mean and standard deviation of the average sojourn time, the average treatment rounds and the patients processed; and the mean and standard deviation of the utilisation of each resource type.

With the parameters of Table 3, 84 patients arrive in each replication, but the unit is overloaded. Each patient needs about $90 + 1.43 \cdot 120 + 270 \approx 530$ nurse-minutes (admission, treatment rounds, recovery monitoring) and arrives every 120 minutes, while only two nurses are on duty at a time: the nurses receive about 2.2 times the work they can do. The intensivists receive about 1.25 times (admission, specialist consultation and treatment plan, one intensivist on duty). Over 10 replications only about 36 patients are discharged, the average admission wait is over 1 000 minutes, and nurse utilisation over their time on duty exceeds 100 % because of overtime.

As a face validity check of the `DoWhileFlow` implementation, the mean number of treatment rounds per discharged patient should approach $\mathbb{E}[\text{rounds}] = 1/(1-0.30) \approx 1.43$. Under this overload it is lower (about 1.26), because patients with fewer rounds are discharged first. The load is kept as it is on purpose: the example shows a saturated unit.

---

## 5. Verification and validation

Model verification (confirming that the software implementation faithfully reflects the conceptual model) and model validation (confirming that the conceptual model is an adequate representation of the real system) are two separate phases that every simulation study must address [Sargent, 2013].

### 5.1 Verification

Verification happens at two complementary levels:

1. **Structural verification (static analysis):** the topology of the flow graph can be inspected through the internal representation of JaDES when the simulation is initialised. Each `ActivityFlow` node has exactly the expected successors.

2. **Behavioural verification (dynamic trace analysis):** the CI tests (`EmergencyDeptTest`, `ICUTest`) run complete model executions, check that no unhandled exception is thrown, and check that the patients are served: in the emergency department, all 96 patients go through triage, nearly all start their consultation and most leave before the end of the shift, and two runs with the same seed give the same results; in the ICU, patients are discharged with at least one treatment round each. For single-replication runs, the event trace of `StdInfoListener` allows a manual inspection of the order of events and of the causal relations between activities.

### 5.2 Face validity

Face validity [Law, 2015, §5.4], the assessment of whether the model outputs are plausible for domain experts, relies on two analytical cross-checks included in this document:

- **Emergency department:** the physician utilisation reported by the model is compared with the offered load of an $M/D/c$ approximation, $\rho = \lambda/(c \cdot \mu)$ (Section 3.5).
- **ICU:** the mean number of treatment rounds per patient reported by `ICUMain` is compared with the expectation of the geometric distribution with parameter $(1 - p_{\mathrm{comp}})$ (Section 4.5).

---

## 6. Module structure

```
jades-examples/
├── pom.xml
└── src/
    ├── main/java/es/ull/simulation/examples/
    │   ├── emergency/
    │   │   ├── EmergencyDeptModel.java       — model definition (subclass of Simulation)
    │   │   ├── EmergencyStatsListener.java   — observer: waiting times, utilisation
    │   │   └── EmergencyDeptMain.java        — experiment entry point (BaseExperiment)
    │   └── icu/
    │       ├── ICUModel.java                 — model definition
    │       ├── ICUStatsListener.java         — observer with accessors across replications
    │       └── ICUMain.java                  — multi-replication entry point
    └── test/java/es/ull/simulation/examples/
        ├── emergency/EmergencyDeptTest.java  — CI smoke test (JUnit 5)
        └── icu/ICUTest.java                  — CI smoke test (JUnit 5)
```

**Dependency tree:**

```
jades-examples
  ├─ jades-core       (simulation engine, compile scope)
  │    ├─ jades-api   (interfaces and cycle types, transitive)
  │    │    └─ jades-random (random variates, transitive)
  │    └─ jades-utils (functions and utilities, transitive)
  └─ jades-utils      (explicit, for the direct use of utility classes)
```

Only `jades-core` and `jades-utils` need to be declared in the `pom.xml`; the other JaDES modules come transitively through the dependency graph.

---

## 7. Reproducing the results

```bash
# Build and run all the tests (includes the six tests of this module)
mvn clean install --no-transfer-progress

# Run only the tests of the examples module
mvn -pl jades-examples test

# Turn on detailed simulation logging during the tests
mvn -pl jades-examples test -Dtest.log.level=DEBUG
```

---

## References

- Banks, J., Carson, J. S., Nelson, B. L., & Nicol, D. M. (2010). *Discrete-Event System Simulation* (5th ed.). Prentice Hall.
- Buss, A. H. (2002). *SimKit: A Java Package for Discrete-Event Simulation*. Technical Report NPS-OR-02-006, Naval Postgraduate School.
- Günal, M. M., & Pidd, M. (2010). Discrete event simulation for performance modelling in health care: a review of the literature. *Journal of Simulation*, 4(1), 42–51. https://doi.org/10.1057/jos.2009.25
- Law, A. M. (2015). *Simulation Modeling and Analysis* (5th ed.). McGraw-Hill.
- Pidd, M. (2004). *Computer Simulation in Management Science* (5th ed.). Wiley.
- Russell, N., van der Aalst, W. M. P., ter Hofstede, A. H. M., & Edmond, D. (2006). Workflow resource patterns: Identification, representation and tool support. *Lecture Notes in Computer Science*, 3520, 216–232. https://doi.org/10.1007/978-3-540-31813-1_15
- Sargent, R. G. (2013). Verification and validation of simulation models. *Journal of Simulation*, 7(1), 12–24. https://doi.org/10.1057/jos.2012.20
- van der Aalst, W. M. P., ter Hofstede, A. H. M., Kiepuszewski, B., & Barros, A. P. (2003). Workflow patterns. *Distributed and Parallel Databases*, 14(1), 5–51. https://doi.org/10.1023/A:1022883727209
- Zeigler, B. P., Praehofer, H., & Kim, T. G. (2000). *Theory of Modeling and Simulation* (2nd ed.). Academic Press.
