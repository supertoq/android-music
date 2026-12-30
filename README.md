<p align="center">
  <picture>
    <source
      media="(prefers-color-scheme: dark)"
      srcset="metadata/en-US/images/music-icon-hell-rund.svg">
    <source
      media="(prefers-color-scheme: light)"
      srcset="metadata/en-US/images/music-icon-dunkel-rund.svg">
    <img
      src="metadata/en-US/images/music-icon-dunkel-rund.svg"
      width="160"
      alt="Music icon">
  </picture>
</p>

<h1 align="center"><b>Music</b></h1>
<h4 align="center">Offline music player for audiophiles who value privacy and a plain design</h4>
   

This repository is my personal continuation of version 0.3.5 of HKr's [Music](https://git.hnet.sh/hkr/music/releases/tag/v0.3.5) player, with changes and features tailored to my preferences. The artist page has been redesigned, with artist images and separate pages for the most-played and recently played tracks. It also adds visual customisations and extensive configuration options, displays lyrics from .lrc files over the album cover in the player, and includes a few other improvements, such as crossfeed for headphones and its own home-screen widgets.  

Changes in this repository are my own; they are not part of the original project and are not endorsed by its author.

Please refer to the original repository for the upstream project, its author and its licence.


## Overview

**Music** plays the audio files in the folders you choose and nothing else. It has no Internet permission, doesn't ask for access to your storage or media, and keeps nothing about you: the library, playlists and settings stay on the device. It is built for people who keep their own collection – FLAC, hi-res and DSD included – and want a great player that respects it.  
Under the hood, Music uses Media3 ExoPlayer for decoding, gapless playback, the queue and the media session. _HKr's_ own audio path adds ReplayGain, a parametric equaliser and bit-perfect USB output, plus ALAC and DSD support that Media3 lacks.

## Screenshots

<img src="metadata/en-US/images/Screenshots/preview01.png" width="220"/> <img src="metadata/en-US/images/Screenshots/preview02.png" width="220"/>  
<img src="metadata/en-US/images/Screenshots/preview03.png" width="220"/> <img src="metadata/en-US/images/Screenshots/preview07.png" width="220"/> 

## Features

### Library

- **Your folders only**: Add the folders with your music through Android's folder picker; Music sees nothing else on the phone
- **Albums, artists, genres and playlists**: Four views in the order you choose, opening on the one you pick or the last one used; albums group by album and album artist, with compilations and multi-disc albums grouped properly. Albums, artists and genres have section headers that follow the sort order: letters, years, or this year's months for Recently added
- **Search**: Albums, artists, tracks and playlists at once, ignoring diacritics
- **Scanning**: New and changed files are picked up on every start, or only on demand with manual scan; very short files (sounds, voice notes) can be left out
- **Covers**: The cover embedded in each file, or else an image named `cover`, `folder`, `front` or `album` (JPEG, PNG or WebP) from the track's folder, or from the album folder when the discs are in subfolders such as `CD1` or `Disc 2`
- **Artist pictures**: An image named after the artist or `artist` (JPEG, PNG or WebP) in the artist's folder above the album folders, shown in the Artists view and on the artist page
- **Artist pages**: The artist's picture, shown large with a tap, their most played and recently played tracks, their albums with the year, and the albums of others they appear on
- **Lyrics**: (Off by default) Shown over the cover from local .lrc files in the album's folder or its LRC subfolder, matched by track number, artist and title, title or file name; synced lyrics follow the playback, plain text scrolls; text size and background opacity in Settings 
- **Play counts**: Tracks you listen to at least halfway are counted, with the time of the last listen, for a Most played sort and an artist's most played and recently played tracks – nothing more. Counting can be switched off and the counts reset; they can also be saved to a file of their own and imported again, keeping the higher count of each track

### Playback

