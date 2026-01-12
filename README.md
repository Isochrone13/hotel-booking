# Hotel Booking Platform (Spring Boot + Eureka + Gateway)

Микросервисная учебная платформа бронирования отелей/номеров:

- **Eureka Server** — реестр сервисов (service discovery)
- **API Gateway (Spring Cloud Gateway)** — единая точка входа и маршрутизация
- **Booking Service** — пользователи, JWT, создание/отмена бронирований, “сага” (confirm/release)
- **Hotel Service** — отели/номера, рекомендации, подтверждение доступности (lock), статистика
- **common-lib** — общие DTO/исключения/observability (X-Request-Id, MDC)

> Стек: Java 17+, Spring Boot 3.x, Spring Cloud, Spring Security (JWT HS256), H2 in-memory, springdoc-openapi (Swagger), Resilience4j retry (в booking-service).

---

## Порты и сервисные имена (Eureka)

| Модуль | Порт | Eureka name |
|---|---:|---|
| eureka-server | 8761 | eureka-server |
| api-gateway | 8080 | API-GATEWAY (если включено имя в yml) |
| hotel-service | 8081 | HOTEL-SERVICE |
| booking-service | 8082 | BOOKING-SERVICE |

---

## Структура проекта

```text
hotel-booking-platform/
  pom.xml
  common-lib/
  eureka-server/
  api-gateway/
  hotel-service/
  booking-service/
```

### Service discovery (Eureka)
- Все сервисы регистрируются в Eureka и доступны по имени через `lb://...`.
- Gateway и booking-service используют **load-balanced** обращения по именам сервисов.

### API Gateway (маршрутизация)
Gateway публикует **только внешние** API:

- `GET/POST ... /api/bookings/**` → `lb://BOOKING-SERVICE` (StripPrefix=2)
  - пример: `/api/bookings/user/register` → в booking-service прилетит `/user/register`
- `GET/POST ... /api/hotels/**` → `lb://HOTEL-SERVICE` (StripPrefix=2)
  - пример: `/api/hotels/api/rooms/recommend` → в hotel-service прилетит `/api/rooms/recommend`

⚠️ **Внутренние ручки hotel-service не должны быть доступны через gateway** (confirm/release/internal). В gateway есть отдельный маршрут `block-internal-hotel` который возвращает `404`.

### Booking → Hotel (внутренние вызовы)
`booking-service` вызывает `hotel-service` напрямую через `HotelClient`:

- `GET /api/rooms/recommend` — **с USER JWT** (нужны права `ROLE_USER`)
- `POST /api/rooms/{id}/confirm-availability` — **с SERVICE JWT** (нужны права `ROLE_SERVICE`)
- `POST /api/rooms/{id}/release` — **с SERVICE JWT** (компенсация)
- `POST /internal/rooms/{id}/increment-times-booked` — **с SERVICE JWT** (статистика)

---

## Security / JWT

### Кто выпускает JWT
- JWT выдаёт **booking-service** (`JwtService`):
  - `/user/register` → создаёт пользователя и возвращает JWT
  - `/user/auth` → проверяет пароль и возвращает JWT
- Алгоритм: **HS256** (общий секрет `app.jwt.secret`)
- Claim с ролями: `roles: ["USER"]` или `["ADMIN"]` или `["SERVICE"]`

### Кто проверяет JWT
- `booking-service` и `hotel-service` настроены как **Resource Server** и проверяют JWT через `JwtDecoder`.
- `api-gateway` в текущей конфигурации **не валидирует** JWT (проксирует запросы).

### Роли и доступ
**Booking Service**
- Public:
  - `POST /user/register`
  - `POST /user/auth`
  - Swagger/H2/actuator
- USER/ADMIN:
  - `POST /booking`
  - `GET /bookings`
  - `GET /booking/{id}`
  - `DELETE /booking/{id}`
- ADMIN:
  - `POST /user`
  - `PATCH /user`
  - `DELETE /user`

**Hotel Service**
- Public:
  - Swagger/H2/actuator + `/` (home)
- USER/ADMIN:
  - `GET /api/hotels`
  - `GET /api/rooms`
  - `GET /api/rooms/{id}`
  - `GET /api/rooms/recommend`
  - `GET /api/rooms/stats`
