# TechStore

Aplicación de gestión de inventario con backend Java 21, API REST, frontend HTML/CSS/JavaScript y MySQL.

## Despliegue inicial con Docker Compose

Requisitos: Docker Desktop (o Docker Engine) con Docker Compose v2.

1. Copia `.env.example` como `.env` y cambia las contraseñas antes de usar el entorno fuera de una máquina local:

   ```powershell
   Copy-Item .env.example .env
   ```

   Para una ejecución local de prueba sin modificar el archivo, las credenciales de la configuración incluida son el usuario `techstore` y la contraseña `REDACTED_LOCAL_SECRET`; phpMyAdmin se autentica con esas mismas credenciales. La contraseña root de MySQL es `REDACTED_LOCAL_SECRET`.
2. Valida la configuración y construye e inicia los servicios:

   ```powershell
   docker compose config
   docker compose up --build -d
   docker compose ps
   ```

3. Accede a la aplicación en <http://localhost:8080/> y a phpMyAdmin en <http://localhost:8081/>. La API está disponible en `/api/productos`, `/api/categorias` y `/api/proveedores`.
4. Consulta los registros con `docker compose logs app db phpmyadmin`.
5. Para detener los servicios conserva la base de datos con `docker compose down`; para volver a iniciarlos ejecuta `docker compose up -d`. No uses `docker compose down -v` salvo que quieras eliminar deliberadamente el volumen persistente.

La aplicación y phpMyAdmin esperan a que MySQL supere su comprobación de salud. MySQL no publica un puerto en el host; la aplicación y la base de datos se comunican por una red de backend aislada, y los datos se guardan en el volumen nombrado `mysql-data`. El archivo `src/main/resources/db/init.sql` se ejecuta al inicializar un volumen vacío. El archivo `.env` está excluido de Git; conserva las credenciales de cada instalación local.