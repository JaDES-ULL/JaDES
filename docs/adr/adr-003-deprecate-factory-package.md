# ADR-003: Deprecate the factory package

- **Date:** 2026-01-08
- **Status:** Accepted
- **Deciders:** JaDES maintainers

## Context

The `es.ull.simulation.factory` package was designed for:

- Centralized object creation
- A simplified API (fewer constructor parameters)
- Future extensibility (plugins, custom implementations)

Reality check:

- Only one actual usage was found (the `BarrelShipping` example)
- 53 test files use the factory, but only for convenience, not necessity
- It adds complexity without a clear benefit
- Direct constructors are clearer and type-safe

## Decision

**Deprecate** the factory package:

1. Mark it `@Deprecated` in JaDES 1.x
2. Update the documentation to recommend direct constructors
3. Remove it in JaDES 2.0

Recommended migration:

```java
// OLD: factory pattern
SimulationFactory factory = new SimulationFactory(0, "Example");
ResourceType type = factory.getResourceTypeInstance("Server");
Resource res = factory.getResourceInstance("Server-1");

// NEW: direct construction
Simulation sim = new Simulation(0, "Example", TimeUnit.MINUTE, 0, 100);
ResourceType type = new ResourceType(sim, "Server");
Resource res = new Resource(sim, "Server-1", type);
```

## Consequences

**Positive:**
- Clearer code (explicit constructors)
- Reduced API surface (fewer classes to learn)
- Better IDE support (constructor parameter hints)
- Easier testing (no factory setup)

**Negative:**
- Breaking change in 2.0 (a migration guide is provided)
- Slightly more verbose (but more explicit)

**Neutral:**
- Existing code keeps working in 1.x (deprecation warnings only)

## Alternatives considered

1. **Keep the factory indefinitely:** rejected due to the maintenance burden with no clear benefit.
2. **Remove it immediately:** rejected to allow a gradual migration.
3. **Make the factory an optional module:** rejected as over-engineering.

## References

- [Factory usage analysis](../architecture/overview.md)
- Effective Java, item 1: consider static factory methods instead of constructors
