---
type: plan
title: Plan — Sistema de salas para jugar al ajedrez
description: Arquitectura, contratos, datos, pruebas y secuencia técnica del sistema de salas.
tags: [sdd, plan, chess]
timestamp: 2026-12-29T11:40:00Z
topic: sdd
slug: sistema-salas-ajedrez
status: approved
---

# Plan — Sistema de salas para jugar al ajedrez

> Spec: [../specs/sistema-salas-ajedrez.md](../specs/sistema-salas-ajedrez.md) · Constitution: [../constitution.md](../constitution.md) · Status: approved
> Last updated: 2026-12-30

## 0. Global Constraints

- **Stack:** “Por decisión del estudiante, el frontend usa HTML, CSS y JavaScript nativos; el backend usa Java 21, Javalin, Gson y SQLite JDBC. Un único `pom.xml` fija las versiones de dependencias y el nivel de compilación.” (Constitution §1.1)
- **Build:** “Maven Wrapper (`mvnw` y `mvnw.cmd`) es la única entrada de compilación. Un clon limpio no puede depender de Maven instalado globalmente.” (Constitution §1.2)
- **Prueba:** “Las reglas de juego y los casos de uso se desarrollan con pruebas primero. Las pruebas cubren las reglas FIDE incluidas en el alcance y sus fronteras; `./mvnw verify` debe pasar antes de dar una tarea por terminada (`mvnw.cmd verify` en Windows). No se exige porcentaje global de cobertura ni linter independiente en v1.0.1.” (Constitution §4.18)
- **Aplicaciones:** “El producto está formado por dos aplicaciones coordinadas y ejecutables de forma independiente: un frontend con tablero visible e interacción de sala, y un backend que coordina jugadores/sesiones, salas y partidas.” (Constitution §2.4)
- **Backend:** “El backend aplica arquitectura hexagonal: el dominio y los casos de uso forman el centro; los puertos de entrada exponen las operaciones de aplicación; los puertos de salida expresan sus dependencias; los adaptadores conectan transporte y persistencia. El modelo de partida no depende del transporte y los casos de uso no dependen de Javalin, HTTP, WebSocket ni sockets.” (Constitution §2.6)
- **Persistencia:** “La persistencia solo se usa mediante un adaptador de salida que implementa un puerto definido por la aplicación. La configuración selecciona ese adaptador sin introducir SQLite en el dominio o los casos de uso.” (Constitution §2.7)
- **Frontend:** “El frontend aplica una separación hexagonal ligera: la UI es un adaptador de entrada; los casos de uso representan las interacciones; un puerto de servicio expresa la comunicación requerida; un adaptador HTTP/WebSocket/socket u otra alternativa documentada implementa ese puerto. La UI no accede a la base de datos ni construye directamente mensajes de red cuando puede delegar en el puerto.” (Constitution §2.8)
- **Sustitución:** “El adaptador de comunicación del frontend se puede sustituir por un mock o doble de prueba sin modificar el caso de uso de interacción.” (Constitution §2.9)
- **Reglas:** “La legalidad de movimientos se documenta y verifica según las Leyes del Ajedrez de la FIDE vigentes al momento de la entrega, sin reloj. Las tablas automáticas reconocidas por FIDE se detectan automáticamente y los jugadores pueden acordar tablas mediante una oferta aceptada. No se implementan reclamaciones de tablas por triple repetición o regla de cincuenta movimientos. El enunciado no exige motor completo ni IA; no se añade IA.” (Constitution §3.16)
- **Errores:** “Las jugadas fuera de turno o ilegales se rechazan sin cambiar la posición ni el historial válido. Los errores visibles son claros, no revelan trazas internas y usan respuestas documentadas por el contrato de comunicación.” (Constitution §4.21)
- **Idioma:** “Todo el código fuente está en inglés: paquetes, identificadores, comentarios, pruebas y mensajes internos. El README, la explicación de defensa y los textos visibles al jugador están en español.” (Constitution §4.19)
- **Legibilidad:** “El código se explica por nombres y responsabilidades: cada clase y método tiene un propósito claro; no se usan abreviaturas opacas, comentarios que repiten la instrucción ni capas o abstracciones innecesarias. El estudiante puede explicar cada clase central con su responsabilidad, entrada, resultado y colaborador.” (Constitution §4.20)
- **Repositorio:** “La entrega es individual, se realiza una vez como proyecto —no como kata repetida— y no incluye vídeo explicativo. El repositorio público `chess-software` reside en la cuenta personal de GitHub del estudiante; la rama principal contiene la versión final.” (Constitution §5.22)
- **Commits:** “El trabajo se integra directamente en `main`, con commits progresivos `feat:`, `fix:`, `test:` o `docs:`, sin emoji.” Los commits no añaden coautoría de IA ni referencias a IA en firmas o trailers. (Constitution §6.29, §7.32)
- **Archivos:** “No se versionan binarios, salidas de compilación ni temporales (`target`, `out`, `build`, `bin`, `.class`, `.jar`, `.war`, `.zip`, `.exe`, logs), credenciales, tokens, claves ni rutas personales. La base SQLite de ejecución queda fuera de Git.” (Constitution §5.24)
- **Configuración:** “La configuración de puertos, base de datos y ejecución de ambas aplicaciones se documenta. No se usan rutas absolutas ni configuración fijada a la máquina del autor; las aplicaciones deben poder iniciarse y comprobarse desde una copia limpia del repositorio.” (Constitution §3.17)
- **README:** debe contener los elementos enumerados en Constitution §5.25, incluidas capturas legibles del tablero, una sala y una partida o histórico.
- **Privacidad:** “No se crean cuentas ni se guardan datos personales; se conservan solo alias temporales y los datos necesarios para consultar partidas. La lista pública muestra solo la información aprobada en la especificación.” (Constitution §6.27)
- **Tablas:** detectar automáticamente ahogado, posición muerta, quinta repetición y regla de setenta y cinco movimientos; permitir oferta, aceptación y rechazo de tablas por acuerdo; no implementar reclamaciones por triple repetición ni cincuenta movimientos.
- **Sincronización aprobada:** REST/JSON con polling cada 1 segundo; señalar desconexión después de 10 segundos sin heartbeat y conservar sala/partida.
- **Puertos aprobados:** frontend en `http://localhost:8000`; API en `http://localhost:8080`; CORS solo desde el origen del frontend.

