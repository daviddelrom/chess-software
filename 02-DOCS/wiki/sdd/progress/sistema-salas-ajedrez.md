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
- commit: T001 y la documentación del proyecto se incluyen en el commit inicial; los archivos de automatización local del harness quedan fuera.
