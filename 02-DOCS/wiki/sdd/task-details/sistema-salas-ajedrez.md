---
type: implementation-notes
title: Explicación de las tareas — Sistema de salas de ajedrez
description: Registro detallado y comprensible de lo que se construye en cada tarea del proyecto.
tags: [sdd, implementation, explanation, chess]
topic: sdd
slug: sistema-salas-ajedrez
---

# Explicación de las tareas — Sistema de salas de ajedrez

Este documento explica, paso a paso, qué aporta cada tarea, qué archivos la forman,
qué decisiones se tomaron, cómo se comprobó y qué queda pendiente. Está escrito para
poder seguirlo sin tener que deducir la intención mirando solo el código.

El trabajo se integra en tareas pequeñas. Cada una tiene una prueba que primero debe
fallar y después pasar. Así se comprueba que la prueba detecta la ausencia del
comportamiento antes de aceptar la implementación.

El código y los nombres técnicos están en inglés, como exige la constitución. Esta
explicación está en español para facilitar el estudio y la defensa.

## Mapa de tareas

| Tarea | Propósito | Estado |
|---|---|---|
| T001 | Preparar el proyecto, su compilación y las dos aplicaciones vacías | Completada |
| T002 | Representar las piezas, las casillas y una posición de ajedrez | Completada |
| T003 | Validar cómo se mueve cada tipo de pieza | Completada |
| T004 | Detectar jaque y evitar movimientos que expongan al rey | Completada |
| T005 | Aplicar enroque, captura al paso y promoción | Completada |
| T006 | Detectar mate, ahogado y tablas automáticas | Completada |
| T007 | Crear, listar y unir jugadores a salas | Completada |
| T008 | Registrar jugadas y gestionar ofertas de tablas | Completada |
| T009 | Registrar presencia y permitir reanudación | Completada |
| T010 | Persistir salas y partidas en SQLite | Completada |
| T011 | Exponer las operaciones del backend mediante REST | Completada |
| T012 | Separar los casos de uso del frontend de su adaptador de red | Completada |
| T013 | Construir una interfaz de sala en español usando el fake compartido | Completada |
| T014 | Conectar la interfaz con la API y sincronizar las sesiones | Completada |
| T015–T018 | Consultar el histórico y verificar la entrega completa | Pendientes |

---

## T001 — Preparar el proyecto y las dos aplicaciones

### Para qué se hizo

Antes de programar ajedrez había que dejar una base que cualquier persona pudiera
compilar desde un clon del repositorio. La tarea también debía dejar visible la
separación entre el servidor Java y la web estática.

### Qué se añadió

- [`pom.xml`](../../../../pom.xml) configura un único proyecto Maven y fija Java 21.
- Las dependencias fijadas son Javalin 6.7.0 para HTTP, Gson 2.13.2 para JSON,
  SQLite JDBC 3.50.3.0 para persistencia y JUnit Jupiter 5.13.4 para pruebas.
- Maven Compiler Plugin 3.13.0 compila con `--release 21`, activa `-Xlint:all` y
  trata los avisos como errores. Maven Surefire 3.5.2 ejecuta las pruebas.
- El Maven Wrapper usa la versión 3.4.0, el modo `only-script` y descarga Apache
  Maven 3.9.11. Por eso se puede usar `./mvnw` en Linux/macOS o `mvnw.cmd` en
  Windows sin instalar Maven globalmente. El modo `only-script` necesita un JDK
  con `javac` en el primer uso y no añade un archivo JAR al repositorio.
- [`ChessApplication.java`](../../../../src/main/java/es/ulpgc/is2/chess/ChessApplication.java)
  es el punto de entrada mínimo de la API. Inicia Javalin en el puerto 8080; todavía
  no registra rutas de ajedrez.
- [`frontend/index.html`](../../../../frontend/index.html) es una página española
  mínima. Aún no muestra tablero ni permite jugar.
- [`ProjectBootstrapTest.java`](../../../../src/test/java/es/ulpgc/is2/chess/ProjectBootstrapTest.java)
  comprueba que la clase compilada del backend y el HTML del frontend existen.
- [`.gitignore`](../../../../.gitignore) evita añadir al repositorio compilaciones,
  archivos del IDE, bases SQLite locales, archivos de entorno y otros binarios.
  [`.gitattributes`](../../../../.gitattributes) conserva los finales de línea de
  Windows en el script `mvnw.cmd`.
- La calibración SDD registra JUnit y los comandos `./mvnw test` y
  `./mvnw verify` en [config.yaml](../config.yaml). Las convenciones escogidas
  para Java están en [java.md](../../stack/java.md).

### Cómo se comprobó

1. Se ejecutó la prueba de bootstrap antes de añadir la aplicación y el HTML.
   Falló con dos aserciones porque faltaban precisamente esos dos artefactos.
2. Se añadieron los esqueletos mínimos y la misma prueba pasó.
3. `./mvnw clean verify` compiló desde cero y pasó las dos pruebas.
4. Se comprobó que no hay `maven-wrapper.jar` y que los resultados de compilación
   y la base SQLite se ignoran.

### Revisión y decisión pendiente

La revisión de T001 detectó dos fallos en el script de Wrapper 3.3.2: no citaba
correctamente la ruta del ejecutable con espacios y reconstruía mal la URL de
`MVNW_REPOURL`. Regenerar el wrapper con la versión 3.4.0 corrigió ambos.

La última revisión señaló otro caso que el estudiante aceptó dejar sin corregir:
en Windows, una ruta al proyecto que contenga un apóstrofo podría romper la cadena
de PowerShell del wrapper. Aquí no se pudo ejecutar ni verificar `mvnw.cmd` en
Windows. La limitación y la decisión de conservar el script oficial están anotadas
en el [registro de decisiones](../decisions.md).

### Qué no significa que T001 esté terminada

La página web es solo un marcador, el backend no tiene todavía rutas y no existe
lógica de ajedrez. T001 demuestra una estructura compilable, no un juego funcional.

**Commit:** `b8f2c8e` — `feat: bootstrap chess project`.

---

## T002 — Representar el tablero y la posición inicial

### Para qué se hizo

Las reglas de movimiento necesitan una representación común del tablero. T002 crea
ese modelo: permite preguntar qué pieza ocupa una casilla y producir otra posición
cuando una pieza se mueve.

### Conceptos del modelo

- [`Square.java`](../../../../src/main/java/es/ulpgc/is2/chess/domain/Square.java)
  representa una casilla mediante columna (`a`–`h`) y fila (`1`–`8`). Su constructor
  rechaza coordenadas fuera del tablero.
- [`PieceColor.java`](../../../../src/main/java/es/ulpgc/is2/chess/domain/PieceColor.java)
  distingue blancas y negras y puede devolver el color contrario.
- [`PieceType.java`](../../../../src/main/java/es/ulpgc/is2/chess/domain/PieceType.java)
  enumera rey, dama, torre, alfil, caballo y peón.
- [`Piece.java`](../../../../src/main/java/es/ulpgc/is2/chess/domain/Piece.java)
  combina color y tipo de pieza. Es un `record`, un tipo pequeño de datos con valores
  inmutables.
- [`Move.java`](../../../../src/main/java/es/ulpgc/is2/chess/domain/Move.java)
  indica una casilla de origen y una de destino.
- [`BoardPosition.java`](../../../../src/main/java/es/ulpgc/is2/chess/domain/BoardPosition.java)
  guarda las piezas y el color al que le toca jugar.

### Cómo se representa el tablero

La posición usa un `Map<Square, Piece>` inmutable: cada entrada indica una casilla
ocupada y una casilla sin entrada está vacía. Es como un inventario de las piezas
que sí existen en el tablero. El mapa se copia al crear una nueva posición, por lo
que una transición no altera la posición anterior.

`BoardPosition.initial()` coloca 32 piezas: las dos filas traseras con el orden
torre, caballo, alfil, dama, rey, alfil, caballo, torre; delante coloca los ocho
peones de cada color. Las blancas tienen el primer turno.

`movePiece()` es la operación de bajo nivel que construye una nueva posición,
desplaza la pieza y cambia el turno. Comprueba que haya una pieza en el origen,
pero no comprueba si el movimiento obedece las reglas. Esa validación se añade en
T003; por ello, el método no debe usarse como sustituto del validador de ajedrez.

### Cómo se comprobó

[`BoardPositionTest.java`](../../../../src/test/java/es/ulpgc/is2/chess/domain/BoardPositionTest.java)
comprueba la disposición inicial, las 64 casillas, el turno, la inmutabilidad,
una transición de cada color, el rechazo de un origen vacío y los límites de las
coordenadas.

En la revisión se detectó que el test solo verificaba el cambio de blancas a negras.
Se añadió una segunda jugada y se verificó que el turno volviera a blancas. Una
mutación deliberada que siempre devolvía `BLACK` hizo fallar la prueba, confirmando
que ahora detecta ese error.

`./mvnw clean verify` pasó con siete pruebas: cinco de tablero y dos de bootstrap.
La revisión final de T002 aprobó el cambio.

**Commit:** `d0d0a5b` — `feat: model chess board position`.

---

## T003 — Validar movimientos de piezas

### Para qué se hizo

El tablero ya sabe mover una pieza, pero esa operación por sí sola permitiría saltar
piezas, mover fuera de turno o desplazar un alfil como si fuera una torre. T003 añade
un árbitro de movimientos básicos: recibe una posición y una jugada, y responde si
se puede aplicar o por qué se rechaza.

### Contrato del validador

[`ChessRules.java`](../../../../src/main/java/es/ulpgc/is2/chess/domain/ChessRules.java)
expone:

```text
evaluateMove(position, move) -> MoveValidation
```

`MoveValidation` es un resultado cerrado con dos posibilidades:

- [`LegalMove.java`](../../../../src/main/java/es/ulpgc/is2/chess/domain/LegalMove.java)
  contiene la nueva posición, ya con la pieza desplazada y el turno cambiado.
- [`IllegalMove.java`](../../../../src/main/java/es/ulpgc/is2/chess/domain/IllegalMove.java)
  contiene una causa estable de rechazo, definida en
  [`IllegalMoveReason.java`](../../../../src/main/java/es/ulpgc/is2/chess/domain/IllegalMoveReason.java).

Las causas actuales distinguen origen vacío, turno incorrecto, destino ocupado por
una pieza propia, camino bloqueado, movimiento no permitido y necesidad de una
jugada especial. Son códigos internos estables; la API futura los convertirá a
mensajes comprensibles.

### Reglas que sí se aplican

