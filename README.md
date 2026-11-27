# TechStore

Aplicación académica de gestión de una tienda informática para el módulo de Acceso a Datos de segundo de DAM. Permite mantener el catálogo, las categorías, los proveedores y las existencias mediante una interfaz web en español y una API REST conectada a MySQL.

## Objetivos

- Aplicar una arquitectura Java por capas con Servlets, servicios, DAOs, modelos y DTO.
- Practicar JDBC seguro con `PreparedStatement`, transacciones y un pool HikariCP.
- Diseñar una base de datos relacional que represente categorías, productos y proveedores.
- Implementar operaciones CRUD y validaciones tanto en la interfaz como en el backend.
- Desplegar la aplicación y la base de datos mediante Docker Compose, con datos persistentes.
- Automatizar pruebas unitarias y de integración sin modificar la base persistente de desarrollo.

## Funcionalidades

- Panel inicial con totales y aviso de poco stock (cinco unidades o menos).
- Catálogo de productos con imágenes SVG locales, búsqueda, filtro por categoría y CRUD.
- Mantenimiento de categorías y proveedores; asociación de uno o varios proveedores a cada producto.
- Vista de inventario con estado disponible, stock bajo o agotado y actualización de existencias.
- Formularios validados, confirmación antes de eliminar, indicadores de carga y mensajes de error/éxito.
- Registro e inicio de sesión con contraseñas BCrypt, sesiones seguras y cierre de sesión.
- Roles `ADMIN` y `USUARIO`: el usuario consulta el catálogo y el administrador gestiona el inventario; los permisos se verifican en el servidor.
- Interfaz responsive en HTML5, CSS3 y JavaScript puro; no utiliza frameworks de frontend.

## Tecnologías

| Área | Tecnología |
|---|---|
| Backend | Java 21 como versión objetivo, Jakarta Servlet 6, Jackson, BCrypt (`jbcrypt`) |
| Persistencia | JDBC, `PreparedStatement`, HikariCP 6.3, MySQL Connector/J 9.3 y migraciones SQL idempotentes |
| Base de datos | MySQL 8.4, esquema y datos iniciales en `init.sql` |
| Frontend | HTML5, CSS3, JavaScript ES6 y `fetch`, SVG locales |
| Servidor | Apache Tomcat 10.1 sobre JDK 21; artefacto WAR |
| Construcción | Maven (plugin compiler con `release 21`) |
| Contenedores | Docker multi-stage y Docker Compose v2; phpMyAdmin 5.2 |
| Pruebas | JUnit 5, Mockito y Testcontainers con MySQL 8.4 |

## Requisitos

- Para el despliegue recomendado: Docker Desktop o Docker Engine con Docker Compose v2.
- Para compilar y ejecutar todas las pruebas desde el equipo: JDK 21 o compatible con `--release 21`, Maven 3.9 o posterior y Docker operativo (Testcontainers necesita el daemon para las pruebas de integración).
- Puertos locales libres `8080` (aplicación) y `8081` (phpMyAdmin). MySQL escucha en `3306` dentro de la red Docker, no se publica al host.
- La compilación observada en el entorno de desarrollo se ejecutó con Maven 3.9.15 y JDK 25; `pom.xml` mantiene `release 21` y el Dockerfile usa imágenes Java 21.

## Estructura del proyecto

```text
.
├── .dockerignore
├── .env.example
├── .gitignore
├── AI_WORKFLOW.md
├── Dockerfile
├── docker-compose.yml
├── pom.xml
├── README.md
└── src
    ├── main
    │   ├── java/com/techstore
    │   │   ├── config/       # HikariCP, ciclo de vida, migración, filtros y JSON
    │   │   ├── controller/   # Servlets REST y autenticación
    │   │   ├── dao/          # Contratos y DAOs JDBC
    │   │   ├── dto/          # DTO de solicitud y respuesta
    │   │   ├── exception/    # Excepciones de validación y persistencia
    │   │   ├── model/        # Entidades del dominio
    │   │   └── service/      # Reglas de negocio y validación
    │   ├── resources/db/     # init.sql y migraciones incrementales
    │   └── webapp/           # index/login/register, CSS, JS y SVG locales
    └── test
        └── java/com/techstore
            ├── config/       # Bootstrap ADMIN y filtro de seguridad
            ├── controller/   # Pruebas de códigos HTTP y sesión
            ├── dao/jdbc/     # Pruebas JDBC de integración
            └── service/      # Pruebas unitarias con Mockito
```

