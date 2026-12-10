# JaDES — guía para Claude Code
 
JaDES es una librería Java de simulación para evaluación económica de tecnologías sanitarias. El módulo `jades-hta` genera modelos a partir de la ontología **OSDi** (OWL, Turtle, versión 1.4, IRI `https://w3id.org/ontologies-ULL/OSDi`; copia local en `jades-hta/src/main/resources/OSDi.ttl`). Hoy genera árboles de decisión exportados a Excel y modelos de simulación de eventos discretos (DES); en el futuro, también modelos de Markov. OSDi es un modelo conceptual que no depende del tipo de modelo: ver el principio rector.
 
Responde en español pero toda la codificación y comentarios deben estar en inglés.

## Principio rector: OSDi es un modelo conceptual

OSDi representa el **conocimiento** sobre una intervención sanitaria que se quiere evaluar (la enfermedad, su progresión, la población y las intervenciones) tal como lo describe la evidencia. No es la especificación de un árbol, de un DES ni de un modelo de Markov: esos modelos se **generan** después a partir del conocimiento.

- **Tres niveles que no se mezclan:**
  1. **Semántica conceptual**, en `OSDi.ttl` (`rdfs:comment`): qué significa cada clase y cada propiedad. No menciona árboles, DES ni Markov.
  2. **Forma canónica**, en la propia ontología: la `Pathway` de OSDi y su vocabulario. Las formas abreviadas, pensadas para que el usuario escriba con comodidad el caso común, se normalizan a ella en memoria (`ProgressionNormalizer`, fase 5 del plan de la 1.4). No hay un modelo intermedio con vocabulario propio.
  3. **Convenciones de cada generador**: cómo se traduce el conocimiento, qué supuestos o aproximaciones se introducen y qué no se puede representar. Van en `docs/generators/<type>.md` y en el Javadoc, nunca en `rdfs:comment` de `OSDi.ttl`.
- **Cada decisión se toma en dos pasos:** primero, qué es lo conceptualmente correcto o más preciso; después, cómo lo traduce o lo aproxima cada generador. No simplifiques ni deformes un concepto para que quepa en un generador. Si las dos cosas entran en conflicto, explícalo y pregúntame.
- **No todo el conocimiento tiene que poder generarse con todos los tipos de modelo.** Habrá conceptos y relaciones sin sentido en un árbol, y no hay que forzarlos. Si un generador no puede representar algo, lo rechaza de forma explícita y razonada, o declara la aproximación que aplica. Nunca lo ignora en silencio.
- **Dos tipos de diagnóstico:**
  - **Incoherencias del conocimiento:** contradicciones en la propia base de conocimiento. Se rechazan siempre, sea cual sea el modelo.
  - **Inadecuación de un tipo de modelo:** el conocimiento es coherente, pero ese modelo no lo representa bien. Se informa, sin tratarlo como un error del conocimiento.
- **Objetivo a medio plazo:** una herramienta que identifique qué tipo de modelo es más adecuado para el conocimiento disponible. Por eso cada generador declara un perfil de capacidades: qué soporta, qué aproxima y con qué supuesto, y qué no soporta.
- **Los parámetros se representan como vienen de la evidencia:** probabilidad con su periodo, tasa, tiempo hasta el evento, razón de riesgos. Convertirlos es tarea del generador, y sus supuestos se documentan.
- **Los tests y ficheros de ejemplo describen conocimiento.** No se adaptan a un generador. Si un caso no se puede representar con un tipo de modelo, el test comprueba que se rechaza o que se informa la aproximación.

## Comandos
 
```bash
# Suite completa de jades-hta
mvn -pl jades-hta -am test
 
# Solo los tests de árboles de decisión y la regresión del Excel
mvn -pl jades-hta -am test -Dtest='TestDecisionTreeOutcomes,TestDecisionTreeStructure,TestDecisionTreeMalformedModels,TestHTAExcelGeneration' -Dsurefire.failIfNoSpecifiedTests=false
 
# Excluir los defectos conocidos (cuando vuelva a haberlos)
mvn -pl jades-hta -am test -DexcludedGroups=known-issue,validation

# Suite de validación: ejemplos de jades-hta/examples (excluida por defecto; informe en jades-hta/target/validation/report.md)
mvn -pl jades-hta -am test -Pvalidation

# Escribir a disco los Excel de los tests de árboles (por defecto se evalúan en memoria)
mvn -pl jades-hta -am test -Djades.tests.excel=true
```

