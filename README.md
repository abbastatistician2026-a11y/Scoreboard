# Game Night Scorer

An **offline** Android app for recording team scores at a live team event.
No internet permission, no login, no ads, no analytics. Everything is stored on the phone.

Kotlin · Jetpack Compose · Material 3 · Room (SQLite) · min Android 8.0 (API 26)

## What it does

* **Events** – create, rename, reopen and delete game nights (name + date).
* **Teams** – 4 by default ("Team 1"–"Team 4"); rename, pick a colour, add/remove (2–8).
* **Game library** – add, edit, duplicate, reorder and delete games. Each game has a name, rules,
  optional timer, optional rounds and one of four scoring types:
  * **Tap buttons** – custom quick buttons (label + points, e.g. "Correct +10", "Cup touched −1")
  * **Rank** – rank the teams 1st…Nth; points come from an editable table (10/7/5/3)
  * **Count** – type a number, it is multiplied by points per item
  * **Manual** – type any + or − number
* Six starter games are preloaded (all editable): Head, Shoulders, Knees, Cup · Blindfolded Cup Walk ·
  Blind Throw and Catch · Guess What I'm Drawing · Guess It (rounds Song/Company/Place) · Balance and Build the Cups.
* **Live scoring screen** – big team-coloured cards, swipe or tap to change game, countdown timer with
  vibration + beep, **Undo last**, **Rules** sheet. The screen stays awake and survives rotation.
* **Scores** – ranked totals, bar chart, per-game table, **Reveal winner** with confetti.
* **History** – every point change is a log entry; tap one to edit or delete it.
* **Data safety** – every tap is saved instantly; deleting an event, team or game asks first;
  JSON backup/restore; share results as CSV or as a leaderboard image through Android's share sheet.

## How to use it (quick start)

1. **Games** (top right of the home screen) – look at / edit the games. Tap a game to change its rules,
   timer and scoring. Use ▲▼ to reorder.
2. **New event** – give it a name. On the setup screen rename teams, tap the colour dot to change colour,
   and choose/reorder the games for tonight. Tap **Start scoring**.
3. **Score** – tap the big buttons on a team's card. Each tap is saved immediately.
   * Rank games: tap a place on each team's card, then **Save ranking**. Saving again replaces the old ranking.
   * Count games: type a number (or use − / +) and tap **Add**.
   * Made a mistake? **Undo last** removes the latest action (a whole ranking counts as one action),
     or open **History** to edit any entry.
4. **Scores** → **Reveal winner** for the big finish. Share the results as CSV or an image.
5. **⋮ menu on the home screen** → *Save backup (JSON)* / *Restore backup* / dark-light theme.

## Install the app on your phone (no computer needed)

The easiest way is the GitHub Actions workflow in `.github/workflows/build-apk.yml`:

1. Push this repository to GitHub (or use *Run workflow* on the **Actions** tab → **Build debug APK**).
2. Open the finished run and download the **GameNightScorer-debug-apk** artifact (a zip containing `app-debug.apk`).
3. Unzip it, copy `app-debug.apk` to your phone and open it.
4. Android will ask to allow installing from this source – allow it for your file manager / browser, then tap **Install**.
   (Debug builds are signed with a debug key, so Play Protect may show a harmless "unknown developer" notice.)

## Build it yourself

You need JDK 17+ and the Android SDK (platform 34). With Android Studio just open the folder and press Run.
From the command line:

```bash
./gradlew assembleDebug        # APK ends up in app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest    # runs the tests
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Create a `local.properties` file with `sdk.dir=/path/to/Android/Sdk` if Gradle cannot find the SDK.

## Tests

`app/src/test` runs on your computer (Robolectric, no phone needed):

* `ScoreFlowTest` – creates an event, scores with **every** scoring type, undoes actions, and checks the
  leaderboard totals; also ties, rounds, team limits, delete/cascade rules, entry editing, reordering,
  JSON backup round-trip and CSV output.
* `UiSmokeTest` – drives the real screens: new event → setup → tap-scoring → undo → rules → leaderboard → reveal winner,
  and opens the game editor.

## Code map

```
app/src/main/java/com/gamenight/scorer/
  MainActivity.kt          single activity
  data/                    Room tables (Entities), queries (AppDao), rules (Repository),
                           game helpers (GameModel), starter games, JSON backup
  logic/                   ScoreCalc (totals/rankings, pure Kotlin), Export (CSV, image, share)
  ui/                      one file per screen + theme, timer, confetti, navigation
```

How scoring works: there is no "score" column anywhere. Every point change is a row in `score_entries`;
totals are always the sum of those rows. That is why history, editing and undo are simple and always consistent.

## Notes

* The only permission is `VIBRATE` (for the timer alarm). There is no `INTERNET` permission.
* Deleting a game from the **library** also removes it from all events and deletes the scores recorded for it
  (the app asks first). Removing a game from a single event only affects that event.
* A backup restore **replaces** all data in the app.
