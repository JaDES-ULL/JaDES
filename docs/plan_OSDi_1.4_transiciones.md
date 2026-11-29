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

- Las fases de vocabulario y semántica nuevos añaden términos sin romper los modelos existentes. Son un cambio **menor: 1.3 → 1.4**, con `owl:priorVersion` apuntando a la 1.3.
- **Durante el desarrollo**, se sigue la «Copia de referencia» de `CLAUDE.md`: la primera fase que edite `OSDi.ttl` convierte la copia de `jades-hta` en un borrador (`owl:versionInfo "1.4-dev"`, `owl:versionIRI <…/OSDi/1.4>`, `owl:priorVersion <…/OSDi/1.3>`) y cambia a la vez las importaciones de las ontologías de prueba y de los ejemplos. `TestOSDiPublishedCopy` lo marca como omitido. El repositorio de OSDi no se toca hasta la fase 11.
- Las fases 1 y 2 (correcciones y separación de los comentarios conceptuales de los de generación) podrían publicarse por separado como **1.3.1**. Si se decide así, se publican en el repositorio de OSDi al terminar la fase 2 (`versionIRI` 1.3.1, `priorVersion` 1.3, huella en `PUBLISHED_SHA256`) y solo después empieza el borrador `1.4-dev`. Decídelo con el usuario al terminar la fase 0.
- En la fase 11 el borrador se publica en el repositorio de OSDi y la copia de `jades-hta` vuelve a ser idéntica a la versión publicada.

## Decisiones conceptuales pendientes (C1–C12)

Preséntalas al final de la fase 0, con la recomendación y un ejemplo clínico de cada una. **No implementes las fases 3 a 10 sin la confirmación del usuario.** Estas decisiones definen el significado del conocimiento y no pueden depender del tipo de modelo.

| Id | Pregunta | Recomendación |
|---|---|---|
| C1 | Si una ruta tiene varios `requires`, ¿se combinan con Y o con O? | Con Y. Para O, se declaran varias rutas. |
| C2 | Si varias rutas aplicables llevan al mismo destino, ¿cómo se combinan? | Son riesgos independientes que compiten (sus intensidades se suman). |
| C3 | Si un elemento tiene un parámetro de riesgo y además rutas, ¿qué significa? | El parámetro es el riesgo cuando no aplica ninguna ruta ("en otro caso"). No se suma. |
| C4 | ¿Qué ocurre si no aplica ninguna ruta y no hay parámetro? | En ese contexto, el destino es inalcanzable. Se emite un aviso de conocimiento posiblemente incompleto. |
| C5 | ¿Qué significa `requires` sobre una manifestación aguda? | Haber tenido al menos un episodio antes. Es una dependencia de la historia del paciente. |
| C6 | ¿Qué significa el riesgo de un elemento dentro de una regla secuencial? ¿Y `hasDuration`? | El riesgo es el de pasar desde el paso anterior. `hasDuration` es el tiempo de permanencia y compite con el riesgo. |
| C7 | ¿Qué hace `hasOrigin`? | Exige estar en el origen y lo termina cuando se dispara la transición. |
| C8 | ¿Cómo se indica la referencia temporal del riesgo? | Todo riesgo declara qué mide: una probabilidad con su periodo (`hasReferencePeriod`, en años), una probabilidad de que ocurra alguna vez en la vida (`DI_LifetimeProbability`, p. ej., la penetrancia), una tasa (`DI_Rate`) o un tiempo hasta el evento con su distribución. Un `DI_Probability` sin periodo genera un aviso de referencia temporal no declarada. |
| C9 | ¿Cómo se representa la muerte? | Como destino de una transición: `DeathTransition` ⊑ `Pathway`, con origen opcional. |
| C10 | ¿Qué significan, conceptualmente, las alternativas y `supersedes`? ¿Pueden usarse en el mismo par? | Las alternativas son heterogeneidad que queda fijada al entrar en el contexto (subtipos o cursos). `supersedes` es un cambio a lo largo del tiempo. Usar ambas en el mismo par es incoherente y debe dar error. |
| C11 | ¿Se permiten transiciones hacia atrás y ciclos? | Sí: son conocimiento válido (remisiones, clases funcionales que suben y bajan). Que un generador pueda representarlos o no es otra cuestión. |
| C12 | ¿Dónde se documentan las notas de cada generador? | En `docs/generadores/<tipo>.md` y en el Javadoc. Opcionalmente, una propiedad de anotación `osdi:modelGenerationNote` con el tipo de modelo, separada de `rdfs:comment`. |

## Fase 0: inventario (sin editar nada)