## Arquitectura por capas

```mermaid
flowchart LR
    Usuario[Usuario / navegador] -->|HTML, CSS, JS y fetch| Vista[src/main/webapp]
    Vista -->|HTTP y JSON| Filtro[Filtro de sesión, rol y CSRF]
    Filtro --> Controladores[Servlets REST]
    Controladores --> DTO[DTO de solicitud y respuesta]
    Controladores --> Servicios[Servicios: reglas y validación]
    Servicios --> DAOs[Interfaces DAO]
    DAOs --> JDBC[DAOs JDBC con PreparedStatement]
    Servicios --> BCrypt[BCrypt]
    JDBC --> Pool[HikariCP DataSource]
    Pool --> BD[(MySQL 8.4)]
```

Los controladores adaptan HTTP/JSON, los servicios validan y coordinan las reglas de negocio, y los DAOs encapsulan SQL y transacciones. Los modelos representan los datos internos y los DTO definen el contrato JSON; las vistas no contienen Java ni SQL. `DatabaseConfig` crea el pool HikariCP y obtiene `DB_URL`, `DB_USER` y `DB_PASSWORD` del entorno (la URL tiene un valor local predeterminado; usuario y contraseña son obligatorios).

## Modelo entidad-relación

```mermaid
erDiagram
    CATEGORIAS ||--o{ PRODUCTOS : clasifica
    PRODUCTOS ||--o{ PRODUCTO_PROVEEDOR : tiene
    PROVEEDORES ||--o{ PRODUCTO_PROVEEDOR : suministra

    CATEGORIAS {
        BIGINT id PK
        VARCHAR nombre UK
        VARCHAR descripcion
    }
    PRODUCTOS {
        BIGINT id PK
        VARCHAR codigo UK
        VARCHAR nombre
        VARCHAR descripcion
        DECIMAL precio
        INT stock
        BIGINT categoria_id FK
        TIMESTAMP fecha_creacion
    }
    PROVEEDORES {
        BIGINT id PK
        VARCHAR nombre UK
        VARCHAR contacto
        VARCHAR email
        VARCHAR telefono
        VARCHAR direccion
    }
    PRODUCTO_PROVEEDOR {
        BIGINT producto_id PK, FK
        BIGINT proveedor_id PK, FK
    }
    USUARIOS {
        BIGINT id_usuario PK
        VARCHAR nombre
        VARCHAR apellidos
        VARCHAR username UK
        VARCHAR email UK
        VARCHAR password_hash
        ENUM rol
        TIMESTAMP fecha_registro
    }
```

`categorias` tiene una relación 1:N con `productos`: cada producto pertenece a una categoría (`ON DELETE RESTRICT`). `productos` y `proveedores` tienen una relación N:M implementada por `producto_proveedor`, cuya clave primaria compuesta evita duplicar asociaciones; las dos claves foráneas eliminan las asociaciones al borrar el producto o el proveedor (`ON DELETE CASCADE`). Los precios y las unidades no pueden ser negativos, y los códigos y nombres indicados en el esquema son únicos. Las tablas se crean con `utf8mb4`.

### Tablas y datos iniciales

