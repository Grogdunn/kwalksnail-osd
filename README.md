<p align="center">
  <img src="docs/logo.png" alt="kwalksnail-osd logo" width="128" />
</p>

# Walksnail OSD

[![CI](https://github.com/Grogdunn/kwalksnail-osd/actions/workflows/ci.yml/badge.svg?branch=master)](https://github.com/Grogdunn/kwalksnail-osd/actions/workflows/ci.yml) [![Release](https://github.com/Grogdunn/kwalksnail-osd/actions/workflows/release.yml/badge.svg)](https://github.com/Grogdunn/kwalksnail-osd/actions/workflows/release.yml) [![Latest release](https://img.shields.io/github/v/release/Grogdunn/kwalksnail-osd)](https://github.com/Grogdunn/kwalksnail-osd/releases/latest) [![License: GPL-3.0](https://img.shields.io/badge/License-GPL--3.0-blue.svg)](LICENSE) [![GitHub Sponsors](https://img.shields.io/github/sponsors/Grogdunn)](https://github.com/sponsors/Grogdunn) [![Ko-fi](https://img.shields.io/badge/Ko--fi-Support-FF5E5B?logo=kofi&logoColor=white)](https://ko-fi.com/Grogdunn)

Walksnail OSD is a desktop app that draws the flight-controller OSD from a Walksnail Avatar DVR onto the recorded video.

It replaces [Walksnail OSD Tool](https://github.com/avsaase/walksnail-osd-tool) by Alexander van Saase and the other authors of that project. The last release is [v0.3.0](https://github.com/avsaase/walksnail-osd-tool/releases/tag/v0.3.0) (23 March 2024), and the project is no longer maintained. This app reads the same DVR files. The OSD format, the PNG font atlas, and the placement of glyphs on a frame follow that tool, and both projects are licensed under the GNU GPL version 3. See [Credits](#credits) and [NOTICE](NOTICE).

This project is independent of Walksnail and Caddx.

## Feedback and bug reports

Testers are very welcome — especially on macOS, Linux, and with different flight controllers, goggle firmwares, or Caddx Ascent DVR files.

If you run into a bug or an unexpected result, please [open an issue](https://github.com/Grogdunn/kwalksnail-osd/issues/new) and include:

- **App version** and **OS** (Windows, macOS arm64/x64, or Linux).
- **Hardware / firmware** (goggles, VRX, and flight controller firmware such as Betaflight, INAV, ArduPilot, or Quicksilver).
- **Log file**: attach `kwalksnail-osd.log` from:
  - Windows: `%USERPROFILE%\.kwalksnail-osd\logs\kwalksnail-osd.log`
  - macOS / Linux: `~/.kwalksnail-osd/logs/kwalksnail-osd.log`
- **What happened** vs what you expected, and **sample files** (`.osd` / `.srt` or a short clip) if you can share them.

## What the app does today

- Opens a Walksnail DVR `.mp4`, the matching `.osd`, and a PNG OSD font. Drag and drop, paste, or a typed path work too.
- Keeps a local font library and picks the font for the flight controller in the `.osd`.
- Fills in files that share the same name in the same folder.
- Opens a folder of clips, or several MP4s, and burns them joined or one file each.
- Draws the OSD on the video frame you select.
- Shows the video resolution, frame rate, frame count, duration, and codec.
- Shows the flight-controller tag, the number of OSD frames, and the OSD duration.
- Writes a new MP4 with the OSD drawn into the frames, and keeps the audio.
- Draws the Walksnail `.srt` fields you choose on the preview and on the burned video. Caddx Ascent lines and Avatar debug lines are read too.
- Exports the OSD on its own: chroma key, ProRes 4444, VP9 with alpha, or a PNG sequence.
- Scales the output to 720p, 1080p, 1440p, or 4K, and draws the OSD at that size.
- Remembers your settings between runs.
- Follows the system language, or the one picked in **Settings → Language**. The interface is available in English, Italian, Spanish, German, French, and Simplified Chinese.

The downloadable builds include a Java runtime and the FFmpeg libraries used to read the video and to write H.264. You do not install Java. H.265 export needs an `ffmpeg` on your PATH that includes `libx265`. The bundled libraries do not include that encoder. The Linux JavaCV binary includes `libsvtav1` and `libaom-av1` for AV1. If the chosen `ffmpeg` has neither software AV1 encoder, export asks you to install one or to use H.264.

OSD fonts are PNG atlases, the same kind that Betaflight, INAV, and similar tools export. Built-in SNEAKY_FPV fonts are included, and you can still bring your own. See [Fonts](#fonts).

English is the fallback when the language is not one of those six. The Simplified Chinese text has not been reviewed by a native speaker yet. Chinese needs a CJK system font: Windows and macOS have one; on Linux install for example `fonts-noto-cjk`.

The window is one scrolling column: **1 · Source files**, the preview, then **2 · OSD font** beside an **Output** summary. The export button stays pinned at the bottom. The Output summary shows the output resolution and a one-line summary of codec, encoder, and bitrate. A saved OSD offset other than 0, 0 is shown there too, with **Reset**; turning advanced options off goes back to a normal burn. **Change output settings…**, **Show advanced options**, or **Settings → Advanced options** opens the export mode, the OSD offset, the speed correction, the codec, the bitrate, and the encoder. The SRT controls appear when an `.srt` is open or advanced options are on.

## Fonts

Built-in OSD fonts by SNEAKY_FPV are included: the current official Walksnail catalog for Betaflight, INAV 5–9, ArduPilot, ArduPilot Custom, and Quicksilver, including Night, Conthrax, Hemi and the other families. The font menu shows a small preview drawn with that font's own glyphs. Custom fonts are still supported.

**Import ZIP…** and **Import folder…** add a font pack to the library. A goggles SD card `/userfont` folder is read through its `font_update.ini`, which names each font and its 720p and 1080p PNGs. Other PNGs are grouped by name, with size suffixes such as `_24`, `_36`, `_hd`, or `_1080p` removed, and their tile size is read from the image. Files that are not OSD font atlases are skipped. The PNGs are copied into the app settings folder, under `fonts/`, so the pack can be deleted afterwards. **Remove** deletes a font you imported. Built-in fonts stay.

**Automatic** picks a font tagged for the flight controller in the `.osd` (BTFL, INAV, ARDU, KISS, ULTR). The tag comes from the font name, the PNG names, or the folder names. Without a match it falls back to an untagged font, then to any font, including the built-in SNEAKY_FPV packs. The variant is the tile size closest to the output height: 720p uses 24×36 tiles, 1080p 36×54, 1440p 48×72, 4K 72×108. Pick another library font, or **Load PNG…** a single file, to override it. A preview of the selected font is drawn under the menu, and each menu row has its own preview.

The SNEAKY_FPV fonts are free for personal use and included with permission. They are not covered by the GPL of this program. Credit: [SNEAKY_FPV](https://sites.google.com/view/sneaky-fpv). [Support SNEAKY_FPV](https://www.buymeacoffee.com/SNEAKYFPV). The font licence is in the app (**Font licence** on the font card) and ships with every download as `SNEAKY_FPV_FONTS_LICENCE.txt`, next to `SNEAKY_FPV_FONTS_README.txt`.

## Burn

**Burn** reads the MP4, draws the OSD on each frame at the `.osd` timestamp, and writes `{name}_with_osd.mp4`. Audio is copied when the source has any. The save dialog opens in the source clip's folder, and choosing the source video itself is refused. When the export ends, the full path is shown with **Open video** and **Show in folder**. Progress shows an estimated time left. If Burn is disabled, a line above it says what is missing. Opening another MP4 also loads the `.osd` and `.srt` next to it, so the previous flight's files never stay selected. Left/Right step the preview one frame, Shift+Left/Right ten frames.

**Output resolution** is Original, 720p, 1080p, 1440p, or 4K. The width follows the source aspect ratio and is rounded up to an even number. Each frame is scaled first, then the OSD and the SRT line are drawn on the scaled frame, so the glyphs stay sharp. OSD-only export keeps the source size.

Choose H.264, H.265, or AV1 and a bitrate from 1 to 80 Mbps. **Auto (same as the source)** is on by default: it reads the bitrate of the source video and scales it by the change in pixel count, so a 1080p clip at 30 Mbps exported to 720p gets 14 Mbps. When the source bitrate is unknown, Auto uses 40 Mbps. **Encoder** offers Automatic, Software, or one hardware encoder that has already encoded a short test clip on this machine. Automatic uses the first hardware encoder that passes that test, and otherwise the software encoder. The test result is cached until the app exits. If the chosen hardware encoder fails while opening or while writing the file, Burn retries with the software encoder, writes that in the window, and logs it. A progress bar and **Cancel** stay on screen, and the window does not freeze. The labels follow the system language.

Only encoders compiled into the ffmpeg Burn actually runs are offered, and only after the test encode succeeds. A name in `ffmpeg -encoders` is not enough: a missing driver or a missing GPU drops the encoder.

The packaged JavaCV build is `org.bytedeco:ffmpeg:8.1.2-1.5.14` without the `gpl` classifier. Checked against the published jars:

- Linux x86_64, by running the binary: NVIDIA NVENC (`h264_nvenc`, `hevc_nvenc`, `av1_nvenc`), VAAPI (`h264_vaapi`, `hevc_vaapi`, `av1_vaapi`, libva is in the jar), and Intel QSV (`h264_qsv`, `hevc_qsv`; this jar does not list `av1_qsv`). QSV loads Intel's `libmfxhw64.so.1` at runtime, which the jar does not ship. VAAPI needs a render node such as `/dev/dri/renderD128` and uploads frames with `format=nv12,hwupload`. NVENC needs the NVIDIA driver (`libcuda.so.1` and `libnvidia-encode.so.1`) and takes `nv12`. Software AV1 is `libsvtav1`, with `libaom-av1` as the fallback.
- Windows x86_64, from the strings in `avcodec-62.dll`: NVENC and QSV. No VAAPI and no VideoToolbox.
- macOS arm64, from the strings in `libavcodec.62.dylib`: Apple VideoToolbox (`h264_videotoolbox`, `hevc_videotoolbox`). No NVENC, QSV, or VAAPI.

AV1 uses the same probe: `av1_nvenc` (Ada / RTX 40 and later), `av1_vaapi`, `av1_qsv`, and `av1_amf` when the chosen ffmpeg lists them and the test encode succeeds. Apple VideoToolbox has no hardware AV1 encoder, so that button is not offered for AV1. Software AV1 prefers `libsvtav1` (preset 8) and falls back to `libaom-av1` (`-cpu-used 6`). AV1 recipes stay in `.mp4` without the H.264 High profile and without the HEVC `hvc1` tag. The CUDA overlay path (`overlay_cuda` + NVENC) also applies to `av1_nvenc`; `-pix_fmt` stays off that command, as with H.264 and HEVC.

AMD AMF (`h264_amf`, `hevc_amf`, `av1_amf`) is not in any of those JavaCV builds, and it is not in Ubuntu's ffmpeg either. Burn still knows the AMF command line, but the button appears only when the ffmpeg selected for that codec lists the encoder and the test encode works. That is a third-party ffmpeg on `PATH` which also has the software encoder for that codec, because that binary is preferred to the JavaCV one. On Linux, AMD and Intel GPUs go through VAAPI, not AMF. The Linux JavaCV build also contains V4L2 mem2mem and Vulkan encoders; Burn does not offer them.

Hardware bitrate follows the slider. NVENC uses VBR with that bitrate as the cap, preset `p4`, and tune `hq`. VAAPI uses VBR. QSV and VideoToolbox use the bitrate directly (VideoToolbox with constant bitrate and hardware only, `-allow_sw 0`). AMF, when present, uses peak-constrained VBR. H.264 hardware asks for the High profile. HEVC hardware tags the file `hvc1`. Software stays `yuv420p` with the same bitrate flag as before.

Offset X and Y move the OSD in pixels. **Center** frames the glyphs of the current preview frame. With playback correction on, for Walksnail firmware up to 32.37.10, OSD timestamps are scaled by `video duration / OSD duration`.

The encoder is the `ffmpeg` binary from the JavaCV native libraries, the same binary the app images ship. If that binary does not start, the app uses `ffmpeg` on `PATH`. If neither runs, Burn says how to fix it.

For H.264 the app prefers `libx264` when the chosen binary has it, and otherwise uses `libopenh264` from the JavaCV build. OpenH264 follows the requested bitrate less closely. H.265 needs `libx265`. AV1 prefers `libsvtav1`, then `libaom-av1`. The hardware encoders above are probed on that same binary. If H.264 is written by the JavaCV binary and H.265 or AV1 by an ffmpeg on `PATH`, each one is probed on its own. Auto bitrate stays the source bitrate scaled by pixel count, for every codec.

## Several clips

**Open folder...** lists every `.mp4` in that folder. The `.osd` and the `.srt` with the same name are attached to each clip. **Open several videos (batch)…** does the same for the files you pick, including files from more than one folder. Reorder the list, untick a clip to leave it out, or restore A→Z order. The total duration counts the ticked clips. A folder is read in the background; the first clip is previewed when it is done. A clip with no `.osd`, such as an earlier `_with_osd.mp4` output, starts unticked.

**Join into one video** writes `<first>_joined.mp4`. The included clips need the same frame rate. If the sizes differ, **Adapt different resolutions** is on by default: each clip is scaled to the first included clip, keeping the aspect ratio, and the empty space is black. The OSD is drawn on that target frame. Turn the option off and Burn stays disabled until every included clip has the same size. A clip uses the global offset, or its own offset when **Own OSD offset** is checked. Audio is AAC. A clip with no audio, or with audio shorter than the picture, gets silence for the missing part.

**Convert each separately** writes `<name>_with_osd.mp4` for each included clip into a folder you choose. An existing file, or another clip with the same name, is named `_2`, `_3`, and so on. A clip that fails does not stop the others. Cancel keeps the files that already finished, and starting the batch again into the same folder burns only the clips that are not done yet (a finished file that was deleted or changed counts as not done). If every clip is already done with the same settings, nothing is burned and a message says so; change a setting or pick another folder to burn them again. Different sizes and frame rates are allowed, because each file is independent.

## OSD only

The **Mode** row is in **OSD position and timing**, under advanced options. **Burn** writes the video with the OSD on it. The other modes draw the OSD on an empty frame for the length of the open video, or of the first included clip when a folder is open. Batch mode does not offer this export.

- **Chroma key** fills the frame with a color you choose. Magenta is the default. Glyphs and the SRT line are drawn with hard edges, so a keyer can drop the background.
- **ProRes 4444** writes a `.mov` with an alpha channel.
- **VP9 alpha** writes a `.webm` with an alpha channel.
- **PNG sequence** writes `osd_000001.png` and the following frames, with alpha, into a folder. The app estimates the size from the raw frame and asks before writing.

## SRT overlay

A Walksnail `.srt` adds flight time, sky and ground battery, signal, latency, bitrate, and distance to the preview and to the burned video. Caddx Ascent files use `Hz:` in place of `CH:`. Avatar debug files add MCS, ground and sky SNR, and temperatures. A debug file turns MCS and SNR on and turns signal, bitrate, and distance off. A file with no Walksnail or Caddx telemetry is rejected. Position is a percentage of the frame, from 0 to 100. Scale runs from 10 to 60 and is relative to a frame height of 1080. Each field can be hidden. Distance turns itself off when no cue reports a distance above zero.

The text is opaque light gray. Walksnail OSD Tool draws the same color with alpha 10. The vertical position is the top of the text.

## Settings

Language, codec, encoder, bitrate, output resolution, advanced options, the font library and the chosen font, the last folder, the OSD offset, the speed correction, and the resolution adaptation are saved to `settings.properties` in:

- Windows: `%APPDATA%\kwalksnail-osd`
- macOS: `~/Library/Application Support/kwalksnail-osd`
- Linux: `$XDG_CONFIG_HOME/kwalksnail-osd`, or `~/.config/kwalksnail-osd`

The file is written to a temporary file and moved into place, so a crash does not leave half a file. A missing or unreadable file starts with the defaults, and a single bad value falls back to its default without touching the others. Delete the folder to reset the app.

## Screenshots

One video open. Source files are at the top, the preview is below them, and **Export video with OSD** stays at the bottom. The font and the output summary follow the preview further down.

![Main window with one video open](docs/screenshots/main-window.png)

A folder of clips, with the clip list expanded. The join or separate choice sits in the folder header, and the list shows about two and a half compact rows with its own scroll.

![Folder mode with the clip list expanded](docs/screenshots/folder-mode.png)

Advanced options, top: the OSD font and the output summary, then output resolution, codec, automatic bitrate, and encoder on the left, and the export mode, OSD offset, and speed correction on the right.

![Advanced options: output, OSD position and timing](docs/screenshots/advanced-options.png)

Advanced options, bottom: video and OSD details, and the SRT position, scale, and fields.

![Advanced options: video and OSD details and SRT data](docs/screenshots/advanced-options-details.png)

The export modes in **OSD position and timing**: Burn, chroma key, ProRes 4444, VP9 alpha, and a PNG sequence.

![OSD-only export modes](docs/screenshots/export-modes.png)

## Download

Download the zip for your system from [GitHub Releases](https://github.com/Grogdunn/kwalksnail-osd/releases). A release created from a `v*` tag starts as a draft. Download it from the release page once it is published. Tag names that produce a release look like `v1.2.3`.

These builds are not signed or notarized.

### Windows (x64)

1. Download `kwalksnail-osd-windows-x64.zip`.
2. Unzip it and open the `kwalksnail-osd` folder.
3. Run `kwalksnail-osd.exe`.

SmartScreen shows "Windows protected your PC" for this unsigned program. Choose **More info**, then **Run anyway**.

### macOS (Apple Silicon and Intel)

1. Download `kwalksnail-osd-macos-arm64.zip` on Apple Silicon, or `kwalksnail-osd-macos-x64.zip` on an Intel Mac.
2. Unzip it and open `kwalksnail-osd.app`.

Gatekeeper blocks the unsigned app the first time. Control-click the app, choose **Open**, then **Open** again. The same approval is under **System Settings → Privacy & Security → Open Anyway**.

### Linux (x64)

1. Download `kwalksnail-osd-linux-x64.zip`.
2. Unzip it and open the `kwalksnail-osd` folder.
3. Run `./bin/kwalksnail-osd`.

The executable is not signed.

## Use the preview

1. Keep the DVR `.mp4` and the `.osd` file that Walksnail wrote beside it. Keep the original file names. An `.srt` file with the same name can sit in that folder too.
2. Start Walksnail OSD.
3. Open the `.mp4`. When the `.osd` and the `.srt` share that file name and that folder, the app selects them too.
4. Open the PNG OSD font.
5. The first frame is drawn with its OSD once the video, the `.osd` and the font are loaded. Move the frame slider to see another moment.

During a burn or an OSD export, the preview, the frame counter, the time and the slider follow the output every 100 frames. In folder and batch mode they show the frame of the clip being burned, and that clip is highlighted in the list. The slider can't be moved while a burn runs. When the burn ends or is cancelled, the slider stays on the last frame shown. Move it to see any frame again.

You can also open each file from the **File** menu or from the file list. In English the menu entries are **Open MP4 video...**, **Open OSD file...**, **Open SRT subtitles...**, and **Open OSD font...**. Those labels follow the system language.

## Build from source

The project needs JDK 25.

Start the app:

```
./gradlew run
```

On Windows, run `gradlew.bat run`.

Build an app image for the machine you are on:

```
./gradlew createDistributable
```

On Windows, run `gradlew.bat createDistributable`.

## Support

If this project is useful, you can support the work on [Ko-fi](https://ko-fi.com/grogdunn) or [GitHub Sponsors](https://github.com/sponsors/Grogdunn).

## License

Walksnail OSD is free software under the GNU General Public License version 3 only. The full text is in [LICENSE](LICENSE).

Walksnail OSD Tool identifies the same license as `GPL-3.0` and does not grant a later version, so this project does not grant one either.

You may run, study, share, and modify this program. If you distribute a modified version, license that version under GPL-3.0 and keep the notices in [NOTICE](NOTICE).

The packaged FFmpeg libraries are a separate work. Builds include `org.bytedeco:ffmpeg:8.1.2-1.5.14` without the `gpl` classifier. That is Bytedeco's LGPL build of FFmpeg: it contains OpenH264 (`libopenh264`) and it does not contain `libx264` or `libx265`. Those libraries keep their own licenses. The GPL-3.0-only grant of this program does not replace them. Details are in [NOTICE](NOTICE).

## Credits

The OSD file reader, the PNG font-atlas reader, and the placement of glyphs on a frame are a Kotlin translation of the matching code in [Walksnail OSD Tool](https://github.com/avsaase/walksnail-osd-tool) (`backend/src/osd` and `backend/src/font`).

Walksnail OSD Tool is copyright its authors. The package metadata names [Alexander van Saase](https://github.com/avsaase) as the author. The Git history also records these contributors:

- [Maksym Motorny](https://github.com/mmotorny)
- [Janez Troha](https://github.com/dz0ny)
- [Marcelo Bezerra](https://github.com/mmosca)
- [Viacheslav Zhivetyev](https://github.com/vmzhivetyev)

Copyright (C) 2026 [Lorenzo Caenazzo](https://github.com/Grogdunn) for this repository, including the desktop UI, the video reader, and the packaging.

No font files, icons, or other media from Walksnail OSD Tool are included here.
