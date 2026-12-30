---
type: spec
title: Spec — Sistema de salas para jugar al ajedrez
description: Requisitos funcionales y académicos para un sistema de salas de ajedrez entre dos jugadores.
tags: [sdd, spec, chess]
timestamp: 2026-12-29T11:28:00Z
topic: sdd
slug: sistema-salas-ajedrez
status: clarified
---

# Spec — Sistema de salas para jugar al ajedrez

> Slug: `sistema-salas-ajedrez` · Estado: aclarada y aprobada · Actualizado: 2026-12-30
> Fuentes: `RAW/Documentos/proyecto_ajedrez.pdf` y `RAW/Documentos/guia_general_practicas.pdf`.
> La constitución de `02-DOCS/wiki/sdd/constitution.md` fue ratificada como v1.0.1 el 2026-12-30; sus decisiones técnicas se aplican al plan derivado.

## Problem & why

La entrega universitaria requiere un sistema reproducible en el que dos personas puedan jugar al ajedrez mediante salas. Además del comportamiento visible, el profesor evaluará la separación entre frontend y backend, la arquitectura hexagonal, la persistencia, la aportación propia, el README y la verificación. El repositorio aún no tiene implementación, por lo que faltan tanto el producto como la evidencia necesaria para defenderlo.

## Coste de no construirlo

Sin el sistema no se puede demostrar el flujo de juego ni cubrir la evaluación funcional (25 %), arquitectura (25 %), persistencia y trazabilidad (15 %), aportación propia (15 %), README (15 %) y verificación (5 %). Una interfaz aislada o un backend no conectado tampoco demostrarían la entrega completa.

## The cheapest alternative

Una maqueta del tablero o una partida local para una sola persona costaría menos. No basta: no demuestra la coordinación de dos usuarios, la separación de aplicaciones, la comunicación, ni el registro e historial persistentes requeridos.

## Objetivos

- Permitir que dos jugadores encuentren una sala disponible o se unan mediante código, y jueguen una partida desde una interfaz web.
- Validar los movimientos según las Leyes del Ajedrez de la FIDE vigentes al momento de la entrega, sin reloj; detectar tablas automáticas y permitir acordar tablas con oferta aceptada. Se excluyen reclamaciones de tablas por triple repetición y regla de cincuenta movimientos.
- Registrar cada partida y sus movimientos para consultarlos después, incluidas las causas de tablas automáticas y por acuerdo.
- Mostrar las salas disponibles en una lista pública como aportación propia, además de permitir unirse mediante código.
- Entregar una solución que se pueda ejecutar y verificar desde un clon limpio, y explicar sus decisiones y límites en la defensa.
- Explicar en el README la arquitectura de sistema, los contratos, la arquitectura interna de ambas aplicaciones, su ejecución y las evidencias exigidas por el profesor.

## Fuera de alcance

- Inteligencia artificial o juego contra la máquina.
- Cuentas, contraseñas o perfiles permanentes.
- Chat, espectadores, emparejamiento automático, torneos y relojes.
- Funciones de producción, despliegue público o escalado que no sean necesarias para la evaluación local.
- Repetir el proyecto como kata o entregar un vídeo explicativo: el enunciado indica que el proyecto es individual, se realiza una vez y no lleva vídeo.

## Usuarios y contexto

- **Jugador que crea una sala:** quiere iniciar una partida y compartir el acceso con otra persona.
- **Jugador que se une:** quiere entrar en una sala existente y participar en la misma partida.
- **Evaluador/profesor:** necesita clonar, ejecutar, comprender y verificar la entrega sin instrucciones orales adicionales.
- **Autor del proyecto:** necesita presentar evidencia clara del cumplimiento y justificar las decisiones de diseño durante la defensa.

## What the user can do

Un jugador puede iniciar una sala indicando un nombre temporal y compartir el código de acceso. Una segunda persona puede unirse con su propio nombre temporal y ese código. En la sala, ambos jugadores pueden realizar movimientos legales por turnos y proponer tablas para que el rival las acepte o rechace. Una vez terminada la partida, el usuario puede consultar sus datos y el registro ordenado de movimientos.

No se requieren cuentas. La sala admite dos jugadores; no se incluye un rol de espectador.

### Ampliación aprobada: interfaz y consulta por código

El estudiante pausó el plan tras T015 y aprobó las siguientes mejoras:

