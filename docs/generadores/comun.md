# Generación de modelos en JaDES: supuestos comunes

OSDi describe el conocimiento sin depender del tipo de modelo. Cómo se genera cada tipo de modelo, con qué supuestos y aproximaciones, y qué no se puede representar es responsabilidad de JaDES (decisión C12 de [osdi-1.4-fase0-inventario.md](../osdi-1.4-fase0-inventario.md)). Cada generador tiene su documento:

- [arbol.md](arbol.md): árboles de decisión exportados a Excel.
- [des.md](des.md): simulación de eventos discretos.
- [markov.md](markov.md): modelos de Markov (todavía no existen; solo el perfil previsto).

Este documento recoge los supuestos que no son conocimiento ni pertenecen a un solo generador.

## Valores por defecto de la población

Cuando la población no declara un dato, JaDES avisa y supone un valor. No son conocimiento: son supuestos de JaDES.

| Dato que falta | Supuesto | Dónde | Casos |
|---|---|---|---|
| Edad inicial | 18 años (0 en el cribado neonatal) | `PopulationWrapper.DEFAULT_AGE`, `NBSModel.getDefaultInitialAge` | P59, D02 |
| Sexo | 50 % de mujeres | `PopulationWrapper.DEFAULT_PROPORTION_OF_WOMEN` | P59, D02 |
| Esperanza de vida | 100 años (solo el árbol; parámetro sintético `DefaultLifeExpectancy`) | `SimpleModel` | P60 |
| Utilidad basal | 1 (solo el árbol; parámetro sintético `DefaultBaseUtility`) | `SimpleModel` | P63 |

Cómo usa cada generador estos valores está en su documento (p. ej., en el árbol la edad solo interpreta las edades de inicio y fin).

## Operaciones de los efectos

La operación de un `Effect` genérico depende del tipo de su magnitud (decisión D3; tabla completa en [known-limitations.md](../known-limitations.md); `EffectWrapper.resolveOperation`). Lo conceptual está en `OSDi.ttl` (`hasEffectMagnitude`, `Effect`). Son supuestos o comportamientos de JaDES, comunes a los generadores:

- Un hazard ratio sobre un tiempo hasta el evento **sin distribución** supone un tiempo exponencial y divide la media (con aviso).
- Un tipo de magnitud absoluto que no coincide con el del parámetro afectado lo sustituye, con aviso.
- Rechazos: una odds ratio fuera de una probabilidad, un hazard ratio fuera de una probabilidad o un tiempo y un estadístico de la incertidumbre como magnitud son `MalformedOSDiModelException`; un riesgo relativo sobre un tiempo es `UnsupportedOSDiFeatureException`.
- Las operaciones lineales (factor, razón, diferencia de medias) sobre una probabilidad no se recortan a [0, 1]; solo se avisa si los dos valores son deterministas.

## Utilidades absolutas

Una utilidad con `isDisutility = false` se convierte en la desutilidad (utilidad basal − u), en los dos generadores. Supuesto documentado: la utilidad absoluta y la basal tienen la misma referencia.
