# JaDES API: functional view

This module defines the **public contracts** that describe the behaviour of the elements of a simulation. It contains no executable logic, only interfaces and shared types.

## What it provides

- **Model**: contracts for entities, resources, elements, cycles and the simulation context.
- **Flows**: contracts for composing and controlling flows (`IFlowContract` and its subtypes).
- **Location**: contracts for location and movement (`ILocation`, `IMovable`, `IRouter`).
- **Information**: contracts for listeners and information events.
- **Variables**: contracts for variables and storage.

## Expected use

The implementations live in `jades-core` and `jades-utils`. This module is used as a dependency to integrate or extend the simulation without coupling to internal details.