| Tabla | Contenido y restricciones principales |
|---|---|
| `categorias` | Nombre único obligatorio y descripción opcional. |
| `productos` | Código único, nombre, descripción, precio, stock, categoría obligatoria y fecha de creación. Precio/stock con restricciones `CHECK`. |
| `proveedores` | Nombre único obligatorio y contacto, correo, teléfono y dirección opcionales. |
| `producto_proveedor` | Tabla de unión con PK `(producto_id, proveedor_id)` y FK hacia producto y proveedor. |
| `usuarios` | Nombre, apellidos, nombre de usuario y correo únicos, hash BCrypt, rol `ADMIN`/`USUARIO` y fecha de registro. No guarda contraseñas en texto plano. |

`usuarios` no tiene relación directa con el inventario. `src/main/resources/db/init.sql` define las cinco tablas e inserta los datos de ejemplo (6 categorías, 3 proveedores, 11 productos y sus asociaciones). Docker ejecuta el script inicial solo al crear un volumen MySQL vacío. Para bases existentes, `DatabaseMigration` ejecuta `src/main/resources/db/migrations/V2__usuarios.sql` (`CREATE TABLE IF NOT EXISTS`) al iniciar la app; no elimina tablas ni modifica/elimina filas existentes y no requiere borrar el volumen.

## API REST

La API devuelve JSON y está disponible en el mismo host/puerto que la aplicación. Las colecciones devuelven listas; los recursos individuales devuelven un objeto. En los errores se devuelve `{"error":"mensaje"}`.

| Método | Ruta | Descripción | Éxito |
|---|---|---|---|
| GET | `/api/productos` | Lista productos; admite filtros opcionales descritos abajo. | 200 |
| GET | `/api/productos/{id}` | Obtiene un producto. | 200 |
| POST | `/api/productos` | Crea producto y relaciones con proveedores. | 201 |
| PUT | `/api/productos/{id}` | Actualiza el producto y sustituye su lista de proveedores. | 200 |
| DELETE | `/api/productos/{id}` | Elimina producto y sus asociaciones. | 200 |
| GET / POST | `/api/categorias` | Lista o crea categorías. | 200 / 201 |
| GET / PUT / DELETE | `/api/categorias/{id}` | Consulta, actualiza o elimina una categoría. | 200 |
| GET / POST | `/api/proveedores` | Lista o crea proveedores. | 200 / 201 |
| GET / PUT / DELETE | `/api/proveedores/{id}` | Consulta, actualiza o elimina un proveedor. | 200 |
| GET | `/api/auth/csrf` | Crea/recupera sesión anónima y entrega el token CSRF necesario para registro e inicio. | 200 |
| POST | `/api/auth/register` | Registra nombre, apellidos, username, email, password y confirmación; asigna siempre `USUARIO`. | 201 |
| POST | `/api/auth/login` | Inicia sesión, renueva el ID de sesión y devuelve el usuario y el token CSRF. | 200 |
| GET | `/api/auth/session` | Devuelve el usuario de la sesión activa y el token CSRF. | 200 |
| POST | `/api/auth/logout` | Invalida la sesión actual. | 204 |

Los parámetros opcionales de `GET /api/productos` son `q` (busca en código, nombre y descripción), `categoriaId`, `precioMin`, `precioMax` y `stockMin`. Ejemplo: `/api/productos?q=monitor&categoriaId=3&precioMin=100&precioMax=400&stockMin=5`. Los filtros se combinan y las entradas no válidas devuelven 400.

El registro e inicio requieren enviar primero `GET /api/auth/csrf`, conservar la cookie de sesión y añadir `X-CSRF-Token` a cada operación `POST`, `PUT` o `DELETE`. Las sesiones duran 30 minutos de inactividad; tras cinco credenciales erróneas por IP/correo se bloquean nuevos intentos durante 15 minutos. El backend devuelve 401 para sesión ausente/credenciales incorrectas, 403 para permisos o CSRF, 409 para correo/username duplicados, 429 para límite de intentos y 400 para validaciones. El registro no acepta un campo de rol. `ADMIN` puede administrar todo; `USUARIO` solo puede consultar productos y categorías. Las consultas o escrituras de proveedores requieren ADMIN.