- La entrada solicita primero un alias. El lobby distingue crear sala, elegir una sala abierta, unirse con código y consultar partidas.
- Al entrar en la partida se oculta el lobby. Las casillas del tablero son cuadradas y el tablero se orienta hacia el color del jugador: blancas desde abajo para blancas y negras desde abajo para negras.
- El turno propio y el turno del rival se distinguen claramente. Al seleccionar una pieza se resaltan únicamente destinos legales calculados por el backend. La promoción permite elegir la pieza.
- «Mis partidas» se conserva en el navegador y dispositivo donde se jugó, sin cuentas. Las partidas anteriores no registradas en ese navegador no aparecen automáticamente.
- El histórico de una partida terminada puede consultarse usando el mismo código de sala. El estudiante acepta que quien conozca o adivine ese código pueda leer los alias y las jugadas. El código no autoriza a mover piezas ni a consultar el estado de una partida activa.

## Qué resultado obtiene

- Al crear una sala, el primer jugador obtiene un código que puede compartir.
- Una sala abierta aparece en la lista de salas disponibles hasta que se una el segundo jugador.
- Al unirse el segundo jugador, ambos ven la misma partida, el tablero y el turno actual.
- Tras un movimiento legal, la posición y el turno se actualizan para ambos sin tener que reconstruir manualmente el estado de la partida.
- Un movimiento ilegal no altera el tablero ni queda registrado como movimiento válido; el jugador recibe una explicación comprensible.
- Al finalizar una partida, su resultado, jugadores, fecha/estado y secuencia de movimientos quedan disponibles para consulta.
- La interfaz y los mensajes destinados al jugador están en español, para que la entrega y su defensa sean accesibles al estudiante.
- La interfaz de entrega debe proporcionar capturas legibles del tablero, de una sala y de una partida o su histórico. La composición visual concreta queda pendiente de diseño.

## Qué debe respetar

- Los requisitos del enunciado específico y la guía general del curso, incluidos el repositorio público `chess-software`, commits que muestren progreso, ejecución desde un clon limpio y ausencia de binarios, credenciales y rutas personales.
- Deben existir frontend y backend ejecutables de forma independiente, coordinados mediante un contrato explícito.
- El backend debe presentar separación reconocible entre dominio, casos de uso, puertos y adaptadores. El frontend debe separar interfaz, interacción y comunicación con el backend de forma proporcionada.
- La interfaz no accede directamente a la persistencia; la lógica de dominio no depende de detalles visuales ni de transporte.
- Las partidas y movimientos sobreviven a un reinicio del backend.
- El README de la raíz documenta objetivo, JDK y dependencias, ejecución de ambas aplicaciones, puertos, arquitectura de sistema e interna, contrato, modelo de datos, mecanismo de salas, aportación propia, límites, capturas y verificación.
- La preferencia del usuario es mantener el código y la solución lo más sencillos posible, sin omitir requisitos del profesor.
- El código fuente, sus identificadores, comentarios, pruebas y mensajes internos están en inglés; el README y los textos visibles al jugador están en español.

## How it proves it

- Clonar el repositorio y ejecutar frontend y backend siguiendo únicamente el README.
- Abrir dos sesiones de frontend, crear una sala, unirse con el código y jugar una partida compartida.
- Comprobar movimientos legales e ilegales, reglas especiales, condiciones automáticas de tablas y ofertas acordadas conforme al alcance decidido.
- Reiniciar el backend y verificar que la partida sigue disponible en el histórico.
- Consultar el histórico y comprobar que la secuencia de movimientos coincide con la partida jugada.
- Sustituir al menos un adaptador por un doble de prueba, sin cambiar el caso de uso correspondiente, o documentar una demostración equivalente.
- Conservar resultados de pruebas automatizadas y comprobaciones manuales reproducibles, incluida la respuesta ante un movimiento o petición inválidos.
- Incluir las capturas obligatorias en el README.

## Comportamiento

