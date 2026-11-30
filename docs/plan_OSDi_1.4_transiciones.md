# Plan: progresión de la enfermedad basada en transiciones (OSDi 1.4, opción C)

Instrucciones para Claude Code. Léelas enteras antes de empezar. Este plan complementa `CLAUDE.md`, y sus reglas siguen vigentes, en especial el **principio rector** (OSDi es un modelo conceptual) y las reglas de trabajo: aprobación antes de tocar la semántica, un cambio por commit, suite completa tras cada cambio, valores esperados calculados a mano y nada de push.

## Principios de este plan

1. **Tres niveles que no se mezclan:**

   | Nivel | Dónde vive | Qué contiene |
   |---|---|---|
   | Conceptual | `OSDi.ttl` (`rdfs:comment`) | Qué significa el conocimiento. No menciona árboles, DES ni Markov. |
   | Canónico | JaDES (`ProgressionGraph`) | Una única forma de representar la progresión, independiente del tipo de modelo |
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
- **1.5 (fuera de este plan):** unidades de OWL-Time en los parámetros temporales y tablas de mortalidad por edad en `Population` (ver C8 y C9).

## Decisiones conceptuales (C1–C12, decididas el 2026-11-29)

El detalle, los ejemplos clínicos y las consecuencias están en el apartado «Decisiones tomadas» de [osdi-1.4-fase0-inventario.md](osdi-1.4-fase0-inventario.md). Estas decisiones definen el significado del conocimiento y no dependen del tipo de modelo.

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

Informe: [osdi-1.4-fase0-inventario.md](osdi-1.4-fase0-inventario.md).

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
- W2: la proporción inicial se declara de dos formas: `hasInitialProportion` y riesgo dentro de una regla de alternativas.
- W3: un riesgo no tiene referencia temporal (C8c). No se aplica a una probabilidad cuyo contexto es un evento (C8a). Un `DI_Prevalence` usado como riesgo también avisa (C8b).
- W4: un elemento es inalcanzable en todos los contextos (C4). Que dependa de otro no genera aviso.
- W5: una ruta sin condiciones (sin `requires`, `requiresHistoryOf` ni origen) se aplica siempre y deja sin efecto el parámetro de riesgo del elemento (C3).
- W6: un elemento con `LifeExpectancyReductionEffect` o `IncreasedMortalityRateEffect` tiene además una `DeathTransition` desde él: posible doble contabilidad (C9).
- W7: `hasProgressionElement` con una regla de combinación como sujeto, uso desaconsejado desde la 1.3.1 (fase 1, punto 4); los miembros se declaran con `affectsProgressionElement`.

## Fase 5: representación canónica y expansión (independiente del tipo de modelo)

1. Crea `ProgressionGraph` (estados, transiciones, condiciones y tiempo de permanencia) y un `ProgressionExpander` que traduzca cada forma abreviada. Documenta la expansión conceptual en el Javadoc:

   | Forma abreviada | Expansión conceptual |
   |---|---|
   | Riesgo con un parámetro, sin rutas | Transición sin origen hacia el elemento, dentro de su contexto |
   | Parámetro y rutas | Transición «en otro caso» (activa solo si no se cumple ninguna ruta) más una transición por ruta, que compiten entre sí (C2, C3) |
   | `hasRiskModifier` | Riesgo de la transición = riesgo base modificado según el tipo del modificador (tabla de D3) |
   | `requires` / `requiresHistoryOf` | Condición sobre el estado actual (en una aguda, el episodio) / sobre la historia (C5) |
   | `hasSubProgression` | Las transiciones hacia el hijo requieren al padre; el hijo termina cuando termina el padre |
   | `E supersedes F` | Toda llegada a E termina F; mientras E está presente, las transiciones hacia F están bloqueadas, salvo que F también supere a E (C7) |
   | Regla secuencial | Transición del paso i al paso i+1 con el riesgo de i+1; `hasDuration` del paso i, según C6 (paso determinista si i+1 no tiene riesgo, o salida de la secuencia si compiten y gana la duración) |
   | `InstantDeathEffect` | `DeathTransition` desde el elemento, en su aparición, con probabilidad por evento (C9) |
   | Regla de alternativas | Heterogeneidad fijada al entrar en el contexto, no una transición |
   | Regla de coexistencia | Procesos independientes |
   | `hasInitialProportion` | Distribución inicial de estados |
   | `hasOnsetAge` / `hasEndAge` | Ventana de edad en la que la transición está activa |

