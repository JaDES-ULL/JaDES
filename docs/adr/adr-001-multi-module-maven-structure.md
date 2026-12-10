# ADR-001: Multi-module Maven structure

- **Date:** 2026-01-08
- **Status:** Accepted
- **Deciders:** JaDES maintainers

## Context

JaDES was split into two separate repositories (JaDES-core and utils-library), causing:

- Duplicate CI/CD configurations
- Difficult version synchronization
- Fragmented issue tracking
- Complex dependency management

## Decision

Merge both repositories into a single **multi-module Maven project**:

```
JaDES/
├── pom.xml                 (parent)
├── jades-core/
│   └── pom.xml
└── jades-utils/
    └── pom.xml
```

Rationale:

- Industry standard (Apache Commons, Spring Framework, Jackson)
- Atomic commits across modules
- Unified CI/CD pipeline
- Simplified release process
- Single source of truth for issues and PRs

## Consequences

**Positive:**
- Single CI/CD workflow (faster builds, no duplication)
- Coordinated releases (no version mismatch between core and utils)
- Easier contribution (one clone, one PR)
- Unified issue tracking
- Consistent tooling (PMD, Checkstyle, SonarCloud)

**Negative:**
- Larger repository size (~3500 objects)
- Longer initial clone time
- A build failure in one module blocks the release of the others

**Neutral:**
- Users still get separate JARs (`jades-core.jar`, `jades-utils.jar`)
- No API changes required

## Alternatives considered

1. **Keep separate repositories:** rejected due to the maintenance burden and coordination overhead.
2. **Git submodules:** rejected due to their complexity and poor developer experience.
3. **Gradle multi-project:** rejected to keep compatibility with the Maven ecosystem.

## References

- [Apache Commons as reference](https://github.com/apache/commons-parent)