1. Declara que estás investigando y que no vas a editar ficheros.
2. Busca dónde se lee cada propiedad y clase de progresión en el árbol y en el DES de `jades-hta`, y qué tests la cubren: `hasRiskCharacterization`, `Pathway`, `requires`, `hasParameter` dentro de una ruta, `supersedesClinicalProgression`, `hasSubProgression`/`isSubProgressionOf`, `hasNext`/`hasPrevious`/`hasFirst`, `affectsProgressionElement`, `hasProgressionElement`, `hasNullProgression`, `hasInitialProportion`, `hasOnsetAge`, `hasEndAge`, `hasDuration` y `hasFrequency`.
3. **Haz una lista de todo el texto que hable de generación** en `OSDi.ttl` (comentarios que mencionen "decision tree", "simulation", "DES" y similares) y en la sección de semántica de `CLAUDE.md`. Clasifica cada fragmento como:
   - conceptual (se queda);
   - convención de un generador (se mueve);
   - mixto (se divide).
4. Haz una lista de los ficheros TTL de prueba y de ejemplo que usan cada mecanismo, y de los que el validador conceptual marcará. Por ejemplo, `TEST_SevereDevelopment` tiene alternativas y `supersedes` en el mismo par (C10).
5. Comprueba cómo resuelve `OSDiWrapper` el IRI de versión y las importaciones de los TTL de prueba y de los ejemplos, que hoy importan `.../OSDi/1.3`, y qué hay que cambiar para el borrador `1.4-dev` (incluido `TestOSDiPublishedCopy`).
6. Entrega un informe en `docs/` con el inventario, la clasificación del punto 3 y la tabla C1–C12. **Para y espera la aprobación.**

## Fase 1: correcciones conceptuales (válidas también como 1.3.1)

Haz un commit por punto. Muestra el diff de `OSDi.ttl` y espera la aprobación antes de aplicarlo.

1. Declara `isSubProgressionOf owl:inverseOf hasSubProgression`.
2. Elimina de `Disease` la restricción `hasRiskCharacterization only (Parameter or Pathway)`. Usarla hace inconsistente la ontología por la disyunción entre `Disease` y `ClinicalProgressionElement`. En el comentario, indica que la aparición de la enfermedad se describe con `EpidemiologicalParameter`.
3. Aclara el comentario de `hasOnsetAge` con su significado conceptual: es una edad y marca el inicio de la ventana en la que el elemento puede aparecer y tiene efecto.
4. Documenta que `affectsProgressionElement` es la única forma de declarar los miembros de una regla, y marca como desaconsejado el uso de `hasProgressionElement` con una regla como sujeto. No cambies dominios.
5. Tras cada punto, comprueba con un razonador que `OSDi.ttl` y los TTL de prueba siguen siendo consistentes. Ejecuta la suite completa.

## Fase 2: separar lo conceptual de la generación (válida también como 1.3.1)

1. Crea `docs/generadores/arbol.md`, `docs/generadores/des.md` y `docs/generadores/markov.md`. El de Markov, por ahora, solo contiene el perfil de capacidades previsto.
2. Mueve a esos ficheros las convenciones de generación identificadas en la fase 0. Ejemplos:
   - "In a decision tree, an acute manifestation represents a single episode…" en `AcuteManifestation`;
   - la regla de `hasFrequency` en árboles;
   - "probability per episode (used by decision trees)" en `hasOutcomeRisk`;
   - "Both decision trees and DES should interpret…" en `hasRiskCharacterization`;
   - `hasEvaluationTime` y `hasTimeHorizon` en árboles.
3. En `OSDi.ttl` deja solo la definición conceptual, en inglés y en español. Si se ha aprobado C12, guarda las notas en `osdi:modelGenerationNote`.
4. Haz lo mismo con `CLAUDE.md`: semántica conceptual por un lado y convenciones del árbol y del DES por otro. La estructura ya está preparada.
5. Esta fase no cambia ningún comportamiento: la suite completa debe pasar igual.

## Fase 3: vocabulario conceptual nuevo (1.4)

Muestra el diff completo y espera la aprobación. Ajústalo a lo decidido en C1–C12. Ningún comentario de este vocabulario puede mencionar un tipo de modelo.

```turtle
:hasOrigin a owl:ObjectProperty ;                                   # C7
    rdfs:domain :Pathway ; rdfs:range :ClinicalProgressionElement .
:hasTransitionRisk a owl:ObjectProperty , owl:FunctionalProperty ;
    rdfs:subPropertyOf :hasParameter ;
    rdfs:domain :Pathway ; rdfs:range :Parameter .
:DeathTransition a owl:Class ; rdfs:subClassOf :Pathway .           # C9
:hasReferencePeriod a owl:DatatypeProperty ;                        # C8
    rdfs:domain :Parameter ; rdfs:range xsd:double .
:DI_LifetimeProbability , :DI_Rate a owl:NamedIndividual , :DataItemType .   # C8
```

- Amplía `hasFrequency` para que admita `Pathway`: frecuencia de un evento agudo según el estado de origen.
- Mantén la compatibilidad: una ruta sin `hasTransitionRisk` y con un único `hasParameter` usa ese parámetro como riesgo.
- Reescribe el comentario de `Pathway` con la forma canónica y C1–C7. Añade en cada mecanismo abreviado una frase con su expansión conceptual (ver fase 5).

