# ADR-008: Planned modularization of jades-utils

- **Date:** 2026-01-08
- **Status:** Proposed
- **Deciders:** JaDES maintainers

## Context

`jades-utils` is monolithic, with heterogeneous responsibilities:

- Functions (13 classes): time-based calculations
- I/O (7 classes): Excel, XML, properties
- Ontology (4 classes): OWL/RDF, HermiT reasoning
- Concurrency (3 classes): thread utilities
- Cycles (7 classes): graph algorithms
- Simkit (19 classes): random variates (duplicated from a dependency)

Problems:

- Users import 25 MB of dependencies for one function
- No optional dependencies (Excel and OWL are always required)
- Too many responsibilities in one module
- Hard to test (tight coupling)

## Decision

**In JaDES 2.0**, split it into focused modules:

```
jades-utils/          (aggregator, depends on all below)
├── jades-functions/  (~50 KB, no dependencies)
├── jades-io/         (~2 MB, Apache POI optional)
├── jades-ontology/   (~15 MB, OWL API optional)
├── jades-concurrent/ (~20 KB, no dependencies)
└── jades-algorithms/ (~30 KB, no dependencies)
```

Migration path:

```xml
<!-- OLD: monolithic (JaDES 1.x) -->
<dependency>
  <groupId>es.ull.simulation</groupId>
  <artifactId>jades-utils</artifactId>
</dependency>

<!-- NEW: selective (JaDES 2.x) -->
<dependency>
  <groupId>es.ull.simulation</groupId>
  <artifactId>jades-functions</artifactId>  <!-- Lightweight -->
</dependency>

<!-- Only if needed: -->
<dependency>
  <groupId>es.ull.simulation</groupId>
  <artifactId>jades-io</artifactId>  <!-- Brings POI -->
</dependency>
```

## Consequences

**Positive:**
- Lightweight core (`jades-functions`, only 50 KB)
- Optional heavy dependencies (POI, OWL)
- Better separation of concerns
- Easier testing (isolated modules)
- Clear dependency graph

**Negative:**
- More Maven artifacts to maintain
- Breaking change (requires a migration)
- More complex release process

**Neutral:**
- Backward-compatibility JAR (`jades-utils` depends on all of them)
- Gradual migration supported

## Alternatives considered

1. **Keep it monolithic:** rejected, since the dependency bloat worsens over time.
2. **Separate repositories:** rejected (see [ADR-001](adr-001-multi-module-maven-structure.md)).
3. **Optional dependencies in one JAR:** rejected, since Maven does not support them well.

## References

- [Architectural issues](../architecture/overview.md)
- [Apache Commons](https://commons.apache.org/) (similar pattern)
