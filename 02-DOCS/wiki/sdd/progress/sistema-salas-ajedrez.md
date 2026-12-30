---
type: progress
title: Progreso de implementación — Sistema de salas de ajedrez
description: Evidencia por tarea de la implementación del sistema.
tags: [sdd, progress, chess]
topic: sdd
slug: sistema-salas-ajedrez
---

# Progreso de implementación — Sistema de salas de ajedrez

## T001 — 2026-12-30

- status: complete
- red: `./mvnw -q -Dtest=ProjectBootstrapTest test` falló con dos aserciones: todavía no existían la clase compilada del backend ni `frontend/index.html`.
- green: la misma prueba pasó después de añadir el entry point y la página estática.
- verify: `./mvnw clean verify` pasó; ejecutó dos pruebas desde cero y compiló con `--release 21`.
- risk: RSC tier 1; tres rondas de revisión ejecutadas para resolver los hallazgos del wrapper.
- review: riesgo RSC tier 1. La ronda 2 encontró dos fallos del wrapper 3.3.2 (rutas con espacios y patrón invertido de `MVNW_REPOURL`); regenerar con Wrapper 3.4.0 los corrige. La ronda 3 encontró el caso de apóstrofo en la ruta Windows; el estudiante aprobó hacer el commit sin corregir ese caso, registrado en decisiones.
- controls: wrapper `only-script`, `mvnw.cmd`, `.gitignore` y exclusión de binarios verificados; auditoría de seguridad no ejecutada porque T001 no añade manejo de entradas ni datos.
- traceability: AC1, AC17.
- environment: el host solo dispone de JDK 27; la compilación objetivo Java 21 pasó, pero no se ejecutó sobre un runtime JDK 21. `mvnw.cmd` no pudo ejecutarse en Windows.
- commit: `b8f2c8e` (`feat: bootstrap chess project`); no incluye automatización local del harness ni trailers de coautoría.

## T002 — 2026-12-30

- status: complete
- red: `./mvnw -Dtest=BoardPositionTest test` falló con cuatro aserciones sobre posición inicial, transición, casilla vacía y límites de coordenadas.
- green: la prueba focalizada pasó con cinco tests después de implementar el modelo inicial.
- triangulation: la revisión pidió comprobar una segunda jugada; el test encadena una jugada negra y verifica que el turno vuelva a blancas. Una mutación que siempre devolvía `BLACK` hizo fallar el test, y el código restaurado pasa.
- risk: RSC tier 1.
- review: ronda 1 encontró un hueco de cobertura de alternancia; se corrigió. Ronda 2: APPROVE.
- controls: `./mvnw clean verify` pasó con siete tests en total; `git diff --check` pasó.
- decision: tablero representado como `Map<Square, Piece>` inmutable; `Square` usa columnas `a`–`h` y filas `1`–`8`.
- traceability: AC4.
- commit: `feat: model chess board position`; sin trailers de coautoría.
- files: `src/main/java/es/ulpgc/is2/chess/domain/`, `src/test/java/es/ulpgc/is2/chess/domain/BoardPositionTest.java`.

## T003 — 2026-12-30

- status: complete
- red: `./mvnw -Dtest=ChessRulesTest test` ejecutó 23 pruebas contra el validador provisional y produjo 19 fallos de aserción esperados; la lógica provisional rechazaba todo.
- green: después de implementar las reglas básicas, la suite focalizada pasó con 28 pruebas. La revisión añadió el rechazo explícito a capturar al rey rival y una prueba que lo verifica.
- triangulation: se comprueban movimientos de todas las piezas, sentidos de ambos colores, captura, caminos bloqueados, errores de turno/origen/destino, captura ilegal del rey y estado original tras rechazo.
- files: `src/main/java/es/ulpgc/is2/chess/domain/ChessRules.java`, `MoveValidation.java`, `LegalMove.java`, `IllegalMove.java`, `IllegalMoveReason.java`; `src/test/java/es/ulpgc/is2/chess/domain/ChessRulesTest.java`.
- risk: nivel 1 según la tabla del plan. No se pudo ejecutar el cálculo automatizado porque el comando `rsc` no está disponible en este entorno.
- review: revisión manual del cambio; detectó que el primer diseño permitía capturar al rey. Se añadió el rechazo explícito. No quedan hallazgos pendientes en el alcance revisado.
- controls: `./mvnw clean verify` pasó con 35 tests (28 de T003, cinco de T002 y dos de bootstrap); `git diff --check` pasó.
- traceability: AC4, AC5.
- commit: `feat: validate basic chess piece movement`; identificador en el historial Git.

