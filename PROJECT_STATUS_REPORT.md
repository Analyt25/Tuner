# Технический аудит Guitar Tuner & Chords

Дата аудита: 2026-08-06. Проверены исходники модуля `app`, Gradle-конфигурация, Android Manifest, Compose UI, DataStore, ресурсы, тесты, документы, сохранённые build-артефакты и доступный Git-контекст. Во время аудита исходники и конфигурация не изменялись; создан только этот отчёт.

> Обновление после аудита: UI-подписи Drop D/Open G/Open D/DADGAD исправлены, экран «Гриф» упрощён, а доступ к экрану и настройкам каподастра убран. Пункт P1 ниже сохранён как зафиксированное состояние на момент аудита и уже устранён.

## 1. Краткий вывод

Проект находится на стадии расширенного MVP, а не только UI-прототипа. Основной тюнер соединяет реальный `AudioRecord`, анализ уровня, noise gate, собственный YIN-детектор, расчёт ноты и центов и обновление Compose-состояния. Код также содержит работающие по исходникам каталог аккордов, интерактивный гриф, каподастр, пользовательские строи и тренировку слуха.

Базовый аудиотракт выглядит инженерно продуманным: запись отделена от DSP, остановка `AudioRecord` имеет отдельный worker, а критичные вычисления покрыты JVM-тестами. Однако текущая среда не даёт воспроизвести ни тесты, ни debug-сборку: Gradle запускается под Java 8, тогда как AGP требует Java 11+, и не доверяет сертификату Maven Central. Это блокер проверки, но не доказательство ошибки Kotlin-кода.

До релиза остаются продуктовые дефекты: четыре альтернативных строя показываются в UI как Standard, пользовательский строй «по умолчанию» сохраняется, но не применяется при старте, а экран тюнера сам повторно запрашивает/стартует микрофон при возвращении на экран. Нет подтверждённой матрицы реальных устройств, release-подписи, policy/Data Safety, CI и воспроизводимой release-сборки. Полноценный MVP тюнера возможен после восстановления окружения, исправления этих связок и измерений на устройствах; публикация пока преждевременна.

Оценка: **общая техническая готовность — 62%**, **основной тюнер — 72%**, **дополнительные функции — 68%**, **готовность к публикации — 25%**. Оценка основана на реальной реализации и исторических XML-результатах тестов, но снижена из-за невоспроизводимой текущей сборки, отсутствия device-валидации и незакрытой release-подготовки.

## 2. Результаты сборки и тестов

| Проверка | Результат | Ошибки | Предупреждения | Блокирует выпуск |
| --- | --- | --- | --- | --- |
| `./gradlew.bat testDebugUnitTest --console=plain --stacktrace` | Не выполнена: конфигурация Gradle завершилась ошибкой | `Dependency requires at least JVM runtime version 11. This build uses a Java 8 JVM`; TLS `PKIX path building failed` для Gson | — | Да, блокирует воспроизводимую проверку в этой среде |
| `./gradlew.bat assembleDebug lintDebug --console=plain` | Не выполнена: та же ошибка конфигурации до запуска задач | Java 8 и TLS/PKIX при получении `gson:2.8.9` | — | Да, для этой машины |
| `./gradlew.bat --version` | Выполнена | Wrapper Gradle 8.9 использует `1.8.0_51` | — | Диагностический результат |
| Сохранённые XML `app/build/test-results/testDebugUnitTest/TEST-*.xml` | 49 тестов, 0 failures, 0 errors, 9 suites | Нет в XML | — | Нет, это исторический артефакт, не текущий запуск |
| Сохранённый `app/build/reports/lint-results-debug.txt` | 0 errors, 24 warnings | Нет | зависимости, plurals, иконки, неиспользуемые ресурсы | Нет непосредственно |
| `connectedDebugAndroidTest` | Не запускался | Подтверждённого устройства/эмулятора для запуска нет | — | Не блокирует компиляцию, но блокирует UI/device-доверие |