Los tests de árboles cargan cada ontología una sola vez (`DecisionTreeTestSupport.loadModel`) y evalúan el Excel en memoria (`HTAExcelModelFactory.createWorkbook`), sin escribir ni releer el fichero. Por defecto usan una copia reducida de la plantilla, generada una vez a partir de la de producción sin las hojas que no intervienen en los resultados deterministas (`DecisionTreeTestSupport.SHEETS_NOT_IN_RESULTS`: EVPI, gráficos, sensibilidad, impacto presupuestario y tablas de población), porque leer la plantilla completa era lo más lento. Con `-Djades.tests.excel=true` se usa la plantilla completa y se escriben los ficheros. `TestHTAExcelGeneration` usa siempre la plantilla completa y escribe a disco dos casos (`TEST_Experiment1` y `PBD_ExperimentBase`; todos con la propiedad o con `-DkeepExcel=true`). Tras cambiar la plantilla (`model_template.xlsm`), ejecutar también los tests con `-Djades.tests.excel=true`.
 
## Cómo trabajar
 
1. **Para corregir un defecto, confirma primero que el test falla** y copia el mensaje real. Nunca cambies un valor esperado para que un test pase: si el valor esperado parece incorrecto, para y explícalo.
2. **Calcula los valores esperados a mano, antes de implementar**, a partir de la semántica (no de lo que devuelve el código). Muestra el cálculo. En casos delicados, usa un subagente que no haya visto la implementación.
3. **Muestra el cambio y espera mi aprobación antes de aplicarlo** cuando afecte a la semántica de OSDi, a la ontología o a más de un fichero de producción.
4. **Un defecto por commit.** No toques nada fuera del alcance pedido; si ves otro problema, anótalo y dímelo.
5. Tras cada cambio de código, ejecuta la suite completa de `jades-hta`. Si algo falla, para y explica por qué. Los cambios que solo tocan documentación o comentarios no la necesitan.
6. Si investigas sin cambiar nada, dilo explícitamente y no edites ficheros.
7. Documenta cada decisión de semántica según su nivel (ver el principio rector):
   - las **conceptuales**, en el comentario de la propiedad en `OSDi.ttl`, siguiendo la «Copia de referencia» (solo en un borrador `-dev`; nunca se edita una copia publicada);
   - las **de generación**, en el Javadoc del método afectado y en `docs/generators/<type>.md`;
   - en ambos casos, también en la nota de limitaciones de `docs/`.
8. No hagas push salvo que te lo pida.
## Versiones de OSDi

La copia de OSDi de `jades-hta` y el código que la lee evolucionan por fases. Cada fase se aplica una a una y, al terminarla, se anota en su plan qué se hizo, qué se decidió y qué quedó pendiente.
- **1.3** (publicada el 2026-11-26): diseño y registro en [docs/archive/osdi-1.3-design.md](docs/archive/osdi-1.3-design.md).
- **1.3.1** (publicada el 2026-12-06): fases 1 y 2 del plan de la 1.4, correcciones sin cambios de significado.
- **1.4** (publicada el 2026-12-06): la progresión como transiciones (`Pathway` como forma canónica) y las reglas de combinación unificadas, según [docs/archive/osdi-1.4-transitions-plan.md](docs/archive/osdi-1.4-transitions-plan.md). Las decisiones conceptuales C1–C12 están en [docs/archive/osdi-1.4-phase0-inventory.md](docs/archive/osdi-1.4-phase0-inventory.md). Lo pendiente del plan (fase 9: el DES de la biotinidasa y los casos D, C, H y F; fase 10.3: migrar los `DI_Incidence` sin periodo de los tests del árbol) no cambia la ontología.

**Copia de referencia (opción A, `docs/archive/osdi-1.3-transfer.md`, apartado 5).** El repositorio de OSDi es la referencia: `jades-hta/src/main/resources/OSDi.ttl` es una copia idéntica de una versión publicada, y su `OSDi.ttl` se copia allí sin cambios. `TestOSDiPublishedCopy` comprueba la cabecera, compara la huella SHA-256 de la copia (con finales de línea LF) con la registrada para su versión en `PUBLISHED_SHA256` y exige que todas las ontologías de prueba y los ejemplos importen esa versión. No edites `OSDi.ttl` sin más: un cambio de la ontología se publica en el repositorio de OSDi como 1.4.x (aditivo) o 1.5 (cambia el significado de algo publicado). Si una fase necesita la ontología antes de publicarla, la copia pasa a ser un borrador con su propia versión (p. ej., `owl:versionInfo "1.5-dev"`, `owl:versionIRI <…/OSDi/1.5>`), cambiando a la vez las importaciones; el test lo marca como omitido. Al publicar, se registra la huella del fichero publicado.

