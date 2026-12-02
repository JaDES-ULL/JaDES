# Generación de simulaciones de eventos discretos (DES) en JaDES

Cómo traduce JaDES el conocimiento de OSDi a una simulación de eventos discretos: qué supuestos y aproximaciones introduce y qué no puede representar. La semántica conceptual está en `OSDi.ttl`; los supuestos comunes a todos los generadores, en [comun.md](comun.md). Los casos D son los de `jades-hta/src/test/resources/OSDi_test_des.ttl`.

## Perfil de capacidades

Confirmado en la fase 6 de [plan_OSDi_1.4_transiciones.md](../plan_OSDi_1.4_transiciones.md) (apartado 6.1, donde se define cuándo está presente cada característica). Está declarado en código en `GeneratorProfile`, que el analizador de adecuación (`AdequacyAnalyzer`) usa para dar su veredicto; si cambia, hay que cambiar los dos. Es el perfil al que llegará el DES en la fase 8; las diferencias actuales están en «Diferencias con la semántica decidida».

| Id | Característica | DES |
|---|---|---|
| F1–F10 | Todas | Soporta |

La mortalidad de fondo con tablas españolas fijas (C9) no es una de estas características: es una divergencia aparte hasta la 1.5.

## Estado del paciente y combinación

- **Elementos activos:** los métodos de combinación (`Experiment`) se aplican al estado del paciente entre dos eventos consecutivos.
- **Desarrollos:** no se simulan (sin riesgo, sin pagos, sin estado); sus costes, utilidades y efectos se ignoran con aviso.
- **Reglas de combinación:** se ignoran todas, con aviso. Las manifestaciones solo se excluyen entre sí con `supersedesClinicalProgression`.
- **`supersedesClinicalProgression`:** al aparecer E, sale del estado lo que E supera, y mientras E está en el estado lo superado no puede aparecer (`Patient.mustBeExcluded`).
- **Manifestación sin riesgo:** solo ocurre a través de `hasInitialProportion`; si no tiene ni riesgo ni proporción inicial, no ocurre nunca (con aviso).
- **Manifestaciones agudas:** no entran en el estado del paciente. Se simulan todos los episodios que ocurran; sus pagos anuales se ignoran con aviso, y con varios pagos de una vez se usa el primero (con aviso).

## Riesgos y rutas

