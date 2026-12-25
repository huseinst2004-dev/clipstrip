# ClipStrip

An Android keyboard (IME) written in Kotlin that keeps the last 10 things you copied in a strip above the keys. One tap inserts an item into the focused field.

## Why a keyboard

Android 10+ lets only the focused app and the default keyboard read the clipboard, and there is no API to hook another app's Paste button. Being the keyboard is the only fully supported way to both capture copies in the background and insert text. See [ARCHITECTURE.md](ARCHITECTURE.md) for the policy details and edge cases.

## Features

- Last 10 text copies, newest first; blank and duplicate copies are skipped.
- Copies marked sensitive (password managers) are skipped, and the strip is hidden in password fields.
- Local only: no INTERNET permission, backup disabled.

## Build

```
gradle assembleDebug
```

AGP 9, Gradle 9, Kotlin 2.2, Room 2.8.

## Status

It builds, but it has **not been run on a device yet**. Test on Android 10+ and 13+ before relying on it.
