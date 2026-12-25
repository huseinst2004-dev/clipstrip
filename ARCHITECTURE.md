# ClipStrip: architecture, policy and performance notes

## 1. Why "intercept Paste" is not possible (Android 10+)

- There is no API to observe or hook another app's Paste tap. The context menu belongs to that app's process.
- Since Android 10, `ClipboardManager` listeners and `getPrimaryClip()` only work for (a) the app with input focus and (b) the **default IME**. A background service gets callbacks with a null or empty clip.
- Android 12+ shows a toast when an app reads the clipboard. Android 13+ shows a preview chip and honours `EXTRA_IS_SENSITIVE`. The default IME is exempt from the toast.
- An `AccessibilityService` could detect focus and clicks, but Google Play restricts it to genuine accessibility tools. A clipboard manager is not accepted, so it risks rejection or removal. Not used.

**Recommended UX:** ClipStrip is the user's keyboard (or the strip sits on top of a full keyboard). When a field gets focus, the last 10 copies are already visible above the keys. One tap commits the text via `InputConnection.commitText`. This is faster than long-press, then Paste. It is the only fully supported route that both captures in the background and inserts text.

**Fallback:** a notification action opens a floating card. Because a normal app cannot inject text into another app, a pick copies the text back to the system clipboard and the user taps the normal Paste.

## 2. Structure

```
domain/   ClipItem, ClipboardRepository (interface), MAX_ITEMS = 10
data/     Room entity/DAO/DB, ClipboardRepositoryImpl (StateFlow hot cache, write-through)
ClipboardWatcher   one capture path used by the IME and the service
ime/      ClipboardIme  (InputMethodService)
ui/       ClipStripView (plain Views, shared by IME and overlay)
overlay/  OverlayPopup  (WindowManager)
service/  ClipboardMonitorService (foreground, specialUse)
MainActivity       Compose setup screen only
```

## 3. Edge cases handled

| Case | Handling |
|---|---|
| Blank or whitespace copy | rejected in `add()` |
| Consecutive duplicate / OEM double callback | `mutex` + head comparison |
| Older duplicate | removed and re-inserted at the top |
| More than 10 | `take(10)` in cache + `trim()` in the same DB transaction |
| Huge copy | capped at 20,000 chars |
| Images / URIs | ignored (`text/*` only; no ContentResolver on the main thread) |
| Password managers | `android.content.extra.IS_SENSITIVE` skipped |
| Password fields | strip hidden in `onStartInputView` |
| Background read blocked | `SecurityException` and null clip handled |
| Backup leak | `allowBackup=false` plus a no-backup rules file |
| Overlay permission revoked | `addView` wrapped, `canDrawOverlays` checked |

## 4. Play Store notes

- IME: declare in the Data Safety form that clipboard text is stored on the device only. There is no INTERNET permission, so none can be sent out. Do not log keystrokes.
- Foreground service type `specialUse` (Android 14+) needs a Play Console declaration and a short justification. The manifest subtype string is a starting point.
- `SYSTEM_ALERT_WINDOW` needs a user-visible reason. The overlay appears only on explicit user action.
- Do not add AccessibilityService for this app.

## 5. Performance checklist

- [x] The IME renders from the in-memory `StateFlow.value` before any collect. Disk is never on the show path.
- [x] The cache is warmed in `Application.onCreate` on Dispatchers.IO.
- [x] The strip is plain Views with at most 10 chips: no Compose first-frame cost inside the IME, no RecyclerView.
- [x] `submit()` skips identical lists.
- [x] No animations: `windowAnimations = 0`, `dimAmount = 0`, no ripple or transitions.
- [x] Chip text is `take(160)` before measuring.
- [x] All DB work is on Dispatchers.IO. The main thread only mutates a small list.
- [x] `startForeground` is called in `onCreate`. The IME-only mode needs no service at all, so there is zero battery cost.
- [ ] Before release, check with Perfetto or `adb shell dumpsys gfxinfo` that the keyboard's first frame is under 50 ms. Add a Baseline Profile if cold start is slow.

## 6. Not verified

`assembleDebug` builds successfully (AGP 9.3.1, Gradle 9.6.0, Kotlin 2.2.21, Room 2.8.3). It has **not been run on a device**. Test on API 29+ and 33+. The release build (R8) has not been tried.
