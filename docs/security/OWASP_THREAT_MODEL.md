# Модель угроз и матрица безопасности MyVoronesh (OWASP MASVS / ASVS)

**Проект:** `ksu` (модернизация платформы городских квестов **MyVoronesh**)  
**Область охвата:** KMP-клиенты (Android / iOS), React Web CMS (`web-cms/`), Ktor Backend (`/api/v1`), PostgreSQL + PostGIS, объектное хранилище MinIO/local `/uploads`.  
**Стандарты:** OWASP MASVS v2.1 (Mobile Application Security Verification Standard) и OWASP ASVS v4.0.3 (Application Security Verification Standard, Level 1–2).  
**Дата актуализации:** 20.12.2026.

---

## 1. Архитектура поверхностей атаки и границы доверия

```mermaid
flowchart LR
  subgraph Untrusted["Недоверенная зона (клиенты и сеть)"]
    Android["Android App (KMP + MapKit)"]
    iOS["iOS App (KMP + MapKit)"]
    CMS["React Web CMS (Browser)"]
  end

  subgraph Edge["Граница доверия (TLS / Reverse Proxy)"]
    Proxy["HTTPS / TLS 1.2+ Termination"]
  end

  subgraph BackendZone["Доверенная зона сервера"]
    Ktor["Ktor Server (/api/v1, JWT + RBAC, StatusPages)"]
    PG["PostgreSQL 16 + PostGIS 3.4"]
    MinIO["MinIO / Local ObjectStorage (внутренняя сеть)"]
  end

  Android -->|"HTTPS + Bearer JWT"| Proxy
  iOS -->|"HTTPS + Bearer JWT"| Proxy
  CMS -->|"HTTPS + Admin Bearer JWT"| Proxy
  Proxy --> Ktor
  Ktor -->|"HikariCP + Prepared Statements"| PG
  Ktor -->|"ACL-checked stream (/uploads)"| MinIO
```

### Основные активы, подлежащие защите
1. **Учётные данные и сессии пользователей/администраторов** (`users.password_hash`, access JWT, refresh-токены в `user_sessions`, одноразовые токены сброса пароля `password_reset_tokens`).
2. **Персональные пользовательские медиафайлы** (`user_photos` с флагом `is_public`, аватары) и защищённое хранилище `/uploads`.
3. **Целостность геопрогресса и лидерборда** (`user_point_progress`, `user_quest_progress`, `geo_anomalies`, `achievements`).
4. **Контент и пространственные данные** (`poi` с `geography(Point, 4326)`, `collections`, `tags`, `poi_views`).
5. **Секреты инфраструктуры и внешних SDK** (`JWT_SECRET`, `DB_PASSWORD`, `S3_SECRET_KEY`, `MAPKIT_API_KEY`).

---

## 2. Анализ угроз по модели STRIDE