**Publicar una versión.** En el repositorio de OSDi (`ontologies-ULL/OSDi`), en una rama `release-X.Y`: `OSDi.ttl` copiado sin cambios de JaDES, `individuals/PBD.ttl` y `individuals/T1DM.ttl` (copias de las de prueba), los ejemplos de `examples/` y la sección `## OSDi X.Y` de `CHANGELOG.md`. Al llegar a `main`, el flujo `generate_doc.yml` genera la documentación (`docs/X.Y`), el tag `vX.Y` y la release con el `OSDi.ttl`. Publica cada versión con su propio push y espera al flujo antes de la siguiente: solo se ejecuta sobre el último commit. w3id (`perma-id/w3id.org`, `ids/ontologies-ULL/OSDi`) resuelve las versiones X.Y y X.Y.Z.

## Ejemplos de validación

`jades-hta/examples/` (fase 18): un ejemplo por estudio publicado, cada uno en su carpeta con su `.ttl` (importa OSDi; individuos en el espacio de nombres de OSDi), su `README.md` (cita, representación, supuestos explícitos, diferencias conocidas) y `expected-results.json` (valores `published`, con su tolerancia, relativa al valor esperado o absoluta, y dónde aparecen, o `hand`, calculados a mano, con la tolerancia de los tests). El índice está en `examples/README.md`. `TestValidationExamples` (etiqueta `validation`, excluida de la compilación normal con la propiedad `excludedGroups` del pom; se ejecuta con el perfil `validation`) genera el modelo de cada ejemplo y escribe el informe. `TestOntologyConsistency` comprueba también la coherencia de los ejemplos, y `TestConceptualValidator`, que no tienen diagnósticos conceptuales. Para añadir un ejemplo hace falta tu aprobación. Los ejemplos generados (Evans y BD) se publican sin cambios en el repositorio de OSDi (`examples/`); Coco no, hasta que JaDES lo genere.

| Ejemplo | Contenido |
|---|---|
| `evans1997-migraine` | Evans et al. (1997), sumatriptán frente a cafeína/ergotamina para la crisis de migraña (antes I05) |
| `vallejotorres2015-biotinidase` | Vallejo-Torres et al. (2015), cribado neonatal de la deficiencia de biotinidasa (fase 9 del plan de la 1.4). Dos modelos del mismo conocimiento: `BD_ModelArticle` (árbol, con el supuesto del artículo; reproduce el Excel original con diferencias explicadas en su README) y `BD_ModelKnowledge` (DES, sin el supuesto; pendiente) |
| `coco2007-otitis` | Coco (2007), otitis media aguda en niños: observación, receta diferida y amoxicilina de 5 o de 7 a 10 días (cuatro brazos). Representado en OSDi; pendiente de generar con JaDES (`"status": "pending"` en `expected-results.json`, que `TestValidationExamples` omite) |

## Tests de árboles de decisión
 
Paquete `jades-hta/src/test/java/es/ull/simulation/hta/osdi/decisiontree/`:
 
- `DecisionTreeCatalog`: catálogo de casos (`TreeCase`, `MalformedCase`) y enum `KnownIssue`.
- `DecisionTreeTestSupport`: carga de modelos, lectura de hojas y lectura de resultados del Excel.
- `TestDecisionTreeStructure`, `TestDecisionTreeOutcomes`, `TestDecisionTreeMalformedModels`, `TestDecisionTreeWarnings` (avisos del generador, capturados con `es.ull.simulation.hta.osdi.LogCapture`).
Ontologías de prueba en `jades-hta/src/test/resources/`:
 