## 1. Context & constraints

- La especificación aprobada exige los criterios de aceptación 1–17, en particular dos jugadores, reglas FIDE, persistencia tras reinicio, errores, reconexión, lista de salas, adaptadores sustituibles y evidencia reproducible.
- La constitución v1.0.2 fija Java 21, Maven Wrapper, Javalin, Gson, SQLite JDBC, el alcance limitado de tablas, código inglés, documentación/interfaz española, pruebas primero, límites de datos y autoría exclusiva del estudiante en las firmas de commits.
- El usuario confirmó que la reanudación identifica al jugador mediante un token temporal conservado en el mismo navegador; no se crean cuentas.
- El enunciado permite protocolos HTTP, WebSocket, sockets u otra alternativa documentada. La elección de este plan es REST con polling para evitar una segunda tecnología de comunicación y facilitar la defensa.
- El estudiante eligió implementar la legalidad en el dominio. El juego incluye los resultados automáticos de tablas y ofertas acordadas, pero no reclamaciones por triple repetición ni regla de cincuenta movimientos; no incluye IA ni reloj.
- T001 ya creó el manifiesto Maven, el wrapper, el entry point del backend, la página estática y una prueba de bootstrap. La configuración SDD ya registra JUnit Jupiter y los comandos reales de test/verificación.
- Fuera de alcance: cuentas, chat, espectadores, reloj, IA, torneos y despliegue de producción.

## 2. Architecture

```text
INTERNAL: frontend/ (HTML/CSS/JavaScript nativos)
  [RoomPage UI]
       |
  [RoomUseCases] -- [RoomServicePort] -- [HttpRoomServiceAdapter]
                                             |
                      HTTP REST + JSON + polling (cada 1 s)
                                             |
INTERNAL: backend/                         v
  [JavalinHttpAdapter] -> [RoomUseCases / RoomService]
                                  |             |
                           [ChessRules]   [RoomRepository port]
                                               |
                                       [SqliteRoomRepository]
                                               |
                                         [SQLite database]

EXTERNAL TO BOTH APPS: web browser
EXTERNAL RUNTIME: JDK jwebserver serves static frontend files on http://localhost:8000
BACKEND HTTP API: http://localhost:8080; CORS permits only http://localhost:8000
```

- **RoomPage** (interno frontend) — muestra tablero, lista, turnos, el botón «Proponer tablas» y, si recibe una oferta, «Aceptar tablas»/«Rechazar tablas»; muestra errores e histórico y no conoce HTTP ni SQLite.
- **RoomUseCases** (interno frontend) — traduce acciones de UI a operaciones del puerto de servicio y decide qué estado visible actualizar.
- **RoomServicePort** (puerto interno frontend) — expresa operaciones requeridas por la UI sin fijar cómo se transportan.
- **HttpRoomServiceAdapter** (adaptador interno frontend) — convierte las operaciones del puerto a peticiones/respuestas JSON, incluida la oferta/aceptación/rechazo de tablas.
- **jwebserver** (herramienta JDK, externa al producto) — sirve archivos estáticos del frontend desde la carpeta local. No añade una dependencia de frontend.
- **JavalinHttpAdapter** (adaptador de entrada backend) — valida el formato de la petición, llama al puerto de entrada y transforma el resultado a respuesta HTTP.
- **RoomService** (casos de uso backend) — crea y une salas, comprueba sesiones/turnos, gestiona ofertas de tablas, solicita validación al dominio y persiste cambios.
- **ChessRules / BoardPosition / Move** (dominio backend) — valida legalidad y resultados automáticos FIDE incluidos en el alcance; las reclamaciones de tablas por triple repetición y cincuenta movimientos quedan fuera.
- **RoomRepository** (puerto de salida backend) — carga y guarda salas/partidas sin exponer SQLite al servicio.
- **SqliteRoomRepository** (adaptador de salida backend) — lee/escribe sala, estado de partida e historial en una transacción.
- **FakeRoomServicePort / FakeRoomRepository** (dobles de prueba) — permiten demostrar sustitución de adaptadores y probar casos de uso sin arrancar la infraestructura real.

**Decisión arquitectónica principal:** REST con polling, no WebSocket. REST reutiliza el tipo de contrato HTTP/JSON trabajado en las katas y usa una sola vía para crear, unirse, jugar, consultar y recibir cambios. El navegador consulta lista/estado cada segundo; el rival ve la jugada en la siguiente consulta, sin recargar la página. WebSocket reduciría el retraso, pero añade conexión bidireccional, ciclo de vida y lógica de reconexión que no son necesarios para dos jugadores en una entrega local. El coste aceptado es una demora de hasta un intervalo de polling. Aprobado por el usuario el 2026-12-29.

