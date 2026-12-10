# OSDi 1.4, fase 0: inventario

> **Archived on 2026-12-10.** This finished plan is kept in Spanish as a record. Its decisions are in the [ADRs](../adr/README.md), the conventions of each generator in [docs/generators/](../generators/common.md), and what is still pending in [pending.md](../pending.md). Some paths cited below no longer exist (e.g., `docs/generadores/`, now `docs/generators/`, and `docs/known-limitations.md`, merged into it).

Fase 0 de [osdi-1.4-transitions-plan.md](osdi-1.4-transitions-plan.md) (2026-11-29). Solo investigación: no cambia ningún fichero salvo este informe. Referencias a la copia de `jades-hta/src/main/resources/OSDi.ttl`, que es idéntica a la 1.3 publicada.

## 1. Resumen

- **Mecanismos sin uso:** las reglas secuenciales (`SequentialCombinationRule`, `hasFirst`, `hasNext`, `hasPrevious`) no las lee ningún generador ni aparecen en ningún fichero. `isSubProgressionOf` tampoco se lee ni se usa. `hasDuration` solo se usa en pautas.
- **Rutas (`Pathway`):** solo las lee el DES, y solo aparecen en `T1DM.ttl`, `OSDi_test_des.ttl` (D04) y el ejemplo de Coco. El árbol las rechaza.
- **El DES ya interpreta algunas cosas de forma distinta a lo que recomiendan C1, C3 y C5** (apartado 5): las intervenciones de `requires` se combinan con O; el parámetro y las rutas compiten en lugar de ser «en otro caso»; `requires` comprueba el estado actual, y una aguda nunca está en el estado.
- **C8 afecta a casi todos los ficheros de prueba:** hay unos 150 riesgos con `DI_Incidence`, `DI_Probability` o `DI_Proportion` sin periodo. Hoy el árbol los interpreta como probabilidad en el horizonte de la hoja y el DES como probabilidad anual, así que **el mismo dato ya significa cosas distintas en cada generador**. Hay que decidir qué significan antes de la fase 4, o W3 avisará en casi todos los casos.
- **El validador marcaría ahora mismo:** V2 en `OSDi_test.ttl` (previsto) y V7 en `T1DM.ttl` (no previsto: una ruta con una probabilidad y un riesgo relativo).
- **Hay comentarios de generación en 20 términos de `OSDi.ttl`,** y en uno hay una contradicción: el comentario de `AcuteManifestation` no coincide con el comportamiento de la fase 11.

## 2. Dónde se lee cada propiedad y qué la cubre

Rutas relativas a `jades-hta/src/main/java/es/ull/simulation/hta/osdi/`. Todos los wrappers están en `ontology/`.

| Término | Lectura | Árbol | DES | Ficheros que lo usan |
|---|---|---|---|---|
| `hasRiskCharacterization` | `ClinicalProgressionWrapper` (todos los valores), `AdverseEventWrapper` | `DiseaseSubTreeGenerator.getAdaptedRiskParameter`: usa **el primero** (con aviso si hay varios); rechaza una ruta (`Unsupported`); convierte el tiempo hasta el evento (D6) y admite como probabilidad Probability, Proportion, Incidence, Prevalence, BirthPrevalence, Sensitivity y Specificity (`AbstractModelFactory.getProbabilityParameterFromProbabilityTypes`) | `DiseaseProgressionRiskFactory.getPathwayInstances`: cada ruta es un proceso, y **todos los parámetros juntos** forman otro; las combinaciones admitidas son Probability, Proportion y Probability + RelativeRisk (`TimeToEventCalculatorFactory`), y la probabilidad se trata como **anual** | Casi todos los casos S, P, I, N; T1DM, PBD, BD, D01–D15, Coco |
| `Pathway` | `PathwayWrapper` (`requires`, `hasParameter`) | Rechazo (sin test, según `Claude.MD`) | `DiseaseProgressionRiskFactory.getPathwayInstance` / `createCondition` | T1DM (8 rutas), D04, Coco |
| `requires` | `PathwayWrapper`: solo progresiones e intervenciones | — | Progresiones con **Y** (`PreviousDiseaseProgressionCondition`: deben estar en el **estado actual**) e intervenciones con **O**; las dos partes, con Y | T1DM, D04, Coco |
| `hasParameter` (en una ruta) | `PathwayWrapper.riskParameters` | — | Riesgo de la ruta (Probability o Probability + RR) | T1DM (`ALB1_ALB2` tiene dos: Probability y RR), D04, Coco |
| `supersedesClinicalProgression` | `ClinicalProgressionWrapper` | Ignorado | `DiseaseFactory` → `disease.addExclusion`; `Patient`: lo superado sale del estado y ya no puede aparecer (`mustBeExcluded`); también en `DESInterventionTarget` | T1DM (16 pares, varios simétricos), `OSDi_test.ttl` (Severe → Normal) |
| `isSupersededByClinicalProgression` | Solo se escribe, en `ClinicalProgressionWrapper.create` | — | — | Ninguno |
| `hasSubProgression` | `DiseaseWrapper.populateReverseManifestationToDevelopmentMap` (solo desarrollo → manifestación; otra combinación es `Malformed`) y `OSDiWrapper.improveClinicalProgressionsConsistency` | Manifestaciones propias de un desarrollo | No se simulan desarrollos (aviso) | S14–S19, S22, S23, P16, I01, I04, N16 |
| `isSubProgressionOf` | No se lee | — | — | Ninguno |
| `hasNext` / `hasPrevious` / `hasFirst` | No se leen | — | — | Ninguno |
| `affectsProgressionElement` | `ProgressionCombinationRuleWrapper` y `OSDiWrapper.improveClinicalProgressionsConsistency` | Reglas de alternativas y coexistencia; la secuencial se trata como coexistencia | Todas las reglas se ignoran con aviso (`DiseaseFactory`) | Casos S, P, I, N con reglas; `OSDi_test.ttl` |
| `hasProgressionElement` | `OSDiWrapper.improveClinicalProgressionsConsistency` (solo con una enfermedad como sujeto) | — | — | Todos. **Ninguno lo usa con una regla como sujeto** |
| `hasNullProgression` | `ProgressionCombinationRuleWrapper` | Rama «ninguno» del grupo de alternativas | — (reglas ignoradas) | S06–S09, S12, S13, S16, S19, S24, P01–P27, P53, I01, N01–N03, N08–N12, `OSDi_test.ttl` |
| `hasInitialProportion` | `PopulationWrapper` | Rechazo (N07) | `OSDiDiseaseProgression`, `DESInterventionTarget`, `DiseaseFactory` | D05, N07 |
| `hasOnsetAge` / `hasEndAge` | `ClinicalProgressionWrapper` → `TemporalConstraint` | Ventanas de la hoja; objetivo con ventana: `Unsupported` (N35) | `OSDiDiseaseProgression`; objetivo con ventana: `Unsupported` | P17–P23, P51, P59, P61, P66, I02, N05, N35, PBD, BD |
| `hasDuration` | `StrategyCosts` (pautas) | Solo pautas | Duración de la condición para el éxito de una estrategia (según el comentario) | Solo pautas (P36–P39) |
| `hasFrequency` | `DiseaseSubTreeGenerator.getEpisodeFrequency`, `StrategyCosts`, `DiseaseFactory` (objetivo agudo) | Multiplica los pagos de una vez de una aguda (fase 11); se ignora en un objetivo agudo (P64); con efectos sobre la LE, `Unsupported` (N36) | Solo en el objetivo agudo (D07) | P30, P55, P56, P64, pautas, D07, N36 |
| `Stage` | `DiseaseWrapper` | Objetivo: `Unsupported`; en general, sin test | Como una manifestación crónica | T1DM (`T1DM_Stage_CHD`) |

