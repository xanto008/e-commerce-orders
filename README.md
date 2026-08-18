# B2Chat — Sistema de Gestión de Pedidos (E-Commerce)

Backend para un sistema simplificado de gestión de pedidos de e-commerce: usuarios, catálogo de productos y pedidos con control de stock, desarrollado como prueba técnica para B2Chat.

## Stack

| Tecnología | Uso |
|---|---|
| Java 17 + Spring Boot 3.2.5 | Framework principal (Spring MVC, blocking) |
| Spring Data JPA / Hibernate | Persistencia |
| PostgreSQL 14 | Base de datos relacional |
| Redis | Cache de catálogo de productos y perfiles de usuario |
| JWT (io.jsonwebtoken) | Autenticación |
| springdoc-openapi / Swagger UI | Documentación interactiva de la API |
| Docker / Docker Compose | Empaquetado y orquestación |
| JUnit 5 + Mockito + MockMvc | Testing |
| Maven | Build |

---

## Cómo correr la aplicación

### Opción A — Docker (recomendada, un solo comando)

Requiere tener Docker y Docker Compose instalados. No hace falta instalar Java, Maven, PostgreSQL ni Redis en la máquina — todo corre en contenedores.

Antes del primer `up`, copiar `.env.example` a `.env`:

```bash
cp .env.example .env
docker compose up -d --build
```

Esto levanta tres contenedores: `db` (PostgreSQL), `redis` y `b2chat_orders_app` (la API, expuesta en `http://localhost:9092`). Las tablas se crean automáticamente al arrancar.

Para bajar todo:

```bash
docker compose down        # conserva los datos
docker compose down -v     # borra también los volúmenes (reset completo)
```

### Opción B — Local (Maven), sin Docker

Requiere tener instalados:
- Java 17 y Maven
- PostgreSQL 14 corriendo en `localhost:5432`, con un rol dueño de una base `b2chat_orders`
- Redis corriendo en `localhost:6379`

`DB_USERNAME`, `DB_PASSWORD` y `APP_JWT_SECRET` son variables de entorno obligatorias (sin valor por defecto en `application.yml`) — hay que exportarlas antes de correr Maven. La forma más simple es reutilizar el mismo `.env` de la Opción A:

```bash
set -a
source .env
set +a
mvn spring-boot:run
```

Config completa (datasource, JPA, JWT, Redis) en `src/main/resources/application.yml`. `REDIS_HOST`/`REDIS_PORT` son opcionales y por defecto apuntan a `localhost:6379`.

### Correr los tests

Los tests de integración levantan el mismo contexto de Spring que la app, así que también necesitan `DB_USERNAME`/`DB_PASSWORD`/`APP_JWT_SECRET` exportadas (ver Opción B):

```bash
set -a
source .env
set +a
mvn test
```

No hace falta levantar la aplicación aparte — los tests de integración (`@SpringBootTest`) arrancan su propio contexto de Spring. Sí hace falta PostgreSQL y Redis corriendo localmente (no en Docker; ver Opción B), porque esos tests insertan/consultan datos reales.

---

## Autenticación

Todos los endpoints requieren un JWT en el header `Authorization: Bearer <token>`, **excepto** `POST /auth/login` y `POST /users`.

El login está simplificado para el alcance de esta prueba: no hay contraseña, solo se valida que el email corresponda a un usuario ya registrado.

**Flujo típico:**

```bash
# 1. Registrar un usuario
curl -X POST http://localhost:9092/users \
  -H "Content-Type: application/json" \
  -d '{"email":"santi@correo.com","name":"Santi","address":"Calle 123"}'

# 2. Loguearse con ese email
curl -X POST http://localhost:9092/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"santi@correo.com"}'
# -> { "token": "eyJhbGciOiJIUzM4NCJ9..." }

# 3. Usar el token en el resto de los endpoints
curl http://localhost:9092/users/me \
  -H "Authorization: Bearer eyJhbGciOiJIUzM4NCJ9..."
```

---

## Swagger / OpenAPI

Con la aplicación corriendo (Docker o local), la documentación interactiva está en:

```
http://localhost:9092/swagger-ui/index.html
```