**Decisión del motor:** reglas implementadas en el dominio propio, no en Chesslib. Se descartó la biblioteca (Apache 2.0) porque el estudiante quiere poder explicar la legalidad y responder preguntas sobre el motor. Se detectan tablas automáticas y se permiten ofertas acordadas; no se implementan reclamaciones por triple repetición ni cincuenta movimientos. No habrá IA, reloj ni optimización; cada clase y regla se construye con pruebas pequeñas. El alcance fue aprobado el 2026-12-30.

## 3. Interfaces & contracts

El contrato HTTP usa JSON con nombres en inglés. Los mensajes dirigidos al jugador se presentan en español. Toda jugada se vuelve a validar en el backend antes de guardarse.

```text
createRoom(alias: String)
  -> RoomCreated(roomCode, gameId, playerSessionId, assignedSide)
  | InvalidInput

listOpenRooms()
  -> List<RoomSummary(roomCode, hostAlias, openSeats)>

joinRoom(roomCode: String, alias: String)
  -> RoomJoined(roomCode, gameId, playerSessionId, assignedSide)
  | RoomNotFound | RoomFull | InvalidInput

getRoomState(roomCode: String, playerSessionId: String)
  -> RoomState(position, sideToMove, status, recentMoves, opponentPresence, pendingDrawOfferFrom)
  | RoomNotFound | InvalidSession

playMove(roomCode: String, playerSessionId: String, move: MoveRequest)
  -> RoomState
  | RoomNotFound | InvalidSession | NotYourTurn | InvalidMove | GameFinished

offerDraw(roomCode: String, playerSessionId: String)
  -> RoomState(pendingDrawOfferFrom)
  | RoomNotFound | InvalidSession | GameFinished | DrawOfferAlreadyPending

respondToDrawOffer(roomCode: String, playerSessionId: String, response: ACCEPT | REJECT)
  -> RoomState(status, result, resultCause, pendingDrawOfferFrom)
  | RoomNotFound | InvalidSession | GameFinished | NoPendingDrawOffer | NotDrawOfferRecipient

heartbeat(roomCode: String, playerSessionId: String)
  -> PresenceUpdated | RoomNotFound | InvalidSession

getGameHistory(gameId: String, playerSessionId: String)
  -> GameHistory(gameId, players, orderedMoves, status, result, resultCause, timestamps)
  | GameNotFound | InvalidSession
```

```text
GET    /api/rooms
POST   /api/rooms
POST   /api/rooms/{roomCode}/join
GET    /api/rooms/{roomCode}
GET    /api/rooms/{roomCode}/legal-moves?from={square}
POST   /api/rooms/{roomCode}/moves
POST   /api/rooms/{roomCode}/draw-offers
POST   /api/rooms/{roomCode}/draw-offers/response
POST   /api/rooms/{roomCode}/heartbeat
GET    /api/games/{gameId}/history
GET    /api/games/by-room/{roomCode}/history
```

- Peticiones inválidas/incompletas o movimiento ilegal: respuesta `400`; recurso inexistente: `404`; sesión inválida: `403`; sala llena, turno incorrecto, partida finalizada, oferta duplicada o respuesta sin oferta válida: `409`.
- Error JSON común: `code` estable para pruebas y `message` breve en español. No incluir trazas, rutas del equipo ni datos internos.
- El histórico devuelve jugadores solo con `alias` y `side`; cada jugada incluye `ply`, `from`, `to` y `promotion`. `timestamps.createdAt` y `timestamps.finishedAt` son fechas ISO-8601; `finishedAt` es `null` mientras la partida siga activa y cualquiera de las fechas puede ser `null` en partidas persistidas por versiones anteriores que no guardaban ese dato.
- La consulta autenticada de movimientos legales recibe `from` y devuelve `{ "moves": [{ "from", "to", "promotion" }] }`. El backend verifica la sesión, el turno y las reglas; la consulta no modifica el estado. Si una promoción admite varias piezas, cada alternativa aparece como un movimiento distinto.
- La consulta del histórico por código de sala solo devuelve partidas terminadas. Para una partida activa responde `409 game_not_finished`; no incluye sesiones ni permite acciones de juego.
- El estado expone `pendingDrawOfferFrom` como color del jugador oferente o `null`. Solo el rival de quien ofrece puede aceptar/rechazar. Aceptar termina la partida con causa `AGREEMENT`; rechazar la mantiene activa. Si el destinatario realiza una jugada legal, la oferta pendiente queda rechazada y se limpia.
- Las tablas automáticas terminan la partida con causa estable: `STALEMATE`, `DEAD_POSITION`, `FIVEFOLD_REPETITION` o `SEVENTY_FIVE_MOVE_RULE`. Mate prevalece si la última jugada también completa la regla de setenta y cinco movimientos.
- Las reclamaciones `THREEFOLD_REPETITION` y `FIFTY_MOVE_RULE` quedan fuera de la API y de la interfaz.
- El token de sesión viaja en `Authorization: Bearer <playerSessionId>`, nunca en rutas o query strings; protege el estado, los movimientos legales, el histórico por identificador y heartbeat. Es una credencial temporal, no una cuenta ni identidad civil. Por decisión posterior del estudiante, el histórico de una partida terminada también se puede consultar sin sesión usando el código de sala; quien conozca o adivine ese código puede leer los alias y las jugadas.
- El adaptador HTTP del frontend llama `getRoomState` y `heartbeat` cada 1 segundo mientras la sala está abierta. Un heartbeat ausente durante 10 segundos señala desconexión; el estado confirmado, la sala y la plaza del jugador se conservan, sin derrota automática.
- `playerSessionId` es un token aleatorio temporal, entregado al crear/unirse y guardado en `localStorage` del mismo navegador para sobrevivir recargas y volver a abrir la aplicación. La sesión necesaria para reconocerlo se persiste; el token no se publica ni se escribe en logs.
- La lista solo devuelve salas `WAITING` con una plaza libre y muestra alias temporal del anfitrión, código de sala y plaza disponible. Las salas llenas no aparecen.
- Un código de sala no se reutiliza mientras su sala exista; la creación resuelve colisiones sin reemplazar una sala previa.
- El contrato se registra en README con ejemplos de petición/respuesta válidas y de error.
- Las peticiones de propuesta de tablas no requieren cuerpo; la respuesta acepta `{"response":"ACCEPT"}` o `{"response":"REJECT"}`. Cuerpo/campo ausente se rechaza como `400` antes de cambiar estado.