### Defectos y riesgos anotados (fuera del alcance; no los toco)

- `DiseaseWrapper.reverseCombinationRuleComponents` asigna **una sola regla** a cada elemento. Si un elemento está en dos reglas, gana la última sin aviso. Es justo el caso que V1 debe detectar.
- `ClinicalProgressionWrapper.create` documenta que `exclusions` son las progresiones que **esta** supera, pero escribe `individuo isSupersededByClinicalProgression excluida`, que es la relación inversa. Parece invertido; no tiene test.
- DES: una aguda no entra nunca en el estado del paciente (`Patient`), así que una ruta que `requires` una aguda **no se dispara nunca, sin aviso**. Es el caso de Coco (mastoiditis requiere OMA), que todavía no se genera con JaDES.
- Árbol: con varios riesgos se usa el primero por IRI, con aviso. En T1DM, `ALB2` tiene tres (dos parámetros y una ruta).

## 3. Texto sobre generación

### 3.1 `OSDi.ttl`

He clasificado los comentarios en inglés que mencionan árboles, simulación, DES o el comportamiento de «la aplicación». Los comentarios en español son traducciones de estos y siguen la misma clasificación.

| Término | Clasificación | Qué se queda (conceptual) | Qué se mueve (generación) |
|---|---|---|---|
| `AcuteManifestation` | Mixto | Definición; pagos por episodio, de una vez; la utilidad de una vez es una pérdida de AVAC | «In a decision tree, an acute manifestation represents a single episode…»; «A decision tree ignores the frequency… cannot represent one that only defines a frequency»; «Annual costs… ignored both in decision trees and DES». **Contradicción:** desde la fase 11, el árbol sí usa la frecuencia (P30, P55) y admite una aguda sin riesgo con frecuencia (P56) |
| `AdverseEvent` | Mixto | Todo, salvo el paréntesis | «(… or a time to event in a simulation)»: pasa a ser qué mide el riesgo (C8) |
| `StrategyOutcome` | Mixto | Definición y pagos | «(decision trees reject cycles)». Además, «cannot go back to a strategy already applied» es una limitación del árbol presentada como regla conceptual; con C11 debería pasar a ser conocimiento válido que el árbol rechaza |
| `SuccessOutcome`, `failsIf` | Mixto | El éxito llega con la duración de la condición | Reescribir «In a simulation, …» sin mencionar el tipo de modelo |
| `hasDuration` | Mixto | Duración en años; el paso de una secuencia termina al expirar | Igual: reescribir «In a simulation, …» |
| `hasCostCombinationMethod`, `hasDisutilityCombinationMethod` | Mixto | Se aplica al conjunto de elementos activos a la vez; ADD, ADD_DISTINCT, MAX; los pagos de una vez se suman siempre | «in a decision tree, the items along the path to each leaf; in a discrete-event simulation, the state of the patient between two consecutive events» |
| `hasLifeExpectancyReductionCombinationMethod`, `hasMortalityRateCombinationMethod` | Mixto | Ídem; la razón de tasas se aplica antes que la reducción | Lo anterior, más «by dividing the life expectancy by the combined rate» (LE / RR), que es una aproximación del generador (supone supervivencia exponencial) |
| `hasEffectMagnitude`, `DI_HazardRatio` | Mixto | Operación según el tipo de la magnitud | «assuming an exponential time» (aproximación) y «should produce a warning» (comportamiento de la aplicación) |
| `Effect` | Mixto | Qué hace cada subclase | «the order is decided by the application; the suggested order…»: el orden es una decisión conceptual (D3), así que debe declararse, no sugerirse |
| `hasEvaluationTime` | Mixto | Definición | «Without an evaluation time, a decision tree assumes that the outcome happens at the start of the strategy» |
| `hasFrequency` | Mixto | Aplicaciones por periodo (pauta); episodios por año (aguda) | «In a decision tree, the frequency does not change the structure of the tree…» |
| `hasOutcomeRisk` | Mixto | Probabilidad por episodio o tiempo hasta el evento | «(used by decision trees)», «(used by simulations)», «the application converts one into the other…» |
| `hasRiskCharacterization` | Mixto | Progresiones sin riesgo (conceptual) | «Both decision trees and discrete-event simulations should interpret…»; «(or a time to event in a simulation)» |
| `hasTimeHorizon` | Mixto | Horizonte en años | «applied to a simulation»; «In a decision tree, it limits the life years of each leaf…» |
| `hasIntervention` | Conceptual con un matiz | Todo | «during the whole simulation» → «during the whole time horizon» |
| `Model` | Conceptual | «that can be simulated» es genérico | — |
| `DecisionTreeModel`, `DiscreteEventSimulationModel`, `MarkovModel` | **Pregunta abierta** | Son clases de tipo de modelo dentro de la ontología. ¿Encajan con el principio rector (el tipo de modelo es una elección de generación) o se mantienen como una petición del usuario? | — |

