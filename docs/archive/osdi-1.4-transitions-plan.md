# Plan: progresión de la enfermedad basada en transiciones (OSDi 1.4, opción C)

> **Archived on 2026-12-10.** This finished plan is kept in Spanish as a record. Its decisions are in the [ADRs](../adr/README.md), the conventions of each generator in [docs/generators/](../generators/common.md), and what is still pending in [pending.md](../pending.md). Some paths cited below no longer exist (e.g., `docs/generadores/`, now `docs/generators/`, and `docs/known-limitations.md`, merged into it).

Instrucciones para Claude Code. Léelas enteras antes de empezar. Este plan complementa `CLAUDE.md`, y sus reglas siguen vigentes, en especial el **principio rector** (OSDi es un modelo conceptual) y las reglas de trabajo: aprobación antes de tocar la semántica, un cambio por commit, suite completa tras cada cambio, valores esperados calculados a mano y nada de push.

## Principios de este plan

1. **Tres niveles que no se mezclan:**

   | Nivel | Dónde vive | Qué contiene |
   |---|---|---|
   | Conceptual | `OSDi.ttl` (`rdfs:comment`) | Qué significa el conocimiento. No menciona árboles, DES ni Markov. |
   | Canónico | `OSDi.ttl` (la `Pathway` y su vocabulario) y la normalización de JaDES (`ProgressionNormalizer`) | Una única forma de expresar la progresión, en términos de OSDi; las formas abreviadas se normalizan a ella en memoria |
   | Generación | Generadores de JaDES, `docs/generadores/<tipo>.md` y Javadoc | Cómo se traduce el conocimiento a cada tipo de modelo, qué supuestos se introducen y qué no se puede representar |

2. **Cada decisión se toma en dos pasos.** Primero, qué es lo conceptualmente correcto o más preciso. Después, cómo lo traduce o lo aproxima cada generador. Nunca se deforma el concepto para que quepa en un generador.

3. **No todo conocimiento tiene que poder generarse como árbol, ni como Markov ni como DES.**
   - Si un generador no puede representar algo, lo rechaza de forma explícita y razonada, o declara la aproximación que aplica. Nunca lo ignora en silencio.
   - El conocimiento no es erróneo por no caber en un tipo de modelo.

4. **Dos tipos de diagnóstico:**
   - **Incoherencia del conocimiento:** contradicciones en la propia base de conocimiento. Las detecta el validador conceptual y se rechazan siempre, sea cual sea el modelo.
   - **Inadecuación de un tipo de modelo:** el conocimiento es coherente, pero ese modelo no lo representa bien. La informa el analizador de adecuación.

5. **El analizador de adecuación es el germen de la herramienta que recomiende el tipo de modelo.** Cada generador (árbol, DES y Markov, aunque Markov aún no exista) declara un perfil de capacidades. El analizador compara las características del conocimiento con esos perfiles.

6. **Los parámetros se representan como vienen de la evidencia:** probabilidad con su periodo, tasa, tiempo hasta el evento, razón de riesgos. Convertirlos es tarea del generador, que documenta sus supuestos.

## Versión

- **Durante el desarrollo**, se sigue la «Copia de referencia» de `CLAUDE.md`: la primera fase que edita `OSDi.ttl` convierte la copia de `jades-hta` en un borrador y cambia a la vez las importaciones de las ontologías de prueba y de los ejemplos (13), sus catálogos (2) y las menciones de la versión. `TestOSDiPublishedCopy` omite la comparación de la huella de un borrador. El repositorio de OSDi no se toca hasta la publicación.
- **1.3.1 (decidido):** las fases 1 y 2 (correcciones y separación de lo conceptual y la generación) se publican como 1.3.1. La fase 1 empieza el borrador `1.3.1-dev` (`owl:versionIRI <…/OSDi/1.3.1>`, `owl:priorVersion <…/OSDi/1.3>`). Al terminar la fase 2 se publica en el repositorio de OSDi y se registra su huella en `PUBLISHED_SHA256`.
- **1.4:** las fases de vocabulario y semántica nuevos añaden términos sin romper los modelos existentes; es un cambio **menor**. La fase 3 empieza el borrador `1.4-dev` (`owl:versionIRI <…/OSDi/1.4>`, `owl:priorVersion <…/OSDi/1.3.1>`). En la fase 11 se publica, y la copia de `jades-hta` vuelve a ser idéntica a la versión publicada.
- **1.5 (fuera de este plan):** unidades de OWL-Time en los parámetros temporales y tablas de mortalidad por edad en `Population` (ver C8 y C9). También, de la fase 5: una sola noción de grupo con modo explícito (`Group` solo para clasificar; subclases para alternativas, por proporción o por condición, concurrencia y secuencia) para estrategias, pautas y progresiones, que sustituya a `ProgressionCombinationRule` y `GuidelineCombinationMode` y saque las reglas de `DiseaseProgressionElement`; la prevalencia de la enfermedad enlazada con la enfermedad; y, quizá, el tiempo desde la aparición de lo presente en el tiempo 0. De la fase 8, sobre los atributos (P1, P2 y P4): un único significado del valor inicial de un atributo en la población (una proporción, forma abreviada de un Bernoulli), corrigiendo los comentarios de `hasAge` y `hasSex`; dinámicas de los atributos, que cambian sus valores con el tiempo y se recalculan periódicamente (hoy solo es posible con un parámetro calculado que dependa de la edad); y sacar `Attribute_HbA1c` y `Attribute_DurationOfDiabetes` del núcleo de OSDi a los modelos que los usan.

## Decisiones conceptuales (C1–C12, decididas el 2026-11-29)

El detalle, los ejemplos clínicos y las consecuencias están en el apartado «Decisiones tomadas» de [osdi-1.4-phase0-inventory.md](osdi-1.4-phase0-inventory.md). Estas decisiones definen el significado del conocimiento y no dependen del tipo de modelo.

| Id | Pregunta | Decisión |
|---|---|---|
| C1 | Varios `requires` en una ruta | Y, también con intervenciones. Un O se modela con varias rutas. |
| C2 | Varias rutas aplicables al mismo destino | Riesgos independientes que compiten: las intensidades se suman y gana el primer evento. |
| C3 | Parámetro de riesgo y además rutas | El parámetro es el riesgo cuando el paciente no cumple las condiciones de ninguna ruta. Si cumple las de una, se aplica el riesgo de la ruta en lugar del parámetro. |
| C4 | Ni ruta aplicable ni parámetro | Se mantiene la semántica 1.3 de los elementos sin riesgo (siempre presentes en su contexto, o miembro por defecto de un grupo de alternativas). Un elemento con rutas y sin parámetro es inalcanzable fuera de las condiciones de sus rutas. W4 solo si es inalcanzable en todos los contextos. |
| C5 | Significado de `requires` | Siempre «presente ahora». Aguda: durante el episodio (complicación del episodio, riesgo por episodio). La historia se expresa con `requiresHistoryOf` (nuevo). |
| C6 | Regla secuencial y `hasDuration` | El riesgo del paso i+1 es el de pasar desde el paso i. Con `hasDuration` en el paso i: si el paso i+1 no tiene riesgo, se pasa a él al agotarse; si lo tiene, compiten y, si se agota antes la duración, el paciente sale de la secuencia. Sin duración, solo cuenta el riesgo. El primer paso entra desde su contexto; la duración del último hace salir de la secuencia. |
| C7 | `hasOrigin` | Exige estar en el origen y lo termina al dispararse. `supersedes` se completa: `E supersedes F` termina F al llegar a E por cualquier vía y bloquea F mientras E esté presente, salvo que F también supere a E (par simétrico = el último sustituye al anterior). |
| C8 | Referencia temporal del riesgo | Cada riesgo declara qué mide: probabilidad en un periodo (`hasReferencePeriod`, parámetro, en años), probabilidad de por vida (`DI_LifetimeProbability`), tasa (`DI_Rate`), tiempo hasta el evento, o probabilidad por evento (`DI_Probability` sin periodo cuyo contexto es un evento). `DI_Incidence` con periodo = incidencia acumulada; `DI_Proportion` = de por vida; `DI_Prevalence` no es un riesgo. Sin referencia: W3, y cada generador declara su supuesto. Sin OWL-Time hasta la 1.5. |
| C9 | Muerte | `DeathTransition` ⊑ `Pathway`, colgada de la enfermedad con `hasDeathTransition`, con origen y condiciones opcionales. Compite con la mortalidad de fondo (hoy solo `hasLifeExpectancy`: cada generador declara su supuesto, tasa constante 1 / LE). `InstantDeathEffect` es su forma abreviada; IMR y LER se mantienen. W6 avisa de la posible doble contabilidad. |
| C10 | Alternativas y `supersedes` | Las alternativas son heterogeneidad fijada al entrar en el contexto; `supersedes`, un cambio en el tiempo. Las dos en el mismo par: error (V2). |
| C11 | Transiciones hacia atrás y ciclos | Válidos (también rutas hacia atrás entre pasos de una secuencia y volver a una estrategia ya aplicada). Un generador que no los represente los rechaza. Los ciclos de `hasSubProgression` siguen siendo error. |
| C12 | Notas de generación | Solo en `docs/generadores/<tipo>.md` y en el Javadoc. No se crea `osdi:modelGenerationNote`. |

