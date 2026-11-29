# JaDES — guía para Claude Code
 
JaDES es una librería Java de simulación para evaluación económica de tecnologías sanitarias. El módulo `jades-hta` genera modelos a partir de la ontología **OSDi** (OWL, Turtle, versión 1.3, IRI `https://w3id.org/ontologies-ULL/OSDi`; copia local en `jades-hta/src/main/resources/OSDi.ttl`). Hoy genera árboles de decisión exportados a Excel y modelos de simulación de eventos discretos (DES); en el futuro, también modelos de Markov. OSDi es un modelo conceptual que no depende del tipo de modelo: ver el principio rector.
 
Responde en español pero toda la codificación y comentarios deben estar en inglés.

## Principio rector: OSDi es un modelo conceptual

OSDi representa el **conocimiento** sobre una intervención sanitaria que se quiere evaluar (la enfermedad, su progresión, la población y las intervenciones) tal como lo describe la evidencia. No es la especificación de un árbol, de un DES ni de un modelo de Markov: esos modelos se **generan** después a partir del conocimiento.

- **Tres niveles que no se mezclan:**
  1. **Semántica conceptual**, en `OSDi.ttl` (`rdfs:comment`): qué significa cada clase y cada propiedad. No menciona árboles, DES ni Markov.
  2. **Representación canónica**, en JaDES: una traducción única del conocimiento, independiente del tipo de modelo.
  3. **Convenciones de cada generador**: cómo se traduce el conocimiento, qué supuestos o aproximaciones se introducen y qué no se puede representar. Van en `docs/generadores/<tipo>.md` y en el Javadoc, nunca en `rdfs:comment` de `OSDi.ttl`.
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
5. Tras cada cambio, ejecuta la suite completa de `jades-hta`. Si algo falla, para y explica por qué.
6. Si investigas sin cambiar nada, dilo explícitamente y no edites ficheros.
7. Documenta cada decisión de semántica según su nivel (ver el principio rector):
   - las **conceptuales**, en el comentario de la propiedad en `OSDi.ttl`, siguiendo la «Copia de referencia» (solo en un borrador `-dev`; nunca se edita una copia publicada);
   - las **de generación**, en el Javadoc del método afectado y en `docs/generadores/<tipo>.md`;
   - en ambos casos, también en la nota de limitaciones de `docs/`.
8. No hagas push salvo que te lo pida.
## Evolución de OSDi 1.3

La copia de OSDi de `jades-hta` y el código que la lee evolucionan por fases hacia OSDi 1.3. Las decisiones, los puntos pendientes y el registro de cada fase están en [docs/osdi-1.3-diseno.md](docs/osdi-1.3-diseno.md). Las fases se aplican una a una: al terminar cada una, anota en su «Registro» qué se hizo, qué se decidió y qué quedó pendiente. Desde la fase 19, `OSDi.ttl` declara la 1.3 (`owl:versionIRI <…/OSDi/1.3>`, `owl:priorVersion <…/OSDi/1.2>`).

**Copia de referencia (opción A, `docs/osdi-1.3-traslado.md`, apartado 5).** El repositorio de OSDi es la referencia: `jades-hta/src/main/resources/OSDi.ttl` es una copia idéntica de una versión publicada, y su `OSDi.ttl` se copia allí sin cambios. `TestOSDiPublishedCopy` comprueba la cabecera, compara la huella SHA-256 de la copia (con finales de línea LF) con la registrada para su versión en `PUBLISHED_SHA256` y exige que todas las ontologías de prueba y los ejemplos importen esa versión. No edites `OSDi.ttl` sin más: un cambio de la ontología se publica en el repositorio de OSDi como 1.3.x (aditivo) o 1.4 (cambia el significado de algo publicado). Si una fase necesita la ontología antes de publicarla, la copia pasa a ser un borrador con su propia versión (`owl:versionInfo "1.4-dev"`, `owl:versionIRI <…/OSDi/1.4>`), cambiando a la vez las importaciones; el test lo marca como omitido. Al publicar, se registra la huella del fichero publicado.

**Hacia la 1.4.** La progresión basada en transiciones sigue el plan de [docs/plan_OSDi_1.4_transiciones.md](docs/plan_OSDi_1.4_transiciones.md). Sus fases 1 y 2 se publican como 1.3.1 (borrador `1.3.1-dev`), y el resto como 1.4 (borrador `1.4-dev`), según el párrafo anterior. Las decisiones conceptuales C1–C12 están en [docs/osdi-1.4-fase0-inventario.md](docs/osdi-1.4-fase0-inventario.md).

## Ejemplos de validación