## 4. Data model & flow

**Entities**

- **PlayerSession** — token aleatorio temporal, alias, color asignado y última señal de actividad; la sesión se conserva en SQLite y el token en `localStorage` del mismo navegador para sobrevivir recargas/cierre temporal; no hay perfil ni cuenta.
- **Room** — código/id, estado (`WAITING`, `PLAYING`, `FINISHED`) y máximo de dos sesiones.
- **Game** — id, room id, estado de posición actual, estado/resultado, causa de finalización, oferta de tablas pendiente si existe, fecha de inicio/finalización y movimientos ordenados.
- **BoardPosition** — piezas en las 64 casillas, lado al turno, permisos de enroque, objetivo de captura al paso y contadores necesarios para reglas/tablas.
- **MoveRecord** — índice de ply, origen/destino, promoción si aplica, notación visible y fecha.

El estado y la jugada válida se escriben conjuntamente; un error de persistencia no puede dejar la partida en una posición nueva sin su movimiento o viceversa. La lista de movimientos y el estado actual se conservan al reiniciar el backend. No existe esquema anterior que migrar; cualquier cambio posterior de esquema debe preservar las partidas ya guardadas.

**Primary flow (crear sala, jugar y consultar)**

1. El navegador solicita crear una sala con alias temporal.
2. `JavalinHttpAdapter` traduce la petición al puerto de entrada; `RoomService` valida el alias y crea la sala esperando rival.
3. `RoomRepository` guarda la sala y devuelve código/sesión; la sala aparece en la lista pública.
4. El segundo navegador se une con el código o desde la lista; `RoomService` asigna la plaza/color y el estado pasa a `PLAYING`.
5. El navegador envía origen/destino y, si corresponde, pieza de promoción; `RoomService` verifica sala, sesión y turno.
6. `ChessRules` valida el movimiento y detecta mate, ahogado o tablas automáticas incluidas en el alcance. Si no es legal, el servicio rechaza sin guardar; si es legal, actualiza el juego e historial.
7. El adaptador guarda posición, movimiento y estado final en una transacción SQLite.
8. En cualquier punto de la partida, un jugador puede ofrecer tablas; el rival acepta para terminar por acuerdo, rechaza para seguir o hace una jugada legal, que también rechaza la oferta.
9. Ambos navegadores consultan el estado en su siguiente polling; el jugador desconectado puede reanudar con su sesión temporal.
10. El histórico devuelve partida, resultado/causa y movimientos en orden para su consulta.

La carpeta `data/` se propone como destino relativo de la base local y se añade a `.gitignore`; el path puede configurarse por variable de entorno documentada, nunca por una ruta absoluta del autor. La sala contiene una partida en la primera versión; una revancha crea otra sala.

## 5. Testing strategy

| Acceptance criteria | Level | Asserts | Fakes / mocks |
|---|---|---|---|
| Spec acceptance #1: instalación y arranque limpio | E2E/manual | Desde clon limpio se ejecutan ambas apps siguiendo solo las instrucciones de instalación/arranque del README, sin rutas ni dependencias locales del autor | Ninguno; entorno limpio |
| Spec acceptance #2: crear sala | Unit + HTTP contract | Alias válido crea sala y devuelve código compartible | Fake RoomRepository en unit; HTTP real en contract |
| Spec acceptance #3: unirse y limitar a dos jugadores | Unit + HTTP contract + E2E | Segundo jugador ocupa plaza; tercer jugador no; código inexistente produce error | Fake RoomRepository en unit; backend real en E2E |
| Spec acceptance #4: movimiento legal compartido | Unit + integration + E2E | Posición, turno e historial cambian; rival ve el mismo estado | No simular ChessRules; backend y SQLite reales en E2E |
| Spec acceptance #5: movimiento ilegal/fuera de turno | Unit + HTTP contract | Rechazo con motivo; posición e historial válido sin cambios | Fake repository para comprobar que no se guarda |
| Spec acceptance #6: enroque, captura al paso y promoción | Unit | Casos legales e ilegales de cada regla y estado posterior correcto | No simular ChessRules |
| Spec acceptance #7: jaque, mate y ahogado | Unit | Defensa que no elimina jaque se rechaza; fin de partida se clasifica correctamente | No simular ChessRules |
| Spec acceptance #8: desconexión y reanudación | Integration + E2E/manual | Rival recibe aviso; token del mismo navegador recupera el último estado; no hay derrota automática | Fake Clock en unit; backend real en E2E |
| Spec acceptance #9: tablas | Unit + integration + E2E | Ahogado, posición muerta, quinta repetición y 75 movimientos terminan automáticamente; mate prevalece; offer/accept finaliza por acuerdo; reject o jugada del rival deja la partida activa; sin endpoint de reclamación triple/50 | ChessRules real; repositorio fake en unit; SQLite temporal en integration |
| Spec acceptance #10: persistencia tras reinicio | Integration | Sala/partida, jugadores, movimientos, estado y resultado sobreviven cierre y reapertura | SQLite temporal real |
| Spec acceptance #11: idioma | Manual review | README y textos de jugador en español | Ninguno |
| Spec acceptance #12: lista de salas abiertas | Unit + HTTP contract + E2E | Sala con plaza aparece; seleccionarla invoca unión con el código mostrado | Fake repository en unit; backend real en E2E |
| Spec acceptance #13: ocultar sala llena/no disponible | Unit + HTTP contract | Sala llena o no disponible no se devuelve como opción de unión | Fake repository |
| Spec acceptance #14: unión desde lista o código | Integration + E2E | Seleccionar una sala devuelta por `listOpenRooms` llama a `joinRoom` con ese código; ambas vías asocian al segundo jugador a la misma sala | Backend real; SQLite temporal |
| Spec acceptance #15: recorridos verificables y errores | HTTP contract + E2E/manual | Payload incompleto y sala/partida inexistente devuelven error legible; movimiento inválido no altera posición/historial; el recorrido funcional y persistencia se verifican siguiendo README | Ninguno; backend/SQLite reales en E2E |
| Spec acceptance #16: README, arquitectura y evidencia | Manual review | Arquitectura, contratos, dependencias, límites, aportación, pruebas y capturas están presentes | Ninguno |
| Spec acceptance #17: higiene del repositorio | Repository check | Sin credenciales, rutas personales, binarios ni salidas prohibidas | Ninguno |
| Constitution §2.9: adaptador intercambiable | Unit/manual demonstration | Construir el mismo `RoomUseCases` primero con `FakeRoomServicePort` y luego con `HttpRoomServiceAdapter`; se ejecutan las mismas interacciones y no cambia `RoomUseCases`; usar `FakeRoomRepository` con `RoomService` | Fakes explícitos y pequeños |

