# AI_WORKFLOW — TechStore

Registro de ingeniería de las cinco fases. Las solicitudes se resumen a partir del historial disponible: no se presentan como transcripciones literales cuando el historial está resumido. Se anotan solo resultados observados; no se atribuyen al alumno acciones manuales no realizadas.

## Prompts y solicitudes por fase

1. **Fase 1:** reanudar la primera fase a partir de las instrucciones y archivos existentes, implementar el backend de TechStore de forma autónoma y verificar la compilación, explicando y corrigiendo errores encontrados.
2. **Fase 2:** crear el frontend completo en español con HTML5, CSS3 y JavaScript puro, revisar antes los controladores/endpoints/DTO, conectar con `fetch`, implementar las cinco pantallas y CRUD, validar y volver a compilar; actualizar este registro, crear commit y no iniciar la fase 3 hasta que se solicite.
3. **Fase 3:** consultar las instrucciones externas indicadas por el usuario y ejecutarlas en el proyecto conservando las fases anteriores; configurar Docker Compose/persistencia y no iniciar la fase 4.
4. **Fase 4:** auditar requisitos, ampliar JUnit 5/Mockito y pruebas de integración aisladas, corregir errores, verificar los endpoints reales, conservar los 11/6/3 registros, actualizar el registro y crear commit; no comenzar fase 5.
5. **Fase 5:** completar README técnico y este registro, documentar todas las fases y auditorías, repetir las comprobaciones, revisar credenciales y ZIP, crear un commit descriptivo, comprobar remoto GitHub sin publicar y generar/verificar `TechStore_ENTREGA.zip` en el escritorio, conservando código, diseño, funcionalidades y datos.

## Fase 1 — Arquitectura, base de datos y backend REST

- **Decisiones:** aplicación WAR para Tomcat, Java con compilación `release 21`, arquitectura Servlet/Service/DAO, DTO para solicitudes/respuestas, JDBC con `PreparedStatement`, HikariCP y credenciales leídas desde variables de entorno. MySQL se inicializa desde `src/main/resources/db/init.sql`.
- **Resultado:** modelos, DTO, DAOs, servicios, validaciones, excepciones, controladores CRUD y esquema relacional. Commit `ad4fe69` (`Fase 1: arquitectura, base de datos y backend REST`).
- **Incidencia/corrección:** la carpeta inicial no tenía repositorio Git; se inicializó `main` para registrar el trabajo.
- **Prueba registrada entonces:** `mvn verify`, 6 pruebas aprobadas. En esa etapa no se ejecutó la aplicación contra MySQL ni una integración desplegada.

## Fase 2 — Frontend y conexión con el backend

- **Decisiones/alcance:** HTML/CSS/JavaScript sin framework, interfaz en español responsive, recursos SVG locales; navegación Inicio, Productos, Categorías, Proveedores e Inventario. Los formularios de producto usan el DTO completo, incluidos `categoriaId` y `proveedorIds`.
- **Resultado:** `src/main/webapp/index.html`, `css/styles.css`, `js/app.js` y seis ilustraciones locales; CRUD vía `fetch`, búsqueda/filtro, actualización de stock, validaciones, confirmaciones, estados de carga y mensajes.
- **Comprobaciones registradas:** `node --check`, `git diff --check`, `mvn verify` con 6 pruebas y presencia de los recursos web en el WAR. La integración con API y DB se comprobó después durante fase 3.
- **Commit:** `b9b0ef5` (`Fase 2: frontend responsive conectado con API REST`). No se hizo revisión visual manual del navegador.

## Fase 3 — Despliegue Docker y persistencia

- **Decisiones:** Dockerfile multi-stage (Maven/JDK 21 y Tomcat 10.1/JDK 21), Compose con app, MySQL 8.4 y phpMyAdmin, red backend interna, healthcheck, `depends_on` saludable y volumen `mysql-data`. MySQL no publica su puerto al host; `.env` y `target` se excluyen del contexto/seguimiento.
- **Error y corrección:** una petición inicial al backend devolvió `No suitable driver`; se configuró el driver `com.mysql.cj.jdbc.Driver` explícitamente. Después funcionaron las operaciones contra MySQL.
- **Verificaciones registradas en esta fase:** configuración y build Docker, seis pruebas, API y phpMyAdmin HTTP 200, CRUD temporal de las tres entidades, asociación proveedor-producto, stock y persistencia tras reiniciar Compose sin borrar el volumen. Recuentos restaurados a 11 productos, 6 categorías y 3 proveedores.
- **Commit:** `dfc197d` (`Fase 3: Docker Compose y persistencia de base de datos`). Los avisos Apache/SLF4J anotados entonces no bloquearon las pruebas.

