<div align="center">

# Katami · 形見

**Семейный архив вещей, историй и голосов**

*No matter where you are, everyone is always connected*

![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.2-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![Release](https://img.shields.io/github/v/release/maylinbtw/Katami)

[**Скачать APK**](https://github.com/maylinbtw/Katami/releases/latest) · [Возможности](#-возможности) · [Сборка](#-сборка-из-исходников)

</div>

---

*Катами* (形見) по-японски — вещь, оставшаяся на память о человеке. Приложение помогает сохранить такие вещи вместе с тем, что о них помнят: кому они принадлежали, как переходили из рук в руки и что о них рассказывают родные. Интерфейс доступен на русском и английском.

## ✨ Возможности

| | |
|---|---|
| 📦 **Каталог** | Вещи с фото, годом и происхождением |
| 🎙️ **Записи** | Тексты и голоса с именем рассказчика |
| 💬 **Интервью** | Шесть вопросов об истории вещи |
| 📍 **Метки на фото** | Подпись и голос прямо на нужной детали |
| 🕰️ **Хронология** | Предметы по десятилетиям |
| 🌳 **Семья** | Семейное дерево и цепочка владельцев |
| 🔍 **Поиск** | Фильтры по всему архиву |
| 💾 **Экспорт** | Карточки `.katami`, копии `.katamibak`, каталог в PDF |

## 📲 Установка

Нужен Android 8.0 (API 26) или новее. Скачайте APK на странице [Releases](https://github.com/maylinbtw/Katami/releases) и откройте его на телефоне, разрешив установку из этого источника.

## 🔒 Данные и разрешения

Приложение не запрашивает доступ в интернет, архив хранится на устройстве. Микрофон нужен только для голосовых записей. Автоматическое резервное копирование Android отключено, поэтому перед удалением приложения или сменой телефона создайте резервную копию. Восстановление из копии **заменяет** текущий архив.

## 🛠 Сборка из исходников

```bash
git clone https://github.com/maylinbtw/Katami.git
cd Katami
./gradlew assembleDebug
```

Проще открыть проект в свежей версии Android Studio с поддержкой Android Gradle Plugin 9.4 и установленным Android SDK 37.

Тесты:

```bash
./gradlew test                  # модульные
./gradlew connectedAndroidTest  # на устройстве или эмуляторе
```

## 🧩 Технологии

Kotlin, Jetpack Compose, Material 3, Navigation Compose, Room, ViewModel.

## 🗂 Структура

- `app/src/main/java/com/katami/app/data` — база данных, репозитории, фото, аудио, экспорт
- `app/src/main/java/com/katami/app/ui` — экраны и ViewModel
- `Katami_docs` — пояснительная записка и диаграммы