| Категория STRIDE | Угроза в исходном `MyVoronesh` («до») | Потенциальный ущерб | Реализованные контрмеры («стало») |
|---|---|---|---|
| **S — Spoofing** (Подмена личности) | Авторизация принимала строку `test-token-<UUID>` и неподписанный Base64 JSON без проверки криптографической подписи (`Security.kt`). | Полный захват любого аккаунта подбором или подменой UUID. | Подписанный HMAC-SHA256 JWT (`ktor-server-auth-jwt`, `iss`/`aud`/`sub`/`exp`/`jti`), короткий TTL access-токена (15 мин), ротируемый refresh-токен (256-bit `SecureRandom`, в БД хранится только SHA-256 хэш), немедленная очистка кеша `BearerAuthProvider` в Ktor Client при logout/смене аккаунта. |
| **T — Tampering** (Подмена данных / GPS-спуфинг) | Нет серверной геопроверки чекинов; ручной `visited/toggle` без контроля скорости; `user_sessions.expires_at` имел MySQL `ON UPDATE current_timestamp()`. | Накрутка лидерборда и достижений фиктивным GPS; неконтролируемое продление сессий. | Серверный `GeoAntiCheat`: проверка радиуса с учётом `accuracyMeters`, модель правдоподобности скорости перемещения между последовательными визитами (включая офлайн-чекины с `clientRecordedAt`), запись в `geo_anomalies` + HTTP `422`. Миграция на PostgreSQL без `ON UPDATE` на `expires_at`. |
| **R — Repudiation** (Отказ от авторства) | Отсутствие журнала аномалий, audit-событий и IP/UA сессий. | Невозможность расследовать спуфинг и несанкционированный вход. | Таблица `geo_anomalies` с координатами, скоростью и `created_at` (видна в админ-дашборде Web CMS); `user_sessions` хранит `device_info`, `ip_address`, `revoked_at`; структурированное логирование `CallLogging` и `GeoAntiCheat`. |
| **I — Information Disclosure** (Утечка данных) | `/uploads` раздавался через `staticFiles` без авторизации и проверки `is_public`; в git лежали ПДн, личные фото, пароль БД и ключ MapKit; в Android — cleartext HTTP, `BODY`-логи в release, `SharedPreferences` в открытом виде. | Доступ к приватным фото любого пользователя; утечка токенов из памяти/логов/бэкапов/сети. | `/uploads/{path...}` закрыт JWT + проверкой `ownerUserId`/`is_public`/`ADMIN` + whitelist категорий; git очищен (`git filter-repo`), секреты вынесены в env/`local.properties`; Android release: `cleartextTrafficPermitted="false"`, логи только при `BuildConfig.DEBUG`, `EncryptedSharedPreferences` (AES-256-GCM/SIV) исключён из бэкапов; iOS Keychain `AfterFirstUnlockThisDeviceOnly`; MinIO не опубликован наружу. |
| **D — Denial of Service** (Отказ в обслуживании) | Multipart-загрузки буферизовали файл целиком через `readBytes()` без лимита размера; N+1 запросы в `/quests` (8 SQL) и `/stats` (9 SQL). | Исчерпание heap-памяти (OOM) одним большим запросом; деградация БД. | Потоковая загрузка (`streamImageToTempFile` с жёстким лимитом 10 МБ для фото / 5 МБ для аватара + проверка magic bytes JPEG/PNG/GIF/WebP); пул соединений HikariCP; пакетные `GROUP BY` запросы (`<=3` SQL для `/quests`, `<=4` SQL для `/stats`); PostGIS GIST-индекс `idx_poi_location_gist`. |
| **E — Elevation of Privilege** (Повышение привилегий) | Отсутствие ролей в БД и Ktor-роутинге; `userId` интерполировался в пути файловой системы без UUID-валидации. | Несанкционированное редактирование контента; Path Traversal (`../`, `%2e%2e`). | RBAC (`USER`, `ADMIN`) через `requireRole(UserRoles.ADMIN)` на всех `/api/v1/admin/**`; Web CMS блокирует вход пользователей без роли `ADMIN`; строгая валидация UUID/slug (`Validation.kt`) и каноническая проверка пути `resolveSafePath()` + проверка сырого URI на `..`, `%2e`, `\\`. |

---

## 3. Матрица соответствия OWASP MASVS (Mobile Clients: Android & iOS)