Otras decisiones de la fase 0: `hasRiskModifier` (modificador relativo del riesgo, p. ej., dependiente de HbA1c; no es un `Effect`), supuestos comunes de JaDES en `docs/generadores/comun.md`, y las clases de tipo de modelo se mantienen como petición del usuario.

## Fase 0: inventario (sin editar nada) — hecha

Informe: [osdi-1.4-phase0-inventory.md](osdi-1.4-phase0-inventory.md).

1. Declara que estás investigando y que no vas a editar ficheros.
2. Busca dónde se lee cada propiedad y clase de progresión en el árbol y en el DES de `jades-hta`, y qué tests la cubren: `hasRiskCharacterization`, `Pathway`, `requires`, `hasParameter` dentro de una ruta, `supersedesClinicalProgression`, `hasSubProgression`/`isSubProgressionOf`, `hasNext`/`hasPrevious`/`hasFirst`, `affectsProgressionElement`, `hasProgressionElement`, `hasNullProgression`, `hasInitialProportion`, `hasOnsetAge`, `hasEndAge`, `hasDuration` y `hasFrequency`.
3. **Haz una lista de todo el texto que hable de generación** en `OSDi.ttl` (comentarios que mencionen "decision tree", "simulation", "DES" y similares) y en la sección de semántica de `CLAUDE.md`. Clasifica cada fragmento como:
   - conceptual (se queda);
   - convención de un generador (se mueve);
   - mixto (se divide).
4. Haz una lista de los ficheros TTL de prueba y de ejemplo que usan cada mecanismo, y de los que el validador conceptual marcará. Por ejemplo, `TEST_SevereDevelopment` tiene alternativas y `supersedes` en el mismo par (C10).
5. Comprueba cómo resuelve `OSDiWrapper` el IRI de versión y las importaciones de los TTL de prueba y de los ejemplos, que hoy importan `.../OSDi/1.3`, y qué hay que cambiar para el borrador `1.4-dev` (incluido `TestOSDiPublishedCopy`).
6. Entrega un informe en `docs/` con el inventario, la clasificación del punto 3 y la tabla C1–C12. **Para y espera la aprobación.**

## Fase 1: correcciones conceptuales (1.3.1) — hecha

Commits `47d6ad2` (borrador `1.3.1-dev`), `77e67a8` (punto 1), `b6189f9` (JaDES lee también `isSubProgressionOf`; caso S25), `b7d5e4e` (punto 2), `c178b56` (punto 3, también `hasEndAge`) y `febaf26` (punto 4). Suite completa: 378 tests, 0 fallos; HermiT, coherente.

Haz un commit por punto. Muestra el diff de `OSDi.ttl` y espera la aprobación antes de aplicarlo. El primer commit convierte la copia en el borrador `1.3.1-dev` (ver «Versión»).

1. Declara `isSubProgressionOf owl:inverseOf hasSubProgression`.
2. Elimina de `Disease` la restricción `hasRiskCharacterization only (Parameter or Pathway)`. No es incoherente por sí misma (un `only` se cumple sin valores), pero sugiere un uso que sí lo es: el dominio de `hasRiskCharacterization` es `AdverseEvent ⊔ ClinicalProgressionElement`, disjuntos de `Disease`. En el comentario, indica que la aparición de la enfermedad se describe con `EpidemiologicalParameter`.
3. Aclara el comentario de `hasOnsetAge` con su significado conceptual: es una edad y marca el inicio de la ventana en la que el elemento puede aparecer y tiene efecto.
4. Documenta que `affectsProgressionElement` es la única forma de declarar los miembros de una regla, y marca como desaconsejado el uso de `hasProgressionElement` con una regla como sujeto. No cambies dominios.
5. Tras cada punto, comprueba con un razonador que `OSDi.ttl` y los TTL de prueba siguen siendo consistentes. Ejecuta la suite completa.

## Fase 2: separar lo conceptual de la generación (1.3.1) — hecha

Commits de JaDES `45084ad` (comentarios de `OSDi.ttl`), `1f446fb` (`docs/generadores/`), `1b79df3` (`Claude.MD`) y `8dc3428` (versión 1.3.1 y su huella). Repositorio de OSDi: rama `release-1.3.1`, commit `d7633e2` («Release OSDi 1.3.1»), sin push. Fork de w3id: rama `ontologies-ULL-OSDi-patch-versions`, commit `93c9f793` (versiones `X.Y.Z`), sin push; hasta que se acepte el PR, las IRIs `…/OSDi/1.3.1` no resuelven. El ejemplo de Coco se publica con la 1.4 (depende de C5).

1. Crea `docs/generadores/arbol.md`, `docs/generadores/des.md`, `docs/generadores/markov.md` y `docs/generadores/comun.md`. El de Markov, por ahora, solo contiene el perfil de capacidades previsto. `comun.md` recoge los supuestos de JaDES que no son de un solo generador (D10, P60, P63).
2. Mueve a esos ficheros las convenciones de generación de los 20 comentarios mixtos del apartado 3.1 del inventario. Además:
   - corrige el comentario de `AcuteManifestation`, que contradice el comportamiento de la fase 11 (frecuencia);
   - reescribe `StrategyOutcome`: volver a una estrategia ya aplicada es conocimiento válido (C11), y el árbol lo rechaza como limitación propia;
   - aclara en `DecisionTreeModel`, `DiscreteEventSimulationModel` y `MarkovModel` que expresan el tipo de modelo que pide el usuario;
   - añade en la cabecera una frase general (C12): la generación de modelos concretos es responsabilidad de cada herramienta.
3. En `OSDi.ttl` deja solo la definición conceptual, en inglés y en español. No se crea `osdi:modelGenerationNote` (C12).
4. Haz lo mismo con la sección de semántica de `CLAUDE.md` según la clasificación del apartado 3.2 del inventario.
5. Esta fase no cambia ningún comportamiento: la suite completa debe pasar igual.
6. Publicación de la 1.3.1: quita la marca de borrador, prepara la publicación en el repositorio de OSDi (ontología, ejemplos y nota de cambios) y, tras publicarla, registra su huella en `PUBLISHED_SHA256`. Los pasos que se hacen en el repositorio de OSDi, en `generate_doc.yml` y en w3id, los hace el usuario.

## Fase 3: vocabulario conceptual nuevo (1.4) — hecha

Commits `5618835` (borrador `1.4-dev`, `priorVersion` 1.3.1) y `3f803bf` (vocabulario, comentarios y enums de JaDES). Decidido al aplicarla: `hasOrigin` y `hasTransitionRisk` son funcionales (varios orígenes o riesgos independientes = varias rutas; un riesgo que sale de varios parámetros = un parámetro calculado o un riesgo base con `hasRiskModifier`); `hasReferencePeriod` no es subpropiedad de `hasParameter`; `DI_LifetimeProbability` y `DI_Rate` no tienen todavía referencia a STATO. Los generadores todavía no leen el vocabulario nuevo: hasta las fases 5, 7 y 8, un modelo que lo use no se rechaza (ver la fase 4).

Muestra el diff completo y espera la aprobación. Ningún comentario de este vocabulario puede mencionar un tipo de modelo. El primer commit convierte la copia en el borrador `1.4-dev`. Añade cada término nuevo a los enums de JaDES (`OSDiClass`, `OSDiObjectProperty`, `OSDiDataProperty`) en la misma fase: `TestOSDiCompliance` lo exige.

```turtle
:hasOrigin a owl:ObjectProperty ;                                   # C7
    rdfs:domain :Pathway ; rdfs:range :ClinicalProgressionElement .
:hasTransitionRisk a owl:ObjectProperty , owl:FunctionalProperty ;
    rdfs:subPropertyOf :hasParameter ;
    rdfs:domain :Pathway ; rdfs:range :Parameter .
:requiresHistoryOf a owl:ObjectProperty ;                           # C5
    rdfs:domain :Pathway ; rdfs:range :ClinicalProgressionElement .
:hasRiskModifier a owl:ObjectProperty ;                             # modificador relativo del riesgo
    rdfs:subPropertyOf :hasParameter ;
    rdfs:domain [ owl:unionOf ( :ClinicalProgressionElement :Pathway ) ] ;
    rdfs:range :Parameter .
:DeathTransition a owl:Class ; rdfs:subClassOf :Pathway .           # C9
:hasDeathTransition a owl:ObjectProperty ;                          # C9
    rdfs:domain :Disease ; rdfs:range :DeathTransition .
:hasReferencePeriod a owl:ObjectProperty ;                          # C8e: un parámetro, en años
    rdfs:domain :Parameter ; rdfs:range :Parameter .
:DI_LifetimeProbability , :DI_Rate a owl:NamedIndividual , :DataItemType .   # C8a
```

