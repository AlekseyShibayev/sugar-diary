# Архитектура Sugar Diary

## 1. Платформа и язык

- Платформа: только Android, один модуль `app`.
- Язык: Java 17.
- UI: XML-разметка + ViewBinding + Material Components; Jetpack Compose не используем.
- Навигация: несколько Activity (Main, Add, Settings, Report).
- Сборка: Gradle, Groovy DSL.
- Android SDK: minSdk 26, compileSdk 36, targetSdk 36.

## 2. Хранение данных

- БД: Room поверх SQLite, только локально на устройстве; без сервера и аккаунтов.
- Автобэкап Android отключён (`allowBackup=false`).
- Шифрование БД: без SQLCipher; защита — шифрование ОС (FBE) + песочница приложения. SQLCipher — возможное усиление позже.
- Безопасность: `FLAG_SECURE`; компоненты не экспортированы; без логов с данными.

## 3. Сеть

- Сеть не используется: приложение полностью офлайн, разрешение `INTERNET` не запрашивается, HTTP-клиенты не подключаются.
