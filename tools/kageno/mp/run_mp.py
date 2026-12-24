"""Multiplayer smoke test of the release jar in a production Fabric setup (no dev mappings):
a dedicated server plus two clients ("Caster" plays every Kageno key, "Watcher" stands in front),
each client under its own Xvfb display. Everything comes from the offline Gradle/Loom caches. The clients play their
sound to OpenAL Soft's null device (2.54.0: at full volume, so each Star Platinum shout is seen to start).
usage: python3 tools/kageno/mp/run_mp.py OUT_DIR [MOD_JAR]
MP_ONLY=beatdown runs only Star Platinum's beatdown's own script (2.64.0, MpClient.BEATDOWN_SCRIPT), MP_ONLY=timestop
only its time stop's (2.67.0, MpClient.TIMESTOP_SCRIPT), MP_ONLY=stagger only the basic attack's stagger and the time
stop's 20 blocks (2.68.0, MpClient.STAGGER_SCRIPT), MP_ONLY=boss only Kujo Jotaro's (2.69.0, MpClient.BOSS_SCRIPT; with
MP_RESTART=1 the server is started once more afterwards on the same world to see a boss in play come back), MP_ONLY=arrow
only the stand arrow's (2.70.0, MpClient.ARROW_SCRIPT), MP_ONLY=call only Star Platinum's call (Q out and back, its
sounds) and its time stop for the awakened (2.72.0, MpClient.CALL_SCRIPT), MP_ONLY=cooldowns only the long cooldowns
(2.73.0, MpClient.COOLDOWNS_SCRIPT: the Atomic, the time stop and the beatdown begun again in full as the caster leaves
and joins again, and since 2.74.0 as it comes back to life after any death (its reset, /kill, killed by the watcher) and
as the stand arrow gives it a stand; since 2.74.1 only those of the stand it uses, and also as the gacha gives it Kageno),
MP_ONLY=swap only another stand's cooldowns gone (2.74.2, MpClient.SWAP_SCRIPT: Star Platinum's skills used, a Rokakaka
eaten and the stand given back at once; Kageno's E, a Rokakaka again), MP_ONLY=isosang only Lee So-sang's basic attack (2.77.0, MpClient.ISOSANG_SCRIPT: the four hits at full speed, a broken
combo and its rest, the four against a guard), MP_ONLY=isosange its E (2.80.0, MpClient.ISOSANGE_SCRIPT), MP_ONLY=isosangh its H (2.82.0, MpClient.ISOSANGH_SCRIPT: the sword formation with the watcher in it, the attack and E refused
and R used up on the sword (2.82.3: the inner ring's sword ahead, the watcher put before it first), H again refused; the caster held up some 39 s with nothing under it), MP_ONLY=isosangr
its R (2.81.0, MpClient.ISOSANGR_SCRIPT: the giant sword's sweep at the watcher close and 8 blocks off in the crosshair,
again at once (refused), a press of the attack kept through it, R kept through a hit, through a guard; 2.81.1: R right in
front whatever the crosshair is on, R held at the watcher 25 blocks off in the crosshair), MP_ONLY=isosangz its Z (2.93.0, MpClient.ISOSANGZ_SCRIPT: three moves across H's swords within ten seconds, a fourth refused,
one after the cooldown and its window run out, R from that sword, Z after the window refused), MP_ONLY=isosangdodge its H's
dodge (2.94.0, MpClient.ISOSANGDODGE_SCRIPT: the caster struck three times by the watcher in H, the first kept from it and
the caster moved onto a sword at random, the others landing), MP_ONLY=isosangvolley its H basic attack (2.95.0,
MpClient.ISOSANGVOLLEY_SCRIPT: on the sword, six swords of 2 at the watcher 20 blocks off in the crosshair, again too soon
refused, again 3 s on, 2.95.2: the watcher moved on out of the reach (the formation and 3 blocks more) and not picked,
the swords at the reach's edge, then onto the ground with no one in the crosshair), MP_ONLY=isosangt its T (2.96.0,
MpClient.ISOSANGT_SCRIPT: on the sword, a dash through the watcher 20 blocks off in the crosshair, six swords of 2 and three
slashes of 4 on it, a flight on to the formation's sword farthest from it; 2.96.4: again 3 ticks in refused, 9 ticks in kept
and gone 14 ticks in from the far sword, a third so, each landing all ten blows; then onto the ground with no one in the
crosshair), MP_ONLY=isosangy its Y (2.97.0, MpClient.ISOSANGY_SCRIPT: on the sword, six swords on the watcher 20 blocks
off in the crosshair as it walks, their ring following it until set, thirteen blows of 40 in all, the watcher caged
(incapacitated, 80% slower) from the first to 1.55 s; again under way and again too soon refused), MP_ONLY=isosanghh its
H again (2.101.0, MpClient.ISOSANGHH_SCRIPT: H with the watcher out of the formation, then H once more on the sword with
the watcher 11/3 blocks off in its band: the formation over at once, its swords pulled from where they stood, the caster up her leap and down where she
stood (as drawn and as the server holds her; 2.101.1: round her lap of the sky on her sword, drawn level against its
plan on each client, and its 28 swords), five blows of 12, the recording each client plays, her H ready again only
once its swords are gone), MP_ONLY=goldbeat Gold Experience's beatdown (2.150.0, MpClient.GOLDBEAT_SCRIPT: nothing with the stand in; on a guard the guard breaks and no cutscene comes, its 3 minutes on; refused on its cooldown; cut short by a strike as it glows; on no one; on the watcher the cutscene to its end, both held, the watcher never under 1 health before it comes down),
MP_ONLY=goldm1 Gold Experience's basic attack (2.154.0, MpClient.GOLDM1_SCRIPT: the bare hand with the stand in, its four
punches held (4, 4, 5, 8; the fourth through a guard and throwing), into a guard, stopped as the caster is struck, cut
by E and by R), MP_ONLY=diamondm1 Crazy Diamond's basic attack (2.184.0, MpClient.DIAMONDM1_SCRIPT: as goldm1, 4.5, 4.5, 5.5 and 9, cut by E and R, the same in the restoration mode), MP_ONLY=goldtree Gold Experience's H, the tree of life (2.152.0, MpClient.GOLDTREE_SCRIPT: the tree bursts up under the caster,
striking the watcher and flinging the caster up; the watcher's blows on the tree come back on it; H refused while it
stands, gone 20 s after its burst and refused 90 s from then; its guard takes it; struck as the palm goes down it is
stopped short).
MP_ONLY=goldlife Gold Experience's T, giving life (2.151.0, MpClient.GOLDLIFE_SCRIPT: a sword held becomes a frog that
                 turns the watcher's blows back whole for 10 s and is the sword again; the hand empty, a punch of 5 strikes
                 off a part of the watcher as a fly only the watcher can swat: 60 and a second down; guarded, an arm)
MP_ONLY=goldheal Gold Experience's healing (2.149.0, MpClient.GOLDHEAL_SCRIPT: Y tapped heals the watcher 60 six ticks on;
refused on its 45 s; Y held heals the caster 1 every 2 ticks at a tenth of its speed until let go; the caster struck stops it; nothing out of reach, through the rush or with the stand in),
MP_ONLY=goldover Gold Experience's overdrive punch (2.148.0, MpClient.GOLDOVER_SCRIPT: the punch lands on the watcher, whose soul its own
client walks away while its body stands and takes twice the harm; refused on its cooldown; a guard takes it; its caster struck stops it),
MP_ONLY=crimsonr King Crimson's R, tapped and held (2.235.0, MpClient.CRIMSONR_SCRIPT: nothing with the stand in; tapped, 12 on the watcher three blocks off 12 ticks on, thrown, the hole and 2 a second five times, tapped and held refused on its 25 s; 8 through a guard and no hole; held, the time erased for the watcher eight blocks off, what it did in it, the caster behind it, the arm through it 60 ticks, 10 and 10 and 3 a second; let go of as the caster is struck; Q does nothing while it holds; with 300 ms on each; the watcher dead on its arm),
MP_ONLY=crimsony King Crimson's Y, the clone and the time erased (2.236.0, MpClient.CRIMSONY_SCRIPT: nothing with the stand in; the time erased on the caster's screen at once, its body left standing for the watcher while it walks through it and punches at it to no harm, over 100 ticks on where it walked to; refused on its 45 s; the watcher's blow on the body: no harm, over at once, the picture of time going on the watcher's screen alone; pressed again it is over; Q does nothing in it; all of it with 300 ms on each, and the watcher striking as Y is pressed),
MP_ONLY=crimsonheavy King Crimson's E, the heavy blows (2.241.0, MpClient.CRIMSONHEAVY_SCRIPT: nothing with the stand in; held, 8 8 8 8 13 on the watcher at 8, 19, 30, 41 and 56 ticks and thrown far off; refused on its 12 s; tapped, one blow; let go of in between, two; a guard broken by the third; the watcher's evasive; cut short as the caster is struck from near, and what comes from far off in front knocked away: a blow, Stone Free's R and T, X Chara's blades, arrows; nothing in the time the caster erased; the watcher's own E on the caster's clone goes on from its last fifth; with 300 ms on each),
MP_ONLY=crimsonepitaph King Crimson's H, the Epitaph (2.239.0, made anew in 2.240.0, MpClient.CRIMSONEPITAPH_SCRIPT: nothing with the stand in; the watcher six blocks off branded, its walk, its basic attacks, a skill held, its guard, its dash and its jump each 30 ticks after its hands did them, where its body is and when its blows land held to what the caster was told before; the caster half as fast again; ten seconds on the watcher has the keys it holds at once; refused on its 2 minutes; no one taken at 12 blocks; over at once with the stand put away; a basic attack into its back: the arm through it for three seconds, H over that tick; from the front, or with no H on, an ordinary blow; both with 300 ms on each; over as the caster is slain; the watcher thrown out of the game while it is taken),
MP_ONLY=crimsoncounter King Crimson's T, the counter foreseen (2.242.0, MpClient.CRIMSONCOUNTER_SCRIPT: nothing with the stand in; no
  blow: failed 12 ticks in, for twenty nothing but a slow walk; refused on its 40 s; a blow of any kind from near or far off
  caught, the caster behind whoever struck 4 ticks on, 20 on them 6 later and down for 20; Kageno's H and Lee So-sang's G not
  caught; an arrow no one shot harms and is not; with 300 ms on each)
MP_ONLY=crimsonfar what King Crimson's E knocks away (2.241.0, MpClient.CRIMSONFAR_SCRIPT: every character's skill that
  reaches out from beyond 4.5 blocks, once into the caster's E: no harm, no hold, counted as knocked away; Kageno's H
  in its E: not knocked away; then each once more with no E: it does what it does; MP_FAR=isosang,kageno: theirs alone)
MP_ONLY=crimsonskip the time erased of whoever strikes King Crimson's clone (2.238.0, MpClient.CRIMSONSKIP_SCRIPT: the watcher strikes the caster's clone with the bare fists and an attack or two of every stand; on both clients the motion goes on from its last fifth, by the same number of ticks, the harm none; then with 300 ms on each),
MP_ONLY=stonesever Stone Free's T, the thread that binds and severs (2.205.0, MpClient.STONESEVER_SCRIPT: nothing with the stand in; tapped, the watcher eight blocks off bound 8 ticks on and its arm off 20 later: 8, then 2 a second five times, its blows seven tenths until the arm is back 200 ticks on; refused on its 30 s; held, the leg and a walk three tenths slower; held against a guard, the arm all the same; snapped when the caster is struck, the stand put away or the watcher gets out; caught at 11.5 blocks, no one at 14; the caster's sewing stops its own bleeding at once; with 300 ms more on each; its 30 s run from its end),
MP_ONLY=stonemobius Stone Free's H, the Möbius strip (2.211.0, MpClient.STONEMOBIUS_SCRIPT: nothing with the stand in; while it holds the caster heals 2 a second and deals half as much again (its jab, on the server and in its own damage number); the watcher's blow slides along it (the caster losing nothing) and lets it go at once: 30 and the blow's harm on the watcher 2.5 blocks off; refused on its 90 s; its 10 s run out with no blow: nothing given back; a guard takes it; out of reach at 6 blocks; the stand in undoes it giving nothing back; harm from no one lands and it holds; with 300 ms more each way the first blow lets it go and the next land; the lasso by its OP command, twice at once, and refused with the stand in),
MP_ONLY=stonelasso Stone Free's H, the lasso (2.209.0; 2.210.0 thrown by the OP command "/botand lasso", no rest; MpClient.STONELASSO_SCRIPT: nothing with the stand in; the watcher six blocks off caught 8 ticks on, swung by its own client twice round the swing's middle at the caster's right and slammed down some 3.9 blocks before the caster 36 ticks after the catch for 30, its fall spared, the caster held until then; refused on its 45 s; bounced off a guard, nothing through; stopped when the caster is struck as it flies and in the swing, the watcher let go of at once; let go of by the watcher's evasive; no one at 12 blocks, caught at 9.5; with 300 ms more on each; its 10 s run from the end of one that caught no one, its 45 s from the end of one that did),
MP_ONLY=stoney Stone Free's Y, the thread body and the sewing (2.202.0, MpClient.STONEY_SCRIPT: nothing with the stand in; tapped, the watcher's first four basic attacks go through and the ones after land; refused on its 30 s; held, 30 healed 20 ticks on; refused on its 45 s; a blow that is no basic attack lands and takes none of the four; over with the stand in; the caster's guard takes a basic attack first; the sewing with the thread body on; cut short when the caster is struck; Star Platinum's basic attacks through; with 300 ms more each way; over by itself 20 s on, its 30 s from there),
MP_ONLY=stonepunch Stone Free's R, the punch on a string (2.200.0, MpClient.STONEPUNCH_SCRIPT: nothing with the stand in; 12 on the watcher eight blocks off 12 ticks on, thrown; refused on its 20 s; 8 through a guard; a perfect guard takes it; stopped when the caster is struck; struck at 9.5 blocks, no one at 12; with 300 ms more each way),
MP_ONLY=diamondh Crazy Diamond's H, break and restore (2.182.0; 2.183.0 the beast's reverse gravity, MpClient.DIAMONDH_SCRIPT: nothing with the stand in; the ground breaks 9 ticks on, the watcher 2.5 blocks off takes 18 and is lifted some 3.4 blocks by its own client, hanging there without being taken for flying, the mending slams it down 69 ticks on for 12, its fall spared; refused on its 45 s; the cooldowns off: on a guard taken, not lifted; a perfect guard the same, the caster staggered; 8 blocks off no one; 6 blocks off lifted (2.186.0, its reach 5 blocks); lifted, its evasive takes it out, falling spared, not slammed; stopped short as the caster is struck before the break; the caster's stand changed as the watcher hangs (Q cannot put it in while the H holds its user): let go of, not slammed, falling spared; the same attack in the restoration mode; with 300 ms more each way), MP_ONLY=stoneg Stone Free's G, the beatdown (2.212.0, MpClient.STONEG_SCRIPT: nothing with the stand in; on a guard the guard breaks and no cutscene comes, its 2.5 minutes on; refused on its cooldown; cut short by a strike as it glows; on no one; stopped short as the caster is struck; on the watcher the cutscene to its end (215 ticks; 2.214.0: 292, through its user's line), both held, the rush's 26 blows and the last never under 1, the watcher put where it is sewn to the ground at the slam, both let go at once; against a wall 6 blocks on, the watcher's evasive pressed as the rush holds it does not take it out, put on the ground with its back to the wall (drawn sewn to it a little up) and let go there; again with 300 ms more each way), MP_ONLY=diamondg Crazy Diamond's G, the beatdown (2.176.0, MpClient.DIAMONDG_SCRIPT: nothing with the stand in; on a guard the guard breaks and no cutscene comes, its 2.5 minutes on; refused on its cooldown; cut short by a strike as it glows; on no one; stopped short as the caster is struck; on the watcher the cutscene to its end, both held, the watcher pinned against the rock raised behind it, burst with it by the last blow and closed in Angelo's rock, held there 4 s more (2.180.0); again, the watcher's evasive pressed as the rush holds it does not take it out, pressed in the rock it takes it out at once; again with 300 ms more each way), MP_ONLY=diamondt Crazy Diamond's T, the blood and the glass (2.173.0, 2.174.0, MpClient.DIAMONDT_SCRIPT: nothing with the stand in; the splash on the watcher 1.4 blocks off: 5 ticks on, 5, slowed, its screen covered, the blood on it; refused on its 15 s; the bottle bound to the bloodied watcher 6 blocks off, its shards drawn from the coat and thrown by hand, six homing 3 s apart, one on a guard, three with 300 ms each way; a splash after the six; the cooldowns off: on a guard taken whole, 4.6 blocks off landing 7 ticks on, stopped short as the caster is struck before the blood leaves the hand, the bottle stopped before the smash, put away as the stand goes in), MP_ONLY=diamondmode Crazy Diamond's Y, the restoration mode (2.172.0, MpClient.DIAMONDMODE_SCRIPT: nothing with the stand in; on and off on both clients with its sound, no cooldown; the rush heals; the heal punch 24 and its 20 s; the strong punch's piece waits and R in the mode calls it home; let run 5 s it falls out and R is the heal punch; a call at the soonest; with 300 ms each way; the mode kept as the stand goes in, off as its user dies), MP_ONLY=diamondpunch Crazy Diamond's R, the blow that comes back (2.171.0, MpClient.DIAMONDPUNCH_SCRIPT: nothing with the stand in; struck, thrown some 8 blocks and dragged home by a piece of the floor 16 ticks after the blow, its own client driving it; refused on its 20 s; on a guard 8 through and thrown, not dragged home; a perfect guard takes it all; stopped short as the caster is struck; on no one; the piece falls out of one taken 30 blocks off; struck and guarded again with 300 ms more each way), MP_ONLY=diamondrush Crazy Diamond's dora rush (2.170.0, MpClient.DIAMONDRUSH_SCRIPT: nothing with the stand in; held a moment and let go, refused on its cooldown; held to the end, thirty-eight blows 2.1 ticks apart; on a guard; stopped as the caster is struck; then Gold Experience's own thirty and Star Platinum's own forty), MP_ONLY=goldrush Gold Experience's muda rush (2.147.0, MpClient.GOLDRUSH_SCRIPT: nothing with the stand in; held a moment and let go, refused on its cooldown; held to the end, thirty blows 2.2 ticks apart; on a guard; stopped as the caster is struck; then Star Platinum's own forty), MP_ONLY=xcharaq X Chara's Q, the hack (2.115.0, MpClient.XCHARAQ_SCRIPT: on, off, a double tap heard once, the combo
with it on, off by itself with another stand and when slain, on again on the new body), MP_ONLY=xcharaboss X Chara the boss (2.137.0, MpClient.XCHARABOSS_SCRIPT: standing before either joins, its slim skin, outfit and aura on both clients, 30 s of its fight with both, slain for its reward and boxes), MP_ONLY=xcharax its H with the hack off, the great X slash (2.134.0, MpClient.XCHARAX_SCRIPT: the watcher where the X on the ground crosses, its guard up: 40 through it and glitched 8 s, 15 as the ground bursts under it; basic attacks through its held guard while glitched, taken on it once the glitch is over; refused in its cooldown; struck in the gap of the X near the caster, nothing at the burst; struck and burst on, on one arm of the X; stopped short when the caster is struck before the X goes; the hack on: the terrain delete, no X), MP_ONLY=xcharaerase its H with the hack on, the terrain delete (2.133.0, MpClient.XCHARAERASE_SCRIPT: nothing with the hack off; four grounds marked as the panel is pressed, where it looks, under the watcher and at random, none overlapping; the watcher carried up on its cube and struck 150 as it bursts, falling unharmed; refused in its cooldown; walked off a rising cube unharmed; called off before the press, and with the watcher up, the cubes gone at once; no one near: where it looks and three at random; before it, MP_ONLY=xchararain was the rain of knives, gone), MP_ONLY=xcharaknives its T with the hack off, the three small knives thrown (2.131.0, MpClient.XCHARAKNIVES_SCRIPT), MP_ONLY=xcharashot its Y with the hack off, the four knives shot (2.130.0, MpClient.XCHARASHOT_SCRIPT: the pull with the hack on; four knives of 8 on the watcher 6 blocks ahead; refused within 15 s of its end; all four taken on a guard; none in range; stopped short before the first goes, and after two have gone), MP_ONLY=xcharacut its E with the hack off, the three cuts (2.129.0, MpClient.XCHARACUT_SCRIPT: the restore with the hack on; cut where they stand with the watcher right ahead, 8 a cut and the third throwing; refused through its 12 s; a way forward first with the watcher further off, drawn by both clients; taken on a guard; all the way with no one near; stopped short when the caster is struck before the first cut), MP_ONLY=xcharaslam its G with the hack off, the slam (2.128.0, MpClient.XCHARASLAM_SCRIPT: no slam with the hack on; the rise drawn by both
clients while the caster stands where they began, where it comes down told by the caster's screen, the landing 68 ticks in, 50 to whoever is within
3.5 blocks through a guard too and 9 ticks unable to act, 60 s from its end; struck in the crouch it stops short, in the air nothing harms them; aimed
out of the circle it comes down on its edge), MP_ONLY=xcharaz its Z, the teleport (2.138.0, MpClient.XCHARAZ_SCRIPT: 5 blocks on 4 ticks in with the hack off and on, refused on its cooldown, through the watcher, struck as it flickers and gone all the same, walking, short of a wall), MP_ONLY=xcharay its Y with the hack on, the pull (2.127.0, MpClient.XCHARAY_SCRIPT: not heard with the hack off, pulled 7 ticks in to 1.5 blocks before the caster from 8, 10, 3 and 1 blocks, refused in its cooldown, blocked by a guard, called off when struck), MP_ONLY=xcharat its T with the hack on, the weakening, and the restore back on E (2.126.0, MpClient.XCHARAT_SCRIPT: blows compared before, during and after it, refused in its cooldown, blocked by a guard, called off when struck, anew on one weakened, over with their death), MP_ONLY=xcharae its E with the hack on and the hack's G (2.119.0, MpClient.XCHARAE_SCRIPT; 2.125.0: the cleave on H (gone in 2.133.0, its steps out) and, at its end, the double, R with the hack on: E and G not heard with the hack off, 65 healed
as the press lands, refused in its cooldown, stopped short when struck before the press, G blocked by a guard with the hack on; 2.124.0: then R with the hack off, the jab: 13 off the walking watcher 14 ticks in, held 160 ticks without moving, its X on its face on both clients, refused in its cooldown, landing through a guard, stopped short when struck before its blow), MP_ONLY=xcharaplain its plain swings (2.117.0,
MpClient.XCHARAPLAIN_SCRIPT: the hack off: 6, 6, 6, 10, thrown by the lunge only; its guard up; the hack turned on and
off between the hits of a combo: the next hit is the other kind's), MP_ONLY=xcharam1 X Chara's basic attack (2.114.0, MpClient.XCHARAM1_SCRIPT: the whole combo into
the watcher (6, 3 + 3, 2 + 2 + 2, 4 + 6; thrown by the last blow only), its guard up, the combo broken and its rest, a hit
stopped short as the caster is struck, the watcher 6 blocks ahead reached by the thrusts' knives of light only),
MP_ONLY=isosanggauge its H gauge (2.113.0, MpClient.ISOSANGGAUGE_SCRIPT: H refused with it
empty, filled one a foe struck by the combo and the empowered combo, H with the watcher in the formation (70% slower for
3 s from its first blow, 50% while in it, the slow gone out of it), T three times (a fifth each: the formation's end
sooner, told to the watcher's client too), the formation ending as it runs dry; H again emptying it at once; since
2.113.0 every check that uses H fills it first, GAUGE), MP_ONLY=isosangg its G (2.83.0,
MpClient.ISOSANGG_SCRIPT: G with the watcher 30 blocks ahead (2.87.1: 21 past where its sword strikes, in the blast's
62 x 47 blocks), struck 50 as its sword strikes; the caster's cutscene in its
own space, the watcher's world left as it is with the landing drawn; G and the attack refused while it holds, G refused
once it is over), MP_ONLY=fresh only the long cooldowns begun in
full whatever they were (2.74.3, MpClient.FRESH_SCRIPT: joining again with Atomic never used, back to life with Star
Platinum before and after its awakening, the stand arrow and the gacha giving a stand; another stand's forgotten; the
caster's client drops the world's time packets for 30 ticks after joining again, mixin/MpLateTimeMixin, so its cooldown
list must wait for the server's clock).
MP_ONLY=spskills only Star Platinum's skills on the combat engine (2.159.0, MpClient.SPSKILLS_SCRIPT: R, T, E held, Y held,
then the cooldowns off G and H with punches in the stopped time, R through a punch in flight and T kept the tick after
the rush is let go, and the rush pressed with the attack key held a tick before the next punch is due; as things are
and then with 300 ms on the caster's connection: its predictions' presses answered, undone, taken up and left
(SwingPrediction.LEFT), the server's skills as it has them and every blow judged).
MP_ONLY=goskills, xcskills, isskills, kgskills (2.160.0) the other characters' skills on the combat engine, as spskills
(MpClient.GOSKILLS_SCRIPT, XCSKILLS_SCRIPT, ISSKILLS_SCRIPT, KGSKILLS_SCRIPT: every skill of Gold Experience, X Chara
(the hack off and on), Lee So-sang (on her formation too), Kageno and the samurai, a few of them through a hit in
flight; as things are and then with 300 ms on the caster's connection: its predictions' presses answered, undone,
taken up and left, the server's attacks and every blow judged).
MP_FULL=1 the clients with the mod's great shaders as they are (2.238.0: without it they are cut down to nothing drawn,
lite_shaders, for the memory; the pictures the clients save then lack those effects).
Results: OUT_DIR/{server.txt, caster/log.txt, watcher/log.txt, caster/*.png, watcher/*.png, logs/}.
"""
from pathlib import Path
import glob, json, os, re, shutil, subprocess, sys, time, zipfile

