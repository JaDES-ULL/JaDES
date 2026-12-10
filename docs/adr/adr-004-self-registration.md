# ADR-004: Self-registration pattern for simulation objects

- **Date:** 2026-01-08
- **Status:** Accepted
- **Deciders:** JaDES maintainers

## Context

Simulation objects (`Element`, `Resource`, `ActivityManager`) need to register with their parent `Simulation`. Two approaches exist:

Option 1, manual registration:

```java
Simulation sim = new Simulation(...);
Element elem = new Element(sim, type, flow);
sim.add(elem);  // Easy to forget!
```

Option 2, self-registration:

```java
Simulation sim = new Simulation(...);
Element elem = new Element(sim, type, flow);  // Registers itself
```

## Decision

Use **self-registration in the constructors** of all simulation objects.

Rationale:

- The objects have a tight lifecycle coupling with `Simulation`
- It reduces boilerplate and error-prone manual registration
- It is consistent with the existing patterns of the codebase
- It matches the domain model (elements "belong to" a simulation)

## Consequences

**Positive:**
- Objects cannot be left unregistered
- Cleaner API (fewer method calls)
- More reliable (no partially initialized objects)

**Negative:**
- Constructors have side effects
- Harder to create objects for testing (a `Simulation` instance is always needed)
- "Orphan" objects cannot be created

**Neutral:**
- Standard pattern in simulation frameworks (MASON, Repast)
- Documented in the Javadoc

## Alternatives considered

1. **Manual registration:** rejected as error-prone and verbose.
2. **Builder pattern:** rejected as over-engineering for simple domain objects.
3. **Factory with registration:** rejected (see [ADR-003](adr-003-deprecate-factory-package.md)).

## References

- [Self-registration pattern](../development/coding-standards.md#self-registration-pattern)
- [Simulation.java](../../jades-core/src/main/java/es/ull/simulation/model/Simulation.java)
