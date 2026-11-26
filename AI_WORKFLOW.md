# AI_WORKFLOW — TechStore

Registro breve de las instrucciones, decisiones técnicas, correcciones y comprobaciones del desarrollo. No se registran como realizadas las verificaciones manuales que aún no se han ejecutado.

## Fase 1 — Arquitectura, base de datos y backend

- **Solicitud:** preparar una aplicación académica Java 21 con Maven, arquitectura por capas, API REST con Servlets, JDBC/HikariCP y MySQL; incluir los CRUD de productos, categorías y proveedores, filtros y relaciones producto-proveedor.
- **Decisiones:** WAR para Tomcat; HTML/CSS/JavaScript sin framework en el cliente; DTO para las solicitudes/respuestas; consultas JDBC con `PreparedStatement`; credenciales de base de datos mediante variables de entorno; inicialización SQL en `src/main/resources/db/init.sql`.
- **Resultado:** backend REST, modelos, DTO, DAOs JDBC, servicios, configuración, excepciones, esquema/datos de ejemplo y pruebas de servicio. Commit de fase: `ad4fe69` (`Fase 1: arquitectura, base de datos y backend REST`).
- **Corrección realizada:** el directorio no tenía repositorio Git, por lo que se inicializó en la rama `main` antes de registrar el trabajo.
- **Comprobación registrada:** `mvn verify` finalizó con éxito y las seis pruebas existentes pasaron. No se ejecutó la aplicación contra una instancia MySQL ni una prueba de integración desplegada en Tomcat.

## Fase 2 — Diseño del frontend y conexión con el backend

- **Solicitud:** construir las pantallas de inicio, productos, categorías, proveedores e inventario; utilizar exclusivamente HTML5, CSS3 y JavaScript puro; conectar por `fetch`; implementar CRUD, filtros, avisos y formularios accesibles y responsive.
- **Decisiones de compatibilidad:** consumir `GET/POST /api/productos`, `GET/PUT/DELETE /api/productos/{id}`, los mismos patrones para `/api/categorias` y `/api/proveedores`; usar `q` y `categoriaId` en la búsqueda de productos; enviar en cada `PUT` de producto el DTO completo (`codigo`, `nombre`, `descripcion`, `precio`, `stock`, `categoriaId`, `proveedorIds`). Las ilustraciones SVG son locales y originales.
- **Resultado:** interfaz estática en `src/main/webapp`, con vistas de administración y estados de carga/error, operaciones de formulario, confirmación de borrado y actualización de existencias mediante el endpoint existente. Sin cambios en Java ni SQL.
- **Prompts/proceso resumidos:** petición inicial de fase 1 (arquitectura/backend) y petición de fase 2 (interfaz y conexión con API), incluyendo la indicación explícita de revisar controladores, rutas y DTO antes del desarrollo.
- **Comprobaciones realizadas:** `node --check src/main/webapp/js/app.js` y `git diff --check` finalizaron sin errores; `mvn verify` terminó en `BUILD SUCCESS` con seis pruebas aprobadas y empaquetó `target/techstore.war`. `jar tf target/techstore.war` confirmó que incluye `index.html`, CSS, JavaScript y las seis ilustraciones SVG.
- **Validación de fase 3:** la aplicación se desplegó en Tomcat y los endpoints reales se comprobaron contra MySQL. No se realizó una revisión visual manual en navegador, por lo que no se afirma esa comprobación.
- **Registro Git:** commit descriptivo de fase 2 tras completar las comprobaciones.

## Fase 3 — Docker Compose, despliegue y persistencia