`jades-hta/examples/` (fase 18; se trasladará al repositorio de OSDi en la fase 19): un ejemplo por estudio publicado, cada uno en su carpeta con su `.ttl` (importa OSDi; individuos en el espacio de nombres de OSDi), su `README.md` (cita, representación, supuestos explícitos, diferencias conocidas) y `expected-results.json` (valores `published`, con su tolerancia y dónde aparecen, o `hand`, calculados a mano, con tolerancia relativa 1e-8). El índice está en `examples/README.md`. `TestValidationExamples` (etiqueta `validation`, excluida de la compilación normal con la propiedad `excludedGroups` del pom; se ejecuta con el perfil `validation`) genera el modelo de cada ejemplo y escribe el informe. `TestOntologyConsistency` comprueba también la coherencia de los ejemplos. Para añadir un ejemplo hace falta tu aprobación.

| Ejemplo | Contenido |
|---|---|
| `evans1997-migraine` | Evans et al. (1997), sumatriptán frente a cafeína/ergotamina para la crisis de migraña (antes I05) |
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
| `OSDi_test_tree_payoffs.ttl` | P01–P69 (P26: HR sobre un riesgo de tiempo hasta el evento; P28–P32: manifestaciones agudas; P33–P41: estrategias y pautas; P42–P46: resultados de estrategias; P47–P49: efectos adversos; P50: recaída tras la respuesta; P51–P52: horizonte temporal; P53–P54: tiempo hasta el evento con horizonte; P55–P56 y P30: frecuencia de una aguda; P57: costes en dólares canadienses de 1997; P58: grupo de estrategias alternativas como estrategia siguiente; P59: población sin edad ni sexo, D10; P60: población sin esperanza de vida; P61: fracaso por una condición con edad de inicio, D5; P62: intervención sin objetivo; P63: población sin utilidad basal; P64: objetivo agudo con frecuencia, que se ignora; P65: efecto adverso mortal de una estrategia que empieza a los 10 años; P66: muerte inmediata en la aparición de una manifestación; P67: objetivo crónico con muerte inmediata, que se ignora; P68: objetivo agudo con muerte inmediata, en el tiempo 0; P69: pérdida de AVAC negativa en un resultado) |
| `OSDi_test_tree_scenarios.ttl` | I01–I04 (I03–I04: objetivo de las intervenciones en una progresión; I05, Evans et al. (1997), pasó a ser un ejemplo de validación en la fase 18) |
| `OSDi_test_tree_nbs.ttl` | B01–B06 (cribado neonatal con estrategias; B04–B06: resultados de detección; se comprueban en `TestHTAExcelGeneration`) |
| `OSDi_test_tree_malformed.ttl` | N01–N05, N07–N12, N14–N36 (casos que deben lanzar excepción; N13 volvió a ser P26 y N06, P56) |

Otras ontologías de prueba (todas importan `<https://w3id.org/ontologies-ULL/OSDi/1.3>`, la versión de la copia, que es la única que JaDES resuelve en local):

| Fichero | Tests |
|---|---|
| `OSDi_test.ttl` | `TestOSDiCompliance`, `TestOntology`, `TestHTAExcelGeneration`, `TestSingleDiseaseAndPopulationDecisionTreeModelGeneration` |
| `PBD.ttl` | `TestOntology`, `TestHTAExcelGeneration` (árbol de cribado neonatal), `TestSingleDiseaseAndPopulationDecisionTreeModelGeneration` |
| `T1DM.ttl` | `TestOntology`, `TestLoadOntology` (DES; único modelo de prueba con `Pathway`, `requires` y `Group`) |
| `OSDi_test_des.ttl` | `TestDESRisksAndEffects` (DES: D01, riesgos de manifestaciones y valores de los efectos de una intervención sobre ellos) `TestDESPopulationDefaults` (D02: población sin edad ni sexo, D10) `TestDESInterventionPayoffs` (D03: coste y utilidad de una vez de una intervención terapéutica) `TestDESInterventionTarget` (D04–D08: objetivo de las intervenciones en el DES, D1), `TestDESStrategies` (D09–D11, D14, D15: estrategias y sustituciones en el DES, D2) y `TestDESDetection` (D12–D13: estrategia de detección de cada brazo); `DESTestSupport` simula los dos brazos con listeners de costes y AVAC |
| `BD.ttl` | Solo `TestOntologyConsistency` (no tiene experimentos; está a medias). Importa OSDi desde la fase 13 |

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
## Semántica de OSDi decidida

Esta sección todavía mezcla semántica conceptual y convenciones de los generadores (árbol y DES). Se separará según el principio rector en las fases 0 y 2 de `docs/plan_OSDi_1.4_transiciones.md`: lo conceptual se queda aquí y las convenciones pasan a `docs/generadores/<tipo>.md`.
 