| ID стандарта | Требование OWASP MASVS v2 | Состояние «до» (MyVoronesh) | Состояние «стало» (ksu KMP) | Артефакты и тесты верификации |
|---|---|---|---|---|
| **MASVS-STORAGE-1** | Чувствительные данные хранятся в защищённом системном хранилище | **FAIL:** plaintext `SharedPreferences` (`TokenManager.kt`) | **PASS:** Android `EncryptedSharedPreferences` (`MasterKey` AES256-GCM + AES256-SIV); iOS Keychain `kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly` | `SecureStorage.android.kt`, `SecureStorage.ios.kt`, `KoinDiGraphTest.kt` |
| **MASVS-STORAGE-2** | Исключение секретов из облачных бэкапов и логов | **FAIL:** `allowBackup="true"` без правил исключения; `HttpLoggingInterceptor.Level.BODY` всегда включён | **PASS:** `myvoronesh_secure_prefs.xml` исключён в `backup_rules.xml` и `data_extraction_rules.xml`; Ktor `Logging` включён только при `environment.isDebug` | `backup_rules.xml`, `data_extraction_rules.xml`, `ApiClient.kt` |
| **MASVS-CRYPTO-1 / 2** | Современные криптографические примитивы | **FAIL:** отсутствие шифрования на клиенте | **PASS:** AES-256-GCM/SIV через AndroidX Security / Tink и Apple Security Framework | `SecureStorage.android.kt`, `SecureStorage.ios.kt` |
| **MASVS-AUTH-1 / 2** | Безопасная сессия, обновление и отзыв токенов | **FAIL:** фиктивный `test-token`, нет refresh/logout | **PASS:** Bearer JWT + автоматический refresh с `Mutex`; офлайн-безопасный refresh (IOException/5xx не сбрасывают сессию); сброс кеша `BearerAuthProvider` при logout/смене аккаунта | `ApiClient.kt`, `TokenManager.kt`, `OfflineAuthRefreshTest.kt` (5 тестов) |
| **MASVS-NETWORK-1** | Защищённый транспорт (HTTPS/TLS) | **FAIL:** `http://10.0.2.2:8080/`, `usesCleartextTraffic="true"` | **PASS:** в release `usesCleartextTraffic="false"` и `cleartextTrafficPermitted="false"`; в debug cleartext разрешён точечно только для `localhost`/`10.0.2.2`/LAN-стенда | `AndroidManifest.xml`, `main/res/xml/network_security_config.xml`, `debug/res/xml/network_security_config.xml` |
| **MASVS-PLATFORM-1 / 2** | Минимальные разрешения, безопасные `FileProvider` и Web/SDK-ключи | **FAIL:** захардкоженный `MAPKIT_API_KEY` в `MainActivity.kt` | **PASS:** ключ MapKit вынесен в `local.properties` / `BuildConfig` / `Info.plist` (с защитой от нераскрытых `$(...)`); `FileProvider` `exported="false"` | `android/app/build.gradle.kts`, `AndroidManifest.xml`, `AppEnvironment.ios.kt` |
| **MASVS-CODE-2 / 4** | Оптимизация, минификация и отсутствие отладочных артефактов в release | **FAIL:** `isMinifyEnabled = false` (APK 86,57 МиБ), APK закоммичены в git | **PASS:** R8 (`isMinifyEnabled = true`, `isShrinkResources = true`) с правилами для `kotlinx.serialization`, Ktor, Koin, MapKit; APK исключены из git | `android/app/build.gradle.kts`, `proguard-rules.pro` |

---

## 4. Матрица соответствия OWASP ASVS (Backend API & Web CMS)