## Fase 4 — Pruebas automatizadas, auditoría y correcciones

- **Cobertura:** 37 pruebas unitarias JUnit 5/Mockito (14 producto, 8 categoría, 8 proveedor y 7 servlet), más 9 pruebas DAO de integración en MySQL 8.4 con Testcontainers. El contenedor integra el `init.sql` del proyecto en una base efímera y no usa el volumen de desarrollo.
- **Correcciones:** dependencia Testcontainers actualizada de 1.21.3 a 1.21.4 para compatibilidad con Docker Engine 29; `stock` ausente pasa a error de validación; errores de unicidad/integridad HTTP 409; validaciones HTTP 400; errores internos no filtran detalles SQL; normalización del correo y textos de semilla UTF-8.
- **Decisión de build:** perfil `docker-build` omite únicamente las pruebas de integración que requieren el daemon del host; `mvn clean verify` local ejecuta la suite completa.
- **Resultado registrado:** 46 pruebas aprobadas, 0 fallos, 0 errores, 0 omitidas; `node --check`, endpoints, recuentos y persistencia comprobados. Commit `027c460` (`Fase 4: pruebas automatizadas y correcciones`).

## Fase 5 — Documentación, auditoría y entrega

- **Cambios de documentación:** README en español ampliado con objetivos, tecnologías, requisitos, árbol, capas, ERD, arquitectura Docker, tablas/relaciones, endpoints/payloads, variables, build/despliegue, puertos, ejemplos ficticios, manual, pruebas y solución de problemas. Este documento registra prompts resumidos, decisiones, incidencias, comprobaciones y limitaciones.
- **Revalidación real de esta fase:** `mvn clean verify` compiló 31 fuentes principales y 5 fuentes de prueba con `release 21`; **46 pruebas ejecutadas, 46 aprobadas, 0 fallos, 0 errores y 0 omitidas** (37 unitarias y 9 de integración Testcontainers). Se generó `target/techstore.war`. Mockito emitió un aviso no bloqueante sobre carga dinámica del agente en futuras versiones de Java; no fue un fallo de pruebas.
- **Comprobaciones adicionales reales:** `node --check src/main/webapp/js/app.js`, `docker compose config --quiet` y `git diff --check` finalizaron correctamente. La web y las rutas `/api/productos`, `/api/categorias` y `/api/proveedores` respondieron HTTP 200 con 11, 6 y 3 registros; phpMyAdmin respondió HTTP 200. Los tres servicios estaban en ejecución y MySQL `healthy`.
- **Entorno de compilación:** `pom.xml` exige `release 21` y el Dockerfile usa JDK 21. En esta revalidación el Maven local fue 3.9.15 y se ejecutó sobre JDK 25; no se afirma una prueba local separada bajo JDK 21.
- **Datos:** no se ejecutó ninguna escritura de aplicación durante esta revalidación. Las pruebas DAO utilizaron Testcontainers aislado; los recuentos del contenedor de desarrollo siguen en 11 productos, 6 categorías y 3 proveedores.
- **Comprobación GitHub:** no hay remoto configurado. No se creó repositorio ni se publicó contenido. Los pasos mínimos para conectar un repositorio vacío aparecen al final de este documento.
- **Paquete de entrega:** `C:\Users\User\Desktop\TechStore_ENTREGA.zip` se actualizó tras la limpieza de seguridad. Validación: 66 entradas, 31 fuentes Java y 5 archivos de pruebas; están los archivos obligatorios y faltan `.env`, `.git`, `target`, `.idea` y temporales.
- **Uso de Junie:** Junie inspeccionó archivos/configuración, editó la documentación, ejecutó compilación/pruebas y verificaciones disponibles, revisó Git y preparó el paquete de entrega. No se afirma una comprobación visual manual del alumno ni del agente.

## Auditoría de requisitos

