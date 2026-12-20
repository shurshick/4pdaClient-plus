# Сборка ForPDA

## Требования

- JDK 17.
- Android SDK Platform 35 и Build Tools 34.0.0.
- Android Studio или командная строка.
- Доступ к Maven Central, Google Maven и JitPack для получения зависимостей.

Gradle Wrapper поставляется вместе с проектом. Используются Gradle 8.9, Android Gradle Plugin 8.7.3 и Kotlin 1.9.25.

## Получение исходников

```bash
git clone --branch modernization https://github.com/shurshick/4pdaClient-plus.git
cd 4pdaClient-plus
```

Откройте корень проекта в Android Studio. Для сборки из консоли настройте `JAVA_HOME` и `ANDROID_HOME` либо укажите путь к Android SDK в локальном файле `local.properties`.

## Сборка и проверки

В терминале Windows (PowerShell):

```powershell
.\gradlew.bat :app:assembleRelDebug
.\gradlew.bat testDebugUnitTest :app:testRelDebugUnitTest
.\gradlew.bat :app:lintRelRelease lintDebug
```

В Linux и macOS используйте `bash ./gradlew` с теми же задачами.

Debug APK находится в `app/build/outputs/apk/rel/debug/app-debug.apk`. Отчёты Lint и тестов находятся в каталогах `build/reports` соответствующих модулей.

Те же проверки выполняются в [GitHub Actions](https://github.com/shurshick/4pdaClient-plus/actions/workflows/android.yml), где debug APK доступен как артефакт `ForPDA-debug`.

## Подписанная сборка

Для публикации используется вариант `relRelease`. В корне проекта создайте локальный `keystore.properties` со своими параметрами подписи.

```properties
RELEASE_STORE_FILE=app/fork-release.p12
RELEASE_STORE_PASSWORD=<пароль хранилища>
RELEASE_KEY_ALIAS=<псевдоним ключа>
RELEASE_KEY_PASSWORD=<пароль ключа>
```

Путь к хранилищу задаётся относительно корня проекта. Эти же параметры можно задать переменными окружения. Ключ и пароли должны храниться локально. Для обновлений уже выпущенного APK необходим тот же ключ подписи. При самостоятельной сборке с другим ключом Android не сможет обновить существующую публичную версию форка.

```powershell
.\gradlew.bat :app:assembleRelRelease
```

Результат — `app/build/outputs/apk/rel/release/ForPDA_<версия>-release.apk`.

## Публикация очередной версии

1. Обновите `appVersionName` и `appVersionCode` в `app/build.gradle`.
2. Добавьте запись в `CHANGELOG.md`, выполните тесты и Lint.
3. Соберите подписанный APK и проверьте его подпись через `apksigner verify`. Проверьте обновление поверх предыдущего релиза.
4. Создайте GitHub Release с тегом `v<версия>`, приложите APK и контрольную сумму SHA-256.
5. После публикации APK обновите запись `versions` в корневом `updateinfo.json`. Укажите `name: release`, `ver`, `versionCode`, `info` и прямую ссылку `apk` на опубликованный файл. Приложение использует этот файл для проверки обновлений.

Схемы Room для баз форума и QMS хранятся вместе с исходниками. При изменениях структуры базы обновляйте схемы и учитывайте миграции существующих данных.