**Combinación de pagos y efectos** (se declara en `Experiment`): se aplica al conjunto de elementos activos a la vez para un individuo.
- `hasCostCombinationMethod`: ADD, ADD_DISTINCT.
- `hasDisutilityCombinationMethod`: ADD, ADD_DISTINCT, MAX.
- `hasLifeExpectancyReductionCombinationMethod`: ADD, ADD_DISTINCT, MAX (por defecto MAX).
- `hasMortalityRateCombinationMethod`: MAX, MULT (por defecto MAX).
- Los pagos de una vez se suman siempre; MAX solo se aplica a los pagos anuales.
- Las tasas de mortalidad aumentadas se aplican antes que las reducciones de la esperanza de vida.
- Esperanza de vida de una hoja: MAX(0, LE / IMR − LER).
**Magnitud de los efectos (D3):** en un `Effect` genérico la operación depende del `DataItemType` de la magnitud y del parámetro afectado (`EffectWrapper.resolveOperation`; tabla completa en `docs/known-limitations.md`). Factor y Ratio multiplican; RelativeRisk y HazardRatio sobre una probabilidad actúan sobre la tasa equivalente, `1 − (1 − p)^m`; HazardRatio sobre un tiempo hasta el evento divide la media (exponencial, con aviso); OddsRatio multiplica las odds; MeanDifference resta; Continuous_Variable y cualquier tipo absoluto sustituyen (con aviso si el tipo no coincide). Un tipo relativo siempre opera, aunque coincida con el del parámetro. Se rechazan: OR fuera de probabilidades, HR fuera de probabilidades y tiempos, estadísticos de incertidumbre como magnitud (Malformed) y RR sobre un tiempo (Unsupported). Para multiplicar una probabilidad linealmente se usa `DI_Factor`. Varios efectos sobre un parámetro se aplican en el orden sustituir → multiplicar (factores, tasas, odds) → restar; dos sustituciones son un error. Las subclases de `Effect` mantienen su operación.

**Utilidades:** una utilidad con `isDisutility = false` es un valor absoluto y se convierte en desutilidad: utilidad basal − u, igual que en el DES. Limitación documentada: se asume que la utilidad absoluta y la basal tienen la misma referencia.
 
**Horizonte temporal (árbol):** `hasTimeHorizon` del experimento, en años y sin redondear (`ExperimentWrapper.getDeclaredTimeHorizon`), se escribe en el rango `timeHorizon` del Excel (`ControlSheet`). Los años de vida de cada hoja son MIN(LE de la hoja, horizonte), y con ellos se limitan los pagos anuales, los AVAC y los pagos de una vez posteriores (P51; P52: 24 horas). Sin horizonte, la vida entera (la plantilla mantiene 150). Un horizonte no positivo es `Malformed`. El DES lo redondea a años enteros (con aviso).

**Población sin edad o sexo (D10):** se avisa y se suponen 18 años y un 50 % de mujeres (`PopulationWrapper.DEFAULT_AGE` y `DEFAULT_PROPORTION_OF_WOMEN`). En el árbol, la edad solo interpreta las edades de inicio y fin (P59) y el sexo no se usa (solo el aviso); el cribado neonatal supone 0 años (`NBSModel.getDefaultInitialAge`). En el DES, edad constante de 18 y sexo Bernoulli(0,5) (D02). Sin esperanza de vida, el árbol supone 100 años con aviso (parámetro sintético `DefaultLifeExpectancy`, P60); sin utilidad basal, 1 con aviso (`DefaultBaseUtility`, P63).

**Ventanas temporales:**
- `hasOnsetAge` y `hasEndAge` son edades, no tiempos desde el inicio, y delimitan la ventana en la que el elemento puede aparecer y tiene efecto. Con Age0 = edad inicial de la población (si no la define, 18 con aviso, D10; 0 en el cribado neonatal) y LY = años de vida de la hoja:
  - Inicio = MAX(0, Onset − Age0);
  - Fin = MIN(LY, End − Age0);
  - Duración = MAX(0, Fin − Inicio).
- Solo se cuenta lo que ocurre entre la edad inicial y la muerte.
- Pagos anuales: `PV(r, Duración, -x) / (1 + r) ^ Inicio`.
- Pagos de una vez: en el momento 0 si no hay edad de inicio; en `Onset − Age0` si Age0 ≤ Onset ≤ Age0 + LY; si no, no se cobran. Una edad de inicio anterior a la edad inicial significa que el evento ocurrió antes del modelo.
**Progresiones sin riesgo:**
- Si no pertenecen a un grupo de alternativas de dos o más miembros, están siempre activas en su contexto y no generan nodo. Una manifestación propia de un desarrollo solo está activa donde ese desarrollo lo está.
- En un grupo de alternativas, el miembro sin riesgo es la rama por defecto (1 − suma del resto). Solo se admite uno por grupo, y no es compatible con `hasNullProgression = true`.
**Muerte inmediata de una progresión (árbol, fase 16):** un `InstantDeathEffect` de un desarrollo o una manifestación ocurre en su aparición, T = MAX(0, edad de inicio − Age0) o 0 sin edad de inicio. No es un efecto del nodo: `ProgressionDeathExpander` abre bajo cada hoja donde el nodo está activo una rama de muerte con la probabilidad de la magnitud, con esperanza de vida MIN(T, la de la hoja sin la muerte), y otra de supervivencia; tras la muerte no se expande nada más (P66). Si el objetivo es un desarrollo o una crónica, su muerte se ignora con aviso, como la de la enfermedad: los pacientes ya sobrevivieron a su aparición (P67). Si es agudo, su episodio ocurre en el tiempo 0 y la muerte se aplica entonces (P68). La muerte de la enfermedad sigue en el tiempo 0. El DES aún no la lee (fase 22).

