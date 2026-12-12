# Gestión de Eventos — API con seguridad JWT

API REST de gestión de eventos (Spring Boot 4, Java 25, Gradle) con
autenticación JWT, autorización por roles (`PARTICIPANTE` / `ORGANIZADOR`),
CORS para el cliente Angular, migraciones Flyway y contrato OpenAPI.

> Este repositorio contiene el Ejercicio 03 (Seguridad JWT) de DWES/UD02.
> La rama de trabajo es `feat/seguridad-jwt-eventos`; el PR hacia `main`
> está abierto sin mergear.

## Arranque

Requisitos: JDK 25. Usa siempre el wrapper incluido (Gradle 9.1):

```bash
bash gradlew test                                       # tests (perfil test, H2 + Flyway)
bash gradlew bootRun --args='--spring.profiles.active=dev'   # API en http://localhost:8080
```

Rutas de interés en desarrollo: consola H2 en
`http://localhost:8080/h2-console` (solo perfil `dev`) y contrato OpenAPI
versionado en `src/main/resources/static/api-docs/gestioneventos-v1.yaml`.

**Usuarios demo (solo perfil `dev`, sembrados por `DataInitializer`):**

| Username | Password de ejemplo | Rol |
|---|---|---|
| `organizador` | `Organizador123` | `ORGANIZADOR` |
| `participante` | `Participante123` | `PARTICIPANTE` |

Son credenciales ficticias para desarrollo local; en cualquier otro entorno
los usuarios se crean con `POST /auth/register`.

## Seguridad aplicada

- **JWT firmado (HS256, jjwt)** con claims `sub` (username), `roles`,
  `iat`, `exp` (2 h por defecto) y `jti` único por token.
- El secreto se configura con la variable de entorno `JWT_SECRET`
  (mínimo 32 caracteres); el valor por defecto de `application.properties`
  es **solo para desarrollo local**. En el perfil `prod` no hay valor por
  defecto: sin `JWT_SECRET` la aplicación no arranca.
- **Contraseñas con BCrypt**; jamás se devuelve un hash ni la contraseña en
  ninguna respuesta (`UsuarioRespuestaDTO` no expone el campo).
- **Filtro JWT** (`seguridad/FiltroJwt`) en todas las peticiones: valida
  firma, expiración y que el `jti` no esté revocado, y construye el
  `Authentication` desde `UsuarioDetailsService` (autoridades desde la BD).
- **Logout con revocación**: `POST /auth/logout` guarda el `jti` en una
  blacklist en memoria hasta que el token expiraría
  (`seguridad/TokenBlacklist`); reutilizar el token devuelve `401`.
- Sin sesiones (stateless) y sin CSRF (API JWT consumida vía cabecera).
- Errores `401`/`403` y de validación devuelven el mismo formato de error
  que el resto de la API (`ApiError`: `timestamp`, `status`, `error`, `message`, `path`).
- **DTOs validados con `@Valid`** en la entrada; nunca se exponen entidades
  de usuario.

### Endpoints de autenticación

| Método y ruta | Público | Descripción |
|---|---|---|
| `POST /auth/register` | Sí | Alta de usuario. `rol` opcional → por defecto `PARTICIPANTE` |
| `POST /auth/login` | Sí | Recibe username (o email) + password y devuelve el JWT |
| `GET /auth/me` | No | Usuario autenticado (DTO sin password) |
| `POST /auth/logout` | No | Revoca el `jti` del token actual hasta que expire |

Ejemplos (con valores de ejemplo, no contraseñas reales):

```bash
# Registro
curl -X POST http://localhost:8080/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"username":"ana","email":"ana@ejemplo.local","password":"<tu-password>"}'
# -> 201 {"id":3,"username":"ana","email":"ana@ejemplo.local","rol":"PARTICIPANTE"}

# Login (acepta username o email)
curl -X POST http://localhost:8080/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"ana","password":"<tu-password>"}'
# -> 200 {"token":"eyJ...","tipo":"Bearer","username":"ana","rol":"PARTICIPANTE","expiraEn":"..."}

# Perfil propio
curl http://localhost:8080/auth/me -H "Authorization: Bearer <token>"

# Cerrar sesión (revoca el token en el servidor)
curl -X POST http://localhost:8080/auth/logout -H "Authorization: Bearer <token>"
```

> Nota de diseño: el registro admite el rol `ORGANIZADOR` para poder
> demostrar el flujo completo en el ejercicio. En un sistema real habría
> que restringirlo (alta de organizadores solo por un administrador),
> porque quien se auto-registra como organizador obtiene permisos de escritura.

