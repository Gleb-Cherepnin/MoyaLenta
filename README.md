<div align="center">

# Моя лента

**Только новые видео с твоих YouTube-подписок. Посмотрел, и видео исчезло.**

![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-FFB454?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack-Compose-4285F4?logo=jetpackcompose&logoColor=white)
![Версия 1.1.2](https://img.shields.io/badge/версия-1.1.2-2EA44F)

### [⬇️ Скачать APK](release/MoyaLenta-1.1.2.apk)

<img src="docs/images/feed.png" width="250" alt="Лента новых видео">&nbsp;
<img src="docs/images/history.png" width="250" alt="История просмотренного">&nbsp;
<img src="docs/images/login.png" width="250" alt="Экран входа">

<sub>Видео и каналы на скриншотах вымышленные.</sub>

</div>

## Что умеет

- 📺 **Лента без алгоритмов.** Только новые видео каналов, на которые ты подписан, по порядку выхода.
- ✅ **Посмотрел, и видео исчезло.** Открой его в YouTube, нажми «Просмотрел» или смахни карточку.
- ↩️ **Можно передумать.** Отметку легко отменить, а вся история хранится с поиском.
- 📌 **Каналы под контролем.** Закрепляй важные, скрывай лишние, фильтруй ленту по одному каналу.
- 🩳 **Без Shorts.** Короткие видео до 3 минут скрываются одним переключателем.
- 🔔 **Уведомления о новом.** Фоновое обновление с выбором интервала.
- 📴 **Работает без интернета.** Загруженная лента остаётся на телефоне.
- 💾 **Копия данных.** Экспорт и импорт просмотренного и настроек одним файлом.
- 🔒 **Без своего сервера, рекламы и аналитики.**

## Установка

1. Открой на телефоне [файл APK](release/MoyaLenta-1.1.2.apk) и нажми кнопку скачивания. Нужен Android 8.0 или новее.
2. Открой скачанный файл. Android попросит разрешить установку из этого источника.
3. Подключи YouTube одним из способов ниже.

### Войти через Google

Нажми «Войти через Google», выбери аккаунт и разреши просмотр данных YouTube. Доступ только на чтение,
пароль приложение не видит.

> [!NOTE]
> Вход заработает, когда автор зарегистрирует приложение в Google Cloud. До этого появится ошибка,
> и подключиться можно своим ключом. После регистрации Google может предупредить, что приложение не проверено:
> «Дополнительные настройки», затем «Перейти в приложение».

### Подключить свой ключ

1. Включи [YouTube Data API v3](https://console.cloud.google.com/apis/library/youtube.googleapis.com) в своём проекте
   Google Cloud. Это бесплатно.
2. Создай ключ в разделе [Credentials](https://console.cloud.google.com/apis/credentials) и ограничь его этим API.
3. Открой список подписок в [настройках конфиденциальности YouTube](https://www.youtube.com/account_privacy).
4. В приложении нажми «Подключить свой ключ YouTube API», введи ключ и @ник своего канала.

Ключ личный: не публикуй его и никому не передавай.

### Обновление

Новая версия ставится поверх старой, данные сохраняются.

## Технологии

Kotlin, Jetpack Compose и Material 3, Hilt, Room, DataStore, WorkManager, Retrofit и OkHttp, Coil.
Тесты на JUnit и Robolectric, проверки ktlint, detekt и Android Lint.
Решения и устройство проекта описаны в [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

# Для разработчика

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
4. Замени APK в папке `release/` и ссылки на него в этом файле.

Обновление должно быть подписано тем же ключом и иметь больший `versionCode`.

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

Шрифты Unbounded и Golos Text
распространяются по лицензии OFL, тексты лежат в [docs/licenses](docs/licenses).

Приложение использует YouTube API Services и не связано с YouTube или Google.