- **Formats**: FLAC, ALAC, AAC, MP3, Ogg Vorbis and Opus, with gapless playback; DSD (DSF and DSDIFF) converted to PCM, or sent unconverted as DoP over bit-perfect output
- **Sound path**: The output button in the volume bar opens the Output page, which shows the path of the sound: the file and how it is decoded, what Music does to it (DSD conversion or DoP, ReplayGain, the equaliser, crossfeed, the volume), its level, and what the device receives – and, when a USB DAC with bit-perfect output on goes through the system mixer, the reason why. The file, ReplayGain, DSD, equaliser, crossfeed, level meter and system volume steps open pages of their own
- **ReplayGain**: Track, album or automatic, with a pre-amp for files without tags and clipping prevention
- **Equaliser**: Parametric, up to 20 peak and shelf bands with a pre-amp and a response curve; your own presets, and import and export of Equalizer APO text (the format AutoEq publishes)
- **Crossfeed**: For headphones, set for each device in three levels (Light, Medium, Strong) after Jan Meier, Chu Moy and bs2b; stereo only, bypassed for bit-perfect output
- **Level meter**: The level leaving Music, before the volume, as a step on the Output page; its page shows both channels with held peaks, with tiles leading to the equaliser's pre-amp and ReplayGain's clipping prevention
- **System volume**: Android's volume in dB and percent, as a step on the Output page; its page has a precise volume slider with a mute key and a Hi-Fi knob that mirrors the slider
- **Output devices**: Music remembers the outputs it has played on – the speaker, wired and Bluetooth headphones, USB DACs – and each can have its own equaliser preset and crossfeed level, applied when playback switches to it; listed in Settings > Output devices. Bluetooth devices are told apart by name, so no extra permission is needed
- **Bit-perfect output**: With a USB DAC, the audio goes out unchanged at each file's own sample rate, bypassing the system mixer; switched on for each DAC separately on its page in Settings > Output devices, which also shows the formats the DAC accepts
- **Queue**: Reorder, remove with Undo, save as a playlist; albums, artists, genres and tracks can be added to its end, and it can be opened with a swipe up below the play button
- **Now playing**: Cover, lyrics, codec label (on the cover, between cover and title, or off), the ReplayGain applied or bit-perfect output, seek bar, volume with the output in use (which opens the sound path), and the track's tags
- **Soft pause and play**: Play fades in over 100 ms and Pause fades out over 150 ms, smoother than Android's own very short transition; unmuting with the app's mute key fades in over 400 ms; on by default, can be switched off, and left out with bit-perfect output

### Playlists

- **Your own playlists and Starred**, kept in the app
- **Import and export** of M3U, M3U8, PLS and XSPF; unavailable tracks keep their place and come back when found

### Interface

- **Custom look** instead of the original Material 3 Expressive design; a plain, flat style with a dark or light theme, two accent colours you can choose, square covers and small rounded corners throughout, and a choice of app icons
- **Home-screen widgets**: Designed from scratch, Now playing as a record sleeve, a playlist on a cassette whose reels turn during playback and a player that grows from a mini player to the whole player
- **Languages**: English (US), English (UK) and Polish (unverified)

### Settings

- **Backup and restore** of settings, playlists, equaliser presets and remembered devices to a file you choose, also offered on the first start; when restoring, you choose what to take over: settings, playlists or equaliser; play counts are saved and imported separately

## Requirements

- Android 14 (API level 34) or higher
- Music files in a folder on the device or on an SD card

## Building a debug APK

Set the Android SDK path in `local.properties` (`sdk.dir=…`) first, unless Android Studio or `ANDROID_HOME` already provides it.

```bash
git clone https://github.com/supertoq/android-music
cd android-music
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Unit tests run with `./gradlew test`.

> **Note:** A debug build is signed with an automatically generated debug key and is meant for testing, not for distribution. See [Configure build variants](https://developer.android.com/build/build-variants).

## Releases

The release APK carries the following signing certificate fingerprint (SHA-256):

```
25:1A:8D:98:E5:EB:EE:10:45:31:4C:06:6C:0C:43:CD:41:EE:2A:C0:C3:43:09:62:4B:76:98:36:F9:CB:70:DA
```
The current version is available under [Releases](https://github.com/supertoq/android-music/releases/latest).

## Security warnings

Music is signed with my own key, which app stores and security apps don't know yet. Because of that, Android or Google Play Protect may warn about an unknown developer when you install it, and some virus scanners (for example Avira) may flag the app as 'suspicious'.

These warnings come from the unknown signature, not from anything the app does. Music has no Internet permission, collects no data, and its full source code is available in this repository.

You can check that your APK is the one I released by comparing its signing certificate with the SHA-256 fingerprint under Releases above.

## Contributing

If you'd like to contribute to the original project, please see https://git.hnet.sh/hkr/music.

## Tech stack

- **Language**: Kotlin 2.5
- **Min SDK**: Android 14 (API 34), **target SDK**: API 37
- **UI**: Jetpack Compose with Material 3
- **Playback**: Media3 ExoPlayer with a media session service (Media3 1.11.2)
- **Data**: Room, DataStore; files through the Storage Access Framework
- **Tags**: Parser for FLAC, Ogg, MP3, MP4 and DSD tags (based on HKr's Music 0.3.5)
- **Widgets**: Custom widgets (vinyl, cassette and player), no extra libraries
- **Audio**: ALAC decoder, level meter, and ReplayGain, equaliser, crossfeed and DSD stages in the player's audio path; bit-perfect output through Android's preferred mixer attributes (parts based on HKr's Music 0.3.5)

## Licence

This repository is a modified fork of https://git.hnet.sh/hkr/music.  
The original project is licensed under the GNU General Public License v3.0 [(GPL-3.0)](https://www.gnu.org/licenses/gpl-3.0.en.html).

This fork retains the GPL-3.0 licence. The original authors retain their copyright in the original code. My changes are identified in the relevant files or commit history.


## Acknowledgements
  
- I gratefully acknowledge and respect the work of the original authors and contributors. Thank you for making this source code available and for your contributions to the open-source community.
- Claude by Anthropic – AI assistant that provided valuable support during the development process, helping with code implementation, architecture decisions, and documentation.  
  
 


