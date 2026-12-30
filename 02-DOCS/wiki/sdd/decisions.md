# Decisiones SDD

Registro append-only de decisiones que afectan a las especificaciones y planes del proyecto.

## 2026-12-29 — Alcance inicial del sistema de salas

- El requisito funcional se fundamenta en `RAW/Documentos/proyecto_ajedrez.pdf` y `RAW/Documentos/guia_general_practicas.pdf`.
- El usuario prioriza cumplir los requisitos del profesor y mantener el código sencillo y defendible.
- A petición del usuario, el alcance de reglas será ajedrez estándar completo sin reloj, aunque el enunciado permitiría un subconjunto documentado.
- Los jugadores usarán nombres temporales y un código de sala, sin cuentas; cada sala admite dos jugadores.
- La lista pública de salas abiertas se elige como aportación propia; el enunciado la cita como mejora y es claramente adicional al acceso mediante código.
- La interfaz será web en navegador; las tecnologías concretas permanecen abiertas.
- Las reglas completas se contrastarán con las Leyes del Ajedrez de la FIDE vigentes al momento de la entrega; no habrá reloj.
- Una desconexión no termina ni pierde automáticamente una partida activa; el jugador puede reanudarla.
- Se descarta usar la reproducción de partidas como aportación propia porque el enunciado ya la contempla como parte del alcance de tablero/histórico.
- El usuario aprobó la especificación funcional el 2026-12-29 para continuar con la constitución del proyecto; esto no aprueba aún ningún stack ni plan técnico.
- La constitución rsc sigue en borrador. No se ratifican decisiones técnicas con este registro.

## 2026-12-29 — Propuesta para la constitución

- Stack propuesto a partir de las katas del curso: HTML/CSS/JavaScript nativo, Java 21, Javalin, Gson, SQLite JDBC y Maven Wrapper. El enunciado no fija una versión de Javalin/Gson/driver.
- JDK 21 LTS y Maven Wrapper se eligen por compatibilidad y reproducción desde un clon limpio; el entorno inspeccionado tiene Java 27, pero no Maven/Gradle.
- El usuario aprueba TDD para reglas y casos de uso y `./mvnw verify` como puerta, sin porcentaje global de cobertura ni linter independiente.
- Se adopta el formato de commits progresivos `feat:`, `fix:`, `test:`, `docs:`, sin emoji, directamente en `main`.
- No se añade una exigencia de conformidad WCAG para esta entrega.
- La política de datos se limita a alias temporales y datos necesarios de partidas; no se crean cuentas.
- La constitución y `REVIEW.md` se redactaron como borradores pendientes de ratificación explícita.

## 2026-12-29 — Legibilidad y preparación de la defensa

- Todo el código fuente se escribe en inglés. Las clases y métodos deben tener propósitos y responsabilidades claros, sin capas o abreviaturas innecesarias.
- El estudiante indica que tiene poca experiencia con Java y requiere que cada decisión y cambio se explique de forma simple, sin usar complejidad que no aporte a los requisitos.
- Se leyó `RAW/Documentos/Defensa/Preguntas-reales-defensa-Ajedrez-y-Presencia.pdf`. Es una recopilación de temas relatados, no una rúbrica oficial.
- La preparación debe permitir seguir una jugada, distinguir movimiento/legalidad/registro, explicar alias frente a autorización, definir puertos y adaptadores, justificar responsabilidades y mostrar cómo cambiar el almacenamiento sin alterar el caso de uso.
- El código fuente, identificadores, comentarios, pruebas y mensajes internos se escribirán en inglés; el README y los textos de la interfaz se redactarán en español.
- La constitución y la guía de revisión quedan pendientes de la nueva versión que incluya estos requisitos y de su ratificación explícita.
- Se releyó `RAW/Documentos/proyecto_ajedrez.pdf` completo y se elevó su lista funcional, reglas de diseño, verificación, entregables, README y rúbrica a mandatos explícitos de la constitución. Los ejemplos opcionales del PDF no se convierten en obligaciones salvo decisión del estudiante.
- El estudiante ratificó la constitución como v1.0.0 el 2026-12-29. `REVIEW.md` queda ratificada con ella.
- El estudiante aprobó la especificación funcional revisada el 2026-12-29. Puede comenzar el plan técnico, respetando constitución v1.0.0.

## 2026-12-29 — Propuesta de plan técnico

- Se propone implementar las reglas FIDE en el dominio propio y se descarta Chesslib 1.3.7 (Apache 2.0) para preservar comprensión y defensa; el estudiante eligió explícitamente esta opción pese al mayor volumen de código.
- El plan propone REST/JSON con polling cada segundo en vez de WebSocket para reutilizar HTTP de las katas y reducir conceptos de red.
- El plan propone servir el frontend estático con `jwebserver` del JDK, independiente del backend Javalin.
- El plan es secuencial para facilitar el aprendizaje y la explicación de cada parte; no se propone delegar código ni paralelizar el dominio.
- El usuario confirma que la reanudación de partida sin cuentas usa un token temporal conservado en el mismo navegador; el borrador propone guardarlo en `localStorage`.

