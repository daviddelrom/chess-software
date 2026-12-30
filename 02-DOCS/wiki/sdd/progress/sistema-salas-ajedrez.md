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