- Amplía `hasFrequency` para que admita `Pathway`: frecuencia de un evento agudo según el estado de origen.
- Mantén la compatibilidad: una ruta sin `hasTransitionRisk` y con un único `hasParameter` usa ese parámetro como riesgo.
- Reescribe los comentarios según lo decidido:
  - `Pathway`: la forma canónica y C1–C7, y en cada mecanismo abreviado una frase con su expansión conceptual (ver fase 5);
  - `requires` (C5), `supersedesClinicalProgression` (C7, con el bloqueo y los pares simétricos), `hasDuration` (C6), las reglas de alternativas (C10) y secuenciales (C6, C11);
  - los tipos de riesgo de C8a y C8b (`DI_Probability`, `DI_Incidence`, `DI_Proportion`, `DI_Prevalence`, `hasRiskCharacterization`, `hasOutcomeRisk`, `AdverseEvent`);
  - `InstantDeathEffect`, `IncreasedMortalityRateEffect` y `LifeExpectancyReductionEffect` frente a `DeathTransition` (C9).

## Fase 4: validador conceptual (independiente del tipo de modelo) — hecha

Commits `8598608` (`ConceptualValidator`, `ConceptualRule`, `Diagnostic` y `ValidationReport` en `es.ull.simulation.hta.osdi.validation`; `OSDi_test_progression_malformed.ttl`; `TestConceptualValidator`) y `1f89d3d` (`TransitionVocabularyGuard`: el árbol y el DES rechazan el vocabulario de la 1.4 hasta las fases 7 y 8; casos N37 y D16). Decidido al implementarla:

- El validador recibe la ontología y la IRI de un modelo, que solo delimita el conocimiento que va junto (`includesModelItem`); ignora su clase, así que el informe no depende del tipo de modelo. Lee las tripletas asertadas, no los wrappers de los generadores.
- Devuelve un `ValidationReport` (diagnósticos con regla, mensaje e IRIs; `errors()`, `warnings()`, `throwIfErrors()`); no lanza excepciones ni escribe en el log por sí mismo.
- **V5 se elimina:** desde la 1.3.1, `isSubProgressionOf` es la inversa de `hasSubProgression`, así que la única contradicción posible es un ciclo (V3).
- V4 incluye la falta de `hasFirst`. V7 incluye una ruta sin riesgo, más de un riesgo base, y un modificador no relativo o sin riesgo base.
- W4 se calcula por punto fijo: un elemento es alcanzable si no tiene riesgo ni rutas, si tiene parámetro de riesgo o proporción inicial, si alguna de sus rutas tiene todas sus condiciones alcanzables (o intervenciones del modelo), o si es un paso de una secuencia cuyo paso anterior es alcanzable; una subprogresión necesita, además, un padre alcanzable.
- **Todavía no lo llaman los generadores:** se conecta en la fase 10, tras migrar `OSDi_test.ttl` (V2) y `T1DM.ttl` (V7).
- Cuestión abierta para la fase 6: hoy el tipo de modelo va ligado al individuo `Model`; quizá convenga elegirlo al generar.

Solo detecta incoherencias del conocimiento. **No conoce ningún generador.** Para cada regla, crea un caso en `OSDi_test_progression_malformed.ttl` y un test.

Errores:

- V1: el mismo par de elementos está en una regla de alternativas y en una de coexistencia.
- V2: el mismo par está en una regla de alternativas y tiene `supersedes` (C10).
- V3: hay un ciclo de `hasSubProgression`. Los ciclos de transiciones **no** son error (C11).
- V4: dentro de una regla secuencial, `hasNext` se ramifica, `hasFirst` no es miembro, o un `supersedes` en un solo sentido va en sentido contrario a `hasNext` (un par simétrico es válido, C11).
- V5: un elemento declara a la vez una subprogresión y una pertenencia (`isSubProgressionOf`) que se contradicen.
- V6: se mezclan la forma canónica y formas abreviadas de orden para el mismo elemento.
- V7: un elemento o una ruta no tiene exactamente un riesgo base (en una ruta, más de un `hasParameter` sin `hasTransitionRisk`), o un `hasRiskModifier` no es de un tipo relativo (RR, HR, OR, factor).

Avisos:

- W1: el efecto de la intervención se cuenta dos veces: una ruta requiere I hacia E, y además I tiene un `Effect` sobre un riesgo de E.
- W2: la proporción inicial se declara de dos formas: `hasInitialProportion` y riesgo dentro de una regla de alternativas. (Sustituida por V13 en la fase 5.)
- W3: un riesgo no tiene referencia temporal (C8c). No se aplica a una probabilidad cuyo contexto es un evento (C8a). Un `DI_Prevalence` usado como riesgo también avisa (C8b).
- W4: un elemento es inalcanzable en todos los contextos (C4). Que dependa de otro no genera aviso.
- W5: una ruta sin condiciones (sin `requires`, `requiresHistoryOf` ni origen) se aplica siempre y deja sin efecto el parámetro de riesgo del elemento (C3).
- W6: un elemento con `LifeExpectancyReductionEffect` o `IncreasedMortalityRateEffect` tiene además una `DeathTransition` desde él: posible doble contabilidad (C9).
- W7: `hasProgressionElement` con una regla de combinación como sujeto, uso desaconsejado desde la 1.3.1 (fase 1, punto 4); los miembros se declaran con `affectsProgressionElement`.

## Fase 5: forma canónica en la propia ontología y normalización (independiente del tipo de modelo) — hecha

Commits: vocabulario `9c67fc3`, `cbe7cfa`, `fecd3d3`, `f92a792` y `f8382b3`; rechazo en los generadores `3c3e6c9`; validador `515cfb9`–`1d601a0`, `f18ec1b` y `61d152e`; normalizador `9f8da05`. Suite completa: 478 tests, 0 fallos. Lo decidido al aplicarla está en el apartado 5.5.

**Replanteada el 2026-11-30.** La primera versión creaba en JaDES un modelo intermedio (`ProgressionGraph`) con vocabulario propio (estados, disparadores, aplicabilidad). Se descarta: la ontología ya es el modelo conceptual, y un segundo modelo con conceptos propios duplicaría su semántica. La forma canónica es la `Pathway` de OSDi.

**Principio.** Casi todas las formas abreviadas existen para que un usuario cree individuos con comodidad (hacer fácil el caso común). Un programa no las necesita. Además, hoy parte de la semántica no tiene tripleta propia: depende de cómo se combinan los términos, y cada generador la ha reconstruido a su manera (de ahí las divergencias de `des.md`). Esta fase:

1. da a OSDi el vocabulario para expresar en tripletas todo lo que hoy es implícito;
2. normaliza cada modelo, en memoria, a la forma canónica;
3. hace que los generadores lean solo la forma canónica (fases 7 y 8).

### 5.1. Inventario de formas abreviadas y de semántica sin tripleta

| # | Forma del usuario | Qué significa (C1–C12) | Forma canónica | ¿Falta vocabulario? |
|---|---|---|---|---|
| A1 | Elemento con un parámetro de riesgo y sin rutas | Ruta sin origen hacia el elemento, en su contexto | `Pathway` con `hasTransitionRisk` = el parámetro | No |
| A2 | Ruta con un único `hasParameter` (compatibilidad 1.3) | Es su riesgo | `hasTransitionRisk` | No |
| A3 | `hasRiskModifier` en el elemento | Modifica el riesgo de cada transición hacia él | `hasRiskModifier` en cada ruta derivada | No |
| A4 | Parámetro de riesgo y además rutas (C3) | El parámetro solo se aplica si no se cumple ninguna ruta | Ruta derivada del parámetro, superada por las demás | **Sí:** `overridesPathway` |
| A5 | `requires` de una manifestación aguda (C5) | La ruta se evalúa en cada episodio; su riesgo es por episodio | Ruta disparada por la aguda | **Sí:** `isTriggeredBy` |
| A6 | `InstantDeathEffect` en E (C9) | Muerte en la aparición de E, probabilidad por evento | `DeathTransition` disparada por E, con la magnitud como riesgo | `isTriggeredBy` (A5) |
| A7 | Elemento sin riesgo ni rutas (C4) | Siempre presente en su contexto: aparece una vez, al entrar en el contexto o al llegar a su edad de inicio | Ruta con duración 0 (`Constant_Duration0`) que requiere no tener el antecedente del elemento; también para una aguda (un episodio) | **Sí:** `requiresNoHistoryOf` y `Constant_Duration0` (decidido en la fase 5) |
| A8 | `hasSubProgression` | Las transiciones hacia el hijo requieren al padre; el hijo termina con el padre | `requires` del padre en cada ruta hacia el hijo; toda ruta que termina al padre termina al hijo | `endsClinicalProgression` (A9). `hasSubProgression` se mantiene: es la relación de contexto, no una abreviatura |
| A9 | `E supersedes F` (C7) | Llegar a E termina F; si el par es de un solo sentido, F no puede aparecer mientras E esté | Cada ruta hacia E termina F; cada ruta hacia F exige la ausencia de E (solo si el par es de un solo sentido) | **Sí:** `endsClinicalProgression` y `requiresAbsenceOf` |
| A10 | `hasOrigin` (C7) | Exige estar en el origen y lo termina | Se mantiene como canónico (es la transición «desde»); equivale a `requires` + `endsClinicalProgression` del origen | No |
| A11 | Regla secuencial, pasos i → i+1 (C6) | Riesgo de i+1 desde i; el primer paso, desde el contexto. El individuo está como mucho en un paso a la vez; puede volver a entrar en la secuencia tras salir de ella | Rutas con `hasOrigin` i, hacia i+1, con el riesgo de i+1; el primero, sin origen y con `requiresAbsenceOf` de los demás pasos (decidido en la fase 6, `5fb824d`) | No |
| A12 | `hasDuration` del paso i y paso i+1 sin riesgo (C6) | Paso determinista al agotarse la duración | Ruta i → i+1 cuyo «riesgo» es la duración | **Sí:** `hasDuration` en `Pathway` |
| A13 | `hasDuration` del paso i y paso i+1 con riesgo, o del último paso (C6) | Si se agota la duración, sale de la secuencia | Ruta con origen i y sin destino, con la duración | **Sí:** `ExitTransition` y `hasDuration` en `Pathway` |
| A14 | `hasDuration` de un elemento fuera de una secuencia | El elemento termina al agotarse (hoy el árbol lo ignora) | `ExitTransition` con origen el elemento y la duración | Como A13. **A confirmar** |
| A15 | `hasFrequency` de una aguda sin riesgo | Episodios recurrentes con esa frecuencia | Ruta hacia la aguda con `hasFrequency` (ya admite `Pathway` desde la fase 3) | No |
| A16 | `hasOnsetAge` / `hasEndAge` del elemento | Ventana de edad de las transiciones hacia él | `hasOnsetAge` / `hasEndAge` en cada ruta | **Sí:** ampliar su dominio a `Pathway` |
| A17 | Riesgo de un miembro de una regla de alternativas | Su proporción dentro del grupo, fijada al entrar en el contexto (C10); el miembro sin proporción se lleva el resto | `hasProportionWithinGroup` del miembro (decidido) | **Sí:** dominio de `hasProportionWithinGroup` = `GroupableModelItem ⊔ ClinicalProgressionElement` |
| A18 | Inversas (`isSubProgressionOf`, `hasPrevious`, `isSupersededByClinicalProgression`) | La misma relación en el otro sentido | Se materializa el sentido directo | No |
| A19 | `hasProgressionElement` con una regla como sujeto (desaconsejado) | Miembro de la regla | `affectsProgressionElement` | No |
| A20 | `hasInitialProportion` en el elemento, en la población, o en la población con `isParameterOf` del elemento | Proporción del elemento E en la población Pop en el tiempo 0 (relación entre tres) | `Pop hasInitialProportion P` **y** `E hasInitialProportion P` (decidido, opción c): la normalización completa el lado que falte | No |
| A21 | Aguda con riesgo y frecuencia | Primer episodio según el riesgo y los siguientes según la frecuencia (decisión 3b) | Ruta con el riesgo que requiere no tener el antecedente, y ruta con la frecuencia que requiere el antecedente | `requiresNoHistoryOf` |

