# Generación de árboles de decisión en JaDES

Cómo traduce JaDES el conocimiento de OSDi a un árbol de decisión exportado a Excel: qué supuestos y aproximaciones introduce y qué no puede representar. La semántica conceptual está en `OSDi.ttl`; los supuestos comunes a todos los generadores, en [comun.md](comun.md). Los casos (S, P, I, B, N) son los de `jades-hta/src/test/resources/OSDi_test_tree_*.ttl`.

## Perfil de capacidades

Confirmado en la fase 6 de [plan_OSDi_1.4_transiciones.md](../plan_OSDi_1.4_transiciones.md) (apartado 6.1, donde se define cuándo está presente cada característica). Está declarado en código en `GeneratorProfile`, que el analizador de adecuación (`AdequacyAnalyzer`) usa para dar su veredicto; si cambia, hay que cambiar los dos. Es el perfil al que llegará el árbol en la fase 7.

| Id | Característica | Árbol |
|---|---|---|
| F1 | Heterogeneidad inicial (alternativas, proporciones) | Soporta (la proporción inicial compite con las rutas del elemento; desde la fase 7.4) |
| F2 | Riesgos que compiten | Aproxima (probabilidades para todo el horizonte; se pierde el orden temporal) |
| F3 | Transiciones encadenadas (con origen) | Aproxima (ramas anidadas, sin tiempos) |
| F4 | Transiciones hacia atrás o ciclos | No soporta |
| F5 | Eventos agudos recurrentes (frecuencia) | Aproxima (número esperado de episodios × pagos) |
| F6 | Dependencia de la historia | Soporta (el camino es la historia) |
| F7 | Riesgos que dependen de la edad o del tiempo | Aproxima (ventanas) |
| F8 | Dependencia del tiempo de permanencia | No soporta |
| F9 | Atributos individuales continuos | No soporta (un atributo es una característica de cada individuo y un árbol no es un modelo individual: el valor medio sería un análisis endeble; mejor un DES; decidido en la fase 7.6) |
| F10 | Muerte como transición, con mortalidad absoluta | Aproxima (reducción de la esperanza de vida, con tasa constante) |

## Estructura del árbol

