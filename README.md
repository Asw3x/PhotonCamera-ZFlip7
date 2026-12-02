# PhotonCamera для Galaxy Z Flip 7

Форк [eszdman/PhotonCamera](https://github.com/eszdman/PhotonCamera) на базе ветки `dev`, доработанный под Samsung Galaxy Z Flip 7 и Exynos.

## Что изменено
* Вывод превью на внешний экран через `WindowAreaController` и `OPERATION_PRESENT_ON_AREA`. Кадр зеркалится прямо из OpenGL-текстуры видоискателя во второй `EGLSurface`, без лишних потоков Camera2 и перезапуска сессии.
* Фолбэки на перенос экрана и `DisplayManager` `Presentation`, плюс экран диагностики дисплеев и Camera2.
* Кнопка в верхней панели: обычное нажатие включает или выключает внешний экран, долгое открывает меню с зеркалом, масштабом Fill/Fit и диагностикой. Настройки сохраняются.
* Починено переключение на фронтальную камеру на Samsung. В оригинале префикс `0-` вешался на все модули подряд, включая фронталку `1`, из-за чего Camera2 HAL отклонял открытие `0-1`. Теперь `0-` ставится только реальным физическим подсенсорам камеры `0`, старый кэш мигрирует сам.
* Обновлена ссылка на `tiny_dng_writer.h` в `CMakeLists.txt` после переезда файла в `attic/v1/` в репозитории `tinydng`.
* Русская локализация новых пунктов меню.

## Установка
Готовый APK лежит в [Releases](https://github.com/Asw3x/PhotonCamera-ZFlip7/releases).

## Сборка
Нужны JDK 21, Android SDK 36, NDK 27 и CMake 3.22.1:
```bash
JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./gradlew :app:testDebugUnitTest :app:assembleRelease
```

---

[![GPLv3 license](https://img.shields.io/badge/License-GPLv3-blue.svg)](./LICENSE)
## Links

[![Telegram - ENG](https://img.shields.io/badge/Telegram-ENG-blue)](https://t.me/PhotonCameraEN)
[![Telegram - RU](https://img.shields.io/badge/Telegram-RU-blue)](https://t.me/PhotonCamera)

[<img height="80px" src="https://play.google.com/intl/en_us/badges/images/generic/en-play-badge.png" alt="Get it on Google Play">](https://play.google.com/store/apps/details?id=com.particlesdevs.photoncamera)
[<img height="80" src="https://gitlab.com/IzzyOnDroid/repo/-/raw/master/assets/IzzyOnDroid.png" alt="Get it at IzzyOnDroid">](https://apt.izzysoft.de/packages/com.particlesdevs.photoncamera)

## Screenshots

<p align="center">
<img src="https://i.imgur.com/na2Tvx6.png" alt="PhotonCamera">
</p>

## Libraries used by Photon Camera

* [Glide](https://github.com/bumptech/glide)
* [SSIV](https://github.com/davemorrissey/subsampling-scale-image-view)
* [GSON](https://github.com/google/gson)
* [MaterialComponents](https://github.com/material-components/material-components-android)
* [CircleImageView](https://github.com/hdodenhof/CircleImageView)
* [HorizontalPicker](https://github.com/blazsolar/HorizontalPicker)

## License

    PhotonCamera
    Copyright (C) 2020-2022  Eszdman

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    (at your option) any later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <https://www.gnu.org/licenses/>.
