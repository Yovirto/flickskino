# KinoKino

Нативное Android-приложение (package `io.github.yovirto.kinokino`) для поиска фильмов и сериалов через публичный suggest-API Кинопоиска и просмотра страницы тайтла на зеркале `https://fixtyflux.cfd/` внутри встроенного движка **GeckoView** с забандленным блокировщиком рекламы **uBlock Origin**.

## Архитектура

- **Язык и UI**: Kotlin, Jetpack Compose, Material Design 3 (тёмная палитра по умолчанию: фон `#111111`, акцент `#FF3B30`, текст `#EEEEEE`).
- **Навигация**: Navigation Compose (`search` → `player/{kpId}?type=...&title=...&year=...&rating=...&poster=...`, `watchlist` → `player/...`, а также `about` и debug-экран `diagnostics`).
- **Планирую посмотреть**: локальный список избранных тайтлов. Кнопка-закладка есть на карточках результатов поиска и в шапке плеера; экран списка открывается по иконке закладки со счётчиком в шапке поиска. Хранение — `SharedPreferences` (`watchlist`) + JSON через `kotlinx.serialization`, без обращения к сети.
- **Зависимости**: ручной `AppContainer` в `KinoKinoApplication` без DI-фреймворков.
- **Сеть**: OkHttp 4.x (`timeout 20s`, 3 ретрая с exponential backoff `1s/2s/4s` для `IOException`/`429`/`5xx`, мгновенный отказ на `404`), парсинг через `kotlinx.serialization` (`ignoreUnknownKeys = true`).
  - `KinopoiskSuggestApi` — поиск тайтлов, определение типа (`movie` / `series`) и нормализация постеров (`avatars.mds.yandex.net/.../orig`).
  - `MirrorUrlBuilder` — формирование URL зеркала: `https://fixtyflux.cfd/film/<id>/` для фильмов и `https://fixtyflux.cfd/series/<id>/` для сериалов, с одной автоматической переподстановкой типа при ошибке загрузки.
- **Изображения**: Coil 3 + `coil-network-okhttp`.
- **Плеер**: `GeckoView` + `GeckoRuntime` (строгая защита от отслеживания `EtpLevel.STRICT`, поддержка полноэкранного режима и автозапуска медиа, цепочка «Назад»: fullscreen → `goBack` → выход к поиску).

## Планирую посмотреть

- Нажмите на иконку закладки на карточке фильма или сериала в результатах поиска либо в шапке плеера — тайтл добавится в список «Планирую посмотреть» (повторное нажатие убирает его).
- Список открывается по иконке закладки со счётчиком в шапке экрана поиска. Из списка можно сразу открыть тайтл в плеере или удалить его той же кнопкой-закладкой.
- Список хранится локально в `SharedPreferences` (`watchlist`) в виде JSON (`kotlinx.serialization`), переживает перезапуск приложения и не требует сети. Порядок — сначала недавно добавленные.

## Сборка

### Локально

```bash
# Восстановить debug-ключ из репозитория (нужен для подписи debug-сборок)
base64 -d debug.keystore.base64 > debug.keystore

# Опционально: скачать подписанный XPI uBlock Origin в app/src/main/assets/ublock_origin.xpi
bash tools/update-ublock.sh

# Собрать debug APK и прогнать юнит-тесты
./gradlew assembleDebug testDebugUnitTest
```

В PowerShell ключ восстанавливается так:

```powershell
[IO.File]::WriteAllBytes("debug.keystore", [Convert]::FromBase64String((Get-Content -Raw debug.keystore.base64)))
```

`debug.keystore.base64` — публичный debug-ключ (alias `androiddebugkey`, пароли `android`), одинаковый для локальных и CI-сборок, поэтому debug-APK можно обновлять поверх предыдущих. Сам `debug.keystore` в git не хранится.

Если файл `app/src/main/assets/ublock_origin.xpi` отсутствует, приложение всё равно соберётся и запустится, а при старте покажет однократное уведомление «Реклама не заблокирована».

### CI (GitHub Actions)

Workflow `.github/workflows/android.yml` запускается на `push` в `main`, на `push` тегов `v*` и вручную через `workflow_dispatch`:
1. Восстанавливает `debug.keystore` из `debug.keystore.base64`.
2. Загружает подписанный `.firefox.signed.xpi` закреплённой версии uBlock Origin через `bash tools/update-ublock.sh`.
3. Собирает split-APK по ABI (`arm64-v8a`, `armeabi-v7a`, `x86_64`, без universal APK) и прогоняет `testDebugUnitTest`.
   - Если заданы секреты `RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD` — выполняется `assembleRelease` с подписью release-ключом (alias ключа в keystore должен быть `upload`).
   - Иначе собирается debug-вариант, подписанный стабильным `debug.keystore` из репозитория.
4. Публикует APK как артефакт `KinoKino-<build_type>-apks`.
5. При запуске по тегу `v*` (или если вручную указан `release_tag`) создаёт или дополняет GitHub Release и прикрепляет к нему все split-APK.

### Релиз

```bash
git tag v1.2.0
git push origin v1.2.0
```

После этого workflow создаст GitHub Release `v1.2.0` с APK для каждой архитектуры. Для подписанных release-APK добавьте в **Settings → Secrets and variables → Actions** секреты `RELEASE_KEYSTORE_BASE64` (base64 от keystore), `STORE_PASSWORD` и `KEY_PASSWORD`. Без них релизы собираются как debug-APK со стабильной подписью.

## Обновление uBlock Origin

Скрипт `tools/update-ublock.sh` скачивает заранее заданную версию XPI из GitHub Releases репозитория `gorhill/uBlock` (`uBlock0_<version>.firefox.signed.xpi`) и сохраняет её в `app/src/main/assets/ublock_origin.xpi`.
- Версия закреплена в скрипте (`UBLOCK_VERSION`, сейчас `1.78.2`), чтобы сборки были воспроизводимыми; переопределить можно через `UBLOCK_VERSION=... bash tools/update-ublock.sh` или `bash tools/update-ublock.sh --force --version=...`.
- По умолчанию пропускает загрузку, если файл уже существует (передайте `--force` для принудительного обновления).
- При отсутствии сети или ошибке загрузки скрипт выводит предупреждение и завершается с кодом `0`, не ломая сборку.

На экране **Диагностика** (доступен только в debug-сборке по иконке жучка в верхнем правом углу) отображаются версия GeckoView, наличие `ublock_origin.xpi` и список установленных WebExtensions с их статусом `enabled`.

## Юридическое замечание

Приложение воспроизводит только тот контент, который пользователь может открыть самостоятельно в обычном браузере. Механизмы DRM не обходятся. Вся ответственность за выбор и просмотр контента лежит исключительно на пользователе.

Встроенный блокировщик uBlock Origin распространяется по лицензии **GNU GPLv3** (автор Raymond Hill / gorhill).
