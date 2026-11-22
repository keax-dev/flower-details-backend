# Flower Details Backend

Backend para el catalogo, carrito y gestion de pedidos de Flower Details.

## Stack

- Java 21 y Spring Boot 4
- PostgreSQL y Flyway
- Redis para rate limiting distribuido
- JWT en cookie `HttpOnly` con CSRF
- DDD por feature, JPA/Hibernate y soft delete
- OpenAPI/Swagger UI y Actuator

## Perfiles

| Perfil | Uso | Configuracion |
| --- | --- | --- |
| `dev` | Desarrollo local | PostgreSQL local y bootstrap de admin local. Debe activarse explicitamente. |
| `testing` | QA o staging | Variables de entorno obligatorias, Redis requerido y seguridad equivalente a produccion. |
| `prod` | Produccion | Variables de entorno obligatorias, Redis requerido, Swagger deshabilitado y logs JSON. |
| `test` | Suite automatizada | Solo JUnit: H2 y Testcontainers. No es un ambiente desplegable. |

## Desarrollo local

Requisitos: JDK 21, Maven 3.9+ y PostgreSQL local en `localhost:5432` con base `flower_details` y credenciales `postgres/postgres`.

Usa un JDK 21 con los parches de seguridad vigentes. La imagen de ejecucion fija Temurin 21.0.13.1+2 por digest, que corrige CVE-2026-114938; un JDK local anterior debe actualizarse. La mitigacion temporal publicada por Adoptium es iniciar Java con `-XX:-UseBASE64Intrinsics`.

```powershell
$env:SPRING_PROFILES_ACTIVE='dev'
mvn spring-boot:run
```

La aplicacion queda en `http://localhost:8080`.

## Documentacion API

En desarrollo y `testing`:

- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`
- Health: `http://localhost:8080/actuator/health`

Swagger UI se deshabilita automaticamente con el perfil `prod`. Para probar endpoints protegidos desde Swagger se puede usar el esquema `bearerAuth` con un JWT enviado por encabezado `Authorization: Bearer <token>`.

## Ejecucion con Docker Compose

Para desplegar **QA en un VPS**, usa [la guia de testing](deployment/testing/README.md) y `compose.testing.yaml`. Incluye frontend, HTTPS, PostgreSQL, Redis, recursos, logs y metricas. Dominio/URLs quedan pendientes de definir. El Compose descrito a continuacion corresponde a produccion.

Docker Compose levanta la API con perfil `prod`, PostgreSQL 16 y Redis 7 con autenticacion. Configura un archivo local `.env` con las mismas claves de [`.env.example`](.env.example); `.env` no se versiona.

```powershell
docker compose up --build
```

La API se publica solo en `127.0.0.1:8080` por defecto y debe quedar detras de un proxy HTTPS para usar las cookies de produccion. PostgreSQL y Redis solo son accesibles dentro de la red de Compose. Sus datos usan volumenes nombrados; las imagenes de producto se conservan en `uploads/products`.

Para detener los servicios:

```powershell
docker compose down
```

Para eliminar tambien los datos persistentes:

```powershell
docker compose down -v
```

## Variables de `testing` y `prod`

Estas variables no tienen valores por defecto en los perfiles seguros:

| Variable | Descripcion |
| --- | --- |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Conexion PostgreSQL. |
| `JWT_SECRET` | Secreto de al menos 32 bytes. |
| `CORS_ALLOWED_ORIGINS` | Origenes HTTPS exactos del frontend, separados por coma. |
| `TRUSTED_PROXY_ADDRESSES` | IPs o rangos CIDR de los proxies que agregan `X-Forwarded-For`; vacio si la API no esta detras de un proxy. |
| `PRODUCT_IMAGES_ROOT_PATH` | Directorio persistente para imagenes. |
| `REDIS_HOST`, `REDIS_PORT`, `REDIS_PASSWORD` | Conexion Redis para rate limiting. |

Opcionales: `SERVER_PORT`, `JWT_ISSUER`, `JWT_AUDIENCE`, `AUTH_COOKIE_SAME_SITE`, `REDIS_SSL_ENABLED`, limites Hikari y limites de carga de imagenes.

El arranque fuera de `dev` y `test` falla si Redis no responde, si CORS no usa HTTPS, si se activa el bootstrap de administrador o si la cookie no es `Secure`.

No combines `prod` o `testing` con `dev` o `test`. Los entornos seguros rechazan debug, trace, logs DEBUG/TRACE y secretos JWT de ejemplo. Genera `JWT_SECRET` con un generador criptografico; la comprobacion de longitud no garantiza entropia.

El administrador local ya no se crea automaticamente. Para crearlo en `dev`, configura `BOOTSTRAP_ADMIN_ENABLED=true` y `BOOTSTRAP_ADMIN_PASSWORD` con una contrasena fuerte propia; desactiva el bootstrap despues.

Cerrar sesion revoca el JWT hasta su caducidad. En `prod` y `testing` las revocaciones se comparten mediante Redis y guardan solo SHA-256 del token. Conserva Redis y sus datos durante el despliegue; borrar sus datos elimina las revocaciones. Los fallos de Redis bloquean la autenticacion. Cada solicitud autenticada consulta Redis ademas de la base de datos. Los endpoints Actuator distintos de health requieren ADMIN.

Las contrasenas nuevas de clientes y operadores requieren al menos 10 caracteres, una mayuscula, una minuscula y un numero. BCrypt se configura con costo 12.

## Pruebas

```powershell
mvn test
```

La suite incluye pruebas HTTP con MockMvc, PostgreSQL y Redis mediante Testcontainers, CSRF, autorizacion por rol, carga de imagenes, carrito, pedidos, auditoria y concurrencia.

## Endpoints principales

| Recurso | Endpoints |
| --- | --- |
| Auth | `POST /api/auth/register`, `POST /api/auth/login`, `POST /api/auth/logout`, `GET /api/auth/csrf` |
| Catalogo | `GET /api/categories`, `GET /api/products`, `GET /api/products/{id}` |
| Carrito | `GET /api/cart`, `POST /api/cart/items`, `PUT /api/cart/items/{id}`, `DELETE /api/cart/items/{id}` |
| Pedidos | `POST /api/orders`, `GET /api/orders/my`, `GET /api/orders/{id}`, `GET /api/orders/{id}/audit` |
| Gestion de pedidos | `GET /api/orders`, `PATCH /api/orders/{id}/assign`, `PATCH /api/orders/{id}/status`, `PATCH /api/orders/{id}/cancel` |

Los permisos y esquemas completos se generan en OpenAPI.
