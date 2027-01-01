# Архитектура Sugar Diary

## 1. Платформа и язык

- Платформа: только Android, один модуль `app`.
- Язык: Java 17.
- UI: XML-разметка + ViewBinding + Material Components; Jetpack Compose не используем.
- Навигация: Activity Main, Language, Records, Entry, Settings (других Activity нет). На главном экране — нижняя навигация «Дневник / Записи / Настройки»; гамбургер и экран «Разделы» не нужны.
- Сборка: Gradle, Groovy DSL.
- Android SDK: minSdk 26, compileSdk 36, targetSdk 36.

## 2. Хранение данных

- БД: Room (`androidx.room`) поверх локального SQLite: сущности `EntryEntity` и `AppSettingEntity`, DAO `EntryDao` и `AppSettingDao`, база `DiaryDatabase`; только локально на устройстве, без сервера и аккаунтов.
- Схема БД: версия 1, SQL-схема хранится в `assets/db/v1/` по файлу на таблицу (`01_entries.sql`, `02_app_settings.sql`); при первом создании `DiaryDatabase` выполняет все `.sql`-файлы каталога по порядку имён через собственную обёртку `SupportSQLiteOpenHelper.Factory`. Сущности Room должны соответствовать этим скриптам.
- Экспорт схемы Room отключён (`exportSchema = false`), JSON-файлы Room-схемы в проекте не хранятся. Индекс `entries(timestamp DESC, id ASC)` задан в `01_entries.sql` и в `EntryEntity`.
- Миграции пока не нужны: приложение ещё не устанавливалось на устройства. При будущем изменении схемы поднимать версию БД, добавлять `Migration` и обновлять SQL-схему.
- Шифрование БД: без SQLCipher; защита — шифрование ОС (FBE) + песочница приложения. SQLCipher — возможное усиление позже.
- Безопасность: компоненты не экспортированы (MainActivity экспортирована только как launcher); логов с данными нет; `FLAG_SECURE` в текущей версии не установлен.

## 3. Сеть

- Сеть не используется: приложение полностью офлайн, разрешение `INTERNET` не запрашивается, HTTP-клиенты не подключаются.