- ADMIN:
  - `POST /api/hotels`
  - `POST /api/rooms`
  - (PUT/PATCH/DELETE по правилам `SecurityConfig`)
- SERVICE/ADMIN (внутренние):
  - `POST /api/rooms/{id}/confirm-availability`
  - `POST /api/rooms/{id}/release`
  - `POST /internal/rooms/{id}/increment-times-booked`

---

## Observability: X-Request-Id / X-Booking-Id и MDC

**Заголовки**
- `X-Request-Id` — корреляция запросов и идемпотентность
- `X-Booking-Id` — привязка логов к конкретному бронированию (после создания)

**Где создаётся requestId**
- В gateway: `org.api.CorrelationIdFilter` (WebFlux GlobalFilter) — если заголовка нет, генерирует UUID
- В сервисах (booking/hotel): `org.common.CorrelationIdFilter` (servlet Filter) кладёт `requestId`/`bookingId` в MDC

---

## Механизм бронирования

### Главный сценарий: `POST /booking` (booking-service)
Ключевые классы:
- `BookingController` → вызывает `BookingFlowService`
- `BookingFlowService` → оркестрация процесса бронирования
- `HotelClient` → HTTP вызовы в hotel-service
- `AvailabilityService` (hotel-service) → ставит `RoomLock`
- `RoomLockRepository` → проверяет пересечения по датам
- `StatisticsService` → увеличивает `timesBooked` (best-effort)

Алгоритм:
1. **Idempotency**: если `BookingRepository.findByRequestId(requestId)` нашёл запись — возвращает её.
2. Определяем `roomId`:
   - если `autoSelect=true` → `HotelClient.recommend(...)` берём первую комнату.
   - иначе берём `req.roomId`.
3. **Транзакция в booking-service**: создаём `Booking(status=PENDING)`.
4. Генерируем **SERVICE JWT**: `JwtService.issueServiceToken()`.
5. Вызываем confirm availability в hotel-service с retry:
   - `HotelClient.confirmAvailability(...)` → `AvailabilityService.confirmAvailability(...)`
   - если **409 Conflict** (комната занята/locked) → бронирование отменяется без повторов.
6. При успехе:
   - обновляем статус `CONFIRMED`
   - best-effort: `HotelClient.incrementTimesBooked(...)`
7. При ошибке/таймауте:
   - обновляем статус `CANCELLED`
   - best-effort компенсация: `HotelClient.release(...)`

---

## Как пользоваться системой

### Требования
- Java 17+ (в PATH)
- Maven wrapper (`mvnw` / `mvnw.cmd`)
- (Опционально) IntelliJ IDEA с включенными Annotation Processors (если используются Lombok/MapStruct)

### Сборка
Из корня проекта:

```bash
./mvnw -DskipTests package
```

### Запуск (рекомендуемый порядок)
Открыть 4 консоли и запустить:

```bash
./mvnw -pl eureka-server spring-boot:run
./mvnw -pl hotel-service  spring-boot:run
./mvnw -pl booking-service spring-boot:run
./mvnw -pl api-gateway   spring-boot:run
```
или запустить в предпочитаемой IDE.

Проверки:
- Eureka UI: `http://localhost:8761`
- Gateway: `http://localhost:8080/actuator/health`
- Booking: `http://localhost:8082/actuator/health`
- Hotel: `http://localhost:8081/actuator/health`

### Swagger / H2 console
- Booking Swagger: `http://localhost:8082/swagger-ui.html`
- Hotel Swagger: `http://localhost:8081/swagger-ui.html`
- H2 Console:
  - booking-service: `http://localhost:8082/h2-console`
  - hotel-service: `http://localhost:8081/h2-console`

### Дефолтный админ
В booking-service при старте создаётся/нормализуется пользователь:
- `admin / admin` с ролью `ADMIN`

---

## Поддерживаемые эндпойнты

### API Gateway (8080)
- `GET /actuator/health`
- `ANY /api/bookings/**` → booking-service
- `ANY /api/hotels/**` → hotel-service
- `POST /api/hotels/api/rooms/*/confirm-availability`
- `POST /api/hotels/api/rooms/*/release`
- `POST /api/hotels/internal/**`

### Booking Service (8082)
**Public**
- `POST /user/register` → `{token}`
- `POST /user/auth` → `{token}`

