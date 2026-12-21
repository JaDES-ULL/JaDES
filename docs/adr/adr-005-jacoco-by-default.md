# ADR-005: JaCoCo coverage enabled by default

- **Date:** 2026-01-08
- **Status:** Accepted
- **Deciders:** JaDES maintainers

## Context

Code coverage was:

- Only available through a Maven profile (`-Pcoverage`)
- Inconsistent between core and utils
- Easy to skip (developers forgot to activate the profile)

Test coverage at the time:

- jades-core: ~2% (1 real `@Test` out of 54 files)
- jades-utils: 15.5% (9 tests for 58 classes)

## Decision

Enable **JaCoCo by default** in the parent POM:

```xml
<plugin>
  <groupId>org.jacoco</groupId>
  <artifactId>jacoco-maven-plugin</artifactId>
  <executions>
    <execution>
      <goals>
        <goal>prepare-agent</goal>
        <goal>report</goal>
      </goals>
    </execution>
  </executions>
</plugin>
```

It runs automatically with `mvn verify` (no profile needed).

## Consequences

**Positive:**
- Coverage metrics always available
- CI/CD reports to Codecov automatically
- Developers see the coverage immediately
- Encourages writing tests (visible gap)

**Negative:**
- Slightly slower builds (~5% overhead)
- Larger `target/` directory (`jacoco.exec` file)

**Neutral:**
- Can be disabled with `-Djacoco.skip=true`
- Report at `target/site/jacoco/index.html`

## Alternatives considered

1. **Keep it in a profile:** rejected, since developers consistently forgot to activate it.
2. **Coverage only in CI:** rejected as too late (feedback after the commit).
3. **Separate coverage module:** rejected as over-engineering.

## Verification (2026-12-10)

The decision holds, with differences from the text above:

- JaCoCo is configured in the `pluginManagement` of the parent POM and enabled in each module that has tests (`jades-core`, `jades-utils`, `jades-random`, `jades-hta`), not in `jades-api` or `jades-examples`.
- The report is generated in the `test` phase, so `mvn test` already produces it.
- The CI (`build.yml`) only uploads to Codecov the `jacoco.exec` of `jades-core` and `jades-utils`, not the XML report nor `jades-hta`. Since 2026-12-21, it uploads nothing to Codecov: SonarCloud, in the same workflow, reads the XML reports of the modules.

## References

- [JaCoCo Maven plugin](https://www.jacoco.org/jacoco/trunk/doc/maven.html)