- **Elementos activos:** los métodos de combinación (`Experiment`) se aplican a los elementos del camino hasta cada hoja.
- **Progresiones sin riesgo:** las que están siempre presentes en su contexto no generan nodo. En un grupo de alternativas, el miembro sin riesgo es la rama por defecto (1 − suma del resto).
- **Árbol trivial:** una hoja que cuelga directamente de una intervención tiene probabilidad 1.
- **Riesgo de una progresión:** se usa como la probabilidad de que el elemento aparezca en la vida de la hoja. Se admiten como probabilidad los tipos LifetimeProbability (tal cual, N37), Probability, Proportion, Incidence, Prevalence, BirthPrevalence, Sensitivity y Specificity (`AbstractModelFactory.getProbabilityParameterFromProbabilityTypes`); otro tipo se rechaza (N04).
- **Tasas y probabilidades con periodo (fase 7.5, decisión D):** una tasa λ (`DI_Rate`), o una probabilidad p en un periodo T (`DI_Probability` con `hasReferencePeriod`, λ = −ln(1 − p)/T), se convierte en la probabilidad del evento dentro de la ventana de la ruta: 1 − e^(−λW), con W = MAX(0, MIN(L, Fin − Age0) − MAX(0, Inicio − Age0)), L el horizonte H o, sin horizonte, la esperanza de vida base de la población (sin los efectos del camino; usar la de la hoja sería circular), e Inicio y Fin las edades del elemento (A16). Supone una tasa constante. El parámetro sintético `P_Window_…` no se escribe en el Excel: su fórmula se calcula en cada rama con el riesgo modificado por los efectos del camino (`AbstractModelFactory.WindowProbability`; R13–R15). Una `DI_Probability` sin periodo que no está disparada se usa como hasta ahora, como probabilidad en la vida de la hoja (el validador avisa, W3).
- **Tiempo hasta el evento** T de una progresión (D6): probabilidad del evento dentro del horizonte H, 1 − e^(−H/T) (supone un tiempo exponencial; P53). Sin horizonte, la anual, 1 − e^(−1/T), con aviso (P26). Se calcula en la fórmula de cada rama con T modificado por los efectos de la ruta (`AbstractModelFactory.getTimeToEventProbability`); el parámetro sintético `P_…` no se escribe en el Excel.
- **Forma canónica (fase 7):** el árbol normaliza el modelo y, antes de generarlo, pasa el analizador de adecuación: si el árbol no es adecuado, `Unsupported` con el informe; las aproximaciones van al log como aviso. Lee, para cada elemento, las rutas canónicas hacia él (`CanonicalProgressionRisk`); los miembros de una regla de alternativas, por su `hasProportionWithinGroup`.
- **Rutas en una rama:** el camino es la historia. Una ruta se aplica si están en la rama los elementos que requiere (`requires`, `requiresHistoryOf`, la aguda que la dispara) y no los que excluye (`requiresAbsenceOf`, `requiresNoHistoryOf`); las anuladas por otra aplicable (`overridesPathway`, C3) no cuentan. Sin ninguna ruta aplicable, el elemento no aparece en la rama; con una de duración 0 o solo de frecuencia, está siempre; si no, aparece con la probabilidad de las rutas aplicables, que compiten: 1 − Π(1 − pᵢ) (C2; exacto con riesgos constantes en la misma ventana). Un elemento se decide después de los que mencionan las condiciones de sus rutas (R01–R08).
- **Ausencia (`requiresAbsenceOf`, `supersedes` en un sentido):** se evalúa sobre toda la vida de la rama: se pierde el orden temporal (aproximación de F2; R04, R08).
- **Subprogresión con varios padres:** aparece en el contexto de cualquiera de ellos, una vez (S18).
- **Rutas con origen y elementos que terminan (fase 7.3):** una ruta con origen A requiere que A esté presente y termina A; `endsClinicalProgression` termina otros elementos. En la rama, «presente» excluye lo que ha terminado un nodo posterior; la historia lo sigue incluyendo (`requiresHistoryOf`, disparos). La hoja representa el estado final (opción C1): los pagos y efectos de los elementos terminados no se aplican bajo el nodo que los termina (`BranchDestinationNode.getEndedHealthConditions`, `PayoffWrapper`). Se ignora el tiempo pasado en el elemento terminado, así que es una aproximación (F3; R09, R10). Terminar un elemento con estrategias con resultados, efectos adversos o pautas: `Unsupported`.
- **Proporción inicial (fase 7.4):** p₀ (`hasInitialProportion`, una prevalencia puntual en t₀) es la probabilidad de que el elemento ya esté al inicio. El árbol aplica los pagos de un elemento desde el inicio, sea prevalente o incidente, así que el elemento está en la rama con 1 − (1 − p₀)(1 − P), donde P es la probabilidad de las rutas aplicables: la proporción inicial actúa como un riesgo más que compite (N07, R11). `Unsupported`: proporción inicial de una subprogresión (condicionada a su contexto, R12), de un miembro de una regla de alternativas o de un elemento con edad de inicio o fin.
- **Orden con ausencias:** un elemento que solo depende de otros pendientes por su ausencia (el primer paso de una secuencia, o un elemento sustituido por los que vienen de él) se decide antes que ellos.
- **Modificadores de riesgo (fase 7.5b):** los `hasRiskModifier` de una ruta (los del elemento se copian a sus rutas, A3) se aplican al riesgo antes de convertirlo, en orden, como la magnitud de un efecto: un riesgo relativo o un cociente de riesgos m multiplica una tasa (x·m) y, sobre una probabilidad, la tasa constante subyacente, 1 − (1 − x)^m; un odds ratio, sobre una probabilidad, x·m/(1 − x + x·m); un factor, x·m (`AbstractModelFactory.ModifiedRisk`; R16, R17). Otros tipos, un odds ratio sobre una tasa y un modificador de un tiempo hasta el evento se rechazan (`Unsupported`). Un riesgo o modificador que depende de atributos del individuo (F9) lo rechaza el analizador (R23).
- **Rutas disparadas por los episodios de una aguda con frecuencia f (fase 7.6):** cada episodio dispara la ruta con probabilidad p, así que los eventos disparados ocurren con tasa p·f (se supone que los episodios ocurren con tasa constante), y la probabilidad en la ventana de la ruta es 1 − e^(−p·f·W). Si el primer episodio de la aguda ocurre según su riesgo (E2, a mitad de la ventana), 1 − (1 − p)·e^(−p·f·W/2) (R19, R20). Si el destino es otra aguda, sus episodios serían una frecuencia derivada de la de la primera: `Unsupported`; lo modela mejor una simulación de eventos discretos (R21).
- **Duraciones distintas de 0** (F8): `Unsupported` (el analizador rechaza el modelo, R22). Las edades de una ruta deben ser las de su elemento (las que copia A16). Si el elemento no declara una edad, sus rutas pueden declararla, siempre que todas compartan la misma ventana de aparición: el elemento aparece al inicio de esa ventana (aproximación F7) y sus pagos duran hasta su propia edad de fin, si la tiene (p. ej., un síntoma crónico que aparece en el segundo año y dura toda la vida; R24, R25). La ventana completa de la ruta convierte las tasas y las probabilidades con periodo. Rutas con ventanas distintas hacia el mismo elemento: `Unsupported`.
- **Reglas secuenciales:** se leen en su forma canónica (A11): una ruta hacia el primer paso y una ruta con origen de cada paso al siguiente (R10). La duración de un paso (F8) no se soporta.
- **`supersedesClinicalProgression`:** se lee en su forma canónica (A9): las rutas hacia el elemento que sustituye terminan el sustituido y, en un solo sentido, las rutas hacia el sustituido exigen la ausencia del otro (R04).
- **`hasDuration` de una progresión:** es una transición de salida (A14), que depende del tiempo de permanencia (F8): el árbol no la soporta y el analizador lo rechaza. Excepción: la duración de un episodio agudo cuyo final no cambia nada (pagos puntuales, sin efectos, sin estrategias con costes anuales o pautas, y sin rutas que partan de él o dependan de su presencia o ausencia) no es F8, y el árbol la ignora (F8c, F8d; Evans 1997).
- **Parámetros calculados en el Excel:** su fórmula usa las celdas con nombre de los parámetros de los que depende (`dependsOn`), así que se escriben después del resto, en orden de dependencias; un ciclo entre parámetros calculados es `Malformed`.

