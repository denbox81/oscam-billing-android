OSCam Billing — Android WebView

Адрес панели: http://45.12.214.115:998/login.php

Как получить APK:
1. Установите Android Studio на компьютер.
2. Откройте в Android Studio папку OSCamBillingAndroid.
3. Дождитесь синхронизации Gradle (нужен интернет).
4. Выберите Build -> Build Bundle(s) / APK(s) -> Build APK(s).
5. APK будет создан в app/build/outputs/apk/debug/app-debug.apk.

Проект использует WebView и сохраняет cookies авторизации. Кнопка Назад возвращает на предыдущую страницу панели.

ВАЖНО: сейчас адрес панели работает по HTTP. Логин и пароль передаются без шифрования. Не используйте приложение для ввода настоящего пароля через публичные/чужие сети, пока на сервере не настроен HTTPS. После настройки HTTPS замените homeUrl в MainActivity.kt на https://...

Сборка через GitHub Actions (можно с телефона):
1. Создайте пустой репозиторий GitHub.
2. Загрузите туда всё содержимое этой папки (не сам ZIP-файл).
3. Откройте вкладку Actions и запустите workflow "Build OSCam Billing APK" через Run workflow.
4. После успешной сборки откройте запуск workflow и скачайте artifact "OSCam-Billing-APK". Внутри будет app-debug.apk.