| Pieza | Movimiento básico comprobado |
|---|---|
| Peón | Avanza una casilla; desde su fila inicial puede avanzar dos si no hay pieza en el camino; captura una pieza rival en diagonal hacia delante. La dirección cambia para negras. |
| Caballo | Se desplaza en forma de «L» y puede saltar sobre otras piezas. |
| Alfil | Avanza diagonalmente y no atraviesa piezas intermedias. |
| Torre | Avanza por fila o columna y no atraviesa piezas intermedias. |
| Dama | Combina el desplazamiento de torre y alfil, sin atravesar piezas intermedias. |
| Rey | Avanza una casilla en cualquier dirección. La seguridad frente a jaque se añade en T004. |

Para cualquier pieza, también se rechaza mover fuera de turno, mover desde una
casilla vacía o terminar sobre una pieza propia. Se permite capturar una pieza
rival si la geometría del movimiento es válida, pero el rey rival nunca se captura:
la partida termina por jaque mate, no retirando el rey del tablero. Un movimiento rechazado no produce
una posición nueva, así que no cambia el tablero original.

### Qué queda expresamente para otras tareas

- T004 añade jaque y evita movimientos que dejen expuesto al rey. Esta sección
  describe el alcance original de T003, que se amplió en la tarea siguiente.
- T005 implementará enroque, captura al paso y promoción. Un peón que llega a la
  última fila devuelve `SPECIAL_MOVE_REQUIRED`; no se deja en el tablero como peón.
- T006 añadirá mate, ahogado y tablas automáticas.

Esta separación evita introducir reglas especiales antes de que el movimiento
básico de cada pieza esté probado.

### Pruebas y evidencia

[`ChessRulesTest.java`](../../../../src/test/java/es/ulpgc/is2/chess/domain/ChessRulesTest.java)
contiene 28 pruebas con posiciones reales o preparadas a partir de ellas. Comprueban:

- movimiento válido e inválido de cada tipo de pieza;
- trayectorias bloqueadas de peones, torres, alfiles y damas;
- movimiento de caballo por encima de otras piezas;
- avance inicial de peón, movimiento negro en sentido contrario, captura diagonal
  y rechazo de captura recta, avance largo, retroceso y movimiento lateral;
- captura con peón y torre;
- turno equivocado, origen vacío, destino propio y movimiento a la misma casilla;
- rechazo de la captura del rey rival;
- que una jugada ilegal no altere la posición original.

Primero se ejecutaron los tests contra un validador provisional que rechazaba todos
los movimientos. El resultado fue rojo: las jugadas legales de prueba fallaron por
aserción, mostrando que los tests sí exigían comportamiento. Tras implementar el
validador, `./mvnw -Dtest=ChessRulesTest test` pasó las 28 pruebas.

### Revisión, verificación y cierre

En la revisión manual se detectó que aceptar la captura del rey permitiría
representar una situación que no existe en ajedrez: la partida termina por jaque
mate, no retirando el rey. Se añadió `KING_CAPTURE_NOT_ALLOWED` y una prueba que
prepara una posición con el rey rival en la trayectoria de una torre. Esta regla
es independiente de la comprobación de jaque y seguridad del rey que corresponde
a T004.

La suite completa pasó con `./mvnw clean verify`: 35 pruebas, cero fallos, cero
errores y cero pruebas omitidas. De ellas, 28 son de T003, cinco cubren el modelo
de T002 y dos comprueban el bootstrap de T001. `git diff --check` tampoco encontró
errores de espacios o finales de línea.

El plan asigna riesgo 1 a T003. No fue posible ejecutar la calibración automática
de riesgo porque el comando `rsc` no está disponible en este entorno; el código
se revisó directamente. La revisión no dejó hallazgos pendientes dentro del alcance
de T003. El cálculo automatizado de riesgo queda señalado como una limitación del
proceso, no como una validación ejecutada.

T003 queda completada en un commit exclusivo: `feat: validate basic chess piece
movement`. El identificador se consulta en el historial Git.

---

## T004 — Detectar jaque y proteger al rey

### Para qué se hizo

T003 verificaba la forma de mover cada pieza, pero aún permitía una jugada que
dejara al rey bajo ataque. También podía permitir que el rey caminara a una casilla
controlada por una pieza rival. T004 añade la regla de seguridad que hace falta
para aceptar solo las respuestas que resuelven el jaque y para evitar exponer al
rey con cualquier jugada.

### Detección de jaque

[`ChessRules.java`](../../../../src/main/java/es/ulpgc/is2/chess/domain/ChessRules.java)
expone `isInCheck(position, kingColor)`. Busca el rey del color indicado y verifica
si alguna pieza del color contrario ataca su casilla. La comprobación de ataques
es independiente de la legalidad del movimiento de esa pieza:

- Los peones atacan una casilla diagonal hacia delante, aunque esté vacía. Esto
  difiere de su avance, que es recto.
- El caballo usa el salto en forma de «L» y el rey ataca las casillas adyacentes.
- Torre, alfil y dama respetan sus líneas de ataque y no atraviesan piezas
  intermedias.
- Una pieza clavada a su propio rey sigue controlando sus casillas para el rey
  rival. Por ello, el algoritmo evalúa geometría y bloqueos sin preguntar si esa
  pieza podría moverse dejando a su propio rey en jaque.

### Cómo se validan las respuestas

`evaluateMove()` conserva las comprobaciones de T003 y calcula una posición nueva
de forma inmutable. Después comprueba el rey del jugador que mueve. Si sigue en
jaque, devuelve `IllegalMove(MOVE_LEAVES_KING_IN_CHECK)` en vez de aceptar la
posición candidata. La posición recibida no se modifica.

El mismo filtro permite las respuestas correctas de manera uniforme: capturar la
pieza que da jaque, interponer una pieza en la línea de ataque o mover el rey a
una casilla segura. También rechaza mover una pieza clavada si con ello descubre
un ataque contra el rey, y rechaza que el rey entre en una casilla atacada.
La regla también se aplica al rey negro, no solo al blanco.

### Límites de alcance

T004 no añade enroque, captura al paso ni promoción; esas reglas pertenecen a T005.
Tampoco determina mate, ahogado o tablas: T006 usará esta detección y la búsqueda
de jugadas legales para resolver los finales.

### Pruebas y evidencia

[`KingSafetyTest.java`](../../../../src/test/java/es/ulpgc/is2/chess/domain/KingSafetyTest.java)
contiene 14 pruebas. Cubren posición inicial, jaque por torre, alfil, dama,
caballo, peón y rey, ataques de peones en diagonal frente a casillas rectas,
detección para ambos colores, captura/bloqueo/escape como respuestas válidas,
movimiento que no responde al jaque, movimiento del rey a una casilla atacada,
pieza clavada y ataques de una pieza clavada. También verifica que rechazar una
jugada no cambie el tablero original.

Primero, las nuevas pruebas no compilaron porque faltaban `isInCheck()` y la causa
de rechazo de seguridad del rey. Tras añadir el contrato y el comportamiento,
`./mvnw -Dtest=KingSafetyTest test` pasó las 14 pruebas.

`./mvnw clean verify` pasó con 49 pruebas en total: 14 de T004, 28 de T003, cinco
de T002 y dos de bootstrap. `git diff --check` pasó. La tabla del plan asigna
nivel de riesgo 1 a T004; el ejecutable `rsc` no está disponible para recalcularlo
automáticamente. La revisión manual del dominio no dejó hallazgos pendientes.

**Commit:** `feat: prevent moves that leave king in check`.

---

## T005 — Aplicar enroque, captura al paso y promoción

### Para qué se hizo

Las reglas básicas de las piezas y la seguridad del rey ya estaban implementadas,
pero quedaban tres movimientos especiales de las Leyes del Ajedrez. T005 los añade
al validador sin sustituir el contrato de jugada existente.

### Estado que ahora conserva la posición

[`BoardPosition.java`](../../../../src/main/java/es/ulpgc/is2/chess/domain/BoardPosition.java)
guarda, además de las piezas y el turno:

- Los cuatro permisos de enroque. El permiso de cada lado se pierde para siempre
  al mover el rey, mover la torre de su casilla inicial o capturar esa torre en su
  casilla inicial. Volver a colocar una pieza en la casilla no recupera el permiso.
- La casilla objetivo de captura al paso, si existe. Solo se crea tras el avance
  inicial de dos casillas de un peón y desaparece al realizar cualquier jugada
  posterior.

`BoardPosition.initial()` inicia con los cuatro permisos y sin objetivo al paso.
La posición sigue siendo inmutable: cada transición produce un tablero y estado
nuevos.

### Enroque

[`CastleSide.java`](../../../../src/main/java/es/ulpgc/is2/chess/domain/CastleSide.java)
identifica el lado corto o largo. El rey se mueve dos casillas desde su casilla
inicial y la torre correspondiente se desplaza a la casilla que cruza el rey.
Antes de aceptarlo se exige que el permiso siga vigente, que el rey y la torre
estén en sus lugares, que el camino esté libre y que el rey no esté en jaque ni
atraviese una casilla atacada. La posición resultante también pasa por la
comprobación de seguridad de T004, lo que impide terminar en jaque.

La comprobación funciona para blancas y negras y para ambos lados. Mover el rey o
la torre de vuelta no restaura el permiso.

### Captura al paso

Se admite solo en la jugada inmediatamente posterior a que un peón rival avance
dos casillas y solo si el peón que captura queda junto a él. El peón capturador
termina en la casilla objetivo y el peón rival se elimina de la casilla que
atravesó, no de la casilla de destino. La transición candidata vuelve a pasar por
T004: si retirar ambos peones abre una línea de ataque contra el rey propio, la
captura se rechaza sin alterar la posición original.

### Promoción

[`Move.java`](../../../../src/main/java/es/ulpgc/is2/chess/domain/Move.java)
ahora acepta una opción de promoción. Las jugadas normales siguen pudiendo usar
el constructor de dos argumentos; para promover se indica dama, torre, alfil o
caballo. Al llegar a la última fila la elección es obligatoria. Se rechazan rey y
peón como piezas de promoción, y también se rechaza enviar una elección de
promoción en una jugada que no termina en esa fila. El peón se sustituye por la
pieza elegida en la posición resultante, tanto al avanzar como al capturar.

### Pruebas y evidencia

[`SpecialMovesTest.java`](../../../../src/test/java/es/ulpgc/is2/chess/domain/SpecialMovesTest.java)
contiene 23 pruebas:

- permisos iniciales, enroque corto y largo para ambos colores, movimiento de la
  torre y caminos bloqueados;