## Edades, horizonte y pagos

Con Age0 = edad inicial de la población (si no la define, ver [comun.md](comun.md)) y LY = años de vida de la hoja:

- **Ventana de una hoja:** Inicio = MAX(0, Onset − Age0); Fin = MIN(LY, End − Age0); Duración = MAX(0, Fin − Inicio).
- **Pagos anuales:** `PV(r, Duración, -x) / (1 + r) ^ Inicio`.
- **Pagos de una vez:** en el momento 0 si no hay edad de inicio; en `Onset − Age0` si Age0 ≤ Onset ≤ Age0 + LY; si no, no se cobran.
- **Esperanza de vida de una hoja:** MAX(0, LE / IMR − LER). Dividir la esperanza de vida por la razón de tasas combinada supone una mortalidad constante (exponencial).
- **Horizonte temporal:** `hasTimeHorizon`, en años y sin redondear (`ExperimentWrapper.getDeclaredTimeHorizon`), se escribe en el rango `timeHorizon` del Excel (`ControlSheet`). Los años de vida de cada hoja son MIN(LE de la hoja, horizonte), y con ellos se limitan los pagos anuales, los AVAC y los pagos de una vez posteriores (P51; P52: 24 horas). Sin horizonte, la vida entera (la plantilla mantiene 150). Un horizonte no positivo es `Malformed`.
- **Edad y sexo de la población:** la edad solo interpreta las edades de inicio y fin (P59); el sexo no se usa (solo el aviso de [comun.md](comun.md)).
- **Excel:** anualidad vencida; actualización de costes con IPC: `ROUND(1000*CPI(estudio)/CPI(año), 0)/1000`, salvo si el año del coste es el del estudio (`ParamSheet.updateCost`). La tabla CPI de la plantilla es el IPC español de 2002 a 2026: un estudio de otro año solo funciona si todos sus costes son de ese año (P57), y actualizar costes en otra moneda es aproximado.

## Muerte inmediata de una progresión (fase 16)

