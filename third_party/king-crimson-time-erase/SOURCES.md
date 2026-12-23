# King Crimson's time erased (R held): where its picture and its sound come from

Since 2.235.0 the screen of King Crimson's user shows, as time is erased, a magenta painting that tears in from the
left, closes over the whole screen and is torn away again
(`src/main/resources/assets/celestialfall/textures/effect/king_crimson_erase.png`), with one sound
(`src/main/resources/assets/celestialfall/sounds/king_crimson_erase.ogg`). Both are out of one clip the user of this mod
sent for it. The user's words: "이건 시간 날아갈때 화면 이펙트야 이걸 누끼나 그런거 따서 인게임에 넣어" (this is the screen effect of
the moment time is erased; cut it out and put it in the game).

The clip is a phone's screen recording, 1.58 s long, 992x598, one channel of sound, made 2026-12-23 10:17 (KST). It is not
in the repository. What it was recorded from was not said, and nothing in it names it.

| what | tool | what of the clip it is |
|---|---|---|
| the picture | `python3 -I tools/stand/make_crimson_erase.py CLIP` | its nineteen pictures (24 a second), the black cut away, each 640x386, with the distance to their edges in place of their transparency, so that the game can draw what lies between two of them |
| the sound | `python3 -I tools/stand/cut_crimson_sounds.py CLIP` | 0.415 s to 1.10 s of it: 0.685 s, from before its first sound to the dip after its burst, dying away over the last of it; nothing else of it changed but its loudness (its peak at -1 dB) |

Whoever cut the sound could not listen to it: where it begins, bursts and dips was read from its levels and its waveform.

## Before the mod is shared

The painting and the sound are someone else's work in a video, and whose was not said. If the mod is given to others, the
user should know where the clip is from and whether it may be used so, and credit it here; both can be replaced by running
the two tools on another clip, or by putting another picture or sound in their place.