| ID стандарта | Требование OWASP ASVS v4.0.3 | Состояние «до» | Состояние «стало» | Артефакты и тесты верификации |
|---|---|---|---|---|
| **ASVS V2.1 / V2.4** | Стойкое хранение паролей | BCrypt, но допускались слабые пути обхода | BCrypt (соль по умолчанию) + валидация длины пароля (`>=6`), сброс пароля через одноразовые TTL-токены (`SHA-256` хэш в `password_reset_tokens`) | `AuthRoutes.kt`, `PasswordResetRepository.kt`, `AuthAndSecurityTest.kt` |
| **ASVS V3.2 / V3.3 / V3.5** | Генерация, проверка и отзыв токенов сессии | **FAIL:** `test-token-<UUID>`, неподписанный Base64, нет logout/revocation | **PASS:** HMAC-SHA256 JWT (`iss`, `aud`, `exp`, `jti`), 256-bit refresh-токен в `user_sessions` (хранится SHA-256 хэш), ротация с немедленным отзывом предыдущего токена | `Security.kt`, `SessionRepository.kt`, `AuthAndSecurityTest.kt`, `PostgisIntegrationApiTest.kt` |
| **ASVS V4.1 / V4.2** | Контроль доступа и предотвращение IDOR | **FAIL:** ручной парсинг `Authorization` в 5 файлах, нет ролей, открытый `/uploads` | **PASS:** единый `authenticate("auth-jwt")`, плагин `requireRole(UserRoles.ADMIN)`, проверка владельца/`is_public`/`ADMIN` на `/uploads/{path...}` и удалении фото | `Routing.kt`, `Security.kt`, `UploadRoutes.kt`, `AdminRoutesTest.kt`, `UploadsAndPhotoSecurityTest.kt` |
| **ASVS V5.1 / V5.2 / V5.3** | Валидация входных данных и защита от SQLi | Невалидируемые ID и строки | Параметризованные запросы Exposed + `PreparedStatement` для PostGIS (`ST_MakePoint(?, ?)`), строгий `Validation.kt` (UUID, slug, координаты, рейтинг 1..5, `clientRecordedAt` bounds) | `Validation.kt`, `RecommenderRepository.kt`, `PointRepository.kt` |
| **ASVS V7.4** | Безопасная обработка ошибок | Утечка стектрейсов | Единый `StatusPages` (`ApiExceptions.kt`): детерминированные JSON-ответы `400/401/403/404/409/413/422`, скрытие внутренних деталей на `500` | `ApiExceptions.kt` |
| **ASVS V12.1 / V12.3 / V12.5** | Безопасная загрузка и отдача файлов | **FAIL:** `readBytes()` без лимита, нет проверки MIME/magic bytes, `staticFiles` | **PASS:** потоковая запись с лимитом (5/10 МБ), проверка расширения + Content-Type + magic bytes (JPEG/PNG/GIF/WebP), защита от Path Traversal (`resolveSafePath` + raw URI check) | `Validation.kt`, `UploadRoutes.kt`, `UploadsAndPhotoSecurityTest.kt`, `ObjectStorageTest.kt` |
| **ASVS V14.2 / V14.5** | Конфигурация CORS, заголовки и секреты | **FAIL:** захардкоженные пароли, открытый CORS | **PASS:** секреты через env (`JWT_SECRET`, `DB_PASSWORD`, `S3_SECRET_KEY`), настраиваемый `CORS_ALLOWED_ORIGINS`, `Cache-Control: private` для защищённых медиа | `AppConfig.kt`, `Application.kt`, `.env.example` |

---

## 5. Остаточные риски и рекомендации для эксплуатации (Production Hardening)

1. **TLS на публичном домене (`https://myvoronez.deartdevops.tech/`):** в ходе проверки от 20.12.2026 локальный стенд CT 122 (`http://192.168.0.103:8080` и `:8083`) полностью работоспособен, тогда как публичный HTTPS-эндпоинт дал таймаут (необходима проверка reverse-proxy / проброса портов / сертификата на периметре).
2. **Ротация скомпрометированного ключа Yandex MapKit:** новый ключ установлен локально в `android/local.properties`; необходимо убедиться, что старый ключ из истории курсового проекта отозван в кабинете разработчика Яндекса, а новый ключ добавлен в GitHub Actions Secrets (`MAPKIT_API_KEY`), iOS build settings и `web-cms/.env`.
3. **Rate limiting на `/api/v1/auth/*`:** рекомендуется добавить ограничение частоты запросов (`limit_req` в Nginx/Caddy или Ktor `RateLimit` plugin) на `/auth/login`, `/auth/register`, `/auth/forgot-password` для защиты от перебора паролей.
4. **Сертификатный pinning (опционально MASVS-NETWORK-2):** после стабилизации продового домена и цепочки CA возможно включение `<pin-set>` в `network_security_config.xml` (Android) и `NSURLSession` delegate (iOS).
5. **Подпись release APK:** в CI/CD (`cd.yml`) поддержана автоматическая подпись release APK при добавлении секретов `ANDROID_KEYSTORE_*`; до их настройки выпускается `app-release-unsigned.apk`.