## T004 — 2026-12-30

- status: complete
- red: `./mvnw -Dtest=KingSafetyTest test` no pudo compilar antes de implementar `isInCheck` y `MOVE_LEAVES_KING_IN_CHECK`, que eran los contratos pendientes.
- green: después de implementarlos, la suite focalizada pasó con 14 pruebas.
- triangulation: cubre ataques de las seis clases de piezas, casillas de ataque de peón, blancas/negras, respuestas legales al jaque, rey expuesto, pieza clavada y ataque de pieza clavada.
- files: `src/main/java/es/ulpgc/is2/chess/domain/ChessRules.java`, `IllegalMoveReason.java`; `src/test/java/es/ulpgc/is2/chess/domain/KingSafetyTest.java`.
- risk: nivel 1 según la tabla del plan; `rsc` no está disponible para el cálculo automatizado.
- review: revisión manual del dominio; se añadieron pruebas de ataques hechos por piezas clavadas y seguridad del rey de ambos colores. Sin hallazgos pendientes.
- controls: `./mvnw clean verify` pasó con 49 pruebas; `git diff --check` pasó.
- traceability: AC5, AC7.
- commit: `feat: prevent moves that leave king in check`; identificador en el historial Git.

## T005 — 2026-12-30

- status: complete
- red: la primera ejecución de `./mvnw -Dtest=SpecialMovesTest test` falló al compilar porque no existían los permisos de enroque, la casilla objetivo al paso ni la elección de promoción.
- green: después de implementar reglas y estado, la suite focalizada pasó con 23 pruebas.
- triangulation: los casos cubren enroque blanco/negro por ambos lados y sus restricciones, derechos revocados por mover/capturar torres, captura al paso para ambos colores y sus límites, y promoción blanca/negra con todas las elecciones legales y casos inválidos.
- files: `BoardPosition.java`, `ChessRules.java`, `Move.java`, `CastleSide.java`, `CastlingRight.java`, `IllegalMoveReason.java`; `SpecialMovesTest.java`.
- risk: nivel 1 según la tabla del plan; `rsc` no está disponible para el cálculo automatizado.
- review: revisión manual del estado de derechos, expiración al paso, aplicación de capturas y validación del rey después de movimientos especiales; sin hallazgos pendientes.
- controls: `./mvnw clean verify` pasó con 72 pruebas; `git diff --check` pasó.
- traceability: AC6.
- commit: `feat: implement special chess moves`; identificador en el historial Git.

## T006 — 2026-12-30

- status: complete
- red: `./mvnw -Dtest=GameOutcomeTest test` falló al compilar porque no existían `MoveRecord`, `GameOutcome` ni sus tipos de resultado/causa.
- green: después de implementar el contrato y la lógica, la suite focalizada pasó con 22 pruebas.
- triangulation: incluye mate blanco/negro, ahogado, material muerto/no muerto, cinco apariciones, diferencias de turno/derechos/captura al paso, límite 149/150, reinicios del contador y precedencia mate/75.
- files: `BoardPosition.java`, `ChessRules.java`, `MoveRecord.java`, `PositionKey.java`, `GameOutcome.java`, `GameStatus.java`, `GameResult.java`, `GameOutcomeCause.java`; `GameOutcomeTest.java`.
- risk: nivel 1 según la tabla del plan; `rsc` no está disponible para el cálculo automatizado.
- review: se corrigió el conteo del estado actual en repetición cuando la oportunidad de captura al paso no es legal. La revisión final también descartó declarar muerta una posición de dos caballos contra rey solo: aunque no se pueda forzar mate, sí es posible si el defensor coopera.
- controls: `./mvnw clean verify` pasó con 94 pruebas; `git diff --check` pasó.
- traceability: AC7, AC9.
- commits: `feat: detect automatic chess game outcomes`; corrección posterior `fix: preserve possible knight mates`.