ROOT = Path(__file__).resolve().parents[3]
HERE = Path(__file__).resolve().parent
out = Path(sys.argv[1]).resolve()
props = dict(l.split('=', 1) for l in (ROOT / 'gradle.properties').read_text().splitlines() if '=' in l and not l.startswith('#'))
mod = Path(sys.argv[2]).resolve() if len(sys.argv) > 2 else ROOT / f"build/libs/botand-{props['mod_version']}.jar"
M2 = Path.home() / '.gradle/caches/modules-2/files-2.1'
LOOM = Path.home() / '.gradle/caches/fabric-loom'
MC = props['minecraft_version']
env = os.environ.copy(); env['JAVA_TOOL_OPTIONS'] = ''

def one(pattern):
    found = sorted(glob.glob(str(M2 / pattern)))
    if not found: sys.exit(f'missing from the Gradle cache: {pattern}')
    return found[-1]

shutil.rmtree(out, ignore_errors=True); out.mkdir(parents=True)
work = out / 'work'; work.mkdir()

# 1. The bot mod, compiled against the dev (named) classpath and remapped to intermediary like a release jar.
cp_file = ROOT / 'build/test-classpath.txt'
if not cp_file.exists():
    subprocess.run(['./gradlew', '--offline', '-q', 'writeCombatClasspath'], cwd=ROOT, check=True)
