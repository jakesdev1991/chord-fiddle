# Chord Fiddle

An Android app for playing along with your music: open a song from your
device, and Chord Fiddle shows you the chords as it plays — with fingering
shapes, play-along tools, lessons and a built-in library, for **guitar,
fiddle, ukulele and mandolin**.

Built with Kotlin and Jetpack Compose. No backend, no ads, no accounts.
Everything runs on-device.

## Features

### Play
- Load any audio file (MP3, M4A, WAV…) — chords are detected on-device with a
  pure-Kotlin FFT → chromagram → template-match detector.
- Shows the **key** (Krumhansl–Schmuckler) and **tempo** (onset + autocorrelation).
- Huge "now playing" chord card, tap-to-jump chord timeline, and an editable
  chord list (fix any wrong guesses with Edit).
- Playback speed (0.5x–1.5x, pitch preserved) and **A–B section looping**.
- **Transpose** the chart on the fly, and **capo** support (diagrams shift with it).
- Finger diagrams for every chord: curated shapes plus automatic barre-shape
  generation, so every chord in the dictionary renders on every instrument.
- **Download your own audio from a direct link** (MP3/M4A/WAV, up to 50 MB).
- Demo songs built in — press play and it works instantly.
- **Open with Chord Fiddle** from any file manager (audio VIEW intent).
- Export the chord chart as a readable `.txt` file; import charts back.

### Library
- Save songs (with chart, key, tempo, capo) to an on-device library.
- Search by title/artist/chord, sort by recent/title/favorite, rename, delete,
  export charts, re-import audio to bulk-analyze and file it away.

### Learn
- **Start here** — absolute-beginner onboarding: first 3 chords, strumming patterns.
- **Chord dictionary** — every root × 18 qualities with diagram, theory notes
  (notes, difficulty, description) and "hear it" playback.
- **Progressions** — 12 classic progressions in any key, with tempo slider and
  play-along (synthesized backing + current-chord highlight).
- **Scales & keys** — 12 scales (major, minor, pentatonic, blues, modes…) with
  notes, scale diagrams on the fretboard, and the diatonic chords in the key.
- **Lessons** — 6 structured lessons with checkable steps (progress persists).
- **Quiz** — chord flashcards and ear training.

### Practice
- **Metronome** — 40–200 BPM, time signatures (2/3/4/6), subdivisions (x1–x4),
  tap tempo, visual beat dots.
- **Chord trainer** — random-chord drills on 3 difficulty levels with streaks
  and a timer.
- **Ear trainer** — name the chord you hear.
- **Loop practice** — guided workflow for slowing down and looping hard parts.

### Tools
- **Tuner** — live pitch detection with cents deviation (flat/sharp meter).
- **Live chords** — hear your playing through the mic and show the chord in
  real time, with the fingering diagram.
- **Chart editor** — transpose the whole chart, import charts from text/files,
  export as `.txt`.
- **Settings** — instrument, alternate tunings (guitar/ukulele/mandolin),
  left-handed diagrams, theme (System/Light/Dark), clear library.

## Honest by design

Chord detection is a first draft — busy mixes can be off, and the app says so.
Every chord it shows can be corrected with **Edit**, and silence/uncertain
windows are reported as "-" rather than invented chords. Works fully offline;
mic features (tuner, live chords) need the `RECORD_AUDIO` permission.

## Building

```sh
./gradlew :app:assembleDebug
```

Unit tests for the pure-Kotlin detector/theory code (no device needed):

```sh
./gradlew :app:testDebugUnitTest
```

## License

Chord Fiddle is **free for personal and non-profit use** under the
[PolyForm Noncommercial License 1.0.0](LICENSE).

**Making money with it requires a paid license.** If you want to use Chord
Fiddle — or any part of its code — commercially or for profit (including in
a product, a paid service, or a business), you must get a commercial license
from the author first:

**Jacob See — jake.s.dev1991@gmail.com**

Copyright (c) 2026 Jacob See
