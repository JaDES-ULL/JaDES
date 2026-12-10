# JaDES API: architecture

## Role in the architecture

`jades-api` is the **contract layer**. It defines the interfaces that let `jades-core` and `jades-utils` interoperate without circular dependencies.

## Dependencies

- **Inbound**: `jades-core`, `jades-utils`, external integrations.
- **Outbound**: only the libraries needed by the contracts: Log4j API, `jades-random` (required by `IExperiment`) and Apache POI.

## Diagrams

See [diagrams/overview.md](diagrams/overview.md).