**Árbol trivial:** una hoja que cuelga directamente de una intervención tiene probabilidad 1.

**Manifestaciones agudas (árbol):** un único episodio entre la edad inicial y la muerte, con el mismo nodo que una crónica (reglas, dependencia de un desarrollo y efectos sobre la hoja).
- El riesgo es la probabilidad de que ocurra el episodio; una aguda sin riesgo ocurre siempre en su contexto (D1: el árbol empieza en la crisis).
- `hasFrequency` f (episodios por año, fase 11): no cambia la estructura del árbol. El riesgo es la probabilidad de tener episodios (sin riesgo, siempre en su contexto: P56). Los pagos de una vez cuyo dueño es el nodo de la aguda (los suyos, los de sus estrategias y los de sus resultados y efectos adversos) se multiplican por los episodios esperados: pago anual f·x dentro de la ventana del nodo (`BranchDestinationNode.getEpisodeFrequency`, `PayoffWrapper.applyDiscount`), que siguen sumándose siempre como pagos de una vez (P30, P55). Una aguda con frecuencia y efectos sobre la esperanza de vida (muerte inmediata, LER, tasa de mortalidad) se rechaza (N36, `Unsupported`, fase 16): no se pueden multiplicar por los episodios esperados. Si la aguda es el objetivo de la intervención, el árbol evalúa un único episodio y la frecuencia se ignora con aviso (P64; divergencia aceptada, véase «Divergencias conocidas»).
- Pagos de una vez: una vez por episodio, en el momento 0 o en la edad de inicio (reglas de las ventanas temporales); una utilidad de una vez es una pérdida de AVAC. Pagos anuales: se ignoran con aviso, como en el DES.

**Objetivo de las intervenciones (D1):** cada intervención declara su objetivo, la enfermedad o un elemento de su progresión (`isInterventionOf` o su inversa `hasIntervention`, que se leen en las dos direcciones). El tiempo 0 es el momento en que se aplica la intervención: todos los pacientes presentan el objetivo y la intervención está activa toda la simulación. Con un objetivo agudo, todos empiezan con un episodio; el árbol evalúa ese episodio y el DES también los siguientes, tratando cada uno.
- Solo cuentan los objetivos incluidos en el modelo (una ontología puede contener varios modelos). Sin objetivo: la enfermedad, con aviso. Más de un objetivo (N15), un objetivo ajeno a la enfermedad o intervenciones comparadas con objetivos distintos (N14): `MalformedOSDiModelException`. Etapas y manifestaciones propias de un desarrollo como objetivo (N16) y objetivos con restricción temporal (edad de inicio o fin; N35, como en el DES, porque todos presentan el objetivo en el tiempo 0): `UnsupportedOSDiFeatureException`.
- Objetivo en la enfermedad: el árbol no cambia. Objetivo en un elemento T: el árbol empieza en los pacientes que presentan T (rama única con probabilidad 1; se ignoran su riesgo y sus reglas). Se mantienen los pagos y efectos de la enfermedad salvo su muerte inmediata (ocurre al inicio de la enfermedad). Solo se incluye lo que depende de T: las manifestaciones propias de un desarrollo (I04); nada más si T es una manifestación (I03).
- Si T es aguda, todos empiezan con un episodio en el tiempo 0 y el árbol evalúa ese único episodio: su frecuencia se ignora con un aviso que lo dice (P64) y los pagos de una vez de la intervención se aplican una vez. Los pagos anuales de la intervención se ignoran con aviso. El modelo de cribado neonatal solo admite la enfermedad como objetivo.
- DES (`DESInterventionTarget`): el tiempo 0 es el momento en que se aplica la intervención, que está activa toda la simulación; la población describe a los pacientes en ese momento. Objetivo en la enfermedad: sin cambios. T crónica: todos empiezan con T (proporción inicial 1, supuesta con aviso si la población no la declara); su aparición no se simula y su riesgo se ignora; sus pagos de una vez, en el tiempo 0, y los anuales desde el tiempo 0; sus progresiones se planifican desde el tiempo 0 (D04). T aguda: todos tienen un episodio en el tiempo 0 (`TargetEpisodePathways`) y los siguientes salen de su frecuencia (tasa exponencial, D07) o, si no tiene, de su riesgo (D06; con las dos, el riesgo se ignora con aviso); los efectos sobre el riesgo actúan desde el principio; los pagos de una vez de la intervención se aplican en cada episodio, incluido el del tiempo 0 (`OSDiIntervention.appliesOneTimePayoffsOn`), y los anuales se ignoran con aviso. Las demás progresiones del tiempo 0 son solo las declaradas con `hasInitialProportion` (aviso si a T solo se llega desde progresiones sin proporción declarada). `Malformed`: proporción inicial explícita de T distinta de 1 (D05), prevalencia menor que 1, una incidencia o una progresión inicial que excluye a T. `Unsupported`: desarrollo (D08), etapa, manifestación propia de un desarrollo o T con restricción temporal.