| Fichero | Casos |
|---|---|
| `OSDi_test_tree_developments.ttl` | S01–S10, S20–S24 |
| `OSDi_test_tree_manifestations.ttl` | S11–S19, S25 (S14 declarado con `isSubProgressionOf`) |
| `OSDi_test_tree_payoffs.ttl` | P01–P70 (P26: HR sobre un riesgo de tiempo hasta el evento; P28–P32: manifestaciones agudas; P33–P41: estrategias y pautas; P42–P46: resultados de estrategias; P47–P49: efectos adversos; P50: recaída tras la respuesta; P51–P52: horizonte temporal; P53–P54: tiempo hasta el evento con horizonte; P55–P56 y P30: frecuencia de una aguda; P57: costes en dólares canadienses de 1997; P58: regla de estrategias alternativas como estrategia siguiente; P59: población sin edad ni sexo, D10; P60: población sin esperanza de vida; P61: fracaso por una condición con edad de inicio, D5; P62: intervención sin objetivo; P63: población sin utilidad basal; P64: objetivo agudo con frecuencia, que se ignora; P65: efecto adverso mortal de una estrategia que empieza a los 10 años; P66: muerte inmediata en la aparición de una manifestación; P67: objetivo crónico con muerte inmediata, que se ignora; P68: objetivo agudo con muerte inmediata, en el tiempo 0; P69: pérdida de AVAC negativa en un resultado; P70: regla de estrategias alternativas con opción nula; P71–P74: regla de alternativas como `hasStrategy`; P75–P77: edades de aplicación y pautas compuestas) |
| `OSDi_test_tree_scenarios.ttl` | I01–I04 (I03–I04: objetivo de las intervenciones en una progresión; I05, Evans et al. (1997), pasó a ser un ejemplo de validación en la fase 18) |
| `OSDi_test_tree_nbs.ttl` | B01–B09 (cribado neonatal con estrategias; B04–B06: resultados de detección; B07–B08: diagnóstico clínico; B09: rechazo; se comprueban en `TestHTAExcelGeneration`) |
| `OSDi_test_tree_pathways.ttl` | R01–R26 (la forma canónica en el árbol, fase 7: rutas, ventanas, muerte como transición) |
| `OSDi_test_tree_malformed.ttl` | N01–N05, N07–N12, N14–N41 (casos que deben lanzar excepción; N13 volvió a ser P26 y N06, P56) |

Otras ontologías de prueba (todas importan `<https://w3id.org/ontologies-ULL/OSDi/1.4>`, la versión de la copia, que es la única que JaDES resuelve en local):

| Fichero | Tests |
|---|---|
| `OSDi_test.ttl` | `TestOSDiCompliance`, `TestOntology`, `TestHTAExcelGeneration`, `TestSingleDiseaseAndPopulationDecisionTreeModelGeneration` |
| `PBD.ttl` | `TestOntology`, `TestHTAExcelGeneration` (árbol de cribado neonatal), `TestSingleDiseaseAndPopulationDecisionTreeModelGeneration` |
| `T1DM.ttl` | `TestOntology`, `TestLoadOntology` (DES; en la forma canónica de la 1.4 desde la fase 8.6) |
| `OSDi_test_des.ttl` | `TestDESRisksAndEffects` (DES: D01, riesgos de manifestaciones y valores de los efectos de una intervención sobre ellos) `TestDESPopulationDefaults` (D02: población sin edad ni sexo, D10) `TestDESInterventionPayoffs` (D03: coste y utilidad de una vez de una intervención terapéutica) `TestDESInterventionTarget` (D04–D08: objetivo de las intervenciones en el DES, D1; D16: vocabulario de transiciones de la 1.4, que el DES rechaza hasta la fase 8), `TestDESStrategies` (D09–D11, D14, D15: estrategias y sustituciones en el DES, D2) y `TestDESDetection` (D12–D13: estrategia de detección de cada brazo); `DESTestSupport` simula los dos brazos con listeners de costes y AVAC |
| `BD.ttl` | Solo `TestOntologyConsistency` (no tiene experimentos; está a medias). Importa OSDi desde la fase 13 |
| `OSDi_test_progression_malformed.ttl` | `TestConceptualValidator` y `TestOntologyConsistency`: un modelo `TV_<regla>_Model` por regla del validador conceptual (V1–V4, V6, V7, W1–W7) y `TV_OK`, sin diagnósticos. `TestConceptualValidator` registra además los errores de las demás ontologías (solo V12 en los casos malformados del árbol) y comprueba que los ejemplos no tienen diagnósticos |
| `OSDi_test_progression_canonical.ttl` | `TestProgressionNormalizer`: cada forma abreviada (`…s`) y su forma canónica (`…c`) |
| `OSDi_test_progression_features.ttl` | `TestFeatureExtractor`, `TestAdequacyAnalyzer`: características F1–F10 y veredicto de adecuación |
| `OSDi_test_des_hazards.ttl` | `TestDESHazards` (H1–H33: planificador por riesgo acumulado y forma canónica en el DES) |

`TestOntologyConsistency` (fase 17) carga con HermiT `OSDi.ttl` y todas las ontologías de prueba anteriores, tal como están escritas: deben ser coherentes y el razonador no debe deducir que dos enfermedades distintas son el mismo individuo (pasaría, p. ej., con una intervención compartida por modelos de enfermedades distintas, porque tiene exactamente un objetivo). `OSDi_test_tree_malformed.ttl` se comprueba caso a caso: N15, N20 y N22 son incoherentes a propósito (el razonador detecta el mismo error que JaDES rechaza) y los demás deben ser coherentes. Tras cambiar `OSDi.ttl` o una ontología de prueba, este test es el que detecta los errores que el `StructuralReasoner` no ve.