Comentarios que la fase 1 tiene que completar: `hasOnsetAge` (solo habla de manifestaciones y no dice que delimita una ventana), `hasEndAge`, `Pathway`, `requires` y `supersedesClinicalProgression` (sin semántica precisa), `AlternativeCombinationRule` y `hasInitialProportion`.

Comprobaciones de la fase 1 sobre la copia actual:

- `isSubProgressionOf` no declara `owl:inverseOf`.
- `Disease` tiene la restricción `hasRiskCharacterization only (Parameter or Pathway)`. El dominio de `hasRiskCharacterization` es `AdverseEvent ⊔ ClinicalProgressionElement`, y `Disease` es disjunta de ambas. Así que la restricción no es incoherente por sí misma (un `only` se cumple sin valores), pero usarla con una enfermedad sí lo es. Por eso conviene quitarla, como dice el plan.
- `hasProgressionElement` tiene como dominio `Disease ⊔ ProgressionCombinationRule`, pero ningún fichero lo usa con una regla.

### 3.2 `Claude.MD`, «Semántica de OSDi decidida»

| Bloque | Clasificación | Notas |
|---|---|---|
| Combinación de pagos y efectos | Mixto | «Esperanza de vida de una hoja: MAX(0, LE / IMR − LER)» es del árbol |
| Magnitud de los efectos (D3) | Mixto | Operación por tipo y orden: conceptual. «Exponencial, con aviso» y la clasificación de los rechazos (`Unsupported`): generación |
| Utilidades | Conceptual | Quitar «igual que en el DES» |
| Horizonte temporal (árbol) | Generación | Salvo: en años; un horizonte no positivo es incoherente |
| Población sin edad o sexo (D10) | Supuestos de JaDES | No son del conocimiento ni de un solo generador. **Propuesta:** un apartado de «supuestos comunes de JaDES» (nivel canónico) |
| Ventanas temporales | Mixto | Significado: conceptual. Fórmulas de Inicio, Fin, VA y pagos de una vez: árbol |
| Progresiones sin riesgo | Mixto | «No generan nodo» y «rama por defecto»: árbol |
| Muerte inmediata de una progresión | Mixto | «Ocurre en su aparición»: conceptual; el resto, árbol |
| Árbol trivial | Generación | — |
| Manifestaciones agudas (árbol) | Generación, salvo la frecuencia en episodios por año | Que el riesgo sea «la probabilidad de que ocurra el episodio» depende de C8 |
| Objetivo de las intervenciones (D1) | Mixto | Objetivo, tiempo 0 y casos `Malformed`: conceptual. Subapartados del árbol y del DES: generación |
| Estrategias (D2) | Mixto | Sustitución por tipo: conceptual. El coste anualizado de una pauta (r·c) es una aproximación del árbol |
| Resultados de estrategias (D4–D7) | Mixto | Jerarquía, `failsIf` y tiempo de evaluación: conceptual. Expansión bajo las hojas, 1 − e^(−τ/T) y rechazos `Unsupported`: árbol |
| Efectos adversos (D8) | Mixto | Concepto y regla para quien modela: conceptual. Expansión: árbol |
| Cribado neonatal | Mixto | Reglas `Malformed`: conceptual. Ramas y costes: árbol |
| Sexo de la población (DES) | Mixto | Significado de `hasSex` (proporción, primer y segundo orden): conceptual. Sorteo Bernoulli: DES |
| Divergencias árbol–DES | Generación | Se reescriben a partir de los perfiles (fase 8) |