2. El grafo no contiene ninguna decisión de generación: ni conversiones de probabilidades ni aproximaciones.
3. Haz pruebas unitarias de la expansión, comparando con grafos esperados escritos a mano.
4. **Criterio de la fase: la suite completa pasa sin cambiar ningún valor esperado.** Si algo cambia, para y explica por qué.

## Fase 6: perfiles de capacidades y analizador de adecuación

1. Extrae del `ProgressionGraph` las características del conocimiento:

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
   | F9 | Aproxima (valores medios) | Aproxima (valores medios de la cohorte) | Soporta |
   | F10 | Aproxima (reducción de la esperanza de vida) | Soporta | Soporta |

3. El analizador produce, para un experimento, un informe por tipo de modelo: es adecuado, es adecuado con estas aproximaciones, o no es adecuado por tales características. Debe mostrarse junto a cada modelo generado.
4. Los generadores consultan su perfil. Cuando algo no está soportado, la excepción cita el informe, no una comprobación improvisada en el código.
5. Revisa si el tipo de modelo debe seguir ligado a la clase del individuo `Model` o elegirse al generar (cuestión abierta de la fase 4).

## Fase 7: el árbol lee del grafo expandido

1. Quita la llamada a `TransitionVocabularyGuard` de `CentralModelFactory`; el caso N37 pasa a probar el soporte o el rechazo razonado según el perfil. Haz que el generador de árboles construya los nodos a partir de `ProgressionGraph`, solo para las características de su perfil. Las conversiones (por ejemplo, de una tasa o una probabilidad con periodo a la probabilidad en la ventana de la hoja) se documentan en `docs/generadores/arbol.md` y en el Javadoc, no en `OSDi.ttl`.
2. Para cada caso nuevo, calcula a mano los valores esperados antes de implementar y muestra el cálculo. Para los riesgos que compiten (C2) y el parámetro "en otro caso" (C3), usa un subagente que no haya visto la implementación.

## Fase 8: el DES lee del grafo expandido

1. Quita la llamada a `TransitionVocabularyGuard` de `OSDiDESModel`; el caso D16 pasa a probar el soporte. Haz que el DES programe un tiempo hasta el evento por cada transición activa desde el estado actual. Gana la primera, y al dispararse una se recalculan las activas. Documenta las conversiones en `docs/generadores/des.md`.
2. Corrige las diferencias del DES actual con lo decidido (apartado «Decisiones tomadas» del inventario). Cada una cambia resultados de T1DM que ningún test fija; para cada una, explica el cambio antes de aplicarlo:
   - C1: las intervenciones de `requires` se combinan con Y, no con O (`DiseaseProgressionRiskFactory.createCondition`);
   - C3: el parámetro de riesgo solo se aplica si no se cumple ninguna ruta;
   - C5: una ruta que requiere una aguda se evalúa en cada episodio (hoy no se dispara nunca);
   - C7: en un par simétrico de `supersedes` no hay bloqueo (hoy solo ocurre el primer evento cardiovascular de T1DM);
   - C9: la mortalidad de fondo no sale de `hasLifeExpectancy`, sino de tablas españolas fijas en el código; declara la divergencia en el perfil y en `des.md` hasta la 1.5.
3. Actualiza las divergencias entre árbol y DES de `CLAUDE.md`. Ahora deben explicarse a partir de los perfiles.
4. Usa tests con semilla fija y tolerancias estadísticas, y compara con soluciones analíticas cuando las haya.

## Fase 9: ejemplos de referencia

Crea `jades-hta/src/test/resources/OSDi_test_progression_examples.ttl`, con prefijo `TP_<caso>_` y un experimento por caso.