Un `InstantDeathEffect` de un desarrollo o una manifestación ocurre en su aparición, T = MAX(0, edad de inicio − Age0), o 0 sin edad de inicio. No es un efecto del nodo: `ProgressionDeathExpander` abre bajo cada hoja donde el nodo está activo una rama de muerte con la probabilidad de la magnitud, con esperanza de vida MIN(T, la de la hoja sin la muerte), y otra de supervivencia; tras la muerte no se expande nada más (P66). Si el objetivo de las intervenciones es un desarrollo o una crónica, su muerte se ignora con aviso, como la de la enfermedad: los pacientes ya sobrevivieron a su aparición (P67). Si es agudo, su episodio ocurre en el tiempo 0 y la muerte se aplica entonces (P68). La muerte de la enfermedad ocurre en el tiempo 0.

## Muerte como transición (fase 7.5c)

Una `DeathTransition` de la enfermedad que no está disparada suma su tasa constante λ a la mortalidad de las hojas donde se cumplen sus condiciones (opción F de la fase 7): con μ = 1/LE la mortalidad de fondo, la esperanza de vida de la hoja es LE/(IMR + Σλ·LE), con IMR la razón de tasas combinada de la hoja (1 si no hay). Supone que la tasa actúa desde el tiempo 0 y que la mortalidad es constante (R18). El riesgo debe ser una tasa o una probabilidad con periodo (λ = −ln(1 − p)/T), con sus modificadores; una probabilidad de toda la vida no se puede convertir en tasa: `Unsupported`. Las transiciones de muerte disparadas que deriva la normalización de un `InstantDeathEffect` (A6) siguen la sección anterior; una disparada declarada por el usuario: `Unsupported`.

## Manifestaciones agudas

- Un nodo de una aguda representa a los pacientes que la padecen, con el mismo nodo que una crónica (reglas, dependencia de un desarrollo y efectos sobre la hoja). Su riesgo es la probabilidad de padecerla; sin riesgo, siempre en su contexto.
- **Sin frecuencia:** un único episodio entre la edad inicial y la muerte.
- **Con frecuencia f** (episodios por año, fase 11): no cambia la estructura del árbol. Los pagos de una vez cuyo dueño es el nodo de la aguda (los suyos, los de sus estrategias y los de sus resultados y efectos adversos) se multiplican por los episodios esperados, y se siguen sumando siempre como un pago de una vez (`BranchDestinationNode.getEpisodeFrequency`, `PayoffWrapper.applyDiscount`):
  - Sin riesgo (siempre en su contexto): pago anual f·x dentro de la ventana W del nodo; f·W episodios (P56).
  - Con riesgo: el primer episodio según el riesgo y los siguientes según la frecuencia (decisión 3b de la fase 5). El árbol no sabe cuándo ocurre el primero y lo supone a mitad de la ventana (opción E2 de la fase 7): x en Mid = Inicio + W/2, más el pago anual f·x en [Mid, Fin]; 1 + f·W/2 episodios (P30, P55). Es una aproximación.
- Una aguda con frecuencia y efectos sobre la esperanza de vida (muerte inmediata, LER, tasa de mortalidad) se rechaza (N36, `Unsupported`): no se pueden multiplicar por los episodios esperados.
- **Pagos:** los de una vez, una vez por episodio, en el momento 0 o en la edad de inicio; una utilidad de una vez es una pérdida de AVAC. Los anuales se ignoran con aviso.

## Objetivo de las intervenciones (D1)

La semántica (objetivo, tiempo 0, rechazos `Malformed`) está en `OSDi.ttl` (`hasIntervention`). En el árbol:

- Objetivo en la enfermedad: el árbol no cambia. Objetivo en un elemento T: el árbol empieza en los pacientes que presentan T (rama única con probabilidad 1; se ignoran su riesgo y sus reglas). Se mantienen los pagos y efectos de la enfermedad, salvo su muerte inmediata (ocurre al inicio de la enfermedad). Solo se incluye lo que depende de T: las manifestaciones propias de un desarrollo (I04); nada más si T es una manifestación (I03).
- Si T es aguda, todos empiezan con un episodio en el tiempo 0 y el árbol evalúa ese único episodio: su frecuencia se ignora con un aviso (P64) y los pagos de una vez de la intervención se aplican una vez. Los pagos anuales de la intervención se ignoran con aviso.
- `Unsupported`: etapas y manifestaciones propias de un desarrollo como objetivo (N16) y objetivos con edad de inicio o fin (N35). El modelo de cribado neonatal solo admite la enfermedad como objetivo.