- **Configuración:** `Dockerfile` multi-stage compila con Maven y Java 21 y despliega el WAR en Tomcat 10.1; `docker-compose.yml` define app, MySQL 8.4 y phpMyAdmin. La red de backend está aislada, solo la aplicación y phpMyAdmin publican puertos, MySQL no se expone al host, y el volumen nombrado `mysql-data` conserva los datos. El esquema UTF-8/`utf8mb4`, healthcheck y `depends_on: condition: service_healthy` están configurados. `.env` está ignorado por Git; `.dockerignore` excluye secretos, `.git` y `target`; `.env.example` y `README.md` documentan el inicio local.
- **Puertos:** se comprobaron como disponibles antes del despliegue; aplicación `8080`, phpMyAdmin `8081` y MySQL interno `3306` sin publicación al host.
- **Error corregido:** la primera petición de API al contenedor devolvió `No suitable driver` aunque Connector/J estaba incluido en el WAR. Se indicó explícitamente `com.mysql.cj.jdbc.Driver` en `DatabaseConfig`; después de reconstruir, las peticiones API y las operaciones contra MySQL funcionaron.
- **Build y pruebas:** `docker compose config` y `docker compose up --build -d` finalizaron correctamente. `mvn verify` local y `mvn clean verify` del Docker build terminaron en `BUILD SUCCESS`, 6 pruebas aprobadas y cero fallos, errores u omisiones. También pasaron `node --check src/main/webapp/js/app.js` y `git diff --check`.
- **Integración:** app y phpMyAdmin respondieron HTTP 200; `/api/productos`, `/api/categorias` y `/api/proveedores` devolvieron 11, 6 y 3 registros. MySQL contiene las cuatro tablas y 6 categorías, 3 proveedores, 11 productos y 11 asociaciones producto-proveedor.
- **CRUD y persistencia:** se probaron GET/POST/PUT/DELETE de categoría, proveedor y producto con registros temporales; se verificaron la relación producto-proveedor y la actualización de stock, y se eliminaron los registros. Una categoría temporal adicional sobrevivió a `docker compose down` seguido de `docker compose up -d` (sin `-v`), se comprobó y se eliminó; el recuento final volvió a 6 categorías.
- **Estado al cierre:** `app` y `phpmyadmin` están en ejecución y `db` está `healthy`; las rutas y recuentos se comprobaron tras el último reinicio. Los logs muestran avisos no bloqueantes de `ServerName` de Apache/phpMyAdmin y de SLF4J sin proveedor; no impidieron el despliegue ni las solicitudes comprobadas.

## Fase 4 — Auditoría, pruebas y corrección de errores

- **Auditoría de requisitos:** revisadas capas Servlet/Service/DAO, DTO, JDBC parametrizado con `PreparedStatement`, pool HikariCP, validaciones, códigos HTTP, configuración por variables de entorno, Docker Compose/volumen, UTF-8 e integración frontend `fetch` con `/api`. No se modificó el diseño visual ni se añadieron frameworks.
- **Cobertura automatizada:** 37 pruebas unitarias con JUnit 5/Mockito (14 producto, 8 categoría, 8 proveedor y 7 servlet) y 9 pruebas DAO de integración contra MySQL 8.4 de Testcontainers. El contenedor usa una base `techstore_test` efímera y el `src/main/resources/db/init.sql` real; no conecta ni escribe en el volumen `mysql-data`.
- **Resultado de `mvn clean verify`:** `BUILD SUCCESS`, 46 pruebas aprobadas, 0 fallos, 0 errores y 0 omitidas; WAR generado. La sintaxis de `src/main/webapp/js/app.js` (`node --check`) y `git diff --check` también finalizaron correctamente.
- **Compatibilidad Docker/tests:** Testcontainers `1.21.3` no detectaba Docker Engine 29 por la versión API antigua; actualizado a `1.21.4`. El perfil Maven `docker-build` excluye únicamente la integración que necesita el daemon, no disponible durante `docker build`, y ejecuta las 37 pruebas unitarias; `mvn clean verify` en el host ejecuta las 46.
- **Errores corregidos:** `stock` omitido ya no se interpreta como cero; errores de integridad/duplicidad pasan a HTTP 409 (incluido MySQL error 3819), los errores de validación devuelven 400 y los de persistencia no exponen SQL. La validación de correo recorta espacios antes de comprobar el formato.
- **Esquema y datos:** `init.sql` fija `utf8mb4` y utiliza la base seleccionada por `MYSQL_DATABASE`, sin forzar el nombre `techstore`. Se reparó en la base persistida el texto semilla doblemente codificado; los recuentos permanecen en 11 productos, 6 categorías y 3 proveedores. Las pruebas verifican acentos correctos en la inicialización aislada.
- **Seguridad y despliegue:** se retiraron las claves locales del README, se confirmó que `.env` está ignorado y no versionado, y se rotaron las credenciales locales de app y root sin borrar el volumen. Los valores antiguos del README aún constan en un commit histórico, pero ya no son válidos; no se reescribió el historial. `docker compose config --quiet`, rebuild y servicios `app`/`phpmyadmin` HTTP 200 y `db healthy` comprobados.
- **Endpoints reales:** GET de productos/categorías/proveedores devuelve HTTP 200 con 11/6/3 registros; producto sin `stock` devuelve 400, producto inexistente 404 y filtro inválido 400; phpMyAdmin responde 200. No se afirma una revisión visual manual del navegador.

## Fases pendientes

- **Fase 5:** documentación final, GitHub y preparación del ZIP de entrega.