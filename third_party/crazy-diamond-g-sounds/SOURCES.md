# Crazy Diamond's G sounds: where they come from

Crazy Diamond's G (the beatdown) plays, for its cutscene, the user's own clip's sound (2.177.0:
`src/main/resources/assets/celestialfall/sounds/crazy_diamond_beatdown.ogg`, cut by `tools/stand/cut_diamond_beatdown.py`)
and its opening punch R's "도라!" recording. After the cutscene, as the rock holding whom it struck crumbles, it plays
`crazy_diamond_beatdown_crumble.ogg`, made by `tools/stand/make_diamond_g_sounds.py` from the recordings below (stretches
of them, mono, faded at the cuts, under a high-pass filter where said, each at its level among the others, the whole to
its loudness under a limiter; nothing synthesized). Asked for the beatdown (2.176.0), the user wrote "도라라라 소리나
비트다운 소리는 너가 알아서 다운받고"; 2.176.0's glare, slam and mending sounds made from more of these recordings are
gone with 2.177.0. Every one is dedicated to the public domain under **CC0 1.0 Universal**
(https://creativecommons.org/publicdomain/zero/1.0/): no attribution is required; it is given here anyway. The
recordings themselves are not in the repository (the tool reads them as downloaded: `bsb_<number>.wav`, from
`https://bigsoundbank.com/UPLOAD/bwf-en/<number>.wav`).

| recording | by | page | used in |
|---|---|---|---|
| Fall of Stone | Joseph SARDIN, BigSoundBank.com | https://bigsoundbank.com/fall-of-stone-s1022.html | `crazy_diamond_beatdown_crumble` (11.4–12.4 s, 4.45–5.2 s) |
| Hammer fall on concrete | Joseph SARDIN, BigSoundBank.com | https://bigsoundbank.com/hammer-fall-on-concrete-s1108.html | `crazy_diamond_beatdown_crumble` (0.55–0.75 s, high-passed: the crack) |
| Wheelbarrow of limestone, filling | Joseph SARDIN, BigSoundBank.com | https://bigsoundbank.com/wheelbarrow-of-limestone-filling-s1635.html | `crazy_diamond_beatdown_crumble` (14.2–15.4 s) |

BigSoundBank (https://bigsoundbank.com/licenses.html): "Creative Commons CC0 1.0 Universal ... Public Domain
Dedication"; each sound page: "CC0 (public domain): Free and royalty-free".
