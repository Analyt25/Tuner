# Guitar Tuner — повторная проверка от 29 декабря 2026 года

## Результат проверки

Проверены исходники Android-приложения, ресурсы на русском и английском языках, сборка и модульные тесты. Подробный аудит от 13 августа сохранён ниже как история. Приведённые в нём ограничения Java и прежние результаты тестов относятся к старой версии.

| Проверка | Результат |
|---|---|
| Сборка | JDK 17, Gradle 8.9, Android SDK 35. Собраны отладочное приложение и APK тестов интерфейса. |
| Модульные тесты | 101 пройдено, 0 ошибок, 0 пропущено. |
| Интерфейс | Android 16, эмулятор API 36. Проверены 28 сценариев в светлой теме на русском языке и в тёмной теме на английском. Все проверки прошли, пропущенных тестов нет. Проверены смена и сохранение вида головки грифа, шестая струна в Drop D, проигрывание по кнопкам, возврат к автоопределению, открытые и зажатые струны, выбор гаммы, доступность последней струны на гитарах с 6 и 8 струнами, смена инструментов, анимация микрофона и клавиатура фортепиано. |
| Локализация | В обоих языках совпадают ключи 312 строк. Для каждого языка есть 24 обозначения нот с диезами и бемолями. |
| Android Lint | 0 ошибок, 79 предупреждений. Из них 54 касаются неиспользуемых ресурсов, 11 — версий зависимостей. Подробности в `app/build/reports/lint-results-debug.html`. |
| Содержимое APK | Проверены подпись APK v2, совпадение файла со сборкой на эмуляторе и содержимое 30 записей рояля. Проверены классы клавиатуры, сэмплера и проигрывателя, а также русские и английские ресурсы. Проигрыватель струн подключён в тюнере и на грифе. |

Команда проверки из корня проекта при выбранном JDK 17 — `gradlew.bat testDebugUnitTest assembleDebug assembleDebugAndroidTest lintDebug --max-workers=2 "-Pkotlin.incremental=false"`.

Проверка интерфейса выполнялась через `AndroidJUnitRunner` на отдельном виртуальном телефоне. Для пути к SDK использовалась короткая запись без кириллицы. Два запуска с программной отрисовкой прервались из-за сбоя процесса `qemu-system-x86_64-headless.exe` в Windows. Для повторной проверки использовался графический драйвер компьютера (`-gpu host`). При холодной загрузке эмулятора службы Android не отвечали и первый запуск тестов прервался по тайм-ауту. При проверке на экране 720 × 1600 первый запуск приложения также превысил время ожидания. Android сообщил о зависании System UI и службы телефонии во время начальной настройки виртуального устройства. Интерфейс приложения открылся после загрузки служб.

В обычном и полноэкранном режимах тест одновременно удерживал C4, E4 и F♯4. После отпускания E4 оставались нажаты C4 и F♯4. Перемещение третьего пальца на A4 сохраняло C4. Отдельно проверены два пальца на одной клавише и отмена жеста. Тесты ввода используют события Compose и Android MotionEvent с разными номерами пальцев.

В `PianoSystemInputTest` касания поступают через системный диспетчер ввода Android с помощью `UiAutomation.injectInputEvent`. На эмуляторе в режиме «Обычная игра» проверены 3, 4 и 5 одновременных касаний, отпускание пальцев начиная со среднего и сохранение остальных нот. Проверено снятие подсветки при отмене пяти касаний на полном экране. Другой тест имитирует системную отмену двух касаний перед третьим, открывает подсказку и проверяет повторную игру тремя пальцами.

