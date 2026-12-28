# Архитектура Sugar Diary

## 1. Платформа и язык

- Платформа: только Android, один модуль `app`.
- Язык: Java 17.
- UI: XML-разметка + ViewBinding + Material Components; Jetpack Compose не используем.
- Навигация: Activity Main, Language, Sections, Records, Entry, Settings (других Activity нет).
- Сборка: Gradle, Groovy DSL.
- Android SDK: minSdk 26, compileSdk 36, targetSdk 36.

## 2. Хранение данных

- БД: SQLite через `SQLiteOpenHelper`, текущую схему `assets/db/schema_v1.sql` и отдельные миграции `assets/db/migration_v*.sql`, только локально на устройстве; без сервера и аккаунтов.
- Шифрование БД: без SQLCipher; защита — шифрование ОС (FBE) + песочница приложения. SQLCipher — возможное усиление позже.
- Безопасность: компоненты не экспортированы (MainActivity экспортирована только как launcher); логов с данными нет; `FLAG_SECURE` в текущей версии не установлен.

## 3. Сеть

- Сеть не используется: приложение полностью офлайн, разрешение `INTERNET` не запрашивается, HTTP-клиенты не подключаются.