No son abreviaturas, y se quedan como están: las reglas de alternativas (heterogeneidad fijada al entrar en el contexto, C10) y su `hasNullProgression`, las reglas de coexistencia (procesos independientes), los efectos de las intervenciones, `IncreasedMortalityRateEffect`, `LifeExpectancyReductionEffect` y la mortalidad de fondo de la población.

### 5.1b. Grupos, alternativas y proporción inicial (decidido el 2026-11-30)

Solapamientos encontrados: tres formas de elegir entre elementos de un contexto (regla de alternativas con el «riesgo» como proporción, `Group` con `hasProportionWithinGroup`, y rutas con una `DI_Proportion` como riesgo en T1DM, que con C8 se leería como probabilidad de por vida); `Group` sin semántica propia (alternativas como estrategia siguiente, conjunción en `hasStrategy`/`hasReplacementStrategy`, clasificación en T1DM); la proporción como propiedad del miembro y no de la pertenencia; los tres modos de combinación duplicados en `ProgressionCombinationRule` y `GuidelineCombinationMode`; `CoexistentCombinationRule` expresa el comportamiento por defecto (C2); el contexto de una regla no se declara; `ProgressionCombinationRule ⊑ DiseaseProgressionElement`.

Alternativas (A17):

- Una regla de alternativas solo describe heterogeneidad fijada al entrar en el contexto (C10). Riesgos que compiten y se excluyen se expresan con rutas y `requiresAbsenceOf`, sin la regla.
- La elección entre elementos de progresión se expresa solo con `AlternativeCombinationRule`: proporción con `hasProportionWithinGroup` en el miembro (como mucho uno sin ella, que se lleva el resto, como en las estrategias), `hasNullProgression` en la regla, y contexto = padre común por `hasSubProgression` o la enfermedad. El miembro asignado aparece al entrar en el contexto o, si tiene `hasOnsetAge`, al llegar a esa edad; cambiar de miembro después es una ruta con origen.
- La proporción sigue siendo una propiedad del miembro (decidido): un elemento con proporción en más de una regla de alternativas es un error.
- `CoexistentCombinationRule` se mantiene, documentada como declaración explícita del comportamiento por defecto.

Proporción inicial (A20):

1. Forma canónica (c): el parámetro es `hasInitialProportion` de la población y del elemento. La normalización completa el elemento si `P isParameterOf` un único elemento, y la población si el modelo tiene una sola. Se corrige la definición de `ClinicalProgressionWithInitialProportion` y el comentario de `hasInitialProportion`.
2. Es una prevalencia puntual al inicio (`DI_Prevalence`; W10 avisa de otro tipo, y `DI_Proportion` se acepta por compatibilidad), condicional al contexto: entre los individuos de la población que están en el contexto del elemento en el tiempo 0 (la enfermedad, según su prevalencia en la población, o el padre de una subprogresión). Una prevalencia de periodo o de por vida no es una proporción inicial.
3. Varias proporciones iniciales son marginales, independientes dentro del contexto salvo que una regla diga otra cosa. En los miembros de una regla de alternativas, las proporciones iniciales son el reparto de los casos prevalentes, que puede ser distinto del de los incidentes (las proporciones dentro de la regla), p. ej., por una supervivencia distinta; deben formar una distribución (V13) y, sin ellas, los casos prevalentes se reparten según las proporciones dentro de la regla.
4. Quien presenta un elemento en el tiempo 0 se supone que lo presenta desde el tiempo 0: supuesto de cada generador, declarado en `docs/generadores/comun.md` (OSDi no puede expresar el tiempo desde la aparición).
5. La prevalencia de la enfermedad en la población (`hasEpidemiologicalParameter`, sin enlace a la enfermedad) no se toca en la 1.4.
6. La diana de las intervenciones (D1) es una decisión del modelo, no del conocimiento: queda fuera de la normalización.

### 5.2. Vocabulario propuesto (1.4; muestra el diff y espera la aprobación)

```turtle
:isTriggeredBy a owl:ObjectProperty , owl:FunctionalProperty ;      # A5–A7
    rdfs:domain :Pathway ;
    rdfs:range [ owl:unionOf ( :ClinicalProgressionElement :Disease ) ] .
    # The pathway is evaluated once per occurrence of an event: the onset of an element, each episode of an acute
    # manifestation, or the onset of the disease (entering its context). Its risk is a probability per event.
    # A triggered pathway without risk always happens.
:requiresAbsenceOf a owl:ObjectProperty ;                             # A9
    rdfs:domain :Pathway ; rdfs:range :ClinicalProgressionElement .
    # The pathway only applies while the individual does not present the element.
:endsClinicalProgression a owl:ObjectProperty ;                       # A8, A9
    rdfs:domain :Pathway ; rdfs:range :ClinicalProgressionElement .
    # When the pathway happens, the individual stops presenting these elements (besides its origin).
:overridesPathway a owl:ObjectProperty ;                              # A4
    rdfs:domain :Pathway ; rdfs:range :Pathway .
    # While the subject applies, the object does not (e.g., the specific pathways override the general risk of the element).
:ExitTransition a owl:Class ; rdfs:subClassOf :Pathway .              # A13, A14
    # A pathway that ends its origin without leading to another element (e.g., leaving a sequence, the end of a condition).
```

Ampliaciones de dominio: `hasDuration`, `hasOnsetAge` y `hasEndAge` admiten `Pathway`. En una ruta, `hasDuration` es el tiempo en el origen tras el cual ocurre la transición (A12, A13). El dominio de `hasProportionWithinGroup` pasa a `GroupableModelItem ⊔ ClinicalProgressionElement` (A17; no basta con los miembros de una regla, porque `GroupableModelItem` se define como miembro de algún `Group`).

Consecuencias en el validador (fase 4) — hechas, un commit por regla, cada una con su caso en `OSDi_test_progression_malformed.ttl` (`515cfb9`–`1d601a0`):

