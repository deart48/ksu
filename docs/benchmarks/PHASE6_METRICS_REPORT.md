# Phase 6: Итоговые замеры «было → стало» и бенчмарки MyVoronesh (`ksu`)

**Дата замеров:** 20.12.2026  
**Базовая линия («до»):** `MyVoronesh` / Phase 0 (`baseline-metrics.md`, 22.11.2026)  
**Текущее состояние («стало»):** `ksu` (Phases 1–6: KMP Android/iOS, Ktor 3 + PostgreSQL 16/PostGIS 3.4, MinIO, React Web CMS, алгоритмы TSP / GeoAntiCheat / Hybrid Recommender).

---

## 1. Сводная таблица «было → стало»

| Метрика | «До» (курсовой `MyVoronesh`, Phase 0) | «Стало» (`ksu`, Phase 6) | Изменение / эффект |
|---|---|---|---|
| **Платформы клиентов** | Только Android (Jetpack Compose) | **Android + iOS** (KMP + Compose Multiplatform) + **Web CMS** (React + TS) | +iOS-клиент и +Web CMS |
| **Доля общего кода мобильных клиентов (`shared`)** | 0% (5 174 LOC Android-only) | **87,3%** (`15 847` из `18 158` LOC: `commonMain` 15 443 `.kt` + 404 `.sq`) | Android-only 6,9% (1 244 LOC), iOS-only 5,9% (1 067 LOC) |
| **Размер release APK** | `90 779 713` байт (**86,57 МиБ** / 90,78 МБ), R8 выключен | `80 551 182` байт (**76,82 МиБ** / 80,55 МБ), R8 + `isShrinkResources = true` | **−11,3%** (−10,23 МБ) vs baseline; **−22,3%** vs debug APK (98,85 МиБ) |
| **СУБД и геопоиск** | MySQL без пространственных индексов | **PostgreSQL 16 + PostGIS 3.4** (`geography(Point, 4326)` + GIST `idx_poi_location_gist`), Flyway `V1`–`V3` | Нативный `ST_DWithin` / `ST_Distance` / `<->` KNN |
| **SQL-запросы `GET /api/v1/stats`** | 9 запросов на вызов | **≤ 4 пакетных запроса** (`GROUP BY`) | **−55,6%** запросов к БД |
| **SQL-запросы `GET /api/v1/quests`** | `2 + N` (8 запросов при 6 квестах, N+1) | **≤ 3 запроса** (`O(1)`, `GROUP BY`) | Устранён N+1 (**−62,5%** при 6 квестах) |
| **SQL-запросы `GET /api/v1/quests/selected`** | `1 + K` (N+1) | **≤ 2 запроса** (`O(1)`) | Устранён N+1 |
| **Автоматические тесты** | 0 бизнес-тестов (2 шаблонных файла `2+2=4`) | **88 тестов** (`backend`: 40, `shared`: 32, `android:app`: 2, `web-cms`: 14) + реальные PostGIS API тесты | Покрыты Auth/JWT, `/uploads`, PostGIS, TSP, GeoAntiCheat, Recommender, Koin DI, Offline Sync, Web CMS |
| **Хранение токенов и сеть (Android/iOS)** | Plaintext `SharedPreferences`, HTTP cleartext, `test-token`, открытый `/uploads` | `EncryptedSharedPreferences` (AES-256) + iOS Keychain, HTTPS release, JWT + refresh rotation, `/uploads` под JWT+ACL | Закрыты критические векторы OWASP MASVS / ASVS |
| **Офлайн-работа и плавность UI** | Копирование фото на Main-потоке; пересоздание `MapView` по `key(visiblePoints)`; молчаливые заглушки при сбое сети | Копирование медиа вне Main-потока; `MapView` без пересоздания с корректным lifecycle; локальный SQLDelight-кэш + очередь `OfflineSyncManager` | Устранены фризы и потеря данных при пропадании сети |

---

## 2. Доля переиспользуемого кода (KMP Code Sharing)

