# Countdown

Kotlin, Jetpack Compose, Glance, Room. MVVM + StateFlow. minSdk 26.

## Build
- Android Studio: open the folder and sync. The wrapper JAR is not included; if Studio asks, let it use Gradle 8.11.1.
- GitHub: push to a repo. The `Build APK` action runs the tests and uploads the APK.

## Layout
    domain/     model and TimeEngine (pure Kotlin, unit tested)
    data/       Room and the repository (the single write path)
    ui/         theme, home, editor sheet, ViewModels
    shortcuts/  dynamic shortcuts (static ones: res/xml/shortcuts.xml)
    widget/     Glance widgets, configuration screen, refresh scheduling

## How widgets update
Save or delete -> repository -> publish shortcuts -> `WidgetUpdater.refreshAll`
-> bump `refreshed_at` in each widget's Glance state -> `update()`.
The state bump forces a live Glance session to recompose and re-read the clock.

## Live seconds with Chronometer
Glance has no ticking text, so `AndroidRemoteViews` wraps a platform `Chronometer`.

    setChronometerCountDown(id, true)                                  // API 24+
    setChronometer(id, SystemClock.elapsedRealtime() + millis, null, true)

The launcher's process redraws it; the app does not wake each second.

Limits:
- It prints H:MM:SS (MM:SS under an hour). It has no days unit and can't hide hours or minutes.
  So it is used only when Hours, Minutes and Seconds are all on.
- Days is separate static text, and the Chronometer gets the remainder (24h or less).
- It does not stop at zero; it counts negative until the widget is redrawn. An alarm redraws at
  each day boundary and at the target. Without the "Alarms & reminders" permission that alarm is
  inexact and a negative value can show for a while.
- `elapsedRealtime` resets on reboot, so widgets are rebuilt on BOOT_COMPLETED.

Widgets without ticking seconds refresh at most once a minute, with a non-wakeup alarm.

## Decisions to revisit
- Progress is time elapsed since creation, not money saved. A savings goal needs its own
  current/target amount fields.
- A target is a fixed instant. Changing time zone changes the date and time shown, not the moment.
- Room only; DataStore is used just for Glance's per-widget state.
- `core-google-shortcuts` is declared as requested. The launcher menu works with `core-ktx` alone.
- Database version 1 has no migrations yet. Add one before changing the schema after release.

Fonts: Space Grotesk, Geist, Space Mono (OFL, see `licenses/`).