- rechazo del enroque estando en jaque, cruzando una casilla atacada o terminando
  en una casilla atacada;
- pérdida del permiso al mover rey/torre y al capturar una torre en su esquina;
- captura al paso para blancas y negras, expiración del derecho y rechazo cuando
  la captura expondría al rey;
- promoción blanca por avance a casilla vacía, promoción por captura, las cuatro
  piezas posibles, elección obligatoria y rechazo de rey, peón o elección
  prematura.

Las pruebas se escribieron antes de añadir las interfaces y el comportamiento; la
primera ejecución falló al compilar porque aún no existían los permisos de
enroque, el objetivo al paso ni la elección de promoción. Tras la implementación,
`./mvnw -Dtest=SpecialMovesTest test` pasó las 23 pruebas.

La comprobación completa `./mvnw clean verify` pasó con 72 pruebas: 23 de T005,
14 de T004, 28 de T003, cinco de T002 y dos de bootstrap. `git diff --check` pasó.
El plan asigna riesgo 1 a T005; el ejecutable `rsc` no está disponible para un
cálculo automatizado. La revisión manual de los cambios y de sus casos límite no
dejó hallazgos pendientes.

**Commit:** `feat: implement special chess moves`.

---

## T006 — Detectar finales y tablas automáticas

### Para qué se hizo

El motor ya podía validar movimientos ordinarios y especiales, pero no decía
cuándo la partida había terminado. T006 consulta las jugadas legales restantes y
el historial para detectar mate, ahogado y las tablas que el alcance exige que
sean automáticas.

### Contrato del resultado

[`ChessRules.java`](../../../../src/main/java/es/ulpgc/is2/chess/domain/ChessRules.java)
expone:

```text
evaluateOutcome(position, history) -> GameOutcome
```

[`GameOutcome.java`](../../../../src/main/java/es/ulpgc/is2/chess/domain/GameOutcome.java)
separa tres conceptos:

- [`GameStatus.java`](../../../../src/main/java/es/ulpgc/is2/chess/domain/GameStatus.java):
  la partida sigue `ACTIVE` o ya está `FINISHED`.
- [`GameResult.java`](../../../../src/main/java/es/ulpgc/is2/chess/domain/GameResult.java):
  blancas ganan, negras ganan o tablas.
- [`GameOutcomeCause.java`](../../../../src/main/java/es/ulpgc/is2/chess/domain/GameOutcomeCause.java):
  identifica `CHECKMATE`, `STALEMATE`, `DEAD_POSITION`,
  `FIVEFOLD_REPETITION` o `SEVENTY_FIVE_MOVE_RULE`.

Un resultado activo no contiene ganador ni causa; una partida terminada siempre
contiene ambos. Se usan `Optional` para que ese estado se exprese sin valores
nulos.

### Detección de mate y ahogado

El motor busca si el jugador al turno tiene al menos una jugada legal. Prueba las
casillas de destino mediante el mismo `evaluateMove()` usado por el resto del
dominio. Para un peón que puede llegar a la última fila, examina las cuatro
promociones legales, no solo el movimiento sin elección.

Si no hay jugadas legales y el rey está en jaque, es mate y gana el contrario.
Si no hay jugadas legales y el rey no está en jaque, es ahogado y el resultado es
tablas. Reutilizar el validador hace que el enroque, las capturas al paso, la
promoción y la seguridad del rey cuenten también al determinar si queda alguna
jugada.

### Posición muerta

La detección automática reconoce estas configuraciones de material en las que no
se puede alcanzar mate:

- solo quedan los dos reyes;
- queda un único alfil o caballo además de los reyes;
- quedan solo alfiles y todos están en casillas del mismo color;

Una torre, una combinación de alfil y caballo, alfiles de colores de casilla
opuestos, dos caballos contra un rey u otra combinación no reconocida no se
declara muerta por material; el resultado sigue activo salvo que opere otra regla.
En particular, dos caballos no pueden forzar el mate contra un rey solo, pero
existe una secuencia legal de mate si el defensor coopera; eso no satisface la
definición de posición muerta. Esta distinción evita confundir «no se puede forzar
el mate» con «el mate es imposible».

### Repetición y estado de la posición

[`MoveRecord.java`](../../../../src/main/java/es/ulpgc/is2/chess/domain/MoveRecord.java)
registra el número de medio movimiento (*ply*), la jugada y la posición inmutable
que quedó después. El medio movimiento cuenta una jugada de un solo color.
El historial debe empezar en el ply 1 y ser continuo.

[`PositionKey.java`](../../../../src/main/java/es/ulpgc/is2/chess/domain/PositionKey.java)
compara las piezas, quién tiene el turno, los permisos de enroque y la oportunidad
de captura al paso. No basta con que las piezas estén en las mismas casillas:
perder el derecho de enroque cambia las jugadas disponibles. La casilla al paso
solo distingue posiciones cuando el jugador puede efectuar legalmente esa captura;
si el peón está clavado y capturar expondría al rey, esa oportunidad no cambia la
posición a efectos de repetición. El contador de medio movimientos no forma parte
de esta clave.

La posición inicial cuenta como la primera aparición. La quinta aparición de la
misma posición termina automáticamente en tablas.

### Regla de setenta y cinco movimientos y precedencia

[`BoardPosition.java`](../../../../src/main/java/es/ulpgc/is2/chess/domain/BoardPosition.java)
conserva el contador de medios movimientos. Una jugada de peón o cualquier
captura lo reinicia a cero; otra jugada lo incrementa. Al llegar a 150 medios
movimientos sin peón ni captura —75 movimientos por cada lado— la partida termina
en tablas.

El orden de evaluación es importante: primero se buscan las jugadas legales y se
detectan mate o ahogado. Por eso un mate producido justo al alcanzar el umbral de
150 medios movimientos gana y no se sustituye por tablas. Después se comprueban
posición muerta, quinta repetición y, por último, la regla de 75 movimientos.

### Pruebas y evidencia

[`GameOutcomeTest.java`](../../../../src/test/java/es/ulpgc/is2/chess/domain/GameOutcomeTest.java)
contiene 22 pruebas. Cubren:

- mate con victoria de cada color y ahogado;
- material muerto por reyes solos, un alfil o caballo y alfiles del mismo color
  de casilla;
- material que no debe declararse muerto: dos caballos contra rey solo, alfiles
  opuestos, torre y combinación alfil-caballo;
- quinta repetición, cuatro apariciones insuficientes, lado al turno, permisos de
  enroque y disponibilidad legal de captura al paso;
- umbral 149/150, incremento del contador y reinicio por jugada de peón, captura
  ordinaria o captura al paso;
- precedencia del mate sobre la regla de 75 movimientos, resultado activo sin
  final automático e historial con numeración de ply discontinua.

La primera ejecución de `./mvnw -Dtest=GameOutcomeTest test` falló en compilación
porque todavía no existían `MoveRecord`, `GameOutcome` ni sus tipos de resultado.
Después de implementar el contrato y el comportamiento, la suite focalizada pasó
con 22 pruebas. Durante la revisión, una prueba de repetición con captura al paso
no disponible reveló que había que contar por separado la instantánea actual
cuando su estado bruto difiere del último registro, aunque ambas posiciones sean
equivalentes según las reglas; se corrigió y la prueba quedó verde.

Una revisión final detectó que dos caballos contra rey solo no deben clasificarse
como posición muerta: aunque no se pueda forzar mate, sí puede existir una
secuencia legal de mate si el defensor coopera. Se quitó esa detección optimista y
se añadió una prueba que exige que la posición permanezca activa.

`./mvnw clean verify` pasó con 94 pruebas: 22 de T006, 23 de T005, 14 de T004,
28 de T003, cinco de T002 y dos de bootstrap. `git diff --check` pasó. El plan
asigna riesgo 1 a T006; `rsc` no está disponible para recalcularlo
automáticamente. La revisión manual comprobó especialmente la precedencia de
mate, la clave de repetición y el reinicio del contador; no quedan hallazgos
pendientes.

**Commit:** `feat: detect automatic chess game outcomes`.

**Corrección posterior:** `fix: preserve possible knight mates`.

---

## T007 — Crear, listar y unir jugadores a salas

### Para qué se hizo

El dominio ya conoce las reglas del ajedrez, pero todavía no había una partida
compartida entre dos personas. T007 introduce la sala como contenedor de dos
plazas, con una sesión temporal por jugador y una operación de aplicación para
crear, consultar y unirse.

Esta tarea se limita a la identidad básica de la sala y sus participantes.
Validar turnos y jugadas se hará en T008; presencia y reanudación, en T009; la
persistencia en SQLite, en T010; y las rutas HTTP, en T011. El repositorio de esta
tarea es solo un doble de memoria para probar el caso de uso.

### Modelo de sala

[`Room.java`](../../../../src/main/java/es/ulpgc/is2/chess/domain/Room.java)
es un agregado inmutable que conserva código, id de partida, estado y jugadores.
La lista de jugadores se copia al construirlo. El constructor protege las
invariantes del modelo:

- toda sala tiene uno o dos jugadores, nunca cero ni más de dos;
- el anfitrión ocupa blancas;
- una sala con un jugador está `WAITING`;
- una sala con dos jugadores está `PLAYING`, y el segundo ocupa negras;
- dos participantes de la misma sala no pueden compartir el mismo token de sesión.

[`RoomPlayer.java`](../../../../src/main/java/es/ulpgc/is2/chess/domain/RoomPlayer.java)
mantiene alias, token temporal y color asignado. [`RoomStatus.java`](../../../../src/main/java/es/ulpgc/is2/chess/domain/RoomStatus.java)
define los estados de sala. Al cerrar T007, las salas ocupadas estaban en
`PLAYING`; T008 amplía el modelo con `FINISHED` y añade posición, historial,
resultado y oferta pendiente al agregado.

### Caso de uso y resultados

[`RoomService.java`](../../../../src/main/java/es/ulpgc/is2/chess/application/RoomService.java)
coordina las tres operaciones:

- `createRoom(alias)` recorta el alias, valida su longitud, genera código/id/token,
  crea una sala `WAITING` con anfitrión blancas y devuelve `RoomCreated`;
- `listOpenRooms()` publica solo salas `WAITING`, con alias del anfitrión y una
  plaza libre. Ordena por código para que el resultado sea estable;
- `joinRoom(roomCode, alias)` normaliza el código, valida alias y sala, asigna
  negras al invitado y cambia la sala a `PLAYING`.

