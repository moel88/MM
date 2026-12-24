# King Crimson's basic attack sounds: where they come from

King Crimson's basic attack (2.244.0, `src/main/resources/assets/celestialfall/sounds/crimson_punch_swing_N.ogg` and
`crimson_punch_hit_N.ogg`) is made by `tools/stand/make_crimson_m1_sounds.py` from sounds already in the mod, themselves cut
from real recordings (nothing synthesized). Asked and answered: "모드에 있는 타격음으로 (추천)": the air its hand cuts and a heavy
blow, no shout.

| made from | where that comes from | how |
|---|---|---|
| `gold_punch_swing_1`–`4` | `third_party/gold-experience-sounds/SOURCES.md` (BigSoundBank, CC0) | played 14 to 17% slower: the swish of each blow |
| `gold_punch_swing_1` | the same (its "Sword through the air") | over the third's and the fourth's swish, slowed too, their loudest moments together: the edge of its hand cuts the air |
| `gold_punch_hit_1`–`4` | the same | played 8 to 16% slower: each blow; and played far slower (0.42), low-passed at 300 Hz, under it for weight, the fourth's the most |

It is made the way Crazy Diamond's and Stone Free's basic attacks' sounds are (`third_party/crazy-diamond-m1-sounds/SOURCES.md`,
`third_party/stone-free-m1-sounds/SOURCES.md`), with its own amounts: the deepest and the heaviest of them.
