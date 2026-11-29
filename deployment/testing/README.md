# Ambiente de test en VPS

Para el VPS AWS actual, consultar [el despliegue Lightsail con Nginx e IP publica](lightsail/README.md). Esta guia conserva la configuracion generica para un VPS con dominio y Caddy. Ambos usan el perfil `testing` con PostgreSQL y Redis reales. El perfil `test` con H2 se reserva para pruebas automatizadas.

## Arquitectura y requisitos

```text
Internet -> Caddy HTTPS (80/443) -> frontend Nginx (8081 interno)
                                      -> API /api (8080 interno)
                                           -> PostgreSQL + Redis
```

La web y `/api` comparten origen; no se compilan URLs ni secretos en Angular. Solo Caddy publica puertos. La red, la base, las claves, los volumenes y la cookie `flower_details_testing_access_token` son propios de QA. El proyecto Compose se llama `flower-details-testing`; no uses el Compose de produccion como override.

Requisitos: Linux, Docker Engine con Compose v2.20 o superior, Git y OpenSSL. Punto de partida: 2 vCPU y 4 GB RAM para ejecucion; se recomienda construir las imagenes en CI o disponer de mas RAM/CPU durante la compilacion. Los limites de CPU suman mas de dos nucleos y son techos por servicio, no reservas garantizadas.

Clona ambos repositorios como carpetas hermanas y selecciona los commits que vas a validar:

```text
/opt/flower-details/
  flower-details-backend/
  flower-details-frontend/
```

## Configuracion inicial

Desde `flower-details-backend`, en Bash del VPS:

```bash
bash scripts/init-testing-env.sh
```

Genera `.env.testing` con claves aleatorias independientes, permisos 600 y dominio vacio. No imprime claves y se niega a sobrescribir un archivo existente. Tambien puedes pasar el hostname como primer argumento cuando este decidido. `.env.testing.example` documenta todas las variables y no contiene claves utilizables.

Pendiente antes de arrancar:

1. Rellenar `TEST_DOMAIN` con el subdominio de QA, sin protocolo, puerto ni ruta.
2. Apuntar su DNS A/AAAA al VPS; eliminar un AAAA si el VPS no tiene IPv6 accesible.
3. Permitir TCP 80/443 en el firewall y comprobar que no los use otro proxy. El puerto SSH depende de tu VPS. No abrir 8080, 8081, 5432 ni 6379.
4. Dejar `TEST_ORIGIN` vacio para usar `https://TEST_DOMAIN`. Si realmente usas otro puerto HTTPS, indicar el origen completo y ajustar `TEST_HTTPS_PORT`.
5. Cambiar `TEST_NETWORK_SUBNET` si `172.30.85.0/24` colisiona con una red existente.

No reutilices una base, claves JWT, claves Redis ni datos personales de produccion. La conexion Redis sin TLS queda limitada a la red Docker del mismo servidor. La API procesa cabeceras forwarded del proxy: debe continuar sin publicar puertos y detras del Caddy configurado, que sanea las cabeceras del cliente.

La API usa `DB_APP_USER`/`DB_APP_PASSWORD`, un rol sin superusuario, creacion de bases ni gestion de roles. Solo recibe permisos de esquema para ejecutar Flyway. `POSTGRES_USER`/`POSTGRES_PASSWORD` pertenecen a la administracion de PostgreSQL y no se entregan a la API. El script de inicializacion del rol se ejecuta al crear un volumen nuevo; cambiar variables no cambia contrasenas ni roles de un volumen ya inicializado.

## Compilacion y arranque

Los comandos siguientes se ejecutan desde el backend. Siempre especifica ambos archivos para no cargar el Compose `prod` ni su `.env` por accidente:

```bash
docker compose --env-file .env.testing -f compose.testing.yaml config --quiet
docker compose --env-file .env.testing -f compose.testing.yaml build
docker compose --env-file .env.testing -f compose.testing.yaml up -d --wait --wait-timeout 240
docker compose --env-file .env.testing -f compose.testing.yaml ps
```

