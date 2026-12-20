# MyVoronesh (`ksu`) — Мультиплатформенная платформа городских квестов

**MyVoronesh** — модернизированная мультиплатформенная система интерактивных городских квестов и туристических маршрутов по Воронежу (ВКР). Включает кроссплатформенные мобильные клиенты (Android и iOS на Kotlin Multiplatform + Compose Multiplatform), серверное REST API на Ktor + PostgreSQL/PostGIS и веб-панель администратора (Web CMS) на React + TypeScript.

## Архитектура и состав репозитория

```
ksu/
├── shared/          # Общий KMP-модуль (87.3% мобильного кода: Compose UI, ViewModel, Ktor Client, SQLDelight, Koin)
├── android/         # Android-приложение (Yandex MapKit, EncryptedSharedPreferences, R8)
├── iosApp/          # iOS-приложение (SwiftUI host + YandexMapBridge + iOS Keychain)
├── backend/         # Ktor 3 REST API (/api/v1), JWT + RBAC, PostGIS, Flyway, MinIO/Local ObjectStorage, алгоритмы
├── web-cms/         # Админ-панель (React 18 + TypeScript + Vite + Yandex Maps JS API)
├── docs/            # Дизайн-система, модель угроз OWASP MASVS/ASVS, отчёты по замерам Phase 6
└── docker-compose.yml
```

## Ключевые возможности

- **Мобильные клиенты (Android & iOS, KMP + Compose Multiplatform):**
  - Единый UI и бизнес-логика в `shared` (тёмная и светлая темы, RU/EN локализация).
  - Нативная карта **Yandex MapKit** (`expect/actual`), маркеры квестов, отображение геолокации и маршрута.
  - Офлайн-кэш **SQLDelight** и очередь отложенных действий (`OfflineSyncManager`: чекины с `clientRecordedAt`, избранное, оценки, маршруты, предзагрузка квестов).
  - Персональная лента рекомендаций, каталог POI, конструктор пешеходного маршрута (TSP), навигация, фотоальбом, стрики, достижения и лидерборд.
- **Backend API (`/api/v1`, Ktor 3 + PostgreSQL 16 / PostGIS 3.4):**
  - Подписанные access JWT (HS256) + ротируемые refresh-токены (`user_sessions`), RBAC (`USER`, `ADMIN`).
  - Пространственный поиск PostGIS (`geography(Point, 4326)`, GIST-индекс, `ST_DWithin`, `ST_Distance`, `<->` KNN).
  - Единая миграция схемы и сидирования через **Flyway** (`V1`–`V3`: 39 точек Воронежа, 6 подборок, 10 достижений).
  - Защищённое хранилище медиафайлов `/uploads/{path...}` с проверкой JWT, владельца, `is_public`, magic bytes и поддержкой **MinIO / S3**.
  - Алгоритмы: классический **TSP** (Nearest Neighbor, 2-opt, точный Held-Karp до 14 точек), серверный **детектор телепортации** (`GeoAntiCheat` + `geo_anomalies`), **переключающийся гибридный рекомендатель** (Content-Based + User-Based CF).
- **Web CMS (`web-cms/`, React + TypeScript + Vite):**
  - Вход только для пользователей с ролью `ADMIN`.
  - Дашборд аналитики просмотров (`poi_views`), журнал геоаномалий, CRUD локаций (с выбором координат на карте и справочным `visit_duration_min`), подборок (`collection_poi`), тегов и достижений.

## Технологический стек

| Слой | Технологии |
|---|---|
| **Mobile Shared (`shared/`)** | Kotlin Multiplatform, Compose Multiplatform, Ktor Client 3, `kotlinx.serialization`, Coil 3, Koin 4, SQLDelight 2 |
| **Android (`android/`)** | Jetpack Compose Activity, Yandex MapKit Lite, `EncryptedSharedPreferences`, R8 (`isMinifyEnabled = true`) |
| **iOS (`iosApp/`)** | SwiftUI, `ComposeUIViewController`, `YandexMapsMobile` bridge, iOS Keychain |
| **Backend (`backend/`)** | Kotlin 2, Ktor 3 (Netty), Exposed, HikariCP, PostgreSQL 16 + PostGIS 3.4, Flyway, BCrypt, AWS S3 SDK (MinIO) |
| **Web CMS (`web-cms/`)** | React 18, TypeScript, Vite, React Router, Vitest, Yandex Maps JS API |

## Быстрый старт

### 1. Полный серверный стенд (Docker Compose: PostGIS + MinIO + Backend)

```bash
cp .env.example .env
# Заполните JWT_SECRET, DB_PASSWORD и S3-параметры в .env
docker compose up --build
```

- Backend API: `http://localhost:8080/api/v1` (проверка: `GET /api/v1/health`).
- PostGIS: `:5432`, MinIO API: `:9000`, MinIO Console: `:9001`.
- Демо-аккаунты после Flyway `V2`: `demo_user1`, `demo_user2`, `demo_admin` (пароль см. в комментарии `V2__seed_voronezh_data.sql`).

### 2. Android-приложение

1. Требуется **JDK 21** и Android SDK.
2. Скопируйте `android/local.properties.example` в `android/local.properties` и укажите `MAPKIT_API_KEY` (при локальном запуске также можно задать `DEBUG_API_BASE_URL=http://10.0.2.2:8080/`).
3. Сборка и тесты:

```bash
./gradlew :shared:testAndroidHostTest :android:app:testDebugUnitTest :android:app:assembleDebug
```

### 3. iOS-приложение (macOS + Xcode)

```bash
./gradlew :shared:iosSimulatorArm64Test :shared:linkDebugFrameworkIosSimulatorArm64 --no-daemon
xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -sdk iphonesimulator \
  -destination 'generic/platform=iOS Simulator' CODE_SIGNING_ALLOWED=NO build
```

### 4. Web CMS (админ-панель)

```bash
cd web-cms
cp .env.example .env
npm ci
npm run dev
```

Доступно на `http://localhost:5173` (требуется учётная запись с ролью `ADMIN`).

## Документация и материалы качества

- [Дизайн-система (`docs/design/DESIGN.md`)](docs/design/DESIGN.md)
- [Модель угроз OWASP MASVS / ASVS (`docs/security/OWASP_THREAT_MODEL.md`)](docs/security/OWASP_THREAT_MODEL.md)
- [Отчёт о замерах «было → стало» и бенчмарках Phase 6 (`docs/benchmarks/PHASE6_METRICS_REPORT.md`)](docs/benchmarks/PHASE6_METRICS_REPORT.md)
- [Документация Backend (`backend/README.md`)](backend/README.md)