## 4. Ficheros afectados por el validador conceptual

Comprobado con rdflib sobre las tripletas de cada fichero (sin razonador).

| Regla | Ficheros | Detalle |
|---|---|---|
| V1 | Ninguno | Ningún elemento está en dos reglas |
| V2 | `OSDi_test.ttl` | `TEST_SevereDevelopment supersedes TEST_NormalDevelopment`, ambos en `TEST_DevelopmentSet` (alternativas) |
| V3 | Ninguno | No hay ciclos de `hasSubProgression`. T1DM tiene `supersedes` simétricos (ANGINA, HF, MI y STROKE se superan entre sí), que con C11 son válidos |
| V4–V6 | Ninguno | No se usan reglas secuenciales |
| V7 | **`T1DM.ttl`** | `T1DM_Manif_Pathway_ALB1_ALB2` tiene dos parámetros (Probability y RelativeRisk) y ninguno es `hasTransitionRisk`. Lo mismo pasa con varios elementos con dos `hasRiskCharacterization` (probabilidad + RR): CHD, NEU, ALB1, ALB2 |
| W1 | Ninguno | Ninguna ruta `requires` una intervención |
| W2 | Ninguno | — |
| W3 | Casi todos | Riesgos sin periodo: `DI_Incidence` (≈111, todos los casos de árbol), `DI_Probability` (≈28: P, D, T1DM, Coco), `DI_Proportion` (12: PBD, BD) |
| W4 | Según cómo se defina | Con la definición actual, avisaría en todo destino condicionado: ANGINA, HF, MI y STROKE sin CHD en T1DM; mastoiditis sin OMA en Coco; D04. Es justo lo que quiere decir `requires` |

Ejemplos de validación (`jades-hta/examples/`): `evans1997-migraine` no tiene riesgos de progresión, solo resultados de estrategias. `coco2007-otitis` tiene una ruta (`COCO_Mastoiditis_Pathway`, requiere `COCO_AOM`, aguda) y dos efectos adversos con `DI_Probability`. Ninguno usa `hasStrategy` en una intervención. Sus copias publicadas en el repositorio de OSDi importan la 1.3.

## 5. Importaciones y versión

- `OSDiWrapper.Builder.build` lee el `owl:versionIRI` de la copia local y lo mapea al núcleo con `SimpleIRIMapper`. Cualquier versión funciona en local si las importaciones coinciden.
- Todas las ontologías de prueba (11), los dos ejemplos y sus `catalog-v001.xml` importan `<https://w3id.org/ontologies-ULL/OSDi/1.3>`. También lo menciona `examples/evans1997-migraine/README.md`.
- `TestOSDiPublishedCopy` ya admite un borrador:
  - con `owl:versionInfo` acabado en `-dev`, omite la comparación de la huella;
  - exige que `versionIRI` sea `…/OSDi/<versión sin -dev>` y que `priorVersion` sea distinto;
  - exige que todas las importaciones de `src/test/resources` y `examples` (y las menciones «OSDi ontology, version x») coincidan con la versión.

  Para el borrador `1.4-dev` hay que cambiar a la vez la cabecera, 13 importaciones, los dos catálogos y las menciones. No hace falta tocar el test.
- `TestOSDiCompliance` exige que cada término «core» de los enums exista en `OSDi.ttl`. Los términos nuevos (`hasOrigin`, `hasTransitionRisk`, `DeathTransition`, `hasReferencePeriod`…) deben añadirse a `OSDiObjectProperty`, `OSDiClass` y `OSDiDataProperty` en la misma fase que la ontología.

## 6. Decisiones conceptuales C1–C12

Cada fila trae la recomendación del plan, un ejemplo clínico y lo que ha mostrado el inventario. **Las fases 3 a 10 no empiezan sin tu confirmación.**