- Las pruebas de dominio se escriben primero y cubren una regla concreta por caso, con posiciones controladas. `./mvnw verify` es la puerta automatizada.
- Las pruebas de persistencia usan una base temporal real para comprobar transacciones y reinicio; las pruebas rápidas usan repositorio falso.
- Una demostración manual sustituye el adaptador del frontend por un fake; no se añade un framework de UI solo para esta prueba.
- Para cada regla/caso de uso, el test se añade primero y se observa fallar por ausencia del comportamiento; después de implementarlo, la misma selección debe pasar en verde.
- La frontera E2E es una partida de dos navegadores contra backend y SQLite reales; reglas individuales y fallos de casos de uso se prueban antes en unit para aislar defectos.
- SQLite real es obligatorio en pruebas de transacción/reinicio; ChessRules real es obligatorio en las pruebas de reglas. Solo repositorios, reloj y puerto de servicio se sustituyen cuando el objetivo de la prueba es la lógica que depende de ellos.
- No hay porcentaje global de cobertura. Ninguna regla FIDE se declara cubierta solo por una prueba de “movimiento válido” genérica.

## 6. Sequencing & dependencies

Todo el trabajo es serial: la persona está aprendiendo Java y cada paso debe quedar entendido antes de añadir otro límite. No se propone paralelizar clases que dependen unas de otras.

1. Crear `pom.xml`, Maven Wrapper, `.gitignore` Java/IntelliJ, esqueleto backend/frontend y prueba mínima; comprobar compatibilidad con Java 21 y recalibrar `sdd-init` cuando exista el manifiesto y el runner. — depende de: ninguno — **serial**
2. Modelar casillas, piezas, posición y movimientos; probar representación, turno y transiciones sencillas. — depende de: #1 — **serial**
3. Implementar movimiento de piezas, límites del tablero y bloqueo por piezas intermedias; probar legalidad de movimiento sin considerar todavía jaque. — depende de: #2 — **serial**
4. Implementar detección de jaque y filtrar movimientos que dejen al propio rey en jaque; probar respuestas legales/ilegales. — depende de: #3 — **serial**
5. Implementar enroque, captura al paso y promoción; probar condiciones previas y posición resultante de cada regla. — depende de: #4 — **serial**
6. Implementar mate, ahogado y tablas automáticas (posición muerta, quinta repetición y regla de setenta y cinco movimientos); probar estado, precedencia, resultado y causa antes de persistirlo. — depende de: #5 — **serial**
7. Implementar `RoomService` y dominio de sala con `FakeRoomRepository`: crear, listar, unirse, turno, sesión, movimiento, error, presencia e histórico. — depende de: #6 — **serial**
8. Implementar `SqliteRoomRepository`, escritura transaccional y pruebas de reinicio con base temporal. — depende de: #7 — **serial**
9. Implementar el adaptador REST/Javalin y probar el contrato/error JSON; configurar CORS solo para el origen local documentado y añadir polling/heartbeat. — depende de: #7 y #8 — **serial**
10. Implementar UI en módulos nativos: tablero, formulario de alias, lista pública, unión por código, turno/error y consulta histórica; inyectar el puerto de servicio y demostrar el fake. — depende de: #9 — **serial**
11. Ejecutar integración con dos navegadores, desconexión/reanudación y reinicio; ajustar fallos, preparar capturas, diagramas, README y ensayo de defensa. — depende de: #10 — **serial**

- **Candidatos paralelos:** ninguno; las piezas centrales comparten contratos y el trabajo busca aprendizaje progresivo.
- **Orden rígido:** reglas antes de las operaciones de juego; persistencia antes de integración HTTP completa; contrato HTTP antes de UI; integración final después de estabilizar todos los componentes.