## 2026-12-29 — Aprobación del plan técnico

- El usuario aprueba REST/JSON con polling cada 1 segundo en vez de WebSocket.
- Se fija señalar desconexión después de 10 segundos sin heartbeat; la sala, la partida y la plaza del jugador se conservan para reanudar.
- Se fija servir el frontend estático con `jwebserver` en `http://localhost:8000` y la API Javalin en `http://localhost:8080`; CORS se limita al origen del frontend.
- Se aprueba persistir una sesión temporal y guardar su token en `localStorage` del mismo navegador; el token no se usa como identidad civil ni se publica.

## 2026-12-30 — Alcance de tablas y enmienda constitucional

- El estudiante decide detectar automáticamente ahogado, posición muerta, quinta repetición y la regla de setenta y cinco movimientos, y permitir tablas por acuerdo mediante oferta que el rival puede aceptar o rechazar.
- Se excluyen las reclamaciones por triple repetición y regla de cincuenta movimientos. La constitución se enmienda a v1.0.1 para hacer explícita esta excepción a las Leyes FIDE; el alcance queda reflejado también en la especificación y el plan.
- Esta decisión sustituye la decisión inicial de implementar todas las reglas de tablas FIDE; se conserva el requisito de legalidad FIDE para los movimientos.

## 2026-12-30 — Autoría exclusiva en las firmas de commits

- El estudiante pide que los commits no incluyan coautoría de IA ni referencias a IA en la firma o los trailers.
- Se enmienda la constitución a v1.0.2; los commits conservarán únicamente la identidad Git configurada del estudiante.

## 2026-12-30 — Aceptación de la limitación del wrapper Windows

- La revisión final detecta que `mvnw.cmd` interpola la ruta del proyecto en una cadena de PowerShell; un apóstrofo en el directorio raíz puede impedir su ejecución.
- Se consideró modificar el script oficial generado o conservarlo sin personalizaciones. El estudiante indicó expresamente que se haga el commit de T001 obviando este caso.
- Se conserva el wrapper oficial 3.4.0. La ruta actual del proyecto no contiene apóstrofos; `mvnw.cmd` no pudo probarse en Windows en este entorno.

## 2026-12-30 — Representación del tablero

- T002 debe representar 64 casillas, consultar piezas y producir nuevas posiciones sin mutar las anteriores.
- Se consideran un array de 64 posiciones y un mapa de casillas ocupadas.
- Se elige un `Map<Square, Piece>` inmutable: la ausencia de una clave representa una casilla vacía y facilita copiar una posición al aplicar una transición; no se necesita optimizar memoria o acceso para un tablero de 64 casillas.

## 2026-12-30 — Cabecera de sesión y alcance del histórico en T011

- El token temporal se transmite mediante la cabecera estándar `Authorization` con esquema `Bearer`; no se coloca en rutas, parámetros de consulta ni cookies.
- Aunque el contrato general del plan enumera `GET /api/games/{gameId}/history`, el estudiante indica posponer esa consulta hasta la tarea dedicada T015. T011 expone las operaciones de sala, jugadas, tablas y presencia; T015 añadirá la consulta del histórico.
- El mensaje del estudiante escribe “T0145”; se interpreta como T015, que es la tarea del plan dedicada al histórico. Si se refería a otro alcance, se aclarará antes de T015.

## 2026-12-30 — Versión inicial y rediseño de la interfaz

- Se interrumpe el plan después de T015 para mejorar la interfaz; T016–T018 permanecen pendientes.
- El estudiante fija `0.1.0` como primera versión del proyecto. Maven y el frontend deben indicar la misma versión.
- En adelante cada commit tendrá una versión propia en formato `x.y.z` dentro del mensaje y una etiqueta Git `vx.y.z`. Las correcciones o cambios sin nuevas funciones incrementan `z`; las funciones compatibles incrementan `y` y reinician `z`; los cambios incompatibles incrementan `x` y reinician `y` y `z`. La siguiente versión para el rediseño acordado es `0.2.0`.
- El lobby pedirá primero un alias y distinguirá las acciones de crear sala, unirse a una sala de la lista, introducir un código y consultar partidas. Al entrar en una partida se oculta el lobby.
- El tablero tendrá casillas cuadradas, se orientará desde el lado del jugador y distinguirá el turno propio del ajeno. Las casillas de destino legales se resaltarán al seleccionar una pieza.
- «Mis partidas» se guardará en el navegador y dispositivo utilizados, sin cuentas de usuario. Para consultar partidas de otras personas se empleará el código de sala.
- El estudiante acepta expresamente que cualquier persona que conozca o adivine el código de sala pueda consultar el histórico de una partida terminada, incluidos alias y jugadas.
- Se aprueba el alcance anterior y el avance automático hasta su implementación y verificación.