- W3, W4, W5 y W6 leen las condiciones nuevas: `isTriggeredBy` es una condición (también la aparición de la enfermedad) y hace que el riesgo sea por evento, así que W3 no avisa; `requiresAbsenceOf` cuenta para W5 pero no limita la alcanzabilidad (W4).
- V7: el riesgo de una ruta es exactamente uno de `hasTransitionRisk`, `hasFrequency` o `hasDuration`. Una ruta con `isTriggeredBy` puede no tener riesgo (ocurre siempre).
- V8: una ruta exige a la vez la presencia (`requires`, `hasOrigin` o `isTriggeredBy`) y la ausencia del mismo elemento.
- V9: `overridesPathway` forma un ciclo.
- V10: una ruta tiene varios eventos que la disparan (`isTriggeredBy` y las agudas que requiere, o dos agudas).
- V11: los miembros de una regla de alternativas no comparten contexto (los mismos padres, o ninguno).
- V12: las proporciones dentro de una regla de alternativas no forman una distribución (una proporción de un elemento que no es miembro de exactamente una regla; un miembro con dos proporciones, `hasProportionWithinGroup` y un parámetro de riesgo; varios miembros sin proporción; un miembro sin proporción con progresión nula). Detecta N01 y N02 de `OSDi_test_tree_malformed.ttl`, que el árbol ya rechazaba.
- V13 (sustituye a W2): si algún miembro de una regla de alternativas declara proporción inicial, deben formar una distribución (como mucho uno sin ella, y solo sin progresión nula).
- V14: una proporción inicial no relaciona un solo elemento con una sola población (parámetro de varios elementos o de ninguno; solo desde el elemento con varias poblaciones; dos del mismo elemento en la misma población).
- W4: un paso i+1 sin riesgo, con un paso i sin duración, es inalcanzable; un miembro con proporción dentro del grupo es alcanzable.
- W8: una `DI_Proportion` como riesgo de una ruta o de un elemento fuera de una regla de alternativas (probablemente un reparto mal expresado, como en T1DM).
- W9: E supera a F en un solo sentido y los dos tienen proporción inicial.
- W10: una proporción inicial que no es `DI_Prevalence` (`DI_Proportion` se acepta).

Los comentarios de `Pathway`, `requires`, `supersedesClinicalProgression`, `hasSubProgression`, `SequentialCombinationRule`, `InstantDeathEffect` y `hasDuration` pasan a describir cada forma abreviada con su forma canónica en estos términos, no con conceptos externos.

### 5.3. Normalización

1. `ProgressionNormalizer` (en `es.ull.simulation.hta.osdi.canonical`, para no crear una dependencia circular entre `osdi.ontology` y `osdi.validation`) recibe un `OSDiWrapper` y un modelo, y añade **en memoria** las tripletas canónicas de la tabla 5.1. No guarda nada en disco. Precedente: `OSDiWrapper.improveClinicalProgressionsConsistency`.
2. Se aplica sobre conocimiento validado: antes llama a `ConceptualValidator` y lanza si hay errores. Por eso, las migraciones de `OSDi_test.ttl` (V2) y de `T1DM.ttl` (V7, `hasRiskModifier`) pasan de la fase 10 al principio de la fase 7.
3. Las rutas derivadas tienen IRIs deterministas, derivadas de lo que las origina (p. ej., `<elemento>_Pathway`, `<regla>_<paso i>_<paso i+1>`). JaDES registra de qué individuo sale cada una, para que los mensajes citen lo que escribió el usuario.
4. La normalización es idempotente, y una ontología ya canónica no cambia.
5. En esta fase ningún generador la llama: hasta las fases 7 y 8 siguen leyendo las formas abreviadas.

### 5.4. Pruebas y criterio

1. Para cada fila de la tabla 5.1, un caso con la forma abreviada y su equivalente canónico escrito a mano (`OSDi_test_progression_canonical.ttl`). El test normaliza los dos y comprueba que dan las mismas rutas (mismo origen, destino, condiciones, riesgo, disparador y terminaciones).
2. Casos de los errores nuevos del validador en `OSDi_test_progression_malformed.ttl`.
3. HermiT: `OSDi.ttl` y los TTL de prueba siguen siendo consistentes.
4. **Criterio: la suite completa pasa sin cambiar ningún valor esperado.** Como ningún generador usa todavía la normalización, la comprobación real de equivalencia llega en las fases 7 y 8.

### 5.5. Decidido al aplicarla (2026-11-30)

- Se aprueban los cinco términos nuevos con sus nombres (`isTriggeredBy`, `requiresAbsenceOf`, `endsClinicalProgression`, `overridesPathway`, `ExitTransition`).
- A14: `hasDuration` de un elemento fuera de una secuencia significa que el elemento termina al agotarse (forma abreviada de una `ExitTransition`).
- `ExitTransition` exige un origen (`hasOrigin some ClinicalProgressionElement`).
- `ModelItemWithTemporalConstraints` deja de ser disjunta de `Pathway` (`cbe7cfa`): con la ampliación de dominios, una ruta con duración o edades era incoherente. HermiT lo detectó con los casos del validador.
- A7: «siempre presente» es «aparece una vez». Una ruta con duración 0 sola volvería a producirse cada vez que el elemento terminara (p. ej., el primer paso de una secuencia sin riesgo), y una disparada por la entrada en el contexto fallaba con la edad de inicio: se añade `requiresNoHistoryOf` (contraria de `requiresHistoryOf`) y `Constant_Duration0` (`f92a792`, `f8382b3`). V8 detecta también una ruta que exige el antecedente y la falta de antecedente del mismo elemento (`61d152e`).
- A21 (decisión 3b): una aguda con riesgo y frecuencia tiene el primer episodio según el riesgo (sin antecedente) y los siguientes según la frecuencia (con antecedente).
- A16: la edad de un elemento se copia a las rutas hacia él; si una de ellas declara la misma edad, error V15 (`f18ec1b`).
- El normalizador solo añade (las formas abreviadas se conservan) y registra la procedencia de cada adición (`Normalization`). Como el modelo normalizado contiene a la vez las formas abreviadas y sus copias canónicas, el validador lo vería como doble declaración (V6, V15): el normalizador recuerda los modelos ya normalizados en cada ontología y no vuelve a validarlos. **Los generadores deben validar antes de normalizar, no después** (fases 7, 8 y 10).
- Una subprogresión con varios padres aparece en el contexto de cualquiera de ellos, una vez (decidido en la fase 7, en lugar de la Y escrita al principio, que cambiaba S18): cada ruta hacia ella requiere un padre y se repite para cada uno de los demás, con precedencia sobre las anteriores (`overridesPathway`), de modo que su riesgo se aplica una sola vez aunque estén varios padres. Un `InstantDeathEffect` cuyo elemento no pertenece a una enfermedad identificable del modelo no se normaliza.
- La proporción inicial es una prevalencia puntual (`DI_Prevalence`, aviso W10). En las alternativas, las proporciones iniciales son el reparto de los casos prevalentes y pueden diferir de las proporciones dentro de la regla (casos incidentes): W2 se sustituye por V13 (`fecd3d3`, `d2cd0d8`).

## Fase 6: perfiles de capacidades y analizador de adecuación — hecha

Commits: decisiones `7bda193`; características `88606e5`; perfiles y analizador `7949352`; corrección del normalizador `c43716d`; entrada en las secuencias (A11) `5fb824d` y ajuste de F4 `49145fc`. Suite completa: 518 tests, 0 fallos. Paquete `es.ull.simulation.hta.osdi.adequacy`. Lo decidido está en el apartado 6.1.

1. Extrae de la forma canónica normalizada las características del conocimiento:

   | Id | Característica |
   |---|---|
   | F1 | Heterogeneidad inicial (alternativas, proporciones) |
   | F2 | Riesgos que compiten |
   | F3 | Transiciones encadenadas (con origen) |
   | F4 | Transiciones hacia atrás o ciclos |
   | F5 | Eventos agudos recurrentes (frecuencia) |
   | F6 | Dependencia de la historia (`requiresHistoryOf`, C5) |
   | F7 | Riesgos que dependen de la edad o del tiempo |
   | F8 | Dependencia del tiempo de permanencia |
   | F9 | Atributos individuales continuos (p. ej., HbA1c en un `hasRiskModifier`) |
   | F10 | Muerte como transición, con mortalidad absoluta (`DeathTransition`, C9) |

2. Cada generador declara su perfil. Para cada característica indica si la **soporta**, la **aproxima** (con el supuesto concreto) o **no la soporta**. Perfil inicial de referencia, que hay que confirmar con el usuario:

   | | Árbol | Markov (futuro) | DES |
   |---|---|---|---|
   | F1 | Soporta | Soporta | Soporta |
   | F2 | Aproxima (probabilidades para todo el horizonte; se pierde el orden temporal) | Soporta (por ciclo) | Soporta |
   | F3 | Aproxima (ramas anidadas, sin tiempos) | Soporta | Soporta |
   | F4 | No soporta | Soporta | Soporta |
   | F5 | Aproxima (número esperado de episodios × pagos) | Aproxima (probabilidad por ciclo) | Soporta |
   | F6 | Soporta (el camino es la historia) | Aproxima (estados túnel, con explosión de estados) | Soporta |
   | F7 | Aproxima (ventanas) | Soporta (tablas por ciclo) | Soporta |
   | F8 | No soporta | Aproxima (estados túnel) | Soporta |
   | F9 | No soporta (decidido en la fase 7.6: el valor medio sería un análisis endeble) | Aproxima (valores medios de la cohorte) | Soporta |
   | F10 | Aproxima (reducción de la esperanza de vida) | Soporta | Soporta |

3. El analizador produce, para un experimento, un informe por tipo de modelo: es adecuado, es adecuado con estas aproximaciones, o no es adecuado por tales características. Debe mostrarse junto a cada modelo generado.
4. Los generadores consultan su perfil. Cuando algo no está soportado, la excepción cita el informe, no una comprobación improvisada en el código.
5. Revisa si el tipo de modelo debe seguir ligado a la clase del individuo `Model` o elegirse al generar (cuestión abierta de la fase 4).

