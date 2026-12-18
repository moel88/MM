# Stone Free's T sounds: where they come from

Since 2.207.0 Stone Free's T has three sounds, and all three are the ones the user sent
(`src/main/resources/assets/celestialfall/sounds/stone_free_sever_throw.ogg`, `stone_free_sever_bind.ogg` and
`stone_free_sever_cut.ogg`). The user's words: "이 소리 하나만 써 ... 이 소리는 실을 날릴때 나는 소리야 이 소리 하나만 쓰고
출혈소리나 그런건 넣지마", "절단 소리는 이걸로", "이거는 적이 감기는 소리로", "전부다 싱크 맞춰서 만들어야돼". 2.206.0's five
sounds, laid together from BigSoundBank recordings (CC0), are gone with their tool: the user did not like them ("다섯
개 다 별로야").

Each was sent as a **screen recording** with one sound of the sound site ZapSplat (zapsplat.com) played once in it.
`tools/stand/cut_stone_t_sounds.py` cuts the sound out of its recording and changes nothing of it but its loudness (one
channel at 48 kHz, faded in over 3 ms and out over its last 40 ms, its peak at -1 dB; where the cut's begins is in the
table). The recordings themselves are not in the repository.

**Only the sound of these recordings is used.** They were sent for their sound, and the user does not want their
picture looked at ("소리만 들으라고 했는데"): where a sound is in its recording is found from the sound alone (its levels
and waveform), no picture is taken from a recording, and nothing of what a recording shows is written down.

| sound | its recording | cut |
|---|---|---|
| `stone_free_sever_throw` (the thread thrown) | 1.26 s, two channels, sent 2026-12-19 00:09 (KST) | 0.534 s to 1.047 s of the recording: 0.512 s, loudest 0.046 s in |
| `stone_free_sever_bind` (the thread winding round whom it caught) | 3.2 s, its two channels the same, sent 2026-12-19 00:15 (KST) | 1.353 s to 2.108 s of the recording: 0.755 s, loudest 0.074 s in |
| `stone_free_sever_cut` (the limb cut off) | 5.4 s, its two channels the same, sent 2026-12-19 00:13 (KST) | 1.592 s to 4.717 s of the recording: 3.126 s, all of the sound but the faint 30 ms before its blow's own rise (25 to 65 dB under the blow), left out so that the blow comes as the limb is off: the blow is within 10 dB of its loudest from 0.016 s in to about 0.26 s, quieter sounds after it, 40 dB under from 2.3 s in |

Each recording holds one sound and digital silence round it, so where to cut was not a guess. Whoever cut them could
not listen: where each sound is was read from its levels, its waveform and its spectrogram.

## The cut's sound is one for the site's paying members

The sound sent for the cut is one that site keeps for its paying (Gold) members, and the other two are not. So it was
not put in until the user had been asked (2026-12-19: are you a paying member, or will you send another sound, or shall
the cut stay silent). The user's answer: **"유료 회원이야"** (they are a paying member of the site). On that word it is in.

## Licence and credit

The site's pages could not be opened from where the mod is built, so its licence was not read there. As the project's
notes have it from the site's own help pages (read 2026-12-19, not by whoever wrote this file): a free member may use
a sound that is open to free members in a project **with a credit to ZapSplat where that is possible**, and a sound
kept for Gold members is for Gold members only. So:

- if the mod is given to anyone else, credit **ZapSplat (zapsplat.com)** for these three sounds, in the mod's credits
  or its page (this file is that credit inside the repository);
- the right to the cut's sound is the user's own membership: it does not pass to anyone else who builds on the mod;
- the user should check the licence on the site itself before the mod is shared (what it says of sounds inside a
  published mod, and of a repository that holds them as files), and may download the three sounds from their own
  account there: a downloaded file would also be cleaner than a recording of the preview (the tool takes it the same
  way).
