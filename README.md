# Chatik (Android)

Нативный клиент (Kotlin + Jetpack Compose) под Node-чат с заявками и ролями.
Бэк не меняется: куки-сессия (`connect.sid`) + REST `/api/*` + socket.io.

## Сборка
1. `app/build.gradle.kts` -> `BASE_URL` (// FILL). Эмулятор: `http://10.0.2.2:3000/`, прод: `https://домен/`.
2. Android Studio: открыть папку, Sync, Run.
   CLI: `gradle wrapper --gradle-version 8.9 && ./gradlew assembleDebug`
   (apk: `app/build/outputs/apk/debug/app-debug.apk`).

## Что внутри
- вход / регистрация (с кодом = сразу в чат, без кода = заявка)
- чат в реальном времени, список «в сети», автопереподключение
- модеры+: удаление сообщений (долгий тап), заявки, коды, мут
- админы+: бан; главный админ: смена ролей
- сессия переживает перезапуск приложения (cookie jar в SharedPreferences)

## Не вошло
- пуши (нужен Firebase-проект + доработка бэка: хранить FCM-токены и слать при новом сообщении)
- иконка приложения (положи свою в `res/mipmap-*` и добавь `android:icon` в манифест)
