# ADR-011: Java 25 as target

- **Date:** 2026-04-17
- **Status:** Accepted (recorded on 2026-12-10)
- **Deciders:** JaDES maintainers
- **Supersedes:** [ADR-002](adr-002-java-17-lts.md)

## Context

ADR-002 set Java 17 LTS as the target when the repositories were merged (`545fc7b`, 2026-01-08). When `jades-hta` was imported into the multi-module project (`a0eff90`, 2026-04-17), the parent POM changed `maven.compiler.release` from 17 to 25. The decision was not recorded then; the maintainers later gave its reason: to stay on a recent LTS release and avoid future incompatibilities with libraries and with new language and platform features.

The code now depends on that choice: four source files use `switch` with type patterns, which need Java 21 or later. The CI workflow still built with JDK 17 until `ef5149e` (2026-12-07), so the Build & Test workflow could not compile the project.

## Decision

The whole project compiles with `release 25` (Java 25, the LTS release of September 2025) and is built with a JDK 25, locally and in CI.

## Consequences

**Positive:**
- Java 25 is an LTS release, so the argument of ADR-002 against it (non-LTS) no longer applies
- Modern language features (pattern matching in `switch`, records, sequenced collections) are available
- Fewer incompatibilities with new versions of the libraries, which raise their minimum Java version over time

**Negative:**
- Users need a Java 25 runtime
- If Maven runs on another JDK, `JAVA_HOME` must point to a JDK 25

**Neutral:**
- README, CONTRIBUTING, `coding-standards.md`, `getting-started.md` and CHANGELOG said Java 17; they were fixed in step L7 of the [cleanup plan](../cleanup-plan.md)

## Alternatives considered

1. **Go back to Java 17:** rejected; the code uses features that need Java 21 or later.
2. **Java 21 LTS:** not considered when the change was made; it would also compile the current code, but it is an older LTS and would leave less margin for new libraries and features.

## References

- Commits `a0eff90` (release 25 in the parent POM) and `ef5149e` (JDK 25 in CI)
- [pom.xml](../../pom.xml), property `maven.compiler.release`