В меню клавиатуры появился счётчик касаний. Он показывает количество переданных Android пальцев, даже если два из них попали на одну клавишу. Приложение запрашивает исключение области клавиш из краевых жестов навигации. Система по-прежнему может отменить весь жест через `ACTION_CANCEL`. В этом случае приложение отпускает клавиши и после прерывания двух и более касаний предлагает открыть подсказку. В [инструкции для realme 6 Pro](README.md#если-при-третьем-касании-отпускаются-все-клавиши) указаны настройки скриншота и разделения экрана. Физический realme 6 Pro не подключён, воспроизвести на нём перехват жестов и проверить отключение не удалось.

В сквозной проверке `PianoAudioPathTest` три касания нажимают до, ми и соль первой октавы. Тест получает копии стереоданных после записи в AudioTrack. В одном окне длиной 300 мс проверяются все три частоты (261,63, 329,63 и 392 Гц). После отпускания среднего пальца тест ждёт 350 мс и проверяет, что ми затихло, а до и соль всё ещё звучат. Второй тест нажимает C4, D♯4, F♯4, A4 и B4 и проверяет все пять частот в одном фрагменте длиной 300 мс. Это проверка цифрового сигнала до динамиков телефона. Оба результата включены в журналы AndroidJUnitRunner.

Для проверки анимации микрофона тест передавал компоненту заданные уровни сигнала и сравнивал кадры. Проверены неподвижность в тишине, изменение с ростом громкости, движение при длительной ноте и возврат в исходное состояние. Живой голос и качество звучания динамика на физическом телефоне не проверялись.

Вручную проверены светлая и тёмная темы, поворот экрана и полноэкранный режим. Эталон A4 по умолчанию равен 440 Гц. Над клавишами доступны название октавы, педаль и режим игры. Подписи нот доступны экранному диктору. В журнале Android зафиксирована передача звуковых кадров в AudioTrack. Звуковой выход эмулятора был отключён. В `app/build/reports/piano-demo.wav` сохранены мажорное и минорное трезвучия, пассаж с педалью и шестизвучие. Звук создан тем же микшером и из тех же записей, которые входят в приложение. Снимки экрана находятся в `app/build/reports/piano-ru.png` и `app/build/reports/piano-full.png`.

При повторной сборке Kotlin не видел часть ранее скомпилированных функций. Полная компиляция с отключённым инкрементальным режимом прошла успешно. В `app/build/reports/guitar-strings.wav` сохранены шесть образцов E2, A2, D3, G3, B3 и E4, полученных из того же генератора, что и в приложении.

### Гриф и аккорды для фортепиано

В списке инструментов фортепиано оформлено как обычный пункт. Выбор сохраняется между вкладками «Гриф» и «Аккорды». В тюнере остаются прежний инструмент и строй. Для большой клавиатуры и обеих миниатюр используется общий расчёт положений клавиш. Граничная чёрная клавиша получает соседнюю белую с каждой стороны. Ноты и аккорды звучат через один и тот же сэмплер с учётом эталона A4.

- `PianoScaleTest` проверяет 12 тоник и 12 типов гамм, подсветку в разных октавах, нижнюю и верхнюю границы клавиатуры.
- `PianoChordTest` сверяет 168 аккордов с ожидаемыми интервалами. Проверены написание нот, октавы и ступени, включая увеличенную квинту, септиму и нону. Например, у B9 верхний звук — C♯6, у Badd9 отсутствует септима A5. Схемы показывают основной вид аккорда.
- В тюнере гриф и струны доходят до верхнего края навигации. Убрана нижняя подсказка. Кнопка «Авто» появляется в заголовке при закреплении струны. `HeadstockLayoutTest` проверяет оба вида головки грифа, координаты кнопок и выбор каждой струны в 0,5 dp от низа рисунка.

### Материалы проверки

Файлы находятся в `app/build/reports`.

- `tuner-neck-ru.png`, `tuner-neck-inline-ru.png` и `tuner-neck-manual-ru.png` показывают примыкание грифа к нижней панели и положение кнопки «Авто».
- В `instrument-choices-ru.png` инструмент «Фортепиано» занимает обычную строку. В `piano-scale-ru.png` и `piano-all-notes-ru.png` видны клавиатура ре мажора и выбранная E4. В `piano-chord-ru.png` показан аккорд C и кнопка «Сыграть».
- В `tuner-neck-compact-landscape.png` и `piano-scale-landscape-ru.png` видны тюнер и гамма до мажор в альбомной ориентации при размере 640 × 320 dp. В `piano-scale-compact-ru.png` после поворота экрана сохранена выбранная F♯4 с частотой 369,99 Гц.
- На экране 640 × 320 dp после вычета системных отступов гитарный гриф сжимался до заголовка. Теперь обе версии вкладки «Гриф» используют одинаковый порог для переноса настроек в боковую колонку. На снимках `guitar-frets-compact-note.png` и `guitar-frets-after.png` видны все шесть струн и выбранная F2 на первом ладу до и после поворота экрана.
- `piano-five-ru.png` показывает пять нажатых клавиш и счётчик «Касаний 5 · Максимум 5» в обычном режиме. Для сохранения снимка запустите AndroidJUnitRunner с дополнительным параметром `-e capturePiano true`. Тест сохраняет `piano-five.png` в каталоге `getExternalFilesDir(null)` приложения.
- `piano-modes-ru.png` показывает режимы игры и пункт «Проверка касаний». В `piano-custom-ru.png` выбран аккорд C7 (до, ми, соль и си-бемоль). В `piano-custom-play-ru.png` видна подсветка тех же клавиш после нажатия «Сыграть». Файл `piano-triad-ru.png` показывает до-мажорное трезвучие при нажатии одной клавиши. Изменённая шкала с сужением по краям видна в `tuner-taper-ru.png`.
- `piano-chord.wav` содержит аккорд ре мажор. В окне с 0,65 с в сигнале есть ре, фа-диез и ля (293,66, 369,99 и 440 Гц). В окне с 1,28 с после отпускания чёрной клавиши остаются ре и ля. При повторном одновременном нажатии на 1,88 с те же три частоты регистрируются в измерении с 2,1 с.
- `fretboard-ru.png` показывает шесть струн на экране 720 × 1440 при плотности 300 dpi. В `fretboard-eight-ru.png` и `fretboard-landscape-ru.png` видны восемь струн, выбранная F♯1 и её частота 46,25 Гц после поворота экрана. В узкой боковой панели повторный список строя сокращается, все открытые ноты остаются в первой колонке грифа. В тёмной теме при размере 320 × 640 dp снимок `fretboard-compact-note-ru.png` показывает первый лад шестой струны и F2 с частотой 87,31 Гц.
- `headstock-choice-ru.png` и `headstock-choice-dark-ru.png` показывают параметры тюнера с выбором головки грифа. В `tuner-ru.png` и `tuner-inline-ru.png` показаны оба варианта для шести струн.
- `tuner-reference-ru.png` показывает нажатие на шестую струну. Эталон E2 при A4 = 440 Гц соответствует 82,41 Гц. В журнале AudioTrack при полном проигрывании зафиксировано 79 200 кадров, то есть 1,65 с при 48 кГц.
- `tuner-voice-ru.png`, `tuner-eight-ru.png`, `tuner-bass-ru.png`, `tuner-landscape-ru.png` и `tuner-dark-ru.png` показывают разные профили, компоновки и темы.
- `keyboard-ui-ru-RU.txt` и `keyboard-ui-en-US.txt` содержат вывод AndroidJUnitRunner для версии с фортепиано на двух вкладках. В первом русском прогоне с системными переходами проверка анимации микрофона получила одинаковые кадры в тишине и при слабом звуке. В английском прогоне и при повторной проверке на русском без переходов между окнами тест прошёл. Встроенная анимация Compose оставалась включённой.
- В `final-keyboard-ru-RU.txt` и `keyboard-final-android.log` сохранена повторная проверка после исправления альбомной компоновки. На русском языке прошли все 28 тестов за 145 секунд. Контрольные суммы SHA-256 собранного и установленного APK совпали.

## Что изменилось

| Область | Исправление и проверка |
|---|---|
| Отображение струн | Старая иллюстрация для восьмиструнной гитары показывала десять струн. Теперь у струны, колка, подписи и области касания общие координаты. Тесты проверяют от 1 до 12 струн и физический порядок G4, C4, E4, A4 у укулеле. |
| Вкладка «Гриф» | Тоника и гамма выбираются двумя кнопками. Высота строк рассчитывается в пикселях по доступной высоте и числу струн, с местом под данные ноты. В альбомной ориентации панель управления находится слева. Для дальних ладов остаётся горизонтальная прокрутка. |
| Звук струны | Нажатие на струну, колок или подпись выбирает цель тюнера и запускает короткий щипок. В разделе «Гриф» звучит выбранная позиция, при этом цель тюнера остаётся прежней. Учитываются MIDI открытой струны и эталон A4. Синтезатор гитары, баса и укулеле проверен по спектру, амплитуде и затуханию. Приложение пропускает измерения во время воспроизведения и ещё 220 мс после него. |
| Голос | Амплитуда волны и подсветка микрофона зависят от громкости выше порога шума. Расстояние между пиками меняется с частотой. Остановка микрофона и потеря сигнала сбрасывают уровень. |
| Интерфейс | Выбор инструмента и строя перенесён под значок гитары рядом с заголовком. Вернулись зелёные оттенки обеих тем и золотистый значок тренировки слуха. Раньше переключатель зависел от идентификатора стандартной шестиструнной гитары. Теперь две миниатюры позволяют выбрать расположение колков для гитар с 6–8 струнами и соответствующих пользовательских строев. На низких экранах сначала сокращаются отступы над шкалой. Для каждого колка в один ряд предусмотрено до 48 dp. На коротких экранах высота строк уменьшается, чтобы гриф дошёл до нижней панели. В очень низких окнах остаётся прокрутка. В альбомной ориентации шкала и инструмент находятся рядом. Обновлены палитры, навигация, экран грифа, тренировка слуха, настройки и аккорды. Исправлены дубли F и Fm и ложное баррэ квинтаккордов. |
| Стрелка | Высота шкалы в книжной ориентации составляет 122–150 dp, в альбомной 100–130 dp. Толщина указателя 4 dp. От отметок ±30 до ±50 центов плавно сужаются шкала, деления и указатель. Положение делений не изменилось. Плавное движение с критическим затуханием. При кратком пропадании сигнала позиция остаётся на месте до 160 мс. Надпись «Точно» и зелёный цвет зависят от свежего измерения и выбранного допуска. Численные показания не сглаживаются дополнительно. |
| Высота низких нот | Окно Ханна искажало сравнение периодов на низких частотах, а предел 40 Гц исключал B0. Диапазон YIN теперь 27–1500 Гц. Проверены синтетические сигналы при 44,1 и 48 кГц, включая низкие струны баса. |
| Микрофон | Запись и калибровка используют общее управление доступом. При отмене вызывается остановка чтения, следующий сеанс ждёт освобождения устройства. Тесты с имитацией блокирующего чтения проверяют отмену, взаимное исключение и восстановление после ошибки. Устранены повторные запросы разрешения при возврате из системного диалога. |
| Строи | Исправлены выбор пользовательского строя, применение строя по умолчанию, обозначение стандартного строя баса и гитары, проверка нот и расчёт грифа с учётом A4. Действия со строем из длинной строки перенесены в меню. |
| Фортепиано | Доступно из тюнера и списка инструментов. Все 88 клавиш A0–C8 доступны от субконтроктавы до пятой октавы. Клавиатура принимает полный набор активных пальцев из MotionEvent. За одно событие в микшер передаётся весь аккорд. Есть педаль, мажорные и минорные трезвучия от одной клавиши. В режиме «Свой аккорд» можно выбрать ноты в разных октавах по очереди и сыграть их вместе. Звучащие ноты не обрываются при отпускании другого пальца или переходе между октавами с включённой педалью. Смешиваются до 32 голосов. Короткий удар звучит минимум 140 мс до начала затухания демпфера. |

### Источник звука фортепиано

В APK входят 30 стереозаписей Yamaha C5 из [Salamander Grand Piano v3](https://sfzinstruments.github.io/pianos/salamander/) Александра Хольма ([CC BY 3.0](https://creativecommons.org/licenses/by/3.0/)). Изменения описаны в `app/src/main/assets/piano/CREDITS.txt`. Сэмплер использует ближайшую запись и сдвигает её не более чем на один полутон при A4 = 440 Гц. WAV занимают 28 488 128 байт. Один уровень силы удара не передаёт все динамические оттенки акустического инструмента.

## Что ещё требует проверки

- Lint сообщает о 54 неиспользуемых ресурсах, 11 доступных обновлениях зависимостей, 8 замечаниях к значкам и каталогам, 5 кандидатах на разные формы множественного числа и конструкторе старого экрана заставки. Сюда входят прежние рисунки головок грифа. Исходные изображения сохранены в проекте.
- На физическом устройстве оценить плавность стрелки при затухании струны, распознавание B0, задержку звука и смену аудиовыхода. Динамик телефона может слабо воспроизводить басовые частоты.
- Проверить выдачу и отзыв разрешения на разных версиях Android, быстрые переходы тюнер → калибровка → тюнер и подключение гарнитуры во время записи.
- В проекте остаются отдельный экран каподастра без перехода из меню, незадействованные ресурсы и код видеозаставки. Выбор встроенного профиля не сохраняется при холодном запуске. Заданный пользователем строй по умолчанию восстанавливается.

---

# Архив предыдущего аудита от 13 августа 2026 года

Audit date: 2026-08-13. Scope: static review of all tracked application sources and resources, plus attempted local Gradle verification. No production code was modified.

## 1. Executive summary

This is a single-module Android/Jetpack Compose application with a real microphone capture path, adaptive dBFS noise gate, YIN pitch detector, DataStore-backed settings, tuner, chord catalogue, fretboard, custom tunings, and ear-training exercises. The core six-string guitar tuner path is implemented coherently in code; it cannot be claimed working on real hardware until it is tested with an actual microphone and routes.

The project is not currently buildable in this machine's available Java setup. The default launcher uses Java 8, which is incompatible with AGP 8.7.3; Android Studio's bundled Java is version 25 and Gradle/AGP configuration also rejects it. No suitable JDK 17 was found. Thus current build, unit-test, APK, and lint results are failures caused before compilation, not evidence of a source compilation error.

The most important product issue is a mismatch between the advertised 5-string bass profile and DSP limits: its low B0 is 30.87 Hz, while `YinPitchDetector` accepts only 40–1500 Hz. A separate high-risk lifecycle issue exists in noise calibration: cancellation cannot interrupt a blocking `AudioRecord.read`, so the microphone can remain owned until the platform read returns.

Counts of confirmed findings: **Critical 0, High 2, Medium 7, Low 6**.

## 2. Build status

BUILD: **FAIL**  
UNIT TESTS: **FAIL** (not executed: Gradle configuration failed)  
LINT: **FAIL** (not executed: Gradle configuration failed)

| Check | Result | Evidence |
|---|---|---|
| Build | **FAIL** | `gradlew.bat clean testDebugUnitTest assembleDebug lintDebug` stops during configuration. Default Java: Oracle JRE 8; AGP 8.7.3 requires Java 11+. |
| Unit tests | **FAIL** | Not executed because Gradle configuration failed before test compilation/execution. 49 local JVM test methods are present. |
| Lint | **FAIL** | Not executed because Gradle configuration failed before task graph execution. |
| APK | **current build not produced** | `assembleDebug` was not reached. A pre-existing `app/build/outputs/apk/debug/app-debug.apk` is dated 2026-08-06 and was not generated or validated by this audit. |
| Instrumentation tests | **not run** | Four device/emulator test methods exist; no device was connected or used. |

Attempts made:

1. `gradlew.bat --stop`, then the requested clean/test/assemble/lint command under the default JRE 8. It failed with AGP's Java 11 minimum requirement (and a Java 8 TLS certificate-chain failure while resolving an artifact).
2. The same command with a command-local `JAVA_HOME` pointing at Android Studio JBR. It reports OpenJDK 25.0.2 and Gradle configuration fails with `25.0.2`; no source tasks run.

`app/build.gradle.kts` requires Java 17 bytecode, Kotlin 2.0.21, AGP 8.7.3, Gradle 8.9. Install/select a compatible JDK 17 (or an AGP-supported JDK) and rerun all four tasks. The historical files under `reports/` and a dated claim in `docs/audio-audit.md` are not used as a current verification result.

## 3. What currently works by code inspection

- Runtime `RECORD_AUDIO` permission is declared and requested through `ActivityResultContracts.RequestPermission`; denial and the settings redirect have UI states.
- `AudioInputFactory` tries one mono `AudioRecord` candidate at a time, validates initialization, and releases failed candidates. It tries 48/44.1 kHz and float PCM then PCM-16.
- The tuner has a 6144-sample ring window, 1024-sample hop, raw RMS/peak/clipping measurements, DC removal, Hann window, bounded detector normalization, adaptive/explicit noise floor, SNR gate, YIN probability, median-of-five frequency smoothing, target hysteresis, cents display, and in-tune vibration.
- Standard guitar modes are selectable: chromatic, standard, Drop D, half/whole step down, Open G, Open D, and DADGAD. Built-in instrument profiles are selectable: 6-, 7-, 8-string guitar, 4-/5-string bass, ukulele and voice.
- Noise calibration is a real 2.5-second capture, ignores the first 300 ms, uses per-buffer RMS dBFS and a median, stores it in DataStore, and the tuner uses that stored floor as the gate baseline.
- Chords have catalogue search/filter/sort, favourites and recent history persisted in DataStore; generated alternate-instrument low-position shapes are available when catalogue shapes do not apply.
- The fretboard shows scales and note positions for the selected instrument. Its controls are retained through Activity recreation by `SavedStateHandle`.
- Ear-training has seven generated exercise types, safe background `AudioTrack` tone playback, microphone exercises, and persisted per-exercise progress.
- English and Russian string resources both contain 220 matching keys. Themes (system/light/dark), dynamic colors, flat names, handed chord diagrams, vibration, screen-on, A4, tolerance, sensitivity and audio profile settings are wired to UI.

All statements in this section are code-level findings, not on-device validation.

## 4. Implemented but partial

| Function | What exists | What is missing/broken | Priority |
|---|---|---|---|
| 5-string bass | B0/E1/A1/D2/G2 profile and visual asset | Detector rejects B0 below 40 Hz | P0 |
| Noise calibration | Separate capture, progress, persistence and gate use | Cancellation does not actively stop a blocking read; immediate hand-off can conflict with previous tuner capture | P0 |
| Custom tuning | Create/edit/delete/duplicate/default UI and DataStore data | “Default” is never loaded/applied at startup; `CUSTOM` preset is a separate hard-coded standard tuning | P1 |
| Capo | Theory, `CapoScreen`, `CapoViewModel`, tuner `setCapo` | No route/button reaches the screen; no tuner capo controls; fretboard would still build uncapoed notes | P1 |
| Instrument selection | Profiles affect tuner targets and assets | Current selection/capo/manual target are not persisted across a cold app restart | P1 |
| Instrumentation coverage | Four Compose tests exist | Initial-screen test looks for a removed `Start` label, so it should fail when run | P1 |
| Audio diagnostics | Real metrics and settings dialog | `lastReadError` is never updated; AGC preference has no user-facing control | P2 |

## 5. Confirmed problems and crash/bug risks

| Problem | Severity | Location | Cause / reproduction | Recommended fix |
|---|---|---|---|---|
| Low B0 on five-string bass cannot be detected | **High** | `audio/YinPitchDetector.kt`, constructor defaults; `core/music/MusicTheoryService.kt`, `standardFiveStringBass` | Select 5-string bass and play B0 (30.87 Hz). `frequency in minFrequency..maxFrequency` rejects it because `minFrequency = 40.0`. | Lower supported minimum (for example 25–30 Hz), increase analysis window/hop strategy as needed, and add B0 plus harmonic/noise tests and device validation. |
| Cancelled calibration may retain microphone ownership | **High** | `audio/NoiseFloorCalibrator.kt`, `calibrate`; `tuner/TunerViewModel.kt`, `cancelNoiseCalibration` | Start calibration then navigate away/stop while a vendor `READ_BLOCKING` call does not return. Coroutine cancellation is only observed after `read`; no cancellation handler calls `recorder.stop()`. The `finally` release can be delayed indefinitely. | Use a cancellation-safe capture owner that calls `stop()` before waiting/releasing, as `AudioCaptureWorker` does; add a fake blocking-session cancellation test and device test. |
| Custom preset labelled as custom silently chooses standard EADGBE | **Medium** | `core/music/MusicTheory.kt`, `TuningPreset.CUSTOM`; `tuner/TunerViewModel.kt`, `preset` | In the tuner mode dialog choose “Custom”. Its string list is hard-coded to standard guitar and is unrelated to saved custom tunings. | Remove/disable the entry until it opens the custom-tuning picker, or connect it to the selected custom tuning. |
| Default custom tuning is never applied | **Medium** | `data/CustomTuningRepository.kt`, `defaultId`; `MainActivity.kt`, `CustomTuningsDialog`; `TunerViewModel.kt` | Set a custom tuning as Default, kill/restart app. `defaultId` is displayed but no startup code reads it to select a tuning. | Restore default tuning in a repository-backed startup state and persist selected instrument/tuning ID. |
| Capo functionality is unreachable | **Medium** | `capo/CapoScreen.kt`, `capo/CapoViewModel.kt`, `core/music/ChordProgression.kt`; `MainActivity.kt` | No reference to `CapoScreen` from the actual tab/local-navigation graph. `TunerViewModel.setCapo` and adjacent manual string helpers are also never called by production UI. | Add an explicit route/entry point and tuner capo/string controls; test target, visualization and fretboard propagation. |
| Permission modal may remain after granting in system settings | **Medium** | `MainActivity.kt`, `requestMicrophone` and `onOpenSettings` | Permanently deny mic, open App settings, grant permission, return. The already-granted branch starts tuner but does not reset `permissionUi` to `NONE`; the denial dialog can remain. | Clear permission UI whenever an already-granted permission is observed (also on resume) and cover it in a device test. |
| Tuner/calibration handoff is not serialized | **Medium** | `TunerViewModel.stop`, `beginNoiseCalibration`; `AndroidAudioRecorder.awaitClose` | `stop()` clears `microphoneActive` immediately, while worker shutdown can take up to 1.5 seconds or longer. Starting calibration immediately can produce “microphone busy”. | Expose capture termination/ownership state and await it before opening calibration; optionally retry with a bounded, surfaced delay. |
| DSP cost can cause latency on slower phones | **Medium** | `audio/YinPitchDetector.kt`, `detect`; `AudioCaptureWorker.kt`, 6144/1024 loop | YIN computes approximately 6,144 × up to ~1,102 lag comparisons every 1,024 samples near the low end (around 40+ analysis attempts/sec). | Profile on low/mid devices; reduce detection cadence, narrow lag range by selected instrument, or use an optimized/two-stage detector. Do not change quality settings without benchmark/device measurements. |
| Instrumentation initial-screen test is stale | **Medium** | `androidTest/MainActivityUiTest.kt`, `tunerScreenIsInitialDestination`; `MainActivity.kt`, `TunerScreen` | Test asserts resource `R.string.start`, but the rendered tuner autostarts and has no Start button/text. | Replace assertion with a current stable semantic/UI element and handle permission state in the test. |
| Calibration documentation disagrees with code | **Low** | `docs/audio-audit.md`; `NoiseFloorCalibration.estimateNoiseFloorDbfs` | Docs say 80th percentile; production code calculates a median. | Correct documentation and keep calibration algorithm/test descriptions together. |
| Legacy microphone threshold is persisted but not used by normal capture | **Low** | `data/SettingsRepository.kt`, `microphoneThreshold`; `TunerViewModel.onMeasurement` | All normal `AudioMeasurement`s carry a gate; the legacy RMS branch is bypassed. There is no UI to edit it. | Migrate/remove it deliberately, or document/test the fallback. |
| `AudioDiagnostics.lastReadError` is permanently null | **Low** | `audio/AudioInputFactory.kt`, `AudioDiagnostics`; `AudioCaptureWorker.kt` | Negative reads throw but never populate diagnostics. | Populate this field before propagating an error or remove it. |
| No foreground stop affordance | **Low** | `MainActivity.kt`, `TunerScreen`; unused `start`/`stop` strings | Tuner starts on composition/resume and stops on lifecycle/tab disposal; a foreground user cannot explicitly stop/resume capture. | Add an accessible control, or revise copy/UX so autostart is intentional and clear. |
| Custom note input has no useful pitch-range constraint | **Low** | `data/CustomTuningRepository.kt`, `parseNote` / `save` | Valid syntax such as very low/high octaves can be saved even though DSP supports 40–1500 Hz. | Validate/communicate supported target range, especially after B0 range policy is fixed. |
| Startup video code/resource is dead | **Low** | `MainActivity.kt`, `StartupVideoTextureView`/`StartupVideoSplash`; `res/raw/startup_tuner.mp4` | Definitions are never called from `GuitarApp`. | Keep only if deliberately reserved; otherwise remove in a dedicated cleanup change. |

## 6. Code that users cannot reach

- `CapoScreen`, `CapoViewModel`, `CapoAdvisor`, and their strings are complete enough to render but are absent from the actual navigation graph.
- `TunerViewModel.setCapo`, `manual`, and `selectAdjacentManualString` have no normal tuner UI. `manual` is used only by microphone ear-training exercises.
- `InstrumentNeckVisualization` is superseded by `InstrumentAssetVisualization` and has no call site.
- `StartupVideoTextureView`, `StartupVideoSplash`, and `startup_tuner.mp4` have no call site.
- Custom-tuning `defaultId` persists and is displayed but has no startup consumer.

## 7. Missing features (not automatically treated as defects)

- No persistent selected built-in/custom instrument, preset, capo or manual string after cold restart.
- No 4/5-string bass alternate tunings, acoustic/electric-specific profiles, 7/8-string alternate tunings, or ukulele alternatives; only the listed standard profiles exist.
- No Room database, cloud sync/export/import, foreground service, background tuning, Bluetooth/wired routing UI, or automated physical-device audio test result.
- No dedicated accessibility test suite, screenshot/large-font testing, landscape-specific layout, or device performance benchmark.

## 8. Screen-by-screen/navigation audit

Actual navigation is local Compose state, not `navigation-compose` despite that dependency being declared:

`Tuner tab` ⇄ `Fretboard tab` / `Chords tab` / `Settings tab`; tuner also opens `Ear-training`, which returns to tuner. Chord/favourites/custom-tunings/audio-diagnostics are dialogs. Android system app settings is opened by intent. There is no back-stack route for tabs and no reachable capo route.

| Screen | State and working controls | Incomplete/problematic items |
|---|---|---|
| Tuner | Permission start, live note/frequency/cents/meter, profile/mode dialogs, vibration, visual neck | Autostarts capture; no stop/manual/capo control; custom preset is incorrect; needs device test. |
| Fretboard | Root, scale, display-mode, note selection, selected-instrument data | State only survives process recreation, not cold restart; capo state is not reflected in built fretboard notes. |
| Chords | Search, root/difficulty/sort, favourites, recents, chord dialog | Shapes are catalogue-standard only; generated shape can be unavailable for selected profiles. |
| Settings | A4, tolerance, display/handedness/vibration/screen/theme, sensitivity/profile, custom tunings, diagnostics | No AGC setting; custom default not restored; noise calibration handoff/cancel risk. |
| Ear training | Difficulty, seven exercise types, tone playback, answers/progress, mic exercises | Real playback/mic behavior and feedback routes require device tests. |
| Capo | Screen and state code exists | Completely unreachable. |

## 9. Tuner and Audio/DSP audit

### Actual signal path

`RECORD_AUDIO permission → AudioInputFactory → AudioRecord (mono float/PCM16) → AudioCaptureWorker ring buffer → raw RMS/peak/clipping + dBFS → adaptive or calibrated noise gate → DC removal + Hann → normalized detector copy → YIN → median smoothing → nearest note/string and cents → Compose UI`.

`AudioInputFactory` tries exactly one record at a time and releases uninitialized candidates. Capture worker owns a session, makes `requestStop` idempotent, calls `AudioRecord.stop` before release, and has a shutdown observer for slow vendor reads. This is a good basis for normal tuner lifecycle handling. It does not guarantee vendor implementation behavior; test pause/resume, quick tab switching, screen-off and route changes on devices.

YIN uses threshold 0.15, fallback 0.32, confidence ≥0.55, 40–1500 Hz. Six-string E2 (82.41 Hz), standard bass E1 (41.20 Hz), 7-string B1 (61.74 Hz), and 8-string F#1 (46.25 Hz) are in declared range; five-string bass B0 is not. The 6144-sample window is about 128–139 ms at 48/44.1 kHz, then it needs three valid measurements before stable note reporting. This favors robustness but can feel slow; measure it rather than guessing.

The no-signal branch clears note/target/frequency, and the gate has an absolute −84 dBFS minimum plus 2 dB release hysteresis. Loud/clipping audio is measured and exposed but not separately rejected or presented as a user-facing clipping warning. Noise, harmonics, octave errors, profile/AGC effectiveness and acoustic false positives remain device-test items.

### Noise calibration

The flow is not a mock: tuner must be stopped; 300 ms warm-up is ignored; capture continues to 2,500 ms; each read computes raw RMS dBFS; a finite-value median is clamped to −120…−20 dBFS; `SettingsRepository` persists it; `AudioCaptureWorker` prefers it over adaptive floor. Repeat calibration overwrites it; reset removes it. The calibration UI text says three seconds, but the code measures 2.5 seconds after a 0.3-second warm-up (roughly 2.5 seconds total elapsed, 2.2 seconds of collected data).

## 10. Mathematical audit

- Frequency-to-MIDI and MIDI-to-frequency calculations use equal temperament and configurable A4. `MusicTheoryService` validates finite positive inputs.
- `NoteCalculator.cents` and `MusicTheoryService.centsDeviation` both use the required equivalent: `1200 * ln(measured / target) / ln(2)`.
- Sharp/flat displays cover C#/Db, D#/Eb, F#/Gb, G#/Ab and A#/Bb.
- `NoteCalculator.fromFrequency` lacks explicit finite/A4 validation, but tuner inputs are protected by YIN's finite/range checks. Harden it before exposing the utility to untrusted inputs.

## 11. Settings audit

| Setting | UI | Stored/read | Actual effect |
|---|---|---|---|
| A4 (430–450) | Yes | DataStore | Note targets/cents use it. |
| Tolerance (2/5/10) | Yes | DataStore | In-tune threshold and meter band. |
| Flats, handedness, vibration, keep-screen-on, dynamic colors, theme | Yes | DataStore | Wired to UI/system behavior. |
| Sensitivity (0–100) | Yes | DataStore, clamped | Maps to 18–5 dB SNR gate margin. |
| Audio profile | Yes | DataStore | Chooses source preference; hardware behavior needs device test. |
| Calibrated noise floor | Diagnostics UI | DataStore | Used by the main gate. |
| AGC preference | No | DataStore field supports it | No setting UI; Sensitive mode treats null as enabled when supported. |
| Legacy microphone threshold | No | DataStore | Only fallback for an ungated measurement; normal flow has a gate. |
| Selected instrument/preset/capo/manual/custom default | Partial dialogs/data | Not restored | Does not persist application selection. |

## 12. Architecture, lifecycle, performance, security

Architecture is pragmatic rather than layered: one large `MainActivity.kt` (about 68 KB) contains app shell and several screens, while audio, music, tuner, fretboard, capo and ear-training have independent ViewModels/services. DataStore repositories are correctly separated for settings, favourites, recents, custom tunings and training progress. There is no Room/SharedPreferences and no foreground/background recording service.

Lifecycle: `MainActivity.onStop()` stops tuner; `TunerScreen` also stops on disposal and restarts on lifecycle resume. That avoids intentional background microphone capture. The known exception is calibration cancellation described above. Process recreation retains settings and selected fretboard/capo controls through their stores/saved state but not the chosen instrument/preset.

Performance: capture buffers are preallocated, which is good. Hot-path costs include full-ring copies, Hann calculation, `samples.any`, a new measurement/diagnostics copy and Compose state update every hop, plus computationally heavy YIN. `frequencies.sorted()` allocates a small list per accepted measurement. There is no logging inside the realtime loop and no FFT; profile actual latency/CPU before optimizing.

Security/Git: manifest requests only `RECORD_AUDIO` and `VIBRATE`; no internet permission or network client is present. `.gitignore` excludes local properties, signing properties, keystores and build output. Content scan found signing-property field names/templates only; no reportable secret value is exposed. This directory is currently untracked within a broader parent Git worktree containing unrelated modifications, so no project-specific commit history can be reliably inferred. Do not add `local.properties`, signing material, APKs or generated builds.

## 13. UI/UX and localization

Compose content descriptions are provided for meter, level, neck, diagram and fretboard cells. The screens use scrollable content and Material colors, but no font-scale/talkback/contrast/device-layout validation ran. Main tuner visual neck is 430 dp high and may crowd short/landscape displays; manual device testing is needed. Some UI strings/copy are stale (`ready` instructs to press Start, but no Start control exists). English/Russian resource-key parity is complete; instrument names themselves remain hard-coded English in `InstrumentTunings`.

## 14. Unused code/resources and technical debt (do not remove in this audit)

- Unreachable capo screen/ViewModel/theory entry path.
- Unused startup video composable/view and raw MP4.
- Unused procedural `InstrumentNeckVisualization` superseded by asset visualisation.
- Unreachable manual/capo tuner methods.
- Legacy microphone threshold and never-populated diagnostic error field.
- `navigation-compose` dependency is present while navigation is hand-written local state.
- Very large `MainActivity.kt` mixes activity, permission, app shell and multiple screens.
- Existing docs make a stale percentile claim for calibration.

## 15. Device tests required

These cannot be confirmed by source review or JVM tests:

1. Permission grant/deny/permanent deny, grant via Settings and return to app.
2. Start/stop/resume/tab switch/screen off/route changes; verify exactly one microphone session and no leak.
3. E2 through E4, bass E1 and after fixing it bass B0; 7/8-string low notes, harmonics and octave errors.
4. Silence, room noise, quiet/loud/clipping inputs, calibration/recalibration/cancel, and actual gate/SNR diagnostics.
5. Auto/raw/sensitive/compatibility profile selection, AGC, speaker/wired/Bluetooth routes and devices without a microphone.
6. Tuner latency/CPU/thermal behavior on low- and mid-tier hardware.
7. Large font, TalkBack, dark/light/dynamic color, portrait and landscape layouts.
8. Ear-training `AudioTrack` playback/audio focus and microphone exercises.

## 16. Next actions

### P0 — mandatory

| Task | Why / components | Size | Dependency |
|---|---|---:|---|
| Restore a compatible JDK and run verification | Gradle/AGP environment, tests/lint/APK | XS | JDK 17 installation/selection |
| Support or clearly remove B0 profile claim | YIN range/window, bass tests, tuner copy | M | Device low-frequency test |
| Make calibration cancellation/hand-off safe | Calibrator, ViewModel ownership state, tests | M | Device lifecycle test |

### P1 — before release

| Task | Why / components | Size | Dependency |
|---|---|---:|---|
| Connect custom/default tuning state | Repository, ViewModel, mode dialog, startup restore | M | Decide persisted selection model |
| Route capo feature and wire capo to views | App navigation, tuner controls, fretboard, tests | M | Product decision to expose feature |
| Fix stale permission and instrumentation flows | MainActivity permission state, Compose UI tests | S | Device/emulator |
| Profile low-end DSP and tune cadence | Audio worker/YIN, benchmarks | M | Physical devices |

### P2/P3 — product development

- P2: explicit tuner pause/resume and clipping guidance (S).
- P2: AGC preference UI or removal of its unused persisted override (S).
- P2: accessibility/large-screen visual testing and UI refinements (M).
- P3: alternate bass/extended-guitar/ukulele tunings, import/export and structured navigation (L–XL).

## 17. Proposed roadmap

1. Establish reproducible JDK 17 build/lint/unit-test baseline and repair stale UI test.
2. Stabilize capture ownership, cancellation and permission-return behavior on a small physical-device matrix.
3. Fix low-frequency/B0 support and benchmark detection latency/CPU across guitar and bass.
4. Make custom tuning/default/capo features coherent, persist selection and expose reachable navigation.
5. Improve UX/accessibility, layouts and diagnostics guidance.
6. Extend musical profiles/features only after the core audio path has device evidence.

## 18. Final feature matrix

| Feature | Implemented | Works by code | UI | Persists | Code checked | Device test needed | Comment |
|---|---:|---:|---:|---:|---:|---:|---|
| Six-string/chromatic tuning | Yes | ✅ | Yes | Settings only | Yes | Yes | Core path implemented. |
| 7/8-string guitar | Yes | ⚠️ | Yes | No selection | Yes | Yes | Lowest notes in 40 Hz detector range. |
| 4-string bass | Yes | ⚠️ | Yes | No selection | Yes | Yes | E1 is only 1.2 Hz above minimum. |
| 5-string bass | Yes | ❌ | Yes | No selection | Yes | Yes | B0 excluded by detector minimum. |
| Ukulele / voice | Yes | ⚠️ | Yes | No selection | Yes | Yes | Requires microphone tests. |
| Alternate six-string presets | Yes | ✅ | Yes | No selection | Yes | Yes | Targets change in ViewModel. |
| Custom tuning | Yes | ⚠️ | Yes | Data itself | Yes | Yes | Default restore/custom preset broken. |
| Noise calibration | Yes | ⚠️ | Yes | Yes | Yes | Yes | Main gate uses stored value; cancel/hand-off issue. |
| A4/tolerance/sensitivity/theme | Yes | ✅ | Yes | Yes | Yes | Partly | Hardware impact needs device test. |
| Fretboard/scales | Yes | ✅ | Yes | Saved state | Yes | Yes | Capo not reflected. |
| Chords/favourites/recents | Yes | ✅ | Yes | Yes | Yes | No | Generated shapes can be unavailable. |
| Ear training | Yes | ⚠️ | Yes | Progress | Yes | Yes | Playback/mic behavior unverified. |
| Capo advisor | Yes | ❌ | No reachable UI | Saved state only | Yes | No | Code exists but is unreachable. |
| Startup video | Partial | ❌ | No | N/A | Yes | No | Dead code/resource. |
