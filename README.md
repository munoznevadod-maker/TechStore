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
- Interfaz responsive en HTML5, CSS3 y JavaScript puro; no utiliza frameworks de frontend.

## Tecnologías

| Área | Tecnología |
|---|---|
| Backend | Java 21 como versión objetivo, Jakarta Servlet 6, Jackson |
| Persistencia | JDBC, `PreparedStatement`, HikariCP 6.3, MySQL Connector/J 9.3 |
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
    │   │   ├── config/       # HikariCP, ciclo de vida y JSON
    │   │   ├── controller/   # Servlets REST
    │   │   ├── dao/          # Contratos y DAOs JDBC
    │   │   ├── dto/          # DTO de solicitud y respuesta
    │   │   ├── exception/    # Excepciones de validación y persistencia
    │   │   ├── model/        # Entidades del dominio
    │   │   └── service/      # Reglas de negocio y validación
    │   ├── resources/db/init.sql
    │   └── webapp/           # index.html, css/, js/ y assets SVG locales
    └── test
        └── java/com/techstore
            ├── controller/   # Pruebas de códigos HTTP y errores
            ├── dao/jdbc/     # Pruebas JDBC de integración
            └── service/      # Pruebas unitarias con Mockito
```

## Arquitectura por capas

```mermaid
flowchart LR
    Usuario[Usuario / navegador] -->|HTML, CSS, JS y fetch| Vista[src/main/webapp]
    Vista -->|HTTP y JSON| Controladores[Servlets REST]
    Controladores --> DTO[DTO de solicitud y respuesta]
    Controladores --> Servicios[Servicios: reglas y validación]
    Servicios --> DAOs[Interfaces DAO]
    DAOs --> JDBC[DAOs JDBC con PreparedStatement]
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
```

`categorias` tiene una relación 1:N con `productos`: cada producto pertenece a una categoría (`ON DELETE RESTRICT`). `productos` y `proveedores` tienen una relación N:M implementada por `producto_proveedor`, cuya clave primaria compuesta evita duplicar asociaciones; las dos claves foráneas eliminan las asociaciones al borrar el producto o el proveedor (`ON DELETE CASCADE`). Los precios y las unidades no pueden ser negativos, y los códigos y nombres indicados en el esquema son únicos. Las tablas se crean con `utf8mb4`.

### Tablas y datos iniciales

| Tabla | Contenido y restricciones principales |
|---|---|
| `categorias` | Nombre único obligatorio y descripción opcional. |
| `productos` | Código único, nombre, descripción, precio, stock, categoría obligatoria y fecha de creación. Precio/stock con restricciones `CHECK`. |
| `proveedores` | Nombre único obligatorio y contacto, correo, teléfono y dirección opcionales. |
| `producto_proveedor` | Tabla de unión con PK `(producto_id, proveedor_id)` y FK hacia producto y proveedor. |

`src/main/resources/db/init.sql` define las cuatro tablas e inserta datos de ejemplo (6 categorías, 3 proveedores, 11 productos y sus asociaciones). Docker ejecuta este script solo al inicializar un volumen MySQL vacío; modificarlo no sobrescribe los datos de un volumen existente.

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

Los parámetros opcionales de `GET /api/productos` son `q` (busca en código, nombre y descripción), `categoriaId`, `precioMin`, `precioMax` y `stockMin`. Ejemplo: `/api/productos?q=monitor&categoriaId=3&precioMin=100&precioMax=400&stockMin=5`. Los filtros se combinan y las entradas no válidas devuelven 400.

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
```

El `Dockerfile` tiene dos etapas: Maven/JDK 21 compila y verifica el WAR, y Tomcat/JDK 21 lo ejecuta. Compose espera el healthcheck de MySQL antes de iniciar la aplicación y phpMyAdmin. La red `backend` está marcada como interna; únicamente la aplicación y phpMyAdmin publican puertos al host. El contenedor MySQL no publica `3306` al host.

## Configuración e inicio con Docker Compose

Desde la carpeta del proyecto, en PowerShell:

1. Copia el ejemplo y edita el archivo local `.env`:

   ```powershell
   Copy-Item .env.example .env
   notepad .env
   ```

   Variables disponibles: `APP_PORT`, `PHPMYADMIN_PORT`, `MYSQL_DATABASE`, `MYSQL_USER`, `MYSQL_PASSWORD` y `MYSQL_ROOT_PASSWORD`. Los dos últimos valores de `.env.example` son marcadores, no claves reales. Sustitúyelos por contraseñas locales únicas antes de arrancar; no compartas ni añadas `.env` a Git. El `.gitignore` excluye `.env` y conserva `.env.example`.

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

3. Abre <http://localhost:8080/> para TechStore y <http://localhost:8081/> para phpMyAdmin. La API está en `http://localhost:8080/api/...`.
4. Consulta logs con `docker compose logs app db phpmyadmin`.
5. Para detener y volver a iniciar sin borrar datos:

   ```powershell
   docker compose down
   docker compose up -d
   ```

   **No ejecutes `docker compose down -v`** si quieres conservar la base de datos: `-v` elimina el volumen `mysql-data` y sus datos.