dev_cp = cp_file.read_text().strip()
subprocess.run(['javac', '-proc:none', '-encoding', 'UTF-8', '-cp', dev_cp, '-d', str(work / 'classes'),
                str(HERE / 'MpServer.java'), str(HERE / 'MpClient.java'), str(HERE / 'mixin/MpLateTimeMixin.java')], check=True, env=env)
named = work / 'botand-mp-named.jar'
with zipfile.ZipFile(named, 'w') as z:
    z.writestr('fabric.mod.json', json.dumps({'schemaVersion': 1, 'id': 'botand_mp', 'version': '1.0.0', 'environment': '*',
        'entrypoints': {'main': ['dev.sangwoo.botandmp.MpServer'], 'client': ['dev.sangwoo.botandmp.MpClient']},
        'mixins': ['botand_mp.mixins.json'], 'depends': {'celestialfall': '*'}}))
    # (2.74.3: the world's time held back for a moment after joining again, MP_ONLY=fresh; intermediary names, no refmap)
    z.writestr('botand_mp.mixins.json', json.dumps({'required': True, 'package': 'dev.sangwoo.botandmp.mixin', 'compatibilityLevel': 'JAVA_17',
        'client': ['MpLateTimeMixin'], 'injectors': {'defaultRequire': 1}}))
    for p in (work / 'classes').rglob('*.class'):
        z.write(p, str(p.relative_to(work / 'classes')))
