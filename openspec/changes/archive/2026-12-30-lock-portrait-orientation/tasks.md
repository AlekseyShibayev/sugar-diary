# Tasks

## 1. Реализация

- [x] 1.1 Добавить `android:screenOrientation="portrait"` всем Activity в `app/src/main/AndroidManifest.xml`; проверить, что все пять Activity содержат атрибут
- [x] 1.2 Добавить заметку о вертикальной ориентации в `docs/features/product.md`; проверить, что заметка присутствует

## 2. Проверка

- [x] 2.1 Добавить тест в `ResourceContractTest`, проверяющий `screenOrientation="portrait"` у каждой Activity; запустить `./gradlew test` и убедиться, что тест проходит
- [x] 2.2 Проверить сборку `./gradlew assembleDebug` и валидность OpenSpec `openspec validate lock-portrait-orientation --strict`

## Workflow follow-up

- Заархивировать изменение после проверки.