## Fase 4: validador conceptual (independiente del tipo de modelo)

Solo detecta incoherencias del conocimiento. **No conoce ningún generador.** Para cada regla, crea un caso en `OSDi_test_progression_malformed.ttl` y un test.

Errores:

- V1: el mismo par de elementos está en una regla de alternativas y en una de coexistencia.
- V2: el mismo par está en una regla de alternativas y tiene `supersedes` (C10).
- V3: hay un ciclo de `hasSubProgression`. Los ciclos de transiciones **no** son error (C11).
- V4: dentro de una regla secuencial, `hasNext` se ramifica, `hasFirst` no es miembro, o `supersedes` va en sentido contrario a `hasNext`.
- V5: un elemento declara a la vez una subprogresión y una pertenencia (`isSubProgressionOf`) que se contradicen.
- V6: se mezclan la forma canónica y formas abreviadas de orden para el mismo elemento.
- V7: una ruta tiene más de un parámetro y ninguno es `hasTransitionRisk`.

Avisos:

- W1: el efecto de la intervención se cuenta dos veces: una ruta requiere I hacia E, y además I tiene un `Effect` sobre un riesgo de E.
- W2: la proporción inicial se declara de dos formas: `hasInitialProportion` y riesgo dentro de una regla de alternativas.
- W3: un riesgo no tiene referencia temporal (C8).
- W4: hay un destino inalcanzable (C4).

## Fase 5: representación canónica y expansión (independiente del tipo de modelo)

1. Crea `ProgressionGraph` (estados, transiciones, condiciones y tiempo de permanencia) y un `ProgressionExpander` que traduzca cada forma abreviada. Documenta la expansión conceptual en el Javadoc:

   | Forma abreviada | Expansión conceptual |
   |---|---|
   | Riesgo con un parámetro, sin rutas | Transición sin origen hacia el elemento, dentro de su contexto |
   | `hasSubProgression` | Las transiciones hacia el hijo requieren al padre; el hijo termina cuando termina el padre |
   | `supersedes F` | Toda transición hacia E termina F |
   | Regla secuencial | Transición del paso i al paso i+1 con el riesgo de i+1; `hasDuration` es el tiempo de permanencia y compite con ella |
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
   | F6 | Dependencia de la historia (C5) |
   | F7 | Riesgos que dependen de la edad o del tiempo |
   | F8 | Dependencia del tiempo de permanencia |
   | F9 | Atributos individuales continuos (p. ej., HbA1c) |
   | F10 | Muerte como transición, con mortalidad absoluta |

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

## Fase 7: el árbol lee del grafo expandido

1. Haz que el generador de árboles construya los nodos a partir de `ProgressionGraph`, solo para las características de su perfil. Las conversiones (por ejemplo, de una tasa o una probabilidad con periodo a la probabilidad en la ventana de la hoja) se documentan en `docs/generadores/arbol.md` y en el Javadoc, no en `OSDi.ttl`.
2. Para cada caso nuevo, calcula a mano los valores esperados antes de implementar y muestra el cálculo. Para los riesgos que compiten (C2) y el parámetro "en otro caso" (C3), usa un subagente que no haya visto la implementación.

## Fase 8: el DES lee del grafo expandido

1. Haz que el DES programe un tiempo hasta el evento por cada transición activa desde el estado actual. Gana la primera, y al dispararse una se recalculan las activas. Documenta las conversiones en `docs/generadores/des.md`.
2. Actualiza las divergencias entre árbol y DES de `CLAUDE.md`. Ahora deben explicarse a partir de los perfiles.
3. Usa tests con semilla fija y tolerancias estadísticas, y compara con soluciones analíticas cuando las haya.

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
2. En `OSDi_test.ttl`, el par Severe/Normal incumple V2. El árbol ignora `supersedes`, así que sus resultados no deberían cambiar. Si cambia algún resultado del DES, para y explícalo.
3. Los ejemplos tienen copias publicadas en el repositorio de OSDi (`examples/` y `docs/<versión>/examples/`). Si cambia alguno, la copia de `jades-hta/examples/` se actualiza aquí y la publicada, en la fase 11.
4. Haz un commit por fichero.

## Fase 11: publicación de la 1.4

1. Quita la marca de borrador (`owl:versionInfo "1.4"`; `owl:versionIRI .../OSDi/1.4` y `owl:priorVersion .../1.3` ya están desde el borrador) y añade una nota de cambios en `docs/`. Prepara la publicación en el repositorio de OSDi (ontología y ejemplos) y, tras publicarla, registra la huella de la 1.4 en `PUBLISHED_SHA256`.
2. Actualiza `CLAUDE.md`: versión, semántica conceptual (C1–C12 y la expansión), convenciones de cada generador, perfiles y limitaciones.
3. Ejecuta la suite completa. No hagas push.