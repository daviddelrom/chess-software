# Propuesta — Sistema de salas de ajedrez

## Problema

La entrega debe demostrar un sistema de ajedrez completo como producto académico: salas compartidas, juego entre dos personas, persistencia, separación arquitectónica y evidencias evaluables. El repositorio todavía no contiene código de la aplicación.

## Intención

Definir un alcance que cumpla los requisitos del profesor, sea reproducible desde un clon limpio y pueda explicarse durante la defensa. La prioridad declarada es mantener el código tan sencillo como permita el alcance acordado.

## Alcance / fuera de alcance

El núcleo obligatorio incluye un frontend separado del backend, creación y unión a salas, juego compartido, registro persistente e histórico, contratos documentados, arquitectura hexagonal proporcionada en ambas aplicaciones y un README con capturas y verificación.

La definición acordada añade legalidad de movimientos según FIDE sin reloj, tablas automáticas y tablas por acuerdo mediante oferta aceptada; excluye reclamaciones por triple repetición y cincuenta movimientos. Los jugadores usan nombres temporales y salas de dos plazas accesibles por código. La aportación propia elegida es una lista pública de salas abiertas.

No se proponen cuentas, IA, chat, espectadores, relojes ni funciones de torneo.

Todo el código fuente se escribirá en inglés. La interfaz y el README se redactarán en español para apoyar el aprendizaje y la defensa.

## Material revisado

- `RAW/Documentos/proyecto_ajedrez.pdf`: requisitos, entregables, arquitectura y rúbrica específica.
- `RAW/Documentos/guia_general_practicas.pdf`: repositorio, README, calidad y evaluación común.
- `RAW/Documentos/Defensa/Preguntas-reales-defensa-Ajedrez-y-Presencia.pdf`: temas relatados de defensas previas; se usa como guía de preparación, no como rúbrica oficial.

## Alternativas consideradas

1. **Legalidad FIDE, tablas automáticas/acordadas, dos jugadores y lista de salas abiertas.** Cumple el alcance funcional y añade una mejora demostrable citada en el enunciado. Excluir las reclamaciones de triple repetición y cincuenta movimientos acota los casos sin quitar la legalidad de movimientos.
2. **Subconjunto documentado de reglas.** Reduce considerablemente el trabajo y el enunciado lo permite si los límites quedan claros. No coincide con la decisión del usuario de implementar todas las reglas estándar.
3. **Producto social ampliado.** Añade cuentas, chat, espectadores o reloj. No es necesario para la rúbrica base y eleva el coste de implementación y defensa.

## Costes y riesgos

- La opción elegida tiene más alcance que el mínimo exigido por el profesor; la legalidad, las tablas automáticas y las ofertas acordadas requieren pruebas cuidadosas.
- La especificación del curso no fija tecnologías, formato visual ni una referencia normativa detallada para resolver cada situación de ajedrez.
- La lista debe incluir solo salas que admiten a otro jugador; no añade roles de espectador ni cuentas.

## Reversión

Antes de implementar, el usuario puede reducir el alcance de reglas o retirar la aportación propia. Tras implementar, cualquier reducción debe conservar el registro y la lectura de partidas exigidos por la entrega.

## Criterios de éxito

- Dos personas pueden iniciar y completar una partida desde el frontend.
- Un jugador puede descubrir una sala abierta en la lista o unirse con su código.
- Las partidas y sus movimientos quedan consultables tras reiniciar el backend.
- La ejecución, arquitectura, verificación y capturas se entienden desde el README.
- El estudiante puede explicar las responsabilidades del código y seguir una jugada desde la interfaz hasta el estado persistido.
- Los nombres y comentarios del código están en inglés; la interfaz y la documentación de la entrega usan español.

## Recomendación

Avanzar con legalidad de movimientos FIDE, tablas automáticas y ofertas acordadas; sin reloj, reclamaciones por triple repetición/cincuenta movimientos ni funciones sociales. El alcance se ratificó en la constitución v1.0.1 el 2026-12-30.
