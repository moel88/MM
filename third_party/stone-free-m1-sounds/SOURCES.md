# Stone Free's basic attack sounds: where they come from

Stone Free's basic attack (2.222.0, `src/main/resources/assets/celestialfall/sounds/stone_punch_swing_N.ogg` and
`stone_punch_hit_N.ogg`) is made by `tools/stand/make_stone_m1_sounds.py` from sounds already in the mod, themselves cut
from real recordings (nothing synthesized). Asked and answered: "주먹 소리만 (추천)": its fists' sounds alone, no shout.

| made from | where that comes from | how |
|---|---|---|
| `gold_punch_swing_1`–`4` | `third_party/gold-experience-sounds/SOURCES.md` (BigSoundBank, CC0) | played 5% slower: the swish of each punch |
| `gold_punch_hit_1`–`4` | `third_party/gold-experience-sounds/SOURCES.md` (BigSoundBank, CC0) | played 5% slower: each blow; and played half as fast, low-passed, under it for weight |

It is made the way Crazy Diamond's basic attack's sounds are (`third_party/crazy-diamond-m1-sounds/SOURCES.md`), with
its own amounts: its punches are as strong as Crazy Diamond's, its swish a little quicker. Stone Free's own rush
recording (`stone_free_rush`) was looked at for single blows: its blows run into each other with no gap between them,
so none could be cut cleanly out of it.
