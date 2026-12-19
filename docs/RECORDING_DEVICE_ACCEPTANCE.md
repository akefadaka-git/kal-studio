# Recording lifecycle correction — Android device acceptance plan

## Scope boundary

This verification applies only to the recording lifecycle correction on `feat/android-foundation`. It does not include sermon autosave, sermon editor behavior, navigation/ViewModel restructuring, playback redesign, or other deferred P1 architecture work.

## State contract

- `IDLE`: no active recording session.
- `STARTING`: start requested; recorder initialization is not yet confirmed.
- `RECORDING`: emitted only after `MediaRecorder.start()` succeeds.
- `STOPPING`: stop requested; file finalization and Room persistence are pending.
- `STOPPED`: recording file was finalized and its Room row was inserted.
- `FAILED`: startup, finalization, or persistence failed; UI exposes a retry path and diagnostic detail.
- `RECOVERED`: service teardown successfully finalized a non-empty file and persisted it with recovery state.

The screen subscribes to package-scoped service status broadcasts. It must not infer successful recording from a button tap. Microphone permission denial and foreground-service startup exceptions must never leave the UI in `RECORDING`.

## Device matrix

Run on at least one physical device at the minimum supported API level (26) and one current Android device (API 34+; target SDK 36). Record model, Android version/API, build SHA, test date, and tester for every run.

## Acceptance scenarios

1. **Clean start and stop:** grant microphone permission, start from the visible app, confirm transition through Starting to Recording, confirm persistent foreground notification, stop, wait for Saved, and verify a non-empty `.m4a` file plus exactly one Room library entry.
2. **Playback/persistence smoke check:** navigate away and back, confirm the recording remains listed by the existing library, and play it using the existing playback path. Do not redesign playback in this task.
3. **Permission denied:** deny microphone permission; confirm a clear failure message, no active notification/session, and a working retry after granting permission in Android Settings.
4. **Recorder startup failure:** simulate microphone contention or unavailable microphone hardware; confirm the service reports Failed, cleans up the partial output, and the UI never displays Recording.
5. **Stop/finalization failure:** interrupt or simulate a recorder stop failure; confirm the UI does not report Saved and the failure is visible.
6. **Background after successful start:** start while the app is visible, then lock the device or switch apps; confirm recording continues under the foreground-service notification. Return and stop normally.
7. **Repeated lifecycle:** complete three consecutive start/stop cycles; verify each creates one distinct file and one Room row, with no stale active state.
8. **Service teardown recovery:** exercise a controlled service teardown while recording; if Android invokes service destruction and finalization succeeds, verify one row with recovery state `recovered`. Do not assume `onDestroy` is guaranteed on process kill; separately record any OS-kill outcome as an observed limitation, not a passing recovery test.
9. **Notification permission variation:** on API 33+, repeat with notification permission denied; verify the service behavior and Android system foreground-service disclosure, without treating a hidden drawer notification as proof that recording stopped.

## Evidence to retain

- Exact source commit SHA and APK SHA-256.
- Device model, Android/API version, permission choices, and test timestamps.
- Screen recording or screenshots for Starting, Recording, Failed, and Saved states.
- Foreground-service notification observation.
- Room row/file existence, byte size, playback result, and recoveryState.
- Logcat filtered to `RecordingService`, `MediaRecorder`, `ActivityManager`, and foreground-service permission/start errors.
- Any failure must include reproduction steps and relevant log excerpt; do not rerun successful cases.

## Exit criteria

All applicable scenarios pass on both physical devices; no false-positive Recording state, orphaned active notification, duplicate Room rows, zero-byte saved files, or silent startup failure remains. CI is a separate gate and must be run only after this patch has been reviewed as coherent and locally testable.
