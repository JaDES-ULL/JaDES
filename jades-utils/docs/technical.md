# JaDES Utils: technical view

## Build

```bash
mvn -pl jades-utils -am test
```

## Dependencies

- `jades-api` and `jades-random` (which replaces Simkit; only `simkit.random.BetaLimitedVariate` remains in this module)
- Apache POI
- OWL API and HermiT
- Log4j2

## Notes

This module groups heterogeneous utilities. Its modularization is planned for future versions ([ADR-008](../../docs/adr/adr-008-modularize-jades-utils.md)).