## T007 — 2026-12-30

- status: complete
- red: `./mvnw -Dtest=RoomServiceTest test` falló en compilación al no existir todavía el caso de uso, el agregado de sala, el puerto de repositorio ni los resultados.
- green: `./mvnw -Dtest=RoomServiceTest test` pasó con nueve pruebas.
- triangulation: crea, lista y une; verifica alias de 1–32 puntos de código Unicode, normalización del código, asignación blanca/negra, error de código inválido/inexistente/sala llena, colisiones y una carrera por la última plaza.
- files: `src/main/java/es/ulpgc/is2/chess/application/` (`RoomService`, `RoomRepository`, resultados, generador de ids); `domain/Room.java`, `RoomPlayer.java`, `RoomStatus.java`; `src/test/java/es/ulpgc/is2/chess/application/RoomServiceTest.java`.
- risk: nivel 1 según la tabla del plan; `rsc` no está disponible para el cálculo automatizado.
- review: el agregado es inmutable; la sustitución del agregado exige que no haya cambiado desde su lectura para no sobrescribir una unión concurrente. La lista pública no expone tokens.
- controls: `./mvnw clean verify` pasó con 103 pruebas; `git diff --check` pasó.
- traceability: AC2, AC3, AC12, AC13, AC14.
- commit: `feat: create and join chess rooms`.

## T008 — 2026-12-30

- status: complete
- red: `./mvnw -Dtest=MoveServiceTest,DrawOfferTest test` falló al compilar: no existían las operaciones de jugada/oferta, el estado de sala ni el resultado de tablas por acuerdo.
- green: `./mvnw -Dtest=RoomServiceTest,MoveServiceTest,DrawOfferTest test` pasó con 23 pruebas.
- triangulation: 6 pruebas de movimiento y 8 de oferta cubren legalidad/turno, no mutación ante rechazo, mate, actualización concurrente, aceptar/rechazar, destinatario, oferta persistente tras mover el oferente y limpieza al mover el destinatario.
- files: `Room.java`, `RoomStatus.java`, `DrawResponse.java`, `GameOutcomeCause.java`; `RoomService.java`, `RoomState.java`, `RoomOperationResult.java` y resultados de error; `MoveServiceTest.java`, `DrawOfferTest.java`, `RoomServiceFixture.java`.
- risk: nivel 1 según la tabla del plan; `rsc` no está disponible para el cálculo automatizado.
- review: el estado de tablero, historial, resultado y oferta se sustituye como agregado; el servicio reintenta tras conflicto CAS y revalida el turno. No se incluyen tokens en `RoomState`.
- controls: `./mvnw clean verify` pasó con 117 pruebas; `git diff --check` pasó.
- traceability: AC4, AC5, AC9.
- commit: `feat: record moves and handle draw offers`.

## T009 — 2026-12-30

- status: complete
- red: `./mvnw -Dtest=SessionTest test` falló al compilar porque no existían la consulta de estado, el heartbeat, la clasificación de presencia ni la inyección de reloj.
- green: `./mvnw -Dtest=SessionTest,RoomServiceTest,MoveServiceTest,DrawOfferTest test` pasó con 30 pruebas: siete de sesión, nueve de salas, seis de movimientos y ocho de ofertas.
- triangulation: reloj controlado comprueba ONLINE antes de 10 s y DISCONNECTED en el límite; diez heartbeats a intervalo de un segundo; reanudación del mismo token tras 60 s; integridad de partida al latir; sala WAITING sin rival; ocultar/restaurar anfitrión en la lista pública; sala/sesión inexistente.
- files: `RoomPlayer.java`, `Room.java`, `RoomService.java`, `RoomState.java`, `RoomOperationResult.java`, `PlayerPresence.java`, `PresenceUpdated.java`; `SessionTest.java` y `RoomServiceFixture.java`.
- risk: nivel 1 según la tabla del plan; `rsc` no está disponible para el cálculo automatizado.
- review: desconexión solo es informativa; no elimina sala, token ni partida. El `Clock` se inyecta para evitar esperas en pruebas. La actualización del latido usa la comparación de agregado existente para no sobrescribir cambios concurrentes.
- controls: `./mvnw clean verify` pasó con 124 pruebas; `git diff --check` pasó.
- traceability: AC8, AC12, AC13.
- commit: `feat: track player presence and resume sessions`.