`config --quiet` valida sin imprimir claves. Evita compartir la salida completa de `docker compose config` o `docker inspect`: pueden contener secretos. Las migraciones Flyway crean/actualizan el esquema y Hibernate lo valida; no se usa `create-drop` ni `baseline-on-migrate` en QA.

Caddy solicita y renueva certificados al tener DNS y puertos disponibles. El dominio pendiente impide validar un certificado publico ahora. El estado saludable de los contenedores no sustituye la prueba externa de HTTPS.

Comprueba despues de configurar el hostname:

```bash
curl -I https://TU_DOMINIO_TEST/auth/login
curl -fsS https://TU_DOMINIO_TEST/actuator/health
```

Web: `https://TU_DOMINIO_TEST`; API: `/api`; Swagger: `/swagger-ui.html`; OpenAPI: `/v3/api-docs`. Health no publica detalles. Metricas: `/actuator/metrics` y `/actuator/metrics/{nombre}`, exigen una sesion ADMIN. Los demas endpoints Actuator no se publican por el proxy.

Swagger tiene habilitado el soporte CSRF por cookie. Tras iniciar sesion, ejecuta `GET /api/auth/csrf` antes de probar una escritura desde Swagger; despues adjunta `X-XSRF-TOKEN` automaticamente. No se guarda el JWT en localStorage ni se habilita persistAuthorization.

Desde una maquina de pruebas con Node/Playwright y el repositorio frontend, ejecuta el flujo real de registro, perfil, cookies Secure/HttpOnly, CSRF y logout:

```bash
npm ci
npx playwright install chromium
TEST_BASE_URL=https://TU_DOMINIO_TEST npm run test:testing
```

En PowerShell, establece antes `$env:TEST_BASE_URL='https://TU_DOMINIO_TEST'`. Esta prueba usa el ambiente desplegado y crea una cuenta ficticia de QA; no inicia servidores ni usa H2. No ejecutes esta suite contra produccion. No deshabilites la validacion TLS del dominio publico. La opcion `LOCAL_TEST_TLS=true` se restringe a localhost para la validacion local con certificados internos de Caddy.

## Primer administrador de QA

El bootstrap de desarrollo permanece deshabilitado. Registra primero una cuenta propia de QA mediante la web; asi la contrasena se valida y se guarda con BCrypt. Luego un operador con acceso SSH al VPS puede promover esa cuenta:

```bash
docker compose --env-file .env.testing -f compose.testing.yaml exec -T postgres \
  sh -c 'exec psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" --set=admin_email="$1"' \
  sh 'CORREO_DE_LA_CUENTA_QA' < deployment/testing/promote-first-admin.sql
```

Debe devolver exactamente una fila. El SQL solo promueve una cuenta CUSTOMER activa, no eliminada, cuando no existe otro ADMIN activo. Cierra sesion y vuelve a entrar. Las cuentas adicionales se gestionan mediante los flujos de administracion. No se crea una contrasena predeterminada ni un endpoint especial de bootstrap.

## Rendimiento inicial

Son valores iniciales para medir en QA, no resultados de un benchmark del VPS:

| Servicio | Memoria maxima | CPU maxima | Ajuste |
| --- | --- | --- | --- |
| API | 768 MiB | 1.5 | Heap hasta 65% (~499 MiB); sale si agota memoria |
| PostgreSQL | 512 MiB | 1 | 50 conexiones, shared_buffers 128 MiB |
| Redis | 192 MiB | 0.5 | Datos hasta 96 MiB; AOF, noeviction |
| Frontend | 96 MiB | 0.5 | Nginx sin root, gzip y cache de assets con hash |
| Caddy | 128 MiB | 0.5 | TLS, renovacion y HSTS |

