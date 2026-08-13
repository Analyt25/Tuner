# Guitar Tuner & Chords

Нативное офлайн Android-приложение для настройки шестиструнной гитары и изучения аккордов. Интерфейс по умолчанию на русском; предусмотрены русские и английские строковые ресурсы.

## Возможности

- Реальный захват аудио через `AudioRecord` без сохранения или отправки записи.
- Адаптивный аудиотракт: реальные RMS/peak dBFS, SNR, clipping и noise gate; чувствительность 0–100 меняет запас SNR (а не только индикатор), есть профили Auto/Raw/Sensitive/Compatibility и калибровка тишины.
- YIN на перекрывающемся кольцевом окне 6144 семпла: удаление DC, Hann-окно, ограниченная нормализация только после gate и диапазон 40–1500 Гц для E2 и низких строев.
- Хроматический режим и строи Standard, Drop D, Half/Whole Step Down, Open G, Open D, DADGAD и пользовательский режим.
- Индикация ноты, частоты, центов, уровня сигнала и зоны точной настройки; ручной выбор струны.
- Локальный каталог 168 аккордов (12 корней × 14 типов), поиск, фильтры, избранное DataStore и программная Canvas-схема грифа.
- Сохраняемые параметры A4 (430–450 Гц), точности, темы, обозначений нот, леворуких схем и обратной связи.

## Технологии

Kotlin, Jetpack Compose Material 3, MVVM, Coroutines/StateFlow, DataStore Preferences, Navigation Compose (зависимость подготовлена), `AudioRecord`. Сторонних DSP-библиотек и платных SDK нет; реализация YIN — собственная.

## Запуск и сборка

1. Установите Android Studio и Android SDK Platform 35 / Build Tools 35.
2. Скопируйте `local.properties.example` в `local.properties` и укажите `sdk.dir`.
3. Откройте папку в Android Studio или выполните `gradlew.bat clean assembleDebug` в Windows (`./gradlew clean assembleDebug` в Linux/macOS). Для Windows-пути с кириллицей уже включён `android.overridePathCheck=true`.
4. Установите созданный APK и при первом запуске разрешите микрофон.

Последний APK в `app/build/outputs/apk/debug/app-debug.apk` мог быть создан до текущих изменений. Перед установкой после изменений обязательно выполните сборку.

### Release-подпись

Создайте ключ: `keytool -genkeypair -v -keystore guitar-release.jks -alias guitar -keyalg RSA -keysize 2048 -validity 10000`. Не добавляйте ключ и пароли в репозиторий. Скопируйте `signing.properties.example` в `signing.properties`, заполните его локально и выполните `gradlew.bat assembleRelease` (либо используйте **Build → Generate Signed Bundle / APK**).

## Структура

`audio/` — захват и YIN; `core/music/` — ноты и строи; `tuner/` — ViewModel; `chords/` — каталог, модели и Canvas; `favorites/`, `data/` — DataStore; `MainActivity.kt` — Compose UI.

## Ограничения

Точность зависит от микрофона, акустики и внешнего шума. Проверьте каждый реальный маршрут микрофона по [матрице устройств](docs/device-audio-test-matrix.md) и изучите [аудит тракта](docs/audio-audit.md). Низкие струны распознаются лучше при одиночном извлечении рядом с телефоном. В первом релизе воспроизведение примера аккорда не добавлено: оно не влияет на справочник и тюнер и не использует защищённые записи.

Unit-тесты покрывают музыкальные расчёты, YIN на синтетических сигналах и валидацию каталога. Инструментальный тест проверяет начальный экран; для его запуска нужен подключённый телефон или эмулятор (`gradlew.bat connectedDebugAndroidTest`).