Para probar los endpoints protegidos desde ahí: se hace `POST /auth/login` con el botón **"Try it out"**, se copia el `token` de la respuesta, y pegarlo en el botón **"Authorize"** (arriba a la derecha) — a partir de ese momento, todos los requests que se prueben desde Swagger UI incluyen el header `Authorization` automáticamente.

El spec OpenAPI en formato JSON está en `http://localhost:9092/v3/api-docs`.

---

## Endpoints

### Auth

<details>
<summary><code>POST /auth/login</code> — emitir un token para un usuario ya registrado</summary>

**Request**
```json
{
  "email": "santi@correo.com"
}
```

**Response `200 OK`**
```json
{
  "token": "eyJhbGciOiJIUzM4NCJ9.eyJzdWIiOiIxIiwiaWF0IjoxNzU1NTY0MDAwLCJleHAiOjE3NTU1Njc2MDB9.xxxxxxxx"
}
```

**Response `401 Unauthorized`** (email no registrado)
```json
{
  "timestamp": "2026-08-17T20:00:00.000000",
  "status": 401,
  "error": "Unauthorized",
  "message": "Credenciales invalidas"
}
```
</details>

### Users

<details>
<summary><code>POST /users</code> — registrar un usuario (sin autenticación)</summary>

**Request**
```json
{
  "email": "santi@correo.com",
  "name": "Santi",
  "address": "Calle 123"
}
```

**Response `201 Created`**
```json
{
  "id": 1,
  "email": "santi@correo.com",
  "name": "Santi",
  "address": "Calle 123",
  "createdAt": "2026-08-17T20:00:00.000000"
}
```

**Response `409 Conflict`** (email ya registrado)
```json
{
  "timestamp": "2026-08-17T20:00:00.000000",
  "status": 409,
  "error": "Conflict",
  "message": "Ya existe un usuario registrado con el email: santi@correo.com"
}
```
</details>

<details>
<summary><code>GET /users/me</code> 🔒 — perfil del usuario autenticado</summary>

Sin id en la ruta a propósito: el usuario sale del token, no hay forma de pedir el perfil de otra persona.

**Response `200 OK`**
```json
{
  "id": 1,
  "email": "santi@correo.com",
  "name": "Santi",
  "address": "Calle 123",
  "createdAt": "2026-08-17T20:00:00.000000"
}
```
</details>

### Products

<details>
<summary><code>POST /products</code> 🔒 — crear producto</summary>

**Request**
```json
{
  "name": "Teclado mecánico",
  "description": "Switches azules",
  "price": 150000,
  "stock": 10
}
```

**Response `201 Created`**
```json
{
  "id": 1,
  "name": "Teclado mecánico",
  "description": "Switches azules",
  "price": 150000.00,
  "stock": 10
}
```
</details>

<details>
<summary><code>GET /products</code> 🔒 — listar catálogo completo (cacheado en Redis)</summary>

**Response `200 OK`**
```json
[
  {
    "id": 1,
    "name": "Teclado mecánico",
    "description": "Switches azules",
    "price": 150000.00,
    "stock": 10
  }
]
```
</details>

<details>
<summary><code>PUT /products/{id}</code> 🔒 — actualizar producto (reemplazo completo)</summary>

**Request** — mismo body que `POST /products`.

**Response `200 OK`** — mismo shape que `POST /products`.

**Response `404 Not Found`** (id inexistente)
```json
{
  "timestamp": "2026-08-17T20:00:00.000000",
  "status": 404,
  "error": "Not Found",
  "message": "Producto no encontrado con id: 999"
}
```
</details>

<details>
<summary><code>DELETE /products/{id}</code> 🔒 — eliminar producto</summary>

**Response `204 No Content`** (sin body)

**Response `409 Conflict`** (el producto ya está referenciado en algún pedido, sin importar su estado)
```json
{
  "timestamp": "2026-08-17T20:00:00.000000",
  "status": 409,
  "error": "Conflict",
  "message": "No se puede eliminar el producto id=1: ya esta referenciado en al menos un pedido"
}
```
</details>

### Orders