Замер по исходному коду репозитория (исключая `build/`, `node_modules/`, сгенерированные файлы):

| Модуль / source set | Файлов | Строк кода (LOC) | Доля в мобильном клиенте |
|---|---:|---:|---:|
| `shared/src/commonMain` (`.kt`) | 55 | 15 443 | 85,0% |
| `shared/src/commonMain` (`.sq` SQLDelight) | 1 | 404 | 2,2% |
| **Итого общий код (`commonMain`)** | **56** | **15 847** | **87,3%** |
| `shared/src/androidMain` (`.kt`) | 12 | 1 155 | 6,4% |
| `android/app/src/main` (`.kt` / `.java`) | 2 | 89 | 0,5% |
| **Итого Android-специфичный код** | **14** | **1 244** | **6,9%** |
| `shared/src/iosMain` (`.kt`) | 13 | 914 | 5,0% |
| `iosApp/iosApp` (`.swift`) | 3 | 153 | 0,8% |
| **Итого iOS-специфичный код** | **16** | **1 067** | **5,9%** |
| **Всего мобильный production-код** | **86** | **18 158** | **100,0%** |

Прочие модули проекта:
- `backend/src/main`: 51 `.kt` файл (9 338 LOC) + 3 Flyway `.sql` миграции (496 LOC)
- `backend/src/test`: 12 `.kt` файлов (3 143 LOC)
- `shared/src/commonTest`: 11 `.kt` файлов (2 086 LOC)
- `web-cms/src`: 33 файла `.ts`/`.tsx`/`.css` (6 382 LOC), production-бандл Vite: `252.28 kB` JS (`75.98 kB` gzip) + `12.88 kB` CSS (`3.27 kB` gzip).

---

## 3. Нагрузочный замер latency живого стенда (Ktor + PostgreSQL 16 / PostGIS 3.4)

**Стенд:** CT 122 (`http://192.168.0.103:8080`, Ktor + PostGIS 3.4 + MinIO, 39 POI, 6 подборок).  
**Методика:** 5 прогревочных запросов + 60 рабочих запросов при параллельности `concurrency = 6` (аккаунты `demo_user1` / `demo_admin`).

| Эндпоинт | Успешно / Ошибок | Mean (мс) | p50 (мс) | p95 (мс) | p99 (мс) | RPS |
|---|---:|---:|---:|---:|---:|---:|
| `GET /api/v1/health` | 60 / 0 | 13,2 | 10,1 | 33,9 | 34,9 | 369,2 |
| `GET /api/v1/quests` (JWT, 3 SQL) | 60 / 0 | 30,4 | 20,6 | 75,4 | 81,7 | 179,2 |
| `GET /api/v1/stats` (JWT, 4 SQL) | 60 / 0 | 35,4 | 35,6 | 72,3 | 79,4 | 158,1 |
| `GET /api/v1/points` (JWT, 39 POI) | 60 / 0 | 45,4 | 42,9 | 69,2 | 76,5 | 120,5 |
| `GET /api/v1/feed?lat=51.6659&lon=39.2021&radiusMeters=5000` (PostGIS `ST_DWithin` + `<->` KNN + Hybrid) | 60 / 0 | 41,8 | 38,4 | 85,0 | 91,1 | 134,7 |
| `POST /api/v1/routes/optimize` (12 POI, Held-Karp + NN + 2-opt) | 60 / 0 | 43,3 | 40,9 | 70,9 | 74,9 | 133,1 |
| `GET /api/v1/admin/analytics/overview` (Admin JWT) | 60 / 0 | 34,4 | 31,1 | 72,7 | 83,9 | 155,8 |

Все эндпоинты (включая PostGIS-геопоиск и точный TSP для 12 точек) укладываются в **p95 < 90 мс** при **0% ошибок**.

---

## 4. Бенчмарки алгоритмов (на реальном датасете 39 POI Воронежа)

### 4.1. Оптимизация пешеходного маршрута (TSP, старт: центр Воронежа `51.6659, 39.2021`)

