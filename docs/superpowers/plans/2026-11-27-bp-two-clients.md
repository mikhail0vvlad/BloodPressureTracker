# Дневник давления: два клиента — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Two Android apps — a one-screen wheel-picker entry app for Mom and a list/report app for the son — sharing one Firestore database.

**Architecture:** One Gradle project with three modules: `:core` (domain model, Firestore + Auth, shared login UI), `:app-mom`, `:app-son`. All business rules (time slots, defaults, reminder skipping, report building, XLSX generation, PDF pagination) live in plain Kotlin functions with JVM unit tests; Android/Firebase glue is thin and verified by build + emulator smoke check.

**Tech Stack:** Kotlin 2.1.x with `org.jetbrains.kotlin.plugin.compose`, Jetpack Compose Material 3 (BOM 2025.x), Firebase BoM (Auth + Firestore), AndroidX DataStore Preferences, AlarmManager, `android.graphics.pdf.PdfDocument`, hand-written XLSX via `java.util.zip`. JUnit 4 + kotlinx-coroutines-test for tests. AGP 8.11.1 / Gradle 8.13 (already in the repo), JDK 21, SDK at `~/Library/Android/sdk` (android-36 installed).

**Spec:** `docs/superpowers/specs/2026-11-27-bp-two-clients-design.md`

## Global Constraints