**USER/ADMIN**
- `POST /booking` (body: `BookingCreateRequest`) → `BookingDto` + header `X-Booking-Id`
- `GET /bookings` → список `BookingDto` текущего пользователя
- `GET /booking/{id}` → `BookingDto` (владелец или ADMIN)
- `DELETE /booking/{id}` → отмена, статус `CANCELLED`

**ADMIN**
- `POST /user` → создать пользователя (body: `AdminUserCreateRequest`)
- `PATCH /user` → обновить пользователя (body: `AdminUserUpdateRequest`)
- `DELETE /user` → удалить пользователя (body: `AdminUserDeleteRequest`)

### Hotel Service (8081)
**USER/ADMIN**
- `GET /api/hotels` → список `HotelDto`
- `GET /api/rooms` → все комнаты (свободность по датам учитывается в recommend/freeRooms логике)
- `GET /api/rooms/{id}` → `RoomDto`
- `GET /api/rooms/recommend?start=YYYY-MM-DD&end=YYYY-MM-DD` → `List<RoomDto>` (sort: timesBooked ↑, id ↑)
- `GET /api/rooms/stats` → сортировка по timesBooked ↓ (в контроллере)

**ADMIN**
- `POST /api/hotels` → создать отель (JSON `name`, `address`, опционально `city`)
- `POST /api/rooms` → создать комнату (JSON `hotelId`, `number`, опционально `available`)

**SERVICE/ADMIN (internal)**
- `POST /api/rooms/{id}/confirm-availability`
- `POST /api/rooms/{id}/release`
- `POST /internal/rooms/{id}/increment-times-booked`

---

## Как протестировать

### Ручные тесты (PowerShell one-liners)

Ниже - команды для проверки api. Каждый блок содержит **ожидаемый результат**.

> Примечание: команды используют PowerShell, `Invoke-RestMethod` и `Invoke-WebRequest`.

---

### 0) Оба основных сервиса работают (ожидаем 200 и 200)

```powershell
$booking="http://localhost:8082"; $hotel="http://localhost:8081"; (Invoke-WebRequest "$booking/actuator/health" -UseBasicParsing).StatusCode; (Invoke-WebRequest "$hotel/actuator/health" -UseBasicParsing).StatusCode
```

Ожидаемый ответ:  
- `200`  
- `200`

---

### 1) Gateway: маршрутизация /api/bookings/** и /api/hotels/**

#### 1.1 Gateway работает? (ожидаем 200, иначе "GW_DOWN_OR_WRONG_PORT")

```powershell
$gw="http://localhost:8080"; try{(Invoke-WebRequest "$gw/actuator/health" -UseBasicParsing -ErrorAction Stop).StatusCode}catch{"GW_DOWN_OR_WRONG_PORT"}
```

Ожидаемый ответ: `200`

#### 1.2 /api/bookings/** → регистрация через gateway (ожидаем token)

```powershell
$gw="http://localhost:8080"; $u="u"+(Get-Random); $p="p1"; (Invoke-RestMethod -Method Post "$gw/api/bookings/user/register" -ContentType "application/json" -Body (@{username=$u;password=$p}|ConvertTo-Json) -ErrorAction Stop).token | Select-Object -First 1
```

Ожидаемый ответ: строка JWT (не пустая)

#### 1.3 /api/hotels/** → recommend через gateway (ожидаем список)

```powershell
$gw="http://localhost:8080"; $booking="http://localhost:8082"; $u="u"+(Get-Random); $p="p1"; $t=(Invoke-RestMethod -Method Post "$booking/user/register" -ContentType "application/json" -Body (@{username=$u;password=$p}|ConvertTo-Json)).token; $rid=[guid]::NewGuid().ToString(); (Invoke-RestMethod "$gw/api/hotels/api/rooms/recommend?start=2026-02-01&end=2026-02-03" -Headers @{Authorization="Bearer $t";"X-Request-Id"=$rid} -ErrorAction Stop) | Select-Object -First 3
```

Ожидаемый ответ: 1–3 объекта комнат (или пусто, если в базе нет комнат)

#### 1.4 RELEASE не публикуется через Gateway (ожидаемо НЕ 200: 404/403/405)

