# JaDES API Module

Public contracts and shared types of JaDES. This module defines the interfaces implemented by the runtime modules.

## 📦 Purpose

- Define the simulation contracts (`model`, `flow`, `location`, `variable`, `info`).
- Avoid circular dependencies between runtime modules.
- Serve as a stable surface for external integrations.

## 📚 Documentation

- [Functional view](docs/functional.md)
- [Technical view](docs/technical.md)
- [Architecture](docs/architecture.md)
- [Diagrams](docs/diagrams/overview.md)

## 🔗 Dependencies

- Log4j API (logging interfaces)
- `jades-random` (experiment contracts; replaces Simkit)
- Apache POI (Excel formula contracts)

## 📄 License

Apache License 2.0 - see [LICENSE](../LICENSE).