#### Ejemplos de cuerpos JSON

```json
{
  "codigo": "PC-003",
  "nombre": "Equipo de ejemplo",
  "descripcion": "Descripción opcional",
  "precio": 799.90,
  "stock": 8,
  "categoriaId": 1,
  "proveedorIds": [1, 2]
}
```

El producto requiere código, nombre, precio no negativo de hasta dos decimales, stock entero no negativo y una categoría existente. `proveedorIds` puede ser una lista vacía u omitirse; si se incluye, sus IDs deben existir y no repetirse. Para un `PUT`, se envía el DTO completo.

```json
{"nombre":"Accesorios","descripcion":"Periféricos y complementos"}
```

```json
{
  "nombre":"Distribuidor de ejemplo",
  "contacto":"Persona de contacto",
  "email":"contacto@example.invalid",
  "telefono":"+34 900 000 000",
  "direccion":"Madrid"
}
```

Los nombres de categoría y proveedor son obligatorios; el correo del proveedor es opcional, pero debe tener formato válido si se proporciona. IDs inexistentes devuelven 404, solicitudes/validaciones no válidas 400, conflictos de unicidad o integridad referencial 409 y errores internos 500. Un producto que todavía use una categoría impide eliminarla; el conflicto se comunica con 409. Las eliminaciones devuelven un objeto con un mensaje de confirmación.

## Docker: contenedores y redes

```mermaid
flowchart LR
    Navegador[Equipo local] -->|8080| App[TechStore: Tomcat 10.1 / Java 21]
    Navegador -->|8081| Pma[phpMyAdmin 5.2]
    subgraph frontend[Red Docker frontend]
        App
        Pma
    end
    subgraph backend[Red Docker backend interna]
        App -->|3306 interno| MySQL[(MySQL 8.4)]
        Pma -->|3306 interno| MySQL
    end
    MySQL --> Volumen[(mysql-data persistente)]
    Init[src/main/resources/db/init.sql] -. solo volumen vacío .-> MySQL
    App -. lee ADMIN_* y SESSION_COOKIE_SECURE .-> Env[.env local no versionado]
    App -. migración no destructiva al arrancar .-> Usuarios[(Tabla usuarios)]
```

El `Dockerfile` tiene dos etapas: Maven/JDK 21 compila y verifica el WAR, y Tomcat/JDK 21 lo ejecuta. Compose espera el healthcheck de MySQL antes de iniciar la aplicación y phpMyAdmin. La red `backend` está marcada como interna; únicamente la aplicación y phpMyAdmin publican puertos al host. El contenedor MySQL no publica `3306` al host.

## Configuración e inicio con Docker Compose

Desde la carpeta del proyecto, en PowerShell:

1. Copia el ejemplo y edita el archivo local `.env`:

   ```powershell
   Copy-Item .env.example .env
   notepad .env
   ```

   Variables disponibles: `APP_PORT`, `PHPMYADMIN_PORT`, `MYSQL_DATABASE`, `MYSQL_USER`, `MYSQL_PASSWORD`, `MYSQL_ROOT_PASSWORD`, `ADMIN_NOMBRE`, `ADMIN_APELLIDOS`, `ADMIN_USERNAME`, `ADMIN_EMAIL`, `ADMIN_PASSWORD` y `SESSION_COOKIE_SECURE`. Los dos valores de contraseñas MySQL del ejemplo son marcadores, no claves reales. Sustitúyelos por claves locales únicas; no compartas ni añadas `.env` a Git. El `.gitignore` excluye `.env` y conserva `.env.example`.

   Para crear un administrador inicial, configura en `.env` todas las variables `ADMIN_*` con valores propios y una contraseña de al menos 12 caracteres (máximo 72 bytes UTF-8), antes de iniciar la aplicación. La cuenta se crea como `ADMIN` solo si el correo y username no existen; un reinicio no promueve ni reemplaza usuarios existentes. Si dejas las cinco variables vacías, el registro público seguirá funcionando, pero no se creará ningún administrador automáticamente. No pongas valores reales en `.env.example`.

   `SESSION_COOKIE_SECURE=false` es adecuado únicamente para HTTP local. Si el sitio se sirve bajo HTTPS, configúralo en `true`; Tomcat añade también `HttpOnly` y `SameSite=Lax` a la cookie.

   Ejemplo **ficticio** de formato, solo para un entorno local desechable y nunca para producción:

   ```dotenv
   MYSQL_USER=techstore_demo
   MYSQL_PASSWORD=ejemplo_local_no_usar_2026
   MYSQL_ROOT_PASSWORD=otro_ejemplo_local_no_usar_2026
   ```