- **Riesgo de una ruta (fase 8.2, `OSDiHazardCalculator`):** primero se aplican sus modificadores, en orden, como la magnitud de un efecto: un RR o HR m multiplica la tasa (sobre una probabilidad, 1 − (1 − p)^m); un OR, sobre una probabilidad, p·m/(1 − p + p·m); un factor, x·m. Después, la tasa (por año): una tasa (`DI_Rate`) o una frecuencia, tal cual; una probabilidad p con periodo T (`DI_Probability` con `hasReferencePeriod`), −ln(1 − p)/T, y sin periodo, anual (aviso W3); un tiempo medio hasta el evento T (`DI_TimeToEvent`, exponencial), 1/T; una probabilidad de toda la vida p (`DI_LifetimeProbability`; también una `DI_Proportion` usada como riesgo, W8), un riesgo constante en su ventana, −ln(1 − p)/W, con W desde la edad (o la de inicio) cuando la ruta se aplica por primera vez hasta la de fin o la de muerte prevista, fijada para el paciente en ese momento (antes, un momento uniforme en la ventana). La tasa solo se aplica entre las edades de inicio y fin del destino (A16); el planificador programa desde la edad de inicio sin necesidad de un evento. Otros tipos: `Unsupported`. Casos H8–H13.
- **Forma canónica (fase 8.1):** el DES normaliza el modelo y crea una ruta por cada ruta canónica con riesgo hacia cada elemento (`DiseaseProgressionRiskFactory`), con su riesgo (`hasTransitionRisk`) y sus modificadores. Su condición (`CanonicalPathwayCondition`) exige a la vez: las progresiones requeridas (`requires`, origen) en el estado; las de `requiresHistoryOf` en la historia; la ausencia de las de `requiresAbsenceOf`; que nunca se hayan tenido las de `requiresNoHistoryOf`; todas las intervenciones requeridas (Y, C1); y que no se aplique ninguna ruta que la anula (`overridesPathway`, C3: el parámetro de riesgo de un elemento solo se aplica si no se aplica ninguna de sus rutas). Requerir un desarrollo: `Unsupported` (el DES no simula los desarrollos). Las rutas disparadas: ver la fase 8.5.
- **Rutas disparadas y muerte como transición (fase 8.5):** una ruta disparada (`isTriggeredBy`, o un `requires` de una aguda, A5) se evalúa en el instante de cada episodio (o aparición) del elemento que la dispara: si se cumplen sus otras condiciones, ocurre en ese instante con su probabilidad por evento, decidida con un número común por ruta y episodio (`TriggeredCondition`, C5; H22, H23). Una transición de muerte con riesgo compite con la muerte (H24); una disparada (un `InstantDeathEffect`, A6) mata en el instante del evento con su probabilidad (H25). Ambas son salidas del núcleo sin origen que causan la muerte. Una ruta disparada con modificadores o disparada por la enfermedad: `Unsupported`.
- **Duración 0, alternativas y proporción inicial (fase 8.4):** una ruta de duración 0 (un elemento sin riesgo, A7) tiene un riesgo infinito: ocurre en cuanto se aplica, o al llegar a la edad de inicio, una vez (H18). El miembro de una regla de alternativas aparece en cuanto el paciente está en su contexto (el padre común, o la enfermedad) si es el elegido para él según las proporciones (`hasProportionWithinGroup`; el miembro sin proporción o la progresión nula se queda con el resto), con un número común por paciente y regla, de modo que la elección es la misma en los dos brazos; un miembro aparece una sola vez por paciente (`AlternativeMemberCondition`, H19, H21). La proporción inicial se lee también desde el elemento (A20, H20). Antes de la fase 8.4, las etapas no tenían rutas en el DES y nunca ocurrían (p. ej., `T1DM_Stage_CHD`, y con ella ningún evento coronario de T1DM).
- **Origen, terminación y salidas (fase 8.3):** una ruta con origen requiere el origen y lo termina; `endsClinicalProgression` termina otros elementos (incluye los de `supersedes`, A9, y las subprogresiones de un padre que termina, A8). El planificador recuerda qué ruta causó cada evento y, al ocurrir, saca del estado lo que esa ruta termina. Las exclusiones de `supersedes` ya no se usan en los modelos de OSDi: un par simétrico no bloquea (C7, H17). Una ruta con duración (`hasDuration`) ocurre tras ese tiempo en su origen (`DurationTimeToEventCalculator`, determinista; se vuelve a contar si el paciente entra de nuevo en el origen); una `ExitTransition` (la duración de un elemento, A14, o de un paso de una secuencia, A13) es un evento del núcleo sin destino (`DiseaseProgressionExit`) que termina su origen. Casos H14–H17.
- **Planificación por riesgo acumulado (fase 8.1, `Disease.usesCumulativeHazard`):** cada intento de cada ruta tiene un umbral E = −ln(u), con u de los números comunes por (paciente, ruta, intento); mientras la ruta se aplica, su riesgo se acumula, y su evento se programa en t + (E − H)/λ. Tras cada evento se recalcula todo: un riesgo que baja retrasa el evento, uno que sube lo adelanta, y una ruta que deja de aplicarse cancela el suyo. Las rutas hacia un mismo elemento compiten y sus riesgos se suman (C2). Al ocurrir un elemento, sus rutas empiezan un intento nuevo (los episodios de una aguda son un proceso de Poisson). `Patient.recomputeProgression()` recalcula tras cualquier cambio de riesgo (p. ej., una estrategia). Antes, un evento programado solo se cambiaba si el nuevo era anterior y todas las rutas de un elemento compartían el número aleatorio (se quedaba con el riesgo mayor); los modelos escritos en Java siguen así. Pruebas: `TestCumulativeHazard` y H1–H7 (`OSDi_test_des_hazards.ttl`).
- **Efectos:** solo se aplican los efectos cuya causa es una intervención.
- **`InstantDeathEffect`:** se lee desde la fase 8.5 como una transición de muerte disparada por la aparición de su elemento (A6).

## Población, mortalidad y horizonte