asm = [one(f'org.ow2.asm/{a}/9.*/*/{a}-9.*[0-9].jar') for a in ('asm', 'asm-analysis', 'asm-commons', 'asm-tree', 'asm-util')]
remapper = one('net.fabricmc/tiny-remapper/*/*/tiny-remapper-*[0-9].jar')
yarn = next(LOOM.glob(f'{MC}/net.fabricmc.yarn.*/mappings.tiny'))
remap_cp = [e for e in dev_cp.split(':') if e.endswith('.jar') or e.endswith('/classes/java/main')]
bot = work / 'botand-mp.jar'
subprocess.run(['java', '-cp', ':'.join([remapper] + asm), 'net.fabricmc.tinyremapper.Main', str(named), str(bot), str(yarn), 'named', 'intermediary'] + remap_cp,
               check=True, env=env, stdout=subprocess.DEVNULL)

# 2. Production launch classpath: Minecraft's libraries, the loader with its mixin/asm, and intermediary mappings.
inter = work / 'intermediary.jar'
with zipfile.ZipFile(inter, 'w') as z:
    z.write(LOOM / MC / 'intermediary-v2.tiny', 'mappings/mappings.tiny')
info = json.loads((LOOM / MC / 'minecraft-info.json').read_text())
libs = []
for lib in info['libraries']:
    art = lib.get('downloads', {}).get('artifact')
    if not art: continue
    group, name, version = lib['name'].split(':')[:3]
    classifier = lib['name'].split(':')[3] if lib['name'].count(':') > 2 else None
    if classifier and classifier not in ('natives-linux', 'linux-x86_64'): continue
    jar = f'{name}-{version}' + (f'-{classifier}' if classifier else '') + '.jar'
    found = glob.glob(str(M2 / group / name / version / '*' / jar))
    if found: libs.append(found[0])
    elif 'macos' not in lib['name'] and 'windows' not in lib['name']: print('library not cached:', lib['name'])