Compose entrega las variables `DB_URL`, `DB_USER` y `DB_PASSWORD` al backend; para ejecutar el WAR fuera de Docker hay que establecerlas en el entorno de Tomcat. El usuario y las claves de ejemplo no deben reutilizarse en despliegues públicos. La aplicación no incorpora autenticación de usuarios ni TLS; no la expongas directamente a Internet sin añadir esos controles.

## Compilación y despliegue sin Docker

Con JDK 21 (o posterior compatible con `release 21`) y Maven 3.9+:

```powershell
mvn clean verify
```

El artefacto se genera en `target\techstore.war`. Para desplegarlo, configura las variables `DB_URL`, `DB_USER` y `DB_PASSWORD` en Tomcat 10.1/JDK 21 y copia el WAR a `webapps` (como `ROOT.war` para servirlo en `/`). MySQL debe estar accesible desde el servidor y tener creado el esquema mediante `src/main/resources/db/init.sql`. Para el entorno académico local se recomienda Compose, ya que prepara la base de datos, la red y el volumen.

## Manual de uso

1. Abre la aplicación y espera a que el indicador confirme la conexión con la API; el inicio muestra totales y productos con cinco unidades o menos.
2. En **Productos**, busca por nombre/código/descripción, filtra por categoría y usa **Añadir producto** o las acciones **Editar**/**Eliminar**. El formulario permite asociar proveedores; los cambios se guardan en la API.
3. En **Categorías** y **Proveedores**, usa **Añadir**, **Editar** y **Eliminar**. Los campos obligatorios y el correo se validan; una eliminación que infrinja una relación se informa como error.
4. En **Inventario**, busca productos y actualiza las unidades. Las etiquetas indican disponible, stock bajo o agotado; el umbral de stock bajo es cinco unidades.
5. Confirma la eliminación en el diálogo del navegador. Los mensajes de carga y de resultado aparecen en pantalla; si no hay conexión, comprueba los contenedores y sus logs.

## Pruebas automatizadas

Ejecuta la suite completa con Docker operativo:

```powershell
mvn clean verify
```

JUnit 5/Mockito cubre servicios y controladores; las nueve pruebas de DAO de integración arrancan un MySQL 8.4 aislado mediante Testcontainers e inicializan el esquema de prueba con `init.sql`. No escriben en el volumen persistente `mysql-data`. El build Docker usa el perfil `docker-build`, que omite únicamente esa suite de integración porque durante `docker build` no se conecta al daemon del host; sí ejecuta las pruebas unitarias.

Comprobaciones auxiliares usadas para este proyecto:

```powershell
node --check src\main\webapp\js\app.js
docker compose config --quiet
```

## Solución de problemas frecuentes

| Síntoma | Causa probable y solución |
|---|---|
| Compose indica que falta `MYSQL_PASSWORD` o `MYSQL_ROOT_PASSWORD` | Crea `.env` desde `.env.example` y sustituye los marcadores. Ejecuta los comandos desde la carpeta que contiene `docker-compose.yml`. |
| Docker no puede descargar/build o Testcontainers no inicia | Inicia Docker Desktop/Engine y espera a que el daemon esté disponible. La suite completa de integración necesita Docker. |
| Error de puerto ocupado | Cambia `APP_PORT` o `PHPMYADMIN_PORT` en `.env`; MySQL no necesita exponer un puerto al host. |
| `db` no llega a `healthy` o la API no conecta | Revisa `docker compose ps` y `docker compose logs db app`; verifica variables `.env` y que app/phpMyAdmin esperen a MySQL. |
| Se cambió `init.sql`, pero la base existente no refleja cambios | El script solo se ejecuta al crear un volumen vacío. Para conservar datos, aplica una migración SQL deliberada; no borres el volumen para forzar la inicialización. |
| MySQL rechaza una operación o responde HTTP 409 | Comprueba nombres/códigos duplicados y las restricciones de claves foráneas; una categoría asignada no se puede borrar. |
| Maven falla al compilar | Verifica `java -version`, `mvn -version` y que se use JDK 21 o una versión que admita `--release 21`. |
| La API devuelve 400 | Revisa el JSON, los campos obligatorios, tipos numéricos, IDs relacionados y parámetros de búsqueda. |

## Estado de verificación y límites

En la auditoría final se ejecutó `mvn clean verify`: **46 pruebas aprobadas, 0 fallos, 0 errores y 0 omitidas**; también pasaron `node --check`, `docker compose config --quiet` y las consultas HTTP a la aplicación/API/phpMyAdmin. Se verificaron 11 productos, 6 categorías y 3 proveedores. No se afirma una revisión visual manual del navegador. Para el estado de seguridad e historial de credenciales, consulta la sección de auditoría de `AI_WORKFLOW.md`; no publiques el repositorio hasta resolver esa limitación.