## Estrategias (D2)

- Los costes y utilidades de las estrategias de seguimiento y tratamiento se suman a los del elemento (P33).
- Coste de una estrategia: sus costes propios más los de las tecnologías que usa. La pauta de la tecnología (o, si no tiene, la de la estrategia) hace que su coste sea por aplicación (c): con r = `hasFrequency` × 8760 / `hasPeriod` (sin periodo, la frecuencia es anual), inicio = inicio del nodo + `hasStartOffset` y L = MIN(`hasDuration`, `hasCount` / r), pago anual r·c durante [inicio, inicio + L], recortado al nodo y a la vida (P36, P38, P39); sin frecuencia, N·c de una vez en el inicio, con N = `hasCount` o 1 (P37, P40). Sin pauta, los costes de la tecnología son pagos normales. Convertir las aplicaciones en un pago anual continuo es una aproximación.
- No se leen `followedByStrategy` de estrategias sin resultados (con aviso) ni `hasConditionExpression` de la estrategia. Las pautas con subpautas, `hasConditionExpression` o edades de aplicación se rechazan (N19). `hasDose` no se usa.

## Resultados de estrategias (D4–D7)

- Los resultados se expanden bajo cada hoja (`StrategyOutcomeExpander`): una rama por resultado con su riesgo (el que no tiene riesgo se lleva el resto). Con `failsIf` hacia una condición, fracasa donde la condición está activa y tiene éxito donde no; el fracaso ocurre en T = MAX(inicio de la estrategia, edad de inicio de la condición − Age0) (D5, P61).
- Momento T = inicio de la estrategia + `hasEvaluationTime`. **Sin tiempo de evaluación, el árbol supone que el resultado ocurre al inicio de la estrategia**, con aviso. Los pagos anuales de la estrategia van hasta T si el resultado tiene estrategia siguiente o resuelve; si no, hasta el final del nodo. La siguiente empieza en T. Pagos del resultado: una vez en T (anuales ignorados con aviso). «Resuelve»: los pagos anuales de la condición paran en T; sus efectos sobre la esperanza de vida se mantienen, con aviso.
- El éxito sin riesgo propio es la rama por defecto; el árbol no usa la duración de la condición (`hasDuration`) para fecharlo.
- Riesgo de tiempo hasta el evento T de un resultado: 1 − e^(−τ/T), con τ su `hasEvaluationTime` o, si falta, el horizonte (P54).
- Rechazos: una cadena de estrategias que vuelve a una estrategia ya aplicada (N23) y un riesgo de tiempo hasta el evento sin tiempo de evaluación ni horizonte (N24), `Unsupported`. Volver a una estrategia es conocimiento válido (C11): es una limitación del árbol. Dos resultados sin riesgo (N25) y `failsIf` con resultados explícitos (N26), `Malformed`. Estrategias con resultados cuyos costes siguen una pauta: `Unsupported`.
- Regla de estrategias alternativas como estrategia siguiente (fase 12; `AlternativeCombinationRule` con `hasCombinedItem` desde OSDi 1.4, `NextStrategy`): cada paciente recibe un miembro con su `hasProportionWithinGroup` (sin opción nula, como mucho uno sin proporción, que se lleva el resto) o ninguno con la opción nula (`hasNullOption`, que se lleva el resto). Una rama `STRATEGY: …` por miembro (P58) y una rama `STRATEGY: <regla>_NullOption` sin estrategia (P70). Varios miembros sin proporción, un miembro sin proporción con opción nula, o proporciones deterministas que no suman 1 (o más de 1 con opción nula): `Malformed` (N34). Alternativas por condiciones de aplicación, reglas de coexistencia o secuenciales y reglas anidadas: `Unsupported`. Un grupo: `Malformed` (N33). En las cadenas de detección del NBS, `Unsupported`.
- Recaída tras la respuesta (D9): el éxito va seguido de una `FollowUpStrategy` cuyo fracaso es la recaída, seguido del tratamiento de la recaída (P50).