## 7. Risks & open decisions

**Risks** (ordenados por probabilidad/impacto)

| Riesgo | Disparador | Impacto | Mitigación / retirada |
|---|---|---|---|
| Implementar la legalidad y las tablas automáticas desde cero es grande para una persona principiante | Se acumulan casos especiales o tablas sin pruebas | Movimiento incorrecto y pérdida funcional/arquitectónica/defensa | Reglas pequeñas con TDD y posiciones de prueba; no comenzar UI antes de estabilizar dominio; ante fallo, no guardar la jugada ni aceptar esa regla hasta corregirla |
| Código demasiado difícil de explicar | Aparecen clases, patrones, anotaciones o dependencias sin una responsabilidad clara | La defensa no demuestra autoría ni comprensión | Cada tarea incluye “qué recibe, qué produce, quién la llama”; eliminar capas no exigidas antes de continuar |
| Polling y CORS producen estados retrasados o bloqueos del navegador | Frontend y backend se sirven en puertos distintos | Los jugadores ven estados distintos o la demo falla | Limitar CORS al origen local; probar dos sesiones desde integración temprana; errores de red visibles en español |
| Identificador de sesión se confunde con autenticación | Un alias o código se presenta como identidad segura | Defensa promete seguridad que el sistema no tiene | Tratar token como credencial temporal del mismo navegador, no como identidad; documentar límite local y no guardar datos personales |
| Base e historial divergen | Se guarda movimiento y posición en operaciones separadas | Juego corrupto tras fallo o reinicio | Una transacción por jugada y prueba de reinicio; no modificar/escribir la posición si falla el registro |
| Diferencia entre JDK disponible y objetivo | El host tiene JDK 27; el proyecto compila con `--release 21` | Puede haber diferencias de runtime no vistas en Java 21 | Verificar también con JDK 21 cuando esté disponible; documentar incompatibilidades si aparecen |
| Salas esperando quedan obsoletas | Se cierra el navegador mientras la sala está en `WAITING` | La lista puede enseñar salas sin anfitrión | Ocultar anfitriones sin heartbeat en los últimos 10 segundos; probar el límite con reloj controlado y en integración |

**Open decisions**

- Diseño visual, textos finales de la UI y contenido exacto de cada captura — resolver en el diseño de frontend sin cambiar requisitos funcionales.

**Cerrado en T001:** las versiones de Maven, Javalin, Gson, SQLite JDBC y JUnit están fijadas en `pom.xml`; documentarlas también en el README de T016.

**Calibración completada en T001:** `02-DOCS/wiki/sdd/config.yaml` registra el stack, JUnit Jupiter y `./mvnw test`/`./mvnw verify`.

## Tasks
<!-- generated by tasks on 2026-12-30; IDs are stable, do not renumber -->

### Interrupción aprobada entre T015 y T016 — versión 0.2.0

El estudiante pidió pausar T016–T018 y aprobó el rediseño antes de retomarlas.
La versión inicial `0.1.0` establece el versionado de Maven y frontend; el
rediseño se entrega como `0.2.0`. Su comprobación incluye:

- [x] Solicitar alias antes de mostrar el lobby y diferenciar sus cuatro opciones.
- [x] Mostrar solo la partida al jugar; mantener casillas cuadradas y orientar el tablero según el color.
- [x] Indicar claramente el turno y resaltar solo destinos legales comunicados por el backend, incluidas las promociones.
- [x] Permitir consultar partidas propias recordadas en el navegador y partidas terminadas ajenas mediante código de sala.
- [x] Verificar que la consulta pública por código no permita modificar la partida ni exponga sesiones.
- [x] Conservar los flujos existentes, comprobar errores y ejecutar pruebas automatizadas y una prueba real de dos jugadores.

