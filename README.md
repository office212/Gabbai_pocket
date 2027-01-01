# Pocket Shul Gabbai · גבאי כיס

An Android app for the gabbai of any shul, anywhere. Zmanim and candle lighting for the exact spot where you are, prayer times that follow the sun, an announcement board for phone and television, a still screen for Shabbat, and a private ledger of aliyot and pledges. In Hebrew and English, and entirely offline.

| Home | Shabbat Mode | English, dark | Your own design |
| --- | --- | --- | --- |
| ![Home screen in Hebrew: date, parasha, next prayer, candle lighting](docs/home-he.webp) | ![Shabbat Mode: every time and announcement on one still black screen](docs/shabbat-he.webp) | ![Home screen in English with the dark theme](docs/home-en-dark.webp) | ![Theme builder with a live preview](docs/theme-he.webp) |

![Television display, readable from across the sanctuary](docs/tv-he.webp)

The pictures are rendered from the app by its own tests. The names in them are invented; the app itself starts empty.

## What it does

**Times for your place**
- On first opening it asks for your location and calculates everything for that point. You can also search about 65,000 cities and towns in Hebrew or English, drag a pin on an offline map, or type latitude, longitude, elevation and time zone.
- Several saved places, each with its own prayer times, a home place, and switching at any moment. Every screen, widget and reminder follows at once.
- Your minhag: minutes for candle lighting, when Shabbat ends (minutes, seasonal minutes or degrees), nightfall, dawn, Mincha and Maariv rules, nusach, Israel or diaspora, and the parasha schedule.
- Prayer times at a fixed hour or relative to a zman, by weekday, Shabbat, Yom Tov, Rosh Chodesh, fast days and more. A change for one week ends by itself.

**Shabbat and the sanctuary**
- Shabbat Mode: one still, high-contrast screen that holds everything, with text sized to fit. The display stays on, the orientation is locked, the system bars are hidden, and leaving takes a long press.
- Television display in landscape, in three layouts. On Shabbat it does not move or change.
- Widgets for the next prayer, candle lighting and Shabbat times, and an optional line on the lock screen.

**For the gabbai**
- Congregants with aliyot, pledges, donations, dedications, part payments, balance and history. Deleting asks first and can be undone.
- Announcements in both languages: pinned, scheduled by date, shown or hidden on Shabbat, with a preview of the phone and the television.
- Yahrzeits, and birthdays and anniversaries if you want them, by Hebrew date. Reminders never come on Shabbat or Yom Tov.
- Weekly summary, open pledges and top donors, as PDF or CSV.

**Your own design**
- Fifteen built-in themes, and a builder for colours, cards, corners, fonts, sizes, spacing, header picture and logo.
- Separate themes for the app, home, Shabbat Mode and television. Themes are part of the backup.
- Light, dark, high contrast and large text. Colours are adjusted so that text always stays readable.

## Privacy

- The app has **no internet permission**. It cannot send anything, and every build is checked for this.
- No account, no server, no advertising, no tracking. Your location stays on the device.
- Android's cloud backup is switched off for the app. The only copies are the backup files you save yourself. They are plain JSON and **not encrypted**: anyone holding one can read the names and amounts in it, so keep them somewhere safe.
- A backup is checked completely before anything is replaced, and the previous data is kept so that a restore can be undone.

## About the times

Times are calculated on the device with the standard solar equations and rounded to the strict side. The tests compare them with [KosherJava](https://github.com/KosherJava/zmanim), which is not part of the app, for twelve cities over two years, and compare the Hebrew calendar, holidays and parasha over 100 years or more.

Weather, mountains and buildings change what the eye sees, and opinions differ. Leave a margin, and ask your rabbi which opinions to follow.

## Building

You need JDK 21 and the Android SDK, with `ANDROID_HOME` set or `sdk.dir` in `local.properties`.

```sh
./gradlew assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest      # all tests; pictures of every screen go to app/build/screens
./gradlew lintDebug
```

If a `debug.keystore` lies in the project folder it signs debug builds; otherwise Gradle uses its own key. Android 7.0 (API 24) and later are supported.

| Folder in `com.pocketshul.gabbai` | Contents |
| --- | --- |
| `core` | Hebrew calendar, sun, zmanim, holidays, parasha and prayer rules. No Android code. |
| `data` | Database, settings, backup, place list and reports |
| `design` | Themes and the readable palettes made from them |
| `ui` | Screens, in Jetpack Compose |
| `glance` | Widgets, lock screen and reminders |

`tools/` holds the scripts that made the place list, the map and the font files.

### Automatic builds

Every push is tested and linted, and its debug APK can be downloaded from the run under *Actions*. To sign all debug builds with one lasting key, add a base64 keystore as the secret `DEBUG_KEYSTORE_BASE64` (store and key password `android`, alias `androiddebugkey`).

### Releases

Push a tag such as `v2.0.0`, or run the *Release* workflow by hand with a tag name. The debug APK appears under *Releases* for direct download. To publish a signed APK and app bundle as well:

1. Make an upload key once and keep it safe; without it, installed apps can never be updated:
   `keytool -genkeypair -keystore release.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000`
2. Add the repository secrets `RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD` and `RELEASE_KEY_PASSWORD`, and `RELEASE_KEY_ALIAS` if the alias is not `upload`.

## Licence

No open-source licence has been chosen for the app's own code yet, so all rights are reserved by the owner of this repository. Bundled third-party material keeps its own licence; see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