## T010 — 2026-12-30

- status: complete
- red: la primera ejecución de `./mvnw -Dtest=SqliteRoomRepositoryTest test` no pudo compilar porque aún no existía `SqliteRoomRepository`; al integrar el codec también se ajustó el acceso a tipos del dominio entre paquetes.
- green: la prueba focalizada pasó con 9 pruebas usando una base SQLite temporal real.
- triangulation: se cubren reinicio con sala y partida activas, oferta pendiente y acuerdo aceptado, histórico, piezas y estado especial de la posición, orden de listado, código único, CAS frente a escrituras obsoletas, contenido corrupto y errores al crear el directorio.
- files: `src/main/java/es/ulpgc/is2/chess/infrastructure/SqliteRoomRepository.java`, `RoomJsonCodec.java`, `RoomRepositoryException.java`; ampliación de `BoardPosition.java` y visibilidad de `CastlingRight.java`; `src/test/java/es/ulpgc/is2/chess/infrastructure/SqliteRoomRepositoryTest.java`.
- risk: nivel 1 según la tabla del plan.
- review: revisión manual del límite de persistencia, orden canónico del JSON para CAS, reconstrucción del agregado y propagación explícita de errores. Sin hallazgos pendientes dentro del alcance.
- controls: `./mvnw -Dtest=SqliteRoomRepositoryTest test` pasó con 9 pruebas; `./mvnw clean verify` pasó con 133 pruebas compilando con `--release 21`; `git diff --check` pasó después de actualizar esta documentación.
- decision: un agregado completo por fila JSON; una sentencia SQL inserta o reemplaza atómicamente el estado entero. `replaceIfUnchanged` compara el payload previo en SQL para no sobrescribir una actualización concurrente.
- traceability: AC9, AC10.
- commit: `feat: persist chess rooms in SQLite`.

## T011 — 2026-12-30

- status: complete
- red: la primera ejecución de `./mvnw -Dtest=RoomHttpContractTest test` falló al compilar porque todavía no existía `RoomHttpApi`.
- green: la prueba focalizada pasó con 7 pruebas de contrato HTTP sobre un servidor Javalin real y una base SQLite temporal.
- triangulation: se cubren creación/listado/unión, sala llena, estado esperando y en juego, errores JSON, autenticación de sesión, movimiento ilegal sin mutación, turno incorrecto, oferta y respuesta de tablas, resultado por acuerdo, heartbeat, ruta desconocida y CORS/preflight.
- files: `src/main/java/es/ulpgc/is2/chess/infrastructure/http/RoomHttpApi.java`, `ChessApplication.java`, `application/RoomState.java`; `src/test/java/es/ulpgc/is2/chess/infrastructure/http/RoomHttpContractTest.java`.
- risk: nivel 1 según la tabla del plan.
- review: 0 hallazgos: 0 bloqueantes, 0 sugerencias. Revisión manual de los estados HTTP, errores JSON españoles, validación estricta, CORS limitado y ausencia de tokens en el estado/errores.
- controls: `./mvnw -Dtest=RoomHttpContractTest test` pasó con 7 pruebas; `./mvnw clean verify` pasó con 140 pruebas, sin fallos; `git diff --cached --check` pasó tras actualizar y preparar los cambios de documentación.
- decision: las sesiones usan `Authorization: Bearer <playerSessionId>`; solo `http://localhost:8000` puede acceder desde navegador. La consulta del histórico se pospone a T015 según indicación del estudiante.
- traceability: AC2, AC3, AC5, AC8, AC9, AC12, AC13, AC14, AC15.
- commit: `feat: expose room REST API`.

## T012 — 2026-12-30

