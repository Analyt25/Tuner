# Guitar Tuner — Full Application Audit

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
