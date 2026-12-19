# Stone Free's H sounds: where they come from

Since 2.211.0 Stone Free's H, the Möbius strip, has three sounds, and all three are the ones the user sent
(`src/main/resources/assets/celestialfall/sounds/stone_free_mobius_release.ogg`, `stone_free_mobius_circulate.ogg` and
`stone_free_mobius_block.ogg`). The user's words: "이 효과음은 방출할때" (the strip let go), "이 효과음은 뫼비우스의 띠가
순환하는 소리 가까이 화면을 뫼비우스의 띠 쪽으로 대야 들림" (its light going round it, heard only with the camera near it), "이
소리는 뫼비우스띠의 공격이 막히는 소리" (a blow stopped by it).

Each was sent as a **screen recording** with one sound played once in it, as Stone Free's T's three were
(`third_party/stone-free-t-sounds/SOURCES.md`). `tools/stand/cut_stone_h_sounds.py` cuts the sound out of its recording
and changes nothing of it but its loudness (both its channels kept, at 48 kHz, faded in over 3 ms and out over its
last 40 ms, its peak at -1 dB; where the cut begins is in the table). The recordings themselves are not in the
repository.

**Only the sound of these recordings is used.** They were sent for their sound, and the user does not want their
picture looked at ("소리만 들으라고 했는데", said of T's): where a sound is in its recording is found from the sound alone
(its levels and waveform), and nothing of what a recording shows is written down here.

| sound | its recording | cut |
|---|---|---|
| `stone_free_mobius_release` (the strip let go, flung out) | 3.2 s, two channels much the same, recorded 2026-12-19 22:14 | 1.590 s to 2.876 s of the recording: 1.286 s, from its burst ("바로 방출, 터지는 곳부터": the rise before it, 1.24 s to 1.59 s, 20 to 60 dB under its loudest, left out so that the burst comes as the strip is let go), loudest 0.015 s in |
| `stone_free_mobius_circulate` (its light going round it) | 10.6 s, two channels partly against each other, recorded 2026-12-19 22:18 | 1.307 s to 9.916 s of the recording: 8.609 s, all of the sound, loudest 2.864 s in |
| `stone_free_mobius_block` (a blow stopped by it) | 2.6 s, two channels, recorded 2026-12-19 22:21 | 0.400 s to 2.541 s of the recording: 2.142 s, all of the sound, within 10 dB of its loudest from 0.184 s in |

Each recording holds one sound and digital silence round it, so where to cut was not a guess. Both channels are kept:
averaged to one, the going round would lose 5 to 6 dB of its bass (its two channels being partly against each other;
the other two would lose 1 to 2 dB above 300 Hz). The game plays these as it plays the stands' other sounds, not placed
in the world, so two channels play as they are. Whoever cut them could not listen: where each sound is was read from
its levels, its waveform and its spectrogram.

## Licence and credit

The user has not said in words where these three come from. If they come from the same sound site as T's, what
`third_party/stone-free-t-sounds/SOURCES.md` says of that site's licence and credit holds for them too: credit the site
if the mod is given to anyone else, and the right to a sound kept for the site's paying members is the user's own
membership (the user answered for T's that they are one: "유료 회원이야").
