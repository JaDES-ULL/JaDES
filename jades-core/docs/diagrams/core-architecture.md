# JaDES Core: diagrams

## Execution flow

```mermaid
flowchart TD
  Simulation --> Engine
  Engine --> Events
  Events --> Flows
  Flows --> Elements
  Elements --> Resources
  Resources --> Locations
```
