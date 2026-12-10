# OSDi-D2: The strategies of an intervention are replacement effects

- **Date:** 2026-11-15
- **Status:** Accepted; amended by OSDi 1.4 (OSDi-S7: a group is not a strategy)
- **Deciders:** JaDES maintainers
- **OSDi version:** 1.3

## Context

In OSDi 1.2, both an intervention and a health condition could declare strategies (`hasStrategy`). It was not clear what happened when both did: whether the strategies of the intervention were added to those of the disease, replaced them, or applied only to some patients.

## Decision

- **Interventions do not declare strategies.** They change the strategies of a health condition with a `StrategyReplacementEffect`: an `Effect` without magnitude that `affects` exactly one health condition and declares exactly one `hasReplacementStrategy`.
- **The replacement acts by type of strategy** (detection, i.e., screening or diagnosis; follow-up; treatment), in the arm of the intervention: each new strategy replaces those of its type of the affected condition, or is assigned to it if it had none; the strategies of other types are kept.
- **A coexistent rule of strategies as the replacement:** each member replaces the strategies of its type.
- **Incoherent:** two replacements of the same condition in the same arm, an `Effect` of another class that affects a health condition, and a replacement declared by the disease or a progression (only interventions replace strategies).
- **The costs and utilities of the strategies are added** to those of their health condition: the modeller chooses which ones each model includes, since only what the model includes is read.

## Changes in OSDi 1.3

- New class `StrategyReplacementEffect` ⊑ `Effect` and new property `hasReplacementStrategy`.
- `affects` and `isAffectedBy` admit `HealthCondition`; `Effect`: `affects only (Attribute or Parameter or HealthCondition)`.
- `hasStrategy` leaves `Intervention` (domain: `HealthCondition` and `Strategy`); the restrictions of `Intervention` and `TherapeuticIntervention` on `hasStrategy` are removed.

## Consequences

**Positive:**
- One way to express what an intervention changes, consistent with the rest of its effects.
- Newborn screening fits: the screening arm replaces the detection strategy and keeps the follow-up and treatment.

**Negative:**
- Models of OSDi 1.2 with `hasStrategy` in interventions must be migrated (`BD.ttl`, `PBD.ttl` in JaDES).

**Neutral:**
- Since OSDi 1.4, a group is not a strategy: a group as the replacement is rejected (N38), and a coexistent rule of strategies is used instead.

## Alternatives considered

1. **The new strategy replaces all the strategies of the condition:** rejected. The screening of a newborn screening model would remove the follow-up and the treatment.
2. **Use the strategies of the element only if it has no own costs or utilities** (previous behaviour of JaDES): rejected; there is no ambiguity, because only what the model includes is read.

## References

- Phases 5, 6 and 14 of `docs/archive/osdi-1.3-design.md`; `docs/archive/osdi-1.3-transfer.md`, D2
- Commit `cdd66c1`; `f073c25` (rules of strategies, OSDi 1.4)
- Tests: P33–P41, N17–N19, N38 (tree); D09–D11 (DES)
