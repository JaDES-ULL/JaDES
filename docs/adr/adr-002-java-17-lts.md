# ADR-002: Java 17 LTS as target

- **Date:** 2026-01-08
- **Status:** Superseded by [ADR-011](adr-011-java-25.md)
- **Deciders:** JaDES maintainers

## Context

The original repositories had inconsistent Java versions:

- JaDES-core: Java 17
- utils-library: Java 25 (non-LTS, not widely available)

## Decision

Standardize on **Java 17 LTS** as the minimum supported version.

Rationale:

- LTS (Long-Term Support) until September 2029
- Widely available (Oracle, OpenJDK, Temurin, Corretto)
- Modern features (sealed classes, pattern matching, records, text blocks)
- Sufficient for the needs of the simulation domain
- Native support in GitHub Actions

## Consequences

**Positive:**
- Predictable support lifecycle
- Wider user adoption (Java 17+ = 80% of Java users)
- Stable API (no experimental features)
- Better IDE support

**Negative:**
- Cannot use Java 21+ features (virtual threads, structured concurrency)
- Requires a Java 17+ runtime (drops Java 8/11 users)

**Neutral:**
- Can upgrade to Java 21 LTS in the future without breaking changes

## Alternatives considered

1. **Java 21 LTS:** rejected as too new (released in 2023, not yet mainstream in enterprise).
2. **Java 11 LTS:** rejected as too old (misses sealed classes, records, pattern matching).
3. **Java 25:** rejected as non-LTS, with experimental features and limited availability.

## References

- [Java release roadmap](https://www.oracle.com/java/technologies/java-se-support-roadmap.html)
- [JEP 409: Sealed Classes](https://openjdk.org/jeps/409)