API: 80 hilos Tomcat, 512 conexiones, cola de 100, pool Hikari de 2 a 10 conexiones y espera de pool de 10 segundos. Ajustes principales en `.env.testing`; los limites de contenedor se cambian en Compose. Hay percentiles HTTP p50/p95/p99, histogramas y objetivos de 100/300/800/2000 ms en Actuator, mas metricas JVM, Hikari y Tomcat. Las rutas se agregan por plantilla para evitar usar IDs como etiquetas.

Redis usa `noeviction` porque contiene revocaciones JWT: no conviene expulsarlas para hacer espacio. Si llega al limite, las operaciones pueden fallar de forma segura; vigila memoria, errores y aumenta el limite cuando corresponda. No borres el volumen Redis para liberar espacio: perderias revocaciones.

La primera carga sirve para establecer una linea base. Ejecuta solo contra QA:

```bash
docker run --rm -i -e BASE_URL=https://TU_DOMINIO_TEST grafana/k6:latest run - < deployment/testing/load.js
```

Hace GET al catalogo y categorias, sube de 5 a 10 usuarios virtuales y dura un minuto. Umbrales iniciales: menos de 1% de errores y p95 menor a 800 ms; ajustarlos a los objetivos del negocio. La prueba no cubre escrituras ni todos los usuarios simultaneos del sistema. Observa al mismo tiempo:

```bash
docker stats --no-stream
docker compose --env-file .env.testing -f compose.testing.yaml logs --since 10m --tail 200 app frontend
```

El rate limit de login/registro permanece en 10 solicitudes por IP y endpoint cada 60 segundos. No subirlo para ocultar errores de carga; este script no golpea autenticacion.

## Logs y salud

- API: JSON Logstash a stdout, nivel INFO; debug, trace, SQL y parametros no se habilitan. El MDC incluye `requestId`.
- Nginx: JSON con metodo, ruta sin query string, estado, bytes y duracion/upstream. Genera y devuelve `X-Request-Id`, y lo propaga a la API. No registra cabeceras, cookies ni cuerpos.
- Caddy: logs operativos de TLS a stdout; no se activa un access log duplicado.
- Docker rota cada servicio a 3 archivos de 10 MiB. Los logs locales no sobreviven a recrear un contenedor: si necesitas retencion central, configura el colector del VPS.
- Readiness de API incluye estado de arranque, PostgreSQL y Redis. Frontend comprueba `/healthz`. Compose espera dependencias saludables antes de iniciarlos.
- Apagado de la API: hasta 30 segundos de gracia; Docker espera 40 segundos antes de forzar la parada.

Las rutas pueden incluir IDs y los errores operativos pueden incluir contexto: restringe el acceso a los logs y usa datos ficticios en QA.

## Persistencia, actualizaciones y parada

Los volumenes conservan PostgreSQL, Redis, imagenes de producto y certificados de Caddy. Nombres y red estan separados del proyecto de produccion. Guarda backups de PostgreSQL, las imagenes y Redis antes de una actualizacion con migraciones. Ejemplo de backup PostgreSQL en Bash/Linux:

```bash
mkdir -p backups
chmod 700 backups
docker compose --env-file .env.testing -f compose.testing.yaml exec -T postgres \
  sh -c 'exec pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc' > "backups/testing-$(date +%Y%m%d-%H%M%S).dump"
```

No versiones ni publiques backups. No hagas downgrade del codigo despues de una migracion incompatible sin un plan de restauracion. Para actualizar, selecciona los nuevos commits, construye y ejecuta `up -d --wait` otra vez; Nginx renueva la resolucion DNS interna del backend.

Para detener sin borrar datos:

```bash
docker compose --env-file .env.testing -f compose.testing.yaml down
```

No uses `down -v` salvo que quieras borrar deliberadamente todos los datos y certificados de QA. Los tags base de Docker reciben actualizaciones: revisa los cambios y usa `build --pull` al planificar parches. No se configura un despliegue automatico a produccion.

Referencias: [HTTPS de Caddy](https://caddyserver.com/docs/automatic-https), [variables Compose](https://docs.docker.com/compose/how-tos/environment-variables/variable-interpolation/).
