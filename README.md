# Run Sheet

Run Sheet is an offline running order for the Light Phone III. Save named running orders on the phone and use them to work through an event one cue at a time.

1. From **Saved runs**, tap **Create run** and name your running order. Open **Edit running order** to add each cue’s planned time, title and any note. Tap **Planned time**, enter four digits on the number pad (for example, `0930`), and tap **Apply** before saving the cue. Use the arrows to move a cue and tap its title to edit or delete it.
2. Tap **Start run** when the event begins. **Advance** brings up the next cue, and **Back** returns to the previous cue. Tap **Finish run** on the last cue.
3. During a run, tap **Order** to review the full running order. Tap a cue and confirm **Go to cue** to jump forward or back. A jump keeps the saved cue times and delay adjustments. A shifted cue shows its scheduled and original planned times side by side.
4. Tap **Delay**, select **Minutes** to enter a number on the keypad, then tap **Apply** and **Apply delay**. Delays add to any adjustment already applied. **Restore planned times** restores the original times for the current and upcoming cues. Cues before the current position keep their adjusted times.
5. Tap **Saved runs** to switch running orders. Each run keeps its own cue position and adjustments. Reopening the app resumes the selected run or shows Saved runs if you left the list open.
6. From **Saved runs**, tap the **cogwheel** beside a run to rename, duplicate or delete it. A duplicate keeps the cue order and planned times and starts fresh. After finishing a run, **Run again** resets its progress and timings.

**Keep screen awake** is off by default. You can turn it on on the ready screen or from **Order** during a run. It applies to active run screens while the app is visible.

Upgrading from version 0.1.0 keeps the original running order, including progress and adjustments, under **My running order**.

Planned times use a 24-hour clock. An adjusted time such as `00:05 (+1d)` falls on the following day. A fresh installation starts with an empty saved runs list. There are no accounts or internet permissions.

## Build

Use JDK 17 and Android SDK Platform 36. The project includes the official [Light SDK](https://github.com/lightphone/light-sdk) at commit `24301e94360594e74378b940666eec5b1422bbf0`. Point `ANDROID_HOME` at your Android SDK or set `sdk.dir` in an untracked `local.properties` file.

```sh
./gradlew -DlightSdk.toolOnly=true :tool:assembleDebug :tool:testDebugUnitTest :tool:lintDebug
```

The debug APK is generated under `tool/build/outputs/apk/debug/`. For handset installation, see the [Light sideloading guide](https://github.com/lightphone/light-sdk/tree/24301e94360594e74378b940666eec5b1422bbf0/docs/sideloading).

## Prepare on a computer and send over USB

1. Open [Run Sheet Editor](Run%20Sheet%20Editor.html) as a local file in a desktop browser on macOS, Windows or Linux. Use **Load Sunday sample** to try the editor, or **Open saved file** to edit an earlier export. Choose **Download Run Sheet JSON** when you are ready. The [fictional Sunday service](Sunday%20Service.runsheet.json) is also available as a ready-to-upload file.
2. On LightOS v610 or later, sign in to the [Light Dashboard](https://dashboard.thelightphone.com/), select your Light Phone III and add Run Sheet from the **Toolbox Library** once it is listed. Open **Toolbox → Run Sheet** and connect with a USB data cable when Live Connection prompts you.
3. In **Upload run sheets**, choose the JSON file you saved from the editor. You can use **Check imports** there to validate the upload.
4. Open **Saved runs → Imports** on the phone to check the result. Then open the new running order from **Saved runs**. Once the transfer completes, you can unplug and run the event offline.

For a private development build, Light documents **Settings → Developer → Tool Manager** as an alternative to the Dashboard flow. [Light’s sideloading guide](https://github.com/lightphone/light-sdk/tree/main/docs/sideloading)

The editor uses browser file open and download. It needs no server, installation or Run Sheet account. USB availability on any computer depends on Light’s Dashboard Live Connection and its support for that system and browser. [LightOS release notes](https://support.thelightphone.com/hc/en-us/articles/360031105751-Software-Versions-Change-Log)

An upload accepts a UTF-8 Run Sheet JSON file up to 1 MB, with 1–200 cues. Each cue uses a 24-hour time, a title of up to 120 characters, and an optional note of up to 1,000 characters. A repeated upload of the same running order is recognised even if the filename changes. Edit the name or cues to import a new copy, or use **Duplicate** for an existing saved run. You can remove processed files from the Tool Manager upload folder after checking the result. Removing an upload leaves the saved run on the phone.

Light’s templates provide an upload file browser and a fixed form. The stand-alone editor supports adding and reordering cue rows. [Tool Manager templates](https://github.com/lightphone/light-tool-manager/tree/main/composeApp#templates)