| Набор точек | N | Исходный порядок (м) | Nearest Neighbor (м / мс) | 2-opt (м / мс) | Exact Held-Karp (м / мс) | Сокращение 2-opt vs исх. |
|---|---:|---:|---:|---:|---:|---:|
| Все точки Воронежа | 39 | 74 449,0 | 28 379,6 (0,030 мс) | **26 121,2** (0,370 мс) | — (`N > 14`) | **−64,91%** (−7,96% vs NN) |
| Смешанный тур по городу | 12 | 50 392,1 | 25 263,7 (0,006 мс) | **23 259,4** (0,013 мс) | **23 259,4** (1,951 мс) | **−53,84%** |
| Подборка `architecture` | 12 | 8 479,3 | 3 726,9 (0,007 мс) | **3 534,6** (0,023 мс) | **3 534,6** (6,073 мс) | **−58,31%** |
| Подборка `parks` | 8 | 14 760,4 | 10 624,0 (0,004 мс) | **9 566,1** (0,010 мс) | **9 566,1** (0,125 мс) | **−35,19%** |
| Подборка `memory` | 5 | 21 882,5 | 12 360,5 (0,003 мс) | **10 579,7** (0,006 мс) | **10 579,7** (0,006 мс) | **−51,65%** |
| Подборка `street_art` | 5 | 12 141,1 | 6 837,4 (0,003 мс) | **6 830,3** (0,007 мс) | **6 830,3** (0,007 мс) | **−43,74%** |
| Подборка `music` | 5 | 8 884,3 | 7 830,2 (0,003 мс) | **7 830,2** (0,004 мс) | **7 830,2** (0,005 мс) | **−11,86%** |
| Подборка `literature` | 4 | 2 170,9 | 1 291,0 (0,002 мс) | **1 214,2** (0,004 мс) | **1 214,2** (0,003 мс) | **−44,07%** |

**Вывод:** на всех 6 подборках (`N ≤ 12`) и смешанном туре (`N = 12`) эвристика `2-opt` находит глобально оптимальный маршрут, совпадающий с точным Held-Karp, работая на 2 порядка быстрее (`0,01–0,02 мс` vs `2–6 мс`). На полном графе из 39 POI `2-opt` сокращает дистанцию на **64,91%** за `0,37 мс`.

### 4.2. Гибридный рекомендатель (`Precision@K`, синтетический датасет поверх 39 POI)

Параметры эксперимента (`SyntheticRecommenderEvaluator`): 50 «тёплых» пользователей + 10 «холодных» пользователей, 600 обучающих взаимодействий.

| Стратегия | Overall P@5 | Overall P@10 | Warm P@5 | Warm P@10 | Cold-Start P@5 | Cold-Start P@10 |
|---|---:|---:|---:|---:|---:|---:|
| **Content-Based** (теги + расстояние + рейтинг) | 0,5233 | 0,4033 | 0,4280 | 0,2840 | **1,0000** | **1,0000** |
| **Collaborative Filtering** (User-Based Cosine + shrinkage) | 0,5933 | 0,3867 | 0,6000 | 0,3600 | 0,5600 | 0,5200 |
| **Switching Hybrid** (Content fallback → Hybrid CF) | **0,7167** | **0,4667** | **0,6600** | **0,3600** | **1,0000** | **1,0000** |

**Вывод:** переключающийся гибрид превосходит чистый Content-Based по `Overall P@5` на **+36,9%** (`0,7167` vs `0,5233`) и чистый CF на **+20,8%** (`0,7167` vs `0,5933`), сохраняя идеальный `Cold-Start P@5 = 1,0000` за счёт автоматического fallback при разреженных данных.

---

## 5. Проверка сборок и артефактов