2. Valida la configuración y construye/inicia los servicios:

   ```powershell
   docker compose config
   docker compose up --build -d
   docker compose ps
   ```

3. Abre <http://localhost:8080/login.html> para iniciar sesión o crear una cuenta. El panel requiere autenticación. phpMyAdmin está en <http://localhost:8081/>. La API está en `http://localhost:8080/api/...`.
4. Consulta logs con `docker compose logs app db phpmyadmin`.
5. Para detener y volver a iniciar sin borrar datos:

   ```powershell
   docker compose down
   docker compose up -d
   ```

   **No ejecutes `docker compose down -v`** si quieres conservar la base de datos: `-v` elimina el volumen `mysql-data` y sus datos.

Compose entrega las variables de base de datos y administrador al backend; para ejecutar el WAR fuera de Docker hay que establecer `DB_URL`, `DB_USER`, `DB_PASSWORD` y, si se requiere, las variables `ADMIN_*` y `SESSION_COOKIE_SECURE` en Tomcat. Las contraseñas de `.env.example` son solo marcadores y no deben reutilizarse. El proyecto implementa sesiones y autorización, pero la terminación TLS y la protección de secretos del servidor siguen siendo responsabilidad del despliegue.

## Compilación y despliegue sin Docker

Con JDK 21 (o posterior compatible con `release 21`) y Maven 3.9+:

```powershell
mvn clean verify
```

El artefacto se genera en `target\techstore.war`. Para desplegarlo, configura `DB_URL`, `DB_USER` y `DB_PASSWORD` y, cuando corresponda, las variables `ADMIN_*`/`SESSION_COOKIE_SECURE` en Tomcat 10.1/JDK 21; después copia el WAR a `webapps` (como `ROOT.war` para servirlo en `/`). MySQL debe estar accesible desde el servidor. El esquema se crea con `init.sql` en una base vacía y la tabla de usuarios se añade mediante la migración de arranque. Para el entorno académico local se recomienda Compose, que prepara la base de datos, la red y el volumen.

## Manual de uso

1. Abre <http://localhost:8080/login.html>. Para una cuenta nueva, usa **Crear una cuenta**, completa nombre, apellidos, username, correo y contraseña de al menos 12 caracteres, y vuelve al inicio de sesión. El servidor comprueba correo/username duplicados y asigna el rol `USUARIO`.
2. Para crear el primer `ADMIN`, configura las cinco variables `ADMIN_*` localmente antes del primer arranque; si la app ya estaba iniciada, aplica la nueva configuración con `docker compose up -d --force-recreate app`. Inicia sesión con ese correo y contraseña privados. No se proporciona una cuenta/contraseña ADMIN predeterminada.
3. Tras autenticarte, el menú de perfil muestra nombre y rol y permite **Cerrar sesión**. Un `USUARIO` puede explorar/buscar productos y consultar precios, categorías y existencias; no puede gestionar registros.
4. `ADMIN` tiene el panel completo: **Productos** permite búsqueda, filtro, CRUD y asociación de proveedores; **Categorías** y **Proveedores** ofrecen CRUD; **Inventario** permite modificar stock. El inicio muestra totales disponibles y alertas de cinco unidades o menos.
5. Las operaciones de gestión piden confirmación cuando se elimina; los mensajes de carga/error/éxito se muestran en pantalla. El cierre de sesión invalida la cookie de sesión en el servidor.

