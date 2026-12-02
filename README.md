# ms-denuncias

Microservicio del sistema **SiniestroFácil** encargado del registro y seguimiento de denuncias de siniestros automotrices. Genera un folio único por denuncia, gestiona su estado, almacena las fotografías asociadas (relación 1:N) y publica el evento `DENUNCIA_REGISTRADA` en Amazon SQS para que la función serverless `asignarTaller` de **ms-talleres** asigne un taller de forma asíncrona. Cuando la asignación termina, la misma función informa el resultado a este servicio por folio (`ASIGNADA` o `RECHAZADA`).

**Versión:** 2.1.0

## Arquitectura

```
                 ┌──────────────────────────────── AWS ────────────────────────────────┐
Cliente ──x-api-key──► API Gateway ms-denuncias ──► Lambda ms-denuncias ──► RDS MySQL / H2
                              ▲                            │
                              │                            ▼ DENUNCIA_REGISTRADA
                              │            SQS siniestrofacil-asignaciones-<stage> ──(3 fallos)──► DLQ
                              │                            │
                              │                            ▼
                              │              Lambda asignarTaller (ms-talleres)
                              │                            │
                              │                            ▼
                              │              API ms-talleres ──► API ms-polizas (vigencia de la póliza)
                              │                            │
                              └─ PUT /folio/{folio}/estado ┘  ASIGNADA (póliza vigente) / RECHAZADA (sin póliza)
                 └─────────────────────────────────────────────────────────────────────┘
```

ms-denuncias no llama a ningún otro servicio: registra, publica en la cola y expone el cambio de estado. Si ms-talleres o ms-polizas no están disponibles, la denuncia igual queda registrada en `PENDIENTE_ASIGNACION`; SQS reintenta el mensaje y, tras tres fallos técnicos, lo deja en la DLQ. Una póliza no vigente no es un fallo técnico: la denuncia pasa a `RECHAZADA` y el mensaje no va a la DLQ.

| Ambiente | Autenticación | Base de datos | Cola |
|---|---|---|---|
| Local / Docker / Swarm | JWT emitido por **ms-usuarios** (HMAC-SHA256, claim `roles`) | MySQL 8 | Deshabilitada (sin `SQS_COLA_URL`) |
| AWS (perfil `aws`) | **API Gateway** con API key y plan de uso (10 req/s, ráfaga 20, 5000/día); la Lambda recibe `JWT_SECRET`, pero en este perfil la protección es la API key | Amazon RDS o H2 en memoria | Amazon SQS + DLQ |

## Stack

Java 21 · Spring Boot 4 (Web MVC, Data JPA, Validation, Security, Actuator) · MySQL 8 · Maven · Lombok · springdoc-openapi · AWS SDK v2 (SQS) · aws-serverless-java-container · Docker · Serverless Framework 3 · GitHub Actions

## Estructura por capas

```
src/main/java/cl/duoc/siniestrofacil/ms_denuncias
├── config/       SecurityConfig (JWT), ApiGatewaySecurityConfig (perfil aws), SqsConfig, SwaggerConfig
├── controller/   DenunciaController
├── dto/          DenunciaRequestDTO, DenunciaResponseDTO, DenunciaRegistradaEvent, ErrorResponse
├── exception/    GlobalExceptionHandler
├── lambda/       StreamLambdaHandler (punto de entrada en AWS Lambda)
├── model/        Denuncia (1) ──< Fotografia (N), EstadoDenuncia
├── repository/   DenunciaRepository
└── service/      DenunciaService, DenunciaEventoPublisher
```

Estados de una denuncia: `PENDIENTE_ASIGNACION`, `ASIGNADA`, `EN_REPARACION`, `RECHAZADA`, `CERRADA`.

## Endpoints

Base: `/api/v2/denuncias`

| Método | Ruta | Rol (local) | Respuesta |
|---|---|---|---|
| `POST` | `/` | autenticado | `201` denuncia creada y evento publicado |
| `GET` | `/` | autenticado | `200` |
| `GET` | `/{id}` | autenticado | `200` / `404` |
| `PUT` | `/{id}/estado?nuevoEstado=ASIGNADA` | `ADMIN` | `200` / `400` / `404` |
| `GET` | `/folio/{folio}` | autenticado | `200` / `404` |
| `PUT` | `/folio/{folio}/estado?nuevoEstado=RECHAZADA` | `ADMIN` | `200` / `400` / `404` |
| `DELETE` | `/{id}` | `ADMIN` | `204` / `404` |
| `GET` | `/actuator/health` | público | `200` |
| `GET` | `/swagger-ui.html` | público | documentación OpenAPI |