**Estrategias (D2):** las intervenciones no declaran estrategias (`hasStrategy` en una intervención: `MalformedOSDiModelException`); las cambian con un `StrategyReplacementEffect` (`affects`: una condición de salud; `hasReplacementStrategy`: una estrategia o un grupo; sin magnitud, que se ignora con aviso).
- La sustitución se aplica en el brazo de la intervención y por tipo (detección = cribado o diagnóstico; seguimiento; tratamiento): cada estrategia nueva sustituye a las de su tipo de la condición de salud, o se le asigna si no tenía; las de otros tipos se mantienen (P34, P35, P41). Dos sustituciones sobre la misma condición en un brazo (N17), un efecto de otra clase que afecte a una condición de salud (N18) o una sustitución declarada por la enfermedad o una progresión: `MalformedOSDiModelException`.
- Costes y utilidades de las estrategias (seguimiento y tratamiento) se suman a los propios del elemento (P33): el modelador elige qué incluye en cada modelo, porque solo se lee lo que el modelo incluye.
- Coste de una estrategia: sus costes propios más los de las tecnologías que usa. La pauta de la tecnología (o, si no tiene, la de la estrategia) hace que su coste sea por aplicación (c): con r = `hasFrequency` × 8760 / `hasPeriod` (sin periodo, la frecuencia es anual), inicio = inicio del nodo + `hasStartOffset` y L = MIN(`hasDuration`, `hasCount` / r), pago anual r·c durante [inicio, inicio + L] recortado al nodo y a la vida (P36, P38, P39); sin frecuencia, N·c de una vez en el inicio, con N = `hasCount` o 1 (P37, P40). Sin pauta, los costes de la tecnología son pagos normales.

**Resultados de estrategias (D4–D7, árbol):** jerarquía `StrategyOutcome` → `TreatmentOutcome` (`SuccessOutcome`, `FailureOutcome`) y `DetectionOutcome` (positivo, negativo, no concluyente; solo en el NBS, ver abajo). `failsIf` (parámetro o condición de salud, D5) es la forma abreviada de fracaso y éxito.
- Los resultados se expanden bajo cada hoja (`StrategyOutcomeExpander`): una rama por resultado con su riesgo (el que no tiene riesgo se lleva el resto). Con `failsIf` hacia una condición, fracasa donde la condición está activa y tiene éxito donde no; el fracaso ocurre en T = MAX(inicio de la estrategia, edad de inicio de la condición − Age0) (D5, P61).
- Momento T = inicio de la estrategia + `hasEvaluationTime` (inicio, con aviso, si falta). Los pagos anuales de la estrategia van hasta T si el resultado tiene estrategia siguiente o resuelve; si no, hasta el final del nodo. La siguiente empieza en T. Pagos del resultado: una vez en T (anuales ignorados con aviso). «Resuelve»: los pagos anuales de la condición paran en T; sus efectos sobre la LE se mantienen, con aviso.
- Riesgo de tiempo hasta el evento T de un resultado: 1 − e^(−τ/T), con τ su `hasEvaluationTime` o, si falta, el horizonte (P54).
- Rechazos: ciclos (N23) y riesgo de tiempo hasta el evento sin tiempo de evaluación ni horizonte (N24), `Unsupported`; dos resultados sin riesgo (N25) y `failsIf` con resultados explícitos (N26), `Malformed`. Estrategias con resultados cuyos costes siguen una pauta: `Unsupported`.
- Grupo de estrategias alternativas como estrategia siguiente (fase 12, `NextStrategy`): de un resultado (`followedByStrategy`), de `followedOnFailureBy`/`followedOnSuccessBy` o de la estrategia. Cada paciente recibe un miembro con su `hasProportionWithinGroup` (como mucho uno sin proporción, que se lleva el resto); una rama `STRATEGY: …` por miembro (P58). Grupo sin proporciones (N33, `Unsupported`; en una sustitución, un grupo significa «todas a la vez»), varios miembros sin proporción o proporciones deterministas que no suman 1 sin miembro por defecto (N34, `Malformed`). En las cadenas de detección del NBS, `Unsupported`.
- Recaída tras la respuesta (D9, sin vocabulario nuevo): el éxito va seguido (`followedOnSuccessBy` o el `followedByStrategy` de su `SuccessOutcome`) de una `FollowUpStrategy` cuyo fracaso es la recaída (probabilidad entre quienes respondieron), seguido del tratamiento de la recaída (P50). Una recurrencia a largo plazo es un nuevo episodio de la misma aguda (fase 11).