Исторические артефакты противоречивы: `reports/testDebugUnitTest.txt` говорит о 16 успешных тестах, `reports/testDebugUnitTest.txt.err` — об одном старом падении, а текущие XML — о 49 успешных тестах. Поэтому они подтверждают наличие тестов, но не заменяют новый запуск. `clean` не запускался: блокировка возникает раньше, на разрешении classpath, и признаков блокировки файлов проектом не найдено.

Причина текущей ошибки локализована не в исходнике: `app/build.gradle.kts:39–40` требует Java 17 bytecode, AGP 8.7.3 задан в `build.gradle.kts:2`, а wrapper фактически работает с JRE 8. Исправление окружения: установить JDK 17, установить `JAVA_HOME` на него, обновить доверенное хранилище сертификатов/настройки корпоративного proxy и затем повторить без `clean`:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
.\gradlew.bat lintDebug
```

Lint-артефакт показывает 24 неблокирующих предупреждения: устаревшие версии зависимостей (`app/build.gradle.kts:48–64`), кандидаты на plurals в `strings.xml`, папка `mipmap-anydpi-v26` при `minSdk 26`, неиспользуемые `drawable/ic_tuner.xml` и `string/sensitivity`, отсутствие monochrome adaptive icon и одинаковые обычные/round PNG-иконки. Это предложения к обслуживанию, а не причина текущей остановки Gradle.

## 3. Архитектура проекта

**Стек и модульность.** Один Android-модуль `:app` (`settings.gradle.kts:3–4`), Kotlin 2.0.21, Compose Material 3, lifecycle `StateFlow`, DataStore Preferences, Coroutines и Android `AudioRecord`. `minSdk=26`, `targetSdk=35`, `compileSdk=35` (`app/build.gradle.kts:15–22`). Сетевые SDK и разрешение Internet не заявлены; основная функциональность офлайн.

**Слои.** `audio/` изолирует Android-захват и DSP; `tuner/` владеет состоянием основного тюнера; `core/music/` — чистые расчёты нот, гамм, интервалов и строев; `data/`, `favorites/`, `chords/`, `eartraining/` хранят локальные данные; `fretboard/` и `capo/` содержат отдельные ViewModel/экраны. `MainActivity.kt` объединяет permission-flow, ручную навигацию и большую часть Compose UI (1034 строки), что является главным архитектурным долгом.

**Состояние и хранение.** `TunerViewModel` публикует `TunerUiState` и `AppSettings` через `StateFlow` (`tuner/TunerViewModel.kt:67–88`); настройки, избранное, последние аккорды, прогресс слуха и пользовательские строи сохраняются в DataStore. `FretboardViewModel` и `CapoViewModel` используют `SavedStateHandle`. Выбранный tab, диалоги и overlay-экраны — `remember` в `MainActivity.kt:313–345`, поэтому не имеют полноценного восстановления процесса.

**Навигация.** Зависимость `navigation-compose` присутствует (`app/build.gradle.kts:59`), но `NavHost`, routes и back stack отсутствуют. Используются `Tab` и булевы `showingCapoTool`/`showingEarTraining`. Это работает в рамках сессии, но не обеспечивает deep links, системный Back и восстановление маршрута.

**Упрощённая схема.**

```text
Compose UI / MainActivity
  ├─ TunerViewModel ── SettingsRepository (DataStore)
  │    └─ TunerCaptureController ── AndroidAudioRecorder (IO Flow)
  │         └─ AudioCaptureWorker ── AudioRecord
  │              ├─ AudioSignalAnalyzer / NoiseFloorEstimator
  │              └─ YinPitchDetector → NoteCalculator → TunerUiState
  ├─ FretboardViewModel / CapoViewModel / EarTrainingViewModel
  └─ Favorites, recent chords, custom tunings, ear progress (DataStore)