| Id | Pregunta | Recomendación | Ejemplo clínico | Hallazgos del inventario |
|---|---|---|---|---|
| C1 | Varios `requires` en una ruta, ¿Y u O? | Y; para O, varias rutas | Insuficiencia renal terminal desde microalbuminuria **y** hipertensión | El DES combina las progresiones con Y y **las intervenciones con O**. Ningún fichero tiene una ruta con varias intervenciones. Con C1, el DES cambia sin romper tests |
| C2 | Varias rutas aplicables al mismo destino | Riesgos que compiten (las intensidades se suman) | T1DM: ESRD desde ALB1 y desde ALB2 | Es lo que hace el DES |
| C3 | Parámetro de riesgo y además rutas | El parámetro es el riesgo «en otro caso» | T1DM: ESRD tiene una incidencia general y rutas desde ALB1 y ALB2; la incidencia general sería la de quien no tiene nefropatía | **El DES hoy los hace competir:** el parámetro se aplica a todos, también a quien tiene ALB1 o ALB2. Con C3 cambian los resultados de T1DM en el DES (ESRD, ALB2, LEA). Ningún test fija esos valores |
| C4 | Ni ruta aplicable ni parámetro | Destino inalcanzable en ese contexto; aviso | Angina sin cardiopatía coronaria en T1DM | **Propuesta:** W4 solo cuando el destino es inalcanzable **en todos** los contextos. Un destino condicionado es justo lo que quiere decir `requires`, y avisar siempre llenaría de avisos T1DM, Coco y D04 |
| C5 | `requires` sobre una aguda | Haber tenido al menos un episodio antes | Coco: mastoiditis tras una OMA | El DES no lo soporta: una aguda nunca está en el estado, así que la ruta no se dispara (sin aviso). **Falta decidir el caso crónico:** el DES exige que el elemento **esté presente ahora**. En T1DM eso importa: ALB2 supera a ALB1, y si `requires ALB1` significara «lo tuvo alguna vez», quien está en ALB2 seguiría expuesto a la ruta ALB1 → ESRD, además de a la de ALB2 → ESRD. **Propuesta:** crónica o desarrollo = presente ahora; aguda = al menos un episodio antes |
| C6 | Riesgo y `hasDuration` dentro de una regla secuencial | El riesgo es el de pasar desde el paso anterior; `hasDuration` es el tiempo de permanencia y compite con él | Fases de una infección: aguda → crónica | Sin uso en ningún fichero ni generador |
| C7 | `hasOrigin` | Exige estar en el origen y lo termina al dispararse | Fibrosis F2 → F3 | En T1DM hoy se expresa como `requires ALB1` + `ALB2 supersedes ALB1`. Con C5 (crónica presente) y C7, `hasOrigin ALB1` es equivalente, y la expansión debe dar el mismo grafo |
| C8 | Referencia temporal del riesgo | Cada riesgo declara qué mide; un `DI_Probability` sin periodo genera un aviso | Penetrancia de una mutación (de por vida) frente a una incidencia anual | **Faltan tres cosas.** (a) Qué significan `DI_Incidence`, `DI_Proportion` y `DI_Prevalence` como riesgo: hoy son la mayoría, y el árbol las trata como probabilidad en el horizonte de la hoja mientras el DES trata `DI_Probability` como anual. (b) La **probabilidad por episodio o por aplicación**, que ya usan `hasOutcomeRisk` y `AdverseEvent`, y que es la natural para la mastoiditis de Coco (por cada OMA). (c) Cómo se migran los ~150 riesgos existentes: ¿un periodo por defecto declarado en cada fichero o caso por caso? Además, ya existe `hasPeriod` (propiedad de objeto, en horas, para pautas); conviene decidir si `hasReferencePeriod` lo reutiliza o es distinta |
| C9 | Representación de la muerte | `DeathTransition` ⊑ `Pathway`, origen opcional | Muerte por ictus | Hoy hay `InstantDeathEffect`, la reducción de la esperanza de vida y la tasa de mortalidad. Hay que decidir cómo convive con ellos (¿`InstantDeathEffect` es una forma abreviada de `DeathTransition`?) |
| C10 | Alternativas y `supersedes` en el mismo par | Las alternativas son heterogeneidad fija; `supersedes` es un cambio en el tiempo; las dos a la vez, error | Subtipos de una enfermedad frente a progresión de leve a grave | `OSDi_test.ttl` incumple esta regla (V2). Lo usan `TestOSDiCompliance`, `TestOntology`, `TestHTAExcelGeneration` y `TestSingleDiseaseAndPopulationDecisionTreeModelGeneration` |
| C11 | Transiciones hacia atrás y ciclos | Válidos | Clases NYHA que suben y bajan | T1DM ya tiene `supersedes` simétricos. La regla de `StrategyOutcome` «cannot go back to a strategy already applied» debería pasar a ser una limitación del árbol (apartado 3.1) |
| C12 | Dónde van las notas de generación | `docs/generadores/<tipo>.md` y el Javadoc; opcionalmente, `osdi:modelGenerationNote` | — | Hay 20 comentarios mixtos (apartado 3.1) |

### Decisiones tomadas

- **C1 (2026-11-29):** varios `requires` en la misma ruta se combinan con Y, también cuando son intervenciones. Un O se modela con varias rutas. Consecuencia para el DES (fase 8): las intervenciones dejan de combinarse con O en `DiseaseProgressionRiskFactory.createCondition`. Hay que revisarlo junto con C2: si un paciente cumple las condiciones de dos rutas al mismo destino, las dos se aplican a la vez.
- **C2 (2026-11-29):** varias rutas aplicables al mismo destino son riesgos independientes que compiten: sus intensidades se suman y gana el primer evento. Es una afirmación conceptual, válida para cualquier tipo de modelo; el árbol y Markov la aproximan según su perfil (F2). Consecuencias:
  - Con C1, un O expresado con varias rutas acumula los riesgos cuando el paciente cumple las condiciones de más de una. Un O «con un único riesgo» no se puede expresar con rutas; si hiciera falta, requeriría vocabulario nuevo (no previsto).
  - Sumar intensidades exige expresar cada riesgo como una tasa. Las conversiones dependen de C8 (qué mide cada riesgo y con qué periodo).