Los resultados son tipos explícitos, no errores genéricos: `InvalidInput`
identifica la causa de validación; `RoomNotFound` separa un código válido sin
coincidencia; `RoomFull` representa una sala que ya ocupó sus dos plazas.
`RoomCreated` y `RoomJoined` devuelven el código, id de partida, token individual
y color asignado. La interfaz futura podrá traducir estos resultados a HTTP sin
que el servicio dependa de Javalin ni de JSON.

El alias temporal se recorta y debe contener de 1 a 32 puntos de código Unicode.
El límite de 32 fue confirmado antes de implementar T007. Los códigos de sala
tienen seis caracteres alfanuméricos en mayúsculas; al unirse se aceptan también
minúsculas y espacios externos, que se normalizan. Un código mal formado produce
`InvalidInput`; uno bien formado pero inexistente produce `RoomNotFound`.

### Puerto de persistencia y generación de identificadores

[`RoomRepository.java`](../../../../src/main/java/es/ulpgc/is2/chess/application/RoomRepository.java)
es el puerto de salida. `RoomService` solo conoce ese contrato: puede guardar un
código si aún no existe, buscar por código, listar salas y reemplazar un agregado
solo si no cambió desde que se leyó. El último método evita que dos uniones
concurrentes sobrescriban la plaza de la otra persona. Si la operación pierde la
carrera, el servicio vuelve a leer la sala y devuelve `RoomFull` si el rival ya
entró.

[`RoomIdGenerator.java`](../../../../src/main/java/es/ulpgc/is2/chess/application/RoomIdGenerator.java)
separa la creación de identificadores de la lógica del caso de uso. La
implementación [`SecureRoomIdGenerator.java`](../../../../src/main/java/es/ulpgc/is2/chess/application/SecureRoomIdGenerator.java)
usa `SecureRandom` para un código de seis caracteres y UUID aleatorios para id de
partida y token de sesión. El repositorio impide reutilizar un código ocupado; si
hay una colisión, el servicio vuelve a generarlo hasta diez veces. Si el generador
o el repositorio fallan de forma inesperada, el caso de uso no devuelve un
resultado de éxito ficticio.

La lista pública contiene solo código, alias del anfitrión y plazas disponibles;
no revela los tokens de sesión. El token identifica la sesión temporal en el
mismo navegador, no una cuenta ni una identidad verificada.

### Pruebas y evidencia

[`RoomServiceTest.java`](../../../../src/test/java/es/ulpgc/is2/chess/application/RoomServiceTest.java)
contiene nueve pruebas con un `FakeRoomRepository` sincronizado y un generador de
ids determinista. Comprueba:

- creación, alias recortado, color blanco y estado inicial;
- rechazo de alias vacío y de 33 caracteres, y aceptación de 32 puntos de código
  tanto ASCII como caracteres Unicode suplementarios;
- lista de salas que excluye las que ya se llenaron;
- unión como negras, token distinto, normalización del código y transición a
  `PLAYING`;
- diferencia entre código mal formado, sala inexistente y sala llena;
- rechazo de un tercer jugador sin alterar a los dos primeros;
- colisión de código sin reemplazar la sala existente;
- conflicto concurrente al ocupar la última plaza, sin sobrescribir al jugador
  que llegó primero.

La primera ejecución de `./mvnw -Dtest=RoomServiceTest test` falló al compilar
porque todavía no existían `RoomService`, el agregado de sala, el puerto ni los
resultados tipados. Después de implementar el modelo y el caso de uso, las nueve
pruebas focalizadas pasaron. La prueba del límite Unicode confirma que los
caracteres suplementarios se cuentan como puntos de código, no como dos unidades
UTF-16. La prueba de carrera también comprueba que el puerto
permite actualizar solo si el agregado sigue siendo la misma versión leída.

`./mvnw clean verify` pasó con 103 pruebas en total, incluidas las nueve de T007;
`git diff --check` pasó. La revisión manual confirmó que la lista no expone
tokens, que no se reemplaza una sala con código repetido y que una unión
concurrente no puede desalojar al primer invitado. La persistencia real, HTTP y
autenticación de operaciones posteriores quedan deliberadamente fuera de esta
tarea.

**Commit:** `feat: create and join chess rooms`.

---

## T008 — Registrar jugadas y gestionar ofertas de tablas

### Para qué se hizo

T007 permitía que dos jugadores ocuparan la misma sala, pero todavía no podían
avanzar una partida compartida ni acordar tablas. T008 conecta la sala con el
motor de reglas del dominio y añade las acciones de jugar, ofrecer tablas y
aceptar o rechazar una oferta.

Esta tarea deja la persistencia real, HTTP, latidos y reanudación para tareas
posteriores. El cambio actual prepara el agregado y su puerto para que T010 pueda
guardar de forma transaccional el estado completo.

### Estado de partida e instantánea pública

[`Room.java`](../../../../src/main/java/es/ulpgc/is2/chess/domain/Room.java)
ahora contiene posición, lista ordenada de [`MoveRecord`](../../../../src/main/java/es/ulpgc/is2/chess/domain/MoveRecord.java),
[`GameOutcome`](../../../../src/main/java/es/ulpgc/is2/chess/domain/GameOutcome.java)
y una oferta pendiente identificada por el color que la realizó. Estos datos se
reemplazan juntos como un único agregado inmutable. La sala puede estar `WAITING`,
`PLAYING` o `FINISHED`; el estado de la partida no puede contradecir el estado de
la sala. Una sala finalizada no mantiene ofertas abiertas.

[`RoomState.java`](../../../../src/main/java/es/ulpgc/is2/chess/application/RoomState.java)
es la proyección que reciben los casos de uso: incluye posición, turno, historial,
resultado y color que ofreció tablas. No incluye alias ni tokens de sesión; el
token se usa para autorizar la acción, no se devuelve como parte del estado.

### Jugadas legales

`RoomService.playMove(roomCode, playerSessionId, move)` busca la sala y verifica
que exista, que el token pertenezca a uno de sus dos jugadores, que la partida
haya comenzado y no haya terminado, y que ese jugador tenga el turno. Después
reutiliza `ChessRules.evaluateMove`, sin duplicar la legalidad en el caso de uso.

Una jugada ilegal devuelve `InvalidMove` con el motivo estable del dominio. Un
movimiento fuera de turno devuelve `NotYourTurn`; sesión no reconocida,
partida todavía no iniciada, sala inexistente y partida finalizada tienen
resultados distintos. Ninguno de esos rechazos altera la posición ni el
historial.

Tras una jugada legal, el servicio agrega un `MoveRecord` con el ply siguiente,
la jugada y la posición resultante. Pasa el historial actualizado a
`ChessRules.evaluateOutcome`; así se detectan en el mismo flujo mate, ahogado,
posición muerta, quinta repetición y regla de 75 movimientos. Si el resultado
termina la partida, el estado de sala pasa a `FINISHED` y una oferta pendiente se
limpia.

### Sustitución atómica del agregado

El puerto [`RoomRepository`](../../../../src/main/java/es/ulpgc/is2/chess/application/RoomRepository.java)
ya ofrecía `replaceIfUnchanged(previous, updated)`. T008 lo usa para guardar en
una única sustitución la posición, el registro de la jugada, el resultado y el
estado de la oferta. Si otra acción ganó la carrera y cambió la sala, el servicio
vuelve a leerla y reevalúa turno y legalidad; no pisa la versión más nueva con
una respuesta calculada sobre datos viejos.

Esto garantiza consistencia del agregado a través del puerto, pero no afirma que
ya exista persistencia SQLite. La implementación real de la transacción y su
prueba de reinicio pertenecen a T010.

### Oferta y respuesta de tablas

[`DrawResponse.java`](../../../../src/main/java/es/ulpgc/is2/chess/domain/DrawResponse.java)
define `ACCEPT` y `REJECT`. `offerDraw` registra el color del jugador que ofrece,
solo durante una partida activa. No se permite una segunda oferta mientras haya
una pendiente.

`respondToDrawOffer` solo acepta la respuesta del rival: el propio oferente no
puede aceptar ni rechazar su oferta. Aceptar crea un resultado de tablas con causa
`AGREEMENT`, pasa la sala a `FINISHED` y limpia la oferta. Rechazar limpia la
oferta pero conserva la partida activa y la posición.

Si el oferente realiza una jugada legal mientras la oferta está pendiente, esta
permanece para que el rival pueda responder. Si el destinatario hace una jugada
legal, la oferta se considera rechazada y desaparece. Una jugada ilegal no la
borra. Una partida terminada no acepta movimientos ni nuevas respuestas/ofertas.

### Resultados explícitos

[`RoomOperationResult.java`](../../../../src/main/java/es/ulpgc/is2/chess/application/RoomOperationResult.java)
agrupa los resultados de las operaciones de juego. Los casos de error se
representan con tipos dedicados: `InvalidSession`, `GameNotStarted`,
`GameFinished`, `NotYourTurn`, `InvalidMove`, `DrawOfferAlreadyPending`,
`NoPendingDrawOffer` y `NotDrawOfferRecipient`. Esto deja a T011 convertir cada
resultado en el código HTTP documentado, sin introducir transporte en el servicio.

### Pruebas y evidencia

[`MoveServiceTest.java`](../../../../src/test/java/es/ulpgc/is2/chess/application/MoveServiceTest.java)
contiene seis pruebas y [`DrawOfferTest.java`](../../../../src/test/java/es/ulpgc/is2/chess/application/DrawOfferTest.java)
contiene ocho. En conjunto verifican:

