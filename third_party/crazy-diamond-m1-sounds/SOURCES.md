# Crazy Diamond's basic attack sounds: where they come from

Crazy Diamond's basic attack (2.184.0, `src/main/resources/assets/celestialfall/sounds/diamond_punch_swing_N.ogg` and
`diamond_punch_hit_N.ogg`) is made by `tools/stand/make_diamond_m1_sounds.py` from sounds already in the mod, themselves
cut from real recordings (nothing synthesized):

| made from | where that comes from | how |
|---|---|---|
| `gold_punch_swing_1`–`4` | `third_party/gold-experience-sounds/SOURCES.md` (BigSoundBank, CC0) | played 10% slower: the swish of each punch |
| `gold_punch_hit_1`–`4` | `third_party/gold-experience-sounds/SOURCES.md` (BigSoundBank, CC0) | played 8% slower: each blow; and played far slower, low-passed, under it for weight |

The original recordings could not be downloaded on the machine that made these (bigsoundbank.com was not reachable from
it on 2026-12-16), which is why they are made from the mod's own files and not cut afresh.
