# JaDES Core: technical view

## Build

```bash
mvn -pl jades-core -am test
```

## Internal dependencies

- `jades-api`: public contracts.
- `jades-utils`: functions, I/O and utilities.

## Extension points

- Custom flows.
- Listeners for `IPieceOfInformation`.
- Domain-specific types of elements and resources.