**Efectos adversos (D8, árbol):** `AdverseEvent` (subclase de `HealthCondition`, disjunta de `Disease` y `ClinicalProgressionElement`), `hasAdverseEvent` / `isAdverseEventOf` (de `Strategy`) e `isOccurrenceOf` (solo identifica la condición; no activa su estructura). Regla para quien modela: problema de la evolución natural cuyo riesgo cambia la estrategia → `Effect`; problema provocado por la estrategia → `AdverseEvent`.
- Se expanden bajo las hojas (`StrategyOutcomeExpander`) cada vez que una rama aplica una estrategia (con o sin resultados, tras un resultado o como estrategia de otro efecto adverso), antes de sus resultados: una rama independiente por efecto adverso con su probabilidad por aplicación (riesgo obligatorio) y otra sin él.
- Son independientes del resultado, salvo `failsIf` hacia el efecto adverso: entonces el fracaso ocurre donde el efecto adverso ocurrió (P48). Pagos de una vez al inicio de la estrategia (anuales ignorados con aviso); sus efectos se aplican en su rama; un `InstantDeathEffect` abre una rama de muerte en la que no se expande nada más; la muerte ocurre al inicio de la estrategia T: esperanza de vida MIN(T, la de la hoja sin la muerte), así que los años de vida y los pagos se recortan en T (P49 con T = 0; P65 con T = 10, fase 16). La muerte inmediata de la enfermedad sigue ocurriendo en el tiempo 0; sus estrategias se aplican en su rama.
- Rechazos: sin riesgo, con varios o con un riesgo que no es un parámetro (N31, `Malformed`); riesgo de tiempo hasta el evento (N32, `Unsupported`); efectos adversos en las estrategias de detección del NBS (`Unsupported`). El DES no los simula: una estrategia de tratamiento o seguimiento con efectos adversos se rechaza (`Unsupported`).

**Cribado neonatal (NBS):** las intervenciones de detección no declaran `hasSensitivity`, `hasSpecificity`, `detects` ni `hasTemporaryThreshold` (`MalformedOSDiModelException`, N20 y N22): la enfermedad que detectan es su objetivo, y lo demás es de sus estrategias de detección.
- Estrategias de detección de un brazo: las de la enfermedad tras la sustitución de la intervención (por tipo). La intervención de cribado suele sustituirlas por un grupo {cribado, diagnóstico}. Como mucho una de cribado y una de diagnóstico por brazo (`Unsupported`); cribado en el brazo sin cribado (N21) o `detects` hacia otra enfermedad: `Malformed`.
- Brazo con cribado: toda la población paga los costes propios de la intervención con `ScreeningCat` más los de la estrategia de cribado; sensibilidad y especificidad de la estrategia de cribado (1 con aviso si faltan); verdaderos y falsos positivos pagan el diagnóstico (costes propios de la enfermedad con `DiagnosisCat` más la estrategia de diagnóstico del brazo). Brazo sin cribado: los enfermos pagan el diagnóstico. La sensibilidad y especificidad de la estrategia de diagnóstico no se usan. Las sustituciones del brazo llegan también al subárbol de la enfermedad (B03).
- Resultados de detección (D6, `NBSScreeningInterventionBuilder`): enfermos y sanos se ramifican en los resultados de la estrategia de cribado con `hasRiskIfDiseased` / `hasRiskIfNotDiseased` (el que no tiene riesgo para un estado se lleva el resto). Sensibilidad y especificidad se expanden a positivo y negativo (mismo árbol que antes; B04 ≡ B01). Un positivo sin estrategia propia sigue el `followedByStrategy` de la estrategia de cribado o, si no, el diagnóstico del brazo. Resultado seguido de una estrategia de diagnóstico: confirmación perfecta (costes propios con `DiagnosisCat` + coste de esa estrategia; enfermos = verdaderos positivos con los efectos de la intervención, sanos descartados; B06). Seguido de otra estrategia de detección (prueba repetida o de segundo nivel): paga su coste y se vuelve a ramificar en el mismo estado (B05). Negativo: fin (su estrategia siguiente se ignora con aviso). Pagos del resultado una vez y sus efectos en su rama; anuales y `hasEvaluationTime` ignorados con aviso.
- Rechazos: dos resultados sin riesgo para un estado (N27), positivo o no concluyente seguido de una estrategia que no es de detección (N28), no concluyente sin estrategia siguiente, forma abreviada con resultados explícitos: `Malformed`. Ciclos en la cadena de pruebas (N29) y estrategia de diagnóstico con resultados explícitos, en el brazo (N30) o como confirmación: `Unsupported`. Fuera del NBS, una estrategia de detección con resultados explícitos: `Unsupported`.
 
