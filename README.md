# Моя лента

Android-приложение, которое показывает новые видео с YouTube-подписок. Посмотрел видео, и оно исчезает из ленты.
Без своего сервера, рекламы и аналитики.

## Установка

1. Скопируй APK на телефон (Android 8.0 и новее) и открой. Android попросит разрешить установку из этого источника.
2. Нажми «Войти через Google», выбери аккаунт и разреши просмотр данных YouTube. Google предупредит, что приложение
   не проверено: «Дополнительные настройки», затем «Перейти в приложение».

Запасной способ: «Подключить свой ключ YouTube API». Нужны ключ и @ник канала, инструкция есть на том же экране,
а список подписок должен быть открыт в [настройках конфиденциальности](https://www.youtube.com/account_privacy).

Новая версия ставится поверх старой, данные сохраняются. Для этого она должна быть подписана тем же ключом
и иметь больший `versionCode`.

## Вход через Google: настройка для владельца

Делается один раз в [Google Cloud](https://console.cloud.google.com/auth/overview), в проекте с включённым
YouTube Data API v3. Секрета в приложении нет: Google узнаёт его по имени пакета и подписи.

1. **Branding**: название приложения и почта для связи.
2. **Audience**: тип External, затем Publish app, чтобы статус стал In production. В статусе Testing войти могут
   только вручную добавленные люди, а доступ у них сгорает через 7 дней.
3. **Data Access**: добавь `https://www.googleapis.com/auth/youtube.readonly`.
4. **Clients**: создай клиент типа Android с пакетом `app.moyalenta` и SHA-1 ключа подписи. Для debug нужен
   второй клиент: пакет `app.moyalenta.debug` и SHA-1 из `~/.android/debug.keystore`.

Без проверки Google в приложение могут войти не больше 100 человек за всё время проекта.

## Сборка

Нужны JDK 21 и Android SDK с платформой 37.2. Путь к SDK указывается в `local.properties`.

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home

./gradlew assembleDebug                                      # debug, ставится рядом с release
./gradlew testDebugUnitTest ktlintCheck detekt lintDebug     # все проверки
./gradlew connectedDebugAndroidTest                          # тесты на устройстве
./gradlew assembleRelease                                    # app/build.nosync/outputs/apk/release/
```

Папки сборки называются `*.nosync`, чтобы iCloud не синхронизировал их, если проект лежит на Рабочем столе.

## Выпуск новой версии

1. Увеличь `versionCode` и `versionName` в `app/build.gradle.kts`.
2. Если менялась схема базы: подними версию в `AppDatabase`, добавь `Migration` и случай в `MigrationTest`.
3. Прогони проверки и собери release.

## Подпись

Ключ подписи хранится вне репозитория. `local.properties` указывает на файл с параметрами:

```properties
signing.properties=/путь/к/keystore.properties
```

В `keystore.properties` лежат `storeFile`, `keyAlias` и `password`. **Сделай резервную копию обоих файлов.**
Без них нельзя выпустить обновление, которое встанет поверх установленного приложения.

## Безопасность

- Ключ API шифруется AES-256-GCM, ключ шифрования не покидает Android Keystore.
- Ключ API не попадает в экспорт, логи и системный бэкап. Он уходит только в Google, в заголовке запроса.
- Токен Google живёт около часа, приложение его не сохраняет. Доступ только на чтение, пароль видит только Google.
- В Google Cloud ограничь ключ одним YouTube Data API v3. Дополнительно его можно привязать к приложению:
  приложение передаёт свой пакет `app.moyalenta` и SHA-1 подписи. SHA-1 покажет команда
  `apksigner verify --print-certs app-release.apk`.

## Ограничения

- Лимит YouTube: 10 000 единиц в день на проект. При входе через Google он общий на всех, со своим ключом личный. Одно обновление стоит примерно одну единицу на канал.
- Android может сдвигать фоновое обновление ради экономии батареи.
- Анонсы и запланированные эфиры появляются в ленте после выхода.
- Если YouTube больше не отдаёт видео, оно пропадает из истории, но остаётся отмеченным как просмотренное.

Архитектура описана в [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md). Шрифты Unbounded и Golos Text
распространяются по лицензии OFL, тексты лежат в [docs/licenses](docs/licenses).

Приложение использует YouTube API Services и не связано с YouTube или Google.
