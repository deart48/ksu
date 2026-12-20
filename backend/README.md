# MyVoronesh Backend (Ktor 3 + PostgreSQL/PostGIS)

REST API сервер платформы **MyVoronesh** под префиксом `/api/v1` с JWT-аутентификацией, ролевой моделью (`USER` / `ADMIN`), пространственными запросами PostGIS, объектными хранилищами (`local` / `minio`) и алгоритмическим ядром (TSP, детектор телепортации, переключающийся гибридный рекомендатель).

## Стек

- **Runtime:** Kotlin / JVM 21, Ktor 3.3.2 (Netty), `ktor-server-auth-jwt`, `StatusPages`, `CORS`, `CallLogging`, `ForwardedHeaders`.
- **БД и миграции:** PostgreSQL 16 + PostGIS 3.4, Exposed ORM, HikariCP, Flyway (`V1__init_postgres_postgis.sql`, `V2__seed_voronezh_data.sql`, `V3__phase4_features.sql`).
- **Хранилище медиа:** `ObjectStorage` (`LocalObjectStorage` или `MinioObjectStorage` поверх S3 API), защищённая отдача через `/uploads/{path...}` с проверкой JWT, `is_public`, владельца и magic bytes.

## Переменные окружения

См. корневой `.env.example`:

- `DB_URL`, `DB_USER`, `DB_PASSWORD`, `DB_POOL_SIZE`, `DB_MIGRATE`
- `JWT_SECRET` (минимум 32 байта), `JWT_ISSUER`, `JWT_AUDIENCE`, `JWT_ACCESS_TTL_MIN`, `JWT_REFRESH_TTL_DAYS`
- `BASE_URL`, `CORS_ALLOWED_ORIGINS`
- `STORAGE_BACKEND` (`local` или `minio`), `UPLOAD_DIR`, `S3_ENDPOINT`, `S3_BUCKET`, `S3_ACCESS_KEY`, `S3_SECRET_KEY`

## Основные группы эндпоинтов

- `GET /health`, `GET /api/v1/health` — проверка готовности сервиса.
- `/api/v1/auth/*` — регистрация, вход, ротация refresh-токенов (`/refresh`), выход (`/logout`), сброс пароля (`/forgot-password`, `/reset-password`).
- `/api/v1/quests/*`, `/api/v1/points/*`, `/api/v1/points/{id}/check-in`, `/api/v1/points/anomalies` — квесты, точки, геопроверка чекинов и детектор телепортации, отзывы/рейтинги.
- `/api/v1/feed`, `/api/v1/tags`, `/api/v1/profile/interests`, `/api/v1/favorites/*` — пространственный поиск PostGIS (`ST_DWithin`, `ST_Distance`, `<->` KNN) и гибридные рекомендации.
- `/api/v1/routes/optimize`, `/api/v1/routes/*` — оптимизация пешеходного маршрута (Nearest Neighbor, 2-opt, Exact Held-Karp до 14 точек) и сохранённые маршруты.
- `/api/v1/photos/*`, `/api/v1/profile/*`, `/api/v1/stats`, `/api/v1/achievements`, `/api/v1/leaderboard`, `/uploads/{path...}` — фото, профиль, статистика, достижения, защищённая раздача медиа.
- `/api/v1/admin/*` — защищённый ролью `ADMIN` API для Web CMS (CRUD POI/подборок/тегов/достижений, загрузка изображений, аналитика `poi_views`, геоаномалии).

## Сборка и тестирование

```bash
cd backend

# Unit-тесты и H2-интеграционные тесты (работают без внешней БД)
./gradlew test --no-daemon

# Полный прогон включая реальные PostgreSQL + PostGIS тесты (FlywayMigrationTest + PostgisIntegrationApiTest)
TEST_DB_URL=jdbc:postgresql://localhost:5432/myvoronesh_test \
TEST_DB_USER=postgres \
TEST_DB_PASSWORD=postgres_ci_password \
./gradlew check buildFatJar --no-daemon
```