```powershell
$gw="http://localhost:8080"; $booking="http://localhost:8082"; $hotel="http://localhost:8081"; $adminT=(Invoke-RestMethod -Method Post "$booking/user/auth" -ContentType "application/json" -Body (@{username="admin";password="admin"}|ConvertTo-Json)).token; $roomId=(Invoke-RestMethod "$hotel/api/rooms" -Headers @{Authorization="Bearer $adminT"} | Select-Object -First 1 -ExpandProperty id); $rid=[guid]::NewGuid().ToString(); $bid="probe-"+(Get-Random); try{(Invoke-WebRequest -Method Post "$gw/api/hotels/api/rooms/$roomId/release" -ContentType "application/json" -Headers @{Authorization="Bearer $adminT";"X-Request-Id"=$rid;"X-Booking-Id"=$bid} -Body (@{requestId=$rid}|ConvertTo-Json) -UseBasicParsing -ErrorAction Stop).StatusCode}catch{$_.Exception.Response.StatusCode.value__}
```

Ожидаемый ответ: `404`

---

### 2) Booking Service — эндпойнты

#### 2.1 POST /user/register (ожидаем JWT + длину токена)

```powershell
$booking="http://localhost:8082"; $u="u"+(Get-Random); $p="p1"; $t=(Invoke-RestMethod -Method Post "$booking/user/register" -ContentType "application/json" -Body (@{username=$u;password=$p}|ConvertTo-Json) -ErrorAction Stop).token; "USER=$u TOKEN_LEN=$($t.Length)"
```

Ожидаемый ответ: `TOKEN_LEN` > 0

#### 2.2 POST /user/auth (логин тем же юзером — ожидаем token)

```powershell
$booking="http://localhost:8082"; $u="u"+(Get-Random); $p="p1"; Invoke-RestMethod -Method Post "$booking/user/register" -ContentType "application/json" -Body (@{username=$u;password=$p}|ConvertTo-Json) | Out-Null; (Invoke-RestMethod -Method Post "$booking/user/auth" -ContentType "application/json" -Body (@{username=$u;password=$p}|ConvertTo-Json) -ErrorAction Stop).token | Select-Object -First 1
```

Ожидаемый ответ: строка JWT (не пустая)

#### 2.3 GET /bookings без токена (ожидаем 401)

```powershell
$booking="http://localhost:8082"; try{(Invoke-WebRequest "$booking/bookings" -UseBasicParsing -ErrorAction Stop).StatusCode}catch{$_.Exception.Response.StatusCode.value__}
```

Ожидаемый ответ: `401`

#### 2.4 POST /booking autoSelect=true (ожидаем BookingDto со статусом CONFIRMED или CANCELLED)

```powershell
$booking="http://localhost:8082"; $u="u"+(Get-Random); $p="p1"; $t=(Invoke-RestMethod -Method Post "$booking/user/register" -ContentType "application/json" -Body (@{username=$u;password=$p}|ConvertTo-Json)).token; $rid=[guid]::NewGuid().ToString(); Invoke-RestMethod -Method Post "$booking/booking" -ContentType "application/json" -Headers @{Authorization="Bearer $t";"X-Request-Id"=$rid} -Body (@{startDate="2026-02-01";endDate="2026-02-03";autoSelect=$true}|ConvertTo-Json) -ErrorAction Stop
```

Ожидаемый ответ: JSON с полями `id`, `roomId`, `status`

#### 2.5 autoSelect=true игнорирует roomId (ожидаем `OK=True`)

```powershell
$booking="http://localhost:8082"; $u="u"+(Get-Random); $p="p1"; $t=(Invoke-RestMethod -Method Post "$booking/user/register" -ContentType "application/json" -Body (@{username=$u;password=$p}|ConvertTo-Json)).token; $rid=[guid]::NewGuid().ToString(); $dto=Invoke-RestMethod -Method Post "$booking/booking" -ContentType "application/json" -Headers @{Authorization="Bearer $t";"X-Request-Id"=$rid} -Body (@{startDate="2026-02-05";endDate="2026-02-06";autoSelect=$true;roomId=999999}|ConvertTo-Json) -ErrorAction Stop; "OK="+($dto.roomId -ne 999999)+" ROOM_SELECTED=$($dto.roomId)"
```

Ожидаемый ответ: `OK=True`