### 6.1 Decisiones

- **Detección en la forma canónica.** El analizador normaliza el modelo (tras validarlo) y solo lee rutas canónicas: rutas hacia elementos, transiciones de salida y transiciones de muerte. Cada característica presente lleva como evidencia las rutas o elementos que la causan.

  | Id | Presente si… |
  |---|---|
  | F1 | Una regla de alternativas con al menos dos miembros (o uno y la progresión nula), o una proporción inicial |
  | F2 | Dos rutas no disparadas compiten: tienen el mismo origen; o van al mismo destino sin que una tenga precedencia sobre la otra (`overridesPathway`) y sin condiciones incompatibles (presencia y ausencia, antecedente y falta de antecedente); o una impide a la otra (`requiresAbsenceOf` de su destino, o `endsClinicalProgression` de su origen o de algo que requiere). También una `DeathTransition` no disparada frente a cualquier otra ruta no disparada |
  | F3 | Una ruta con origen hacia un elemento |
  | F4 | Un elemento crónico que puede terminar (origen de una ruta, o elemento terminado por `endsClinicalProgression`) y vuelve a poder aparecer: una ruta hacia él sin `requiresNoHistoryOf` de él, que no exige la ausencia del destino de la ruta que lo termina ni algo que esa ruta también termina, y cuyo origen, si lo tiene, está presente o puede volver a estarlo (p. ej., remisión y recaída, un par simétrico de `supersedes`, o una secuencia de la que se sale y en la que se vuelve a entrar; no una secuencia que solo avanza, `49145fc`) |
  | F5 | Una ruta no disparada hacia una aguda sin `requiresNoHistoryOf` de ella: puede producir varios episodios |
  | F6 | `requiresHistoryOf` o `requiresNoHistoryOf` de un elemento distinto del destino de la ruta (las de A7 y A21 miran al propio destino) |
  | F7 | Una ruta con `hasOnsetAge` o `hasEndAge` |
  | F8 | Una ruta o `ExitTransition` con `hasDuration` distinta de `Constant_Duration0` |
  | F9 | El riesgo, la frecuencia, la duración o un modificador de una ruta depende de un atributo del individuo: es un `AttributeValueParameter` o llega a un `Attribute` por `dependsOn`; un `CalculatedParameter` sin `dependsOn` cuenta también, por prudencia |
  | F10 | Una `DeathTransition` |

  Las rutas disparadas (`isTriggeredBy`) no compiten: se evalúan en el instante del evento. Una ruta hacia un elemento crónico solo se aplica mientras el elemento no está presente, así que no compite con las rutas que salen de él.
- **Perfiles.** Se declaran en código (`GeneratorProfile`) y se reflejan en `docs/generadores/<tipo>.md`. Es el perfil objetivo, al que llegan el árbol en la fase 7 y el DES en la fase 8; hasta entonces `TransitionVocabularyGuard` rechaza lo que los generadores aún no leen. Se confirma la tabla de referencia: el árbol soporta F1 con proporción inicial (rama en la raíz con y sin el elemento) y aproxima F10 (reducción de la esperanza de vida, tasa constante); el DES soporta F1–F10 (la mortalidad de fondo con tablas españolas fijas, C9, es una divergencia aparte hasta la 1.5); Markov es informativo, sin generador.
- **Analizador.** `AdequacyAnalyzer` valida, normaliza, extrae las características y da, por tipo de modelo, un veredicto: adecuado, adecuado con aproximaciones (cuáles, con su supuesto y la evidencia) o no adecuado (por qué características). No lanza excepciones por las características no soportadas, solo por conocimiento incoherente.
- **Generadores.** Se conectan en las fases 7 y 8, al sustituir `TransitionVocabularyGuard`.
- **Secuencias (cambio de A11).** El individuo está como mucho en un paso de una secuencia a la vez: las rutas hacia el primer paso desde fuera de la secuencia exigen la ausencia de los demás pasos. Se descartó `requiresNoHistoryOf` (presupondría que no se puede volver a entrar en la secuencia tras salir) y `supersedes` (tendría que ser transitivo, no cubre la salida de la secuencia e impediría las vueltas atrás declaradas, V8).
- **Ontologías con varios modelos.** Los modelos de una ontología pueden compartir elementos (p. ej., los tres de `BD.ttl`): las ternas canónicas que añade la normalización de uno las ven los demás. La primera normalización en una ontología valida todos sus modelos antes de añadir nada (`c43716d`).
- **Comprobación sobre las ontologías de prueba.** Ningún modelo de árbol actual sale «no adecuado» para el árbol: los de `OSDi_test_tree_*`, `PBD.ttl` y `BD.ttl` son adecuados o adecuados con aproximaciones (F5, F7, F10).
- **Tipo de modelo.** La clase del individuo `Model` (`DecisionTreeModel`, etc.) se mantiene, pero solo como el tipo que pide el usuario por defecto; el conocimiento es independiente del tipo. El tipo puede establecerse también a posteriori, precisamente tras pasar por el analizador: el informe da el veredicto de todos los tipos, y JaDES permitirá elegir al generar (parámetro del experimento o de la API) el que convenga, por ejemplo el más sencillo de los adecuados. No hace falta cambiar la ontología; eliminar las subclases de `Model` sería más limpio, pero rompería los modelos existentes (como mucho, en la 1.5).

## Fase 7: el árbol lee la forma canónica — hecha

Commits: `9429235` (OSDi_test.ttl), `62daaf4` (T1DM a la fase 8), 7.1 `3ec09dc` y `5a15ef9`, frecuencia de los miembros `362eb48`, 7.2 `cc9f564` y `dbd59cb`, 7.3 `cd89b0c`, 7.4 `978b556`, documentación `9915e1a`, 7.5 `7bf1b19`, `3934fc9` y `1ce26e9`, 7.6 `5149fa2` y `7257b02`. Suite completa: 568 tests, 0 fallos. Cómo lee el árbol la forma canónica, con sus aproximaciones, está en `docs/generadores/arbol.md`; los casos, en `OSDi_test_tree_pathways.ttl` (R01–R23).

### 7.1 Decisiones

- **Sub-pasos:** 7.1 leer la forma canónica sin cambiar resultados; 7.2 condiciones, riesgos que compiten (C2) y precedencia (C3); 7.3 rutas con origen; 7.4 proporción inicial; 7.5 tasas y probabilidades con periodo, modificadores y muerte como transición; 7.6 rutas disparadas por agudas con frecuencia y retirada de `TransitionVocabularyGuard`.
- **Control del perfil:** `CentralModelFactory` normaliza y pasa el analizador; un árbol no adecuado se rechaza con el informe, y las aproximaciones van al log.
- **Aproximaciones del árbol (aprobadas):** riesgos que compiten, 1 − Π(1 − pᵢ) (A); la ausencia se evalúa sobre toda la vida (B); la hoja es el estado final, sin los pagos de los elementos terminados (C1); tasas y probabilidades con periodo, 1 − e^(−λW), con W hasta el horizonte o la esperanza de vida base (D); aguda con riesgo y frecuencia, primer episodio a mitad de la ventana, 1 + f·W/2 episodios (E2; P30 y P55 cambian); muerte como transición, LE/(IMR + Σλ·LE) (F); la proporción inicial compite como un riesgo más, 1 − (1 − p₀)(1 − P); rutas disparadas por una aguda con frecuencia, tasa p·f.
- **Subprogresión con varios padres:** aparece en el contexto de cualquiera de ellos, una vez (cambia A8; antes se había escrito Y, que cambiaba S18).
- **Frecuencia de una aguda miembro de alternativas:** el primer episodio es el del reparto y los siguientes requieren su antecedente (corrección del normalizador).
- **No soportado en el árbol, porque lo modela mejor un DES:** una aguda disparada por otra aguda con frecuencia, y los atributos individuales (F9 pasa a «no soporta» en el perfil: el valor medio sería un análisis endeble). También: la duración (F8), los ciclos (F4), la proporción inicial de una subprogresión, de un miembro de alternativas o con edades, y terminar un elemento con estrategias con resultados, efectos adversos o pautas.
- **Correcciones de paso:** `ParameterWrapper` ignoraba el tipo de dato de los parámetros sintéticos; `PathwayWrapper` acepta rutas canónicas; el normalizador recuerda lo que deriva en cada ontología.
- **N01, N02, N07 y N37:** N01 y N02 los rechaza ahora el validador (V12); N07 (proporción inicial) y N37 (probabilidad de toda la vida) pasan a ser casos soportados.


0. Antes de nada, migra `OSDi_test.ttl` (V2), adelantado de la fase 10 (punto 2), porque la normalización exige conocimiento sin errores (hecho, `9429235`). La migración de `T1DM.ttl` se mueve al principio de la fase 8: introduce vocabulario que el DES rechaza (`TransitionVocabularyGuard`) hasta esa fase, y T1DM no se genera como árbol.
1. Quita la llamada a `TransitionVocabularyGuard` de `CentralModelFactory`; el caso N37 pasa a probar el soporte o el rechazo razonado según el perfil. Haz que el generador de árboles normalice el modelo y construya los nodos a partir de la forma canónica, solo para las características de su perfil. Las conversiones (por ejemplo, de una tasa o una probabilidad con periodo a la probabilidad en la ventana de la hoja) se documentan en `docs/generadores/arbol.md` y en el Javadoc, no en `OSDi.ttl`.
2. Para cada caso nuevo, calcula a mano los valores esperados antes de implementar y muestra el cálculo. Para los riesgos que compiten (C2) y el parámetro "en otro caso" (C3), usa un subagente que no haya visto la implementación.