| Артефакт / Набор проверок | Команда / источник | Результат |
|---|---|---|
| `backend` (unit + H2 + PostGIS API suite) | `backend/gradlew test` | **40 / 40 PASSED** (PostGIS-тесты активируются в CI при `TEST_DB_URL`) |
| `shared` (KMP commonTest + Koin DI + Offline Sync) | `./gradlew :shared:testAndroidHostTest` | **32 / 32 PASSED** |
| `android:app` unit tests | `./gradlew :android:app:testDebugUnitTest` | **2 / 2 PASSED** |
| `android:app` Debug APK | `./gradlew :android:app:assembleDebug` | **PASS** (`98,85 МиБ`) |
| `android:app` Release APK (R8 + shrinkResources + lintVital) | `./gradlew :android:app:assembleRelease` | **PASS** (`76,82 МиБ`, −11,3% vs baseline `86,57 МиБ`) |
| `web-cms` (typecheck + Vitest + Vite build) | `npm run typecheck && npm test && npm run build` | **14 / 14 PASSED**, prod bundle `252 kB` |
| Демо-стенд CT 122 (`192.168.0.103:8080` + `:8083`) | Live HTTP API + Web CMS probe | **PASS** (HTTP 200 на API и Web CMS) |
| Android Emulator (`Medium_Phone_API_37.0`) | Live запуск, вход `demo_user1`, Yandex MapKit, переключение вкладок `Map → Quests → Goals → Map` | **PASS** (0 крашей, векторная карта Воронежа + 18 маркеров загружены с новым ключом MapKit) |

---

## 6. Сквозная проверка демо-стенда и Android-клиента (20.12.2026)

1. **Android Emulator (`Medium_Phone_API_37.0`, API 37, headless SwiftShader GPU):**
   - После исправления Koin-биндинга `TokenStore` приложение запускается без крашей (ранее падало на старте с `NoDefinitionFoundException: TokenStore`).
   - Проверен полный пользовательский сценарий против живого стенда CT 122 (`http://192.168.0.103:8080`): экран приветствия → вход (`POST /api/v1/auth/login` → `200 OK`) → экран персонализации (`/api/v1/tags`, `/api/v1/profile/interests`) → главный экран карты (`GET /api/v1/points/visible` → 18 точек).
   - **Yandex MapKit** с новым `MAPKIT_API_KEY` успешно загрузил векторные тайлы Воронежа (`vmap3`), отрисовал маркеры квестов (разделение `ahead`/`visited` по цветам) и корректно пережил переключение вкладок `Map → Quests → Goals → Map` без потери рендера и без фатальных ошибок.
   - *Примечание по `gfxinfo` на эмуляторе:* замер кадров проводился в headless-режиме на программном рендерере `swiftshader_indirect` (без аппаратного GPU), поэтому абсолютные значения p50/p95 кадров на таком эмуляторе не отражают производительность реального устройства; для диссертационного Macrobenchmark рекомендуется снять `gfxinfo` на физическом Android-устройстве или эмуляторе с аппаратным GPU.
2. **Backend + PostGIS + MinIO (CT 122, `192.168.0.103:8080`):**
   - `GET /api/v1/health`, `/api/v1/quests`, `/api/v1/points`, `/api/v1/stats`, `/api/v1/feed` (PostGIS `ST_DWithin` + `<->` KNN), `POST /api/v1/routes/optimize`, `/api/v1/admin/analytics/overview` отвечают `200 OK` (p95 < 90 мс).
3. **Web CMS (CT 122, `192.168.0.103:8083`):**
   - Отвечает `200 OK`, локальный `npm run typecheck`, `npm test` (14/14) и `npm run build` проходят без ошибок.
4. **Открытые внешние хвосты (вне кода):**
   - Публичный HTTPS-домен `https://myvoronez.deartdevops.tech/api/v1/health` дал таймаут при проверке 20.12.2026 (нужна диагностика reverse-proxy/TLS/проброса портов на периметре).
   - Повторный запуск на реальном iOS-симуляторе (macOS) после фикса `TokenStore` и добавления копирования `compose-resources` в `iosApp.xcodeproj` нужно выполнить на Mac или в GitHub Actions `ios.yml`.