| ID | [P] | Task | Done-check | Depends-on | Trace | Risk |
|---|---|---|---|---|---|---:|
| T001 |  | Crear el esqueleto Maven y las dos aplicaciones | `./mvnw verify` termina correctamente; el Maven Wrapper usa modo script-only y existen `mvnw.cmd`, el entry point del backend y el frontend estático | — | AC1, AC17 | 1 |
| T002 |  | Modelar el tablero y la posición inicial | `./mvnw -Dtest=BoardPositionTest test` pasa para las 64 casillas, piezas iniciales, turno y transiciones | T001 | AC4 | 1 |
| T003 |  | Implementar movimientos legales de piezas | `./mvnw -Dtest=ChessRulesTest test` pasa; las pruebas cubren piezas, límites y bloqueos, escritas antes de implementar | T002 | AC4, AC5 | 1 |
| T004 |  | Implementar jaque y seguridad del rey | `./mvnw -Dtest=KingSafetyTest test` pasa para jaque, respuestas válidas e ilegales y movimientos que dejan al rey expuesto | T003 | AC5, AC7 | 1 |
| T005 |  | Implementar movimientos especiales | `./mvnw -Dtest=SpecialMovesTest test` pasa para enroque, captura al paso y promoción, incluidos sus requisitos previos | T004 | AC6 | 1 |
| T006 |  | Implementar finales y tablas automáticas | Primero, `./mvnw -Dtest=GameOutcomeTest test` falla por ausencia de las reglas; después pasa para mate, ahogado, posición muerta, quinta repetición, regla de 75 movimientos, precedencia de mate y causa estable | T005 | AC7, AC9 | 1 |
| T007 |  | Implementar creación y unión de salas | `./mvnw -Dtest=RoomServiceTest test` pasa para crear/listar/unirse, códigos inválidos, plazas y límite de dos jugadores | T006 | AC2, AC3, AC12, AC13, AC14 | 1 |
| T008 |  | Implementar jugadas y oferta de tablas | Primero, `./mvnw -Dtest=MoveServiceTest,DrawOfferTest test` falla por ausencia de comportamiento; después pasa para turno, legalidad, registro atómico, oferta, aceptación/rechazo, oferta pendiente y partida terminada | T007 | AC4, AC5, AC9 | 1 |
| T009 |  | Implementar presencia y reanudación | `./mvnw -Dtest=SessionTest test` pasa con reloj controlado para heartbeat de 1 s, desconexión a 10 s y reanudación con el token existente | T007, T008 | AC8 | 1 |
| T010 |  | Implementar persistencia transaccional SQLite | `./mvnw -Dtest=SqliteRoomRepositoryTest test` pasa usando SQLite temporal para escritura atómica, oferta pendiente/resultado acordado, histórico y reinicio | T008, T009 | AC9, AC10 | 1 |
| T011 |  | Implementar el contrato REST del backend | Primero, `./mvnw -Dtest=RoomHttpContractTest test` falla por rutas/comportamiento ausentes; después pasa para casos válidos, campos ausentes, sala/partida inexistente, movimiento inválido sin mutación, ofertas de tablas, sesiones y CORS local | T010 | AC2, AC3, AC5, AC8, AC9, AC12, AC13, AC14, AC15 | 1 |
| T012 |  | Implementar el puerto y adaptadores sustituibles | Un test construye el mismo `RoomUseCases` con `FakeRoomServicePort` y con `HttpRoomServiceAdapter` contra el backend de prueba; ambas instancias cumplen la misma operación y el fake no hace solicitudes de red | T011 | Constitution §2.9 | 1 |
| T013 |  | Construir la interfaz de sala | En `jwebserver -d frontend -p 8000`, dos sesiones fake crean/listan y una selecciona una sala listada para unirse; se prueban los botones «Proponer tablas», «Aceptar tablas» y «Rechazar tablas», los errores visibles y textos en español | T012 | AC2, AC3, AC9, AC11, AC12, AC13, AC14 | 1 |
| T014 |  | Conectar la interfaz con la API | Con dos navegadores reales, se selecciona una sala listada y se une; también se prueba unión por código; ambos ven la misma posición y la oferta; aceptar termina por acuerdo, rechazar o mover mantiene la partida activa; el rival ve cambios en el siguiente polling | T011, T013 | AC4, AC8, AC9, AC11, AC12, AC14 | 1 |
| T015 |  | Añadir la consulta del histórico | Tras terminar una partida, cada jugador autorizado consulta jugadores, movimientos ordenados, resultado, causa y fechas; el histórico aparece en la UI; recurso inexistente devuelve 404, sesión inválida 403 y petición incompleta 400; GET no muta la partida | T014 | AC9, AC10, AC11, AC15 | 1 |
| T016 |  | Documentar ejecución y capturar evidencia | README contiene todos los elementos de Constitution §5.25; las capturas requeridas existen en `02-DOCS/wiki/defensa/capturas/` y muestran tablero, sala e histórico legibles | T015 | AC11, AC15, AC16 | 1 |
| T017 |  | Verificar el flujo completo de dos jugadores | Siguiendo el README desde una copia limpia, dos navegadores crean/encuentran y seleccionan sala, juegan, prueban oferta de tablas, petición incompleta, sala/partida inexistente y jugada inválida; confirman que el estado sigue intacto, se desconectan/reanudan y verifican persistencia | T016 | AC1, AC3, AC4, AC5, AC8, AC9, AC10, AC12, AC14, AC15 | 1 |
| T018 |  | Verificar higiene y build final | `./mvnw verify && git check-ignore data/chess.db && ! git ls-files | grep -E '(^|/)(target|out|build|bin)/|\.(class|jar|war|zip|exe|db)$'` termina correctamente | T017 | AC1, AC17 | 1 |

**T003 — Interfaces**
- Produce: `ChessRules.evaluateMove(position: BoardPosition, move: Move) -> MoveValidation`
- `MoveValidation` distingue movimiento legal (incluye la posición resultante) de movimiento ilegal (incluye una causa estable para el caso de uso).

**T004–T006 — Interfaces**
- Consumen `ChessRules.evaluateMove(position: BoardPosition, move: Move) -> MoveValidation` sin cambiar esa firma.
- T006 produce: `ChessRules.evaluateOutcome(position: BoardPosition, history: List<MoveRecord>) -> GameOutcome(status, result, cause)`; causas automáticas: `STALEMATE | DEAD_POSITION | FIVEFOLD_REPETITION | SEVENTY_FIVE_MOVE_RULE`; mate prevalece al completar el límite de 75 movimientos.

**T007 — Interfaces**
- Produce `createRoom(alias: String) -> RoomCreated(roomCode, gameId, playerSessionId, assignedSide) | InvalidInput`.
- Produce `listOpenRooms() -> List<RoomSummary(roomCode, hostAlias, openSeats)`.
- Produce `joinRoom(roomCode: String, alias: String) -> RoomJoined(roomCode, gameId, playerSessionId, assignedSide) | RoomNotFound | RoomFull | InvalidInput`.

