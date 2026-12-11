# ADR-020: Conventional commit types, one commit per functionality

- **Date:** 2026-12-11
- **Status:** Accepted
- **Deciders:** JaDES maintainers
- **Supersedes:** [ADR-006](adr-006-conventional-commits.md)

## Context

ADR-006 adopted Conventional Commits and expected a commitlint check in CI, a generated changelog and versions computed from the commit types. None of these exists: the workflows (`build.yml`, `publish.yml`, `sonarcloud.yml`) do not check the messages, `CHANGELOG.md` is written by hand and `publish.yml` receives the version as an input. Only 84 of the first 455 commits follow the format, all of them between January and April 2026.

Since then the commits have an imperative subject that cites the backlog item (`P-xx`), and each step is a separate commit: the fix and the closing of its item, or each part of an item. Closing P-54, for example, took six commits. The history becomes long and hard to read, and a functionality cannot be reverted as a whole.

## Decision

**Format.** The types of Conventional Commits are kept:

```
<type>(<scope>): <subject> (P-xx)

<body>

<trailers>
```

- **Type:** `feat` (new functionality), `fix` (defect), `refactor` (no change of behaviour), `perf`, `test` (tests only), `docs` (documentation only), `build` (Maven, dependencies), `ci` (workflows) or `chore` (other maintenance). A change that breaks the public API adds `!` after the type or scope and a `BREAKING CHANGE:` trailer.
- **Scope:** the module without the `jades-` prefix (`api`, `core`, `utils`, `random`, `hta`, `examples`). It is left out when the change spans the repository (e.g., `docs:`, `ci:`).
- **Subject:** in English, imperative, without a final period. The backlog item, if any, goes at the end in parentheses.
- **Body:** what changes and why, not how. It mentions anything a reviewer would not expect, such as a behaviour that changes or a finding recorded as a new item.

**One commit per functionality.** A feature, a fix or a backlog item is a single commit with everything it needs: the code, its tests, the documentation, the line of `CHANGELOG.md` and the removal of the item from [pending.md](../pending.md). It is not split by step (fix, then close) or by file. Problems found on the way are recorded as new items in the same commit, and fixed in their own commit. A backlog item that groups independent changes of different types (e.g., a `feat` and a `fix`) may take one commit per type.

Each commit builds and passes the tests. The existing history is not rewritten.

## Consequences

**Positive:**
- A short history, with one entry per functionality that can be read, reviewed and reverted as a whole.
- The type shows the impact of each commit at a glance, and helps write `CHANGELOG.md` by hand.

**Negative:**
- Larger commits to review.
- Nothing enforces the format: the maintainers check it when reviewing. A commitlint check can be added to CI later (P-56 covers the CI).

**Neutral:**
- The changelog and the version are still written by hand: the commit types do not compute them.

## Alternatives considered

1. **Keep ADR-006 as written:** rejected, since it states checks and automation that do not exist.
2. **Imperative subjects without types:** rejected, since the type shows the impact of a commit without reading it.
3. **Conventional Commits with commitlint and a release tool** (release-please, semantic-release): rejected for now, since it changes how versions are published.

## References

- [ADR-006](adr-006-conventional-commits.md)
- [CONTRIBUTING.md](../../CONTRIBUTING.md) (step "Commit your changes")
- [Conventional Commits specification](https://www.conventionalcommits.org/)
