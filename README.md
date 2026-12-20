# ForPDA

[![Последний релиз](https://img.shields.io/github/v/release/shurshick/4pdaClient-plus)](https://github.com/shurshick/4pdaClient-plus/releases/latest)
[![Android build](https://github.com/shurshick/4pdaClient-plus/actions/workflows/android.yml/badge.svg?branch=modernization)](https://github.com/shurshick/4pdaClient-plus/actions/workflows/android.yml)
[![Apache 2.0](https://img.shields.io/badge/license-Apache%202.0-blue)](LICENSE.txt)

Неофициальный Android-клиент сайта 4PDA. Продолжение проекта [4pdaClient-plus](https://github.com/slartus/4pdaClient-plus) с поддержкой современных Android, обновлённым интерфейсом Material 3 и ускоренной загрузкой данных.

**[Скачать APK последней версии](https://github.com/shurshick/4pdaClient-plus/releases/latest)**

## Возможности

- Новости 4PDA, статьи, изображения и комментарии.
- Форум, темы, поиск, избранное и подписки.
- Работа с аккаунтом, личными сообщениями QMS и вложениями.
- Светлая, тёмная и AMOLED-темы, нижняя навигация и боковая панель на широких экранах, настройки внешнего вида, закладки и уведомления.
- Локальный кеш разделов форума.

Все функции доступны без проверки лицензии приложения. Для действий от имени пользователя требуется аккаунт 4PDA.

## Установка и обновление

Поддерживаются Android 5.0 (API 21) и новее. Текущая версия ориентирована на Android 15 (API 35), запуск также проверен на Android 16.

1. Откройте [последний релиз](https://github.com/shurshick/4pdaClient-plus/releases/latest) и скачайте файл `ForPDA_…-release.apk` из раздела Assets.
2. Откройте APK на телефоне. При необходимости разрешите установку приложений из выбранного источника.
3. Установите приложение или обновите уже установленную подписанную версию этого форка.

Идентификатор приложения форка — `io.github.shurshick.forpda`. Оригинальный клиент можно оставить на телефоне. Его данные автоматически в форк не переносятся.

## Документация

- [История изменений](CHANGELOG.md)
- [Сборка из исходников и выпуск релиза](docs/BUILD.md)
- [Проверки и известные ограничения](docs/TESTING.md)
- [Аудит кода и исправленные проблемы](docs/AUDIT.md)
- [Сообщить об ошибке или предложить улучшение](https://github.com/shurshick/4pdaClient-plus/issues)

При сообщении об ошибке укажите версию ForPDA, версию Android, модель устройства и шаги для воспроизведения. Пароли, cookies и личную переписку прикладывать не нужно.

## Авторы и лицензия

Исходный проект создан Артёмом Слинкиным ([slartus](https://github.com/slartus)). Форк поддерживается в репозитории [shurshick/4pdaClient-plus](https://github.com/shurshick/4pdaClient-plus).

Copyright 2014 Artem Slinkin <slartus@gmail.com>.

Исходный код распространяется по лицензии [Apache License 2.0](LICENSE.txt).
