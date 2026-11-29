# Test en AWS Lightsail con Nginx

URL: **https://18.119.160.98**. Frontend y `/api` comparten origen. Se usa el perfil
`testing` de Spring; no se utiliza H2 ni la base de produccion.

Resultados y alcance: [verificacion del despliegue](VERIFICATION_2026-11-22.txt).

```text
Internet :80/:443 -> Nginx TLS -> Nginx frontend :8081 -> API :8080
                                                      -> PostgreSQL :5432
                                                      -> Redis :6379
```

Solo el gateway publica puertos Docker. PostgreSQL, Redis y API quedan en la red
privada `172.30.85.0/24`. El firewall de Ubuntu permite SSH 22 desde cualquier IP,
HTTP 80 y HTTPS 443. Lightsail tiene un firewall independiente: deben permitirse
esos puertos tambien en AWS. SSH exige la clave PEM; no permite contrasenas ni root.
La clave PEM permanece en el equipo del operador y no se copio al servidor.

## Archivos y operacion

- `/opt/flower-details/flower-details-backend`: backend y Compose.
- `/opt/flower-details/flower-details-frontend`: frontend.
- Backend `.env.testing`: secretos aleatorios exclusivos de QA, permisos 600,
  excluidos de Git. No compartir `docker inspect` ni Compose expandido.
- `/opt/flower-details/shared/letsencrypt`: certificados y cuenta ACME, acceso root.
- `/opt/flower-details/shared/acme`: desafios HTTP-01 para renovacion.
- `/opt/flower-details/backups`: backups locales con permisos root, conservados siete dias.
- `/opt/flower-details/security-reports`: informes de Trivy.

Conexion desde PowerShell:

```powershell
ssh -i C:/Users/jimen/Documents/Proyectos/flowers-aws/LightsailDefaultKey.pem ubuntu@18.119.160.98
```

Comandos en el servidor:

```bash
sudo flower-testing ps
sudo flower-testing logs --since 10m --tail 100 app frontend
sudo docker stats --no-stream
sudo flower-testing config --quiet
sudo /usr/local/sbin/flower-testing-health
sudo systemctl list-timers 'flower-testing-*'
sudo journalctl -u flower-testing-health.service --since today
sudo journalctl -u flower-testing-renew-tls.service --since today
sudo journalctl -u flower-testing-backup.service --since today
```

`flower-testing` siempre selecciona `.env.testing`, `compose.testing.yaml` y el
overlay `deployment/testing/lightsail/compose.yaml`. El Compose generico con Caddy
sigue disponible para otros VPS; **este despliegue usa Nginx, no Caddy**.

## HTTPS y autenticacion

Let's Encrypt emite el certificado para la IP con el perfil `shortlived` (unos seis
dias). Certbot usa HTTP-01 a traves de Nginx, sin parar el sitio ni exponer el socket
Docker a un servicio permanente. El timer comprueba renovaciones cada seis horas y
recarga Nginx tras validar su configuracion. El puerto 80 debe seguir disponible
para los desafios; las demas rutas HTTP redirigen a HTTPS.

Nginx acepta TLS 1.2/1.3, HTTP/2 y aplica HSTS. Reemplaza las cabeceras forwarded del
cliente antes de enviar peticiones a la red privada. El frontend aplica CSP,
nosniff, DENY y otras cabeceras, y bloquea archivos ocultos, fuentes y configuraciones.

El JWT se guarda en la cookie `flower_details_testing_access_token`, Secure,
HttpOnly, SameSite=Lax y Path=/. `XSRF-TOKEN` es legible por el frontend y se envia
en `X-XSRF-TOKEN`. No se guarda el JWT en localStorage. CORS solo acepta el origen
HTTPS de esta IP. Redis mantiene rate limits y revocaciones de tokens.

Una parada/inicio de Lightsail puede cambiar una IP no estatica. **Verificar en AWS
que 18.119.160.98 tenga una IP estatica asociada**; SSH no permite confirmar esta
asociacion. Si cambia la IP, actualizar Nginx, TEST_DOMAIN, CORS y emitir un nuevo
certificado. Un reinicio del sistema operativo conserva normalmente la IP actual.

## Recursos y logs

Instancia detectada: 2 vCPU, unos 909 MiB de RAM y 38 GiB de disco. Se agregaron
2 GiB de swap, swappiness 10 y limites reducidos para QA:

| Servicio | Limite de memoria | Ajuste |
| --- | --- | --- |
| API | 512 MiB, hasta 1 GiB con swap | Heap 45%, 24 hilos, 128 conexiones, Hikari 1-5 |
| PostgreSQL | 192 MiB | shared_buffers 32 MiB, 30 conexiones |
| Redis | 64 MiB | maxmemory 24 MiB, AOF, noeviction, contrasena |
| Frontend | 48 MiB | Un worker, cache de assets y gzip |
| Gateway Nginx | 48 MiB | Un worker, TLS, keepalive, sin reintentos de escrituras |

Es una configuracion ajustada para test funcional. El swap no sustituye RAM para
carga sostenida; para ampliar concurrencia conviene una instancia de 2-4 GiB o mas
y repetir las mediciones. Las compilaciones Angular/Maven se hicieron fuera del
VPS; alli solo se construyen capas pequenas de parches.