- status: complete
- red: `node --test frontend/test/room-use-cases.test.mjs` falló al importar `FakeRoomServicePort`, que todavía no existía.
- green: la suite Node pasó con 5 pruebas para sustitución del puerto, peticiones HTTP, cabecera de sesión, rutas, cuerpos y errores.
- triangulation: el mismo `RoomUseCases` trabajó con `FakeRoomServicePort` y `HttpRoomServiceAdapter`; se comprobó que el fake no llama `fetch` y que un doble estructural también se puede inyectar.
- integration: con Javalin real iniciado por `./mvnw exec:java`, `CHESS_API_URL=http://localhost:8080 node frontend/test/room-service-backend.integration.mjs` creó una sala, listó, unió, consultó estado y envió una jugada. Se retiró la base `data/chess.db` recién creada para la prueba.
- files: `frontend/src/application/RoomServicePort.js`, `RoomUseCases.js`, `frontend/src/infrastructure/HttpRoomServiceAdapter.js`, `frontend/src/testing/FakeRoomServicePort.js`; pruebas en `frontend/test/room-use-cases.test.mjs` y `room-service-backend.integration.mjs`.
- risk: nivel 1 según la tabla del plan.
- review: la UI no importa `fetch` ni construye rutas; los tokens se envían solo como Authorization; la API Java y el dominio permanecen independientes del frontend.
- controls: 5 pruebas nativas Node pasaron; integración del adaptador con el backend real pasó; `./mvnw clean verify` pasó con 140 pruebas Java; `git diff --check` pasó después de actualizar la documentación.
- decision: no añadir framework ni runner de terceros; usar módulos JavaScript nativos y `node:test`. Los módulos fuente usan `.js` con `"type": "module"` en `frontend/package.json` para que `jwebserver` los sirva con un tipo MIME aceptado; los tests conservan `.mjs`. `getGameHistory` queda en la forma del puerto/adaptador, pero su respuesta funcional se habilita con la ruta de T015.
- traceability: Constitución §2.8–2.9.
- commit: `feat: separate frontend service port and adapters`.

## T013 — 2026-12-30

- status: complete
- red: las pruebas iniciales de dos sesiones fallaron porque el fake anterior solo devolvía respuestas estáticas y no compartía el estado de salas.
- green: `node --test frontend/test/*.test.mjs` pasó con 7 pruebas, incluidas las 5 de T012 y las 2 nuevas del fake multi-sesión.
- implementation: se añadió una página española con lobby, selección explícita de sala, tablero, estado y acciones de tablas. `RoomPage` coordina la UI con `RoomUseCases`; `main.js` la compone con el fake.
- fake: `FakeRoomServicePort` comparte salas mediante `localStorage`, mientras cada página conserva su sesión con `sessionStorage`. Se cubren creación, listado, unión, movimiento de demostración y oferta/rechazo/aceptación de tablas.
- integration: dos páginas abiertas con `jwebserver -d frontend -p 8000` crearon y seleccionaron la misma sala; se verificaron tablero, lado asignado, una jugada que actualiza la posición y el turno, rechazo que conserva la partida activa, aceptación que termina por acuerdo y error visible por alias vacío.
- compatibility: el navegador rechazaba módulos `.mjs` servidos por `jwebserver` con tipo MIME genérico. Se renombraron módulos fuente a `.js`, se configuró `"type": "module"` y se comprobó `text/javascript` para los recursos consultados.
- files: `frontend/index.html`, `frontend/styles.css`, `frontend/package.json`, `frontend/src/application/RoomPage.js`, `frontend/src/main.js`, `frontend/src/testing/FakeRoomServicePort.js`, `frontend/test/fake-room-service-port.test.mjs`; también se actualizaron los imports y extensiones de los módulos fuente de T012.
- risk: nivel 1 según la tabla del plan; el modo visual todavía usa solo datos de demostración.
- review: inserción de alias y mensajes con `textContent`; los controles de tablas dependen de estado de partida y oferta; la UI no importa ni usa el adaptador HTTP en esta tarea.
- controls: 7 pruebas Node, `node --check` de los tres módulos principales, `./mvnw clean verify` con 140 pruebas Java y `git diff --check` pasaron; validación manual en dos sesiones cubrió crear/listar/unirse, movimiento de demostración, rechazo/aceptación de tablas y error visible.
- decision: no instalar framework ni runner de terceros; mantener la interfaz nativa y postergar conexión HTTP, polling y heartbeat para T014.
- traceability: AC2, AC3, AC9, AC11, AC12, AC13, AC14.
- commit: `feat: build demo chess room UI`.