## Pruebas automatizadas

Ejecuta la suite completa con Docker operativo:

```powershell
mvn clean verify
```

JUnit 5/Mockito cubre servicios, controladores, registro/login, roles, rotación y cierre de sesión, BCrypt, CSRF, el límite de intentos y el bootstrap de ADMIN. Las pruebas DAO arrancan MySQL 8.4 aislado mediante Testcontainers, inicializan el esquema con `init.sql` y verifican la migración idempotente y la unicidad; no escriben en el volumen persistente `mysql-data`. El build Docker usa el perfil `docker-build`, que omite únicamente las pruebas de integración que requieren el daemon del host; sí ejecuta las pruebas unitarias.

Comprobaciones auxiliares usadas para este proyecto:

```powershell
node --check src\main\webapp\js\app.js
node --check src\main\webapp\js\auth.js
docker compose config --quiet
```

## Solución de problemas frecuentes

| Síntoma | Causa probable y solución |
|---|---|
| Compose indica que falta `MYSQL_PASSWORD` o `MYSQL_ROOT_PASSWORD` | Crea `.env` desde `.env.example` y sustituye los marcadores. Ejecuta los comandos desde la carpeta que contiene `docker-compose.yml`. |
| Docker no puede descargar/build o Testcontainers no inicia | Inicia Docker Desktop/Engine y espera a que el daemon esté disponible. La suite completa de integración necesita Docker. |
| Error de puerto ocupado | Cambia `APP_PORT` o `PHPMYADMIN_PORT` en `.env`; MySQL no necesita exponer un puerto al host. |
| `db` no llega a `healthy` o la API no conecta | Revisa `docker compose ps` y `docker compose logs db app`; verifica variables `.env` y que app/phpMyAdmin esperen a MySQL. |
| Se cambió `init.sql`, pero la base existente no refleja cambios | El script solo se ejecuta al crear un volumen vacío. Las tablas nuevas deben añadirse mediante una migración no destructiva; esta aplicación ejecuta `V2__usuarios.sql` durante el arranque. No borres el volumen para forzar la inicialización. |
| MySQL rechaza una operación o responde HTTP 409 | Comprueba nombres/códigos duplicados y las restricciones de claves foráneas; una categoría asignada no se puede borrar. |
| Maven falla al compilar | Verifica `java -version`, `mvn -version` y que se use JDK 21 o una versión que admita `--release 21`. |
| La API devuelve 400 | Revisa el JSON, los campos obligatorios, tipos numéricos, IDs relacionados y parámetros de búsqueda. |
| La API devuelve 401 al abrir el panel | Inicia sesión en `/login.html`; las sesiones expiran tras 30 minutos de inactividad. |
| Una escritura devuelve 403 | Comprueba que la cuenta tenga rol `ADMIN` y que la petición envíe la cookie de sesión y el `X-CSRF-Token` obtenido mediante `/api/auth/csrf` o `/api/auth/session`. |
| No existe cuenta ADMIN inicial | Define las cinco variables `ADMIN_*` privadas antes del primer arranque, o recrea el contenedor `app` con ellas; no hay contraseña predeterminada y el bootstrap no promueve cuentas ya existentes. |

## Estado de verificación y límites

En la validación de autenticación se ejecutó `mvn clean verify`: **69 pruebas aprobadas, 0 fallos, 0 errores y 0 omitidas** (54 unitarias y 15 de integración Testcontainers). También pasaron la sintaxis de `app.js`/`auth.js`, `docker compose config --quiet` y las comprobaciones HTTP de login, registro, API, sesión y CSRF. Docker queda activo y se verificaron 11 productos, 6 categorías y 3 proveedores sin reiniciar su volumen. No se afirma una revisión visual manual; el estado del commit/publicación está registrado en `AI_WORKFLOW.md`.