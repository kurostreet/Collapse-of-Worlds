# Сборка Android

Для подготовки сборки Collapse of Worlds требуются исходники Android-клиента, совместимые нативные библиотеки и игровые данные. Публикация файлов движка и ресурсов зависит от условий их лицензий.

## Инструменты для версии 0.61.0

| Инструмент | Версия |
|---|---|
| Java | 21 |
| Android SDK | API 36 |
| Android Build Tools | 36.0.0 |
| Gradle | 8.11.1 |
| bundletool | 1.18.3 |

В полном Android-проекте задача Gradle `bundleRelease` собирает пакет AAB. Для проверки используйте команду `bundletool validate --bundle=/path/to/app-release.aab`.

В Android-сборке для Google Play проверяются целевой API 36 и выравнивание нативных библиотек ARM64 на 16 КиБ.