Logs API JSON a INFO, sin SQL/debug ni cuerpos/cookies/tokens. Nginx registra ruta
sin query string, estado, duracion y requestId. Docker rota 3 archivos de 10 MiB por
servicio; journald se limita a 150 MiB/14 dias. Las metricas de JVM, HTTP, Hikari y
Tomcat exigen ADMIN en `/actuator/metrics`. Health no muestra datos internos.

Docker arranca con el sistema y los cinco servicios usan `unless-stopped`.
Los healthchecks comprueban API+DB+Redis, frontend y gateway. El timer de salud
comprueba HTTPS, los cinco servicios, certificado con mas de 24 h y disco bajo 85%
cada cinco minutos. Los fallos quedan en systemd/journal; no hay un destino externo
de alertas configurado. Ubuntu tiene actualizaciones de seguridad desatendidas.

## Backups

Cada dia a las 03:15 UTC (22:15 Ecuador), con hasta cinco minutos de variacion:
PostgreSQL en formato custom, imagenes de producto, snapshot Redis, configuracion y
TLS. Permisos 600, directorio root 700 y retencion de siete dias. Las imagenes y
Redis son copias independientes del snapshot transaccional PostgreSQL.

```bash
sudo /usr/local/sbin/flower-testing-backup
sudo ls -lh /opt/flower-details/backups
sudo bash deployment/testing/lightsail/verify-backup.sh /opt/flower-details/backups/ARCHIVO.tgz
```

La verificacion restaura PostgreSQL en una base temporal aislada y la elimina al
terminar. **Los backups estan en el mismo VPS**: falta un destino externo para
protegerlos frente a perdida de la instancia. Contienen secretos; no descargarlos
ni enviarlos a repositorios o servicios sin cifrado y control de acceso.

## Administrador y datos de prueba

No existe administrador con contrasena predeterminada. Registrar una cuenta propia
en la web y promoverla mediante `deployment/testing/promote-first-admin.sql`, como
explica la guia general. Cerrar sesion e iniciar otra vez para renovar la sesion.
Las verificaciones crean cuentas ficticias; el administrador temporal de las
pruebas se revoca y desactiva, y el producto/categoria temporal se eliminan.

## Imagenes y actualizaciones

Nginx 1.30.7, PostgreSQL 16.16, Redis 7.4.12, Java Temurin 21.0.13.1 y Certbot 5.10.0.
Se fijan digests base para reconstrucciones. Las imagenes oficiales tambien
contenian paquetes pendientes de parche: se actualiza Alpine, se sustituye el gosu
de PostgreSQL por el paquete su-exec de Alpine y se actualizan los paquetes Python
vulnerables de Certbot. `pip check` verifica compatibilidad.
Certbot conserva solo las herramientas necesarias para renovar: se retiran pip y
uv, incluidos inventarios embebidos de dependencias antiguas. PostgreSQL y Certbot
se publican desde un filesystem final con parches, sin conservar binarios antiguos
en capas de distribucion. No se suprimen CVEs ni analizadores para obtener el resultado.

Construccion de las capas auxiliares, desde el backend:

```bash
sudo docker build -f deployment/testing/lightsail/nginx.Dockerfile -t flower-details-nginx:testing-20261122 .
sudo docker build -f deployment/testing/lightsail/postgres.Dockerfile -t flower-details-postgres:16.16-testing-20261122 .
sudo docker build -f deployment/testing/lightsail/certbot.Dockerfile -t flower-details-certbot:5.10.0-testing-20261122 .
sudo docker build -f deployment/testing/lightsail/frontend-runtime.Dockerfile -t flower-details-frontend:testing-20261122 ../flower-details-frontend
sudo bash deployment/testing/lightsail/scan-images.sh
sudo flower-testing up -d --no-build --wait --wait-timeout 300
```

El Dockerfile de frontend general tambien aplica parches Alpine. El Dockerfile
`frontend-runtime` reutiliza los assets ya compilados del commit 0b45aaf y evita
compilar Angular dentro de esta instancia pequena. Para una nueva version funcional,
compilar fuera del VPS, transferir/cargar la imagen y actualizar sus referencias.
No usar ese Dockerfile para desplegar cambios nuevos en los assets.

El escaner devuelve error si hay hallazgos altos/criticos. Repetirlo antes de cada
despliegue y al publicarse avisos; un resultado sin hallazgos conocidos tiene alcance
temporal y no garantiza ausencia absoluta de vulnerabilidades. No se automatizan
cambios de codigo, migraciones ni actualizaciones mayores de bases.

Antes de actualizar: backup, revisar migraciones, construir/escanear, actualizar
referencias y ejecutar `up --wait`. No ejecutar `down -v`: elimina los datos.

Referencias: [Nginx y parches](https://nginx.org/news.html),
[certificados de IP con Certbot](https://letsencrypt.org/2026/03/11/shorter-certs-certbot),
[instalacion oficial Docker](https://docs.docker.com/engine/install/ubuntu/).
