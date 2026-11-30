# CalcNote — 0.4.0

A native Android notebook calculator derived from [Buckwheat](https://github.com/danilkinkin/buckwheat). Working name, not an official Buckwheat release. Android 10+ (API 29). Kotlin + Jetpack Compose.

## What it does
- Basic decimal arithmetic, live preview, percentages, previous-answer recall and backspace. The five-row NumberHub-inspired keypad uses the original Buckwheat colors, typography and press animations; dedicated bracket and sign-change keys have been removed.
- Each press of `=` stores one calculation in the active block. Tap the Buckwheat label icon below the result to expand an inline note editor. Notes save as you type; Done or dismissing the system keyboard closes the editor. Legacy tags are converted to plain note text on loading, and new tags are no longer supported.
- Double-tap AC to leave the previous block (including any draft) in history and start a new block. A single tap clears the live display to zero, preserving saved calculations and the previous answer. Blocks and drafts are automatically persisted on the device. AC clears the current expression, not the block. Hold backspace to clear.
- Tap a saved calculation to edit, copy or delete it. Edits replace only that line; later independent calculations are not recomputed. Press an operator after equals to continue from the last result. The curved recall arrow (beside AC) inserts the most recent completed result, including across blocks and app restarts.
- Open history by tapping the clock at the lower left of the calculation area or dragging down from the keypad or non-scrolling area. Drag up on history to return. Scrollable lists retain ordinary scrolling; continue dragging past the relevant list edge to change screens. Search, filter, pin, reopen, share, copy and delete blocks.
- Settings are accessible in History. Light, dark and system themes, with original wallpaper-based dynamic colors or Buckwheat's original orange palette.

### Calculation conventions
Standard operator precedence. Percent is a postfix fraction, e.g. `200 × 10% = 20`, while `200 + 10% = 200.1`. For a 10% increase use `200 × 1.1`. Arithmetic uses BigDecimal DECIMAL128 (34 significant digits). A block's displayed result is the latest saved calculation, not a sum of all rows. Explicitly calculate the total when needed.

## Build online (no Android Studio)
1. Extract the ZIP and create a new GitHub repository (private is fine for personal use).
2. Upload the **contents** of this folder to the repository root, including hidden `.github/workflows/build.yml`. If you use GitHub web upload, ensure the hidden `.github` folder is included or create the workflow file manually with the provided contents.
3. In GitHub, open Actions → Build Android APK → Run workflow (or push to main/master to trigger it).
4. Open the successful run, download the `CalcNote-debug` artifact, unzip, and install `app-debug.apk` on Android. Allow installation from the source if Android asks. The APK is debug signed; it is for testing, not production release. Different runners may generate different debug keys, requiring a reinstall and risking local data loss; use a persistent signing key for future releases.

## Local build (optional)
Requires JDK 17, Android SDK 36 and Gradle 8.14.3. This source export does not include a Gradle wrapper executable or JAR. Run `bash scripts/prepare-font.sh` to retrieve the exact original font asset at the pinned upstream commit (SHA-256 verified). If you already have the original ZIP, run `bash scripts/prepare-font.sh /absolute/path/to/buckwheat-master.zip` instead. Then:

```sh
gradle :app:testDebugUnitTest :app:assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`. Android Studio is optional.

## Provenance and licenses
Based on the user's Buckwheat source snapshot `4b60102db5293059aadb7be22bf6390ae4b345a7` (August 24, 2025). Original developer: Danil Zakhvatkin and [contributors](https://github.com/danilkinkin/buckwheat/graphs/contributors). Original GPL v3 text is retained in LICENSE. This derivative source is also GPL v3. Changes include replacing budgeting with a decimal calculation engine, local calculation block data model, new activity, note editor, adapted history gesture and build configuration. Original `KeyboardButton`, typography, shape, color helpers, palette generator and selected icon vectors retained. The original `TopSheetLayout` was coupled to budgeting view models, so the history interaction is a screen-wide gesture with nested-scroll edge handling rather than that exact component. The original comment editor was likewise coupled to expenses; the block-level inline editor adapts the original label icon, 250 ms fade and size transition, and text input/Done action, without tag suggestions. Manrope is licensed separately under SIL OFL 1.1; font preparation restores the original user-supplied asset or fetches it from upstream.

## Verification / limitations
Pure Kotlin arithmetic, display/AC, ANS insertion and swipe-direction smoke tests pass locally; XML files parse. The complete Android build, UI and on-device persistence have not been tested in the development environment because it has no Android SDK or Gradle and no network access. GitHub Actions is provided to verify this version; the user reported that an earlier version built and ran successfully. Double-tap AC and the history gestures still need on-device testing. The five-row keypad is based on the supplied NumberHub screenshot with the bracket key replaced by answer recall. The display is now full-width without an enclosing card. The calculator title is removed, the note sits below the result and the history button sits at the lower left above the keypad. The system text keyboard replaces the numeric keypad during editing. The note animation and IME behavior have not been verified on Android. The current interface text is English. Data is local only and there is no backup/sync or migration from Buckwheat. Layout and accessibility should be tested on actual phones, especially small screens and large font settings. No scientific or conversion modes.