- **C3 (2026-11-29):** el parámetro de riesgo de un elemento es su riesgo cuando el paciente no cumple las condiciones de ninguna de sus rutas. Si cumple las de una ruta, se aplica el riesgo de esa ruta en lugar del parámetro, no además de él; si cumple las de varias, compiten entre ellas (C2). Ejemplo: en T1DM, ESRD tiene un riesgo, generalmente menor, sin nefropatía, y otro, generalmente mayor, desde ALB1 o ALB2. Lo ideal sería expresar el riesgo condicionado con un RR o un OR sobre el riesgo general (un `Effect`), pero a menudo la evidencia solo da el riesgo de cada subgrupo, y las rutas permiten representarlo tal cual. Consecuencias:
  - El DES hoy hace competir el parámetro con las rutas (apartado 2). Es un defecto frente a esta semántica, que se corrige en la fase 8; cambiarán los resultados de T1DM en el DES (ESRD, ALB2, LEA), que ningún test fija.
  - Una ruta sin condiciones (sin `requires` ni origen) se aplica siempre y deja sin efecto el parámetro. Propuesta: aviso del validador conceptual (W5).
  - Una ruta que solo `requires` una intervención sustituye al parámetro en los pacientes que la reciben. Si además hay un `Effect` de esa intervención sobre el parámetro, se aplica W1.
- **C4 (2026-11-29):** se mantiene la semántica actual de los elementos sin riesgo: sin parámetro y sin rutas, el elemento está siempre presente en su contexto o es el miembro por defecto de un grupo de alternativas. C4 solo se aplica a los elementos con rutas: si un elemento tiene rutas y no tiene parámetro, fuera de las condiciones de sus rutas es inalcanzable. W4 avisa solo si el elemento es inalcanzable en todos los contextos (p. ej., todas sus rutas requieren elementos que nunca aparecen). Que un destino dependa de otro (angina sin cardiopatía coronaria en T1DM, mastoiditis sin OMA en Coco) no genera aviso.
- **C5 (2026-11-29):** `requires` significa siempre «presente ahora», sea cual sea el tipo de elemento.
  - Crónica, etapa o desarrollo: el paciente la tiene en ese momento. Una superada (`supersedes`) o curada ya no cuenta.
  - Aguda: durante el episodio. La ruta describe una complicación del episodio y se evalúa en cada uno, con un riesgo por episodio (C8). Ejemplos: mastoiditis durante una OMA (Coco), sepsis durante una neumonía. Si la aguda declara `hasDuration`, la ruta está activa mientras dura el episodio.
  - La historia se expresa con una propiedad nueva en la 1.4, `requiresHistoryOf` (dominio `Pathway`, rango `ClinicalProgressionElement`): el paciente ha tenido el elemento alguna vez, esté presente o no. Vale igual para agudas y crónicas, también las superadas o curadas. Ejemplo: un infarto previo aumenta el riesgo de insuficiencia cardiaca años después. Con C1, todos los `requires` y `requiresHistoryOf` de una ruta se combinan con Y. Es la característica F6 del analizador.
  - Consecuencias: el DES hoy cumple esta semántica con las crónicas, pero con las agudas la ruta no se dispara nunca, porque una aguda no entra en el estado del paciente; se corrige en la fase 8. `requiresHistoryOf` se añade al vocabulario de la fase 3, con su caso en las pruebas de la fase 4 y su expansión en la fase 5.
- **C6 (2026-11-29):** en una regla secuencial, el riesgo del paso i+1 es el de pasar a él desde el paso i, mientras el paciente está en el paso i. `hasDuration` del paso i es su tiempo de permanencia máximo. Al salir del paso i, este termina.
  - El paso i+1 no tiene riesgo: al agotarse la duración del paso i, el paciente pasa al paso i+1 (cambio determinista; es coherente con C4, porque su contexto es haber terminado el paso anterior). Ejemplo: «postinfarto temprano» (1 año) → «postinfarto tardío».
  - El paso i+1 tiene riesgo y el paso i tiene duración: compiten, y gana el primero. Si se agota antes la duración, el paciente sale de la secuencia sin llegar al paso i+1. Ejemplo: «episodio de depresión mayor» (0,5 años) → «depresión resistente» (0,2 al año); sin progresar en 0,5 años, el episodio remite.
  - El paso i+1 tiene riesgo y el paso i no tiene duración: solo cuenta el riesgo, y el paciente permanece en el paso i hasta que se dispare.
  - Derivado (confirmado): el riesgo del primer paso es el de entrar en la secuencia desde su contexto, como cualquier otro elemento; la duración del último paso hace que el paciente salga de la secuencia al agotarse.
- **C7 (2026-11-29):** una ruta con `hasOrigin F` exige que el paciente esté en F y termina F cuando se dispara la transición. Es la forma natural de las transiciones encadenadas (fibrosis F2 → F3). No impide que F vuelva a aparecer por otra vía.
- **`supersedes` (2026-11-29, completa la expansión de la fase 5):** `E supersedes F` significa que (1) toda llegada a E termina F, por cualquier vía, y (2) mientras el paciente tiene E, F no puede aparecer. Hace falta además de `hasOrigin` cuando E llega por una ruta que no sale de F (eventos cardiovasculares de T1DM, que requieren CHD) y para impedir que F reaparezca por su propio riesgo (T1DM: `hasOrigin ALB1` en ALB1 → ALB2, más `ALB2 supersedes ALB1`). El bloqueo (2) es lo que ya hace el DES (`Patient.mustBeExcluded`).
  - **Pares simétricos (2026-11-29, opción b):** el bloqueo (2) no se aplica si F también supera a E. Un par simétrico significa «el último sustituye al anterior» (angina → infarto → IC en T1DM); un par en un solo sentido, exclusión irreversible (ESRD supera a ALB1). Consecuencia: el DES hoy bloquea también en los pares simétricos, así que solo deja ocurrir el primer evento cardiovascular de T1DM; se corrige en la fase 8 y cambian sus resultados, que ningún test fija.
