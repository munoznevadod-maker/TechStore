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
- **Pendiente de validación integrada:** no se desplegó la aplicación en Tomcat ni se conectó a MySQL; por ello, el uso real de la interfaz contra la API y la base de datos no se da por comprobado.
- **Registro Git:** commit descriptivo de fase 2 tras completar las comprobaciones.

## Fases pendientes

- **Fase 3:** Docker Compose, persistencia y servicios de contenedor.
- **Fase 4:** pruebas automáticas y de integración adicionales, comprobaciones y corrección de errores.
- **Fase 5:** documentación final, GitHub y preparación del ZIP de entrega.