- jugada legal que cambia posición, turno e historial en el mismo agregado;
- turno equivocado y jugada ilegal sin mutación;
- sala inexistente y token inválido;
- mate del loco (*Fool's Mate*) como resultado final, y rechazo de una
  jugada posterior;
- conflicto de actualización concurrente: el servicio vuelve a leer y no
  sobrescribe la jugada ya registrada;
- oferta visible por color, prevención de oferta duplicada y prohibición de que
  el propio oferente responda;
- aceptación por el rival como tablas por acuerdo, y rechazo que conserva el
  juego activo;
- oferta que sobrevive a la jugada del oferente y se limpia cuando mueve el
  destinatario;
- rechazo cuando no hay oferta y errores para sala/sesión inexistentes;
- prohibición de ofrecer o responder cuando la partida ya terminó.

La primera ejecución de `./mvnw -Dtest=MoveServiceTest,DrawOfferTest test` falló
al compilar porque aún no existían las operaciones de jugada/oferta, el resultado
`RoomState` ni la causa `AGREEMENT`. Después de la implementación,
`./mvnw -Dtest=RoomServiceTest,MoveServiceTest,DrawOfferTest test` pasó con 23
pruebas: nueve de T007, seis de movimientos y ocho de ofertas.

`./mvnw clean verify` pasó con 117 pruebas. `git diff --check` pasó. La revisión
manual confirmó que el estado de resultado, posición, historial y oferta se
transporta como agregado único, que el servicio no devuelve tokens y que las
ofertas tienen el ciclo de vida especificado. SQLite y el contrato HTTP aún no
están implementados; corresponden a T010 y T011.

**Commit:** `feat: record moves and handle draw offers`.

---

## T009 — Registrar presencia y permitir reanudación

### Para qué se hizo

El jugador puede cerrar la pestaña o perder conexión sin que la partida deba
terminar. T009 registra cuándo se recibió el último latido (*heartbeat*) de cada
sesión, muestra si el rival sigue conectado y permite volver a cargar el estado
con el token temporal ya asignado. No se elimina la sala, no se invalida el token
y no se adjudica una derrota por desconexión.

### Último latido por jugador

[`RoomPlayer.java`](../../../../src/main/java/es/ulpgc/is2/chess/domain/RoomPlayer.java)
guarda `lastHeartbeatAt`, un `Instant` que representa el instante del último
latido confirmado. La sala inicializa el anfitrión al crearla y al unirse el
rival se registra su hora inicial; por eso una sesión nueva comienza conectada,
sin esperar su primer latido periódico.

[`Room.java`](../../../../src/main/java/es/ulpgc/is2/chess/domain/Room.java)
añade `recordHeartbeat(sessionId, instant)`. Devuelve un agregado nuevo con la
marca temporal del jugador actualizado; posición, historial, resultado y oferta
pendiente permanecen iguales. Si el token no pertenece a la sala, el modelo
rechaza esa actualización.

### Reloj controlable y regla de 10 segundos

[`RoomService.java`](../../../../src/main/java/es/ulpgc/is2/chess/application/RoomService.java)
recibe un `Clock`. En producción, el constructor habitual usa UTC del sistema; las
pruebas pueden inyectar un reloj controlado sin pausas ni esperas reales.

[`RoomState.java`](../../../../src/main/java/es/ulpgc/is2/chess/application/RoomState.java)
expone `opponentPresence` como `Optional<PlayerPresence>`:

- si la sala espera al rival, no existe presencia de oponente y el valor está
  vacío;
- con dos jugadores, el rival está `ONLINE` mientras hayan transcurrido menos de
  10 segundos desde su último latido;
- al llegar exactamente a los 10 segundos o superarlos, aparece como
  `DISCONNECTED`.

El estado `DISCONNECTED` es informativo. No cambia `RoomStatus`, `GameOutcome`,
posición, historial ni oferta pendiente.

### Consultar y reanudar con la sesión existente

`getRoomState(roomCode, playerSessionId)` comprueba que la sala exista y que el
token pertenezca a uno de sus participantes. Si las comprobaciones pasan,
devuelve la posición, turno, historial, resultado, oferta y presencia actual del
rival. El token previo sirve para recuperar la misma partida después de una
ausencia larga; la consulta no crea otro jugador ni reinicia el tablero.

`heartbeat(roomCode, playerSessionId)` valida la misma asociación sala-sesión y
actualiza solo el último latido de quien hizo la petición. El adaptador HTTP y el
frontend que enviarán esas peticiones periódicas se implementan en tareas
posteriores; el intervalo acordado para ellas es un segundo.

Si una marca de latido se intenta guardar simultáneamente con otra modificación
del juego, el puerto compara la versión anterior del agregado. Ante conflicto, el
servicio vuelve a leerlo y aplica la actualización sobre la versión más reciente;
no pisa una jugada, una oferta ni el estado de otro jugador.

### Salas abiertas y anfitrión ausente

La lista pública sigue mostrando solo salas `WAITING`. A partir de T009 también
oculta las salas cuyo anfitrión lleva 10 segundos o más sin latir; la sala y la
partida se conservan para que el anfitrión pueda regresar. Un latido válido
reciente vuelve a hacerla visible. Las salas `PLAYING` no se eliminan por la
desconexión de ninguno de sus participantes.

### Pruebas y evidencia

[`SessionTest.java`](../../../../src/test/java/es/ulpgc/is2/chess/application/SessionTest.java)
contiene siete pruebas con un reloj mutable. Comprueba:

- presencia activa antes del umbral y desconectada exactamente a los 10 segundos;
- diez latidos espaciados un segundo que mantienen al jugador en línea;
- que un latido recupera la presencia sin alterar posición, historial o resultado;
- que una sesión existente recupera el estado después de 60 segundos, mantiene el
  mismo código/partida y puede volver a enviar latidos;
- presencia de rival vacía mientras la sala está esperando;
- anfitrión ausente oculto de la lista pública, pero con su sala conservada y
  restaurada a la lista tras un latido;
- errores por sala y token inexistentes.

La primera ejecución de `./mvnw -Dtest=SessionTest test` falló al compilar porque
todavía no existían `getRoomState`, `heartbeat`, `PlayerPresence` ni el constructor
con reloj inyectable. Después de implementarlos, la selección focalizada pasó:
7 pruebas de T009 más 23 de salas, movimientos y ofertas relacionadas.

`./mvnw clean verify` pasó con 124 pruebas. `git diff --check` pasó. La revisión
manual confirmó que el umbral es inclusivo, la desconexión no finaliza ni borra
una partida y que el token no se rota al reanudar. SQLite, HTTP y el envío real de
latidos cada segundo aún corresponden a tareas posteriores.

**Commit:** `feat: track player presence and resume sessions`.

---

## T010 — Persistir salas y partidas en SQLite

### Para qué se hizo

Hasta T009, el puerto `RoomRepository` permitía que los casos de uso leyeran y
actualizaran salas, pero todavía no había almacenamiento duradero. Si el proceso
se reiniciaba, las salas, los jugadores, las partidas y su estado se perdían.
T010 añade el adaptador SQLite que implementa ese puerto y permite recuperar el
agregado completo después de cerrar y volver a abrir el repositorio.

La persistencia incluye tanto la sala como la partida que contiene: código de sala,
identificador de juego, estado, jugadores y tokens temporales, marcas de latido,
posición actual, historial de movimientos y posiciones posteriores a cada
movimiento, resultado y causa de finalización y oferta de tablas pendiente. De este
modo, una escritura no guarda el tablero por separado de su histórico o del
resultado que produjo.

### Puerto y adaptador

[`RoomRepository.java`](../../../../src/main/java/es/ulpgc/is2/chess/application/RoomRepository.java)
es el puerto de salida definido por la aplicación. La infraestructura lo
implementa sin cambiar los servicios de sala:

- `saveIfAbsent` crea una sala solo si su código no existe;
- `findByCode` recupera una sala o informa que no existe mediante `Optional`;
- `findAll` devuelve las salas en orden estable por código;
- `replaceIfUnchanged` reemplaza la versión anterior solo si todavía coincide con
  la almacenada.

[`SqliteRoomRepository.java`](../../../../src/main/java/es/ulpgc/is2/chess/infrastructure/SqliteRoomRepository.java)
crea la tabla `rooms`, con el código como clave primaria y un campo de contenido
JSON. Cada agregado completo queda en una única fila. La inserción y la
actualización de esa fila son operaciones atómicas de SQLite: posición, historial,
oferta y resultado se escriben como una sola unidad, no como varias escrituras que
podrían dejar una partida a medias.

El reemplazo usa una actualización condicional equivalente a comparar e
intercambiar (*compare-and-set* o CAS): la sentencia SQL escribe la versión nueva
solo cuando el código y el contenido anterior coinciden. Si otra operación ya
guardó un estado posterior, no se sobrescribe y el método devuelve `false`. La
comparación se hace sobre el JSON canónico del agregado anterior, no mediante la
igualdad Java de `Room` o `BoardPosition`; el serializador produce las piezas y los
derechos de enroque en un orden fijo.

El adaptador normaliza la ruta de base de datos, crea los directorios padre que
falten e inicializa el esquema. Cada conexión aplica un tiempo de espera de cinco
segundos para contención de SQLite. Un fallo al crear directorios, ejecutar SQL o
decodificar datos persistidos se comunica con
[`RoomRepositoryException.java`](../../../../src/main/java/es/ulpgc/is2/chess/infrastructure/RoomRepositoryException.java);
no se convierte en una sala inexistente ni en un resultado vacío que oculte el
problema.

### Formato JSON y reconstrucción del dominio

[`RoomJsonCodec.java`](../../../../src/main/java/es/ulpgc/is2/chess/infrastructure/RoomJsonCodec.java)
es el límite entre el agregado de dominio y el formato de almacenamiento. Codifica
los valores de dominio a DTO internos, con nombres de enumeraciones y
coordenadas de casilla explícitas; no añade dependencias de Gson ni SQLite al
dominio ni a los casos de uso.

La posición serializa las piezas, el jugador al que le toca, los derechos de
enroque, la casilla objetivo de captura al paso y el contador de jugadas sin
captura ni movimiento de peón. Cada registro histórico conserva el movimiento, su
número de ply y la posición resultante. También se guardan las marcas temporales
de latido como instantes ISO-8601. Al leer, el codec reconstruye los objetos y
enumera los datos inválidos como error de persistencia.

Para reconstruir una posición existente desde la capa de infraestructura,
[`BoardPosition.java`](../../../../src/main/java/es/ulpgc/is2/chess/domain/BoardPosition.java)
expone `reconstruct(...)`. El tipo
[`CastlingRight.java`](../../../../src/main/java/es/ulpgc/is2/chess/domain/CastlingRight.java)
también es accesible para el codec; esta visibilidad permite representar todos los
derechos sin filtrar tipos de infraestructura al dominio.

### Pruebas y evidencia

[`SqliteRoomRepositoryTest.java`](../../../../src/test/java/es/ulpgc/is2/chess/infrastructure/SqliteRoomRepositoryTest.java)
usa una base SQLite temporal real. Sus nueve casos comprueban:

1. sala, jugadores, posición, movimiento, histórico y oferta pendiente tras abrir
   otra instancia del repositorio;
2. aceptación de tablas, resultado y causa de acuerdo después de reiniciar;
3. unicidad del código y orden estable de la lista;
4. rechazo de una actualización obsoleta sin pisar el estado concurrente;
5. aceptación de snapshots equivalentes reconstruidos, aunque sean objetos
   distintos en memoria;
6. ausencia normal para un código inexistente y persistencia de una sala abierta;
7. conservación de derechos de enroque, contador y objetivo al paso, también en
   las posiciones históricas;
8. error explícito ante un contenido JSON corrupto;
9. error explícito cuando no se puede crear el directorio de la base.

La primera ejecución encontró que la implementación del adaptador aún no existía;
al añadirlo aparecieron y se corrigieron incompatibilidades de acceso entre
paquetes. La ampliación posterior de la prueba también evitó depender de getters
internos no públicos del modelo: obtiene las piezas con `pieceAt` y reconstruye
los derechos con los valores del dominio.

La prueba focalizada
`./mvnw -Dtest=SqliteRoomRepositoryTest test` pasó con 9 pruebas. Después,
`./mvnw clean verify` compiló con `--release 21` y pasó las 133 pruebas del
proyecto. `git diff --check` no detectó errores de espacios. Maven mostró avisos
de compatibilidad del entorno JDK 27 y SQLite JDBC, pero no fallos de compilación
ni de pruebas.

### Alcance y siguiente paso

T010 deja listo el almacenamiento durable detrás del puerto existente. No arranca
todavía un servidor HTTP ni configura la aplicación para elegir esta implementación
en ejecución; la API REST y su integración corresponden a T011. La UI y el flujo
de dos navegadores también quedan para las tareas posteriores.

**Commit:** `feat: persist chess rooms in SQLite`.

---

## T011 — Exponer las operaciones del backend mediante REST

### Para qué se hizo

T007–T010 dejaron los casos de uso listos para crear y unir salas, consultar el
estado de una partida, registrar jugadas, ofrecer tablas y mantener la presencia.
T011 añade el adaptador de entrada HTTP que traduce peticiones y respuestas JSON
al servicio de aplicación. La API usa HTTP local y Javalin; las reglas de ajedrez,
`RoomService` y el repositorio no dependen de rutas ni tipos de Javalin.

[`ChessApplication.java`](../../../../src/main/java/es/ulpgc/is2/chess/ChessApplication.java)
ahora compone la aplicación en ejecución: crea el repositorio SQLite en
`data/chess.db`, lo entrega a `RoomService` junto al generador seguro de
identificadores y arranca la API en el puerto `8080`. La carpeta `data/` y sus
archivos de base de datos están ignorados por Git.

### Rutas implementadas

[`RoomHttpApi.java`](../../../../src/main/java/es/ulpgc/is2/chess/infrastructure/http/RoomHttpApi.java)
conecta las rutas con `RoomService`:

| Método y ruta | Entrada | Respuesta correcta |
|---|---|---|
| `POST /api/rooms` | `{ "alias": "..." }` | `201` con código, partida, token temporal y color |
| `GET /api/rooms` | Sin cuerpo | `200` con la lista JSON de salas esperando |
| `POST /api/rooms/{roomCode}/join` | `{ "alias": "..." }` | `200` con los datos de la sesión negra |
| `GET /api/rooms/{roomCode}` | Sesión en `Authorization` | `200` con posición, estado, histórico reciente, oferta y presencia |
| `POST /api/rooms/{roomCode}/moves` | `{ "from": "e2", "to": "e4", "promotion": null }` + sesión | `200` con el estado resultante |
| `POST /api/rooms/{roomCode}/draw-offers` | Sin cuerpo + sesión | `200` con la oferta pendiente |
| `POST /api/rooms/{roomCode}/draw-offers/response` | `{ "response": "ACCEPT" }` o `{ "response": "REJECT" }` + sesión | `200` con el estado actualizado |
| `POST /api/rooms/{roomCode}/heartbeat` | Sin cuerpo + sesión | `200` con la presencia del rival |

El token se transmite como `Authorization: Bearer <playerSessionId>`. No se
incluye en la ruta ni en los parámetros de consulta. La respuesta de estado no
devuelve el token ni la lista interna de jugadores. Solo las respuestas de crear
y unirse devuelven el token de esa nueva sesión al navegador que lo acaba de
recibir.

El DTO JSON del estado contiene el estado explícito `WAITING`, `PLAYING` o
`FINISHED`, la posición completa (piezas por coordenada, turno, derechos de
enroque, objetivo al paso y contador), la lista `recentMoves`, el resultado y su
causa, `pendingDrawOfferFrom` y `opponentPresence`. Los valores opcionales se
representan como `null` para que la forma de respuesta sea estable incluso antes
de ofrecer tablas o de terminar una partida.

Para no inferir si una sala está esperando a partir de la presencia del oponente,
[`RoomState.java`](../../../../src/main/java/es/ulpgc/is2/chess/application/RoomState.java)
ahora expone `RoomStatus` como dato propio del caso de uso. La interfaz de
aplicación sigue sin depender de HTTP.

### Validación y errores

Las entradas JSON se validan antes de llamar al servicio: el cuerpo debe ser un
objeto JSON, los campos requeridos deben existir y tener el tipo esperado, las
coordenadas deben ser casillas del tablero y promoción debe venir como texto o
`null`. `promotion` se exige aunque no haya promoción; por eso una jugada normal
envía `"promotion": null`. Las operaciones de oferta y latido no aceptan cuerpo.
El código de sala de la ruta debe tener seis caracteres alfanuméricos.

Los errores siguen un sobre estable `{ "code": "...", "message": "..." }` y los
mensajes dirigidos al cliente están en español:

- `400`: JSON o campos incompletos/malformados, alias inválido, código mal
  formado o jugada ilegal. Una jugada ilegal no altera tablero ni histórico.
- `403`: token ausente o sesión que no pertenece a la sala.
- `404`: sala inexistente; las rutas desconocidas también responden con error
  JSON, sin página de diagnóstico del servidor.
- `409`: sala llena, partida sin iniciar o finalizada, turno incorrecto, oferta
  duplicada o respuesta a una oferta inexistente/de otro jugador.
- `500`: fallo interno con mensaje genérico. El cuerpo no incluye trazas,
  excepciones, tokens ni rutas del equipo; el log registra únicamente el tipo
  de excepción.

La distinción entre petición inválida y conflicto de estado sigue el contrato
aprobado: una jugada ilegal devuelve `400`; por ejemplo, jugar fuera de turno es
un conflicto de estado y devuelve `409`.

### CORS y frontera de arquitectura

Javalin permite CORS únicamente desde `http://localhost:8000`, el origen local
documentado para el frontend. La prueba comprueba tanto el origen permitido como
uno externo, además de la solicitud previa (*preflight*) que anuncia `Authorization`
y `Content-Type`. No se habilitan cookies ni credenciales de navegador.

El adaptador HTTP transforma JSON en valores de aplicación (`Move`,
`DrawResponse`) y convierte resultados de `RoomService` a estados HTTP y DTOs.
No se introdujeron dependencias de Javalin en dominio, SQLite ni servicios. El
frontend todavía no consume la API: su puerto sustituible y adaptadores
corresponden a T012, y la conexión visual a T014.

### Pruebas y evidencia

[`RoomHttpContractTest.java`](../../../../src/test/java/es/ulpgc/is2/chess/infrastructure/http/RoomHttpContractTest.java)
levanta el servidor en un puerto efímero, envía peticiones HTTP reales y utiliza
una base SQLite temporal. Sus siete pruebas agrupan estos recorridos:

1. crear, listar, consultar una sala esperando, unir al rival, ocultar la sala
   llena y rechazar un tercer jugador;
2. validar alias, cuerpo JSON, tipos de campos, códigos de sala, promoción y
   respuesta a tablas incompletos o malformados;
3. distinguir ruta desconocida, sala inexistente y sesión inválida sin filtrar
   el token;
4. rechazar movimiento ilegal y jugada fuera de turno sin modificar la posición
   ni el histórico, y aceptar una jugada legal;
5. rechazar respuesta sin oferta y oferta duplicada, permitir rechazar/aceptar y
   terminar por acuerdo;
6. registrar latidos y mantener el contrato de presencia;
7. limitar CORS y permitir la prepetición con la cabecera de autorización.

La primera ejecución de `./mvnw -Dtest=RoomHttpContractTest test` falló al compilar:
todavía no existía `RoomHttpApi`. Durante la integración, una prueba detectó que
la configuración inicial de CORS no coincidía con el origen HTTP del frontend;
se corrigió configurando explícitamente el esquema `http`. También se cubrió que
el error genérico de ruta desconocida no reemplace el código JSON más específico
de «sala inexistente».

La selección focalizada pasó con siete pruebas mediante
`./mvnw -Dtest=RoomHttpContractTest test`. Después, `./mvnw clean verify` pasó
con 140 pruebas totales y sin fallos. `git diff --cached --check` pasó después
de actualizar y preparar la documentación y el código.

### Alcance y siguiente paso

Por indicación del estudiante, la consulta del histórico por identificador de
partida (`GET /api/games/{gameId}/history`) queda fuera de T011 y se conserva para
T015, que incorpora ese caso de uso. T011 implementa las rutas de sala, partida
activa y presencia, pero no la lectura dedicada del histórico. Tampoco conecta la
interfaz ni inicia el polling periódico; eso corresponde a T012–T014.

**Commit:** `feat: expose room REST API`.

---

## T012 — Separar los casos de uso del frontend de su adaptador de red

### Para qué se hizo

La interfaz del navegador no debe construir peticiones HTTP directamente. Eso
acoplaría los botones y la presentación a Javalin/REST, dificultaría probar la
interacción sin servidor y obligaría a modificar la UI si se reemplazara el
transporte. T012 establece la frontera del frontend: `RoomUseCases` depende de un
puerto de operaciones, y dos adaptadores distintos implementan ese puerto.

El frontend sigue usando JavaScript nativo, sin framework ni dependencia de
ejecución. Los módulos de aplicación tienen extensión `.js` y
[`package.json`](../../../../frontend/package.json) declara `"type": "module"`
para que Node.js los trate como módulos ES. Los scripts de pruebas conservan la
extensión `.mjs` y usan el módulo `node:test` integrado en Node; no se añadió un
paquete de pruebas ni un paso de compilación de frontend. Este ajuste de extensión
se hizo al servir la UI con `jwebserver`: ese servidor local entrega `.mjs` con un
tipo MIME genérico que el navegador bloquea al cargarlo como módulo. Los archivos
`.js` se sirven como JavaScript y Node conserva la semántica ES por la declaración
del paquete del frontend.

### Puerto de operaciones y casos de uso

[`RoomServicePort.js`](../../../../frontend/src/application/RoomServicePort.js)
describe las operaciones que necesita la interacción de sala: crear/listar/unirse,
consultar estado, jugar, ofrecer/responder tablas, enviar heartbeat y consultar
el histórico. Es una clase base mínima que falla explícitamente si se invoca una
operación que un adaptador no implementa.

[`RoomUseCases.js`](../../../../frontend/src/application/RoomUseCases.js)
recibe el puerto en el constructor y reenvía cada acción al colaborador
correspondiente. Comprueba que se proporcionaron todas las operaciones requeridas,
pero admite dobles estructurales de JavaScript y no fuerza que la prueba herede de
una clase concreta. No conoce `fetch`, URL, JSON ni cabeceras; así, la misma
instancia de casos de uso se puede construir con el fake o el adaptador HTTP.

### Adaptador HTTP

[`HttpRoomServiceAdapter.js`](../../../../frontend/src/infrastructure/HttpRoomServiceAdapter.js)
implementa el puerto con `fetch`. Traduce las operaciones a las rutas REST de
T011, serializa los cuerpos JSON y devuelve los DTO JSON al caso de uso. La URL
base por defecto es `http://localhost:8080`, pero puede inyectarse para pruebas.
El token de sesión solo aparece en `Authorization: Bearer ...`; no se concatena a
la URL ni al cuerpo.

Los errores de red se convierten en `RoomServiceError` con código estable
`network_error`; las respuestas JSON de error conservan el código, mensaje y
estado HTTP del servidor. Una respuesta no JSON se informa como `invalid_response`.
No se devuelve un éxito vacío cuando falla la solicitud.

El adaptador incluye `getGameHistory` como parte del contrato futuro del puerto,
con la ruta prevista `/api/games/{gameId}/history`. Como se acordó para T011, ese
endpoint todavía no está implementado: la consulta funcional del histórico se
añadirá en T015.

### Adaptador falso

[`FakeRoomServicePort.js`](../../../../frontend/src/testing/FakeRoomServicePort.js)
es un doble configurable para las pruebas y la demostración. Mantiene la misma
frontera de puerto que el adaptador HTTP y puede registrar las operaciones y sus
argumentos. En T013 se amplía con salas compartidas entre sesiones, para recorrer
la interfaz desde dos pestañas sin backend ni red.

### Pruebas y evidencia

[`room-use-cases.test.mjs`](../../../../frontend/test/room-use-cases.test.mjs)
usa el runner nativo `node:test` y un servidor HTTP local temporal para probar el
adaptador. Sus cinco pruebas comprueban:

1. el mismo contrato de creación de sala a través de `RoomUseCases` con el fake y
   con el adaptador HTTP;
2. que el fake no llama a `fetch`;
3. que el token viaja solo en Authorization y que los errores HTTP se convierten
   en `RoomServiceError` sin incluir el token;
4. que el adaptador traduce listar, unirse, consultar estado, movimiento, oferta,
   respuesta, heartbeat e histórico a los métodos, rutas y cuerpos correctos;
5. que un doble estructural se puede inyectar y que un puerto incompleto se
   rechaza al construir los casos de uso.

Además,
[`room-service-backend.integration.mjs`](../../../../frontend/test/room-service-backend.integration.mjs)
es una prueba de integración ejecutable cuando el backend está levantado. Compara
la forma del resultado de creación del fake y el backend real y luego usa el
adaptador HTTP para listar, unirse, consultar la posición y realizar una jugada.
La base de datos que usa el servidor es la normal de ejecución (`data/chess.db`),
ignorada por Git.

Verificación realizada:

- `node --test frontend/test/room-use-cases.test.mjs` pasó con cinco pruebas.
- Con el backend Javalin iniciado mediante `./mvnw exec:java`,
  `CHESS_API_URL=http://localhost:8080 node frontend/test/room-service-backend.integration.mjs`
  pasó creando una sala y completando unión, consulta y movimiento. La base local
  recién creada para este recorrido se eliminó al terminar.
- `./mvnw clean verify` pasó con 140 pruebas Java del backend; el código fuente
  Java compila con `--release 21`.
- `git diff --check` pasó después de actualizar la documentación.

### Alcance y siguiente paso

T012 no cambia todavía `frontend/index.html` ni presenta componentes visuales.
T013 construyó la UI y usó el fake para verificarla sin red. T014 conectó esa
misma UI al adaptador HTTP y añadió la consulta periódica de estado y heartbeat.

**Commit:** `feat: separate frontend service port and adapters`.

---

## T013 — Construir la interfaz de sala

### Para qué se hizo

Hasta T012 existía el contrato para que una interfaz solicitara operaciones de
sala, pero no había una experiencia navegable para crear una partida o entrar en
una ya abierta. T013 añade una primera interfaz completa de lobby y sala, en
español, para observar el flujo con dos sesiones sin depender todavía del backend
real. El modo de demostración se identifica en pantalla para no confundirlo con la
partida real que se conectará en T014.

### Estructura de la página

[`index.html`](../../../../frontend/index.html) reemplaza el contenido provisional
por la página accesible en español. Presenta un formulario para indicar el alias y
crear una sala, un listado de salas abiertas con acción para unirse, y un panel de
partida. El panel muestra el código de sala, el color asignado, el tablero, el
turno, el estado, el número de movimientos, la presencia del rival y las acciones
de tablas. Los controles de respuesta aparecen solo cuando la otra persona tiene
una oferta pendiente; los controles se ocultan si la partida no está en curso.
Los errores se muestran en una región anunciada como alerta.

[`styles.css`](../../../../frontend/styles.css) da estilo al lobby, a la sala, al
tablero de 64 casillas y a los controles. Incluye distribución adaptable para
pantallas estrechas. No se añadió framework ni dependencia de estilos.

[`RoomPage.js`](../../../../frontend/src/application/RoomPage.js) conecta eventos
del DOM con `RoomUseCases`: crear y listar salas, seleccionar una sala listada,
unirse, actualizar el estado, representar tablero/turno/presencia y proponer,
aceptar o rechazar tablas. Traduce códigos de error estables a mensajes españoles.
Los alias y los datos de las casillas se insertan como texto, no como HTML, y el
tablero se construye con botones etiquetados para lectores de pantalla. La
selección de casillas permite enviar una jugada a la demostración, pero no valida
las reglas del ajedrez; esa validación corresponde al backend.

[`main.js`](../../../../frontend/src/main.js) compone `RoomPage`, `RoomUseCases`
y el fake. Cada pestaña conserva un identificador de sesión en `sessionStorage`,
mientras que el estado común de las salas de demostración se guarda en
`localStorage`. Así, dos sesiones del mismo navegador pueden compartir las salas
y cada una mantiene su identidad de jugador. Esta persistencia es solo un soporte
local de demostración, no reemplaza SQLite ni la persistencia del servidor.

### Fake multi-sesión y pruebas

[`FakeRoomServicePort.js`](../../../../frontend/src/testing/FakeRoomServicePort.js)
ahora implementa las operaciones necesarias para la interfaz sobre el mismo
contrato de T012. Crea una posición inicial, lista únicamente las salas que
esperan rival, asigna blancas a quien crea y negras a quien se une, y mantiene el
estado compartido entre instancias cuando se inyecta el mismo almacenamiento.
Simula alternancia de turno y movimientos para la demostración, así como ofertas
pendientes, rechazo y fin por acuerdo al aceptar. También valida casos visibles
como alias vacío, sala no disponible, sesión inválida y turno incorrecto. No
ejecuta `fetch` y no representa un motor legal de ajedrez.

[`fake-room-service-port.test.mjs`](../../../../frontend/test/fake-room-service-port.test.mjs)
añade pruebas nativas `node:test` con un almacenamiento compartido de prueba. Una
prueba crea una sala en una sesión, la lista desde otra, se une a la sala
seleccionada y comprueba que la partida pasa a tener dos jugadores. La segunda
prueba recorre oferta, rechazo —la partida sigue en curso— y una oferta posterior
aceptada —la partida termina con causa `AGREEMENT`—. Las pruebas T012 se
mantienen; sus imports ahora apuntan a módulos `.js`.

### Compatibilidad al servir módulos

Al probar la página con `jwebserver -d frontend -p 8000`, se comprobó en el
navegador que este servidor entrega `.mjs` con un tipo MIME genérico que no se
acepta para scripts de módulo. Por ello, los módulos fuente de T012 se renombraron
a `.js`, sus imports se actualizaron y
[`package.json`](../../../../frontend/package.json) declara `"type": "module"`
para que Node siga interpretándolos como ES modules. Los scripts de pruebas
`*.test.mjs` y `room-service-backend.integration.mjs` conservan `.mjs`. Se
comprobó que `jwebserver` sirve `main.js` y `RoomPage.js` con tipo
`text/javascript`.

### Verificación y alcance

- `node --test frontend/test/*.test.mjs` pasó con siete pruebas: las cinco
  pruebas de T012 y las dos nuevas pruebas del fake multi-sesión.
- `node --check` pasó en `main.js`, `RoomPage.js` y `FakeRoomServicePort.js`.
- En dos páginas de navegador servidas por `jwebserver`, una sesión creó una sala
  y la segunda la encontró en la lista y se unió. Se comprobó el color asignado,
  el tablero inicial, la actualización de estado y los dos resultados de tablas:
  rechazar dejó la partida en curso y aceptar terminó por acuerdo.
- La sesión de blancas movió el peón de `e2` a `e4`; el tablero reflejó la
  posición, el turno pasó a negras y no quedó ninguna casilla seleccionada.
- Se envió un alias vacío desde el formulario y el error se mostró en español.
- Las respuestas HTTP de los módulos fuente comprobados usaron `text/javascript`.
- T013 usa únicamente el fake. No conecta la interfaz a Javalin, no implementa
  unión por código ni polling/heartbeat periódico; esos comportamientos quedan
  para T014.

**Commit:** `feat: build demo chess room UI`.

---

## T014 — Conectar la interfaz con la API

### Para qué se hizo

T013 dejó una interfaz completa, pero toda la actividad se resolvía dentro del
fake de demostración. En T014, la misma interfaz comienza a usar el backend real:
crear una sala, encontrarla en la lista, unirse mediante selección o código,
consultar el tablero, mover piezas y negociar tablas ya pasan por el puerto de
casos de uso y el adaptador HTTP de T012. El servidor es quien conserva y valida
el estado; las páginas de ambos jugadores lo vuelven a consultar para reflejar los
cambios del rival.

### Composición del frontend y unión a salas

[`main.js`](../../../../frontend/src/main.js) ahora construye
`HttpRoomServiceAdapter` en lugar de `FakeRoomServicePort`. El adaptador usa por
defecto la API local `http://localhost:8080`; la UI puede seguir sirviéndose por
`jwebserver` en el puerto `8000`. La política CORS del backend ya permite ese
origen local. El fake continúa disponible para las pruebas de T012–T013, pero ya
no es la fuente de datos de la página normal.

[`index.html`](../../../../frontend/index.html) cambia el distintivo a «Servidor
local», aclara que el estado se sincroniza automáticamente y añade un formulario
para unirse con un código. La persona puede seguir uniendo una sala de la lista,
o escribir el código de seis caracteres que ve quien la creó. El código se
normaliza a mayúsculas antes de enviarlo; ambos caminos usan `joinRoom` del mismo
caso de uso y muestran errores del backend en la alerta de la página.

[`RoomPage.js`](../../../../frontend/src/application/RoomPage.js) se ocupa de la
composición de cada operación y actualiza la lista después de crear o unir. Al
entrar en una sala conserva en memoria el código, el color y el identificador de
sesión que entrega el servidor. Las operaciones protegidas reciben ese
identificador mediante `HttpRoomServiceAdapter`; la interfaz no lo concatena a
la URL ni lo escribe en mensajes. Los errores que ocurrieron al cargar la lista
después de una acción exitosa permanecen visibles, en lugar de borrarse como si la
acción completa hubiese terminado sin problemas.

### Sincronización periódica y presencia

[`RoomPoller.js`](../../../../frontend/src/application/RoomPoller.js) programa
un intervalo fijo de un segundo. Un poll es una consulta periódica al servidor.
Si una consulta anterior sigue activa cuando llega el siguiente intervalo, ese
tick se omite: así la cadencia no se desplaza por el tiempo de respuesta y nunca
hay dos ciclos simultáneos. En cada ciclo la página envía heartbeat con la sesión
actual y después pide el estado de sala; así el backend mantiene la presencia y
la respuesta incluye la posición, el turno, el rival y la oferta de tablas más
recientes.

El poller informa los errores a la UI, que los presenta en español, y vuelve a
intentarlo en el siguiente intervalo. Se detiene al terminar la partida y cuando
la página se descarga. `RoomPage.stop()` permite detener explícitamente el
proceso. Una vez que el poll detecta una partida finalizada, no sigue enviando
heartbeats de esa partida. Los botones continúan mostrando inmediatamente el
resultado de la acción local; los cambios del rival aparecen en el siguiente
poll, como define T014.

### Compatibilidad de las funciones del navegador

La primera prueba real en el navegador detectó dos fallos que las pruebas Node no
habían mostrado: el `fetch` del navegador y `setTimeout`/`clearTimeout` necesitan
ejecutarse con `globalThis` como receptor de JavaScript. Al guardar esas funciones
en propiedades privadas y llamarlas como métodos, el receptor pasaba a ser el
adaptador o `RoomPoller`; el navegador lanzaba `Illegal invocation`. Se corrigió
la llamada explícita al adaptador y al programador, y se añadieron pruebas de
regresión que verifican el receptor correcto. Este hallazgo explica por qué las
pruebas locales de Node por sí solas no bastaban para validar la conexión web.

### Pruebas y evidencia

[`room-poller.test.mjs`](../../../../frontend/test/room-poller.test.mjs) añade
pruebas nativas para comprobar que el intervalo es de 1000 ms, no hay más de un
poll en curso, `start()` es idempotente, `stop()` cancela los siguientes ciclos,
los errores se muestran al callback y el poller sigue activo después de un error.
También se prueba el receptor de las funciones de temporizador.

[`room-use-cases.test.mjs`](../../../../frontend/test/room-use-cases.test.mjs)
incluye una prueba de regresión para el receptor de `fetch`. La prueba existente
de autorización sigue comprobando que el identificador de sesión se manda solo
en `Authorization`.

[`room-service-backend.integration.mjs`](../../../../frontend/test/room-service-backend.integration.mjs)
amplía la integración con Javalin real. Comprueba creación, listado y unión;
consulta la misma posición desde los dos tokens; envía heartbeat y comprueba la
presencia en línea; ofrece tablas y las rechaza; realiza `e2`–`e4` y compara la
posición vista por la otra sesión; ofrece tablas de nuevo y acepta para verificar
el resultado `FINISHED` con causa `AGREEMENT` en los dos estados.

Verificación realizada:

- `node --test frontend/test/*.test.mjs` pasó con 11 pruebas: fake multi-sesión,
  poller y adapter/casos de uso.
- `node --check` pasó para los módulos frontend modificados y la prueba de
  integración.
- Con el backend y `jwebserver -d frontend -p 8000` activos, el recorrido de dos
  páginas reales confirmó creación y unión mediante la lista, el código de sala
  y el color negro para quien se une. El creador detectó al rival conectado en el
  siguiente poll.
- El creador ofreció tablas; el rival las vio tras el poll y las rechazó. La
  partida permaneció en curso. El creador movió `e2`–`e4`; el rival vio la pieza,
  el movimiento y el nuevo turno en el siguiente poll.
- El rival volvió a ofrecer tablas; el creador las aceptó y ambas páginas
  terminaron con «Partida finalizada» y resultado por acuerdo.
- La segunda sala se unió escribiendo el código en minúsculas; el formulario lo
  normalizó y el servidor la aceptó.
- `CHESS_API_URL=http://localhost:8080 node frontend/test/room-service-backend.integration.mjs`
  pasó contra el backend real.
- `./mvnw clean verify` y `git diff --check` se ejecutaron después de esta tarea;
  la verificación final se registró en el progreso de implementación.

### Alcance y siguiente paso

La interfaz normal ya usa el backend local, pero mantiene una consulta periódica
de un segundo en vez de conexiones push/WebSocket. El fake sigue para pruebas y
demostración aislada. T014 no implementa la consulta visible del histórico; T015
añadirá la ruta de histórico al flujo del usuario. La reanudación tras cerrar y
volver a abrir la página, y el recorrido completo desde un clon limpio, siguen
pendientes de las tareas posteriores.

**Commit:** `feat: connect frontend to chess API`.

---

## T015 — Consultar el histórico de una partida

### Para qué se hizo

El puerto del frontend ya declaraba `getGameHistory`, pero ni el backend tenía
la ruta ni la aplicación mostraba el resultado. T015 completa el recorrido desde
la partida terminada hasta la consulta visible para cualquiera de sus dos
jugadores, sin permitir que una lectura cambie el estado.

### Contrato y autorización

`GET /api/games/{gameId}/history` requiere la sesión en la cabecera de
autorización. La respuesta incluye el identificador, alias y color de cada
jugador, movimientos en orden de `ply`, estado, resultado, causa y las fechas
`createdAt` y `finishedAt` en ISO-8601. No incluye los tokens de sesión ni la
posición completa guardada junto a cada jugada.

El servicio busca la partida por `gameId` y valida que la sesión pertenezca a
uno de sus dos jugadores. Una partida inexistente produce `404 game_not_found`;
una sesión ausente o ajena produce `403 invalid_session`; un identificador vacío
o demasiado largo produce `400 bad_request`. La lectura no escribe en el
repositorio.

### Fechas y compatibilidad de datos

[`Room.java`](../../../../src/main/java/es/ulpgc/is2/chess/domain/Room.java)
registra la fecha de creación al crear la sala y la fecha de finalización al
cerrar la partida por una jugada o por acuerdo de tablas.
[`RoomJsonCodec.java`](../../../../src/main/java/es/ulpgc/is2/chess/infrastructure/RoomJsonCodec.java)
persiste esos datos junto con el agregado. Los registros antiguos no contienen
esas fechas; el codec los lee dejando los campos desconocidos como `null`, no
inventando una fecha.

### Componentes

- [`GameHistory.java`](../../../../src/main/java/es/ulpgc/is2/chess/application/GameHistory.java)
  define el resultado de aplicación con DTOs de jugador y movimiento que no
  revelan `playerSessionId`.
- [`RoomRepository.java`](../../../../src/main/java/es/ulpgc/is2/chess/application/RoomRepository.java)
  ofrece la búsqueda por identificador de partida usando el repositorio existente.
- [`RoomService.java`](../../../../src/main/java/es/ulpgc/is2/chess/application/RoomService.java)
  aplica la autorización y compone el histórico desde los movimientos persistidos.
- [`RoomHttpApi.java`](../../../../src/main/java/es/ulpgc/is2/chess/infrastructure/http/RoomHttpApi.java)
  expone la ruta, valida el identificador y convierte resultados y errores al
  contrato HTTP.
- [`RoomPage.js`](../../../../frontend/src/application/RoomPage.js) y
  [`index.html`](../../../../frontend/index.html) ofrecen «Ver histórico» una
  vez finalizada la partida y muestran jugadores, resultado, fechas y jugadas.
  Los nombres se insertan como texto, no como HTML.
- [`FakeRoomServicePort.js`](../../../../frontend/src/testing/FakeRoomServicePort.js)
  produce el mismo esquema para que el fake siga sirviendo en pruebas.

### Cómo se comprobó

La nueva prueba HTTP se ejecutó antes de implementar y falló con `404` porque
la ruta del histórico aún no existía. Después pasó junto con las pruebas del
servicio y de SQLite. La prueba cubre ambos jugadores autorizados, movimientos
ordenados, resultado/cause, fechas, partida inexistente, sesión inválida,
autorización ausente, identificador mal formado y estado sin mutaciones.

Las pruebas Node comprueban que el fake devuelve el DTO completo y rechaza una
sesión ajena. La integración con el backend real comprueba el histórico de una
partida completada por acuerdo, incluido el acceso de ambas sesiones. La
prueba de movimientos verifica además que una partida terminada por jaque mate
guarda una fecha de finalización posterior o igual a la creación. En navegador,
dos sesiones reales terminaron por acuerdo y el botón «Ver histórico» mostró
jugadores, resultado y fechas.

### Alcance y siguiente paso

La consulta visible está disponible después de finalizar la partida. T015 no
añade una pantalla de historial de partidas anteriores ni búsqueda de partidas
por usuario; T016 documentará cómo ejecutar el proyecto y recogerá capturas de
la entrega.

**Commit:** `feat: add game history endpoint and UI`.

---

## Qué se documentará en las siguientes tareas

Al completar cada tarea se añadirá aquí su objetivo, los conceptos nuevos, los
archivos que los implementan, las decisiones relevantes, qué se dejó fuera, la
prueba roja y verde, la revisión, el comando de verificación y el identificador de
commit. Así el documento servirá como guía de estudio y como material para preparar
la defensa, además de ser un historial legible del desarrollo. Quedan por
documentar T016–T018.