### Uso del token

Toda ruta protegida exige la cabecera:

```http
Authorization: Bearer <token>
```

Sin token, con token caducado/inválido o revocado → `401`.
Con token válido pero rol insuficiente → `403`.

### Roles y rutas protegidas

| Ruta | Público | PARTICIPANTE | ORGANIZADOR |
|---|---|---|---|
| `POST /auth/register`, `POST /auth/login` | ✅ | — | — |
| `OPTIONS /**` (preflight CORS) | ✅ | — | — |
| `GET /auth/me`, `POST /auth/logout` | ❌ 401 | ✅ | ✅ |
| `GET /api/v1/eventos/**`, `/api/v1/organizadores`, `/api/v1/participantes` | ❌ 401 | ✅ | ✅ |
| `POST /api/v1/eventos`, `/api/v1/organizadores`, `/api/v1/participantes` | ❌ 401 | ❌ 403 | ✅ |
| `PUT /api/v1/eventos/**` (incl. `agregar-participante/...`) | ❌ 401 | ❌ 403 | ✅ |
| `DELETE /api/v1/eventos/**` | ❌ 401 | ❌ 403 | ✅ |

La matriz se define en `config/SeguridadConfig` (`authorizeHttpRequests`).

### CORS

Configurado en la propia `SecurityFilterChain` (`config/SeguridadConfig`,
bean `corsConfigurationSource`):

- Origen permitido: `app.cors.allowed-origin` (por defecto
  `http://localhost:4200`, el dev server habitual de Angular). **Nunca `*`.**
- Métodos: `GET`, `POST`, `PUT`, `DELETE`, `OPTIONS`.
- Headers permitidos: `Authorization` y `Content-Type`.
- El preflight `OPTIONS` no requiere autenticación.

## Persistencia reproducible (Flyway)

El esquema lo crean **las migraciones**, no Hibernate
(`ddl-auto=validate` en `dev`, `test` y `prod`):

- `src/main/resources/db/migration/V1__esquema_inicial.sql` — esquema
  inicial de eventos/organizadores/participantes (con sus secuencias).
- `src/main/resources/db/migration/V2__slice_grupo.sql` — tabla `usuario`
  del slice de seguridad (username/email únicos, password BCrypt, rol).
- Los datos exclusivos de prueba van en
  `src/test/resources/db/migration/V3__datos_prueba.sql` (usuarios demo
  para los tests de auth); nunca forman parte del despliegue.

En producción, Hibernate valida el esquema migrado pero nunca lo crea ni
lo modifica; define la conexión con variables de entorno/`application-prod.properties`.

## Contrato OpenAPI y tests

- Contrato: `src/main/resources/static/api-docs/gestioneventos-v1.yaml`
  (endpoints de auth y del slice, esquemas, errores y `bearerAuth` JWT).
- `OpenApiConformidadTest` contrasta flujo correcto y errores contra el contrato.
- `AuthControladorTest` cubre login/register/me/logout, claims del JWT,
  la matriz de roles (401 sin token, 403 de `PARTICIPANTE` creando un
  evento, CRUD completo con `ORGANIZADOR`) y el preflight CORS.
- Los tests del starter se mantienen (adaptados con `@WithMockUser` donde
  el slice web lo requiere). Total tras el slice: **37 tests, 0 fallos**
  (`bash gradlew test`).

## Evidencias

Transcripción real contra `bootRun` (perfil dev) en
[`evidencias/seguridad-jwt.txt`](evidencias/seguridad-jwt.txt): login,
`me`, CRUD con token `ORGANIZADOR`, `403` de `PARTICIPANTE`, `401` sin
token, logout con revocación y preflight CORS.

## Perfiles (dev, test, prod)

- `dev` (por defecto): H2 en memoria con Flyway, siembra Faker +
  usuarios demo, consola H2 habilitada.
- `test`: H2 en memoria con Flyway + datos de prueba de
  `src/test/resources/db/migration`; se activa automáticamente en los tests.
- `prod`: conexión a la BD real por configuración/entorno; Flyway migra y
  Hibernate solo valida (`ddl-auto=validate`), sin consola H2.

## Notas / posibles mejoras (fuera del mínimo)

- Blacklist persistente de `jti` en BD (actualmente en memoria: al
  reiniciar el proceso se pierde).
- Refresh tokens con rotación y tokens de acceso más cortos.
- HTTPS local con keystore (`server.ssl.*`) para el perfil de desarrollo.