- **C8 (2026-11-29):** referencia temporal del riesgo.
  - **C8a.** Cada riesgo declara qué mide: probabilidad en un periodo (`DI_Probability` + `hasReferencePeriod`, en años), probabilidad de por vida dentro de su contexto y su ventana de edades (`DI_LifetimeProbability`, nuevo; p. ej., penetrancia), tasa por año (`DI_Rate`, nuevo), tiempo hasta el evento (`DI_TimeToEvent`, con su distribución) o probabilidad por evento desencadenante. La última no tiene tipo propio: es un `DI_Probability` sin periodo cuyo contexto es un evento (ruta que `requires` una aguda, `AdverseEvent`, `StrategyOutcome`), y no genera W3.
  - **C8b.** `DI_Incidence` con `hasReferencePeriod` es una incidencia acumulada (probabilidad en ese periodo); una tasa de incidencia se declara con `DI_Rate`; sin periodo, W3. `DI_Proportion` como riesgo equivale a una probabilidad de por vida. `DI_Prevalence` no es un riesgo, sino una proporción inicial; como riesgo, aviso.
  - **C8c.** Un riesgo 1.3 sin referencia temporal queda «sin referencia declarada» (W3). Cada generador declara su supuesto y lo informa como aproximación: el árbol, probabilidad en la vida de la hoja; el DES, probabilidad anual (lo que hacen hoy). La divergencia actual queda a la vista.
  - **C8d.** Migración en la fase 10: los casos de árbol (≈111 `DI_Incidence`) pasan a `DI_LifetimeProbability` (no cambia ningún valor esperado); T1DM y los casos D, a `DI_Probability` + `hasReferencePeriod` de 1 año; PBD y BD, a `DI_LifetimeProbability`.
  - **C8e.** `hasReferencePeriod` es una propiedad de objeto hacia un `Parameter` (como `hasOnsetAge` o `hasDuration`), en años. No se reutiliza `hasPeriod` (pautas, en horas).
  - **OWL-Time:** no se usa en la 1.4 (opción A). En la 1.5 se importará para declarar la unidad de los parámetros temporales (`time:TemporalUnit`), con la unidad actual de cada propiedad como valor por defecto (opción B), lo que corregirá también la incoherencia de unidades (`hasPeriod` en horas, el resto en años, `hasTimeHorizon` como número). Se descarta usar `time:Duration` y `time:Interval` (opción C): sus valores son literales y las cantidades temporales de OSDi son parámetros con incertidumbre.
- **C9 (2026-11-29, opción b):** la muerte es el destino de una `DeathTransition` ⊑ `Pathway`, que cuelga de la enfermedad con una propiedad nueva, `hasDeathTransition` (dominio `Disease`). El origen (`hasOrigin`) y las condiciones (`requires`, `requiresHistoryOf`) son opcionales; sin ellos, es una mortalidad específica de la enfermedad para todos los que la tienen. El riesgo es de cualquier tipo de C8a.
  - La mortalidad específica es absoluta y compite (C2) con la mortalidad de fondo de la población. Hoy la única expresión de esta es `hasLifeExpectancy`; con ella, cada generador declara su supuesto como aproximación (tasa constante 1 / LE, el mismo que ya implica `IncreasedMortalityRateEffect`, de modo que la esperanza de vida con una muerte específica de tasa μ es 1 / (IMR / LE + μ)).
  - Se mantienen `InstantDeathEffect` (forma abreviada de una `DeathTransition` desde el elemento, disparada en su aparición, con probabilidad por evento; se expande así en la fase 5), `IncreasedMortalityRateEffect` (modifica la mortalidad de fondo) y `LifeExpectancyReductionEffect` (resumen agregado).
  - W6 (nuevo): un elemento con `LifeExpectancyReductionEffect` o `IncreasedMortalityRateEffect` y además una `DeathTransition` desde él puede contar dos veces la misma mortalidad.
  - 1.5: tablas de mortalidad por edad en `Population`, junto con las unidades de OWL-Time; con ellas deja de hacer falta el supuesto exponencial.
  - Hallazgo: el DES no lee `hasLifeExpectancy`; usa tablas de mortalidad españolas fijas en el código (`OSDiPopulation.initializeDeathCharacterization` → `EmpiricalSpainDeathSubmodel`). Es una divergencia con el árbol que hay que declarar en el perfil del DES y en `docs/generadores/des.md`.
