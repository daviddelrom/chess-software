---
type: reference
title: Convenciones Java del proyecto
description: Stack y convenciones para el backend del sistema de salas de ajedrez.
tags: [stack, java, maven]
topic: stack
---

# Convenciones Java del proyecto

- **Versión:** Java 21, compilado con `--release 21`. El JDK instalado en una máquina no cambia la versión objetivo; el código no usa APIs posteriores ni funciones preview.
- **Build:** Maven Wrapper 3.4.0 en modo `only-script` con Apache Maven 3.9.11; usar `./mvnw` en Linux/macOS y `mvnw.cmd` en Windows.
- **Dependencias:** Javalin 6.7.0 para HTTP, Gson 2.13.2 para JSON y SQLite JDBC 3.50.3.0 para persistencia. El dominio y los casos de uso no dependen de esas bibliotecas.
- **Diseño:** preferir valores inmutables y `record` para datos sin identidad. Usar clases cuando haya estado o ciclo de vida; no añadir patrones o capas que no ayuden a la arquitectura aprobada.
- **Errores y recursos:** validar invariantes al construir valores, usar `Optional` solo como tipo de retorno y cerrar recursos JDBC con `try-with-resources`.
- **SQL:** todos los valores externos se enlazan mediante parámetros de `PreparedStatement`; no se concatenan en consultas.
- **Pruebas:** JUnit Jupiter 5.13.4 mediante Maven Surefire 3.5.2; escribir y observar primero una prueba que falle, y después implementar el comportamiento mínimo.
- **Concurrencia:** no se fija un modelo antes de que los casos de uso lo necesiten. No se usan APIs posteriores a Java 21 ni concurrencia preview.
- **Compilación:** Maven Compiler Plugin 3.13.0; los avisos del compilador se tratan como errores para evitar dejar problemas conocidos en el build.
