---
type: constitution
title: chess-software — Constitution
description: Mandatos académicos y principios verificables para el proyecto.
tags: [sdd, constitution]
timestamp: 2026-12-29T11:35:00Z
topic: sdd
version: v1.0.2
---

# chess-software — Constitution

> Version: v1.0.2 · Ratified: 2026-12-29 · Last amended: 2026-12-30
> Los requisitos imperativos proceden de `RAW/Documentos/proyecto_ajedrez.pdf` y
> `RAW/Documentos/guia_general_practicas.pdf`; no son recomendaciones.
> La guía de defensa se basa además en `RAW/Documentos/Defensa/Preguntas-reales-defensa-Ajedrez-y-Presencia.pdf`.
> El stack y el alcance de reglas son decisiones del estudiante: el enunciado no fija tecnologías y permite documentar un subconjunto de reglas. Los ejemplos que presenta como ideas propias opcionales no se convierten en mandatos; la lista de salas sí se eligió como aportación propia.

## 1. Stack canon

1. Por decisión del estudiante, el frontend usa HTML, CSS y JavaScript nativos; el backend usa Java 21, Javalin, Gson y SQLite JDBC. Un único `pom.xml` fija las versiones de dependencias y el nivel de compilación.
2. Maven Wrapper (`mvnw` y `mvnw.cmd`) es la única entrada de compilación. Un clon limpio no puede depender de Maven instalado globalmente.
3. Las versiones y la forma de ejecutar cada dependencia y cada aplicación se documentan en el README.

## 2. Mandatos de arquitectura y diseño del profesor

4. El producto está formado por dos aplicaciones coordinadas y ejecutables de forma independiente: un frontend con tablero visible e interacción de sala, y un backend que coordina jugadores/sesiones, salas y partidas.
5. El diagrama de arquitectura del sistema muestra, como mínimo, frontend, backend, base de datos y contratos de comunicación entre componentes.
6. El backend aplica arquitectura hexagonal: el dominio y los casos de uso forman el centro; los puertos de entrada exponen las operaciones de aplicación; los puertos de salida expresan sus dependencias; los adaptadores conectan transporte y persistencia. El modelo de partida no depende del transporte y los casos de uso no dependen de Javalin, HTTP, WebSocket ni sockets.
7. La persistencia solo se usa mediante un adaptador de salida que implementa un puerto definido por la aplicación. La configuración selecciona ese adaptador sin introducir SQLite en el dominio o los casos de uso.
8. El frontend aplica una separación hexagonal ligera: la UI es un adaptador de entrada; los casos de uso representan las interacciones; un puerto de servicio expresa la comunicación requerida; un adaptador HTTP/WebSocket/socket u otra alternativa documentada implementa ese puerto. La UI no accede a la base de datos ni construye directamente mensajes de red cuando puede delegar en el puerto.
9. El adaptador de comunicación del frontend se puede sustituir por un mock o doble de prueba sin modificar el caso de uso de interacción.
10. La arquitectura interna del frontend y del backend se explica con módulos, paquetes o clases reales en el README. No se crean capas adicionales que no ayuden a cumplir estos límites.

## 3. Mandatos funcionales del profesor

11. El frontend permite crear o seleccionar una sala y jugar en un tablero o reproducir una partida. Este proyecto ofrece juego entre dos personas y consulta del estado/histórico; la lista de salas abiertas es la aportación propia.
12. El backend permite crear salas, admitir a un segundo jugador, registrar movimientos y consultar el estado o histórico de una partida.
13. El modelo persistido identifica sala o partida, jugadores/sesiones, movimientos y fecha o estado; conserva el resultado cuando corresponde. La persistencia y el histórico sobreviven al reinicio del backend.
14. El frontend y el backend se comunican mediante HTTP, WebSocket, sockets u otra alternativa. El contrato concreto —rutas, eventos, mensajes, cuerpos JSON o protocolo— se documenta y se prueba.
15. La aplicación maneja, al menos, partida inexistente, movimiento inválido, usuario desconectado y datos incompletos sin dejar estado incoherente. El comportamiento de reconexión sigue la especificación aprobada.
16. La legalidad de movimientos se documenta y verifica según las Leyes del Ajedrez de la FIDE vigentes al momento de la entrega, sin reloj. Las tablas automáticas reconocidas por FIDE se detectan automáticamente y los jugadores pueden acordar tablas mediante una oferta aceptada. No se implementan reclamaciones de tablas por triple repetición o regla de cincuenta movimientos. El enunciado no exige motor completo ni IA; no se añade IA.
17. La configuración de puertos, base de datos y ejecución de ambas aplicaciones se documenta. No se usan rutas absolutas ni configuración fijada a la máquina del autor; las aplicaciones deben poder iniciarse y comprobarse desde una copia limpia del repositorio.

## 4. Quality bar y código explicable

18. Las reglas de juego y los casos de uso se desarrollan con pruebas primero. Las pruebas cubren las reglas FIDE incluidas en el alcance y sus fronteras; `./mvnw verify` debe pasar antes de dar una tarea por terminada (`mvnw.cmd verify` en Windows). No se exige porcentaje global de cobertura ni linter independiente en v1.0.2.
19. Todo el código fuente está en inglés: paquetes, identificadores, comentarios, pruebas y mensajes internos. El README, la explicación de defensa y los textos visibles al jugador están en español.
20. El código se explica por nombres y responsabilidades: cada clase y método tiene un propósito claro; no se usan abreviaturas opacas, comentarios que repiten la instrucción ni capas o abstracciones innecesarias. El estudiante puede explicar cada clase central con su responsabilidad, entrada, resultado y colaborador.
21. Las jugadas fuera de turno o ilegales se rechazan sin cambiar la posición ni el historial válido. Los errores visibles son claros, no revelan trazas internas y usan respuestas documentadas por el contrato de comunicación.