loader = [one(f"net.fabricmc/fabric-loader/{props['loader_version']}/*/fabric-loader-{props['loader_version']}.jar"),
          one('net.fabricmc/sponge-mixin/*/*/sponge-mixin-*[0-9].jar')] + asm
cp = ':'.join(loader + [str(inter)] + libs)
fabric_api = one(f"net.fabricmc.fabric-api/fabric-api/{props['fabric_version']}/*/fabric-api-{props['fabric_version']}.jar")
# The pinned library jars the mod requires (Player Animator, GeckoLib, Immersive Cinematics, Veil), exactly as released.
deps = [ROOT / 'libs' / d['filename'] for d in json.loads((ROOT / 'DEPENDENCIES.lock.json').read_text())]
for jar in deps:
    if not jar.exists(): sys.exit(f'missing pinned library: {jar}')

def game_dir(name):
    d = out / name; (d / 'mods').mkdir(parents=True)
    for jar in (mod, fabric_api, bot, *deps): shutil.copy(jar, d / 'mods')
    return d

def lite_shaders(d):
    """A resource pack for a client with the mod's great fragment shaders cut down to nothing drawn (2.238.0): the software
    renderer keeps several copies of each shader as it takes them apart, over 4 GB of a client's 6.5 for these, and two
    clients with the server came to more than this machine gives. Every input is still read, so the game finds them all.
    The rules, the network and what is logged are the jar's own; only the look is not (MP_FULL=1: as it is)."""
    pack = d / 'resourcepacks/mp_lite'; cut = []
    with zipfile.ZipFile(mod) as z:
        for n in z.namelist():
            if not re.fullmatch(r'assets/celestialfall/shaders/core/\w+\.fsh', n) or z.getinfo(n).file_size < 5000: continue
            src = re.sub(r'/\*.*?\*/|//[^\n]*', '', z.read(n).decode(), flags=re.S)
            decl = re.findall(r'\buniform\s+(\w+)\s+(\w+)\s*;', src)
            # (2.242.0) what the vertex shader hands on is read too: a uniform of its own that nothing came of was gone from the program,
            # and the scene that sets it stopped the client (Lee So-sang's G: isosang_blade)
            handed = re.findall(r'\b((?:(?:flat|smooth|noperspective)\s+)?)in\s+(\w+)\s+(\w+)\s*;', src)
            use = {'sampler2D': 'texture({0},vec2(0)).x', 'float': '{0}', 'int': 'float({0})', 'mat4': '{0}[0][0]', 'ivec3': 'float({0}.x)',
                   # (every part of one: what is handed on of a colour may be only its alpha)
                   'vec2': 'dot({0},vec2(1.))', 'vec3': 'dot({0},vec3(1.))', 'vec4': 'dot({0},vec4(1.))'}
            f = pack / n; f.parent.mkdir(parents=True, exist_ok=True)
            f.write_text('#version 150\n' + ''.join(f'uniform {t} {u};\n' for t, u in decl) + ''.join(f'{q}in {t} {u};\n' for q, t, u in handed)
                         + 'out vec4 fragColor;\nvoid main(){\n    float u=0.;\n'
                         + ''.join(f"    u+={use.get(t, '{0}.x').format(u)};\n" for t, u in decl + [(t, u) for _, t, u in handed]) + '    fragColor=vec4(0.,0.,0.,u*1e-30);\n}\n')
            cut.append(Path(n).stem)
    (pack / 'pack.mcmeta').write_text(json.dumps({'pack': {'pack_format': 15, 'description': 'botand mp: the great shaders cut down'}}))
    return cut