- **Flujo principal:** una persona crea una sala; la sala aparece como disponible y su creador también puede compartir el código; la segunda persona la encuentra en la lista o se une por código; ambos juegan por turnos; el sistema guarda la partida para consultarla después.
- **Reglas:** solo se aceptan movimientos legales según las Leyes del Ajedrez de la FIDE vigentes al momento de la entrega, incluidos jaque, mate, ahogado, enroque, captura al paso y promoción. Sin reloj, se detectan tablas automáticas por ahogado, posición muerta, quinta repetición y regla de setenta y cinco movimientos. También se permiten tablas por acuerdo mediante una oferta aceptada por el rival. No se permiten reclamaciones por triple repetición ni regla de cincuenta movimientos.
- **Oferta de tablas:** durante una partida activa, cualquiera de los jugadores puede proponer tablas; el rival puede aceptar o rechazar. Aceptar termina la partida en tablas por acuerdo; rechazar mantiene la partida activa. No se puede aceptar la propia oferta ni aceptar/rechazar si no hay una oferta pendiente dirigida a ese jugador.
- **Errores y límites:** código inexistente, sala completa, nombre inválido, movimiento ilegal o partida no encontrada producen un error comprensible y no dejan un estado de juego incoherente.
- **Desconexión:** el estado confirmado de la partida debe poder recuperarse al volver a consultar la sala; el mismo navegador conserva un token temporal para reanudar la plaza del jugador, sin crear una cuenta.
- **Reanudación:** si un jugador se desconecta durante una partida, esta permanece activa; se informa al otro jugador y quien se desconectó puede volver a la misma partida. No hay derrota automática por desconexión.
- **Lista de salas:** solo aparecen salas abiertas que aún admiten al segundo jugador; cuando una sala se llena o deja de estar disponible, desaparece de la lista.

## Criterios de aceptación

- Dado un repositorio clonado desde cero, cuando se siguen las instrucciones de instalación y arranque del README, entonces frontend y backend se ejecutan sin rutas ni dependencias locales de la máquina del autor.
- Dado un jugador con un nombre temporal, cuando crea una sala, entonces obtiene un código de acceso compartible.
- Dada una sala abierta, cuando un segundo jugador aporta un nombre temporal y el código correcto, entonces ambos quedan asociados a la misma partida; un tercer jugador no ocupa una de las dos plazas.
- Dada una partida activa, cuando el jugador cuyo turno es vigente realiza un movimiento legal, entonces la posición, el turno y el registro de movimientos se actualizan y el otro jugador ve el mismo estado.
- Dada una partida activa, cuando un jugador intenta mover fuera de turno o realizar un movimiento ilegal, entonces el movimiento se rechaza, la posición y el registro válido no cambian y se informa el motivo.
- Dada una posición que requiere una regla especial, cuando se realiza enroque, captura al paso o promoción de forma legal según las Leyes del Ajedrez de la FIDE vigentes al momento de la entrega, entonces la posición resultante cumple esa regla y el movimiento queda registrado.
- Dado un rey en jaque, cuando se intenta una respuesta que no elimina el jaque, entonces se rechaza; cuando una jugada legal produce mate o ahogado, entonces la partida finaliza con el estado correspondiente según las Leyes del Ajedrez de la FIDE vigentes al momento de la entrega.
- Dada una partida activa, cuando uno de los jugadores se desconecta, entonces el otro recibe una indicación de desconexión, la partida no se declara perdida y el jugador puede volver a la misma partida y continuar desde el último estado confirmado.
- Dada una partida, cuando ocurre ahogado, posición muerta, quinta repetición o se completa el movimiento número 75 de cada jugador sin captura ni movimiento de peón, entonces termina automáticamente en tablas y se conserva la causa; si el último movimiento da mate, prevalece el mate.
- Dada una partida activa, cuando un jugador propone tablas y el rival las acepta, entonces termina en tablas por acuerdo; si el rival las rechaza o realiza una jugada legal, la partida sigue activa y la oferta se limpia. No se ofrecen reclamaciones por triple repetición ni por cincuenta movimientos.
- Dada una partida persistida, cuando se reinicia el backend, entonces sus jugadores, movimientos, estado y resultado siguen disponibles.
- Dada la interfaz y el README de la entrega, cuando se consultan, entonces los textos dirigidos al jugador y la documentación principal están en español.
- Dada una sala abierta con una plaza libre, cuando un jugador consulta la lista de salas disponibles, entonces ve la sala y puede intentar unirse.
- Dada una sala llena o no disponible, cuando un jugador consulta la lista de salas disponibles, entonces esa sala no aparece como opción para unirse.
- Dada una sala abierta, cuando un jugador se une desde la lista o mediante el código correcto, entonces queda asociado a la misma sala.
- Dada una copia limpia del repositorio, cuando el evaluador sigue el README, entonces puede comprobar una petición incompleta, un recurso inexistente, una jugada inválida y que ninguno altera el estado persistido.
- Dada la entrega, cuando se inspecciona el README, entonces se encuentran la explicación arquitectónica, los contratos, las dependencias y comandos, los límites del juego, la aportación propia, la verificación y las capturas pedidas.
- Dado el código fuente del repositorio, cuando se revisa el contenido versionado, entonces no hay credenciales, rutas personales ni binarios/resultados de compilación prohibidos.