| Requisito | Evidencia actual | Estado |
|---|---|---|
| Java y Maven | `pom.xml` configura compilación `release 21`; build Docker JDK 21; Maven 3.9.15 usado en la revalidación local sobre JDK 25. | Cumplido; no se repitió build local con JDK 21. |
| HTML, CSS y JavaScript | `src/main/webapp`; JS puro y `fetch`, sin framework; `node --check` pasó. | Cumplido |
| Arquitectura por capas y DTO | Paquetes `controller`, `service`, `dao`, `model`, `dto`, `config`. | Cumplido |
| JDBC y `PreparedStatement` | DAOs JDBC usan parámetros; operaciones producto-relación usan transacciones. | Cumplido |
| Base relacional y relaciones 1:N / N:M | `categorias`→`productos`, y relación `productos`↔`proveedores` mediante `producto_proveedor`. | Cumplido |
| `init.sql` | Crea las cuatro tablas y carga datos iniciales; MySQL aplica el script al inicializar un volumen vacío. | Cumplido |
| CRUD | API y frontend para productos, categorías y proveedores; asociación y actualización de stock. | Cumplido |
| Variables de entorno | Compose recibe claves en `.env`; `.env.example` usa marcadores. Backend consume `DB_URL`, `DB_USER`, `DB_PASSWORD`. | Cumplido |
| Dockerfile multi-stage / Compose | Etapas Maven→Tomcat y servicios app/db/phpMyAdmin. | Cumplido |
| Healthcheck y volumen | Healthcheck MySQL, dependencia saludable y volumen nombrado `mysql-data`. | Cumplido; verificado en ejecución. |
| Pruebas unitarias e integración | `mvn clean verify`: 46/46 aprobadas; Testcontainers usa DB separada. | Cumplido |
| Historial de commits | Cinco fases registradas en `main`; los mensajes se conservaron durante la limpieza, aunque cambiaron los hashes desde fase 3. | Cumplido |
| Documentación técnica | README y registro AI_WORKFLOW en español, incluyendo diagramas y limitaciones. | Cumplido |

## Limpieza de seguridad del historial Git

- **Hallazgo:** valores de credenciales locales antiguas aparecían en el README de commits históricos de las fases 3 y 4. `.env` nunca fue rastreado; las credenciales locales ya estaban rotadas según el registro de fase 4.
- **Procedimiento:** `git-filter-repo` 2.47.0 aplicó una sustitución acotada al contenido histórico y a los mensajes de commit de todas las referencias. Se conservaron los seis mensajes descriptivos de las cinco fases; los hashes desde la fase 3 cambiaron.
- **Verificación:** se analizaron los seis commits y 70 blobs únicos alcanzables y se obtuvieron cero coincidencias con el patrón histórico. Solo existe `main`, sin etiquetas ni remoto; `git fsck --full --no-reflogs --unreachable` informó cero objetos no alcanzables y el reflog quedó vacío.
- `.env` local sigue ignorado por `.gitignore` y no está rastreado; `.env.example` conserva únicamente marcadores ficticios. El bundle de recuperación temporal y la regla de sustitución se retiraron después de verificar la reescritura.
- La reescritura modifica los hashes de fase 3 en adelante; cualquier clon o copia anterior debe sustituirse antes de publicar. No se creó remoto ni se publicó el repositorio.

## Seguridad, límites y comprobaciones pendientes

- El archivo `.env` local está presente, lo excluye `.gitignore` y `git ls-files .env` no devuelve ruta; el ZIP de entrega excluye `.env` y se valida tras actualizarlo.
- No existe remoto GitHub configurado. Para conectarlo cuando se autorice: crear en GitHub un repositorio vacío (sin README/plantilla), copiar su URL HTTPS y ejecutar `git remote add origin <URL>`; comprobar con `git remote -v`. **No ejecutar `git push` sin autorización expresa.**
- No se ha realizado revisión visual manual en navegador. La aplicación no incorpora autenticación ni TLS; endurecerla antes de cualquier exposición pública queda fuera de esta entrega.
- Para conservar la base local, no borrar el volumen `mysql-data` ni ejecutar `docker compose down -v`. El script `init.sql` no migra automáticamente bases ya inicializadas.

## Commits por fase

- `ad4fe69` — Fase 1: arquitectura, base de datos y backend REST.
- `b9b0ef5` — Fase 2: frontend responsive conectado con API REST.
- `dfc197d` — Fase 3: Docker Compose y persistencia de base de datos.
- `027c460` — Fase 4: pruebas automatizadas y correcciones.
- `6cce566` — Fase 5: documentación técnica y preparación de entrega.
- `b9ddc88` — Fase 5: registrar resultados de verificación y entrega.