El `folio` es el identificador que comparten los servicios (viaja en el mensaje `DENUNCIA_REGISTRADA`); el `id` es interno de la base de datos. Los endpoints por folio permiten que la Lambda `asignarTaller` marque la denuncia como `ASIGNADA` o `RECHAZADA` según la vigencia de la póliza. El folio no distingue mayúsculas de minúsculas.

Desde la versión 2.1.0 la base de la API es `/api/v2/denuncias` (antes `/api/v1/denuncias`).

Ejemplo de registro:

```json
{
  "rutAsegurado": "19123456-7",
  "patenteVehiculo": "ABCD12",
  "descripcion": "Choque por alcance en Av. Providencia",
  "comuna": "Providencia",
  "fotografiasUrls": ["https://ejemplo.cl/fotos/1.jpg"]
}
```

Los errores responden con un formato uniforme:

```json
{
  "timestamp": "2026-11-30T22:00:00",
  "status": 404,
  "error": "Not Found",
  "mensaje": "Denuncia no encontrada con ID: 99",
  "path": "/api/v2/denuncias/99"
}
```

### Evento publicado en SQS

```json
{
  "tipo": "DENUNCIA_REGISTRADA",
  "folio": "A1B2C3D4",
  "rutAsegurado": "19123456-7",
  "patenteVehiculo": "ABCD12",
  "descripcion": "Choque por alcance en Av. Providencia",
  "comuna": "Providencia",
  "fechaRegistro": "2026-11-30T22:00:00"
}
```

Si la cola no responde, la denuncia igual queda registrada y el error se informa en el log.

## Configuración

| Variable | Por defecto | Uso |
|---|---|---|
| `DB_HOST` / `DB_PORT` | `localhost` / `3307` | MySQL local |
| `DB_USERNAME` / `DB_PASSWORD` | `root` / `root` | Credenciales MySQL |
| `JWT_SECRET` | igual al de ms-usuarios | Validación de tokens |
| `SQS_COLA_URL` | vacío | URL de la cola; vacío deshabilita la publicación |
| `AWS_REGION` | `us-east-1` | Región de SQS |
| `SHOW_SQL` | `false` | Muestra en el log las consultas SQL |
| `SPRING_PROFILES_ACTIVE` | — | `aws` en Lambda |

`.env.example` lista estas variables con valores de desarrollo. Para usarlo, se copia a `.env` y se completa `JWT_SECRET` con la misma clave de ms-usuarios. El archivo `.env` queda fuera del repositorio (`.gitignore`) y de la imagen (`.dockerignore`), así que las claves reales nunca se versionan.

```bash
cp .env.example .env
```

## Ejecución local

```bash
docker run -d --name mysql-denuncias -p 3307:3306 \
  -e MYSQL_ROOT_PASSWORD=root -e MYSQL_DATABASE=db_denuncias mysql:8.0

./mvnw clean package
java -jar target/ms-denuncias.jar
```

Las pruebas usan H2 en memoria, por lo que `./mvnw test` no necesita MySQL. Cubren el servicio, el publicador de eventos SQS, el controlador (códigos HTTP y formato de error), el repositorio (cascada de fotografías y folio único) y una prueba de integración que registra, consulta, actualiza y elimina denuncias con la aplicación completa.

## Docker

```bash
docker build -t ms-denuncias:2.1.0 -t ms-denuncias:latest .
docker run -p 8081:8081 --env-file .env ms-denuncias:2.1.0
```

Con los valores de `.env.example`, el contenedor se conecta al MySQL publicado en el puerto 3307 del equipo (`host.docker.internal`).

Imagen multi-etapa: compila con JDK 21, separa el jar en capas y ejecuta sobre JRE 21 Alpine con un usuario sin privilegios y `HEALTHCHECK` contra `/actuator/health`. El pipeline la publica en `ghcr.io/siniestrofacil6/ms-denuncias`.