## Fase 8: el DES lee la forma canónica — hecha

### 8.0 Decisiones (antes de empezar)

- **Planificación por riesgo acumulado.** El motor actual programa, para cada elemento, T = −ln(u)/λ con un u fijo por paciente y elemento, y solo cambia un evento programado si el nuevo es anterior («el riesgo solo empeora»). Consecuencias: (1) las mejoras del riesgo se ignoran (p. ej., una estrategia que reduce un riesgo); (2) los empeoramientos se aplican de menos, porque se ignora el riesgo ya acumulado; (3) una condición que deja de cumplirse no cancela el evento; (4) las rutas hacia un mismo elemento comparten u, así que se queda con el riesgo mayor en lugar de sumarlos (C2). (Los episodios de una aguda sí eran un proceso de Poisson: la clave del número aleatorio incluye el número de episodios anteriores; el análisis inicial lo daba por periódico, por error.) Se sustituye por: cada intento de cada ruta tiene un umbral E = −ln(u), con u de los números comunes por (paciente, ruta, intento), independientes entre rutas y episodios y comunes entre brazos; para cada ruta activa se acumula H += λ·Δt y el evento se programa en t + (E − H)/λ. Es exacto con riesgos constantes por tramos, que suben o bajan; una ruta que deja de aplicarse no acumula y su evento se cancela; al dispararse, empieza un intento nuevo. Se recalcula tras cada evento de progresión y tras cada evento que cambie riesgos (un gancho «riesgo cambiado» para intervenciones y estrategias).
- **Probabilidad de toda la vida en el DES:** un riesgo constante en su ventana, λ = −ln(1 − p)/W (conserva P(evento en la ventana) = p y admite modificadores). Sustituye al reparto uniforme en la ventana que usa hoy `ProportionBasedTimeToEventCalculator`.
- **`DI_Probability` sin periodo en T1DM:** se declara `hasReferencePeriod` de 1 año en la migración (adelantado de la fase 10, punto 3); hoy ya se interpreta como anual.
- **Modelar en OSDi estrategias que mejoran un riesgo** (un efecto con ventana temporal dentro de una intervención): para la 1.5; el gancho del planificador lo permite.
- **Atributos y mortalidad (decidido durante la 8.6):** todos los atributos se registran con su nombre, incluidos la edad, el sexo y la esperanza de vida restante; el valor de un atributo en la población se asocia a él con `isValueOfAttribute`. La esperanza de vida, si la población la declara, define la mortalidad de fondo; si no, las tablas españolas siguen por defecto (C9). Los efectos de una intervención sobre la mortalidad (`IncreasedMortalityRateEffect`, `LifeExpectancyReductionEffect`) se aplican a la mortalidad de fondo de sus pacientes; `InstantDeathEffect` de una intervención queda con aviso, como divergencia. Las propuestas de unificar los atributos (P1, P2 y P4) quedan para la 1.5.

### 8.1 Sub-pasos

1. **8.1** Planificador por riesgo acumulado y condiciones de la forma canónica (presencia, historia, ausencia, falta de historia, intervenciones con Y, C1), cancelación, competencia (C2) y precedencia (C3), con el gancho de «riesgo cambiado». Pruebas con soluciones analíticas: riesgo constante con eventos ajenos, riesgo que sube, riesgo que baja, dos rutas que compiten (λ₁ + λ₂) y número de episodios de una aguda (Poisson). Hecho en dos partes: 8.1a, el planificador en el núcleo, opcional (`Disease.usesCumulativeHazard`, activado en `OSDiDisease`; los modelos escritos en Java siguen como estaban), con `TestCumulativeHazard` y H1–H3 (`OSDi_test_des_hazards.ttl`); 8.1b, las condiciones de la forma canónica (ausencia, historia, C1, C3), con el caso del riesgo que baja.
2. **8.2** Tiempos según cómo ocurre la ruta: tasa, probabilidad con periodo, probabilidad sin periodo (anual, con aviso W3), probabilidad de toda la vida (riesgo constante en su ventana), frecuencia, modificadores y edades.
3. **8.3** Origen, terminación (`endsClinicalProgression`, que generaliza `supersedes`) y salidas (`ExitTransition`, duraciones, secuencias).
4. **8.4** Alternativas (el miembro se elige al entrar en el contexto), rutas de duración 0 y proporción inicial.
5. **8.5** Rutas disparadas (C5, en cada episodio) y muerte como transición.
6. **8.6** Migrar `T1DM.ttl` (adelantado de la fase 10, punto 4): los RR dependientes de HbA1c pasan a `hasRiskModifier`; la ruta ALB1 → ALB2 usa `hasOrigin`; el reparto de los eventos coronarios (A17) con una regla de alternativas bajo `T1DM_Stage_CHD` y sus `hasProportionWithinGroup`, sin las cuatro rutas con `DI_Proportion`, sin el `isGroupItemOf` de los parámetros y sin los `supersedes` simétricos entre ellos (V2); `hasReferencePeriod` de 1 año. Quitar la llamada a `TransitionVocabularyGuard` de `OSDiDESModel` (D16 pasa a probar el soporte) y actualizar el inventario de `TestConceptualValidator`. Antes, explicar con cifras cómo cambian sus resultados: eventos coronarios (exactamente uno al aparecer CHD), C3 en ALB2, ESRD y LEA, y el planificador. Hecho: con 5000 pacientes y el brazo DCCT intensivo, la suma de eventos coronarios pasa de 0,1726 (el 95 % de CHD: las rutas con `DI_Proportion`, leídas como probabilidad de toda la vida, ocurrían años después de CHD y algunos pacientes morían antes) a 0,1816 (exactamente uno por CHD, con el reparto declarado); los AVAC bajan de 19,81 a 19,52 porque los eventos ocurren antes; ALB2 y ESRD bajan un poco por C3 (la ruta desde ALB1 sustituye al riesgo propio de ALB2); el periodo de 1 año no cambia nada. `TransitionVocabularyGuard` se elimina: ningún generador lo usa ya.
7. **8.7** (añadido al cerrar la fase) Efectos de las progresiones sobre la mortalidad: el DES no leía `IncreasedMortalityRateEffect` ni `LifeExpectancyReductionEffect` de las progresiones. Ahora son la tasa de mortalidad aumentada y la reducción de la esperanza de vida de la progresión mientras está en el estado del paciente (H31–H33). Al medirlo en T1DM aparecieron dos fallos, corregidos en commits aparte: el cargador no incluía en el modelo los efectos de esas clases declarados solo con `includedByModel` (sus superclases son anónimas), y las tablas españolas retrasaban la muerte con una tasa aumentada (u·S(edad)/IMR en lugar de S(edad)·u^(1/IMR)); `Patient.readjustDeath` solo acepta muertes más tempranas, así que el efecto quedaba anulado. En T1DM (5000 pacientes, DCCT intensivo), el coste medio pasa de 154310 a 124638 y los AVAC de 19,52 a 19,05. Pendiente para la 1.5: llevar la muerte al planificador por riesgo acumulado, para que una progresión que termina también la retrase.
8. Documentar las conversiones en `docs/generadores/des.md`. C9 (mortalidad de fondo con tablas españolas fijas) sigue como divergencia declarada hasta la 1.5. Hecho: des.md recoge la forma canónica, el planificador, los riesgos, los atributos y la mortalidad, y lo que todavía difiere de la semántica decidida.
9. Actualiza las divergencias entre árbol y DES de `CLAUDE.md`. Ahora deben explicarse a partir de los perfiles. Hecho: se explican a partir de los perfiles (el DES soporta F1–F10), más las divergencias que no son características del perfil.
10. Usa tests con semilla fija y tolerancias estadísticas, y compara con soluciones analíticas cuando las haya.

## Fase 9: ejemplos de referencia — en curso

El plan inicial era un fichero de test (`OSDi_test_progression_examples.ttl`, prefijo `TP_<caso>_`) con casos inventados. En su lugar, los casos se modelan como **ejemplos de validación** a partir de estudios publicados y muy citados, en `jades-hta/examples/<caso>/` (estructura de la fase 18 de `docs/archive/osdi-1.3-design.md`: ttl, `catalog-v001.xml`, README y `expected-results.json`).

Cómo se trabaja cada ejemplo:
- **Se escribe una sola vez, como conocimiento.** No se copia la estructura del árbol del artículo ni se adapta a ningún generador.
- **Modelar es simplificar.** Por ejemplo, OSDi no tiene subprogresiones, así que dos tratamientos según la gravedad son una regla de alternativas con la proporción de cada uno.
- **Un fichero puede tener varios modelos del mismo conocimiento.** Por ejemplo, uno con el supuesto del artículo y otro sin él.
- **Solo el caso base.** Los análisis de sensibilidad y los escenarios quedan fuera (OSDi no tiene escenarios).
- **Cada bloqueo de JaDES se analiza paso a paso.**
  - Primero se mira si OSDi o JaDES ya lo cubren.
  - Si no, se presentan alternativas y se espera la aprobación.
  - Cada cambio va en su propio commit, con casos de test nuevos cuyos valores calcula a mano un subagente que no ha visto la implementación.
