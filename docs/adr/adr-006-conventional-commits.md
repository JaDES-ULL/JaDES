# ADR-006: Conventional Commits

- **Date:** 2026-01-08
- **Status:** Superseded by [ADR-020](adr-020-commit-conventions.md)
- **Deciders:** JaDES maintainers

## Context

Inconsistent commit messages make:

- Changelog generation difficult
- Code review slower
- Git history unclear
- Semantic versioning error-prone

## Decision

Adopt the [Conventional Commits](https://www.conventionalcommits.org/) specification:

```
<type>(<scope>): <subject>

<body>

<footer>
```

Types:

- `feat`: new feature
- `fix`: bug fix
- `docs`: documentation only
- `test`: adding or updating tests
- `refactor`: code restructuring (no behaviour change)
- `perf`: performance improvement
- `chore`: build or tool changes

Examples:

```
feat(core): add support for parallel execution

Add SimulationEngine.runParallel() method to execute multiple
replications concurrently using ForkJoinPool.

Closes #42
```

```
fix(utils): correct Excel date parsing

Previously, dates before 1900 were incorrectly parsed.
Now uses POI DateUtil properly.

Fixes #89
```

## Consequences

**Positive:**
- Automated changelog generation
- Clear git history
- Easier code review (the type indicates the impact)
- Better semantic versioning (MAJOR.MINOR.PATCH determined automatically)
- GitHub automation (automatic PR labels)

**Negative:**
- Learning curve for contributors
- Stricter commit discipline required

**Neutral:**
- CI enforces the format (commitlint)
- Commits can be squashed on merge (only the final message matters)

## Alternatives considered

1. **Free-form commits:** rejected as unmaintainable at scale.
2. **GitHub squash-only:** rejected, since it loses the granular history.
3. **Custom format:** rejected as non-standard (harder for new contributors).

## References

- [Conventional Commits specification](https://www.conventionalcommits.org/)
- [CONTRIBUTING.md](../../CONTRIBUTING.md) (step "Commit your changes")