#### 2.6 GET /booking/{id} (ожидаем объект по id)

```powershell
$booking="http://localhost:8082"; $u="u"+(Get-Random); $p="p1"; $t=(Invoke-RestMethod -Method Post "$booking/user/register" -ContentType "application/json" -Body (@{username=$u;password=$p}|ConvertTo-Json)).token; $dto=Invoke-RestMethod -Method Post "$booking/booking" -ContentType "application/json" -Headers @{Authorization="Bearer $t";"X-Request-Id"=[guid]::NewGuid().ToString()} -Body (@{startDate="2026-03-01";endDate="2026-03-03";autoSelect=$true}|ConvertTo-Json); (Invoke-RestMethod "$booking/booking/$($dto.id)" -Headers @{Authorization="Bearer $t"} -ErrorAction Stop) | Select-Object id,status,roomId,startDate,endDate
```

Ожидаемый ответ: строка с `id/status/roomId/...`

#### 2.7 GET /bookings (после создания брони ожидаем COUNT>=1)

```powershell
$booking="http://localhost:8082"; $u="u"+(Get-Random); $p="p1"; $t=(Invoke-RestMethod -Method Post "$booking/user/register" -ContentType "application/json" -Body (@{username=$u;password=$p}|ConvertTo-Json)).token; Invoke-RestMethod -Method Post "$booking/booking" -ContentType "application/json" -Headers @{Authorization="Bearer $t";"X-Request-Id"=[guid]::NewGuid().ToString()} -Body (@{startDate="2026-04-01";endDate="2026-04-03";autoSelect=$true}|ConvertTo-Json) | Out-Null; $b=(Invoke-RestMethod "$booking/bookings" -Headers @{Authorization="Bearer $t"} -ErrorAction Stop); "COUNT=$($b.Count)"; $b | Select-Object -First 3
```

Ожидаемый ответ: `COUNT=1` или больше

#### 2.8 DELETE /booking/{id} (ожидаемо CANCELLED)

```powershell
$booking="http://localhost:8082"; $u="u"+(Get-Random); $p="p1"; $t=(Invoke-RestMethod -Method Post "$booking/user/register" -ContentType "application/json" -Body (@{username=$u;password=$p}|ConvertTo-Json)).token; $dto=Invoke-RestMethod -Method Post "$booking/booking" -ContentType "application/json" -Headers @{Authorization="Bearer $t";"X-Request-Id"=[guid]::NewGuid().ToString()} -Body (@{startDate="2026-05-01";endDate="2026-05-03";autoSelect=$true}|ConvertTo-Json); Invoke-RestMethod -Method Delete "$booking/booking/$($dto.id)" -Headers @{Authorization="Bearer $t"} -ErrorAction Stop | Out-Null; (Invoke-RestMethod "$booking/booking/$($dto.id)" -Headers @{Authorization="Bearer $t"} -ErrorAction Stop) | Select-Object id,status
```

Ожидаемый ответ: `status=CANCELLED`

#### 2.9 ADMIN: POST /user (ожидаемо 2xx)

```powershell
$booking="http://localhost:8082"; $adminT=(Invoke-RestMethod -Method Post "$booking/user/auth" -ContentType "application/json" -Body (@{username="admin";password="admin"}|ConvertTo-Json) -ErrorAction Stop).token; $nu="uAdminCreate"+(Get-Random); $body=@{username=$nu;password="p1";role="USER"}|ConvertTo-Json; try{(Invoke-WebRequest -Method Post "$booking/user" -ContentType "application/json" -Headers @{Authorization="Bearer $adminT"} -Body $body -UseBasicParsing -ErrorAction Stop).StatusCode}catch{$r=$_.Exception.Response; "STATUS=$($r.StatusCode.value__)"; (New-Object IO.StreamReader($r.GetResponseStream())).ReadToEnd()}
```

Ожидаемый ответ: `201` или `200` (если формат не тот — будет тело ошибки)

#### 2.10 ADMIN: PATCH /user (ожидаемо НЕ 404)