## 5. Repositorio y entregables obligatorios

22. La entrega es individual, se realiza una vez como proyecto —no como kata repetida— y no incluye vídeo explicativo. El repositorio público `chess-software` reside en la cuenta personal de GitHub del estudiante; la rama principal contiene la versión final.
23. El repositorio contiene el código fuente en `src/`, el `pom.xml`, `README.md`, un `.gitignore` adecuado para Java e IntelliJ IDEA, recursos pequeños imprescindibles y cualquier script SQL/dato mínimo necesario para reproducir la entrega. Los commits muestran avance real y distinguible.
24. No se versionan binarios, salidas de compilación ni temporales (`target`, `out`, `build`, `bin`, `.class`, `.jar`, `.war`, `.zip`, `.exe`, logs), credenciales, tokens, claves ni rutas personales. La base SQLite de ejecución queda fuera de Git.
25. El README de la raíz documenta objetivo; dependencias y JDK; compilación y ejecución; estructura y clases; arquitectura del sistema e interna de ambas aplicaciones; contratos; configuración y puertos; modelo de datos; mecanismo para conectar usuarios; idea propia y justificación; límites; verificación; capturas obligatorias del tablero, una sala y una partida o histórico.
26. La aportación propia visible y justificada es la lista de salas disponibles. No se atribuye como aportación propia una función que el enunciado ya considere parte del alcance base.

## 6. Seguridad, privacidad y decisiones

27. No se crean cuentas ni se guardan datos personales; se conservan solo alias temporales y los datos necesarios para consultar partidas. La lista pública muestra solo la información aprobada en la especificación.
28. Toda decisión significativa de requisitos, arquitectura o alcance se añade a `02-DOCS/wiki/sdd/decisions.md` con fecha, opciones consideradas y motivo.
29. La identidad Git configurada del estudiante sigue siendo la autora de los commits; no se suplanta esa identidad ni se crean commits sin petición. Los commits no incluirán coautoría de IA ni referencias a IA en la firma o los trailers.

## 7. Decisiones de calidad del proyecto

30. No se afirma conformidad WCAG ni se añade una certificación de accesibilidad a v1.0.2; la interfaz cumple todos los comportamientos observables de la especificación.
31. No se fija un presupuesto de rendimiento para esta entrega local; cualquier requisito de rendimiento que surja debe formularse y verificarse antes de implementarse.
32. El trabajo se integra directamente en `main`, con commits progresivos `feat:`, `fix:`, `test:` o `docs:`, sin emoji.

## Definition of Done — cumplimiento y defensa

- [ ] Repositorio público `chess-software`, compilable desde cero y sin artefactos, credenciales ni rutas personales prohibidas.
- [ ] Frontend y backend se ejecutan independientemente siguiendo el README; se muestran frontend, backend, base de datos y contrato en el diagrama.
- [ ] Dos sesiones crean/encuentran una sala, se unen, juegan varias jugadas y ven el estado compartido.
- [ ] Se comprueban legalidad FIDE, turnos, estados finales, tablas automáticas y oferta/aceptación/rechazo acordado; las reclamaciones de triple repetición y cincuenta movimientos quedan fuera; los movimientos inválidos no alteran el estado.
- [ ] Se registra y consulta el histórico; tras reiniciar el backend siguen disponibles partidas y movimientos.
- [ ] Se prueba una desconexión y la reanudación; se documentan partida inexistente y datos incompletos.
- [ ] Al menos un adaptador se sustituye por un doble de prueba o se demuestra cómo se haría sin cambiar el caso de uso.
- [ ] La lista pública de salas funciona y su aportación propia está justificada en el README.
- [ ] El README contiene todos los elementos del principio 25 y capturas/evidencia de comunicación y persistencia.
- [ ] El código y sus comentarios están en inglés; el estudiante puede trazar y explicar una jugada, cada responsabilidad clave, los puertos/adaptadores y cómo cambiar SQLite sin cambiar los casos de uso.
- [ ] El historial Git muestra creación, implementación, verificación, refactorización y documentación mediante commits progresivos.

## Prioridad de evaluación fijada por el profesor

| Criterio | Peso |
|---|---:|
| Cumplimiento funcional | 25 % |
| Arquitectura de sistema y hexagonal | 25 % |
| Persistencia y trazabilidad | 15 % |
| Aportación propia | 15 % |
| README | 15 % |
| Verificación | 5 % |

## Amendment log

| Date | Version | Change | Why |
|---|---|---|---|
| 2026-12-29 | draft | Borrador ampliado con los mandatos del enunciado, decisiones del estudiante y preparación de defensa. | Asegurar que arquitectura, diseño, entrega y evaluación se tratan como obligaciones. |
| 2026-12-29 | v1.0.0 | Ratificación inicial por el estudiante. | Aplicar los mandatos del proyecto y las decisiones acordadas. |
| 2026-12-30 | v1.0.1 | Se acota el alcance de tablas a tablas automáticas FIDE y acuerdo de tablas por oferta aceptada; se excluyen reclamaciones por triple repetición y regla de cincuenta movimientos. | Decisión expresa del estudiante para mantener un alcance implementable y defendible. |
| 2026-12-30 | v1.0.2 | Se prohíbe añadir coautoría de IA o referencias a IA en firmas y trailers de commits. | El estudiante establece que la autoría Git de sus commits debe permanecer exclusivamente suya. |