```

Сильные стороны: однонаправленное состояние для тюнера, Android-независимый DSP, офлайн-данные, testable worker. Слабые: отсутствие DI, монолитная Activity, неиспользуемый Navigation Compose, ручной строковый формат пользовательских строев и отсутствие тестов ViewModel/permission/UI-потоков.

## 4. Карта экранов

| Экран | Файл | Как открыть | Состояние | Рабочая логика | Проблемы |
| --- | --- | --- | --- | --- | --- |
| Тюнер | `MainActivity.kt:363–452` | Стартовый tab | Почти готово | permission, захват, Hz/нота/центы, meter, профили, строи, вибрация | четыре строя имеют неверные labels; автостарт на resume требует проверки UX |
| Гриф | `fretboard/FretboardScreen.kt:57+` | Tab «Гриф» | Готово по коду | ноты/гаммы, выбор лада, масштаб 12–24, состояние в `SavedStateHandle` | нет device/UI-проверки разных размеров и поворота |
| Каталог аккордов | `MainActivity.kt:908+`, `chords/ChordCatalog.kt` | Tab «Аккорды» | Почти готово | 168 локальных аккордов, поиск/фильтры, избранное, недавние, схемы | нет звукового примера; описание части форм обобщено |
| Избранное/недавние | `MainActivity.kt:910–935`, repositories | Диалог на экране аккордов | Готово по коду | DataStore toggle, просмотр, очистка recent | нет persistence/UI-теста |
| Настройки | `MainActivity.kt:1007–1033` | Tab «Настройки» | Частично | A4, допуск, нотация, тема, экран, вибрация, sensitivity/profile, custom tunings | default custom tuning не применяется при старте; строка калибровки противоречит UI |
| Каподастр | `capo/CapoScreen.kt`, `CapoViewModel.kt` | «Аккорды» → каподастр | Готово по коду | разбор прогрессии, ранжирование открытых/баррэ форм, сохранённое состояние | выбранный каподастр не переносится автоматически в тюнер/гриф |
| Тренировка слуха | `eartraining/EarTrainingScreen.kt` | Кнопка на экране тюнера | Почти готово | упражнения, синтез тонов, score/streak/DataStore, два сценария с микрофоном | микрофонные упражнения не проверены на устройстве |
| Справка/onboarding/about | — | — | Не начато | — | Экранов и маршрутов нет |

## 5. Карта функций

| Функция | Статус | Где реализована | Что работает | Что отсутствует / проверить |
| --- | --- | --- | --- | --- |
| Захват микрофона | Готово по коду | `audio/AndroidAudioRecorder.kt:44–89`, `AudioInputFactory.kt:29–54` | permission check, mono, 48/44.1 kHz, float/PCM16, кандидаты source | реальные телефоны и маршруты |
| `RECORD_AUDIO` | Почти готово | Manifest:2, `MainActivity.kt:247–264` | manifest, runtime request, rationale/settings | Android 13–15 и «не спрашивать снова» |
| Обработка сигнала | Готово по коду | `AudioCaptureWorker.kt:92–156` | ring 6144, DC removal, Hann, нормализация только в DSP-копии | CPU при реальной игре |
| Частота (YIN) | Готово по коду | `YinPitchDetector.kt:6–47` | 40–1500 Hz, CMND, parabolic refinement, confidence | гармоники/атака/шум на устройстве |
| Нота/октава/центы | Готово по коду | `MusicTheory.kt:12–23`, `TunerViewModel.kt:113–121` | equal temperament и A4 | крайние NaN/invalid inputs явно не покрыты |
| Фильтрация и стабилизация | Почти готово | `AudioSignalAnalyzer.kt:50–77`, `TunerViewModel.kt:104–130` | adaptive gate, hysteresis, median 5, 3 frames in-tune | нагрузка и ложные октавы на реальном тембре |
| Хроматический режим | Готово | `TunerViewModel.kt:185–194` | свободное распознавание ноты | тест UI выбора |
| Шестиструнный standard | Готово | `MusicTheory.kt:25–30` | E2 A2 D3 G3 B3 E4, nearest string | device accuracy |
| Альтернативные строи | Частично | `MusicTheory.kt:27–30`, `MainActivity.kt:350` | данные Drop D/Half/Whole/Open G/Open D/DADGAD корректны | Drop D/Open G/Open D/DADGAD названы Standard в UI |
| Ручной выбор струны | Готово по коду | `TunerViewModel.kt:213–219`, гриф | фиксирует target string | discoverability/UX на устройстве |
| A4 и допуск | Готово | `SettingsRepository.kt:15–27`, `MainActivity.kt:1013–1016` | 430–450 Hz, ±2/5/10, DataStore | persistence test |
| Чувствительность/профили/AGC | Почти готово | `AudioSignalAnalyzer.kt:50–61`, `AudioInputFactory.kt`, Settings | sensitivity меняет SNR margin, profiles, optional AGC | матрица устройств, калибровочная инструкция |
| Калибровка шума | Почти готово | `NoiseFloorCalibrator.kt`, `TunerViewModel.kt:142–176`, UI:553–574 | отдельная 3-секундная сессия, сохранение/reset | текст велит калибровать при включённом тюнере, но кнопка disabled при active mic |
| Пользовательские строи | Частично | `CustomTuningRepository.kt:19–74`, dialog:1029–1032 | create/edit/delete/duplicate/apply/DataStore | `defaultId` нигде не читается для начального применения |
| Темы/локализация | Готово по коду | `GuitarTheme.kt`, `values/`, `values-ru/` | light/dark/system/dynamic, 216 Russian keys | проверка compose/RTL/large fonts |
| Работа офлайн | Готово по коду | Manifest и dependencies | нет INTERNET permission, локальные каталоги/DataStore | проверка в airplane mode |
| Каталог аккордов | Почти готово | `ChordCatalog.kt:56–63`, `MainActivity.kt:908+` | 168 форм, поиск, filter, Canvas-схемы | audio preview отсутствует |
| Гаммы и интерактивный гриф | Готово по коду | `MusicTheoryService.kt`, `FretboardScreen.kt` | scale/note/degree, выбор позиции | device accessibility/layout |
| Каподастр/транспонирование | Готово по коду | `ChordProgression.kt`, `CapoViewModel.kt` | parse/rank/display | нет связи с тюнером |
| Тренировка слуха | Почти готово | `EarTrainingEngine.kt`, `EarTrainingViewModel.kt`, `TonePlayer.kt` | 7 упражнений, score, AudioTrack | device mic scenario |
| Эталонный тон | Частично | `eartraining/TonePlayer.kt:20–102` | генерация синуса в тренировках | нет отдельного генератора/выбора ноты |
| Метроном | Не начато | — | — | нет класса, UI или audio scheduling |
| Библиотека гамм/аккордов | Готово по коду | `MusicalModels.kt`, `ChordCatalog.kt` | данные и UI | нет уроков/аудио |
| История настройки/статистика | Не начато | — | — | recent chords не является статистикой настройки |
| Обучение настройке/игровые уровни | Частично | `eartraining/` | score/streak упражнений | нет onboarding, уровней или серии настройки |

## 6. Анализ основного тюнера

### Фактическая цепочка

1. **Микрофон и permission.** Manifest заявляет `RECORD_AUDIO`; `MainActivity` проверяет разрешение и вызывает `TunerViewModel.start()` (`MainActivity.kt:247–264`).
2. **Буфер.** `AudioInputFactory.create()` выбирает один из audio sources, rates и encoding, освобождая неинициализированные кандидаты (`AudioInputFactory.kt:31–54`).
3. **Чтение и lifecycle.** `AndroidAudioRecorder.measurements()` создаёт `callbackFlow` на `Dispatchers.IO`; `AudioCaptureWorker` — единственный владелец blocking `AudioRecord` и освобождает его в `finally` (`AndroidAudioRecorder.kt:77–89`, `AudioCaptureWorker.kt:158–188`). `MainActivity.onStop()` вызывает `tuner.stop()` (`MainActivity.kt:280`).
4. **Предобработка.** Worker хранит raw PCM в ring window 6144, измеряет RMS/peak до DSP, удаляет DC, применяет Hann и отдельную ограниченную нормализацию (`AudioCaptureWorker.kt:126–140`).
5. **Gate.** `AudioSignalAnalyzer.gate()` использует floor, SNR margin 18→5 dB и 2 dB release hysteresis (`AudioSignalAnalyzer.kt:50–61`). Негромкий/шумный кадр не передаётся в YIN.
6. **Основная частота.** `YinPitchDetector.detect()` рассчитывает difference/CMND по 40–1500 Hz, делает fallback и параболическую интерполяцию (`YinPitchDetector.kt:13–46`).
7. **Нота и центы.** `NoteCalculator.fromFrequency()` и `cents()` используют равномерную темперацию с настраиваемой A4; ViewModel выбирает медиану 5 частот, nearest/manual string и целевой cents (`MusicTheory.kt:15–23`, `TunerViewModel.kt:110–121`).
8. **UI.** `TunerUiState` в `StateFlow` читается `TunerScreen`, отображая Hz, ноту, cents, meter, level и target (`MainActivity.kt:410–431`, `577–624`).

**Качество и риски.** По коду базовое получение звука и pitch detection действительно подключены; это согласуется с сообщением пользователя об успешной настройке на реальном устройстве. JVM-тесты включают чистые синусоиды струн E2–E4, вторую гармонику, DC offset, decay и white noise (`MusicTheoryTest.kt:20–27`, `AudioSignalAnalyzerTest.kt`). Но эти тесты не моделируют микрофон телефона, шум помещения, attack, несколько струн или октавную ошибку. Точность, latency и noise suppression получают статус **«Не удалось проверить на устройстве»**.

Расчёт YIN имеет квадратичный характер: окно 6144 и максимум tau около 1100 выполняются примерно 43 раза/сек при hop 1024, когда gate открыт. Это потенциально тяжело для mid/low-end устройств и батареи; профилирование необходимо до release. Освобождение ресурса в коде устойчивое, но таймаут shutdown 1.5 s допускает daemon-наблюдатель для vendor-specific blocking read (`AndroidAudioRecorder.kt:77–87`), что также требует device-проверки.

### Ручная проверка на реальном Android-устройстве

1. Установить свежий debug APK, запретить и затем разрешить микрофон; проверить rationale и Settings path.
2. В тихой комнате измерить E2, A2, D3, G3, B3, E4 по внешнему генератору/тюнеру при ±5, ±10 и ±25 cents; заполнить `docs/device-audio-test-matrix.md`.
3. Повторить для profile Auto/Raw/Sensitive/Compatibility, расстояний 5/20/50 cm, шума и слабого сигнала; записать latency, clipping и отклонение.
4. Проверить второй harmonic, сильный attack, затухание, две струны и смену октавы; убедиться, что не появляется неверный target.
5. Start/Stop 20 раз, свернуть/развернуть приложение, открыть training/settings, сменить разрешение в системных настройках; убедиться, что микрофон освобождается и не запускается неожиданно.

## 7. Найденные проблемы

### Критические

Подтверждённых дефектов исходника, гарантирующих crash или неверную настройку каждой гитары, не найдено. Критическим для процесса выпуска является невозможность выполнить сборку и тесты на текущей машине: Java 8/TLS в Gradle (см. раздел 2). Сложность устранения: **простая** для выбора JDK 17, **средняя** при корпоративном TLS/proxy.

### Высокий приоритет

**P1 — неверные названия альтернативных строев.** `MainActivity.kt:350` возвращает `R.string.preset_standard` для `DROP_D`, `OPEN_G`, `OPEN_D`, `DADGAD`, хотя MIDI-цели в `MusicTheory.kt:27–30` другие. Последствие: пользователь выбирает строй с UI-подписью Standard и может не понять, какая цель активна. Исправление: добавить локализованные строки и корректную ветку `presetLabel`, затем UI test. Сложность: **простая**.

**P2 — невоспроизводимая сборка/тесты в текущем окружении.** AGP 8.7.3 и target Java 17 конфликтуют с фактическим JRE 8; Maven TLS не доверен (раздел 2). Последствие: нельзя подтвердить APK и ловить регрессии. Исправление: JDK 17 + сертификаты/proxy, затем три Gradle-команды. Сложность: **простая/средняя**.

**P3 — риск CPU/latency при открытом gate.** Вложенный цикл YIN `YinPitchDetector.kt:23–26` повторяется на каждом hop (`AudioCaptureWorker.kt:92–99, 124–140`). Последствие: тормоза, нагрев, расход батареи и просроченные UI-показания на слабых устройствах. Исправление: сначала измерить trace на матрице, затем ограничить cadence/decimate или заменить вычислительное ядро; не оптимизировать вслепую. Сложность: **сложная**.

**P4 — автоматическое включение микрофона после возвращения на экран.** `TunerScreen` запускает `onRequestMic()` в `LaunchedEffect(Unit)` и на каждом `ON_RESUME` (`MainActivity.kt:373–382`). Последствие: пользователь, который нажал Stop или вернулся из Settings, может неожиданно увидеть request/запись. Исправление: отделить явную пользовательскую команду Start от lifecycle resume, сохранить намерение в UI state, добавить тест. Сложность: **средняя**.

### Средний приоритет

**P5 — дефолтный пользовательский строй не используется.** `CustomTuningRepository.defaultId` читается только диалогом (`CustomTuningRepository.kt:26`, `MainActivity.kt:1030–1031`), а `TunerViewModel` не подписывается на него. Последствие: кнопка «Default» создаёт ожидаемо постоянную настройку только визуально. Исправление: репозиторий должен отдавать default tuning, ViewModel применять его при старте/явном reset и иметь понятный приоритет. Сложность: **средняя**.

**P6 — противоречивая инструкция калибровки.** `strings.xml`/`values-ru/strings.xml` советуют запустить калибровку при включённом тюнере, но кнопка disabled при `state.microphoneActive` (`MainActivity.kt:559–571`), а ViewModel возвращает Error при активном capture (`TunerViewModel.kt:142–147`). Последствие: пользователь получает неверный сценарий. Исправление: изменить текст на «остановите тюнер» либо спроектировать безопасную замену сессии; добавить UI test. Сложность: **простая**.

**P7 — ручная навигация и большой `MainActivity`.** Зависимость Navigation Compose не применяется; dialog/overlay states не переживают process death (`MainActivity.kt:312–345`). Последствие: сложнее тестировать Back/deep links, высокий риск регрессий. Исправление: выделить routes/screens и ViewModel/DI постепенно после MVP. Сложность: **средняя**.

**P8 — недостаточная device/UI-проверка.** Есть 49 исторически успешных JVM test cases и 4 instrumented теста в исходнике, но `connectedDebugAndroidTest` не запускался; нет покрытий permission denial, ViewModel settings/custom tuning, lifecycle и альтернативных строев. Исправление: emulator/device CI и сценарии из раздела 6. Сложность: **средняя**.

### Низкий приоритет

**P9 — lint и ресурсы.** 24 warnings: обновления зависимостей, plurals, `ic_tuner`, `sensitivity`, v26 resources, monochrome/adaptive icon, duplicated round icons. Последствие: косметика/maintenance и небольшое увеличение APK. Исправление: устранить после стабилизации MVP. Сложность: **простая**.

**P10 — незащищённые входы чистого API.** `NoteCalculator.fromFrequency()` проверяет `frequency <= 0`, но не `isFinite()`; `cents()` также предполагает валидные positive значения (`MusicTheory.kt:16–22`). Аудиоцепь уже фильтрует невалидные samples, поэтому это не текущий crash-path. Исправление: validate finite/positive и unit tests NaN/Infinity. Сложность: **простая**.

## 8. Незавершённые участки и технический долг

Поиск `TODO`, `FIXME`, `XXX`, `HACK`, `mock`, `stub` в production sources не нашёл явных маркеров-заглушек. Пустые обработчики также не обнаружены. Реальные незавершённые области подтверждаются связками кода:

- `navigation-compose` добавлен, но `NavHost` не используется (`app/build.gradle.kts:59`, `MainActivity.kt:312–345`);
- custom default сохраняется без применения (`CustomTuningRepository.kt:21–27, 52`, `TunerViewModel.kt:67–222`);
- отдельные метроном, tone-generator UI, история настройки, onboarding/help/about отсутствуют;
- no CI и нет device-данных в пустой таблице `docs/device-audio-test-matrix.md:6–8`;
- текущие тестовые артефакты противоречивы и не заменяют чистый запуск;
- в `app/build.gradle.kts:69–91` есть Windows-specific обход кириллического пути через `C:/work/guitar-tuner-test-runtime`; это оправданный workaround, но требует документации и проверки очистки/параллельных запусков;
- пользовательские строи сериализуются вручную через `;`, `~`, Base64 и MIDI (`CustomTuningRepository.kt:56–66`), поэтому изменения формата требуют миграции/тестов.

## 9. Что осталось до стабильного MVP тюнера

1. Восстановить повторяемую JDK 17/TLS-сборку и зафиксировать команды в README/CI.
2. Исправить labels P1 и добавить UI/unit test выбора каждого строя.
3. Исправить Start/Stop/resume UX: микрофон запускается только по явному намерению пользователя.
4. Привести UI и сценарий шумовой калибровки к единой модели, проверить permission, busy mic, cancel, reset и restart.
5. Провести измерения точности/latency/CPU на нескольких устройствах, включая слабый сигнал и гармоники; внести результаты в матрицу.
6. Добавить тесты ViewModel, Settings/CustomTunings, lifecycle/permission и regression test альтернативных строев.

В MVP не входят метроном, отдельный генератор, статистика, игровые уровни или расширенное обучение: это следующие продуктовые итерации, а не условие стабильного офлайн-тюнера.

## 10. Что осталось до публикации Google Play

- Получить воспроизводимый `assembleRelease`/`bundleRelease` с JDK 17 и фактической подписью. Сейчас signing опционален и берётся только из локального `signing.properties` (`app/build.gradle.kts:9–12, 25–37`); ключа в проекте нет, что правильно.
- Зафиксировать `applicationId com.example.guitartunerchords`, `versionCode=1`, `versionName=1.0.0` (`app/build.gradle.kts:15–23`) до первой публикации.
- Включить и проверить R8/minification: сейчас `isMinifyEnabled = false` (`app/build.gradle.kts:26–28`), а `proguard-rules.pro` фактически пуст.
- Подготовить Privacy Policy, Play Data Safety и store listing с ясным описанием `RECORD_AUDIO`: аудио обрабатывается в памяти, не сохраняется/не отправляется; UI-текст не заменяет публичную policy.
- Проверить release на физических устройствах, offline mode, отказ permission, background/resume и отсутствие критичных Lint ошибок.
- Подготовить финальные icon/monochrome icon, скриншоты, локализованные описание и поддержку policy. У приложения есть launcher icon/name (`AndroidManifest.xml:5–10`), но нет store assets/policy в репозитории.
- Добавить CI для unit tests, lint и хотя бы emulator smoke test; подключить crash/ANR monitoring только после принятия privacy scope.

## 11. План дальнейшей разработки

| Этап | Цель и задачи | Файлы/зависимости | Критерий готовности и риск | Сложность |
| --- | --- | --- | --- | --- |
| 1. Сборка | Установить JDK 17, исправить TLS, повторить tests/assemble/lint без clean | окружение, README/CI позже | три команды проходят; риск proxy/cert | средняя |
| 2. Блокеры UI | Исправить labels всех строев | `MainActivity.kt`, `strings*.xml`, UI test | выбранный режим виден и соответствует MIDI; риск низкий | простая |
| 3. Основной тюнер | Измерить CPU/latency/accuracy, затем оптимизировать только по trace | `audio/*`, device matrix | E2–E4 стабильны в заданной матрице; риск DSP-regression | сложная |
| 4. Lifecycle/permission | Убрать неявный start на resume, проверить stop/background/deny | `MainActivity.kt`, `TunerViewModel.kt`, tests | mic освобождён, явный Start единственный trigger | средняя |
| 5. Калибровка | Согласовать текст/flow и покрыть cancel/reset/busy mic | `strings*.xml`, `MainActivity.kt`, `TunerViewModel.kt`, tests | калибровка понятна и сохраняется | средняя |
| 6. Settings/MVP | Применить default custom tuning, тестировать DataStore и UI | `CustomTuningRepository.kt`, `TunerViewModel.kt`, tests | default реально активируется | средняя |
| 7. Release | signing, R8, lint cleanup, privacy/store assets, CI | Gradle, ProGuard, docs, CI | signed bundle проходит smoke/device test | средняя |
| 8. Доп. функции | Отдельные tone generator/metronome/statistics/onboarding | новые feature packages | отдельное решение scope | средняя |
| 9. Рефакторинг | Navigation, DI, декомпозиция Activity, format migration | `MainActivity.kt` и feature modules | no regression, restored navigation | сложная |

## 12. Следующая конкретная задача

**Восстановить воспроизводимую Gradle-сборку на JDK 17 и исправить TLS trust.** Это приоритет №1, потому что сейчас нельзя подтвердить ни один последующий кодовый fix: оба обязательных Gradle-пути завершаются до компиляции. Изменения файлов проекта для этой задачи не нужны; требуются локальные `JAVA_HOME`/JDK/certificate настройки. После успешного запуска при необходимости обновить только документацию/CI, а не Gradle-версии вслепую.

Ожидаемый результат: `testDebugUnitTest`, `assembleDebug` и `lintDebug` завершаются, а их версии отчётов относятся к текущей машине и commit. Проверка:

```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
.\gradlew.bat lintDebug
```

После этого первой кодовой задачей должен быть P1 — корректные подписи Drop D/Open G/Open D/DADGAD с UI-тестом.

## Git-состояние и границы достоверности

Текущая папка не является самостоятельным tracked Git-репозиторием. `git rev-parse --show-toplevel` вернул `C:/Users/Пользователь/Desktop/Работа VS CODE`; ветка `stage-4-demo-chapter` и последние commit-ы относятся к другому соседнему проекту. Каталог `Guitar runer` в родительском worktree untracked, а статус содержит многочисленные несвязанные изменения/файлы. Поэтому нельзя достоверно назвать ветку, историю или незакоммиченные изменения именно Android-проекта; перед разработкой следует инициализировать отдельный Git-репозиторий либо явно добавить каталог в корректный repository root.

Подтверждено кодом: наличие и связность компонентов, разрешения, состояния, ресурсов и выявленные дефекты строк/flow. Подтверждено текущей командой: Java 8/TLS-блокировка Gradle. Подтверждено только историческими артефактами: 49 XML unit-test cases без ошибок и Lint 0/24. Требует реального Android-устройства: качество микрофона, точность, latency, CPU/battery, AGC/profiles, lifecycle vendor implementation и все instrumented сценарии.