## Efectos adversos (D8)

- Se expanden bajo las hojas (`StrategyOutcomeExpander`) cada vez que una rama aplica una estrategia (con o sin resultados, tras un resultado o como estrategia de otro efecto adverso), antes de sus resultados: una rama independiente por efecto adverso con su probabilidad por aplicación y otra sin él.
- Son independientes del resultado, salvo `failsIf` hacia el efecto adverso: entonces el fracaso ocurre donde el efecto adverso ocurrió (P48). Pagos de una vez al inicio de la estrategia (anuales ignorados con aviso); sus efectos se aplican en su rama; un `InstantDeathEffect` abre una rama de muerte en la que no se expande nada más, con la muerte al inicio de la estrategia T: esperanza de vida MIN(T, la de la hoja sin la muerte) (P49 con T = 0; P65 con T = 10).
- Rechazos: sin riesgo, con varios o con un riesgo que no es un parámetro (N31, `Malformed`); riesgo de tiempo hasta el evento (N32, `Unsupported`); efectos adversos en las estrategias de detección del NBS (`Unsupported`).

## Cribado neonatal (NBS)

- Estrategias de detección de un brazo: las de la enfermedad tras la sustitución de la intervención (por tipo). La intervención de cribado suele sustituirlas por una regla de coexistencia {cribado, diagnóstico}. Como mucho una de cribado y una de diagnóstico por brazo (`Unsupported`); cribado en el brazo sin cribado (N21) o `detects` hacia otra enfermedad: `Malformed`.
- Brazo con cribado: toda la población paga los costes propios de la intervención con `ScreeningCat` más los de la estrategia de cribado; sensibilidad y especificidad de la estrategia de cribado (1 con aviso si faltan); verdaderos y falsos positivos pagan el diagnóstico (costes propios de la enfermedad con `DiagnosisCat` más la estrategia de diagnóstico del brazo). Brazo sin cribado: los enfermos pagan el diagnóstico. La sensibilidad y especificidad de la estrategia de diagnóstico no se usan. Las sustituciones del brazo llegan también al subárbol de la enfermedad (B03).
- Resultados de detección (D6, `NBSScreeningInterventionBuilder`): enfermos y sanos se ramifican en los resultados de la estrategia de cribado con `hasRiskIfDiseased` / `hasRiskIfNotDiseased`. Sensibilidad y especificidad se expanden a positivo y negativo (B04 ≡ B01). Un positivo sin estrategia propia sigue el `followedByStrategy` de la estrategia de cribado o, si no, el diagnóstico del brazo. Resultado seguido de una estrategia de diagnóstico: confirmación perfecta (B06). Seguido de otra estrategia de detección: paga su coste y se vuelve a ramificar en el mismo estado (B05). Negativo: fin (su estrategia siguiente se ignora con aviso). Pagos del resultado una vez y sus efectos en su rama; anuales y `hasEvaluationTime` ignorados con aviso.
- Rechazos: dos resultados sin riesgo para un estado (N27), positivo o no concluyente seguido de una estrategia que no es de detección (N28), no concluyente sin estrategia siguiente, forma abreviada con resultados explícitos: `Malformed`. Ciclos en la cadena de pruebas (N29) y estrategia de diagnóstico con resultados explícitos (N30): `Unsupported`. Fuera del NBS, una estrategia de detección con resultados explícitos: `Unsupported`.
- Falsos negativos: no pagan diagnóstico; pendiente de decidir (diagnóstico clínico tardío o muerte sin diagnóstico, según la enfermedad).

## Limitaciones

- MAX aplicado a totales de toda la vida no es correcto si los elementos tienen ventanas temporales distintas.
- Las reglas de estrategias tienen el wrapper genérico (`ModelItemWrapperFactory`) y se leen donde se usan (`StrategyCombination`): en `hasStrategy` y en las sustituciones, una regla de coexistencia (sus miembros a la vez); como estrategia siguiente, una regla de alternativas. Un grupo usado como estrategia se rechaza (`Malformed`, N33 y N38): desde OSDi 1.4 solo clasifica.
