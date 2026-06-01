# Spring Cloud API Gateway Demo

Учебный стенд из пяти независимых Spring Boot приложений. Это не Maven multi-module проект: каждый сервис открывается и запускается отдельно.

## Сервисы

```text
client
  |
  v
api-gateway :8080
  |
  |-- /auth/**      -> auth-service      :8081
  |-- /orders/**    -> order-service     :8082
  |-- /products/**  -> catalog-service   :8083
  |-- /inventory/** -> inventory-service :8084

order-service -> catalog-service -> inventory-service
```

## Что здесь демонстрируется

- `api-gateway` является единственной публичной точкой входа.
- `api-gateway` проверяет JWT и маршрутизирует запросы в нужный сервис.
- `auth-service` хранит пользователей в файловой H2 базе и выпускает JWT через готовый `JwtEncoder` из Spring Security OAuth2 JOSE.
- `order-service` не знает про остатки напрямую, он ходит в `catalog-service`.
- `catalog-service` для ответа по товару ходит в `inventory-service`.
- В ответах есть `callChain`, чтобы было видно прохождение запроса между сервисами.

## Версии

- Java 17+
- Spring Boot `3.5.14`
- Spring Cloud `2025.0.2`
- Spring Cloud Gateway WebFlux starter: `spring-cloud-starter-gateway-server-webflux`

## Запуск

Открой пять терминалов и запусти сервисы по очереди:

```powershell
cd C:\Users\User\IdeaProjects\spring-cloud-api-gateway-demo\inventory-service
mvn spring-boot:run
```

```powershell
cd C:\Users\User\IdeaProjects\spring-cloud-api-gateway-demo\catalog-service
mvn spring-boot:run
```

```powershell
cd C:\Users\User\IdeaProjects\spring-cloud-api-gateway-demo\order-service
mvn spring-boot:run
```

```powershell
cd C:\Users\User\IdeaProjects\spring-cloud-api-gateway-demo\auth-service
mvn spring-boot:run
```

```powershell
cd C:\Users\User\IdeaProjects\spring-cloud-api-gateway-demo\api-gateway
mvn spring-boot:run
```

## Демо-пользователи

`auth-service` при первом старте создает пользователей, если база пустая:

| username | password | roles       |
|----------|----------|-------------|
| user     | password | USER        |
| admin    | admin    | USER, ADMIN |

Файловая H2 база лежит здесь:

```text
auth-service/data/auth-db.mv.db
```

H2 console:

```text
http://localhost:8081/h2-console
```

Параметры подключения:

```text
JDBC URL: jdbc:h2:file:./data/auth-db
User: sa
Password:
```

## Тестовые flow

### 1. Запрос без токена

```powershell
Invoke-WebRequest "http://localhost:8080/orders/preview?productId=p-100&quantity=2"
```

Ожидаемо: `401 Unauthorized`.

### 2. Логин обычного пользователя

```powershell
$login = Invoke-RestMethod `
  -Method Post `
  -Uri "http://localhost:8080/auth/login" `
  -ContentType "application/json" `
  -Body '{"username":"user","password":"password"}'

$token = $login.accessToken
```

### 3. Preview заказа через Gateway

```powershell
Invoke-RestMethod `
  -Uri "http://localhost:8080/orders/preview?productId=p-100&quantity=2" `
  -Headers @{ Authorization = "Bearer $token" }
```

Ожидаемый смысл ответа:

```json
{
  "productId": "p-100",
  "productName": "Mechanical Keyboard",
  "requestedQuantity": 2,
  "availableQuantity": 12,
  "canCreateOrder": true,
  "callChain": ["order-service", "catalog-service", "inventory-service"]
}
```

### 4. Недостаточно товара

```powershell
Invoke-RestMethod `
  -Uri "http://localhost:8080/orders/preview?productId=p-200&quantity=999" `
  -Headers @{ Authorization = "Bearer $token" }
```

Ожидаемо: `canCreateOrder = false`.

### 5. Создание заказа

```powershell
Invoke-RestMethod `
  -Method Post `
  -Uri "http://localhost:8080/orders" `
  -Headers @{ Authorization = "Bearer $token" } `
  -ContentType "application/json" `
  -Body '{"productId":"p-100","quantity":2}'
```

### 6. Admin endpoint обычным пользователем

```powershell
Invoke-WebRequest `
  -Uri "http://localhost:8080/orders/admin" `
  -Headers @{ Authorization = "Bearer $token" }
```

Ожидаемо: `403 Forbidden`.

### 7. Admin endpoint админом

```powershell
$adminLogin = Invoke-RestMethod `
  -Method Post `
  -Uri "http://localhost:8080/auth/login" `
  -ContentType "application/json" `
  -Body '{"username":"admin","password":"admin"}'

$adminToken = $adminLogin.accessToken

Invoke-RestMethod `
  -Uri "http://localhost:8080/orders/admin" `
  -Headers @{ Authorization = "Bearer $adminToken" }
```

Ожидаемо: успешный ответ.

### 8. Создать пользователя в H2

Через Gateway этот endpoint требует роль `ADMIN`:

```powershell
Invoke-RestMethod `
  -Method Post `
  -Uri "http://localhost:8080/auth/users" `
  -Headers @{ Authorization = "Bearer $adminToken" } `
  -ContentType "application/json" `
  -Body '{"username":"manager","password":"manager","roles":["USER"]}'
```

После перезапуска `auth-service` пользователь останется в файловой H2 базе.

## На что смотреть в коде

- `api-gateway/src/main/java/com/example/gateway/GatewayRoutesConfig.java` - маршрутизация.
- `api-gateway/src/main/java/com/example/gateway/GatewaySecurityConfig.java` - JWT validation и role-based access.
- `api-gateway/src/main/java/com/example/gateway/IdentityHeadersFilter.java` - добавление `X-User-Name` и `X-User-Roles` во внутренние запросы.
- `auth-service/src/main/java/com/example/auth/JwtTokenService.java` - выпуск JWT через готовый `JwtEncoder`.
- `auth-service/src/main/java/com/example/auth/AppUser.java` - JPA entity пользователя.
- `order-service/src/main/java/com/example/orders/OrderController.java` - вызов `catalog-service`.
- `catalog-service/src/main/java/com/example/catalog/CatalogController.java` - вызов `inventory-service`.

## Упрощения

- Нет Eureka/Consul: адреса сервисов заданы явно в `application.yml`.
- Нет Docker Compose: сервисы запускаются локально по портам.
- Нет настоящего OAuth2 Authorization Server: `auth-service` намеренно простой и выпускает демо-JWT.
- Заказы и остатки хранятся в памяти, а пользователи - в файловой H2.