**Sexo de la población (DES):** el parámetro `hasSex` es la heterogeneidad del sexo (primer orden; 0 = hombre, 1 = mujer). Si es determinista, de segundo orden o calculado, es la proporción de mujeres p y cada paciente se sortea con un Bernoulli(p); el segundo orden se muestrea una vez por simulación (valor esperado en el caso base). Si es de primer orden, debe ser una distribución discreta (Bernoulli). La edad todavía no distingue los dos niveles.

## Divergencias conocidas entre árbol y DES

Son limitaciones o diferencias de los generadores, no del conocimiento.
 
- El DES no simula desarrollos (sin riesgo, sin pagos, sin estado) e ignora las reglas de combinación de progresiones; las manifestaciones solo se excluyen entre sí mediante `supersedesClinicalProgression`.
- En el DES, una manifestación sin riesgo solo ocurre a través de `hasInitialProportion`; en el árbol está siempre activa.
- El árbol rechaza `hasInitialProportion` con `UnsupportedOSDiFeatureException` (N07).
- Estrategias en el DES (D2, `DESStrategyPayoffs`): sustitución por tipo como en el árbol; los pagos de las estrategias de tratamiento y seguimiento del brazo (todos, no solo el primero) se suman a los de su condición con el calendario de la condición: enfermedad, anuales desde el tiempo 0 y de una vez en el tiempo 0 (D09, `Disease.getStartOfSimulationCost`); crónica, anuales mientras está y de una vez en su aparición (D11); aguda, de una vez en cada episodio y anuales ignorados con aviso (D10). El DES no simula resultados: estrategias con resultados (D14), efectos adversos o pautas (D15) se rechazan (`Unsupported`). Las sustituciones sobre un desarrollo se ignoran con aviso.
- El DES ignora los efectos cuya causa no es una intervención; en el árbol se aplican los efectos de intervenciones, enfermedad y progresiones.
- Detección en el DES: la sensibilidad y la especificidad de una intervención de detección salen de la estrategia de detección de su brazo, las de la enfermedad tras la sustitución por tipo (1 si faltan; D12); más de una del mismo tipo en un brazo se rechaza (D13, `Unsupported`); sus costes no se aplican y todavía no se programan pruebas. Una estrategia de detección con resultados explícitos se rechaza (`Unsupported`).
- `Pathway` (con `requires`) solo se admite en el DES; el árbol lo rechaza.
- Manifestaciones agudas: el árbol cuenta un episodio y el DES todos los que ocurran; con varios pagos de una vez, el árbol los suma y el DES usa el primero (con aviso).
- Objetivo agudo (divergencia aceptada, fase 15): el árbol evalúa un único episodio, el del tiempo 0 (ignora la frecuencia con un aviso que lo dice y aplica una vez los pagos de una vez de la intervención; P64); el DES simula el episodio del tiempo 0 y los siguientes, y aplica los pagos de una vez de la intervención en cada uno.
- Pagos de una vez de una intervención en el DES (coste y utilidad, que es una pérdida de AVAC como en D7): una intervención que no es de detección los aplica una vez, al inicio de la simulación (`Intervention.appliesOneTimePayoffsAtStart`, D03), como en el árbol, salvo con objetivo agudo, en que los aplica en cada episodio (`Intervention.appliesOneTimePayoffsOn`). Las de detección los aplican con cada prueba (`SCREEN`); `OSDiDetectionIntervention` todavía no programa pruebas, así que no los aplica nunca.
- Trabajo futuro (DES con desarrollos): grupo de alternativas = sorteo categórico al inicio; coexistente con riesgo p = sorteo independiente; desarrollo sin riesgo = siempre presente; pagos del desarrollo = anuales mientras lo tenga; manifestación propia = riesgo solo para pacientes con ese desarrollo; manifestación sin riesgo = proporción inicial 1 en su contexto.
## Limitaciones y TODO pendientes
 
