# ADR-007: Google Java Style Guide with adaptations

- **Date:** 2026-01-08
- **Status:** Accepted
- **Deciders:** JaDES maintainers

## Context

Contributors need a consistent code format. Options:

- Oracle Java style (outdated, 80-character lines)
- Google Java Style (modern, widely adopted)
- Twitter Java style (similar to Google)
- Custom style (maintenance burden)

## Decision

Adopt the [Google Java Style Guide](https://google.github.io/styleguide/javaguide.html) with these deviations:

- Line length: 120 characters (Google: 100)
- Indentation: 4 spaces (Google: 2)
- Imports: no wildcards, except static imports in tests

Rationale:

- 120 characters: better for modern displays, fewer line breaks
- 4 spaces: standard in simulation and scientific Java code, better readability
- Google as the base: comprehensive, well documented, supported by IntelliJ and Eclipse

## Consequences

**Positive:**
- Automated formatting (google-java-format plugin)
- IDE support (IntelliJ, Eclipse, VS Code)
- Clear documentation (style guide maintained by Google)
- Consistent diffs (no formatting fights in PRs)

**Negative:**
- Existing code needs reformatting (large initial diff)
- Some contributors prefer a 2-space indent

**Neutral:**
- `.editorconfig` enforces the rules automatically
- CI checks the format (Checkstyle)

## Alternatives considered

1. **Oracle style:** rejected as outdated (80 characters is too restrictive).
2. **Custom style:** rejected as a maintenance burden.
3. **No standard:** rejected, since it leads to an inconsistent codebase.

## Verification (2026-12-10)

The style is a convention, not enforced:

- Neither the build nor the CI runs Checkstyle or google-java-format; only `.editorconfig` declares the rules for the editors.
- 521 of the 911 Java files indent with tabs.

Enforcing the style, or amending this ADR to describe the actual practice, is P-56 in [pending.md](../pending.md).

## References

- [Google Java Style Guide](https://google.github.io/styleguide/javaguide.html)
- [JaDES coding standards](../development/coding-standards.md)
- [.editorconfig](../../.editorconfig)
