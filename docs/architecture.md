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
- Схема БД: версия 1, SQL-схема хранится в `assets/db/schema_v1.sql` и выполняется при первом создании БД; сущности Room должны соответствовать ей, а экспорт схемы лежит в `app/schemas/`. Миграции не нужны, приложение ещё не устанавливалось на устройства; индекс `entries(timestamp DESC, id ASC)` задан в `schema_v1.sql` и в `EntryEntity`.
- Шифрование БД: без SQLCipher; защита — шифрование ОС (FBE) + песочница приложения. SQLCipher — возможное усиление позже.
- Безопасность: компоненты не экспортированы (MainActivity экспортирована только как launcher); логов с данными нет; `FLAG_SECURE` в текущей версии не установлен.

## 3. Сеть

- Сеть не используется: приложение полностью офлайн, разрешение `INTERNET` не запрашивается, HTTP-клиенты не подключаются.