## Points to clarify

- **suposición tomada** — Una partida activa se conserva al desconectarse un jugador; el jugador puede reanudarla mediante un token temporal conservado en el mismo navegador y no pierde automáticamente. El sistema indica desconexión tras 10 segundos sin heartbeat. *Base:* decisiones del usuario para evitar perder una partida y no introducir cuentas. *Riesgo:* el token identifica una sesión de navegador, no a una persona.
- **suposición tomada** — Cada sala tiene exactamente dos jugadores y se accede mediante código; cada jugador usa un nombre temporal sin cuenta. *Base:* decisión del usuario y opción más pequeña que satisface la conexión entre jugadores. *Riesgo:* no ofrece identidad persistente ni espectadores.
- **suposición tomada** — La lista pública de salas abiertas es la aportación propia. *Base:* el enunciado la ofrece como ejemplo de mejora y el acceso por código ya satisface el mecanismo mínimo de conexión. *Riesgo:* debe presentarse como una mejora adicional y demostrarse en la defensa; los nombres temporales visibles no son identidades verificadas.
- **suposición tomada** — La legalidad de movimientos sigue las Leyes FIDE vigentes al entregar, sin reloj. Las tablas incluyen detección automática de ahogado, posición muerta, quinta repetición y regla de setenta y cinco movimientos; además, un jugador puede ofrecer tablas y el rival aceptar/rechazar. Se excluyen reclamaciones por triple repetición y por cincuenta movimientos. *Base:* decisión confirmada por el estudiante y registrada en la constitución v1.0.1. *Riesgo:* no se implementan esas dos reclamaciones de las Leyes FIDE.
- **decisión diferida** — Diseño visual detallado y textos finales de la interfaz. *Base:* se decidirán al diseñar el frontend; la defensa requiere capturas, pero los PDFs no prescriben un aspecto visual. *Riesgo:* las capturas no podrán evaluarse hasta concretar la referencia visual.

## Clarifications

- 2026-12-29 — Se fijan las Leyes del Ajedrez de la FIDE vigentes al momento de la entrega como referencia de legalidad de movimientos, sin reloj. Confirmado por el usuario.
- 2026-12-29 — Las partidas son para dos jugadores con nombres temporales; se crean y se encuentran mediante lista pública o código, sin cuentas. Confirmado por el usuario.
- 2026-12-29 — La interfaz será web en navegador y estará separada del backend. Confirmado por el usuario.
- 2026-12-29 — Una desconexión no termina ni pierde automáticamente la partida; el jugador puede reanudarla. Confirmado por el usuario.
- 2026-12-29 — La aportación propia será una lista pública de salas disponibles; se descarta contar la reproducción como mejora propia por su cercanía al mínimo descrito en el enunciado. Confirmado por el usuario.
- 2026-12-29 — El código fuente se escribe en inglés y la interfaz/README se redactan en español para facilitar la defensa. Confirmado por el usuario.
- 2026-12-29 — Se dejan las tecnologías para la constitución y el protocolo/módulos para el plan técnico; el detalle visual se decidirá al diseñar el frontend.
- 2026-12-29 — Se ratifica la constitución v1.0.0, que fija HTML/CSS/JavaScript nativos, Java 21, Javalin, Gson, SQLite JDBC, Maven Wrapper y los mandatos técnicos; el protocolo y la organización de módulos pasan al plan.
- 2026-12-30 — Se aprueba el alcance de tablas: casos automáticos FIDE y acuerdo mediante oferta aceptada; no se implementan reclamaciones por triple repetición o regla de cincuenta movimientos. La oferta puede rechazarse y la partida continúa.
- 2026-12-30 — Se actualiza la especificación conforme a la constitución v1.0.1 y se distingue el requisito de arranque desde clon limpio del recorrido funcional reproducible.
- 2026-12-29 — Para reanudar sin cuentas, se conservará un token temporal en el mismo navegador. Confirmado por el usuario.
- 2026-12-29 — Se aprueba REST/JSON con polling cada 1 segundo, señal de desconexión a los 10 segundos y ejecución local del frontend en `http://localhost:8000` y API en `http://localhost:8080`.
