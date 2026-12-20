# Android Layout Inspector for DSH

A sidebar panel for DeepSeek Harness that inspects a connected Android device over ADB:

- live screenshot with node highlighting;
- native **View hierarchy** from `dumpsys activity top`;
- optional **semantics hierarchy** from `uiautomator dump`, loaded on demand;
- live mirror mode (H.264 over `screenrecord`, decoded with WebCodecs) for a continuously moving preview;
- node properties, bounds, state flags, search, and a copyable UiSelector;
- multi-device selection, auto-refresh, and friendly ADB diagnostics.

The panel appears as a new icon in the left sidebar. Selecting it opens the inspector in the main column.

## Live mirror

The preview header has a **Live mirror** button. It opens a same-origin streaming response backed by:

```text
adb exec-out screenrecord --output-format=h264 --bit-rate 8000000 --time-limit 180 -
```

The browser parses Annex B NAL units, converts each access unit to AVCC, and decodes it with `VideoDecoder`/`Canvas`. No external player, ffmpeg, or scrcpy binary is required. `screenrecord` is limited to 180 seconds per invocation, so the client reconnects automatically when a segment ends.

Live mode is view-only by itself. The preview header now also has two mouse modes:

- **Inspect** — dashed outlines are drawn for the current native View tree, with hover highlighting; clicking selects the node and reveals it in the tree.
- **Control** — clicking the preview sends `input tap`, dragging sends `input swipe`; Back and Home buttons are provided in the footer. Live mirror starts automatically when Control is selected.

Inspect overlays are refreshed from `/bounds` about every 0.7 seconds, so they follow scrolling and animation at a few frames per second. This is an ADB polling rate, not the 60 fps video rate. A Flutter-Inspector-style frame-synchronized overlay would require in-app instrumentation; `uiautomator` semantics dumps are intentionally slower and remain on demand.

While the semantics tab is active, the client does not poll continuously. It schedules one quiet dump about 1.2–1.5 seconds after the last input or native-tree change, and skips replacing the tree when its signature is unchanged. If the tree did change, the old selection/expansion is cleared and rebuilt. This keeps control interactions from fighting a full `uiautomator` dump on every tap.

`uiautomator` has no public "query this node" operation, so the dump itself is still a full hierarchy; the UI only renders the expanded branches. A genuinely lazy subtree protocol would require in-app instrumentation or the private Studio inspector transport.

Control input is written to one long-lived `adb shell` per device instead of starting a new adb process for every tap. Device discovery is cached briefly, and the shell is closed after 60 seconds of inactivity or plugin unload.

If WebCodecs is unavailable, or the current window is protected by `FLAG_SECURE`, the snapshot mode remains available. For the smoothest mirror, turn off **Auto refresh** while live mode is active.

## Why ADB rather than Android Studio's private inspector

Android Studio's live Layout Inspector uses a private, versioned transport tied to the IDE. This plugin intentionally uses public device surfaces over the same ADB channel Android Studio uses, so it works with any running Studio, without Studio, and for both View and Compose apps:

| Data | Source |
|---|---|
| Screenshot | `adb exec-out screencap -p` |
| Live mirror | `adb exec-out screenrecord --output-format=h264 -` → WebCodecs |
| Focused component | `adb shell dumpsys window` → `mCurrentFocus` |
| Native View tree | `adb shell dumpsys activity <focused-component>` → `View Hierarchy:` |
| Semantics tree | `adb shell uiautomator dump` |
| Device/app facts | `getprop`, `wm density`, the focused `ACTIVITY` line |

`dumpsys activity top` is used as a fallback when the focused window has no activity dump (for example a system overlay).

This also means the panel never needs to attach a debugger to the app process and does not require a debug build.

## Requirements

- Android SDK Platform-Tools (`adb`) on `PATH`, or an `adbPath` plugin setting.
- A device connected by USB or wireless debugging, with USB debugging authorized.
- The device unlocked and the target screen reasonably stable. Screen animations can delay `uiautomator`; the native View tree and screenshot still work.

## Configuration

The bundle row accepts these optional values when configured in the profile patch:

```yaml
adbPath: ''          # optional explicit path to adb / adb.exe
serial: ''           # optional preferred device serial
commandTimeoutMs: 15000
```

The panel itself also remembers the last selected device in browser storage. `adbPath` is useful when `adb` is installed outside `PATH`; the plugin checks common Android SDK locations first and then probes `PATH`.

## Development

The package lives at:

```text
plugins/dsh-android-layout-inspector/
├─ index.js              Host routes (devices, snapshot, semantics, screenshot)
├─ client.js             Browser module (sidebar icon + inspector page)
├─ lib/inspector.js      ADB capture and hierarchy parsers
├─ cordis.patch.yml      Bundle patch
├─ locale/{en,zh}.json   Plugin Manager metadata
└─ icon.svg              Plugin artwork
```

Host routes:

```text
GET /api/android-layout-inspector/devices
GET /api/android-layout-inspector/snapshot?serial=...
GET /api/android-layout-inspector/semantics?serial=...
GET /api/android-layout-inspector/bounds?serial=...
POST /api/android-layout-inspector/input?serial=...
GET /api/android-layout-inspector/live?serial=...
GET /api/android-layout-inspector/screenshot/<id>.png
```

All routes pass through the Host connection trust fence.

## Agent device loop

The bundle also registers the global `android_device` tool. An agent can:

1. Edit workspace code with its normal file tools.
2. Build with the workspace's Gradle wrapper through the shell tool.
3. `android_device` → `install` the APK, then `launch`/`start` it.
4. `tap`, `swipe`, `key`, or `text` to drive the app.
5. `screenshot` or `layout`, then `read_image` the returned `.dsh-device/*.png` path to inspect the result.

This closes the loop between the workspace, the connected device, and the inspector without a manual “download/copy screenshot” step.

## Limitations

- `FLAG_SECURE` windows produce no screenshot; the tree still renders. The panel retries `screencap` through a device file before reporting the ADB error, and offers a “Capture again” action.
- The semantics tab is on demand because `uiautomator` waits for the window to become idle and can take several seconds on animated screens.
- Live mirroring requires Chromium's `VideoDecoder` (WebCodecs) and a device where `screenrecord --output-format=h264 -` is available. It reconnects after each 180-second screenrecord segment.
- Semantic rows show their text first and keep the class name as a secondary label, so a long English string is not cut down to a few letters by the class column.
- When the native tree's aspect ratio does not match the screenshot (for example during a rotation or a video window), the panel prefers the semantics tree and disables overlays on the native tree rather than drawing misplaced highlights.
- Android Studio's own live inspector protocol is not used; this is an ADB-native inspector built for stable operation inside DSH.
- Large native hierarchies are capped at 8,000 nodes per capture.
