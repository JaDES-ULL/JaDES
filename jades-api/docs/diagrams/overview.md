# JaDES API: diagrams

## Contracts

```mermaid
flowchart LR
  subgraph API[JaDES API]
    model[model contracts]
    flow[flow contracts]
    location[location contracts]
    info[info contracts]
    variable[variable contracts]
  end

  core[JaDES Core]
  utils[JaDES Utils]

  core --> API
  utils --> API
```
