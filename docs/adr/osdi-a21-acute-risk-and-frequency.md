# OSDi-A21: Acute manifestation with a risk and a frequency

- **Date:** 2026-11-30
- **Status:** Accepted
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.4

## Context

An acute manifestation may declare both a risk and a frequency (`hasFrequency`, episodes per year). In OSDi 1.3, the tree read the risk as the probability of suffering the episodes and applied the frequency to those who suffer them, from the start of the window. The canonical form ([ADR-015](adr-015-canonical-form.md)) needs pathways for both.

## Decision

- **The first episode happens according to the risk, and the following ones according to the frequency** (decision 3b of phase 5).
- **Canonical form:** a pathway with the risk that requires not having had the manifestation (`requiresNoHistoryOf`), and a pathway with the frequency that requires having had it (`requiresHistoryOf`).
- **A member of a rule of alternatives with a frequency:** the first episode is the one of the distribution, and the following ones require its history (`362eb48`).

## Changes in OSDi 1.4

None of its own: `hasFrequency` admits `Pathway` since phase 3.

## Consequences

**Positive:**
- The risk keeps its meaning (probability of suffering the manifestation), and the frequency describes its recurrence.

**Negative:**
- The tree does not know when the first episode happens: it assumes the middle of the window, 1 + f·W/2 episodes (approximation E2 of [ADR-018](adr-018-decision-tree-approximations.md)); P30 and P55 changed.

**Neutral:**
- The DES simulates the first episode with the risk and the following ones as a Poisson process with the frequency.

## Alternatives considered

The plan records it as "decision 3b"; the other options were not recorded.

## References

- Sections 5.1 (A21) and 5.5 of `docs/archive/osdi-1.4-transitions-plan.md`
- Commits `5a15ef9` (tree, E2) and `362eb48` (members of alternatives)
- Tests: P30, P55 (tree)
