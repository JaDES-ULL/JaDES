# ADR-010: `jades-examples` module not published to Maven Central

- **Date:** 2026-01-09
- **Status:** Accepted
- **Deciders:** JaDES maintainers

## Context

As the framework matured, real and verifiable usage examples were needed. Options to distribute them:

1. Publish them as an artifact in Maven Central.
2. A separate repository.
3. A Maven module in the monorepo, not published.

## Decision

Create **`jades-examples`** as a Maven module included in the repository but excluded from the publication to Maven Central:

```xml
<!-- jades-examples/pom.xml -->
<properties>
  <maven.deploy.skip>true</maven.deploy.skip>
  <maven.install.skip>false</maven.install.skip>
</properties>
```

Content:

- `EmergencyDeptModel`: emergency department, `ExclusiveChoiceFlow`, Poisson arrivals
- `ICUModel`: intensive care unit, `ParallelFlow` + `SynchronizationFlow` + `DoWhileFlow`, several replications
- `EmergencyDeptSimulation` and `ICUSimulation`: executable entry points
- Smoke tests with statistical assertions (95% confidence intervals)

Academic documentation: the `README.md` of `jades-examples` is written at the level of a scientific paper: DES foundations (Zeigler's tuple), formal metrics in LaTeX, comparison with analytical approximations (M/D/3, geometric distribution) and bibliographic references.

## Consequences

**Positive:**
- The examples are always in sync with the code of the framework
- CI checks that the examples compile and that their tests pass with every PR
- They are the canonical reference of the current API
- The scientific documentation makes academic citation easier

**Negative:**
- `mvn clean install` takes a little longer (4 more tests)
- The examples must be kept up to date as the API evolves

**Neutral:**
- The examples can be run directly with `mvn exec:java`
- They are not published to Maven Central, so they create no external dependencies

## Alternatives considered

1. **Publish them as an artifact in Maven Central:** rejected. The examples are not a reusable library; publishing them inflates the catalog of artifacts and confuses users about what to add as a dependency.
2. **Separate repository:** rejected (see [ADR-001](adr-001-multi-module-maven-structure.md)); it fragments the codebase and makes maintenance harder.

## References

- [jades-examples/README.md](../../jades-examples/README.md)
- [Getting started](../guides/getting-started.md)
