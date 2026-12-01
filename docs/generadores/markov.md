# Generación de modelos de Markov en JaDES

JaDES todavía no genera modelos de Markov. Este documento solo recoge el perfil de capacidades previsto, para que el analizador de adecuación (fase 6 de [plan_OSDi_1.4_transiciones.md](../plan_OSDi_1.4_transiciones.md)) pueda compararlo con los del árbol y el DES. Los supuestos comunes están en [comun.md](comun.md).

## Perfil de capacidades

Confirmado en la fase 6 de [plan_OSDi_1.4_transiciones.md](../plan_OSDi_1.4_transiciones.md) (apartado 6.1, donde se define cuándo está presente cada característica). Está declarado en código en `GeneratorProfile`, que el analizador de adecuación (`AdequacyAnalyzer`) usa para dar su veredicto; si cambia, hay que cambiar los dos. Es solo informativo: JaDES no tiene generador de Markov, pero el analizador da su veredicto como orientación.

| Id | Característica | Markov |
|---|---|---|
| F1 | Heterogeneidad inicial (alternativas, proporciones) | Soporta |
| F2 | Riesgos que compiten | Soporta (por ciclo) |
| F3 | Transiciones encadenadas (con origen) | Soporta |
| F4 | Transiciones hacia atrás o ciclos | Soporta |
| F5 | Eventos agudos recurrentes (frecuencia) | Aproxima (probabilidad por ciclo) |
| F6 | Dependencia de la historia | Aproxima (estados túnel, con explosión de estados) |
| F7 | Riesgos que dependen de la edad o del tiempo | Soporta (tablas por ciclo) |
| F8 | Dependencia del tiempo de permanencia | Aproxima (estados túnel) |
| F9 | Atributos individuales continuos | Aproxima (valores medios de la cohorte) |
| F10 | Muerte como transición, con mortalidad absoluta | Soporta |