- El árbol rechaza un `Pathway` como caracterización del riesgo (sin test) y un riesgo cuyo `DataItemType` no sea una probabilidad (N04); `DI_TimeToEvent` se convierte en una probabilidad (véase más abajo).
- El árbol ignora `supersedesClinicalProgression` y `hasDuration`; `hasFrequency` solo se lee en las manifestaciones agudas (véase «Manifestaciones agudas»).
- `SequentialCombinationRule` se trata como coexistente sin aviso en el árbol; no se leen `hasFirst` ni `hasNext`. El DES ignora todas las reglas con aviso.
- Estrategias en el árbol: no se leen `followedByStrategy` de estrategias sin resultados (con aviso), `hasConditionExpression` de la estrategia ni `failsIf`. Las pautas con subpautas, `hasConditionExpression` o edades de aplicación se rechazan (`UnsupportedOSDiFeatureException`, N19); TODO: soportarlas. `hasDose` no se usa. Falsos negativos del cribado: no pagan diagnóstico; pendiente de decidir (según la enfermedad, diagnóstico clínico tardío o muerte sin diagnóstico).
- `Group` no tiene wrapper. Los grupos de estrategias se leen en las sustituciones (todas a la vez) y como estrategia siguiente (alternativas con `hasProportionWithinGroup`, `NextStrategy`); los demás grupos no se leen en el árbol.
- Riesgo `DI_TimeToEvent` T de una progresión en el árbol (D6): probabilidad del evento dentro del horizonte, 1 − e^(−H/T) (exponencial; P53); sin horizonte, la anual, 1 − e^(−1/T), con aviso (P26). Se calcula en la fórmula de cada rama con T modificado por los efectos de la ruta (`AbstractModelFactory.getTimeToEventProbability`); el parámetro sintético `P_…` no se escribe en el Excel. El RR sobre un tiempo sigue rechazado (N12); el riesgo de un efecto adverso no puede ser un tiempo (N32).
- Las operaciones lineales (Factor, Ratio, MeanDifference) sobre una probabilidad no se recortan a [0, 1]; solo se avisa si los dos valores son deterministas.
- MAX aplicado a totales de toda la vida: no es correcto si los elementos tienen ventanas temporales distintas.
- Huecos de cobertura: estrategias con utilidades, pautas con descuento o con ventanas temporales del nodo, etapas y reglas secuenciales, rechazo de `Pathway` en árboles, aserciones sobre vías y manifestaciones agudas en el DES, parámetros probabilísticos o calculados.
- Los recursos `/OSDi.ttl`, `/skos.rdf` y `/time.owl` están en la raíz del jar; conviene moverlos a una ruta de paquete para evitar colisiones en el classpath.
- `OSDi.ttl` todavía tiene comentarios con convenciones de generación (árboles y DES); hay que moverlos a `docs/generadores/` (ver `docs/plan_OSDi_1.4_transiciones.md`, fase 2).
## Notas técnicas
 
- El proyecto compila con `release 25`: si Maven usa otro JDK, ejecutar con `JAVA_HOME` apuntando a un JDK 25.
- El IDE también compila en `target/`: no editar las fuentes mientras se ejecutan los tests, y si aparecen errores `Unresolved compilation problem` o clases no encontradas, ejecutar `mvn -pl jades-hta -am clean test`.
- OWL API 5.5.0 con `StructuralReasoner` (no comprueba la coherencia); HermiT 1.4.5.519 solo en `TestOntologyConsistency`, con `ignoreUnsupportedDatatypes` por OWL-Time. owlexplanation 5.0.0 falla con un `NullPointerException` interno al explicar una incoherencia: para localizarla, reducir los asertos hasta un conjunto mínimo incoherente comprobando con HermiT (fase 17). Apache POI 5.4.1 para el Excel.
- `OSDiMain genExcel --osdiPath <fichero> --osdiExperiment <experimento> --excelPath <xlsm>` genera el Excel de un árbol fuera de los tests: registra las factorías de árboles (`CentralModelFactory.registerDefaultFactories`, idempotente) y acepta rutas de fichero absolutas o relativas sin `file:///` (`OntologyLoader.getOntologyDocumentSourceFromString`: primero un fichero existente; si no, un IRI absoluto con esquema de más de una letra). `TestOSDiMainGenExcel` (fase 18).
- `OSDiWrapper` resuelve las importaciones de SKOS y OWL-Time con copias locales (`SimpleIRIMapper`) para no depender de w3.org (error HTTP 429).
- `OSDiWrapper.Builder.build` mapea la `owl:versionIRI` declarada en la copia local de `OSDi.ttl` al núcleo ya cargado. Si se cambia esa versión, hay que actualizar a la vez los `owl:imports` de las ontologías de prueba, o se intentará descargar la versión antigua.
- Convención de descuento del Excel: anualidad vencida; actualización de costes con IPC: `ROUND(1000*CPI(estudio)/CPI(año), 0)/1000`, salvo si el año del coste es el del estudio (no se actualiza; `ParamSheet.updateCost`). La tabla CPI de la plantilla es el IPC español de 2002 a 2026: un estudio de otro año solo funciona si todos sus costes son de ese año (P57), y actualizar costes en otra moneda es aproximado.