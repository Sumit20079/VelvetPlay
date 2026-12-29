# Velvet Play

A free, open-source music player for Android, with no ads. It plays YouTube Music and the songs you own.

**[Download Velvet Play](https://sumit20079.github.io/VelvetPlay/)**

![Two of the players, a moment coming back, and the widgets](docs/look.png)

## What it does

- **Nine players**: Velvet, Vinyl, Cassette, Lyrics first, Minimal, Classic, Quiet, Print and Film. Each works sideways too.
- **Film** fills the screen with the song's clip or cover, and can play the music video behind it.
- **Moments**: leave a note with a song while it plays. It comes back, taped to the cover, when the song does.
- **Slowed + reverb**: one tap, or your own speed, pitch and room. For one song or all of them.
- **Wake up with a song**: an alarm that starts quietly, rings without internet, and can bring another loved song every morning.
- **Other versions**: the original, live, acoustic, remixes and covers of a song in one list, and one to always play.
- **Repeat a part**: mark a piece of a song and go over it again and again, slower if you like.
- **A card for your headphones**: their battery, noise control for OnePlus and OPPO earbuds, and an equalizer of their own.
- **What's this song?** Play it, sing it or hum it.
- **Real dark modes**: AMOLED black, Midnight, Charcoal and Dim.
- **Speaker guard**: asks before music comes out loud when your earphones aren't connected.
- **Driving mode, floating lyrics, Private mode, Trip pack, Data meter**, and one link that lets a friend open your song in the app they use.
- **For fun**: Guess the song, a mix of only the best parts, your month in five cards, and songs that match the weather.
- **Fifteen widgets**: a record, a cassette, the lyrics line by line, a song of the day, your week and more.
- **Your style**: fifteen sets of letters, colours from the cover or one you pick, and twenty app icons, or a logo of your own.
- **Your taste**: say what you want more of, less of, or never again. Home, radio and the queue follow it.
- **New songs** from the artists you play most, in a notification.
- **Playlists that fill themselves**: On repeat, Forgotten favourites and Late night.
- **Offline**: your most played songs are saved for you, on Wi-Fi or on mobile data too.
- **Tools**: ringtone maker, focus timer, playlist clean-up, voice search, and a taste match with a friend.
- **Play with AI**: a private link that lets Claude, Gemini, Grok, ChatGPT or a local model find songs, play them on your phone and make playlists.
- **Listen Together**, an equalizer, songs mixed into each other, and lyrics in time with the music.

## Get it

Download the `.apk` file from the [latest release](https://github.com/Sumit20079/VelvetPlay/releases/latest). It works on Android 8 and later. After that, updates arrive inside the app.

## Build it

You need JDK 17 and the Android SDK.

```bash
./gradlew :app:assembleProdRelease
```

Tests are run with `./gradlew :shared:jvmTest :sharedUi:jvmTest :app:testProdReleaseUnitTest`.

## Credits

Velvet Play is a modified version of [BitChord](https://github.com/kushagrasinghx/BitChord) by Kushagra Singh and [its contributors](https://github.com/kushagrasinghx/BitChord/graphs/contributors), first changed in December 2026 and taken from commit `7fea3d11b6`. The playing, the YouTube Music connection and much more is their work. What is new or rewritten here is mostly in the `com.music.velvet` packages. Please report Velvet Play bugs here, not to them.

It leaves out BitChord's addon servers, downloadable modules and JioSaavn source.

The song finder's fingerprint follows the format worked out by [SongRec](https://github.com/marin-m/SongRec) and [shazamio](https://github.com/shazamio/ShazamIO). Fonts are listed in [FONT-LICENSES.txt](sharedUi/FONT-LICENSES.txt).

Velvet Play is not affiliated with YouTube, Google, Shazam or BitChord.

How OnePlus and OPPO earbuds are spoken to comes from the notes of [QuickBuds](https://github.com/spizganed/QuickBuds) (GPL-3.0).

## License

[GPL-3.0](LICENSE), the same as BitChord.