**T008–T010 — Interfaces**
- T008 produce `playMove(roomCode: String, playerSessionId: String, move: MoveRequest) -> RoomState | RoomNotFound | InvalidSession | NotYourTurn | InvalidMove | GameFinished`.
- T008 produce `offerDraw(roomCode: String, playerSessionId: String) -> RoomState | RoomNotFound | InvalidSession | GameFinished | DrawOfferAlreadyPending` y `respondToDrawOffer(roomCode: String, playerSessionId: String, response: ACCEPT | REJECT) -> RoomState | RoomNotFound | InvalidSession | GameFinished | NoPendingDrawOffer | NotDrawOfferRecipient`.
- T009 produce `heartbeat(roomCode: String, playerSessionId: String) -> PresenceUpdated | RoomNotFound | InvalidSession`; los timestamps usan un reloj inyectable en pruebas.
- `RoomState` incluye `pendingDrawOfferFrom: WHITE | BLACK | null`; aceptar termina con `resultCause=AGREEMENT`, rechazar o realizar una jugada legal del destinatario limpia la oferta y mantiene la partida.
- T010 implementa `RoomRepository` con transacción por jugada; estado y movimiento se guardan juntos. Persiste la oferta pendiente para que sobreviva al reinicio.

**T011 — Interfaces**
- Consume las operaciones de T007–T010 y expone:
  - `POST /api/rooms` `{ "alias": "..." }` → `201 RoomCreated`.
  - `GET /api/rooms` → `200 List<RoomSummary>`.
  - `POST /api/rooms/{roomCode}/join` `{ "alias": "..." }` → `200 RoomJoined`.
  - `GET /api/rooms/{roomCode}` + sesión → `200 RoomState(position, sideToMove, status, recentMoves, opponentPresence, pendingDrawOfferFrom)`.
  - `POST /api/rooms/{roomCode}/moves` `{ "from": "e2", "to": "e4", "promotion": null }` + sesión → `200 RoomState`.
  - `POST /api/rooms/{roomCode}/draw-offers` sin cuerpo + sesión → `200 RoomState`.
  - `POST /api/rooms/{roomCode}/draw-offers/response` `{ "response": "ACCEPT" | "REJECT" }` + sesión → `200 RoomState`.
  - `POST /api/rooms/{roomCode}/heartbeat` sin cuerpo + sesión → `200 PresenceUpdated`.
  - `GET /api/games/{gameId}/history` + sesión → `200 GameHistory(gameId, players, orderedMoves, status, result, resultCause, timestamps)`.
- Campo/ruta/código de respuesta faltante o mal formado → `400`; sesión inválida → `403`; sala/partida inexistente → `404`; conflicto de estado → `409`.
- Convierte errores del caso de uso al sobre JSON `{ "code": "<stable-code>", "message": "<mensaje en español>" }`; no expone trazas ni el token.

**T012–T014 — Interfaces**
- `RoomServicePort` expone `createRoom(alias)`, `listOpenRooms()`, `joinRoom(roomCode, alias)`, `getRoomState(roomCode, playerSessionId)`, `playMove(roomCode, playerSessionId, move)`, `offerDraw(roomCode, playerSessionId)`, `respondToDrawOffer(roomCode, playerSessionId, response)`, `heartbeat(roomCode, playerSessionId)` y `getGameHistory(gameId, playerSessionId)` con los resultados y errores especificados arriba.
- T012 inyecta primero `FakeRoomServicePort` y luego `HttpRoomServiceAdapter` en el mismo `RoomUseCases`; las mismas acciones producen el contrato correspondiente sin alterar el caso de uso.
- T013 selecciona la sala recibida de `listOpenRooms()` y pasa su `roomCode` a `joinRoom`; no permite unirse a una sala llena/no disponible.
- T012 implementa ambos adaptadores; T014 conecta la UI existente con `HttpRoomServiceAdapter`, envía el token como `Authorization: Bearer <playerSessionId>` y consulta estado/heartbeat cada segundo.

**T015 — Interfaces**
- Consume `GET /api/games/{gameId}/history` con `Authorization: Bearer <playerSessionId>`.
- Produce `GameHistory(gameId, players[{alias, side}], orderedMoves[{ply, from, to, promotion}], status, result, resultCause, timestamps{createdAt, finishedAt})`; las fechas se expresan como ISO-8601 y pueden ser `null` si aún no terminó o si el registro persistido es anterior a este dato.
- La UI muestra el histórico al pulsar «Ver histórico» una vez finalizada la partida. Partida inexistente → `404`, sesión inválida → `403`, identificador incompleto/mal formado → `400`; la consulta no altera la partida ni expone tokens.

Todos los pasos son seriales; ninguna fila lleva `[P]` porque el trabajo comparte contratos, archivos o estado. Cada comportamiento comienza con una prueba nueva: se ejecuta y se registra su fallo antes de implementar; después se vuelve a ejecutar la misma prueba y debe pasar. El riesgo de cada fila procede de `rsc risk` ejecutado sobre las rutas enumeradas en ella.

## Review Workload Forecast

| Dimension | Forecast | Why |
|---|---|---|
| Estimated changed lines | 900–1,500 | Motor FIDE propio con pruebas, API, persistencia, frontend y evidencia |
| Files / areas | 35–50 files across 6 areas | Build/config, dominio, casos de uso, SQLite, HTTP, frontend y documentación |
| Risk | Maximum tier 1; 18 tier-1 tasks, 0 tier-0 tasks, 0 tier-2 tasks | Riesgos por rutas calculados con `rsc risk`; el dominio de reglas requiere revisión cuidadosa aunque no suba de tier |
| Suggested delivery | autochain, sequential reviews | El cambio cruza backend, persistencia y frontend y supera el presupuesto base estimado de 400 líneas; revisar cada tarea antes de seguir, sin paralelizar |

`02-DOCS/wiki/sdd/config.yaml` fue calibrada tras T001 y registra los comandos de test y verificación; volver a calibrar solo si cambian el build o los runners.