server = game_dir('server')
(server / 'eula.txt').write_text('eula=true\n')
(server / 'server.properties').write_text('\n'.join([
    'online-mode=false', 'enforce-secure-profile=false', 'level-type=minecraft\\:flat', 'generate-structures=false', 'spawn-protection=0',
    'pvp=true', 'difficulty=easy', 'spawn-monsters=false', 'spawn-animals=false', 'spawn-npcs=false', 'view-distance=5', 'simulation-distance=5',
    'server-port=25565', 'max-tick-time=-1', 'sync-chunk-writes=false', 'motd=botand mp test']) + '\n')
logs = out / 'logs'; logs.mkdir()
procs, displays = [], []
try:
    srv_log = (logs / 'server.out').open('w')
    only = [f"-Dbotand.mp.only={os.environ['MP_ONLY']}"] if os.environ.get('MP_ONLY') else []
    # (2.182.0) MP_STALL: the watcher stalls a frame as Crazy Diamond's H slams it down (MpClient.STALL)
    if os.environ.get('MP_STALL'): only.append('-Dbotand.mp.stall=1')
    # (2.241.0) MP_FAR: some of the characters alone, for MP_ONLY=crimsonfar
    if os.environ.get('MP_FAR'): only.append(f"-Dbotand.mp.far={os.environ['MP_FAR']}")
    # (2.243.0) MP_CASES: cases of one's own, for MP_ONLY=crimsoncounters
    if os.environ.get('MP_CASES'): only.append(f"-Dbotand.mp.cases={os.environ['MP_CASES']}")
    # (2.243.0) MP_LAST: T begun by the server itself as each of Kageno's R is so many ticks old (MpServer.atTheLast)
    if os.environ.get('MP_LAST'): only.append(f"-Dbotand.mp.last={os.environ['MP_LAST']}")
    srv = subprocess.Popen(['java', '-Xmx2G', '-Dbotand.mp.server=true', f'-Dbotand.mp.out={out}', *only,
                            f'-Dfabric.gameJarPath={LOOM / MC / "minecraft-extracted_server.jar"}', '-cp', cp,
                            'net.fabricmc.loader.impl.launch.knot.KnotServer', 'nogui'],
                           cwd=server, env=env, stdin=subprocess.PIPE, stdout=srv_log, stderr=subprocess.STDOUT, text=True)
    procs.append(srv)
    start = time.time()
    while 'Done (' not in (logs / 'server.out').read_text(errors='replace'):
        if srv.poll() is not None or time.time() - start > 600: sys.exit('server did not start, see ' + str(logs / 'server.out'))
        time.sleep(2)
    print('server up after', round(time.time() - start), 's', flush=True)
    clients = []
    for role, name in (('watcher', 'Watcher'), ('caster', 'Caster')):
        d = game_dir(role)
        (d / 'options.txt').write_text('onboardAccessibility:false\npauseOnLostFocus:false\njoinedFirstServer:true\nskipMultiplayerWarning:true\n'
                                       'soundCategory_master:1.0\nnarrator:0\ntutorialStep:none\nrenderDistance:5\nmaxFps:30\nlang:ko_kr\n')
        if not os.environ.get('MP_FULL'):
            cut = lite_shaders(d)
            with (d / 'options.txt').open('a') as f: f.write('resourcePacks:["vanilla","fabric","file/mp_lite"]\n')
            if role == 'watcher': print('drawn without', ', '.join(cut), flush=True)
        display = next(i for i in range(151, 199) if not Path(f'/tmp/.X{i}-lock').exists() and i not in displays)
        displays.append(display)
        procs.append(subprocess.Popen(['Xvfb', f':{display}', '-screen', '0', '854x480x24', '-nolisten', 'tcp'], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL))
        time.sleep(2)
        cenv = env.copy(); cenv.update({'DISPLAY': f':{display}', 'LIBGL_ALWAYS_SOFTWARE': 'true', 'GALLIUM_DRIVER': 'llvmpipe', 'ALSOFT_DRIVERS': 'null'})
        # (2.236.0: a client takes some 6 GB of memory outside Java under the software renderer; two of them and the server came to
        # more than the machine has, and one was killed. With few pools in the C library and what is freed given back at once
        # each takes .3 GB less, and 2 GB were left at the least)
        cenv.update({'MALLOC_ARENA_MAX': '2', 'MALLOC_MMAP_THRESHOLD_': '262144', 'MALLOC_TRIM_THRESHOLD_': '262144'})
        c = subprocess.Popen(['java', '-Xmx2G', f'-Dbotand.mp.role={role}', f'-Dbotand.mp.out={out}', *only,
                              f'-Dfabric.gameJarPath={LOOM / MC / "minecraft-client.jar"}', '-cp', cp,
                              'net.fabricmc.loader.impl.launch.knot.KnotClient', '--username', name, '--version', MC, '--accessToken', '0',
                              '--gameDir', str(d), '--assetsDir', str(LOOM / 'assets'), '--assetIndex', f"{MC}-{info['assetIndex']['id']}",
                              '--width', '854', '--height', '480'],
                             cwd=d, env=cenv, stdout=(logs / f'{role}.out').open('w'), stderr=subprocess.STDOUT)
        procs.append(c); clients.append((role, c))
        time.sleep(20)
    deadline = time.time() + 2700
    while any(c.poll() is None for _, c in clients) and time.time() < deadline:
        time.sleep(5)
    print(json.dumps({role: c.poll() for role, c in clients}), flush=True)
    srv.stdin.write('stop\n'); srv.stdin.flush()
    srv.wait(timeout=120)
    # MP_RESTART=1 (2.69.0): the server started once more on the same world, nobody joining, and stopped: a boss in play
    # as it stopped comes back where it was (server.txt gets its line again), and nothing fails on the way
    if os.environ.get('MP_RESTART'):
        srv_log2 = (logs / 'server-restart.out').open('w')
        srv = subprocess.Popen(['java', '-Xmx2G', '-Dbotand.mp.server=true', f'-Dbotand.mp.out={out}', *only,
                                f'-Dfabric.gameJarPath={LOOM / MC / "minecraft-extracted_server.jar"}', '-cp', cp,
                                'net.fabricmc.loader.impl.launch.knot.KnotServer', 'nogui'],
                               cwd=server, env=env, stdin=subprocess.PIPE, stdout=srv_log2, stderr=subprocess.STDOUT, text=True)
        procs.append(srv)
        start = time.time()
        while 'Done (' not in (logs / 'server-restart.out').read_text(errors='replace'):
            if srv.poll() is not None or time.time() - start > 600: sys.exit('server did not start again, see ' + str(logs / 'server-restart.out'))
            time.sleep(2)
        print('server up again after', round(time.time() - start), 's', flush=True)
        time.sleep(15)
        srv.stdin.write('stop\n'); srv.stdin.flush()
        srv.wait(timeout=120)
finally:
    for p in procs:
        if p.poll() is None: p.terminate()
    for p in procs:
        try: p.wait(timeout=20)
        except Exception: p.kill()
    for name in ('server', 'watcher', 'caster'):
        d = out / name
        for f in [d / 'logs/latest.log'] + list((d / 'crash-reports').glob('*.txt')):
            if f.exists(): shutil.copy(f, logs / f'{name}-{f.name}')