```powershell
$booking="http://localhost:8082"; $adminT=(Invoke-RestMethod -Method Post "$booking/user/auth" -ContentType "application/json" -Body (@{username="admin";password="admin"}|ConvertTo-Json) -ErrorAction Stop).token; $body=@{id=1;role="ADMIN"}|ConvertTo-Json; try{(Invoke-WebRequest -Method Patch "$booking/user" -ContentType "application/json" -Headers @{Authorization="Bearer $adminT"} -Body $body -UseBasicParsing -ErrorAction Stop).StatusCode}catch{$_.Exception.Response.StatusCode.value__}
```

Ожидаемый ответ: `200` или код ошибки (но **не 404**)

#### 2.11 ADMIN: DELETE /user (ожидаемо НЕ 404; для несуществующего id обычно 404)

```powershell
$booking="http://localhost:8082"; $adminT=(Invoke-RestMethod -Method Post "$booking/user/auth" -ContentType "application/json" -Body (@{username="admin";password="admin"}|ConvertTo-Json) -ErrorAction Stop).token; $body=@{id=999999}|ConvertTo-Json; try{(Invoke-WebRequest -Method Delete "$booking/user" -ContentType "application/json" -Headers @{Authorization="Bearer $adminT"} -Body $body -UseBasicParsing -ErrorAction Stop).StatusCode}catch{$_.Exception.Response.StatusCode.value__}
```

Ожидаемый ответ: `404` (если пользователя нет) или `204` (если был и удалился)

---

### 3) Hotel Service — эндпойнты

#### 3.1 GET /api/hotels (USER) — ожидаем список

```powershell
$booking="http://localhost:8082"; $hotel="http://localhost:8081"; $u="u"+(Get-Random); $p="p1"; $t=(Invoke-RestMethod -Method Post "$booking/user/register" -ContentType "application/json" -Body (@{username=$u;password=$p}|ConvertTo-Json)).token; (Invoke-RestMethod "$hotel/api/hotels" -Headers @{Authorization="Bearer $t"} -ErrorAction Stop) | Select-Object -First 5
```

Ожидаемый ответ: массив отелей (если `data.sql` заполнил — будет несколько)

#### 3.2 GET /api/rooms (USER) — ожидаем список комнат

```powershell
$booking="http://localhost:8082"; $hotel="http://localhost:8081"; $u="u"+(Get-Random); $p="p1"; $t=(Invoke-RestMethod -Method Post "$booking/user/register" -ContentType "application/json" -Body (@{username=$u;password=$p}|ConvertTo-Json)).token; (Invoke-RestMethod "$hotel/api/rooms" -Headers @{Authorization="Bearer $t"} -ErrorAction Stop) | Select-Object -First 5
```

Ожидаемый ответ: массив комнат

#### 3.3 GET /api/rooms/recommend (USER) — ожидаем рекомендованные комнаты

```powershell
$booking="http://localhost:8082"; $hotel="http://localhost:8081"; $u="u"+(Get-Random); $p="p1"; $t=(Invoke-RestMethod -Method Post "$booking/user/register" -ContentType "application/json" -Body (@{username=$u;password=$p}|ConvertTo-Json)).token; $rid=[guid]::NewGuid().ToString(); (Invoke-RestMethod "$hotel/api/rooms/recommend?start=2026-02-01&end=2026-02-03" -Headers @{Authorization="Bearer $t";"X-Request-Id"=$rid} -ErrorAction Stop) | Select-Object -First 10
```

Ожидаемый ответ: массив комнат, отсортированный по `timesBooked ↑`, затем `id ↑`

#### 3.4 Проверка сортировки recommend (ожидаемо SORT_OK=True)

```powershell
$booking="http://localhost:8082"; $hotel="http://localhost:8081"; $u="u"+(Get-Random); $p="p1"; $t=(Invoke-RestMethod -Method Post "$booking/user/register" -ContentType "application/json" -Body (@{username=$u;password=$p}|ConvertTo-Json)).token; $rid=[guid]::NewGuid().ToString(); $r=(Invoke-RestMethod "$hotel/api/rooms/recommend?start=2026-02-01&end=2026-02-03" -Headers @{Authorization="Bearer $t";"X-Request-Id"=$rid}); $ok=$true; for($i=1;$i -lt $r.Count;$i++){ $a=$r[$i-1]; $b=$r[$i]; if(($a.timesBooked -gt $b.timesBooked) -or (($a.timesBooked -eq $b.timesBooked) -and ($a.id -gt $b.id))){$ok=$false;break}}; "SORT_OK=$ok"
```