- Packages / applicationIds: `app.bpdiary.core`, `app.bpdiary.mom` (label «Давление»), `app.bpdiary.son` (label «Давление — отчёты»).
- `minSdk = 26`, `targetSdk = 35`, `compileSdk = 36`, Java/JVM target 17.
- Firestore collection `measurements`; fields exactly: `systolic`, `diastolic`, `pulse` (int), `takenAt` (timestamp), `slot` (`"morning"|"day"|"evening"`), `note` (string, default `""`), `createdAt`, `updatedAt` (server timestamps).
- Slot from local time: `< 12:00` morning, `12:00–17:59` day, `>= 18:00` evening.
- Wheel ranges: systolic 70–250, diastolic 40–150, pulse 35–200. Defaults with no history: 120 / 80 / 60.
- Elevated = systolic ≥ 140 **or** diastolic ≥ 90 (son list + report only; Mom's screen shows no norm hint).
- Reminders default 09:00, 14:00, 20:00; skipped if that slot already has an entry today.
- Mom never sees: a login screen after setup, sync errors, menus. Hidden settings open on ~3 s long-press of the header.
- Undo button on Mom's «Записано» screen visible 60 s.
- Free Spark plan only: no Cloud Functions, no FCM.
- No Apache POI. No Room. No charts.
- Each app module applies `com.google.gms.google-services` **only if** its `google-services.json` exists, so the project builds without Firebase config.
- `google-services.json`, `local.properties`, `build/`, `.gradle/`, `.idea/`, `*.apk`, `.superpowers/` are git-ignored.
- All UI copy in Russian; Mom's UI: body text ≥ 22sp, wheel selected value ≥ 44sp, Save button ≥ 72dp tall.
- Commit messages end with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.

## Review Focus

1. **Saving with no internet** — Mom presses Save in airplane mode; expect «Записано» immediately and the entry later synced. Firestore `set()` Tasks never complete offline, so nothing may await them (test in Task 3).
2. **Screen left open across a slot boundary** — opened 11:58, saved 12:01, slot untouched by Mom → saved as `day` with `takenAt` = moment of Save; if Mom tapped the slot, her choice wins (test in Task 3).
3. **Double tap on Save** — two quick taps must create one record (test in Task 3).
4. **Late-evening readings and time zones** — 23:30 Moscow time must land on that local date and in `evening` in reports and reminder checks, never shifted by UTC (tests in Tasks 5 and 7).
5. **Report for a period with no readings** — still produces a valid PDF/XLSX: every day with three dash rows, averages «—», «замеров 0 из M» (tests in Tasks 7, 8, 9).

---

## File Structure

```
settings.gradle.kts                 include :core, :app-mom, :app-son
build.gradle.kts                    plugin aliases
gradle/libs.versions.toml           all versions
.gitignore
firebase/firestore.rules
README.md                           setup + install guide (rewritten)
legacy/                             old app module, excluded from build

core/src/main/java/app/bpdiary/core/
  model/TimeSlot.kt                 enum + slotOf(LocalTime)
  model/Measurement.kt              data class + isElevated
  model/Ranges.kt                   ranges, defaults, initialValues()
  data/MeasurementMapper.kt         Measurement <-> Map<String, Any?>
  data/MeasurementRepository.kt     interface
  data/FirestoreMeasurementRepository.kt
  auth/AuthRepository.kt            Firebase Auth wrapper
  ui/LoginScreen.kt                 shared email+password screen
  ui/Format.kt                      Russian date/time formatting helpers
core/src/test/java/app/bpdiary/core/...

app-mom/src/main/java/app/bpdiary/mom/
  MomApp.kt, MainActivity.kt
  entry/EntryViewModel.kt, EntryState.kt
  entry/EntryScreen.kt, SavedScreen.kt
  entry/WheelPicker.kt
  outbox/Outbox.kt                  local queue used while signed out
  outbox/OutboxStore.kt             DataStore-backed persistence
  settings/MomSettings.kt           reminder times (DataStore)
  settings/HiddenSettingsScreen.kt
  setup/SetupScreen.kt              first-run login + permissions walkthrough
  reminders/ReminderLogic.kt        pure: nextTrigger, shouldNotify
  reminders/ReminderScheduler.kt, ReminderReceiver.kt, BootReceiver.kt
app-mom/src/test/java/app/bpdiary/mom/...

app-son/src/main/java/app/bpdiary/son/
  SonApp.kt, MainActivity.kt
  list/ListViewModel.kt, ListScreen.kt, ListFormat.kt
  edit/EditScreen.kt, EditViewModel.kt
  settings/SonSettings.kt (patient name, DataStore), SettingsScreen.kt
  report/ReportModel.kt             pure: buildReport()
  report/ReportPeriod.kt
  report/PdfPagination.kt           pure
  report/PdfReportWriter.kt         PdfDocument drawing
  report/XlsxReportWriter.kt        pure zip/XML
  report/ReportScreen.kt, ReportSharer.kt
app-son/src/test/java/app/bpdiary/son/...
```

---

### Task 1: Repository bootstrap and core domain model

**Files:**
- Create: `.gitignore`, `settings.gradle.kts` (rewrite), `build.gradle.kts` (rewrite), `gradle/libs.versions.toml` (rewrite), `core/build.gradle.kts`, `app-mom/build.gradle.kts`, `app-son/build.gradle.kts`, minimal `AndroidManifest.xml` + empty-Compose `MainActivity.kt` in both apps
- Move: `app/` → `legacy/app/` (not included in settings)
- Create: `core/.../model/TimeSlot.kt`, `Measurement.kt`, `Ranges.kt`
- Test: `core/src/test/java/app/bpdiary/core/model/TimeSlotTest.kt`, `RangesTest.kt`

**Interfaces:**
- Produces:
  - `enum class TimeSlot(val firestoreValue: String, val labelRu: String) { MORNING("morning","Утро"), DAY("day","День"), EVENING("evening","Вечер"); fun next(): TimeSlot; companion object { fun of(time: LocalTime): TimeSlot; fun fromFirestore(v: String): TimeSlot } }`
  - `data class Measurement(val id: String, val systolic: Int, val diastolic: Int, val pulse: Int, val takenAt: Instant, val slot: TimeSlot, val note: String = "") { val isElevated: Boolean }`
  - `object Ranges { val SYSTOLIC = 70..250; val DIASTOLIC = 40..150; val PULSE = 35..200; val DEFAULT = Triple(120, 80, 60) }`
  - `data class Reading(val systolic: Int, val diastolic: Int, val pulse: Int)`; `fun initialReading(last: Measurement?): Reading` (last values clamped into ranges, else defaults)

- [ ] **Step 1: `git init`, write `.gitignore` (Global Constraints list), move `app/` to `legacy/app/`, commit the old state first as "chore: import legacy app" so history keeps it**
- [ ] **Step 2: Write multi-module Gradle files.** `libs.versions.toml` pins AGP 8.11.1, Kotlin 2.1.21, compose BOM, firebase BoM, datastore, coroutines, junit. App modules end with:
  ```kotlin
  if (file("google-services.json").exists()) apply(plugin = "com.google.gms.google-services")
  ```
- [ ] **Step 3: Write failing tests**
  ```kotlin
  @Test fun slotBoundaries() {
      assertEquals(TimeSlot.MORNING, TimeSlot.of(LocalTime.of(0, 0)))
      assertEquals(TimeSlot.MORNING, TimeSlot.of(LocalTime.of(11, 59)))
      assertEquals(TimeSlot.DAY, TimeSlot.of(LocalTime.of(12, 0)))
      assertEquals(TimeSlot.DAY, TimeSlot.of(LocalTime.of(17, 59)))
      assertEquals(TimeSlot.EVENING, TimeSlot.of(LocalTime.of(18, 0)))
  }
  @Test fun nextCycles() { assertEquals(TimeSlot.MORNING, TimeSlot.EVENING.next()) }
  @Test fun firestoreRoundTrip() { TimeSlot.entries.forEach { assertEquals(it, TimeSlot.fromFirestore(it.firestoreValue)) } }
  @Test fun defaultsWithoutHistory() { assertEquals(Reading(120, 80, 60), initialReading(null)) }
  @Test fun lastValuesUsedAndClamped() {
      assertEquals(Reading(135, 85, 72), initialReading(m(135, 85, 72)))
      assertEquals(Reading(250, 40, 35), initialReading(m(300, 20, 10)))
  }
  @Test fun elevated() { assertTrue(m(140, 70, 60).isElevated); assertTrue(m(120, 90, 60).isElevated); assertFalse(m(139, 89, 60).isElevated) }
  ```
- [ ] **Step 4: Run** `./gradlew :core:testDebugUnitTest` — Expected: FAIL (unresolved references)
- [ ] **Step 5: Implement the three model files**
- [ ] **Step 6: Run** `./gradlew :core:testDebugUnitTest assembleDebug` — Expected: tests PASS, both APKs build without `google-services.json`
- [ ] **Step 7: Commit** `feat: multi-module skeleton and core domain model`

---

### Task 2: Firestore repository, auth, shared login, Firebase setup docs

**Files:**
- Create: `core/.../data/MeasurementMapper.kt`, `MeasurementRepository.kt`, `FirestoreMeasurementRepository.kt`, `core/.../auth/AuthRepository.kt`, `core/.../ui/LoginScreen.kt`, `core/.../ui/Format.kt`, `firebase/firestore.rules`
- Rewrite: `README.md` (section «Настройка Firebase»)
- Test: `core/src/test/.../data/MeasurementMapperTest.kt`, `core/src/test/.../ui/FormatTest.kt`

**Interfaces:**
- Consumes: Task 1 model.
- Produces:
  - `object MeasurementMapper { fun toMap(m: Measurement, isNew: Boolean): Map<String, Any?>; fun fromMap(id: String, data: Map<String, Any?>): Measurement? }` — `takenAt` written as `java.util.Date`; read accepts `com.google.firebase.Timestamp` or `Date`; `createdAt` (only when `isNew`) and `updatedAt` = `FieldValue.serverTimestamp()`; malformed docs → `null`.
  - `interface MeasurementRepository { fun newId(): String; fun put(m: Measurement); fun delete(id: String); fun observeAll(): Flow<List<Measurement>>; fun observeLatest(): Flow<Measurement?>; suspend fun cachedBetween(from: Instant, to: Instant): List<Measurement>; suspend fun awaitPendingWrites(timeoutMs: Long): Boolean }`
    - `put`/`delete` are **fire-and-forget** (never suspend on the Task) — offline writes must not block.
    - `observeAll` ordered by `takenAt` desc; `cachedBetween` uses `Source.CACHE`.
  - `class AuthRepository(auth: FirebaseAuth) { val signedIn: StateFlow<Boolean>; suspend fun signIn(email: String, password: String): Result<Unit>; fun signOut() }`
  - `@Composable fun LoginScreen(onSignIn: suspend (String, String) -> Result<Unit>, title: String)` — error copy «Не получилось войти. Проверьте почту и пароль.»
  - `Format`: `fun dayHeader(at: ZonedDateTime): String` → `"Пятница, 27 ноября · 08:14"`; `fun shortDate(d: LocalDate): String` → `"27 ноя"`; `fun time(t: LocalTime): String` → `"08:14"`.

- [ ] **Step 1: Write failing tests**
  ```kotlin
  @Test fun roundTrip() {
      val m = Measurement("id1", 135, 85, 72, Instant.parse("2026-11-27T05:14:00Z"), TimeSlot.MORNING, "x")
      val map = MeasurementMapper.toMap(m, isNew = true).filterKeys { it !in setOf("createdAt", "updatedAt") }
      assertEquals(m, MeasurementMapper.fromMap("id1", map))
  }
  @Test fun newDocHasCreatedAt() { assertTrue("createdAt" in MeasurementMapper.toMap(sample, true)); assertFalse("createdAt" in MeasurementMapper.toMap(sample, false)) }
  @Test fun malformedIsNull() { assertNull(MeasurementMapper.fromMap("x", mapOf("systolic" to 120L))) }
  @Test fun longsFromFirestoreAccepted() { /* systolic/diastolic/pulse given as Long → Int */ }
  @Test fun dayHeaderRussian() { assertEquals("Пятница, 27 ноября · 08:14", Format.dayHeader(ZonedDateTime.of(2026,11,27,8,14,0,0, ZoneId.of("Europe/Moscow")))) }
  @Test fun shortDate() { assertEquals("27 ноя", Format.shortDate(LocalDate.of(2026, 11, 27))) }
  ```
  Configure `testOptions.unitTests.isReturnDefaultValues = true` in `:core`.
- [ ] **Step 2: Run** `./gradlew :core:testDebugUnitTest` — Expected: FAIL
- [ ] **Step 3: Implement mapper, Format (explicit Russian month/weekday arrays, not locale-dependent), repository, AuthRepository, LoginScreen**
- [ ] **Step 4: Write `firebase/firestore.rules`**
  ```
  rules_version = '2';
  service cloud.firestore {
    match /databases/{db}/documents {
      match /measurements/{id} {
        allow read, write: if request.auth != null && request.auth.uid == "FAMILY_UID";
      }
    }
  }
  ```
- [ ] **Step 5: README «Настройка Firebase»** — create project; enable Email/Password auth; add one user, copy UID; create Firestore (region `eur3`); paste rules with UID; register both Android apps (`app.bpdiary.mom`, `app.bpdiary.son`); put each `google-services.json` into `app-mom/` and `app-son/`.
- [ ] **Step 6: Run** `./gradlew :core:testDebugUnitTest assembleDebug` — Expected: PASS
- [ ] **Step 7: Commit** `feat: firestore repository, auth and login screen`

---

### Task 3: Mom entry screen — wheels, save, «Записано» with undo

**Files:**
- Create: `app-mom/.../entry/EntryState.kt`, `EntryViewModel.kt`, `WheelPicker.kt`, `EntryScreen.kt`, `SavedScreen.kt`, `MomApp.kt` (manual DI: repo, auth, outbox singletons), update `MainActivity.kt`
- Test: `app-mom/src/test/.../entry/EntryViewModelTest.kt`

**Interfaces:**
- Consumes: `MeasurementRepository`, `initialReading`, `TimeSlot.of`, `Format.dayHeader`; `Saver` (below; in this task backed directly by repository, Task 4 swaps in outbox).
- Produces:
  - `fun interface Saver { fun save(m: Measurement) }` and `fun interface Remover { fun remove(id: String) }` in `entry/`
  - `data class EntryState(val now: ZonedDateTime, val slot: TimeSlot, val slotManual: Boolean, val reading: Reading, val saved: Measurement?, val undoAvailable: Boolean)`
  - `class EntryViewModel(repo: MeasurementRepository, saver: Saver, remover: Remover, clock: Clock, zone: ZoneId, scope: CoroutineScope) { val state: StateFlow<EntryState>; fun setSystolic(v: Int); fun setDiastolic(v: Int); fun setPulse(v: Int); fun cycleSlot(); fun save(); fun undo(); fun backToEntry(); fun tick() }`
    - Initial reading from first emission of `repo.observeLatest()`; later emissions don't move wheels the user already touched.
    - `tick()` (called every 30 s by the screen) refreshes `now` and, if `!slotManual`, `slot`.
    - `save()`: ignored while `saved != null`; computes `takenAt = clock.instant()`, slot = manual choice or `TimeSlot.of(now)`; calls `saver.save`; sets `saved`, `undoAvailable = true`; launches 60 s timer → `undoAvailable = false` then `backToEntry()`.
    - `undo()`: `remover.remove(saved.id)`, back to entry with the wheels on the values that were undone.
  - `@Composable fun WheelPicker(range: IntRange, value: Int, onValueChange: (Int) -> Unit, label: String)` — LazyColumn, 3 visible rows, snap fling, centered highlight band.

- [ ] **Step 1: Write failing tests** (fake repo with `MutableStateFlow`, `TestScope`, mutable test clock)
  ```kotlin
  @Test fun defaultsWhenNoHistory()       // state.reading == Reading(120,80,60)
  @Test fun wheelsStartAtLastMeasurement() // latest emits m(135,85,72) → reading == Reading(135,85,72)
  @Test fun slotFollowsClockUntilManual() {
      // clock 11:58 Moscow → MORNING; advance to 12:01, tick() → DAY
      // cycleSlot() → EVENING; advance to 18:30, tick() → still EVENING (manual)
  }
  @Test fun savedTakenAtIsSaveMoment()    // open 11:58, save at 12:01 → saver got takenAt 12:01, slot DAY
  @Test fun doubleSaveCreatesOneRecord()  // save(); save() → saver called once
  @Test fun saveDoesNotWaitForNetwork()   // saver that never completes anything; after save() state.saved != null immediately
  @Test fun undoRemovesAndReturns()       // save(); undo() → remover got id; saved == null; reading == values saved
  @Test fun undoExpiresAfter60s()         // advanceTimeBy(59_999) → undoAvailable; advanceTimeBy(2) → false and saved == null
  ```
- [ ] **Step 2: Run** `./gradlew :app-mom:testDebugUnitTest` — Expected: FAIL
- [ ] **Step 3: Implement EntryState + EntryViewModel**
- [ ] **Step 4: Run** `./gradlew :app-mom:testDebugUnitTest` — Expected: PASS
- [ ] **Step 5: Implement WheelPicker, EntryScreen (per approved mockup, no norm hint, header tap = `cycleSlot()`), SavedScreen (green check, «Записано», «135 / 85, пульс 72», «Отменить» while `undoAvailable`)**; portrait-locked activity.
- [ ] **Step 6: Run** `./gradlew :app-mom:assembleDebug` — Expected: BUILD SUCCESSFUL
- [ ] **Step 7: Commit** `feat(mom): entry screen with wheels and undo`

---

### Task 4: Mom offline outbox, hidden settings, safe sign-out

**Files:**
- Create: `app-mom/.../outbox/Outbox.kt`, `OutboxStore.kt`, `settings/MomSettings.kt`, `settings/HiddenSettingsScreen.kt`; modify `MomApp.kt`, `EntryScreen.kt` (3 s long-press on header)
- Test: `app-mom/src/test/.../outbox/OutboxTest.kt`

**Interfaces:**
- Consumes: `MeasurementRepository`, `AuthRepository.signedIn`, `Saver`, `Remover`.
- Produces:
  - `interface OutboxStore { suspend fun load(): List<Measurement>; suspend fun save(items: List<Measurement>) }` (DataStore impl stores JSON via `org.json`)
  - `class Outbox(repo: MeasurementRepository, store: OutboxStore, signedIn: StateFlow<Boolean>, scope: CoroutineScope) : Saver, Remover { val pending: StateFlow<List<Measurement>>; fun latestPending(): Measurement? }`
    - signed in → `repo.put`; signed out → append to store.
    - When `signedIn` turns true → `repo.put` each pending, then clear store.
    - `remove(id)`: if id is pending → drop from store; else `repo.delete(id)`.
  - Entry initial reading uses the newer of `repo.observeLatest()` and `outbox.latestPending()`.
  - `class MomSettings(dataStore) { val reminderTimes: Flow<Map<TimeSlot, LocalTime>>; suspend fun setReminderTime(slot: TimeSlot, t: LocalTime) }` defaults 09:00/14:00/20:00.
  - Hidden settings screen: three time pickers; account status line («Вход выполнен» / «Не выполнен вход — записи копятся на телефоне: N»); «Войти» (shows `LoginScreen`) when signed out; «Выйти» → `repo.awaitPendingWrites(10_000)` and empty outbox; if not done, dialog «Не все записи отправлены. Всё равно выйти?».

- [ ] **Step 1: Write failing tests** (in-memory `OutboxStore`, fake repo recording puts/deletes)
  ```kotlin
  @Test fun signedInWritesThrough()          // put called, store empty
  @Test fun signedOutQueues()                // put not called, store has 1
  @Test fun queueFlushedOnSignIn()           // 2 queued, signedIn=true → 2 puts with same ids, store empty
  @Test fun queueSurvivesRestart()           // new Outbox over same store → pending has items
  @Test fun removePendingDropsFromQueue()    // queued id removed → no repo.delete, store empty
  @Test fun removeSyncedDeletesInRepo()      // signed in, save, remove → repo.delete(id)
  ```
- [ ] **Step 2: Run** `./gradlew :app-mom:testDebugUnitTest` — Expected: FAIL
- [ ] **Step 3: Implement Outbox + DataStore store; wire it as Saver/Remover in `MomApp`**
- [ ] **Step 4: Run** tests — Expected: PASS
- [ ] **Step 5: Implement MomSettings + HiddenSettingsScreen + long-press entry**
- [ ] **Step 6: Run** `./gradlew :app-mom:testDebugUnitTest :app-mom:assembleDebug` — Expected: PASS / BUILD SUCCESSFUL
- [ ] **Step 7: Commit** `feat(mom): offline outbox and hidden settings`

---

### Task 5: Mom reminders and first-run setup

**Files:**
- Create: `app-mom/.../reminders/ReminderLogic.kt`, `ReminderScheduler.kt`, `ReminderReceiver.kt`, `BootReceiver.kt`, `setup/SetupScreen.kt`; modify manifest, `MainActivity.kt`, `MomSettings` (flag `setupDone`)
- Modify: `README.md` (section «Установка на телефоны»)
- Test: `app-mom/src/test/.../reminders/ReminderLogicTest.kt`

**Interfaces:**
- Consumes: `MomSettings.reminderTimes`, `MeasurementRepository.cachedBetween`, `Outbox.pending`.
- Produces:
  - `object ReminderLogic { fun nextTrigger(now: ZonedDateTime, at: LocalTime): ZonedDateTime; fun dayBounds(date: LocalDate, zone: ZoneId): Pair<Instant, Instant>; fun shouldNotify(slot: TimeSlot, date: LocalDate, zone: ZoneId, entries: List<Measurement>): Boolean }`
    - `nextTrigger`: today at `at` if strictly after `now`, else tomorrow.
    - `shouldNotify`: true unless some entry has `slot == slot` and local date (in `zone`) of `takenAt` == `date`.
  - `ReminderScheduler.scheduleAll(context)` — one alarm per slot, request code = slot ordinal; `setExactAndAllowWhileIdle` when `canScheduleExactAlarms()`, else `setWindow(…, 10 min)`.
  - `ReminderReceiver` (`goAsync`): reads cache + outbox, `shouldNotify` → notification «Пора измерить давление» with tap → `MainActivity` extra `slot`; always reschedules that slot for tomorrow.
  - `BootReceiver`: `BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`, `TIME_SET`, `TIMEZONE_CHANGED` → `scheduleAll`.
  - Changing a time in hidden settings calls `scheduleAll`.
  - `MainActivity` with extra `slot` → `EntryViewModel` starts with that slot as manual.
  - SetupScreen (shown until `setupDone`): step 1 login; step 2 notifications permission (API 33+); step 3 exact alarms (API 31+, `ACTION_REQUEST_SCHEDULE_EXACT_ALARM`); step 4 battery optimization (`ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`) with text for Samsung «Батарея → Приложения без ограничений»; «Готово» → `setupDone = true`. Each step shows ✓ when granted; nothing blocks finishing.

- [ ] **Step 1: Write failing tests**
  ```kotlin
  val msk = ZoneId.of("Europe/Moscow")
  @Test fun nextTriggerLaterToday()  // now 08:00, at 09:00 → today 09:00
  @Test fun nextTriggerTomorrow()    // now 09:00, at 09:00 → tomorrow 09:00
  @Test fun notifyWhenSlotEmpty()    // only a DAY entry today → shouldNotify(MORNING) true
  @Test fun skipWhenSlotFilled()     // MORNING entry today → false
  @Test fun yesterdayDoesNotCount()  // MORNING entry yesterday → true
  @Test fun lateEveningLocalDate() {
      // entry takenAt 2026-11-27T20:30:00Z (= 23:30 MSK), slot EVENING
      assertFalse(ReminderLogic.shouldNotify(TimeSlot.EVENING, LocalDate.of(2026,11,27), msk, listOf(e)))
      assertTrue(ReminderLogic.shouldNotify(TimeSlot.EVENING, LocalDate.of(2026,11,28), msk, listOf(e)))
  }
  ```
- [ ] **Step 2: Run** `./gradlew :app-mom:testDebugUnitTest` — Expected: FAIL
- [ ] **Step 3: Implement ReminderLogic**
- [ ] **Step 4: Run** tests — Expected: PASS
- [ ] **Step 5: Implement scheduler, receivers, manifest entries (`POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM`, `RECEIVE_BOOT_COMPLETED`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`), SetupScreen**
- [ ] **Step 6: README «Установка на телефоны»** — build APKs, transfer, allow unknown sources, **delete the old «Дневник АД» from Mom's phone**, run setup on Mom's phone, Samsung battery step, generic step + link https://dontkillmyapp.com
- [ ] **Step 7: Run** `./gradlew :app-mom:testDebugUnitTest :app-mom:assembleDebug` — Expected: PASS / BUILD SUCCESSFUL
- [ ] **Step 8: Commit** `feat(mom): local reminders and first-run setup`

---

### Task 6: Son list, «last entry» banner, edit/delete/note

**Files:**
- Create: `app-son/.../SonApp.kt`, `MainActivity.kt` (nav: list → edit, list → report, list → settings; login gate), `list/ListFormat.kt`, `list/ListViewModel.kt`, `list/ListScreen.kt`, `edit/EditViewModel.kt`, `edit/EditScreen.kt`
- Test: `app-son/src/test/.../list/ListFormatTest.kt`

**Interfaces:**
- Consumes: `MeasurementRepository`, `AuthRepository`, `LoginScreen`, `Format`, `Ranges`.
- Produces:
  - `object ListFormat { fun row(m: Measurement, zone: ZoneId): String; fun lastEntryAgo(last: Instant?, now: Instant): String }`
    - `row` → `"27 ноя, утро, 08:14 — 135/85, пульс 72"` (slot label lower-case).
    - `lastEntryAgo`: `null` → «Записей пока нет»; < 1 h → «Последняя запись меньше часа назад»; < 48 h → «Последняя запись N ч назад»; else «Последняя запись N дн. назад».
  - List screen: banner on top, rows newest first, elevated values red; top actions «Отчёт», «Настройки».
  - Edit screen: date, time, slot (3 segmented buttons), systolic/diastolic/pulse number fields constrained to `Ranges`, note; «Сохранить» → `repo.put(m)`; «Удалить» → confirm dialog «Удалить запись?» → `repo.delete(id)`.

- [ ] **Step 1: Write failing tests**
  ```kotlin
  @Test fun rowFormat() { assertEquals("27 ноя, утро, 08:14 — 135/85, пульс 72", ListFormat.row(m(135,85,72, "2026-11-27T05:14:00Z", MORNING), msk)) }
  @Test fun agoNone() { assertEquals("Записей пока нет", ListFormat.lastEntryAgo(null, now)) }
  @Test fun agoMinutes() // now-30min → "Последняя запись меньше часа назад"
  @Test fun agoHours()   // now-5h → "Последняя запись 5 ч назад"
  @Test fun agoDays()    // now-72h → "Последняя запись 3 дн. назад"
  ```
- [ ] **Step 2: Run** `./gradlew :app-son:testDebugUnitTest` — Expected: FAIL
- [ ] **Step 3: Implement ListFormat**
- [ ] **Step 4: Run** tests — Expected: PASS
- [ ] **Step 5: Implement view models and screens; Report and Settings destinations are placeholders until Tasks 7/10**
- [ ] **Step 6: Run** `./gradlew :app-son:assembleDebug` — Expected: BUILD SUCCESSFUL
- [ ] **Step 7: Commit** `feat(son): measurement list and editing`

---

### Task 7: Report model and patient settings

**Files:**
- Create: `app-son/.../report/ReportPeriod.kt`, `ReportModel.kt`, `settings/SonSettings.kt`, `settings/SettingsScreen.kt`
- Test: `app-son/src/test/.../report/ReportModelTest.kt`, `ReportPeriodTest.kt`

**Interfaces:**
- Consumes: `Measurement`, `TimeSlot`.
- Produces:
  - `data class ReportPeriod(val from: LocalDate, val to: LocalDate) { companion object { fun week(today: LocalDate); fun month(today: LocalDate) } }` — week = `today-6..today`, month = `today-29..today`.
  - `data class SlotAverage(val systolic: Int, val diastolic: Int, val pulse: Int)`
  - `data class ReportRow(val slot: TimeSlot, val measurement: Measurement?)`
  - `data class ReportDay(val date: LocalDate, val rows: List<ReportRow>)`
  - `data class Report(val patientName: String, val period: ReportPeriod, val averages: Map<TimeSlot, SlotAverage?>, val max: Measurement?, val min: Measurement?, val filledSlots: Int, val expectedSlots: Int, val days: List<ReportDay>, val zone: ZoneId)`
  - `fun buildReport(all: List<Measurement>, period: ReportPeriod, zone: ZoneId, patientName: String): Report`
    - Keep measurements whose local date ∈ period.
    - `days`: every date from `from` to `to` ascending; for each slot in MORNING, DAY, EVENING order: its measurements by `takenAt` as rows, or one row with `measurement = null`.
    - averages: rounded (`roundToInt`) means per slot, `null` if none.
    - max: highest systolic, ties → higher diastolic; min: lowest systolic, ties → lower diastolic.
    - `filledSlots` = distinct (date, slot) with ≥ 1 measurement; `expectedSlots` = days × 3.
  - `class SonSettings(dataStore) { val patientName: Flow<String>; suspend fun setPatientName(v: String) }`; SettingsScreen with one text field «ФИО пациента» and «Выйти».

- [ ] **Step 1: Write failing tests**
  ```kotlin
  @Test fun weekAndMonth() { assertEquals(ReportPeriod(d(2026,11,21), d(2026,11,27)), ReportPeriod.week(d(2026,11,27))); assertEquals(d(2026,10,29), ReportPeriod.month(d(2026,11,27)).from) }
  @Test fun everyDayHasThreeSlotRows()     // 2-day period, 1 measurement → 2 days × 3 rows, five null
  @Test fun twoInOneSlotGiveTwoRows()      // 2 MORNING same day → rows: M, M, DAY(null), EVENING(null), ordered by takenAt
  @Test fun averagesRounded()              // MORNING 130/84/64 and 135/85/67 → SlotAverage(133, 85, 66) (132.5→133, 84.5→85, 65.5→66)
  @Test fun maxMinTieBreak()
  @Test fun filledOfExpected()             // 3 days, readings in 4 distinct slot-days (one slot has 2) → 4 of 9
  @Test fun lateEveningStaysOnLocalDate()  // takenAt 2026-11-27T20:30Z, MSK → day 27.11 EVENING row
  @Test fun emptyPeriod() {
      val r = buildReport(emptyList(), ReportPeriod(d(2026,11,1), d(2026,11,3)), msk, "Иванова М. П.")
      assertEquals(3, r.days.size); assertTrue(r.days.all { it.rows.size == 3 && it.rows.all { row -> row.measurement == null } })
      assertTrue(r.averages.values.all { it == null }); assertNull(r.max); assertEquals(0, r.filledSlots); assertEquals(9, r.expectedSlots)
  }
  ```
- [ ] **Step 2: Run** `./gradlew :app-son:testDebugUnitTest` — Expected: FAIL
- [ ] **Step 3: Implement ReportPeriod, ReportModel**
- [ ] **Step 4: Run** tests — Expected: PASS
- [ ] **Step 5: Implement SonSettings + SettingsScreen, hook into nav**
- [ ] **Step 6: Run** `./gradlew :app-son:testDebugUnitTest :app-son:assembleDebug` — Expected: PASS
- [ ] **Step 7: Commit** `feat(son): report model and patient settings`

---

### Task 8: PDF report

**Files:**
- Create: `app-son/.../report/PdfPagination.kt`, `PdfReportWriter.kt`
- Test: `app-son/src/test/.../report/PdfPaginationTest.kt`

**Interfaces:**
- Consumes: `Report` (Task 7), `Format`.
- Produces:
  - `fun paginate(dayRowCounts: List<Int>, firstPageRows: Int, otherPageRows: Int): List<List<Int>>` — returns day indexes per page; a day never splits across pages unless it alone exceeds a page (then it gets its own page(s) start).
  - `object PdfReportWriter { fun write(report: Report, out: OutputStream) }`
    - A4 portrait 595×842 pt, margins 36.
    - Page 1: centered title «Дневник самоконтроля артериального давления»; «Пациент: …» (omitted line if name blank); «Период: 01.11.2026 — 27.11.2026»; 3×2 summary grid: «Среднее утро / день / вечер» (`133/85, п. 66` or «—»), «Макс.» (red bold if elevated, with `· 14.11`), «Мин.», «Замеров» (`N из M`).
    - Table columns and widths (fraction of content width): Дата 17%, Время суток 14%, Время 11%, АД, мм рт. ст. 17%, Пульс 11%, Примечание 30%. Date cell spans the day's rows, text `"26.11, чт"`. Missing → «—». Elevated АД red bold. Thin black borders. Header row repeated on every page.
    - Footer every page: «Значения от 140/90 и выше выделены» and «стр. N из K».
    - Notes longer than the cell are wrapped up to 2 lines then truncated with «…».

- [ ] **Step 1: Write failing tests**
  ```kotlin
  @Test fun fitsOnOnePage()     { assertEquals(listOf(listOf(0,1)), paginate(listOf(3,3), 10, 20)) }
  @Test fun dayNotSplit()       { assertEquals(listOf(listOf(0,1,2), listOf(3)), paginate(listOf(3,3,3,3), 10, 20)) }
  @Test fun oversizedDayAlone() { assertEquals(listOf(listOf(0), listOf(1), listOf(2)), paginate(listOf(3,25,3), 10, 20)) }
  @Test fun emptyReportOnePage(){ assertEquals(listOf(emptyList<Int>()), paginate(emptyList(), 10, 20)) }
  ```
- [ ] **Step 2: Run** `./gradlew :app-son:testDebugUnitTest` — Expected: FAIL
- [ ] **Step 3: Implement paginate**
- [ ] **Step 4: Run** tests — Expected: PASS
- [ ] **Step 5: Implement PdfReportWriter** (`Typeface.DEFAULT` / `DEFAULT_BOLD` render Cyrillic)
- [ ] **Step 6: Run** `./gradlew :app-son:assembleDebug` — Expected: BUILD SUCCESSFUL
- [ ] **Step 7: Commit** `feat(son): PDF report`

---

### Task 9: XLSX report

**Files:**
- Create: `app-son/.../report/XlsxReportWriter.kt`
- Test: `app-son/src/test/.../report/XlsxReportWriterTest.kt`

**Interfaces:**
- Consumes: `Report`.
- Produces: `object XlsxReportWriter { fun write(report: Report, out: OutputStream) }`
  - Zip entries: `[Content_Types].xml`, `_rels/.rels`, `xl/workbook.xml`, `xl/_rels/workbook.xml.rels`, `xl/styles.xml`, `xl/worksheets/sheet1.xml`. Sheet name «Дневник».
  - Inline strings (`t="inlineStr"`), XML-escaped. Numbers as numeric cells.
  - Layout: A1 title (bold); A2 «Пациент: …»; A3 «Период: …»; rows 5–7 summary as label/value pairs; table header on row 9 (bold, bordered), same six columns as PDF but АД split into «Верхнее» and «Нижнее» numeric columns (7 columns total); date cell merged vertically per day (`<mergeCells>`); elevated values red bold; missing → «—».
  - Column widths set via `<cols>`.

- [ ] **Step 1: Write failing tests** (unzip output with `ZipInputStream`)
  ```kotlin
  @Test fun hasAllParts()          // 6 entry names present
  @Test fun containsValuesAsNumbers() // sheet1.xml contains <c r="D10" …><v>135</v>
  @Test fun escapesXml()           // note "a<b & c" appears as "a&lt;b &amp; c"
  @Test fun mergesDateCells()      // 1-day report → <mergeCell ref="A10:A12"/>
  @Test fun cyrillicUtf8()         // patient "Иванова" found when decoding entry as UTF-8
  @Test fun emptyReportValid()     // 2 empty days → 6 data rows with "—", mergeCells count 2
  ```
- [ ] **Step 2: Run** `./gradlew :app-son:testDebugUnitTest` — Expected: FAIL
- [ ] **Step 3: Implement XlsxReportWriter**
- [ ] **Step 4: Run** tests — Expected: PASS
- [ ] **Step 5: Commit** `feat(son): XLSX report`

---

### Task 10: Report screen, sharing, end-to-end check

**Files:**
- Create: `app-son/.../report/ReportScreen.kt`, `ReportSharer.kt`, `app-son/src/main/res/xml/file_paths.xml`; manifest `FileProvider` (`${applicationId}.fileprovider`, `cache-path reports/`)
- Test: `app-son/src/test/.../report/ReportFileNameTest.kt`

**Interfaces:**
- Consumes: `buildReport`, `ReportPeriod`, `PdfReportWriter`, `XlsxReportWriter`, `SonSettings.patientName`, `MeasurementRepository.observeAll`.
- Produces:
  - `fun reportFileName(period: ReportPeriod, ext: String): String` → `"Дневник_АД_2026-11-01_2026-11-27.pdf"`
  - `ReportSharer.share(context, file, mime)` — `ACTION_SEND` chooser, MIME `application/pdf` or `application/vnd.openxmlformats-officedocument.spreadsheetml.sheet`, `FLAG_GRANT_READ_URI_PERMISSION`.
  - ReportScreen: period choice «Неделя» / «Месяц» / «Свои даты» (Material3 `DateRangePicker`), format «PDF» / «Excel», button «Сформировать и отправить»; if patient name blank, inline hint «Укажите ФИО в настройках» (does not block). Writing on `Dispatchers.IO`.

- [ ] **Step 1: Write failing test** `fileName()` asserting the example above and `.xlsx` variant
- [ ] **Step 2: Run** `./gradlew :app-son:testDebugUnitTest` — Expected: FAIL
- [ ] **Step 3: Implement reportFileName, ReportSharer, ReportScreen, FileProvider**
- [ ] **Step 4: Run** `./gradlew test assembleDebug` — Expected: all tests PASS, both APKs build
- [ ] **Step 5: Emulator smoke check** (needs both `google-services.json`; if absent, record that this step was skipped): install both APKs on an emulator; Mom app: setup → save 135/85/72 → «Записано» → appears in son app list within seconds; airplane mode → save → «Записано» shown → disable airplane → entry appears; son app: generate PDF and XLSX for «Неделя», open via share sheet in a viewer and check against the approved mockup
- [ ] **Step 6: Commit** `feat(son): report screen and sharing`