El despliegue del sistema completo en Docker Compose y Docker Swarm (réplicas, escalado, API Gateway nginx y Docker secrets) está en el repositorio [ms-talleres/swarm](https://github.com/SiniestroFacil6/ms-talleres/tree/main/swarm).

## Pipeline CI/CD

`.github/workflows/ci-cd.yml`

| Etapa | Cuándo | Qué hace |
|---|---|---|
| 1. Integración continua | PR a `develop`/`main` y push a `main` | JUnit, empaquetado `.jar` + `.zip`, hadolint, build de la imagen, Trivy, publicación en GHCR (solo `main`) |
| 2. Provisión cloud | push a `main` | Cola SQS + DLQ (`infra/aws/provisionar-sqs.sh`) y Amazon RDS opcional (`infra/aws/provisionar-rds.sh`) |
| 3. Despliegue | push a `main` | Serverless Framework: Lambda + API Gateway REST con API key y plan de uso |
| 4. Verificación | push a `main` | 403 sin API key, 200 con API key, registro y consulta de denuncia, flujo de extremo a extremo con ms-talleres y ráfaga de carga (100 peticiones, 10 concurrentes) sin respuestas 5xx; las respuestas 429 del plan de uso son esperadas |

También se puede ejecutar manualmente desde **Actions → Run workflow** (o `gh workflow run ci-cd.yml --ref main`) después de renovar las credenciales, sin un nuevo release.

En una cuenta recién usada, la API key del API Gateway puede tardar unos minutos en activarse y la primera verificación responde 403 con API key. Basta repetir solo ese job: `gh run rerun <id> --failed`.

### Secrets del repositorio

| Secret | Obligatorio | Descripción |
|---|---|---|
| `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`, `AWS_SESSION_TOKEN` | Sí | Credenciales de AWS Academy (se renuevan en cada sesión del laboratorio) |
| `DENUNCIAS_API_KEY` | Sí | API key del API Gateway de ms-denuncias (mínimo 20 caracteres) |
| `JWT_SECRET` | Sí | Clave HS256 compartida con ms-usuarios para validar los tokens (mínimo 32 caracteres); se entrega a la Lambda como variable de entorno |
| `DENUNCIAS_DB_PASSWORD` | No | Clave de Amazon RDS; sin ella la Lambda usa H2 en memoria |
| `TALLERES_API_KEY` | No | Misma API key de ms-talleres; habilita la verificación de extremo a extremo |

## Sistema completo en AWS

Los cuatro microservicios se despliegan en la **misma cuenta** de AWS Academy. ms-denuncias y ms-talleres crean la misma cola `siniestrofacil-asignaciones-<stage>` (los scripts son idempotentes) y la URL de la cola se arma con el ID de la cuenta, así que en una misma cuenta productor y consumidor se conectan sin configuración extra.

Orden de despliegue en una cuenta nueva (con los secrets `AWS_*` de esa cuenta cargados en los cuatro repositorios):

1. **ms-usuarios** y **ms-polizas**, en paralelo.
2. **ms-denuncias**. La verificación de extremo a extremo se omite porque ms-talleres aún no existe.
3. En ms-talleres, cargar los secrets `POLIZAS_API_URL` / `POLIZAS_API_KEY` y `DENUNCIAS_API_URL` / `DENUNCIAS_API_KEY` (URL del API Gateway de ms-denuncias que entrega el paso 2 y el mismo valor del secret `DENUNCIAS_API_KEY` de este repositorio).
4. **ms-talleres**.
5. Repetir la verificación de ms-denuncias (`gh run rerun <id> --failed`): ahora encuentra el stack `ms-talleres-dev`, registra una denuncia y espera la asignación del taller.

## Despliegue manual en AWS

```bash
./mvnw -B package -Plambda -DskipTests
bash infra/aws/provisionar-sqs.sh dev
DENUNCIAS_API_KEY=<api-key> JWT_SECRET=<clave-jwt> npx serverless@3.38.0 deploy --stage dev
```

## Pruebas con Postman

En `postman/` están la colección `ms-denuncias.postman_collection.json` y tres ambientes:

| Ambiente | `baseUrl` | Autenticación |
|---|---|---|
| `local` | `http://localhost:8081` | Login en ms-usuarios (`POST {{usuariosUrl}}/api/v2/usuarios/login`); guarda el `token` de la respuesta JSON automáticamente |
| `swarm` | `http://localhost:8000` (API Gateway nginx) | Igual que local |
| `aws` | URL que entrega el pipeline | Completar `apiKey`; se envía como `x-api-key` |

La colección registra una denuncia y reutiliza su `id` y su `folio` en las siguientes peticiones, e incluye los casos de error controlados (400, 401/403, 404).

## Flujo de ramas y versiones

- `feature/*` → PR a `develop` → PR `develop` → `main` (`release: ...`).
- Commits con *Conventional Commits* (`feat`, `fix`, `build`, `ci`, `docs`, `test`, `refactor`, `chore`).
- Versionado semántico: cada release en `main` lleva un tag `vMAJOR.MINOR.PATCH`.