- **Comparación con lo publicado.** `TestValidationExamples` (`-Pvalidation`) compara con los resultados publicados o con el modelo original, con tolerancias justificadas. El README del ejemplo explica cada diferencia.

| Caso | Ejemplo | Qué pone a prueba | Estado |
|---|---|---|---|
| M | `evans1997-migraine` (Evans et al., 1997) | Episodio agudo con duración, resultados de estrategias que resuelven o sustituyen la pérdida, regla de alternativas con opción nula, diferencia de riesgos | Árbol hecho: reproduce la tabla VII (29 363 frente a 29 366 CAD/AVAC). DES no: no simula los resultados de las estrategias. |
| R | `vallejotorres2015-biotinidase` (Vallejo-Torres et al., 2015) | Formas profunda/parcial alternativas, ventanas de aparición, muerte infantil, cribado con dos pruebas y confirmación, diagnóstico clínico, reglas de estrategias y pautas compuestas | Árbol hecho (`BD_ModelArticle`). DES (`BD_ModelKnowledge`) pendiente. |
| — | `coco2007-otitis` (Coco, 2007) | Episodio agudo, no asistencia, eventos adversos, odds ratio, complicación por `Pathway`, cuatro brazos | Representado; no generado todavía. |
| D | Diabetes tipo 1 | Procesos coexistentes, riesgo según el origen, dependencia de la historia, HbA1c | `T1DM.ttl` migrado en la 8.6. Falta un ejemplo publicado. |
| C | Cáncer por estadios | Estadio al diagnóstico, saltos, `DeathTransition`, recurrencia | Pendiente. |
| H | Hepatitis C | Fibrosis F0–F4, riesgos que compiten, "F4 curado" | Pendiente. |
| F | Insuficiencia cardiaca | Clases que suben y bajan, frecuencia de exacerbaciones según el origen | Pendiente. |

Hecho en el caso M:
- **Evans como conocimiento** (`f46dfbd`): un único episodio con la pérdida del ataque completo, efectos de los resultados y rescate como alternativas con opción nula.
- **Generación del árbol** (`57bf2f2`): episodios agudos con duración y parámetros calculados encadenados.
- **Reglas de combinación unificadas** de la 1.4 (`ac02b9a`, `f073c25`).

Hecho en el caso R, árbol. Bloqueos resueltos, uno por commit:
1. **Ventana de aparición de las rutas** de un elemento (`5835f1e`). Un síntoma que se manifiesta en el segundo año de vida y es irreversible aparece al inicio de la ventana y dura hasta su propia edad de fin.
2. **Muerte con probabilidad de toda la vida dentro de una ventana** (`42482af`). Es una rama de muerte al inicio de la ventana, con sus costes una sola vez.
3. **Reglas de alternativas como `hasStrategy`** (`9b311e5`), con las proporciones de los miembros y opción nula. Ejemplo: implante coclear o audífonos.
4. **Edades de aplicación y pautas compuestas secuenciales** (`c6a5c52`). Ejemplo: audífonos cada 4 años hasta los 16 y cada 6 después.
5. **Diagnóstico clínico en los árboles de cribado neonatal** (`8017f05`).
   - El seguimiento y el tratamiento de la enfermedad latente se aplican desde el diagnóstico.
   - Sin cribado, el diagnóstico ocurre al aparecer el primer síntoma con una estrategia de diagnóstico que detecta la enfermedad.
   - Los falsos negativos se tratan como sin cribado.
6. **Tolerancias relativas de verdad** en la validación (`cc13e12`).
7. **El ejemplo** (`2925e8e`). Resultado frente al Excel original del artículo:
   - costes por brazo: +0,5 % con cribado y −0,3 % sin cribado;
   - AVAC incrementales: −3,4 %;
   - ICER: 18 994 frente a 18 145 €/AVAC (+4,7 %).

   Las diferencias están explicadas en su README:
   - el Excel cuenta la utilidad de cada año al principio;
   - el Excel resta la biotina del seguimiento de los casos parciales;
   - el Excel cobra el manejo desde el nacimiento a todo sintomático, mientras que JaDES diagnostica en el primer síntoma.

   Las revisiones anuales empiezan en el diagnóstico, sin desfase: como todo pago anual, se cuentan al final de cada año.

Pendiente:
- **R en el DES** (`BD_ModelKnowledge`): analizar sus limitaciones (desarrollos, pautas, diagnóstico clínico) con el mismo método. Los falsos negativos y la falsa sensación de seguridad siguen sin decidir para el DES (`docs/archive/osdi-1.3-design.md`).
- **Pautas periódicas: continuo frente a discreto.** El árbol reparte el coste de cada aplicación a lo largo de su periodo y lo cuenta al final de cada año. Para los audífonos supone unos 62 € por caso. Decidir si las aplicaciones se cuentan como discretas, al inicio de cada periodo.
- **Coco y los casos D, C, H y F.**

## Fase 10: migración de los ficheros existentes — hecha, salvo el punto 3

1. Revisa con el validador conceptual todas las ontologías de prueba de `jades-hta/src/test/resources/` y los ejemplos de validación de `jades-hta/examples/` (`evans1997-migraine` y `coco2007-otitis`). Hecho: las ontologías de prueba no tienen errores (salvo V12, a propósito, en los casos malformados del árbol), y los modelos de los tres ejemplos (con `vallejotorres2015-biotinidase`) no tienen ningún diagnóstico; `TestConceptualValidator` lo comprueba.
2. (Hecho al principio de la fase 7.) En `OSDi_test.ttl`, el par Severe/Normal incumple V2: quita `TEST_SevereDevelopment supersedes TEST_NormalDevelopment` y mantén las alternativas (C10). Solo lo usan tests del árbol, que ignora `supersedes`, así que no debe cambiar ningún resultado.
3. Declara la referencia temporal de cada riesgo (C8d): los casos de árbol (`DI_Incidence`) pasan a `DI_LifetimeProbability` y no cambia ningún valor esperado; T1DM y los casos D, a `DI_Probability` con `hasReferencePeriod` de 1 año; PBD y BD, a `DI_LifetimeProbability`. En Coco, la probabilidad de mastoiditis es por episodio de OMA (C5, C8a). Las proporciones iniciales pasan a `DI_Prevalence` (W10). Pendiente tras publicar la 1.4: quedan unos 150 `DI_Incidence` sin periodo en ocho ficheros de prueba del árbol, que solo producen avisos W3. No afecta a nada publicado: PBD, T1DM y los ejemplos ya declaran su referencia temporal.
4. (Se hace al principio de la fase 8.) En T1DM: los RR dependientes de HbA1c pasan a `hasRiskModifier` (CHD, NEU, ALB1, ALB2 y la ruta ALB1 → ALB2), y la ruta ALB1 → ALB2 usa `hasOrigin ALB1` además de `ALB2 supersedes ALB1` (C7).
5. Los ejemplos tienen copias publicadas en el repositorio de OSDi (`examples/` y `docs/<versión>/examples/`). El ejemplo de Coco (`coco2007-otitis`) todavía no está publicado: se publica por primera vez con la 1.4. Decisión al publicar la 1.4: Coco no se publica hasta que JaDES lo genere; se publican Evans y el nuevo `vallejotorres2015-biotinidase`. Si cambia alguno, la copia de `jades-hta/examples/` se actualiza aquí y la publicada, en la fase 11.
6. Haz un commit por fichero.
7. Conecta el validador conceptual a la generación: antes de generar, `ConceptualValidator.validate(...).throwIfErrors()`, y los avisos al log. Actualiza `TestConceptualValidator.inventoryOfCurrentOntologies`, que ya no debe encontrar errores. Hecho: el validador se ejecuta al normalizar cada modelo, antes de generarlo (`ProgressionNormalizer`).

## Fase 11: publicación de la 1.4 — hecha (2026-12-06)

1. Quita la marca de borrador (`owl:versionInfo "1.4"`; `owl:versionIRI .../OSDi/1.4` y `owl:priorVersion .../1.3.1` ya están desde el borrador) y añade una nota de cambios en `docs/`. Prepara la publicación en el repositorio de OSDi (ontología y ejemplos) y, tras publicarla, registra la huella de la 1.4 en `PUBLISHED_SHA256`.
2. Actualiza `CLAUDE.md`: versión, semántica conceptual (C1–C12 y la forma canónica), convenciones de cada generador, perfiles y limitaciones.
3. Ejecuta la suite completa. No hagas push.

Hecho: antes se publicó la 1.3.1, que estaba lista desde el 29 de noviembre y esperaba a que w3id aceptara versiones de tres números (PR #7408 de `perma-id/w3id.org`). La 1.4 se publicó en el repositorio de OSDi con `OSDi.ttl`, `individuals/PBD.ttl`, `individuals/T1DM.ttl`, los ejemplos de Evans y de la biotinidasa y su `CHANGELOG.md`; la huella de la 1.4 está en `PUBLISHED_SHA256`. Esta vez se hizo push, a petición del usuario.