- **C10 (2026-11-29):** una regla de alternativas describe heterogeneidad (subtipos o cursos): cada paciente recibe uno de sus miembros al entrar en el contexto (la enfermedad o, para las manifestaciones propias, su desarrollo), y el reparto queda fijado; no es una transición. `supersedes` describe un cambio a lo largo del tiempo (C7). Las dos en el mismo par son incoherentes (V2). «Empiezan repartidos y luego algunos progresan» se expresa con la regla de alternativas más una ruta con `hasOrigin` y su riesgo. Migración (fase 10): en `OSDi_test.ttl` se quita `TEST_SevereDevelopment supersedes TEST_NormalDevelopment` y se mantienen las alternativas; solo lo usan tests del árbol, que ignora `supersedes`, así que no cambia ningún resultado.
- **C11 (2026-11-29):** las transiciones hacia atrás y los ciclos de transiciones son conocimiento válido (clases NYHA que suben y bajan, remisión de la hepatitis C, cáncer que remite y recae). Se expresan con rutas con `hasOrigin` en los dos sentidos, y con `supersedes` simétricos si hace falta el bloqueo (C7). Un generador que no los represente (el árbol, F4) los rechaza de forma explícita. Los ciclos de `hasSubProgression` siguen siendo un error (V3), porque son estructurales.
  - **Secuencias:** una regla secuencial solo describe el avance. Una ruta hacia atrás entre dos pasos (p. ej., remisión del paso 2 al 1) se declara fuera de la regla, con `hasOrigin`. V4 solo comprueba los `supersedes` en un solo sentido contrarios a `hasNext`; un par simétrico entre pasos es válido.
  - **Cadenas de estrategias:** volver a una estrategia ya aplicada también es conocimiento válido. El árbol lo rechaza (N23) como limitación de su perfil, no como incoherencia. En la fase 2 se reescribe el comentario de `StrategyOutcome`; el comportamiento no cambia.
- **C12 (2026-11-29):** las notas de generación van solo en `docs/generadores/<tipo>.md` y en el Javadoc. No se crea `osdi:modelGenerationNote`: las convenciones son de JaDES, no de OSDi (otra herramienta podría generar con otras), y en la ontología se duplicarían y obligarían a publicar versiones por cambios de JaDES. La ontología (comentario de la cabecera o `README` publicado) incluye una frase general: la generación de modelos concretos (supuestos, aproximaciones, limitaciones) es responsabilidad de cada herramienta. En la fase 2, los 20 comentarios mixtos se reducen a su parte conceptual y el resto pasa a `docs/generadores/arbol.md` y `des.md`.
- **Modificadores del riesgo (2026-11-29, opción b del punto 3 del apartado 7):** propiedad nueva `hasRiskModifier` (dominio `ClinicalProgressionElement ⊔ Pathway`, rango `Parameter`): un parámetro relativo (RR, HR, OR, factor), normalmente dependiente de atributos del paciente, que modifica el riesgo base según su tipo (tabla de D3). No es un `Effect`: forma parte de la ecuación de riesgo. Ejemplo: T1DM, riesgo = p × (HbA1c / 10)^β; el efecto de la intervención actúa sobre HbA1c. El riesgo base va en `hasRiskCharacterization` (elemento) o `hasTransitionRisk` (ruta). V7 exige exactamente un riesgo base, y que los modificadores sean relativos. Un modificador que depende de un atributo marca F9. Migración (fase 10): T1DM (CHD, NEU, ALB1, ALB2 y la ruta ALB1 → ALB2).
- **Supuestos comunes de JaDES (2026-11-29):** los supuestos que no son conocimiento ni de un solo generador (D10: edad, sexo; P60: esperanza de vida; P63: utilidad basal) se documentan en `docs/generadores/comun.md`, y el perfil de cada generador remite a él.
- **Clases de tipo de modelo (2026-11-29):** `DecisionTreeModel`, `DiscreteEventSimulationModel` y `MarkovModel` se mantienen. Su comentario aclara (fase 2) que expresan el tipo de modelo que pide el usuario, no una propiedad del conocimiento; el analizador de adecuación puede advertir si el tipo pedido no es adecuado.
- **1.3.1 (2026-11-29):** las fases 1 y 2 se publican como 1.3.1 al terminar la fase 2. Después empieza el borrador `1.4-dev`, con `owl:priorVersion` 1.3.1.

## 7. Decisiones que propongo añadir

Todas decididas el 2026-11-29 (ver «Decisiones tomadas»).

1. **C5 para el caso crónico** (apartado 6): presente ahora.
2. **C8 ampliado** (apartado 6): el significado de `DI_Incidence`, `DI_Proportion` y `DI_Prevalence`; la probabilidad por episodio; la migración de los ficheros existentes y su relación con `hasPeriod`.
3. **V7 frente a «probabilidad + RR»:** el DES acepta hoy una probabilidad y un riesgo relativo como riesgo conjunto (T1DM). Hay dos opciones:
   - (a) V7 lo admite como forma abreviada, con el RR aplicado a la probabilidad;
   - (b) se migra T1DM y el RR pasa a ser un `Effect` o un parámetro modificador de `hasTransitionRisk`.

   Recomiendo (b) por el principio de «los parámetros se representan como vienen de la evidencia». Así V7 no necesita excepciones.
4. **W4** solo para destinos inalcanzables en todos los contextos.
5. **Supuestos comunes de JaDES** (D10 y similares) como apartado propio del nivel canónico.
6. **Clases de tipo de modelo** (`DecisionTreeModel`, etc.): ¿se mantienen como petición del usuario?
7. **Publicación como 1.3.1** de las fases 1 y 2: con este inventario, la fase 2 toca 20 comentarios sin cambiar el comportamiento, así que es viable publicarla por separado. Tú decides.