`TestOSDiCompliance` exige que cada constante "core" de `OSDiClass`, `OSDiObjectProperty` y `OSDiDataProperty` exista en `OSDi.ttl`: renombrar o eliminar un término de la ontología obliga a actualizar esos enums.
 
Convenciones:
 
- Individuos con prefijo `TT_<caso>_…`; un experimento por caso, `TT_<caso>_Experiment`.
- Base común: `TT_Population` (edad 20, esperanza de vida 65), `TT_NewbornPopulation` (edad 0, esperanza de vida 80), utilidad basal 0,85, coste anual de la enfermedad 1000 y `TT_TreatAnnualCost` (100 al año). Cada caso tiene sus intervenciones, `TT_<caso>_InterventionTreat` (por defecto, solo añade `TT_TreatAnnualCost`) y `TT_<caso>_InterventionNone`: una intervención tiene exactamente un objetivo, así que no se comparte entre modelos de enfermedades distintas (fase 17; `TestOntologyConsistency` lo comprueba con HermiT).
- Valores habituales de las progresiones (riesgo, coste anual, desutilidad anual, reducción de esperanza de vida): DevA (0,3; 500; 0,10; 10), DevB (0,5; 300; 0,05; 4), DevC (0,2; 200; 0,02; —), DevD (0,7; 100; 0,01; —), DevE (0,4; 400; 0,08; 6), ManX (0,2; 150; 0,03; —), ManY (0,5; 250; 0,06; 2), ManZ (0,4; 350; 0,04; —).
- Clave semántica de una hoja: nombres de las progresiones activas, ordenados y unidos con `+`; `""` si no hay ninguna; `DEATH` para la muerte.
- Las probabilidades de las hojas se comprueban en el brazo comparador. Si los brazos tienen hojas distintas (p. ej., una intervención sustituye una estrategia con resultados o efectos adversos), el caso declara las del brazo evaluado con `withAssessedLeaves`.
- Resultados del Excel: hoja `Process`, fila 10, columnas 6–11 (coste, esperanza de vida y AVAC del brazo evaluado y del comparador). Tolerancia relativa 1e-8.
- Combinaciones por defecto: costes ADD, desutilidades ADD, reducción de esperanza de vida MAX, tasa de mortalidad MAX.
- Los casos N comprueban el tipo de la excepción y un fragmento de su mensaje (`MalformedCase.expectedMessage`), para asegurar que el modelo se rechaza por el motivo correcto.
- Defectos conocidos: se marcan en el catálogo con `knownIssue(...)` o `knownOutcomesIssue(...)` y un valor del enum `KnownIssue`; los tests correspondientes llevan `@Tag("known-issue")`. Al corregir el defecto, se quita la marca y el valor del enum.
- Los tests que cargan OSDi llevan `@OSDiTest` (tag `osdi`).
## Semántica conceptual de OSDi decidida

Es válida para cualquier tipo de modelo y está también en los comentarios de `OSDi.ttl`. Cómo la traduce cada generador está en `docs/generators/` (ver «Generación de modelos»). Las decisiones de la 1.4 (C1–C12) están en [docs/archive/osdi-1.4-phase0-inventory.md](docs/archive/osdi-1.4-phase0-inventory.md).

**Combinación de pagos y efectos** (se declara en `Experiment`): se aplica al conjunto de elementos activos a la vez para un individuo.
- `hasCostCombinationMethod`: ADD, ADD_DISTINCT.
- `hasDisutilityCombinationMethod`: ADD, ADD_DISTINCT, MAX.
- `hasLifeExpectancyReductionCombinationMethod`: ADD, ADD_DISTINCT, MAX (por defecto MAX).
- `hasMortalityRateCombinationMethod`: MAX, MULT (por defecto MAX).
- Los pagos de una vez se suman siempre; MAX solo se aplica a los pagos anuales.
- Una razón de tasas de mortalidad multiplica la tasa de mortalidad del individuo, y se aplica antes que las reducciones de la esperanza de vida.

**Magnitud de los efectos (D3):** en un `Effect` genérico, la operación depende del `DataItemType` de la magnitud y del parámetro afectado. Factor y Ratio multiplican; RelativeRisk y HazardRatio sobre una probabilidad actúan sobre la tasa equivalente, `1 − (1 − p)^m`; HazardRatio sobre un tiempo hasta el evento multiplica su riesgo instantáneo (con un tiempo exponencial, divide la media); OddsRatio multiplica las odds; MeanDifference resta; Continuous_Variable y cualquier tipo absoluto sustituyen. Un tipo relativo siempre opera, aunque coincida con el del parámetro. Para multiplicar una probabilidad linealmente se usa `DI_Factor`. Varios efectos sobre un parámetro se aplican en el orden sustituir → multiplicar (factores, tasas, odds) → restar; dos sustituciones son un error. Las subclases de `Effect` mantienen su operación.