## T014 — 2026-12-30

- status: complete
- red: en el navegador, la implementación inicial produjo `Illegal invocation`: `fetch` y los temporizadores almacenados se invocaban con el adaptador/poller como receptor y no con `globalThis`.
- green: se pasó el receptor global explícitamente; las pruebas de regresión del adaptador HTTP y `RoomPoller` pasan.
- implementation: `main.js` compone la UI con `HttpRoomServiceAdapter`; el lobby ofrece unión por lista o código; la vista real consume el estado del backend.
- polling: nuevo `RoomPoller` programa ciclos de 1000 ms sin solapar; cada ciclo envía heartbeat y consulta el estado. Informa errores a la UI, reintenta después del intervalo y se detiene al finalizar la partida o descargar la página.
- integration: `CHESS_API_URL=http://localhost:8080 node frontend/test/room-service-backend.integration.mjs` pasó con dos sesiones API; comprobó estado compartido, presencia, oferta/rechazo, movimiento y aceptación de tablas por acuerdo.
- browser: dos páginas con frontend en `localhost:8000` y backend en `localhost:8080` probaron unión desde la lista y por código; el rival vio la oferta de tablas, el rechazo mantuvo la partida activa, la jugada `e2`–`e4` se sincronizó en el siguiente poll y la aceptación terminó la partida en ambas páginas.
- files: `frontend/src/application/RoomPoller.js`, actualización de `RoomPage.js`, `main.js`, `HttpRoomServiceAdapter.js`, `frontend/index.html`, `frontend/styles.css`; pruebas en `room-poller.test.mjs`, `room-use-cases.test.mjs` y ampliación de `room-service-backend.integration.mjs`.
- risk: nivel 1 según la tabla del plan; el estado del rival se consulta cada segundo y no se usan WebSockets.
- review: el token de sesión viaja por `Authorization`; errores de API y polling se muestran; el ciclo no se solapa y para ante fin de partida/pagehide.
- controls: 11 pruebas Node y `node --check` pasaron; la integración contra Javalin y la prueba manual real de dos páginas pasaron; `./mvnw clean verify` y `git diff --check` pasaron en la verificación final.
- decision: usar polling de un segundo según el plan, mantener el fake para pruebas, y permitir ambas formas de unión (sala listada y código). El historial queda para T015.
- traceability: AC4, AC8, AC9, AC11, AC12, AC14.
- commit: `feat: connect frontend to chess API`.

## T015 — 2026-12-30