- Cada caso se escribe **una sola vez, como conocimiento**, sin adaptarlo a ningún generador.
- Las variantes abreviada y canónica solo sirven para comprobar que la expansión es equivalente.

| Caso | Enfermedad | Qué pone a prueba | Adecuación esperada (que hay que confirmar) |
|---|---|---|---|
| R | Déficit de biotinidasa (cribado neonatal) | Alternativas profundo/parcial, proporción inicial, edad de inicio | Árbol, Markov y DES |
| M | Migraña (Evans 1997) | Rutas por intervención, manifestación aguda propia de un desarrollo | Árbol (el más natural), DES |
| D | Diabetes tipo 1 | Procesos coexistentes, riesgo según el origen, dependencia de la historia, HbA1c | DES; Markov con aproximaciones; árbol con aproximaciones importantes |
| C | Cáncer por estadios | Estadio al diagnóstico, saltos, `DeathTransition`, recurrencia | Markov y DES; árbol no, por la recurrencia |
| H | Hepatitis C | Fibrosis F0–F4, riesgos que compiten, "F4 curado" | Markov y DES |
| F | Insuficiencia cardiaca | Clases que suben y bajan, frecuencia de exacerbaciones según el origen | Markov y DES; árbol no |

Los tests comprueban dos cosas:
- el informe de adecuación de cada caso;
- los resultados en los generadores que lo soportan, con valores calculados a mano.

## Fase 10: migración de los ficheros existentes

1. Revisa con el validador conceptual todas las ontologías de prueba de `jades-hta/src/test/resources/` y los ejemplos de validación de `jades-hta/examples/` (`evans1997-migraine` y `coco2007-otitis`).
2. En `OSDi_test.ttl`, el par Severe/Normal incumple V2: quita `TEST_SevereDevelopment supersedes TEST_NormalDevelopment` y mantén las alternativas (C10). Solo lo usan tests del árbol, que ignora `supersedes`, así que no debe cambiar ningún resultado.
3. Declara la referencia temporal de cada riesgo (C8d): los casos de árbol (`DI_Incidence`) pasan a `DI_LifetimeProbability` y no cambia ningún valor esperado; T1DM y los casos D, a `DI_Probability` con `hasReferencePeriod` de 1 año; PBD y BD, a `DI_LifetimeProbability`. En Coco, la probabilidad de mastoiditis es por episodio de OMA (C5, C8a).
4. En T1DM: los RR dependientes de HbA1c pasan a `hasRiskModifier` (CHD, NEU, ALB1, ALB2 y la ruta ALB1 → ALB2), y la ruta ALB1 → ALB2 usa `hasOrigin ALB1` además de `ALB2 supersedes ALB1` (C7).
5. Los ejemplos tienen copias publicadas en el repositorio de OSDi (`examples/` y `docs/<versión>/examples/`). El ejemplo de Coco (`coco2007-otitis`) todavía no está publicado: se publica por primera vez con la 1.4. Si cambia alguno, la copia de `jades-hta/examples/` se actualiza aquí y la publicada, en la fase 11.
6. Haz un commit por fichero.
7. Conecta el validador conceptual a la generación: antes de generar, `ConceptualValidator.validate(...).throwIfErrors()`, y los avisos al log. Actualiza `TestConceptualValidator.inventoryOfCurrentOntologies`, que ya no debe encontrar errores.

## Fase 11: publicación de la 1.4

1. Quita la marca de borrador (`owl:versionInfo "1.4"`; `owl:versionIRI .../OSDi/1.4` y `owl:priorVersion .../1.3.1` ya están desde el borrador) y añade una nota de cambios en `docs/`. Prepara la publicación en el repositorio de OSDi (ontología y ejemplos) y, tras publicarla, registra la huella de la 1.4 en `PUBLISHED_SHA256`.
2. Actualiza `CLAUDE.md`: versión, semántica conceptual (C1–C12 y la expansión), convenciones de cada generador, perfiles y limitaciones.
3. Ejecuta la suite completa. No hagas push.