**Utilidades:** una utilidad con `isDisutility = false` es un valor absoluto y equivale a una desutilidad de (utilidad basal − u).

**Horizonte temporal:** `hasTimeHorizon`, en años desde el inicio del modelo; solo se evalúa lo que ocurre dentro de él. Sin horizonte, la vida entera. Un horizonte no positivo es incoherente.

**Ventanas temporales:**
- `hasOnsetAge` y `hasEndAge` son edades del individuo, no tiempos desde el inicio, y delimitan la ventana en la que el elemento puede aparecer y tiene efecto. Un elemento sin riesgo aparece en su edad de inicio; al llegar a la edad de fin, el elemento termina.
- Solo cuenta lo que ocurre entre la edad inicial de la población y la muerte. Una edad de inicio anterior a la edad inicial significa que el elemento apareció antes del modelo, así que sus pagos de una vez no forman parte de él.

**Estructura de la progresión:**
- Progresiones sin riesgo: si no pertenecen a un grupo de alternativas de dos o más miembros, están siempre presentes en su contexto. Una manifestación propia de un desarrollo solo está presente donde ese desarrollo lo está. En un grupo de alternativas, el miembro sin riesgo se lleva la probabilidad restante (1 − suma del resto); solo se admite uno por grupo, y no es compatible con una opción nula (`hasNullOption`; `hasNullProgression` en la 1.3).
- Una subprogresión se declara desde el padre (`hasSubProgression`) o desde el hijo (`isSubProgressionOf`, su inversa desde la 1.3.1).
- Una regla de combinación (`CombinationRule`: alternativas, coexistencia o secuencia) combina elementos, estrategias o pautas (`hasCombinedItem`; para progresiones, también `affectsProgressionElement`). Un grupo solo clasifica (1.4).
- Un `InstantDeathEffect` de un desarrollo o una manifestación ocurre en su aparición.

**Manifestaciones agudas:** cada aparición es un episodio. Sus pagos son por episodio (de una vez; una utilidad de una vez es una pérdida de AVAC); los anuales no tienen sentido. `hasFrequency` es el número de episodios al año; si además hay riesgo, el riesgo es la probabilidad de padecerla y la frecuencia se aplica a quienes la padecen. Una recurrencia a largo plazo es un nuevo episodio de la misma aguda.

**Objetivo de las intervenciones (D1):** cada intervención declara su objetivo, la enfermedad o un elemento de su progresión (`isInterventionOf` o su inversa `hasIntervention`, que JaDES lee en las dos direcciones). El tiempo 0 es el momento en que se aplica la intervención: todos los pacientes presentan el objetivo y la intervención está activa durante todo el horizonte. Con un objetivo agudo, todos empiezan con un episodio.
- Solo cuentan los objetivos incluidos en el modelo (una ontología puede contener varios modelos). Sin objetivo: la enfermedad, con aviso. Más de un objetivo (N15), un objetivo ajeno a la enfermedad o intervenciones comparadas con objetivos distintos (N14): `MalformedOSDiModelException`.

**Estrategias (D2):** una regla de estrategias (`StrategyCombinationRule`) vale donde se espera una estrategia: `hasStrategy` (coexistente, o alternativas con sus proporciones y opción nula, P71–P74), estrategia siguiente y sustitución. Una pauta compuesta es una regla de sus subpautas (secuencial, con edades de aplicación, P75–P77).
 las intervenciones no declaran estrategias (`hasStrategy` en una intervención: `MalformedOSDiModelException`); las cambian con un `StrategyReplacementEffect` (`affects`: una condición de salud; `hasReplacementStrategy`: una estrategia o una regla de coexistencia de estrategias, cuyos miembros sustituyen cada uno a las de su tipo; un grupo se rechaza desde OSDi 1.4, N38; sin magnitud, que se ignora con aviso).
- La sustitución se aplica en el brazo de la intervención y por tipo (detección = cribado o diagnóstico; seguimiento; tratamiento): cada estrategia nueva sustituye a las de su tipo de la condición de salud, o se le asigna si no tenía; las de otros tipos se mantienen (P34, P35, P41). Dos sustituciones sobre la misma condición en un brazo (N17), un efecto de otra clase que afecte a una condición de salud (N18) o una sustitución declarada por la enfermedad o una progresión: `MalformedOSDiModelException`.
- Los costes y utilidades de las estrategias (seguimiento y tratamiento) se suman a los propios del elemento (P33): el modelador elige qué incluye en cada modelo, porque solo se lee lo que el modelo incluye.
- Coste de una estrategia: sus costes propios más los de las tecnologías que usa. Con una pauta, el coste de la tecnología es por aplicación.