<details>
<summary><code>POST /orders</code> 🔒 — crear un pedido (asíncrono)</summary>

El `userId` sale del token, no va en el body. La validación de stock corre de forma síncrona (responde `409` en la misma request si no alcanza); la creación en sí (persistencia + descuento definitivo de stock) corre en segundo plano — la respuesta `202` confirma que la solicitud fue aceptada, no que el pedido ya existe.

**Request**
```json
{
  "items": [
    { "productId": 1, "quantity": 2 }
  ]
}
```

**Response `202 Accepted`**
```json
{
  "message": "El registro del pedido esta en progreso. Recibira una notificacion una vez se haya confirmado la creacion del pedido en el sistema."
}
```

**Response `409 Conflict`** (stock insuficiente)
```json
{
  "timestamp": "2026-08-17T20:00:00.000000",
  "status": 409,
  "error": "Conflict",
  "message": "Stock insuficiente para el producto id=1: solicitado=999, disponible=10"
}
```
</details>

<details>
<summary><code>GET /orders</code> 🔒 — listar los pedidos del usuario autenticado</summary>

**Response `200 OK`**
```json
[
  {
    "id": 1,
    "userId": 1,
    "status": "PENDING",
    "items": [
      {
        "productId": 1,
        "productName": "Teclado mecánico",
        "quantity": 2,
        "unitPrice": 150000.00,
        "subtotal": 300000.00
      }
    ],
    "total": 300000.00,
    "createdAt": "2026-08-17T20:05:00.000000",
    "updatedAt": "2026-08-17T20:05:00.000000"
  }
]
```
</details>

<details>
<summary><code>GET /orders/{id}</code> 🔒 — detalle de un pedido</summary>

Verifica ownership: `403` si el pedido no pertenece al usuario autenticado.

**Response `200 OK`** — mismo shape que cada elemento de `GET /orders`.

**Response `403 Forbidden`**
```json
{
  "timestamp": "2026-08-17T20:00:00.000000",
  "status": 403,
  "error": "Forbidden",
  "message": "No podes consultar pedidos de otro usuario"
}
```
</details>

<details>
<summary><code>PUT /orders/{id}/status</code> 🔒 — actualizar el estado de un pedido</summary>

Sin chequeo de ownership: cualquier usuario autenticado puede actualizar el estado de cualquier pedido (pensado para un actor interno, ej. fulfillment, no necesariamente el mismo usuario que hizo el pedido).

**Request**
```json
{
  "status": "COMPLETED"
}
```

Valores válidos: `PENDING`, `PROCESSING`, `COMPLETED`, `CANCELLED`.

**Response `200 OK`** — mismo shape que `GET /orders/{id}`, con el `status`/`updatedAt` actualizados.
</details>

### Errores de validación (`400`)

Cualquier campo inválido (`@Valid` sobre el body) devuelve el detalle por campo:

```json
{
  "timestamp": "2026-08-17T20:00:00.000000",
  "status": 400,
  "error": "Bad Request",
  "message": "Error de validacion",
  "fieldErrors": {
    "email": "el email debe incluir un dominio valido (ej: usuario@dominio.com)"
  }
}
```

---

## Modelo de datos

`users` — `orders` (uno a muchos) — `order_items` (uno a muchos, pertenece también a `products`) — `products`.

- Un pedido no admite agregar/quitar items después de creado — el único campo mutable tras la creación es `status`.
- `order_items.unit_price` es una copia congelada del precio del producto al momento de la compra (no se recalcula si el precio del producto cambia después).

---

## Testing

```bash
mvn test
```

43 tests, 0 fallos:
- **Unitarios** (Mockito, sin Spring ni base de datos): lógica de negocio de los tres services.
- **Integración** (`@SpringBootTest` + `MockMvc`, contra PostgreSQL/Redis reales): contrato HTTP completo de cada API — routing, validación, mapeo de errores, autenticación, autorización.

También hay una colección de Postman completa (`b2chat_postman_collection.json`, login automático con captura de token, casos de éxito y de error), verificable de punta a punta con [Newman](https://github.com/postmanlabs/newman): `newman run <ruta-a-la-coleccion>.json`.
