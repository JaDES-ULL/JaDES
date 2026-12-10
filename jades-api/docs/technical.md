# JaDES API: technical view

## Build

```bash
mvn -pl jades-api -am test
```

## Compatibility

- **Stable API**: changes to the interfaces must be backward compatible.
- **No runtime dependencies**: only the dependencies needed by the shared types.

## Main packages

- `es.ull.simulation.model`
- `es.ull.simulation.model.flow`
- `es.ull.simulation.model.location`
- `es.ull.simulation.info` / `es.ull.simulation.inforeceiver`
- `es.ull.simulation.variable`

## Rules

- No business logic.
- No dependency on `jades-core` or `jades-utils`.