- **Mortalidad de fondo:** no se lee `hasLifeExpectancy`; se usan tablas de mortalidad españolas fijas en el código (`OSDiPopulation.initializeDeathCharacterization` → `EmpiricalSpainDeathSubmodel`). Es una divergencia con el árbol, que usa la esperanza de vida, hasta que la 1.5 añada tablas de mortalidad a `Population`.
- **Edad y sexo:** sin edad, edad constante de 18 años; sin sexo, Bernoulli(0,5) (D02; ver [comun.md](comun.md)). El parámetro `hasSex`, si es determinista, de segundo orden o calculado, es la proporción de mujeres p, y cada paciente se sortea con un Bernoulli(p); el segundo orden se muestrea una vez por simulación (valor esperado en el caso base). Si es de primer orden, debe ser una distribución discreta (Bernoulli). La edad todavía no distingue los dos niveles.
- **Horizonte temporal:** se redondea a años enteros, con aviso.

## Objetivo de las intervenciones (D1, `DESInterventionTarget`)

- La población describe a los pacientes en el tiempo 0, cuando se aplica la intervención. Objetivo en la enfermedad: sin cambios.
- T crónica: todos empiezan con T (proporción inicial 1, supuesta con aviso si la población no la declara); su aparición no se simula y su riesgo se ignora; sus pagos de una vez, en el tiempo 0, y los anuales desde el tiempo 0; sus progresiones se planifican desde el tiempo 0 (D04).
- T aguda: todos tienen un episodio en el tiempo 0 (`TargetEpisodePathways`) y los siguientes salen de su frecuencia (tasa exponencial, D07) o, si no tiene, de su riesgo (D06; con las dos, el riesgo se ignora con aviso); los efectos sobre el riesgo actúan desde el principio; los pagos de una vez de la intervención se aplican en cada episodio, incluido el del tiempo 0 (`OSDiIntervention.appliesOneTimePayoffsOn`), y los anuales se ignoran con aviso.
- Las demás progresiones del tiempo 0 son solo las declaradas con `hasInitialProportion` (aviso si a T solo se llega desde progresiones sin proporción declarada).
- `Malformed`: proporción inicial explícita de T distinta de 1 (D05), prevalencia menor que 1, una incidencia o una progresión inicial que excluye a T. `Unsupported`: desarrollo (D08), etapa, manifestación propia de un desarrollo o T con edad de inicio o fin.

## Estrategias, detección y pagos de las intervenciones

- **Estrategias (D2, `DESStrategyPayoffs`):** sustitución por tipo, como en el árbol. Los pagos de las estrategias de tratamiento y seguimiento del brazo (todas) se suman a los de su condición con el calendario de la condición: enfermedad, anuales desde el tiempo 0 y de una vez en el tiempo 0 (D09); crónica, anuales mientras está y de una vez en su aparición (D11); aguda, de una vez en cada episodio y anuales ignorados con aviso (D10). Las sustituciones sobre un desarrollo se ignoran con aviso.
- **No se simulan resultados:** estrategias con resultados (D14), efectos adversos o pautas (D15) se rechazan (`Unsupported`).
- **Detección:** la sensibilidad y la especificidad de una intervención de detección salen de la estrategia de detección de su brazo (1 si faltan; D12); más de una del mismo tipo en un brazo se rechaza (D13, `Unsupported`); sus costes no se aplican y todavía no se programan pruebas. Una estrategia de detección con resultados explícitos se rechaza.
- **Pagos de una vez de una intervención** (coste y utilidad, que es una pérdida de AVAC): una intervención que no es de detección los aplica una vez, al inicio de la simulación (D03), salvo con objetivo agudo, en que los aplica en cada episodio. Las de detección los aplicarían con cada prueba, pero todavía no se programan pruebas, así que no los aplican nunca.

## Diferencias con la semántica decidida

Se corrigen en la fase 8 del plan (cambian resultados de T1DM que ningún test fija):

- C1 y C3: corregidos en la fase 8.1 (H5, H7).
- C5: corregido en la fase 8.5 (H22).
- C7: corregido en la fase 8.3 (H17).
- C8: un riesgo sin referencia temporal se toma como probabilidad anual; debe declararse como aproximación (W3).