Ожидаемый ответ: `SORT_OK=True`

#### 3.5 ADMIN: POST /api/hotels — добавить отель (ожидаемо 2xx)

```powershell
$booking="http://localhost:8082"; $hotel="http://localhost:8081"; $adminT=(Invoke-RestMethod -Method Post "$booking/user/auth" -ContentType "application/json" -Body (@{username="admin";password="admin"}|ConvertTo-Json) -ErrorAction Stop).token; $body=@{name=("TestHotel-"+(Get-Random));city="City";address="Addr"}|ConvertTo-Json; try{Invoke-RestMethod -Method Post "$hotel/api/hotels" -ContentType "application/json" -Headers @{Authorization="Bearer $adminT";"X-Request-Id"=[guid]::NewGuid().ToString()} -Body $body -ErrorAction Stop}catch{$_.Exception.Response.StatusCode.value__}
```

Ожидаемый ответ: созданный `HotelDto` или `200/201`

#### 3.6 ADMIN: POST /api/rooms — добавить номер (ожидаемо 2xx)

```powershell
$booking="http://localhost:8082"; $hotel="http://localhost:8081"; $adminT=(Invoke-RestMethod -Method Post "$booking/user/auth" -ContentType "application/json" -Body (@{username="admin";password="admin"}|ConvertTo-Json) -ErrorAction Stop).token; $body=@{hotelId=1;number=("R-"+(Get-Random))}|ConvertTo-Json; try{Invoke-RestMethod -Method Post "$hotel/api/rooms" -ContentType "application/json" -Headers @{Authorization="Bearer $adminT";"X-Request-Id"=[guid]::NewGuid().ToString()} -Body $body -ErrorAction Stop}catch{$_.Exception.Response.StatusCode.value__}
```

Ожидаемый ответ: созданный `RoomDto` или `200/201`

---

### 4) INTERNAL: confirm-availability + release (напрямую в Hotel Service)
Проверка internal эндпойнтов, используя **SERVICE токен**, который генерирует booking-service.

#### 4.1 confirm + release одной строкой (ожидаемо `CONFIRM=200 RELEASE=200`)

```powershell
$booking="http://localhost:8082"; $hotel="http://localhost:8081"; $adminT=(Invoke-RestMethod -Method Post "$booking/user/auth" -ContentType "application/json" -Body (@{username="admin";password="admin"}|ConvertTo-Json) -ErrorAction Stop).token; $rooms=(Invoke-RestMethod "$hotel/api/rooms" -Headers @{Authorization="Bearer $adminT"} -ErrorAction Stop); if(-not $rooms -or $rooms.Count -eq 0){"NO_ROOMS_IN_DB"} else { $roomId=$rooms[0].id; $rid=[guid]::NewGuid().ToString(); $c=(Invoke-WebRequest -Method Post "$hotel/api/rooms/$roomId/confirm-availability" -ContentType "application/json" -Headers @{Authorization="Bearer $adminT";"X-Request-Id"=$rid} -Body (@{requestId=$rid;startDate="2026-02-10";endDate="2026-02-12"}|ConvertTo-Json) -UseBasicParsing -ErrorAction Stop).StatusCode; $r=(Invoke-WebRequest -Method Post "$hotel/api/rooms/$roomId/release" -ContentType "application/json" -Headers @{Authorization="Bearer $adminT";"X-Request-Id"=$rid} -Body (@{requestId=$rid}|ConvertTo-Json) -UseBasicParsing -ErrorAction Stop).StatusCode; "CONFIRM=$c RELEASE=$r" }
```

Ожидаемый ответ: `CONFIRM=200 RELEASE=200`

---

## Примечания / частые проблемы

- **Нет данных в hotel-service** → `recommend` может вернуть пустой список. Проверь `hotel-service/src/main/resources/data.sql`.
- **401 на hotel endpoints** → не передали `Authorization: Bearer <token>` или токен просрочен.
- **Gateway не маршрутизирует** → проверь, что Eureka поднят и сервисы зарегистрировались, и что используешь правильные пути:
  - booking через gateway: `/api/bookings/...`
  - hotel через gateway: `/api/hotels/api/...`
- **Внутренние ручки отеля** не должны ходить через gateway — это ожидаемо.