**Resultados de estrategias (D4–D7):** jerarquía `StrategyOutcome` → `TreatmentOutcome` (`SuccessOutcome`, `FailureOutcome`) y `DetectionOutcome` (positivo, negativo, no concluyente). `failsIf` (parámetro o condición de salud, D5) es la forma abreviada de fracaso y éxito. El resultado sin riesgo (como mucho uno: N25) se lleva la probabilidad restante; `failsIf` con resultados explícitos es incoherente (N26). El momento del resultado es `hasEvaluationTime` desde el inicio de la estrategia; un éxito sin riesgo propio ocurre al terminar la condición (su duración, modificada por los efectos). La cadena de estrategias puede volver a una ya aplicada (C11). Un grupo de estrategias alternativas como estrategia siguiente reparte a los pacientes con `hasProportionWithinGroup` (como mucho un miembro sin proporción; proporciones deterministas que no suman 1 sin miembro por defecto: N34, `Malformed`). Recaída tras la respuesta (D9): el éxito va seguido de una `FollowUpStrategy` cuyo fracaso es la recaída, seguido del tratamiento de la recaída.

**Efectos adversos (D8):** `AdverseEvent` (subclase de `HealthCondition`, disjunta de `Disease` y `ClinicalProgressionElement`), `hasAdverseEvent` / `isAdverseEventOf` (de `Strategy`) e `isOccurrenceOf` (solo identifica la condición; no activa su estructura). Cada aplicación de la estrategia provoca cada efecto adverso con su riesgo (obligatorio y único: N31), con independencia del resultado, salvo `failsIf` hacia el efecto adverso. Sus pagos se aplican una vez. Regla para quien modela: problema de la evolución natural cuyo riesgo cambia la estrategia → `Effect`; problema provocado por la estrategia → `AdverseEvent`.

**Cribado neonatal (NBS):** las intervenciones de detección no declaran `hasSensitivity`, `hasSpecificity`, `detects` ni `hasTemporaryThreshold` (`MalformedOSDiModelException`, N20 y N22): la enfermedad que detectan es su objetivo, y lo demás es de sus estrategias de detección. Los pacientes no detectados por el cribado (falsos negativos) y los del brazo sin cribado se diagnostican con la estrategia de diagnóstico propia de la enfermedad o, si no la tiene, clínicamente al aparecer la primera manifestación con una estrategia de diagnóstico que detecta la enfermedad; el seguimiento y el tratamiento de la enfermedad empiezan con el diagnóstico (B07–B08). Cribado en el brazo sin cribado (N21), `detects` hacia otra enfermedad, dos resultados sin riesgo para un estado (N27), positivo o no concluyente seguido de una estrategia que no es de detección (N28) y no concluyente sin estrategia siguiente: `Malformed`.

**Sexo de la población:** el parámetro `hasSex` es la heterogeneidad del sexo (primer orden; 0 = hombre, 1 = mujer). Si es determinista, de segundo orden o calculado, es la proporción de mujeres. Si es de primer orden, debe ser una distribución discreta (Bernoulli).

## Generación de modelos

Las convenciones de cada generador (supuestos, aproximaciones, rechazos y perfil de capacidades) están en `docs/generators/`, no en `OSDi.ttl` (C12):

- [common.md](docs/generators/common.md): valores por defecto de la población (D10, P60, P63), operaciones de los efectos y utilidades absolutas.
- [decision-tree.md](docs/generators/decision-tree.md): estructura del árbol, edades, horizonte y pagos, muerte inmediata, agudas, objetivo, estrategias, resultados, efectos adversos y NBS.
- [des.md](docs/generators/des.md): forma canónica, riesgos y rutas (planificador por riesgo acumulado), mortalidad y atributos, objetivo, estrategias y detección, y lo que todavía difiere de la semántica decidida.
- [markov.md](docs/generators/markov.md): perfil de capacidades previsto (JaDES todavía no genera modelos de Markov).

Documenta ahí, y en el Javadoc, cada decisión de generación (regla 7).

**Divergencias entre árbol y DES.** Salen de los perfiles de capacidades (`GeneratorProfile`, tabla en cada documento), que el analizador de adecuación usa para recomendar el tipo de modelo. El DES soporta las diez características (F1–F10); el árbol:

- Soporta la heterogeneidad inicial (F1, una rama en la raíz por estado inicial) y la dependencia de la historia (F6, el camino es la historia).
- Aproxima los riesgos que compiten (F2, probabilidades en todo el horizonte, sin orden temporal), las transiciones encadenadas (F3, ramas anidadas sin tiempos), las agudas recurrentes (F5, número esperado de episodios por los pagos de uno), los riesgos que dependen de la edad (F7, ventanas de edad) y la muerte como transición (F10: con riesgo en el tiempo, reduce la esperanza de vida con una tasa constante; disparada por un evento, es una rama de muerte en el evento; con una probabilidad de toda la vida en una ventana de edades, una rama de muerte al inicio de la ventana).
- No soporta las transiciones hacia atrás o ciclos (F4), la dependencia del tiempo en un estado (F8) ni los atributos individuales continuos (F9): esos modelos piden un DES.

Divergencias que no son características del perfil (detalle en cada documento):

- Mortalidad de fondo: los dos usan `hasLifeExpectancy`; sin ella, el DES usa tablas españolas fijas en el código (C9, hasta la 1.5). En el DES, la muerte solo se adelanta al cambiar el estado.
- Desarrollos: el árbol los simula; el DES no (sin riesgo, pagos ni estado).
- Objetivo agudo (divergencia aceptada, P64): el árbol evalúa solo el episodio del tiempo 0; el DES, todos.
- El DES no simula resultados de estrategias, efectos adversos ni pautas (`Unsupported`), ignora los efectos generales de las progresiones y de la enfermedad sobre parámetros e ignora con aviso un `InstantDeathEffect` cuya causa es una intervención.

## Limitaciones y TODO pendientes

Las limitaciones de cada generador están en su documento de `docs/generators/`. Aquí quedan las generales:

- Huecos de cobertura: estrategias con utilidades, pautas con descuento o con ventanas temporales del nodo, etapas y reglas secuenciales, rechazo de `Pathway` en árboles, aserciones sobre vías y manifestaciones agudas en el DES, parámetros probabilísticos o calculados.
- Los recursos `/OSDi.ttl`, `/skos.rdf` y `/time.owl` están en la raíz del jar; conviene moverlos a una ruta de paquete para evitar colisiones en el classpath.

## Notas técnicas
 
- El proyecto compila con `release 25`: si Maven usa otro JDK, ejecutar con `JAVA_HOME` apuntando a un JDK 25.
- El IDE también compila en `target/`: no editar las fuentes mientras se ejecutan los tests, y si aparecen errores `Unresolved compilation problem` o clases no encontradas, ejecutar `mvn -pl jades-hta -am clean test`.
- OWL API 5.5.0 con `StructuralReasoner` (no comprueba la coherencia); HermiT 1.4.5.519 solo en `TestOntologyConsistency`, con `ignoreUnsupportedDatatypes` por OWL-Time. owlexplanation 5.0.0 falla con un `NullPointerException` interno al explicar una incoherencia: para localizarla, reducir los asertos hasta un conjunto mínimo incoherente comprobando con HermiT (fase 17). Apache POI 5.4.1 para el Excel.
- `OSDiMain genExcel --osdiPath <fichero> --osdiExperiment <experimento> --excelPath <xlsm>` genera el Excel de un árbol fuera de los tests: registra las factorías de árboles (`CentralModelFactory.registerDefaultFactories`, idempotente) y acepta rutas de fichero absolutas o relativas sin `file:///` (`OntologyLoader.getOntologyDocumentSourceFromString`: primero un fichero existente; si no, un IRI absoluto con esquema de más de una letra). `TestOSDiMainGenExcel` (fase 18).
- `OSDiWrapper` resuelve las importaciones de SKOS y OWL-Time con copias locales (`SimpleIRIMapper`) para no depender de w3.org (error HTTP 429).
- `OSDiWrapper.Builder.build` mapea la `owl:versionIRI` declarada en la copia local de `OSDi.ttl` al núcleo ya cargado. Si se cambia esa versión, hay que actualizar a la vez los `owl:imports` de las ontologías de prueba, o se intentará descargar la versión antigua.
- Convención de descuento del Excel: anualidad vencida; actualización de costes con IPC: `ROUND(1000*CPI(estudio)/CPI(año), 0)/1000`, salvo si el año del coste es el del estudio (no se actualiza; `ParamSheet.updateCost`). La tabla CPI de la plantilla es el IPC español de 2002 a 2026: un estudio de otro año solo funciona si todos sus costes son de ese año (P57), y actualizar costes en otra moneda es aproximado.