- status: complete
- red: la prueba de contrato HTTP creó una partida, realizó jugadas y la finalizó; falló con `404` al consultar el histórico porque la ruta aún no estaba registrada.
- implementation: `GET /api/games/{gameId}/history` busca por `gameId`, autoriza a cualquiera de los dos jugadores y devuelve jugadores sin tokens, jugadas ordenadas, estado, resultado, causa y marcas temporales. Las respuestas de error distinguen `400 bad_request`, `403 invalid_session` y `404 game_not_found`; GET no altera el estado.
- timestamps: el agregado registra fecha de creación y fecha de finalización tanto al terminar por una jugada como por acuerdo. SQLite conserva ambas. Los datos anteriores a este cambio quedan sin fecha y la API los presenta como `null`.
- frontend: tras finalizar, aparece «Ver histórico»; el panel presenta jugadores, resultado/cause, fechas localizadas y jugadas. El fake comparte el mismo esquema y sus pruebas verifican que no filtra sesiones.
- integration: `CHESS_API_URL=http://127.0.0.1:8080 node frontend/test/room-service-backend.integration.mjs` pasó contra un servidor aislado con SQLite temporal. Comprobó la jugada `e2`–`e4`, tablas por acuerdo, el esquema completo y el acceso de ambas sesiones.
- browser: dos páginas reales crearon y unieron una sala; el rival propuso tablas y el anfitrión las aceptó. «Ver histórico» mostró ambos jugadores, «Tablas por acuerdo» y fechas de creación y finalización.
- files: `GameHistory.java`, `GameNotFound.java`, cambios en `RoomService`, `RoomRepository`, `Room`, `RoomJsonCodec` y `RoomHttpApi`; UI en `RoomPage.js`, `index.html` y `styles.css`; pruebas ampliadas en los tests Java, `fake-room-service-port.test.mjs` y `room-service-backend.integration.mjs`.
- controls: `./mvnw clean verify` pasó con 141 pruebas Java; `node --test frontend/test/*.test.mjs` pasó con 12 pruebas; los `node --check` de los módulos cambiados y el script de integración, además de `git diff --check`, pasaron.
- review: las fechas ausentes no se sustituyen por valores inventados; se comprueba la fecha de finalización en acuerdo y jaque mate; la UI usa `textContent` para nombres, evita mostrar tokens y descarta respuestas de histórico tardías si ya se cambió de sala.
- decision: definir `timestamps` como `{ createdAt, finishedAt }` ISO-8601; permitir `null` únicamente cuando no hay fecha registrada o la partida aún no ha terminado. No se implementa una lista histórica por usuario, fuera del alcance de T015.
- traceability: AC9, AC10, AC11, AC15.
- commit: `feat: add game history endpoint and UI`.

## Pausa del plan — Versiones 0.1.0 y 0.2.0

- scope: el estudiante pausó el plan tras T015 y aprobó un rediseño del lobby, tablero y consulta de partidas; T016–T018 permanecen pendientes.
- versioning: Maven y frontend usan la misma versión. La versión inicial `0.1.0` se publicó con la etiqueta Git `v0.1.0`; el rediseño se entrega como `0.2.0` con etiqueta `v0.2.0`. El formato de commits y el significado de los incrementos se registran en las decisiones.
- lobby: primero se solicita el alias; después se distinguen crear sala, elegir una sala abierta, unirse con código y consultar partidas. Al entrar en una sala se oculta el lobby; se puede volver y reabrir salas guardadas en el navegador.
- board: se orienta hacia el lado de cada jugador, diferencia el turno propio del rival y muestra únicamente destinos legales calculados por el backend. Si hay promoción, el jugador elige la pieza. Las casillas se mantuvieron cuadradas en la comprobación real de escritorio y móvil.
- history: las salas propias se recuerdan en el almacenamiento local del navegador, junto con la sesión necesaria para reabrirlas. Si el almacenamiento falla o está dañado, se muestra un aviso y no se sobrescriben los datos ilegibles. Un histórico finalizado también se puede consultar sin sesión usando el código de sala; el estudiante acepta que quien lo conozca o adivine pueda ver alias y jugadas.
- backend: `GET /api/rooms/{roomCode}/legal-moves?from={square}` requiere sesión y turno; `GET /api/games/by-room/{roomCode}/history` solo permite consultar partidas finalizadas y devuelve `409 game_not_finished` durante una partida. Ambas son consultas sin mutación.
- tests: `./mvnw clean verify` pasó con 147 pruebas Java; `node --test frontend/test/*.test.mjs` pasó con 26 pruebas. La integración con backend real comprobó movimientos legales, error fuera de turno, histórico no disponible antes de finalizar y consulta por código al terminar.
- browser: en dos páginas se crearon y unieron salas, se comprobó la orientación de negras (`h1` arriba a la izquierda), se resaltaron `e3` y `e4` para el peón de `e2`, se jugó `e2`–`e4`, se aceptaron tablas y se consultó el histórico por código. La diferencia máxima de anchura y altura de las casillas fue inferior a 0,02 píxeles en escritorio y cero en la vista móvil comprobada.
- limitation: las partidas anteriores que el navegador no hubiera guardado no aparecerán automáticamente en «mis partidas»; se pueden consultar mediante su código de sala mientras sigan almacenadas en el servidor.
- next: retomar T016 cuando el estudiante lo indique.
