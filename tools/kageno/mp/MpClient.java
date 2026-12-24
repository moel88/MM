package dev.sangwoo.botandmp;

import dev.sangwoo.celestialfall.client.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ConnectScreen;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.ScreenshotRecorder;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import static org.lwjgl.glfw.GLFW.*;

/**
 * Multiplayer smoke test, client half (only with -Dbotand.mp.role=caster|watcher). The caster joins
 * the dedicated server and plays every Kageno key through the real keyboard path on a fixed script;
 * the watcher stands in front of it. Both log what their client sees and save a frame every 4 ticks.
 */
public final class MpClient implements ClientModInitializer {
    private static final String ROLE=System.getProperty("botand.mp.role");
    private static final Path OUT=Path.of(System.getProperty("botand.mp.out","mp"));
    private static final String ADDRESS=System.getProperty("botand.mp.address","127.0.0.1:25565");
    /** "beatdown" (2.64.0, MP_ONLY=beatdown): only the beatdown's script, BEATDOWN_SCRIPT (the check that new rules and packets call for). */
    static final String ONLY=System.getProperty("botand.mp.only","");
    /** (2.182.0, MP_STALL) whether the watcher stalls a frame as Crazy Diamond's H slams it down (diamondBreakWatch). */
    static final boolean STALL=System.getProperty("botand.mp.stall")!=null;
    private static final String[] SKILLS={"M1","E","R","T","T+","Y","Q","H","G","P"};
    /** Script tick, then a key: a bare name taps it, "+"/"-" hold and release. */
    /**
     * Since 2.38.2: E is walked and aimed (the camera turns 50 degrees right as it starts, W held through its thrusts), R
     * is walked away from the watcher through it and after it ends (its slowdown must end with it), T held's camera
     * turns 39 degrees right after the first slash, and "DUMMY" runs /botand dummy atomic 30 (an Atomic with no player
     * caster, 30 blocks ahead). Since 2.43.0 the caster dashes (C) after the lone M1 at 2420, whose combo then breaks: the
     * log shows both in the cooldown list. Since 2.45.0 the caster sends the player list away with Tab and back, opens
     * the pause menu (Esc), asks for a reset (R) and confirms it (Enter): the server kills it and both clients' own logs
     * show the death message in chat; then it respawns. Both log the player list's names and whether it is away.
     * Since 2.51.0 the caster then takes Star Platinum as its stand ("/botand progress stand @s star_platinum"), brings it
     * out with Q, walks away with it for two seconds and sends it back with Q: both log how they see each player's stand
     * (out or not as the server tracks it, coming out, at rest or going back, and whether this client drew it).
     * Since 2.54.0 the caster holds the attack with the stand out (3315 to 3378), so Star Platinum punches the watcher
     * standing in front through a whole combo, the fourth throwing it: both log each punch they hear (who, which,
     * whether it landed and on whom, its age on their clock then), when its shout starts on their clock (it should start
     * a tick in, StandAttack.LEAD) and the cooldown list's rest. Since 2.56.0 only the hook and the finisher shout: the
     * jab and the cross are logged as shouting nothing, and the hook's shout as fading when the finisher's comes.
     * Since 2.57.0 the caster first holds E with the stand out (3315 to 3405), so Star Platinum rushes the watcher in
     * front through all its forty blows, walking forward through it (3330 to 3380, 90% slower; the speed window is
     * logged); both log the rush they hear (its start, its voice starting on their clock, every tenth blow and whom it
     * struck, how loud its blows sound, its end), the watcher how many cries of pain it heard from itself, and the
     * cooldown list. The punches follow (3440 to 3503). Since 2.59.0 the caster then throws the heavy punch (R) twice at
     * the watcher, brought back 2.5 blocks in front of it each time ("HOME": /execute ... tp): first unguarded, then
     * with the watcher holding its guard up (F, from when it hears that second heavy punch start): both log each heavy
     * punch they hear, when its voice and its blow start on their clock, how loud its blow sounds once it lands, and
     * whose guard it broke; the watcher logs its own guard (up, broken), the server how far it flew. Since 2.60.0 the
     * second, breaking the watcher's guard, does not throw it but incapacitates it for 2 s: the watcher tries the attack
     * 5 ticks after it lands (refused). Then the watcher takes Kageno ("KAGENO", for skills to try), the caster calls
     * the watcher 4.5 blocks in front of it ("FAR") and uses the
     * Star Finger (T) on it: both log the Star Finger they hear, when its sound starts on their clock and whom it struck;
     * the watcher, struck, tries the attack, the dash (C) and E (all refused: incapacitated), walks forward for 25 ticks
     * (95% slower; its speed is logged) and tries the attack again once the 3 s are over (it swings); it logs its own
     * incapacitation and speed as its client knows them, the server as it keeps them. Since 2.61.0 the caster then turns
     * back (a tap of its guard turns its body to the camera, so the watcher it calls is where it then inhales), calls the
     * watcher 2.5 blocks in front of it again and inhales, holding Y down since 2.62.0 (3922 to 4012): the watcher is
     * caught, drawn in and held in front of the stand while the caster walks on (3942 to 3972), and, held, tries the
     * attack, the dash (C) and E and to walk away (all of it refused: held and incapacitated, 95% slower); Y let up, the
     * inhale ends at once and the watcher, let go, tries the attack 3 ticks after (refused: half a second more) and 14
     * ticks after (it swings). Then the caster inhales again (4060 to 4130) with the watcher holding its guard up (F,
     * for 40 ticks from when it hears that inhale start): the guard holds it off, and once the guard comes down the
     * inhale, still sucking, catches it; and once more, Y let up two ticks after it went down (4150): over at once,
     * before it sucks. Both log each inhale they hear (its start, its sound starting on their clock, whom it caught,
     * the guards seen holding it off, its end), the watcher whether it is held and where it is from the caster, the
     * server the same as it keeps them and every blow on the watcher (none).
     */
    private static final String[] SCRIPT={
        "5 M1","18 M1","31 M1","44 M1",
        "90 F+","130 F-",
        "170 E","172 TURN50","174 W+","214 W-",
        "270 R","271 TURN180","272 W+","362 W-",
        "370 T","510 T+","527 TURN39","530 T-",
        "650 Y","770 Q","830 H","980 G",
        "1480 P","1700 P",
        "1760 P","1900 E",
        "2000 P","2420 M1",
        "2445 C",
        "2460 DUMMY",
        "3070 TAB","3100 TAB","3120 ESC","3135 R","3150 ENTER","3185 RESPAWN",
        "3230 STAND","3270 Q","3315 E+","3330 W+","3380 W-","3405 E-","3440 M1+","3503 M1-",
        "3560 HOME","3575 R","3650 HOME","3665 R","3730 KAGENO","3740 FAR","3755 T","3850 TURN180","3852 W+","3892 W-",
        "3900 TURN0","3902 F+","3906 F-","3912 HOME","3922 Y+","3942 W+","3972 W-","4012 Y-","4045 HOME","4060 Y+","4130 Y-",
        "4145 HOME","4150 Y+","4152 Y-","4175 Q","4225 END"};
    /**
     * Star Platinum's beatdown (2.64.0), on its own (MP_ONLY=beatdown): the caster takes Star Platinum, brings it out and
     * calls the watcher 2.5 blocks in front of it ("HOME"), at full health ("HEAL"), and uses G on it: the whole
     * cutscene (both log the beatdown they hear, its cutscene's sound starting, the camera and the bars, where the one
     * struck is shown; the server the watcher held, its health through it and where it is put down). Then G against the
     * watcher's guard ("GUARD+": the watcher holds F while the file OUT/guard is there): the guard breaks, no cutscene.
     * Then G on nobody (the watcher 8 blocks away, "AWAY"). Then G on the watcher brought down to a quarter of its
     * health ("HURT": /damage, 150 of 200): its blows leave it at one health and the fall kills it as it comes down;
     * the watcher respawns.
     */
    /**
     * A skill with a cutscene glows first (2.109.0, MP_ONLY=glow, CutsceneGlow): its key glows its caster half a second
     * (both clients log the glow they draw and how long; the caster its own lock and speed) and only then is it cast;
     * a blow as it glows cuts it short and its cooldown runs from then. Each skill twice: first with the watcher asked to
     * strike as it glows ("JAB+": the watcher's attack as it sees the glow begin: cut short, its cooldown on), then with
     * the cooldowns off ("NOCDON") and no strike (cast as the glow ends): Star Platinum's beatdown (G, the watcher 2.5
     * blocks in front, its whole cutscene), Kageno's H (the watcher in it), Lee So-sang's G (the watcher 30 blocks off).
     * The server logs each glow's start and end, cast or cut, the blows on it, its speed and the cooldown after.
     */
    private static final String[] GLOW_SCRIPT={
        "5 NOCDOFF","8 STAND","40 Q","90 HOME","95 HEAL","100 JAB+","110 G","130 JAB-","160 G",
        "200 NOCDON","210 HOME","215 HEAL","230 G",
        "560 NOCDOFF","570 STANDK","600 HOME","605 HEAL","610 JAB+","620 H","640 JAB-","660 H",
        "700 NOCDON","710 HOME","715 HEAL","730 H",
        "900 NOCDOFF","910 ISOSANG","940 HOME","945 HEAL","950 JAB+","960 G","980 JAB-","1000 G",
        "1040 NOCDON","1050 DIST30","1055 HEAL","1070 G",
        "1260 NOCDOFF","1300 END"};
    /**
     * Plain Minecraft for one player (2.110.0, MP_ONLY=vanilla, VanillaMode): the caster takes Star Platinum, brings it out
     * and calls the watcher 2.5 blocks in front of it; the watcher is put in its vanilla mode ("WVANILLA": /execute as
     * Watcher run botand vanilla) and the caster throws a whole combo at it, a heavy punch and (awakened) a time stop:
     * none may reach it. The watcher's vanilla mode off again, a combo lands. Both log the map as their client has it,
     * their game mode, their inventory key and view, and the other's vanilla mode and body (CombatClient.animate); the
     * server each player's vanilla mode, game mode and health, every blow on the watcher and whether the time stop holds it.
     */
    private static final String[] VANILLA_SCRIPT={
        "5 STAND","40 Q","90 HOME","95 HEAL","100 WVANILLA",
        "140 HOME","150 M1+","190 M1-","220 R","260 AWAKEN","280 H",
        "420 WVANILLA","440 HOME","445 HEAL","460 M1+","500 M1-",
        "540 Q","580 END"};
    private static final String[] BEATDOWN_SCRIPT={
        "5 STAND","40 Q","90 HOME","100 HEAL","110 G",
        "400 HOME","405 HEAL","410 GUARD+","430 G","455 GUARD-",
        "520 AWAY","535 G",
        "600 HOME","605 HEAL","612 HURT","625 G",
        "935 Q","980 END"};
    /**
     * Star Platinum's time stop (2.67.0), on its own (MP_ONLY=timestop): the caster takes Star Platinum, brings it out,
     * calls the watcher 2.5 blocks in front of it ("HOME") at full health ("HEAL") and stops time (H): while time is
     * stopped it throws a whole combo at the watcher (the fourth throws) and a heavy punch; the watcher, stopped, tries
     * the attack, the dash, to walk and its guard (all held), and logs whether its screen is held still and every sound
     * that played meanwhile (only the time stop's own may). Time moves again: both log the harm that came to whom, the
     * server the watcher's health (one blow of all of it) and how far it flew. Then H again (refused: its cooldown runs).
     */
    private static final String[] TIMESTOP_SCRIPT={
        "5 STAND","20 AWAKEN","40 Q","90 HOME","100 HEAL","110 H",
        "165 M1+","205 M1-","215 R",
        "330 HOME","340 H",
        "400 Q","440 END"};
    /**
     * The basic attack's stagger and the time stop's 20 blocks (2.68.0), on their own (MP_ONLY=stagger): the caster
     * (Kageno at first) calls the watcher 2.5 blocks in front of it and holds its attack down: M1's four hits at full
     * speed (the watcher, struck, mashes its own attack every 3 ticks: refused while it is staggered, the whole combo);
     * then three taps 20 ticks apart (each 12 ticks later than it could be: the watcher, free between them, strikes back
     * and staggers the caster, cutting its M1 short); then Star Platinum out, its punches at full speed while the
     * watcher walks into them ("WALK+": 90% slower while staggered); then its bare fists (Star Platinum in) at full
     * speed. Then H with the watcher 25 blocks away (it walks on: not stopped) and again 15 blocks away (stopped: its
     * walk held), and a third time 2.5 blocks away, throwing Star Platinum's punches at the stopped watcher (their
     * staggers kept until time moves again, StarPlatinumTimeStop.deferStagger). Both log whether they are staggered as
     * their clients know it, the watcher its tries, its strikes and how fast it walked while staggered and while free;
     * the server both players' staggers, strikes, blows and speed.
     */
    private static final String[] STAGGER_SCRIPT={
        "5 HOME","10 HEAL","30 M1+","70 M1-",
        "130 HOME","135 HEAL","140 M1","160 M1","180 M1",
        "240 STAND","270 Q","310 HOME","315 HEAL","318 WALK+","320 M1+","365 M1-","372 WALK-",
        "420 Q","460 HOME","465 HEAL","470 M1+","520 M1-",
        "550 AWAKEN","560 Q","600 DIST25","610 H","655 WALK+","690 WALK-",
        "780 DIST15","790 H","835 WALK+","870 WALK-",
        "950 HOME","960 H","1005 M1+","1040 M1-",
        "1150 Q","1190 END"};
    /**
     * Kujo Jotaro, the boss (2.69.0), on his own (MP_ONLY=boss): the server brings him in 8 blocks behind the caster's
     * mark before either client joins (both must be shown him as they come in). The caster takes Star Platinum and
     * brings it out; the watcher is brought down to 80 of its 200 ("WLOW"); a new Jotaro is called 3 blocks to the
     * caster's west ("BOSSHERE": the first is taken off the clients), and the caster strikes him once ("HITBOSS"): he
     * turns on the watcher first (the least health), the caster kept whole. At 420 he is brought down to 2300 health
     * ("BOSSDMG2700"): under 2500 his time stop is his to call (both players stopped in it, the watcher's screen held).
     * At 700 the caster fells him ("BOSSKILL": /damage by the caster): 5000 won to the caster and six boxes in a ring
     * where he fell; the watcher opens one ("OPENBOX", the server claims it for it, and once only). Then another
     * Jotaro, struck and brought down to 3000 ("BOSSDMG2000"), and both players go 40 blocks away ("FLEE"): with nobody
     * within his 30 blocks he lets his anger go, walks back and is whole again in 5 s; both come back ("RETURN") and
     * the script ends with him there (the server stops with him in play; MP_RESTART=1 starts it again to see him back).
     * Both log what their client knows of him (in its list, his body, his skin, his outfit, the boss bar, his anger, his
     * stand, his health in tenths), their screen held by a time stop, the boxes they see, and the player list (he is
     * not in it); the server logs him (whom he goes after, what he does, each blow on him), both players' health and
     * money and the boxes.
     */
    /**
     * X Chara the boss (2.137.0), on its own (MP_ONLY=xcharaboss): it stands before either client joins (each must be
     * shown it: its slim skin, its outfit, its aura); the caster strikes it and it fights the two for 30 seconds with
     * its knife and its skills, Q on and off (the server logs what it does each time that changes and every change of
     * the players' health; both clients log the casts and the events of its skills they hear); then it is killed (its
     * reward and its boxes) and the watcher opens a box.
     */
    private static final String[] XCHARABOSS_SCRIPT={
        "5 STAND","40 Q","80 BOSSHERE","100 HITBOSS",
        "700 BOSSKILL","740 OPENBOX","800 END"};
    private static final String[] BOSS_SCRIPT={
        "5 STAND","40 Q","60 WLOW","80 BOSSHERE","100 HITBOSS",
        "420 BOSSDMG2700",
        "700 BOSSKILL","740 OPENBOX",
        "790 BOSSHERE","810 HITBOSS","825 BOSSDMG2000","835 FLEE","1010 RETURN",
        "1080 END"};
    /**
     * The stand arrow (2.70.0; ten seconds since 2.71.0), on its own (MP_ONLY=arrow): the caster starts with no stand and two arrows in its main
     * hand; the server is told what the next arrow will do (the file OUT/rig, MpServer: Star Platinum, then the death).
     * The first stab (R) awakens Star Platinum, the caster trying to walk meanwhile (W, held by it); the arrow used again
     * with a stand ("USE": the item's use sent as R sends it, since a Star Platinum user's R is its heavy punch) is
     * refused (nothing starts, the arrow kept); the caster's stand is taken off again and the second stab kills it,
     * then it respawns. Both log every stab they hear (when, what it chose and when they heard it, cut short), the
     * caster's body as they draw it (the stab's pose on and off, how far down it went, lying where it fell as it dies),
     * the stab's sounds as they start and each player's stand; the server logs the caster held, its stand, the arrows in
     * its hand, its death and any move while held (there should be none).
     */
    private static final String[] ARROW_SCRIPT={
        "5 NOSTAND","10 ARROWS","20 RIGSTAR","30 R","60 W+","100 W-",
        "270 USE","300 NOSTAND","320 RIGDIE","330 R","400 W+","440 W-",
        "620 RESPAWN","700 END"};
    /**
     * Star Platinum called out and back, and its time stop for the awakened (2.72.0), on their own (MP_ONLY=call): the
     * caster takes Star Platinum and brings it out (Q) and back (Q) and out again: both log the call sound they play
     * for it (the call coming out, the sound of it going back) and how far into its coming out or going back it started
     * on their clock (it should start as it does). Its stand is then taken off it ("NOSTAND": it goes back by itself:
     * no sound) and given back and brought out (Q). Then H, not awakened: nothing at all (the server hears nothing);
     * awakened by the command ("AWAKEN": /botand progress awaken @s) H stops time, the watcher 2.5 blocks in front of
     * it stopped; the awakening taken back ("UNAWAKEN"), H is nothing again. Both log whether this client's player is
     * awakened, the time stop they hear; the server the caster's awakening and its time stop as it keeps them.
     */
    private static final String[] CALL_SCRIPT={
        "5 STAND","40 Q","100 Q","140 Q","180 NOSTAND","200 STAND","230 Q",
        "250 HOME","260 H","300 AWAKEN","330 H",
        "520 UNAWAKEN","550 H","600 Q","650 END"};
    /**
     * The long cooldowns (2.73.0), on their own (MP_ONLY=cooldowns; the server keeps the caster's cooldowns and, as it
     * comes back, the stand it had): the caster, Kageno, uses its Atomic (G) and waits it out (27.6 s), so its ten
     * minutes run; it leaves the server ("LEAVE": the pause menu's 나가기, TitlePortal.leaveMap) and joins again 5 s later:
     * the ten minutes begin again in full. It takes Star Platinum, is awakened, brings it out and stops time (H) with
     * the watcher 2.5 blocks in front of it (the two and a half minutes run once time moves again), then uses its
     * beatdown on nobody (the watcher 8 blocks away: its two minutes run once the opener is over). It resets its
     * character (Esc, R, Enter) and respawns 4 s later; it dies another way ("KILL": /kill) and respawns 4 s later; the
     * watcher kills it ("SLAIN": /damage by the watcher) and it respawns 4 s later: since 2.74.0 they begin again in
     * full as it comes back to life each time (they run on while it is dead; the Atomic sword's cooldown is on the new
     * body), since 2.74.1 only those of the stand it uses (Star Platinum's time stop and beatdown: Kageno's Atomic runs
     * on). It loses its stand ("NOSTAND") and the stand arrow gives it Star Platinum (R with the arrow in hand, the
     * server told to awaken it): its two in full again as the arrow chooses it, Atomic running on. It loses its stand
     * again, its next gacha pull is made an SSR ("PITY": the operator's count of 99 pulls since one) and it pulls once
     * ("PULL", as the gacha screen's 1회 asks; 2.74.1): Kageno, and Atomic in full again, the other two running on. It
     * leaves and joins once more, Kageno: Atomic in full again, the other two running on. Both log the long cooldowns
     * their client is told (LongCooldownsClient: each one's ready tick, the seconds from now, its length) and the
     * cooldown list (each entry's length and what is left of it); the server logs the caster's as kept with the world
     * and as each skill keeps its own, its deaths and its pull.
     */
    private static final String[] COOLDOWNS_SCRIPT={
        "5 G","600 LEAVE",
        "640 STAND","670 AWAKEN","680 Q","720 HOME","730 H",
        "900 AWAY","915 G",
        "990 ESC","1005 R","1020 ENTER","1100 RESPAWN",
        "1220 KILL","1300 RESPAWN",
        "1420 SLAIN","1500 RESPAWN",
        "1560 NOSTAND","1570 ARROWS","1580 RIGSTAR","1600 R",
        "1840 NOSTAND","1850 PITY","1870 PULL","1900 PULLED",
        "1960 LEAVE","2020 END"};
    /**
     * Another stand's cooldowns gone (2.74.2, user request: "걍 다른 스탠드를 끼면 다른 스탠드 쿨타임은 사라진다"), on their
     * own (MP_ONLY=swap; the server keeps the caster's cooldowns): the caster takes Star Platinum, is awakened and brings
     * it out, uses its beatdown on nobody (the watcher 8 blocks away) and stops time with the watcher 2.5 blocks in front
     * (two long cooldowns), then its heavy punch, its Star Finger, a short rush and a short inhale (four short ones). It
     * eats a Rokakaka (in its main hand, the left click's ask and the confirmation's 사용하고 초기화): its stand is none,
     * every box leaves the list and the server forgets the short ones. Star Platinum is given back by the command at once
     * (it begins nothing again): the two long ones are in the list again as they were, the short ones are not, and its
     * Star Finger, rush and inhale are used straight away (each would still have been cooling). It takes Kageno by the
     * command: Star Platinum's boxes leave the list; it uses Kageno's E, eats a Rokakaka again (its box leaves), and is
     * given Star Platinum back once more: only the two long ones. Both log the cooldown list (each entry's length and what
     * is left of it) and this client's stand; the server logs the caster's stand and its cooldowns, the long ones as kept
     * with the world and the short ones as Star Platinum's punches, rush and inhale and Kageno keep them.
     */
    private static final String[] SWAP_SCRIPT={
        "5 STAND","20 AWAKEN","40 Q","60 AWAY","70 G","110 HOME","120 H",
        "280 R","320 T","355 E+","375 E-","385 Y+","400 Y-",
        "420 FRUIT","430 EAT","450 CONFIRM",
        "490 STAND","500 Q","520 HOME","530 T","570 E+","585 E-","600 Y+","615 Y-",
        "640 STANDK","660 E","760 FRUIT","770 EAT","790 CONFIRM",
        "820 STAND","880 END"};
    /**
     * The long cooldowns begun in full whatever they were (2.74.3, user request: "그냥 단순하게 스탠드를 새로 얻거나
     * 죽으면 쿨타임 다시 처음부터 돌게하면 되는데"), on their own (MP_ONLY=fresh; the server keeps the caster's cooldowns and,
     * as it comes back, the stand it had). The caster, Kageno, loses its stand (its Atomic is forgotten at once) and is
     * given Kageno back by the command (which begins nothing: Atomic is ready), then leaves and joins again: Atomic, never
     * used, ten minutes from then. Star Platinum by the command (Atomic forgotten, nothing begun); /kill and back to life:
     * the beatdown in full, no time stop (not awakened); awakened by the command (still no time stop), /kill and back:
     * both in full. Not awakened any more (the time stop forgotten), no stand (the beatdown forgotten), and the stand
     * arrow gives it Star Platinum: the beatdown in full, no time stop. No stand again, its next gacha pull made an SSR:
     * Kageno, Atomic in full, nothing of Star Platinum's. Joining again, the caster's client drops the world's time packets
     * for 30 ticks (as if the server's time came late, MpLateTimeMixin): told Atomic's ten minutes as it joins, its
     * cooldown list must wait for the server's clock (CooldownHud.timed) and then show them, not put them 80 s ahead.
     * Both log the long cooldowns their client is told and the cooldown list (the caster also each change from joining
     * again until 100 ticks into the script: trace); the server logs the caster's as kept with the world and as each
     * skill keeps its own, its deaths, its stand and its awakening.
     */
    /**
     * Back to life by itself (2.107.0, MP_ONLY=death, user request: "죽으면 리스폰 화면이 뜨지 않고 ... 그 자리에서 5초 동안
     * 화면만 움직일수 있게 하다가 자동 부활"): the caster, Kageno, with the watcher 2.5 blocks in front of it, is killed
     * (/kill) and at once asks to come back (as an older client's respawn button: the server must hold it); dead, it
     * turns its camera with the right button held and the mouse moved ("DRAG": Minecraft's own mouse handlers), zooms out
     * with the wheel ("WHEELOUT") and tries the hotbar's 2, the attack, E and walking (none may go through); the server
     * brings it back five seconds after it died. Killed again, it leaves the server dead and joins again five seconds
     * later: the server brings it back five seconds after it is back. Both log every screen they are shown (no death
     * screen may come), the caster its health, camera and slot as they change, its own body in its world (gone a second
     * on, as Minecraft's: 2.107.1) and the watcher (still there through the five seconds: the world goes on for it); the
     * watcher the caster's body (falling dead where it fell, gone a second on in Minecraft's puff of smoke (2.107.1), then
     * back alive at the spawn); the server each death, where the body is and whether it is still in the world each
     * second, and each coming back.
     */
    private static final String[] DEATH_SCRIPT={
        "20 HOME","40 KILL","42 RESPAWN",
        "50 DRAG","80 WHEELOUT",
        "90 2","95 M1","100 E","105 W+","125 W-",
        "200 KILL","215 LEAVE",
        "560 END"};
    /** (2.107.0, MP_ONLY=death) The script tick the caster's right-button drag began (-1 for none), and its camera's way then. */
    private int dragAt=-1;private float dragFrom;
    private static final String[] FRESH_SCRIPT={
        "10 NOSTAND","30 STANDK","50 LEAVE",
        "70 STAND","90 KILL","170 RESPAWN",
        "200 AWAKEN","220 KILL","300 RESPAWN",
        "320 UNAWAKEN","330 NOSTAND","340 ARROWS","350 RIGSTAR","370 R",
        "620 NOSTAND","630 PITY","650 PULL","680 PULLED","720 END"};
    /**
     * Star Platinum's users resist another's stopped time for two seconds (2.75.0, user request: "스타플래티나는 시간정지
     * 면역이 2초 있게 만들어줘"), on their own (MP_ONLY=resist; nobody is healed). The caster takes Star Platinum, is
     * awakened and brings it out; the watcher is given Star Platinum and the awakening too ("WSTAR", "WAWAKEN") and
     * brings its own out (Q, as it sees it has it), and is called 2.5 blocks in front of the caster. The caster stops
     * time (H): the watcher, not stopped, tries its own time stop (H), the inhale (Y) and the beatdown (G) (all refused
     * while it resists), jabs the caster (it lands at once: the caster moves in its own stopped time) and walks back (S
     * held from 16 ticks in to 64): it walks on until its two seconds are up and stands stopped from there, its screen
     * held, until time moves. The watcher logs each tick of it how far it moved, whether its screen is held and whether
     * its client holds it; both log whom the time stop held when (the watcher appears in it two seconds in); the server
     * the watcher resisting and then stopped (and where), its own skills refused, and both players' health through it;
     * and on its own clock (a slow client lags far behind it) asks the watcher's own time stop, inhale and beatdown
     * straight while it resists (refused), and strikes it through the game's own blow path while it resists (landing at
     * once) and once it stands stopped (kept until time moves).
     */
    private static final String[] RESIST_SCRIPT={
        "5 STAND","20 AWAKEN","40 Q","60 WSTAR","65 WAWAKEN","90 HOME","100 HEAL","110 H",
        "330 Q","360 END"};
    /**
     * Lee So-sang's basic attack (2.77.0; 2.77.2 at the pace of the user's videos of each hit: the fourth starts 51 ticks
     * into the combo and throws its slash flying 14 ticks later, so the attack is held that long), on its own
     * (MP_ONLY=isosang): the caster takes Lee So-sang ("ISOSANG"), calls the watcher 2.5 blocks in front of it at full
     * health and holds its attack down: the four hits at full speed (the last can take no guard). Then a hit, and the next
     * 40 ticks later: the combo has broken and the attack rests (that press refused), and a press after the rest starts the
     * first hit again. Then the four hits with the watcher 8 blocks away ("AWAY": the first three strike no one) and
     * brought back in front of the caster, its guard up ("GUARD+"), as the fourth comes: its thrown slash goes through the
     * guard, reaching it a tick into its flight. Both log every hit they see (its number, the tick
     * it began on, its age as they heard of it), whom its blows struck and its sounds as they start (at what age of the
     * hit), the watcher its own staggers and every move of its body (a blow throws no one); the server the caster's hits
     * and blows, the watcher's health, its staggers and any move of it.
     */
    private static final String[] ISOSANG_SCRIPT={
        "5 ISOSANG","40 HOME","45 HEAL","60 M1+","124 M1-",
        "190 HOME","195 HEAL","200 M1","240 M1","272 M1",
        "330 AWAY","335 HEAL","338 GUARD+","350 M1+","402 HOME","414 M1-","440 GUARD-",
        "500 END"};
    /**
     * Lee So-sang's E (2.80.0, MP_ONLY=isosange): the four hits at full speed, then E at once after the fourth (its rest
     * is gone: the next press starts the empowered first then, not 1.2 s after the fourth's motion), the empowered combo
     * at full speed against the watcher 2.5 blocks in front at full health (three swords thrown, the second and third
     * half as hard again, the step back and the giant sword's thrust, which throws the watcher), E again (refused: 15 s
     * from the thrust's end), and a press once the rest is over (a plain first: the empowerment is spent). Both log the
     * hits they see, the swords thrown and where they stopped, whom each struck and the sounds; the caster where it stands
     * (the step back); the server the hits, the blows, the watcher's health and throw, and the caster's E.
     */
    private static final String[] ISOSANGE_SCRIPT={
        "5 ISOSANG","40 HOME","45 HEAL","60 M1+","128 M1-",
        "130 E","132 HOME","133 HEAL","134 M1+","205 M1-",
        "215 E","230 HOME","235 HEAL","242 M1","280 END"};
    /**
     * Lee So-sang's R (2.81.0, MP_ONLY=isosangr): R at the watcher 2.5 blocks in front at full health (the sweep stands
     * where the caster does, strikes it 20, throws no one, staggers no one), R again at once (refused: 20 s from its end);
     * once it is ready, the watcher 8 blocks ahead in the crosshair: the sweep stands out toward it and strikes it; the
     * attack pressed a little before R lets go (kept, the first hit as it does); then R pressed a little before a hit lets
     * go (kept, R as it does) at the watcher with its guard up (no guard takes it). Both log the swings they see (where R's
     * sweep stands, whom it struck, its sound); the server the caster's R (where it stands, when it is ready again) and
     * hits, the watcher's health and any move of it.
     */
    private static final String[] ISOSANGR_SCRIPT={
        "5 ISOSANG","40 HOME","45 HEAL","60 R","100 R",
        "500 DIST8","505 HEAL","520 R","536 M1","538 M1-",
        "940 HOME","945 HEAL","950 GUARD+","962 M1","964 M1-","966 R","1010 GUARD-",
        // (2.81.1) R held: the watcher 25 blocks ahead in the crosshair (the camera all but level, so its crosshair reaches
        // them), R held down 12 ticks: the sword sent to them once it has been held 8
        "1395 PITCH2","1400 DIST25","1405 HEAL","1420 R+","1432 R-","1500 END"};
    /**
     * Lee So-sang's H (2.82.0, MP_ONLY=isosangh): H with the watcher 2.5 blocks in front at full health (its swords strike
     * it 30 as they come down and 5 every 5 s after, no guard, no throw); the attack and E while it is under way (refused:
     * only R may be used up there; since 2.95.0 the attack is 회풍만검 once its swords stand, 1.35 s in: the second press,
     * 3 s in, sends six swords of 2 at the watcher if the crosshair is near it, MP_ONLY=isosangvolley), R from the sword (it strikes the watcher 20 from the formation's ground; the watcher
     * put 3 blocks before the caster first: 2.82.3, the caster leapt across past it; 2.82.4, the caster stands where it
     * leapt, on the formation's outer ring, its middle 8.7 blocks ahead), H again (refused: under way), and H once it is
     * over (refused: 60 s from its end). The
     * caster stands on the sword some 39 s with nothing under it: the server must not take it for flying. Both log the
     * formation they see (its middle, the caster's height over it as drawn and as it is, and 2.82.3 how far off the plan's
     * place level the caster is and is drawn), its sounds, and the caster's H; the server the caster's formation, its
     * height, how far off where it holds the caster (every other tick as they leap), and its strikes, and the watcher's health.
     */
    private static final String[] ISOSANGH_SCRIPT={
        "5 ISOSANG","40 HOME","45 HEAL","50 GAUGE","60 H","75 M1","100 E","120 M1","130 DIST3","140 R","200 H",
        "930 H","980 END"};
    /**
     * Lee So-sang's G (2.83.0, MP_ONLY=isosangg): G with the watcher 30 blocks ahead at full health (2.87.1: 21 past where
     * its sword strikes, in the blast's 62 × 47 blocks but out of the 20 blocks round it before): the watcher is struck 50
     * as it strikes (4.85 s), no guard, no throw; G again while it
     * is under way (refused), the attack while it holds the caster (refused), and G once it is over (refused: 5 minutes).
     * The caster's camera is in its cutscene, in its own space (the world hidden), until 4.83 s; the watcher's never is, nor
     * does its world hide: it sees the caster's hand, and where it struck, the landing's fire and dust. Both log what they
     * see of it (its recording, where it strikes, their space and camera every half second, the landing drawn) and its
     * sound; the server the caster's G (where it strikes, when it is ready again), the caster held where it stood and
     * unharmed, and the watcher's health.
     */
    private static final String[] ISOSANGG_SCRIPT={
        "5 ISOSANG","40 DIST30","45 HEAL","60 G","75 G","90 M1","300 G","360 END"};
    /**
     * Lee So-sang's Z (2.93.0, MP_ONLY=isosangz): H with the watcher 2.5 blocks in front, then Z three times within ten
     * seconds of the first, each onto a sword the caster's camera turns to ("ZAIMdeg": of its formation, the one nearest
     * deg degrees clockwise of where the camera looks, 3.5 to 10 blocks off), a fourth at once (refused: its twenty
     * seconds' cooldown runs from the third), one once that is over and none after it (its cooldown runs from its
     * window's end), R from the sword it stands on then (the sweep stands there), and Z after the window (refused). Both
     * log each flight they hear of (from which sword to which), the caster every tick through it and after (hidden or not,
     * how far off the plan it is and is drawn), and the caster's Z as their client has it; the server the caster's Z as it
     * changes and every tick of each flight how far off where the formation holds them the caster is.
     */
    private static final String[] ISOSANGZ_SCRIPT={
        "5 ISOSANG","40 HOME","45 HEAL","50 GAUGE","60 H",
        "100 ZAIM30","104 Z","140 ZAIM-40","144 Z","180 ZAIM35","184 Z","210 ZAIM-30","214 Z",
        "600 ZAIM30","604 Z","700 R","810 ZAIM-30","814 Z","950 END"};
    /**
     * Lee So-sang's H's dodge (2.94.0, MP_ONLY=isosangdodge): H with the watcher 10 blocks behind the caster (out of the
     * formation: its swords do not strike it), then the caster struck three times by the watcher ("HITME": /damage Caster 4
     * minecraft:player_attack by Watcher) once the swords stand (2 s in) and 1.5 s apart: the first does not reach it (its
     * health as it was) and it is moved onto a sword of the formation at random (as Z moves it: both hear the flight and
     * its sound; its own Z as it was), the second and the third do (4 each). Both log each flight they hear and the caster
     * through it (as for Z), the server the caster's health, its dodge (used or not) and the sword it stands on as they
     * change, and every tick through each move how far off where the formation holds it the caster is.
     */
    private static final String[] ISOSANGDODGE_SCRIPT={
        "5 ISOSANG","40 DIST-10","45 HEAL","50 GAUGE","60 H","100 HITME","130 HITME","160 HITME","260 END"};
    /**
     * Lee So-sang's H basic attack, 회풍만검 (2.95.0, MP_ONLY=isosangvolley): H with the watcher 20 blocks ahead (out of the
     * formation: its swords do not strike it), then on the sword the caster's camera onto the watcher ("VAIM") and the
     * attack ("VM1", its crosshair's pick sent with it): six swords of 2 come down on the watcher (200 to 188, no throw);
     * again 1.6 s later (refused: once every 3 s), again once that is over (188 to 176); (2.95.2) then the watcher moved
     * on to 23 blocks ahead ("DIST23": 17.4 from the formation's middle, out of the reach of the formation and 3 blocks
     * more; as that volley's last sword comes down, which follows it out there all the same, within VOLLEY_LEASH, the
     * server's "watcher moved" lines then being the move and its fall) and the camera onto it again: it is not picked,
     * the swords come down at the reach's edge on the ground before it, no one struck (176 kept); then the camera onto the ground 50 degrees to the left 10 blocks off ("VGROUND-50")
     * and the attack: the swords come down there, no one struck. Both log each volley they hear (on whom, where it comes
     * down as drawn here against the watcher's chest, how many swords are drawn as they fan out, fly and strike) and its
     * sound; the server each volley, its blows and the watcher's health.
     */
    /**
     * Lee So-sang's T (2.96.0, MP_ONLY=isosangt): H with the watcher 20 blocks ahead (out of the formation: its swords do
     * not strike it, within T's reach), then on the sword the caster's camera onto the watcher ("VAIM") and T where it
     * looks ("VT", its crosshair's pick sent with it): the caster dashes at the watcher and cuts it (6), six swords of 2
     * and three slashes of 4 come down on it (200 to 170, no throw), and the caster lands just in front of it at its side
     * (2.96.2; 2.96.0 to 2.96.1 3 blocks beyond it) and flies on onto a sword on the other side of the formation from the
     * one it began on (2.96.1); 2.96.4 (no cooldown for now, again as she stands on the far sword, a press a moment before
     * kept for then): T again 3 ticks in (refused: it holds her), 9 ticks in (kept: it goes 14 ticks in, from the far
     * sword, the first's last swords and slashes still coming down), and so a third (200 to 170 to 140 to 110); then the
     * camera onto the ground 50 degrees to the left 10 blocks off ("VGROUND-50") and T: the caster dashes there, the
     * blows come down there, no one struck (170 kept). Both log each T they hear (on whom, where she lands against the
     * watcher, the swords she flies from and to, how late) and, every tick through it, the caster hidden or not, how far
     * off the plan it is and is drawn; the server each T, its blows, the watcher's health and how far off where the
     * formation holds them the caster is through it.
     */
    private static final String[] ISOSANGT_SCRIPT={
        "5 ISOSANG","40 DIST20","45 HEAL","50 GAUGE","60 H","100 VAIM","104 VT","107 VT","112 VAIM","113 VT","126 VAIM","127 VT","440 VGROUND-50","446 VT","530 END"};
    /**
     * Lee So-sang's Y (2.97.0, MP_ONLY=isosangy): H with the watcher 20 blocks ahead (out of the formation: its swords do
     * not strike it, within Y's reach), then on the sword the caster's camera onto the watcher ("VAIM") and Y where it
     * looks ("VY", its crosshair's pick sent with it), the watcher asked to walk to its left from 3 ticks in ("WALK+"): the six
     * swords show over it, their ring following it as it walks until the server sets it (9 ticks in), and come down on it
     * two at a time: thirteen blows, 200 to 160, no throw; caged from the first (0.55 s) to 1.55 s: incapacitated, its walk
     * 80% slower (its steps a fifth as long), free again after. Y again 3 ticks in (refused: under way) and at 3 s (refused:
     * its 20 s cooldown). Both log each Y they hear (on whom, its ring against the watcher's feet, how late) and, every
     * tick through it, the ring as drawn against the watcher, the caster's height drawn and planned (her leap) and the
     * swords drawn; the watcher its own steps and whether it is held; the server each Y, its blows, the watcher's health,
     * whether it is caged and its steps.
     */
    private static final String[] ISOSANGY_SCRIPT={
        "5 ISOSANG","40 DIST20","45 HEAL","50 GAUGE","60 H","100 VAIM","104 VY","107 VY","107 WALK+","150 WALK-","160 VAIM","164 VY","240 END"};
    /**
     * Lee So-sang's H again (2.101.0, MP_ONLY=isosanghh): H with the watcher out of the formation ("WPOS15.5/8.5": 15.5
     * blocks ahead of the caster and 8.5 to its right, 13 from the formation's middle: its first 30 does not strike it),
     * then the watcher put well inside the band ahead of her ("WPOS11/3": the band turns with her toward the crosshair as
     * she presses, by some degrees, and the first check's watcher at its far corner was left just out of it), H again as
     * every sword of the formation stands (40 ticks in): the formation is
     * over, its swords the finale's, five blows of 12 on the watcher as they come down (200 to 140), no throw; H again 3
     * ticks in (refused: it holds her) and 140 ticks in (refused: H's cooldown). Both log the finale they hear (its
     * recording, where she stands, the formation it takes), every few ticks the formation's swords still standing as drawn
     * and the finale's, how high the caster is drawn and really is, whether her hand is empty and (the caster) whether her
     * cutscene is on; the server its start, its blows, the watcher's health, the formation over, H's ready tick, and how
     * high over where she stands the caster is.
     */
    private static final String[] ISOSANGHH_SCRIPT={
        "5 ISOSANG","40 HOME","45 HEAL","50 GAUGE","60 H","62 WPOS15.5/8.5","98 WPOS11/3","100 H","103 H","240 H","300 END"};
    /**
     * Lee So-sang's H gauge (2.113.0, MP_ONLY=isosanggauge): H with an empty gauge (refused), the caster's combo on the
     * watcher 2.5 blocks in front (each hit fills one: four), E and the empowered combo (four more: full), H (it lays the
     * formation with the watcher in it: its first blow slows the watcher 70% for 3 s, then 50% while it stands in it),
     * the watcher sent out of it (the slow lifts), T three times (each takes a fifth: the formation's end moves sooner,
     * told to the watcher's client), the formation running dry (its swords flare and it ends then, the watcher's client
     * too); then the cooldowns off, the gauge full (/botand gauge), H and H again (the gauge empty at once). Both log the
     * caster's gauge as their HUD has it, the formation's end as told, and their own slow; the server the caster's gauge,
     * the formation's dry and flare ticks, and the watcher's slow.
     */
    private static final String[] ISOSANGGAUGE_SCRIPT={
        "5 ISOSANG","40 HOME","45 HEAL","60 H","70 M1+","140 M1-","142 E","150 HOME","152 HEAL","155 M1+","232 M1-",
        "240 HOME","245 HEAL","260 H","380 DIST20","400 VAIM","404 VT","420 VAIM","424 VT","440 VAIM","444 VT",
        "700 NOCOOL","705 GAUGE","710 HOME","715 H","760 H","900 END"};
    private static final String[] ISOSANGVOLLEY_SCRIPT={
        "5 ISOSANG","40 DIST20","45 HEAL","50 GAUGE","60 H","100 VAIM","104 VM1","134 VAIM","136 VM1","170 VAIM","174 VM1",
        "200 DIST23","236 VAIM","240 VM1","296 VGROUND-50","302 VM1","380 END"};
    /**
     * X Chara's G, the sword dance (2.112.0, MP_ONLY=xchara): the caster takes X Chara and its cooldown is on; the watcher
     * 5 blocks in front of it. G against the watcher's guard ("GUARD+"): blocked as the "!!!" shows, its 3 minutes' cooldown
     * on; G again (refused: its cooldown). The cooldowns off ("NOCDON"), G and the watcher's guard raised as the "!!!"
     * shows: blocked then. G and the caster struck as the "!!!" shows ("HITME"): called off. G again on the watcher at full health: the whole of it, the strange space on both clients, its
     * 40 blows (200 to 140), the watcher sent flying. Both log every sword dance they hear of (its moments as they change,
     * whom it marks), the "!!!" they draw, whether their camera is in its strange space and where, whether they are held;
     * the server its start, its strange space, its end, what it dealt, its ready tick, the watcher's health and flight.
     */
    /**
     * The samurai's G, the one flash (2.143.0, MP_ONLY=samurai), as X Chara's G's script: the caster takes the samurai and
     * its cooldown is on; the watcher 5 blocks in front of it. G against the watcher's guard ("GUARD+"): blocked, its 3
     * minutes' cooldown on; G again (refused: its cooldown). The cooldowns off ("NOCDON"), G and the watcher's guard
     * raised before its dash: blocked then. G and the caster struck before its dash ("HITME"): called off. G again on the
     * watcher at full health: the whole of it, its cutscene on both clients, its eight blows (70 in all), the watcher
     * thrown up. Both log every G they hear of (its moments as they change, whom it marks), the part of its cutscene
     * their camera is in as it changes, and whether they are held; the server its start, its cutscene, its end, what it
     * dealt, its ready tick, the watcher's health and flight.
     */
    private static final String[] SAMURAI_SCRIPT={
        "5 SAMURAI","8 NOCDOFF","40 DIST5","45 HEAL","50 GUARD+","62 G","80 GUARD-","90 G",
        "110 NOCDON","120 G","126 GUARD+","150 GUARD-","170 G","176 HITME","200 HEAL","205 DIST5","210 G","420 END"};
    private static final String[] XCHARA_SCRIPT={
        "5 XCHARA","8 NOCDOFF","40 DIST5","45 HEAL","50 GUARD+","62 G","80 GUARD-","90 G",
        "110 NOCDON","120 G","126 GUARD+","150 GUARD-","170 G","176 HITME","200 HEAL","205 DIST5","210 G","470 END"};
    /**
     * X Chara's basic attack (2.114.0, MP_ONLY=xcharam1; since 2.118.0 the four swings are the same with the hack on or
     * off, and this script, which leaves the hack off, swings the plain four: MP_ONLY=xcharaplain is the fuller check): the
     * caster takes X Chara, its cooldowns on. The whole combo into the watcher 3 blocks ahead (the attack held: 6, 6, 6,
     * 10; no blow but the lunge moves it, the lunge throws it). Again with the watcher's guard up (the first three kept
     * off, the lunge through it). One hit and nothing more: the combo breaks and the attack rests (a press in the rest
     * refused, one after it the first hit again). The caster struck in the middle of a hit: it stops short and rests.
     * The watcher 6 blocks ahead: nothing reaches it (until 2.118.0 the hack's thrusts threw knives of light that far).
     * Last the watcher's guard raised only once the second hit is in (18 ticks after the press): the chop kept off, the
     * lunge through its guard (it takes none). The server leaves the watcher where the script puts it and where the
     * lunge throws it (MpServer.restore). Both clients log every swing as they hear it (which hit, how late), its blow's
     * struck as told, a swing stopped short, the sound they start and the caster's hit count; the server each hit, its
     * blow, the rest, the watcher's health, guard and moves.
     */
    private static final String[] XCHARAM1_SCRIPT={
        "5 XCHARA","8 NOCDOFF",
        "40 DIST3","45 HEAL","60 M1+","104 M1-",
        "170 DIST3","175 HEAL","180 GUARD+","195 M1+","239 M1-","250 GUARD-",
        "320 DIST3","325 HEAL","330 M1","370 M1","400 M1",
        "470 DIST3","480 M1","482 HITME","488 M1","530 M1",
        "600 DIST6","605 HEAL","610 M1+","654 M1-",
        "720 DIST3","725 HEAL","740 M1+","758 GUARD+","784 M1-","800 GUARD-",
        "880 END"};
    /**
     * X Chara's Q, the hack (2.115.0, MP_ONLY=xcharaq): the caster takes X Chara. Q: on. Q: off. Q twice within 8 ticks:
     * on once (the second is not heard). The whole combo into the watcher 3 blocks ahead with it on (hits 1 to 4: 6, 6, 6,
     * 10, the same swings as with it off, 2.118.0). Another stand: off by itself; X Chara again: still off until Q. Slain with it on: off,
     * and the new body comes back without it; Q on the new body: on. Both clients log each player's hack as they see it
     * change (and whether the panel is drawn in their other hand) and the sounds they start for it; the server the
     * caster's hack as it changes (with why it may or may not be on), and the combo as for xcharam1.
     */
    private static final String[] XCHARAQ_SCRIPT={
        "5 XCHARA","8 NOCDOFF","40 DIST3","45 HEAL",
        "60 Q","100 Q",
        "140 Q","143 Q",
        "175 HEAL","180 M1+","224 M1-",
        "300 STAND","330 XCHARA","360 Q",
        "400 SLAIN","560 Q",
        "620 END"};
    /**
     * X Chara's swings and the hack between hits (2.117.0, MP_ONLY=xcharaplain; 2.118.0: the same four swings with the
     * hack on or off, one sound for all): the caster takes X Chara, its hack off as it comes. The plain four into the
     * watcher 3 blocks ahead (the attack held: hits 5 to 8, one blow each: 6, 6, 6, 10; no blow but the lunge moves it,
     * the lunge throws it). Again with the watcher's guard up (the three cuts kept off, the lunge through it). The
     * attack held and Q struck once the second swing has begun: hits 5 and 6, then 3 and 4 (the hack on: the same chop
     * and lunge, 6 and 10, told as the kind the clients draw a purple cut for). The hack on now: held again and Q struck
     * once the second has begun: hits 1 and 2, then 7 and 8. Last one swing and nothing more with the hack off: it
     * breaks and rests. Both clients log every swing as they hear it (which hit: 1 to 4 begun with the hack on, 5 to 8
     * plain), its blow's struck, the sound they start (xchara_slash for every swing, two ticks before its blow) and
     * each player's hack as it changes; the server each hit, its blow, the rest, the watcher's health, guard and moves,
     * and the caster's hack as it changes.
     */
    private static final String[] XCHARAPLAIN_SCRIPT={
        "5 XCHARA","8 NOCDOFF",
        "40 DIST3","45 HEAL","60 M1+","104 M1-",
        "170 DIST3","175 HEAL","180 GUARD+","195 M1+","239 M1-","250 GUARD-",
        "320 DIST3","325 HEAL","330 M1+","344 Q","374 M1-",
        "440 DIST3","445 HEAL","450 M1+","464 Q","494 M1-",
        "560 DIST3","565 HEAL","570 M1","610 M1","640 M1",
        "700 END"};
    /**
     * (2.121.0: the restore is Y's, and R the cleave. The script now: R, Y and G with the hack off, none heard. Q. The
     * caster hurt, Y: 65 healed 8 ticks in; Y again refused; E: nothing. The watcher walking ("WALK+"), R: the blow 24
     * ticks in takes 18 off it and it cannot move or act for 20 ticks (the server logs how far it moved through it). R
     * again: refused (12 s from its end). After that, R on the watcher's guard: struck all the same. After that, R and
     * the caster struck before the blow ("HITME"): stopped short, its cooldown from then; R again refused. Last G on the
     * watcher's guard.)
     * (2.124.0: R with the hack off is the jab, so it is no longer pressed with the hack off at the start; after the G, Q
     * turns the hack off and, the watcher walking, R: the jab's blow 14 ticks in takes 13 off it and it cannot move or act
     * for 160 ticks, its X on its face on both clients for as long, the caster's knife lit by it until the blow. R again:
     * refused (45 s from its end). The cooldowns off, R on the watcher's guard: struck all the same. R and the caster
     * struck before the blow ("HITME"): stopped short.)
     * (2.133.0: the cleave is gone; H with the hack on is the terrain delete, its own check MP_ONLY=xcharaerase; its H
     * steps are out of this script.)
     * (2.125.0: the cleave is H's with the hack on, so every R above with the hack on is an H now. After the jab's part, Q
     * turns the hack on again and R is the double: on the watcher 5 blocks ahead, the "!!!", seized 17 ticks in, in the
     * wall 40 ticks in (20 off it, put at the wall's foot some 8 blocks behind where it stood, unable to move or act for
     * 30 ticks), over 70 ticks in; R again while it runs and after: refused (20 s from its end). The cooldowns off: R on
     * the watcher's guard (blocked at once); R and the guard raised as the "!!!" shows (blocked then); R and the caster
     * struck as the "!!!" shows ("HITME": called off); R once more and the watcher's guard raised only after it is seized
     * (too late: into the wall all the same). Both clients log the double as they hear of it, and whether it holds them.)
     * X Chara's E with the hack on, the restore, and the hack's G (2.119.0, MP_ONLY=xcharae): the caster takes X Chara,
     * its cooldowns on, its hack off as it comes. E, then G on the watcher 3 blocks ahead, with the hack off: neither is
     * heard. Q: the hack on. The caster hurt 120 ("CHURT": /damage Caster 120), then E: the press, 65 healed 8 ticks in.
     * E again at once: refused (its cooldown, 20 s from its end). Once it is over (440 ticks on) E and the caster struck
     * by the watcher before the press lands ("HITME"): stopped short, no heal, the cooldown from then. Last G with the
     * hack on and the watcher's guard up: the "!!!" and blocked (G is heard with the hack on). Both clients log the
     * caster's E as they hear of it (started, healed how much, stopped short; its sound), the hack as it changes and the
     * sword dance; the server the caster's health at each change, its E (when it began, whether it healed, when it is
     * ready again), its hack and its G.
     */
    private static final String[] XCHARAE_SCRIPT={
        "5 XCHARA","8 NOCDOFF","40 DIST3","45 HEAL",
        "75 E","90 G",
        "110 Q","130 CHURT","150 E","175 E","185 Y",
        "226 WALK+","300 WALK-","310 DIST3",
        "500 HEAL","505 GUARD+","600 GUARD-",
        "800 DIST3",
        "880 GUARD+","890 G","930 GUARD-",
        "960 Q","975 DIST3","980 HEAL","990 WALK+","1000 R","1030 R","1200 WALK-",
        "1210 NOCDON","1215 DIST3","1220 GUARD+","1230 R","1260 GUARD-",
        "1430 DIST3","1440 R","1443 HITME","1470 NOCDOFF",
        "1480 Q","1490 DIST5","1495 HEAL","1500 R","1530 R","1580 R",
        "1600 NOCDON","1605 DIST5","1610 HEAL","1615 GUARD+","1625 R","1650 GUARD-",
        "1670 DIST5","1680 R","1686 GUARD+","1710 GUARD-",
        "1730 DIST5","1740 R","1745 HITME",
        "1780 DIST5","1785 HEAL","1790 R","1812 GUARD+","1840 GUARD-",
        "1920 NOCDOFF","1940 END"};
    /**
     * X Chara's T with the hack on, the weakening, and the restore back on E (2.126.0, MP_ONLY=xcharat): the caster
     * takes X Chara, its cooldowns on. T with the hack off: not heard. Q. The caster struck by the watcher ("HITME":
     * 4) and one swing at the watcher 3 blocks ahead (6), to compare. T on the watcher: the "!!!", weakened 15 ticks
     * in for 400. T again at once: refused (50 s from when it took). The caster struck by the weakened watcher (3: three
     * quarters) and one swing at it (7.5: a quarter more). The caster hurt 120, then E: 65 healed (the restore is E's
     * again), Y: nothing. Once the weakening is over (400 ticks on), struck and swung again: 4 and 6 again. The
     * cooldowns off: T on the watcher's guard (blocked at once, nobody weakened); T and the caster struck as the "!!!"
     * shows (called off); T, and T again once it took (weakened anew: the full 400 again, not more); the watcher slain
     * while weakened ("WLOW" twice: each 120 a quarter more), its weakening over with it, its new body not weakened.
     * Both clients log whom they hold weakened and the casts as they hear of them, and the warning sound.
     */
    private static final String[] XCHARAT_SCRIPT={
        "5 XCHARA","8 NOCDOFF","40 DIST3","45 HEAL",
        "60 T","80 Q",
        "100 HITME","120 M1",
        "200 DIST3","205 HEAL","210 T","240 T",
        "260 HITME","300 M1",
        "350 CHURT","360 E","400 Y",
        "640 DIST3","650 HITME","670 M1",
        "740 NOCDON","745 DIST3","750 GUARD+","760 T","790 GUARD-",
        "810 DIST3","820 T","824 HITME",
        "860 DIST3","870 T","900 T",
        "960 WLOW","975 WLOW",
        "1120 DIST3","1130 HITME",
        "1160 NOCDOFF","1180 END"};
    /**
     * X Chara's Y with the hack on, the pull (2.127.0, MP_ONLY=xcharay): the caster takes X Chara, its cooldowns on.
     * The watcher 8 blocks ahead; Y with the hack off: not heard. Q. Y on the watcher: the "!!!" at once, pulled 7
     * ticks in to 1.5 blocks before the caster, no harm, nothing holding it after, facing as it faced. Y again at
     * once: refused (20 s from the pull). The cooldowns off: Y on the watcher's guard (blocked, not moved); Y and the
     * caster struck as the "!!!" shows ("HITME": called off, not moved); Y from 10 blocks, from 3 and from 1 (put at
     * 1.5 each time). Both clients log the casts as they hear of them, where the one pulled is and is drawn there, and
     * the two sounds.
     */
    /**
     * X Chara's Z, the teleport (2.138.0, MP_ONLY=xcharaz): the caster takes X Chara, its cooldowns on, the watcher 8
     * blocks ahead. Z with the hack off: 4 ticks in the caster is 5 blocks on (3 from the watcher), 15 s from then. Z
     * again at once: refused. The cooldowns off, Q: Z with the hack on, the same. Z from 3 blocks: through the watcher
     * (2 past it). Z and the caster struck as it flickers ("HITME": it goes all the same). Z walking ("W+": moved
     * from where they walked to). A wall 3 blocks ahead ("WALL+": three wide, three high): Z stops short of it. (2.138.1)
     * A row of glass panes 2 blocks ahead ("PANE+"): stopped before it. A pillar whose corner only the side of their
     * body would cut ("POST+": the middle of their body passes it by 0.1): stopped before it too. (2.139.0) H is the boss's
     * alone: the caster's H with the hack off and on ("H": their client does not take the key) and the press sent
     * all the same ("HRAW": the server drops it) begin nothing (the server notes the knife's skills as they begin: the T after them, the corruption knives, is noted). Both
     * clients log the casts as they hear of them, where the caster is and is drawn, and its sound.
     */
    private static final String[] XCHARAZ_SCRIPT={
        "5 XCHARA","8 NOCDOFF","40 DIST8","45 HEAL",
        "60 Z","80 Z",
        "110 NOCDON","115 Q","130 DIST8","145 Z",
        "180 DIST3","195 Z",
        "230 DIST8","245 Z","246 HITME",
        "280 DIST8","292 W+","295 Z","306 W-",
        "330 DIST8","335 WALL+","350 Z","375 WALL-",
        "400 DIST8","405 PANE+","420 Z","445 PANE-",
        "470 DIST8","475 POST+","490 Z","515 POST-",
        "530 Q","540 NOCDOFF",
        "550 H","560 HRAW","575 Q","590 H","600 HRAW","620 Q","635 T","670 END"};
    private static final String[] XCHARAY_SCRIPT={
        "5 XCHARA","8 NOCDOFF","40 DIST8","45 HEAL",
        "60 Y","80 Q",
        "110 Y","130 Y",
        "200 NOCDON","205 DIST8","210 GUARD+","225 Y","255 GUARD-",
        "270 DIST8","285 Y","286 HITME",
        "320 DIST10","335 Y",
        "370 DIST3","385 Y",
        "420 DIST1","435 Y",
        "470 NOCDOFF","490 END"};
    /**
     * X Chara's G with the hack off, the slam (2.128.0, MP_ONLY=xcharaslam): the caster takes X Chara, its cooldowns
     * on, their camera looking steeply down (so the middle of the screen, from up there, points at the ground a few
     * blocks ahead). Q, and G with the hack on and no one near: no slam. Q again. G with the watcher 6 blocks ahead:
     * the knife lit, the rise (drawn by both clients, the caster really where they stood), where it comes down told by
     * the caster's screen, the landing there (the caster really there from then), the watcher struck for 50 and unable
     * to act 9 ticks. G at once: refused (60 s from its end). The cooldowns off: G on the watcher's guard (struck all
     * the same); G and the caster struck in the crouch ("HITME": stopped short); G and the caster struck in the air
     * (no harm, it goes on); G looking out level (it comes down at the circle's edge). Both clients log the slam as
     * they hear of it, how far from where the caster is they draw them, and its sounds.
     */
    private static final String[] XCHARASLAM_SCRIPT={
        "5 XCHARA","8 NOCDOFF","30 PITCH55","40 DIST30","45 HEAL",
        "60 Q","80 G","100 Q",
        "120 DIST6","130 HEAL","140 G",
        "250 G",
        "280 NOCDON","285 DIST6","290 HEAL","295 GUARD+","310 G","400 GUARD-",
        "420 DIST2","425 HEAL","440 G","450 HITME",
        "500 DIST2","505 HEAL","520 G","550 HITME","565 HITME",
        "640 DIST30","645 PITCH8","660 G",
        "780 NOCDOFF","800 END"};
    /**
     * X Chara's E with the hack off, the three cuts (2.129.0, MP_ONLY=xcharacut): the caster takes X Chara, its
     * cooldowns on. Q, and E with the hack on: the restore, no cuts. Q again. E with the watcher 2 blocks ahead: cut
     * where they stand (the caster not moved), three cuts of 8, the third throwing the watcher. E at once: refused (12 s
     * from its end). The cooldowns off: E with the watcher 5 blocks ahead: a way forward first (drawn by both clients,
     * the caster really there six ticks in), then the three cuts; E on the watcher's guard: taken on it (no harm, not
     * thrown); E with no one near: all the way forward; E and the caster struck before the first cut ("HITME": stopped
     * short). Both clients log the cuts as they hear of them, how far from where the caster is they draw them, and
     * their sound.
     */
    private static final String[] XCHARACUT_SCRIPT={
        "5 XCHARA","8 NOCDOFF","40 DIST30","45 HEAL",
        "60 Q","80 E","110 Q",
        "130 DIST2","135 HEAL","150 E",
        "200 E",
        "220 NOCDON","225 DIST5","230 HEAL","245 E",
        "300 DIST2","305 HEAL","310 GUARD+","325 E","380 GUARD-",
        "400 DIST30","415 E",
        "470 DIST2","475 HEAL","485 E","486 HITME",
        "540 NOCDOFF","560 END"};
    /**
     * X Chara's Y with the hack off, the four knives shot (2.130.0, MP_ONLY=xcharashot): the caster takes X Chara, its
     * cooldowns on. Q, and Y with the hack on and the watcher far off: the pull's (no one to mark), no knives. Q again.
     * Y with the watcher 6 blocks ahead: four knives let go 10, 13, 16 and 19 ticks in, 8 each on the watcher, no
     * knockback. Y at once: refused (15 s from its end). The cooldowns off: Y on the watcher's guard: all four taken
     * on it (no harm); Y with the watcher 30 blocks off: the knives fly out and meet no one; Y and the caster struck
     * before the first knife goes ("HITME": stopped short, no knife flies); Y and the caster struck after two have
     * gone: those two fly on and strike, the others are gone. Both clients log each knife as they hear of it (where
     * from, which way, whom it struck and how far along), and their sounds.
     */
    private static final String[] XCHARASHOT_SCRIPT={
        "5 XCHARA","8 NOCDOFF","40 DIST30","45 HEAL",
        "60 Q","80 Y","130 Q",
        "150 DIST6","155 HEAL","170 Y",
        "215 Y",
        "230 NOCDON","235 DIST6","240 HEAL","250 GUARD+","265 Y","320 GUARD-",
        "340 DIST30","355 Y",
        "410 DIST6","415 HEAL","425 Y","428 HITME",
        "480 DIST6","485 HEAL","495 Y","509 HITME",
        "570 NOCDOFF","590 END"};
    /**
     * X Chara's T with the hack off, the three small knives thrown (2.131.0, MP_ONLY=xcharaknives): the caster takes X
     * Chara, its cooldowns on. Q, and T with the hack on and the watcher far off: the weakening's (no one to mark), no
     * knives. Q again. T with the watcher 6 blocks ahead: three knives leave the hand 6, 8 and 10 ticks in, 4 each on
     * the watcher, no knockback. T at once: refused (5 s from its end). The cooldowns off: T on the watcher's guard:
     * no guard takes them (4 each all the same); T with the watcher 30 blocks off: the knives fly out and meet no one;
     * T and the caster struck before the first knife goes ("HITME": stopped short, no knife flies); T and the caster
     * struck after the first have gone: those fly on and strike, the rest are gone. Both clients log each knife as they
     * hear of it and their sounds.
     */
    private static final String[] XCHARAKNIVES_SCRIPT={
        "5 XCHARA","8 NOCDOFF","40 DIST30","45 HEAL",
        "60 Q","80 T","130 Q",
        "150 DIST6","155 HEAL","170 T",
        "200 T",
        "230 NOCDON","235 DIST6","240 HEAL","250 GUARD+","265 T","300 GUARD-",
        "320 DIST30","335 T",
        "380 DIST6","385 HEAL","395 T","398 HITME",
        "440 DIST6","445 HEAL","455 T","463 HITME",
        "520 NOCDOFF","540 END"};
    /**
     * X Chara's H with the hack on, the terrain delete (2.133.0, MP_ONLY=xcharaerase): the caster takes X Chara, its
     * cooldowns on. H with the hack off: nothing (left empty). Q. A: the watcher 12 blocks ahead, the caster's aim 14
     * blocks to its right ("EAIMS": ErasePress.aimAt), H: the press, its grounds marked two ticks in: where it looks, one
     * under the watcher, two at random (none with the caster on it, none overlapping); a second on they rise as cubes,
     * the watcher's carried up on its own client (no kick for flying); 15 s after they rise they burst: 150 on the
     * watcher (healed all along), which falls from it unharmed. H at once: refused (its cooldown, 60 s from its end). The
     * cooldowns off. B: the same, the watcher walking off its cube as it rises ("WALK+": a fall of some blocks, no harm;
     * nothing at its burst). C: H and Kageno taken at once (before the press: no grounds). X Chara again, Q. D: aimed at
     * the watcher's feet ("EAIMW": the ground where it looks under it, none of its own besides), carried up, and Kageno
     * taken as it rises: the cubes gone at once, the watcher falling unharmed. X Chara again, Q. E: no one near (the
     * watcher 30 blocks off), the middle of the caster's screen ("PITCH29"): where it looks (round the caster, who is
     * carried up on it and falls unharmed at its burst) and three at random. Both clients log the press, the grounds
     * (where each "!!!" shows), the cubes as they have them, the watcher's feet, and the sounds.
     */
    private static final String[] XCHARAERASE_SCRIPT={
        "5 XCHARA","8 NOCDOFF","40 DIST30","45 HEAL",
        "60 H","80 Q",
        "100 DIST12","105 HEAL","110 EAIMS","120 H",
        "170 H",
        "470 NOCDON",
        "490 DIST12","495 HEAL","500 EAIMS","510 H",
        "580 WALK+","620 WALK-",
        "860 DIST12","865 HEAL","870 H","870 STANDK",
        "890 XCHARA","895 NOCDON","905 Q",
        "915 DIST12","920 HEAL","925 EAIMW","935 H","1040 STANDK",
        "1060 XCHARA","1065 NOCDON","1075 Q",
        "1085 EAIM-","1090 DIST30","1095 HEAL","1100 PITCH29","1110 H",
        "1450 PITCH12","1460 NOCDOFF","1480 END"};
    /**
     * X Chara's H with the hack off, the great X slash (2.134.0, MP_ONLY=xcharax): the caster takes X Chara, its cooldowns
     * on (no healing on this check: the watcher's health tells what struck it). A: the watcher 10 blocks ahead, where the X
     * left on the ground crosses, its guard up ("GUARD+"), H: the X goes 10 ticks in and strikes the watcher through its
     * guard (40, no knockback), glitching it for 8 s (its guard down and refused; its HUD's "가드 불가"); a second after the
     * X is gone as far as it goes, the X on the ground bursts under it (15). The watcher brought 2 blocks ahead, its guard
     * key still held: the caster's basic attacks go through. H at once: refused (50 s from its end). Its glitch over (8 s
     * from the strike), its guard comes back up of itself: a basic attack taken on it. The cooldowns off. B: the watcher 5
     * blocks ahead, in the gap of the X on the ground near the caster: struck, nothing at the burst. C: the watcher on one
     * arm of the X on the ground, 14 ahead and 2.5 to the right ("WPOS14/2.5"): struck, and burst on. D: H and the caster
     * struck before the X goes ("HITME": stopped short, no X, no burst). E: the hack on, H: the terrain delete, no X. Both
     * clients log the X they know of and whom they hold glitched, their own player's glitch and guard by the server's
     * word, the sounds, and the cooldown here.
     */
    private static final String[] XCHARAX_SCRIPT={
        "5 XCHARA","8 NOCDOFF","40 DIST30","45 HEAL",
        "60 DIST10","65 HEAL","70 GUARD+","85 H",
        "140 DIST2","150 M1","160 M1",
        "175 H",
        "300 M1",
        "320 GUARD-","330 NOCDON",
        "345 DIST5","350 HEAL","360 H",
        "440 WPOS14/2.5","445 HEAL","455 H",
        "540 DIST10","545 HEAL","555 H","557 HITME",
        "600 DIST30","610 Q","620 H",
        "660 Q","680 NOCDOFF","700 END"};
    /**
     * Gold Experience's muda rush (2.147.0, MP_ONLY=goldrush): the caster takes Gold Experience, its cooldowns on. E
     * with the stand in: nothing. Q, and E held a moment with no one near: the rush starts, strikes no one and stops
     * as E comes up; E again at once: refused (its 10 s from its end). The cooldowns off, the watcher 2.5 blocks in
     * front: E held to the end: thirty blows, one every 2.2 ticks, 1 each on the watcher, which is held where it is;
     * both clients hear it as Gold Experience's (its one sound starting a tick in, its stand in front of its user).
     * Again on the watcher's guard ("GUARD+"): its blows taken on it. Again, the caster struck in it ("HITME"): it
     * stops. Q (the stand back): E: nothing. Then Star Platinum ("STAND"), Q and E held to the end: its own forty.
     */
    /**
     * Gold Experience's basic attack (2.154.0, MP_ONLY=goldm1): the caster takes Gold Experience, its cooldowns on, the
     * watcher 2.5 blocks in front. The attack with the stand in: the bare-handed one (no punch of the stand's). Q, then
     * the attack held: the four punches at full speed (7, 7 and 14 ticks apart): 4, 4, 5 and 8 on the watcher, each
     * staggering it, the fourth through any guard and throwing it. Again into the watcher's guard ("GUARD+"): the first
     * three taken on it, the fourth through it. Held, and the caster struck ("HITME") after the first has begun: stopped
     * short, its rest after. Held, then E (the rush takes over: the punch stopped, the rush on); held, then R (the
     * overdrive takes over). Q (the stand back in): the attack is the bare hand's again. Both clients log every punch of
     * the caster's as they hear it (which, landed, whom it struck, whose guard took it, stopped, its sounds and blows heard).
     */
    /**
     * Stand skins (2.156.0, MP_ONLY=standskin): the caster takes Gold Experience and brings it out (both clients draw it
     * in its own look, the box-built figure). "/botand skin @a" says each one's stand and skin; "/botand skin @a hq" is
     * refused (the watcher has no stand with that skin) and nothing changes; "/botand skin Watcher hq" too; "/botand skin
     * @s hq": both draw it in "고퀄리티". The figure command in each skin, then cleared. The caster leaves and joins again
     * (the server keeps their profile: MpServer): the skin kept, the stand out again in it. Slain and back: kept. Another
     * stand and Gold Experience again: its own look. The watcher given Gold Experience: "/botand skin @a hq" gives both,
     * "/botand skin Watcher original" takes the watcher's back. (2.164.0) Then Star Platinum: the caster takes it (its
     * own look: since 2.166.0 the body built from the skin the user sent) and brings it out; "/botand skin @s classic"
     * (2.166.0; "pixel" until 2.165.0): both draw it in "클래식", the box-built figure; "/botand skin @a hq" is refused
     * (the caster's Star Platinum has no such skin) and nothing changes; the figure in it, then cleared; Gold Experience
     * and Star Platinum again: its own look (the stand out all along, going back and coming out in the skin it had);
     * "classic" once more; slain (its stand going back in "classic") and back. The script ends with the caster's Star
     * Platinum in "classic" (MP_RESTART=1: the server started again finds it saved). Both clients log
     * every player's stand, tracked skin, the skin this client would draw it in and the one it was drawn in (Gold
     * Experience's and Star Platinum's), the figures' skins, and how many bodies were drawn in each skin.
     */
    /**
     * The combat engine (2.157.0, MP_ONLY=engine): both bare-handed, the caster's cooldowns on. The caster turns its
     * debug view on (each blow it throws judged and shown to it, EngineDebug) and puts 300 ms of round trip on its own
     * connection ("LAG": EngineLag, half each way). (1) The lag compensation: the watcher walks from side to side in front
     * of it ("STRAFE+": the file OUT/strafe) while the caster, its camera on the watcher as its own client shows it
     * ("AIM+"), jabs every 30 ticks, eight with the rewind on and eight with it off ("REWINDOFF": /botand engine rewind
     * off); the server logs each blow judged (how far its targets were wound back, whom it met) and both clients what they
     * saw. (2) The perfect guard: the caster jabs, the watcher raising its guard the moment its client sees the strike
     * begin ("PGUARD+": OUT/pguard): taken perfectly and the caster turned back; a guard raised long before is an
     * ordinary one ("GUARD+"); and a perfect one again. (3) The evasive: the caster's combo on the watcher, which presses
     * the dash key the moment its client knows it is held ("EVADE+": OUT/evade): out of it, the rest of the combo meeting
     * nothing; asked again within 15 s: no evasive (its cooldown), held as before. (4) With 300 ms on the watcher's
     * connection too ("WLAG"), its cooldown over: its evasive begun at once on its client, the server's word after.
     * Both log the engine's events they hear (perfect guards, evasives), their own state as it changes and how their
     * prediction went (its presses the server answered, undone, taken up); the server both players' combat states.
     */
    private static final String[] ENGINE_SCRIPT={
        "5 NOSTAND","6 WNOSTAND","8 NOCDOFF","10 DEBUG","12 LAG",
        "30 HOME","35 HEAL","40 STRAFE+","42 AIM+",
        "60 M1","90 M1","120 M1","150 M1","180 M1","210 M1","240 M1","270 M1",
        "290 REWINDOFF",
        "300 M1","330 M1","360 M1","390 M1","420 M1","450 M1","480 M1","510 M1",
        "530 REWINDON","535 STRAFE-","536 AIM-",
        "560 HOME","565 HEAL","570 PGUARD+","580 M1","600 PGUARD-",
        "640 HOME","645 HEAL","650 GUARD+","670 M1","690 GUARD-",
        "720 HOME","725 HEAL","730 PGUARD+","740 M1","760 PGUARD-",
        "800 HOME","805 HEAL","810 EVADE+","815 M1+","860 M1-","870 EVADE-",
        "880 HOME","885 HEAL","890 EVADE+","895 M1+","940 M1-","950 EVADE-",
        "960 WLAG",
        "1150 HOME","1155 HEAL","1160 EVADE+","1165 M1+","1210 M1-","1220 EVADE-",
        // a chain held through with the caster's 300 ms (its prediction: nothing undone or taken up, the server's
        // punches as far behind as the round trip)
        "1225 HOME","1228 HEAL","1232 M1+","1300 M1-",
        "1310 LAGOFF","1330 END"};
    /**
     * The characters' basic attacks on the combat engine (2.158.0, MP_ONLY=swings): Kageno, Star Platinum, Gold
     * Experience, Lee So-sang and X Chara each strike the watcher 2.5 blocks in front of them, the attack key held
     * through a combo and then tapped (Lee So-sang's E and its empowered combo too), first as things are and then with
     * 300 ms on the caster's connection ("LAG"). The caster logs its own swing as its prediction has it as it changes
     * and how the prediction went (its presses the server answered, undone, taken up); the watcher its health as it
     * drops; the server both players' basic attacks as it has them, their health and every blow judged.
     */
    private static final String[] SWINGS_SCRIPT=swings();
    private static String[] swings(){
        String[] block={
            // Kageno: held (a hit every 8 ticks, the fourth's rest), then tapped every 10 ticks
            "10 STANDK","30 HOME","35 HEAL","40 M1+","90 M1-",
            "120 HOME","125 HEAL","130 M1","140 M1","150 M1","160 M1",
            // Star Platinum (out): held, then tapped 7 apart (a press kept for the next)
            "200 STAND","215 Q","240 HOME","245 HEAL","250 M1+","300 M1-",
            "330 HOME","335 HEAL","340 M1","347 M1","354 M1","361 M1",
            "395 Q",
            // Gold Experience (out): held
            "410 GOLD","425 Q","450 HOME","455 HEAL","460 M1+","510 M1-",
            "545 Q",
            // Lee So-sang: held, then E and her empowered combo held
            "560 ISOSANG","590 HOME","595 HEAL","600 M1+","660 M1-",
            "700 HOME","705 HEAL","710 E","720 M1+","790 M1-",
            // X Chara (the hack off): held, then tapped
            "830 XCHARA","850 HOME","855 HEAL","860 M1+","910 M1-",
            "940 HOME","945 HEAL","950 M1","960 M1","970 M1",
        };
        var out=new java.util.ArrayList<String>();
        out.add("5 NOCDOFF");out.add("8 DEBUG");
        for(String b:block)out.add(b);
        out.add("1000 LAG");
        for(String b:block){String[] v=b.split(" ");out.add((Integer.parseInt(v[0])+1000)+" "+v[1]);}
        out.add("2000 LAGOFF");out.add("2020 END");
        return out.toArray(new String[0]);
    }
    /**
     * Star Platinum's skills on the combat engine (2.159.0, MP_ONLY=spskills): the caster takes Star Platinum, awakened,
     * its stand out, the watcher 2.5 blocks in front of it and healed before each: the heavy punch (R), the Star Finger
     * (T), the rush held a second (E), the inhale held three seconds (Y), then the cooldowns off: the beatdown (G, its
     * glow first, the cutscene), the time stop (H) with the caster's punches on the stopped watcher, the heavy punch
     * through a punch in flight, T pressed the tick after the rush is let go (kept for its fists back in the guard),
     * and the rush pressed with the attack key held a tick before the next punch is due here; first as things are and
     * then with 300 ms on the caster's connection ("LAG"). The caster logs its own skills as its predictions have them
     * (the punches' machine, the rush, the inhale and the time stop, and how each prediction went: presses answered,
     * undone, taken up, left); the watcher its health as it drops and the caster's skills
     * as it sees them; the server both players' attacks and skills as it has them, their health and every blow judged.
     */
    private static final String[] SPSKILLS_SCRIPT=spskills();
    private static String[] spskills(){
        String[] block={
            "40 HOME","45 HEAL","50 R",
            "90 HOME","95 HEAL","100 T",
            "175 HOME","180 HEAL","185 E+","205 E-",
            "275 HOME","280 HEAL","285 Y+","345 Y-",
            "365 NOCDON",
            "380 HOME","385 HEAL","390 G",
            "690 HOME","695 HEAL","700 H","760 M1+","800 M1-",
            "860 HOME","865 HEAL","870 M1+","876 R","890 M1-",
            "905 HOME","910 HEAL","915 E+","935 E-","936 T",
            // (the attack key held, the rush pressed a tick before the next punch is due: a punch the server begins on its
            // own turn before the press comes is left, SwingPrediction.LEFT)
            "962 HOME","964 HEAL","966 M1+","971 E+","986 E-","988 M1-",
            "995 NOCDOFF",
        };
        var out=new java.util.ArrayList<String>();
        out.add("5 STAND");out.add("8 NOCDOFF");out.add("10 DEBUG");out.add("12 AWAKEN");out.add("25 QOUT");out.add("32 QOUT");out.add("38 QOUT");
        for(String b:block)out.add(b);
        out.add("1000 LAG");
        for(String b:block){String[] v=b.split(" ");out.add((Integer.parseInt(v[0])+1000)+" "+v[1]);}
        out.add("2000 LAGOFF");out.add("2020 END");
        return out.toArray(new String[0]);
    }
    /**
     * (2.160.0) A block of steps twice: as things are, then with 300 ms on the caster's connection ("LAG"), {@code shift}
     * ticks on; the prefix (the character taken, the cooldowns, the debug view) once before.
     */
    private static String[] twice(String[] prefix,String[] block,int shift){
        var out=new java.util.ArrayList<String>(java.util.List.of(prefix));
        for(String b:block)out.add(b);
        out.add(shift+" LAG");
        for(String b:block){String[] v=b.split(" ");out.add((Integer.parseInt(v[0])+shift)+" "+v[1]);}
        out.add((2*shift)+" LAGOFF");out.add((2*shift+20)+" END");
        return out.toArray(new String[0]);
    }
    /**
     * Gold Experience's skills on the combat engine (2.160.0, MP_ONLY=goskills), as Star Platinum's (MP_ONLY=spskills):
     * the caster takes Gold Experience, its stand out, the watcher 2.5 blocks in front of it and healed before each: the
     * overdrive punch (R) and R again at once (its cooldown: refused there, not drawn here); then the cooldowns off: Y
     * tapped on the watcher hurt, Y held on the caster hurt, T with an empty hand (the fist: a fly) and with a sword (the
     * frog), the rush held 1.5 s (E), R through a punch in flight (the attack held), the beatdown (G: its glow, its
     * opening punch, its cutscene) and the tree (H); first as things are and then with 300 ms on the caster's
     * connection. The caster logs its machine and every skill's prediction (presses answered, undone, taken up, left);
     * the watcher its health; the server both players' attacks, health and every blow judged.
     */
    private static final String[] GOSKILLS_SCRIPT=twice(new String[]{"5 GOLD","8 NOCDOFF","10 DEBUG","25 QOUT","32 QOUT","38 QOUT"},new String[]{
        // (the cooldowns off through each block: this client does not hear of /botand nocooldown, so a skill on its cooldown
        // here when they are turned off would be the server's to begin; turned on again at the end for one refused here)
        "40 NOCDON",
        "45 HOME","50 HEAL","55 R",
        "110 HOME","115 HURT","125 Y",
        "150 CHURT","160 Y+","190 Y-",
        "215 HOME","220 HEAL","225 EMPTY","230 T",
        "300 SWORD","305 T",
        "330 EMPTY","340 HOME","345 HEAL","350 E+","380 E-",
        "410 HOME","415 HEAL","420 M1+","427 R","450 M1-",
        "490 HOME","495 HEAL","500 G",
        "1170 HOME","1175 HEAL","1180 H",
        "1600 NOCDOFF","1605 HOME","1610 E+","1620 E-","1630 E+","1635 E-"},1650);
    /**
     * X Chara's skills on the combat engine (2.160.0, MP_ONLY=xcskills): the caster takes X Chara, the cooldowns off, the
     * hack off: the three cuts on the watcher right ahead (E: no dash), the cuts with the watcher 6 blocks off (the dash
     * first), the jab (R), the knives shot (Y), the small knives (T), the slam (G, looking down at the watcher), R pressed
     * through a hit, the teleport (Z); the hack on (Q): the restore (E, the caster hurt), the double (R), the weakening
     * (T), the pull (Y), the sword dance (G), the teleport; the hack off and on again with E pressed right after it (the
     * restore, the hack on); the cooldowns on, T twice (the second refused); first as things are and then with 300 ms on
     * the caster's connection. Logged as for MP_ONLY=goskills.
     */
    private static final String[] XCSKILLS_SCRIPT=twice(new String[]{"5 XCHARA","8 NOCDOFF","10 DEBUG"},new String[]{
        "30 NOCDON",
        "40 DIST3","45 HEAL","60 E",
        "120 DIST6","125 HEAL","135 E",
        "180 DIST3","185 HEAL","190 R",
        "230 DIST6","235 HEAL","245 Y",
        "290 DIST6","295 HEAL","305 T",
        "330 PITCH55","335 DIST6","340 HEAL","350 G","445 PITCH8",
        "460 DIST3","465 HEAL","470 M1+","478 R","500 M1-",
        "520 DIST8","525 Z",
        "550 Q",
        "580 DIST3","585 CHURT","590 E",
        "620 DIST5","625 HEAL","630 R",
        "720 DIST3","725 HEAL","730 T",
        "760 DIST8","765 HEAL","770 Y",
        "800 DIST5","805 HEAL","810 G",
        "1050 DIST8","1055 Z",
        "1075 Q","1095 Q","1097 E",
        "1130 Q",
        "1140 NOCDOFF","1150 DIST6","1152 HEAL","1155 T","1175 T"},1200);
    /**
     * Lee So-sang's skills on the combat engine (2.160.0, MP_ONLY=isskills): the caster takes Lee So-sang, the cooldowns
     * off, the watcher 2.5 blocks in front: E and the empowered combo pressed right after it (the three swords at once
     * here), R in front, R held at the watcher 25 blocks ahead, R pressed through the hits; the gauge filled and H: on the
     * formation Z onto a sword, the volley, T and Y at the watcher 20 blocks ahead, H again (the finale); G at the watcher
     * 30 blocks off; first as things are and then with 300 ms on the caster's connection. Logged as for MP_ONLY=goskills.
     */
    private static final String[] ISSKILLS_SCRIPT=twice(new String[]{"5 ISOSANG","8 NOCDOFF","10 DEBUG"},new String[]{
        "30 NOCDON",
        "40 HOME","45 HEAL","60 E","63 M1+","131 M1-",
        "150 HOME","155 HEAL","165 R",
        "205 PITCH2","210 DIST25","215 HEAL","220 R+","232 R-",
        "280 HOME","285 HEAL","290 M1+","300 R","312 M1-",
        "360 DIST20","365 HEAL","370 GAUGE","380 H",
        "430 ZAIM30","434 Z",
        "470 VAIM","474 VM1",
        "540 VAIM","544 VT",
        "600 VAIM","604 VY",
        "660 H",
        "800 DIST30","805 HEAL","815 G",
        "1060 PITCH8"},1100);
    /**
     * Kageno's and the samurai's skills on the combat engine (2.160.0, MP_ONLY=kgskills): the caster is Kageno, the
     * cooldowns off, the watcher 2.5 blocks in front and healed before each: E, R, T tapped, T held (its rush), Y, Q (the
     * overdrive), H (its glow first), E pressed through a hit (the attack held), P twice (the pose, on and off); then
     * the samurai: G at the watcher 5 blocks off; first as things are and then with 300 ms on the caster's connection.
     * (Not the Atomic: its ten minutes begin as the caster joins, which this client knows and the server's
     * /botand nocooldown does not tell it.) Logged as for MP_ONLY=goskills.
     */
    private static final String[] KGSKILLS_SCRIPT=twice(new String[]{"8 NOCDOFF","10 DEBUG"},new String[]{
        "20 NOCDON",
        "30 HOME","35 HEAL","40 E",
        "130 HOME","135 HEAL","140 R",
        "235 HOME","240 HEAL","245 T",
        "355 HOME","360 HEAL","365 T+","380 T-",
        "445 HOME","450 HEAL","455 Y",
        "560 Q",
        "600 HOME","605 HEAL","610 H",
        "770 HOME","775 HEAL","780 M1+","786 E","810 M1-",
        "900 P","950 P",
        "990 SAMURAI","1010 DIST5","1015 HEAL","1020 G",
        "1200 KAGENOME","1230 HEAL"},1260);
    // (2.162.0) the third skin, "classic" (the box-built figure, its own look until 2.161.3), set, shown on the figure
    // and seen by the watcher too, before the run goes on as it did
    private static final String[] STANDSKIN_SCRIPT={
        "5 GOLD","25 HOME","35 Q",
        "80 SKINALL","95 SKINALLHQ","115 SKINWATCHER",
        "140 SKINHQ","175 SKINALL",
        "200 FIGHQ","225 FIGIDLE","250 FIGCLEAR",
        "262 SKINCLASSIC","270 SKINALL","278 FIGCLASSIC","286 FIGCLEAR",
        "295 LEAVE","310 Q",
        "350 KILL","480 Q",
        "520 STAND","540 GOLD","555 Q",
        "595 WGOLD","615 SKINALLHQ","635 SKINALL","655 WORIG","670 SKINALL",
        // (2.164.0) Star Platinum's skin, "classic" since 2.166.0 (its stand stays out as the stand is given again)
        "700 STAND","715 Q","740 SKINCLASSIC","760 SKINALL","780 SKINALLHQ","800 SKINALL",
        "820 FIGSPCLASSIC","845 FIGPCLEAR",
        "860 GOLD","880 STAND","895 SKINALL","930 SKINCLASSIC","950 SKINALL",
        "970 KILL","1100 Q","1120 SKINALL",
        "1150 END"};
    private static final String[] GOLDM1_SCRIPT={
        "5 GOLD","8 NOCDOFF","30 HOME","35 HEAL",
        "45 M1",
        "60 Q","75 HOME","80 HEAL","90 M1+","135 M1-",
        "175 HOME","180 HEAL","185 GUARD+","200 M1+","245 M1-","255 GUARD-",
        "280 HOME","285 HEAL","300 M1+","306 HITME","330 M1-",
        "370 HOME","375 HEAL","385 M1+","394 E+","420 E-","425 M1-",
        "470 HOME","475 HEAL","485 M1+","494 R","520 M1-",
        "580 Q","600 HOME","605 HEAL","615 M1",
        "640 NOCDOFF","650 END"};
    /**
     * Crazy Diamond's basic attack (2.184.0, MP_ONLY=diamondm1): the caster takes Crazy Diamond, its cooldowns on, the
     * watcher 2.5 blocks in front. The attack with the stand in: the bare-handed one. Q, then the attack held: the four
     * punches at full speed (7, 7 and 13 ticks apart): 4.5, 4.5, 5.5 and 9 on the watcher, each staggering it, the fourth
     * through any guard and throwing it. Again into the watcher's guard ("GUARD+"). Held, and the caster struck ("HITME"):
     * stopped short. Held, then E (the rush takes over); held, then R (the returning punch takes over). Y (the restoration
     * mode) and held: the same punches, no healing. Q (the stand back in): the bare hand's again. Both clients log every
     * punch of the caster's as they hear it.
     */
    private static final String[] DIAMONDM1_SCRIPT={
        "5 DIAMOND","8 NOCDOFF","30 HOME","35 HEAL",
        "45 M1",
        "60 Q","75 HOME","80 HEAL","90 M1+","135 M1-",
        "175 HOME","180 HEAL","185 GUARD+","200 M1+","245 M1-","255 GUARD-",
        "280 HOME","285 HEAL","300 M1+","306 HITME","330 M1-",
        "370 HOME","375 HEAL","385 M1+","394 E+","420 E-","425 M1-",
        "470 HOME","475 HEAL","485 M1+","494 R","520 M1-",
        "580 HOME","585 HEAL","590 Y","600 M1+","645 M1-","655 Y",
        "690 Q","710 HOME","715 HEAL","725 M1",
        "750 NOCDOFF","760 END"};
    /**
     * Stone Free's basic attack (2.222.0, MP_ONLY=stonem1), as Crazy Diamond's (diamondm1): the caster takes Stone Free,
     * the watcher no stand, its cooldowns on, the watcher 2.5 blocks in front. The attack with the stand in: the
     * bare-handed one. Q, then the attack held: the four punches at full speed (7, 7 and 13 ticks apart): 4.5, 4.5, 5.5
     * and 9 on the watcher, each staggering it, the fourth through any guard and throwing it. Again into the watcher's
     * guard ("GUARD+"). Held, and the caster struck ("HITME"): stopped short. Held, then E (the rush takes over); held,
     * then R (the strong punch takes over); held, then T (the thread takes over). The caster hurt ("CHEAL", "CHURT") and
     * Y held while its punches fly: no sewing (it waits for the punches). Held, then G (the beatdown takes over: its
     * glow, its opening punch, its cutscene). Q (the stand back in): the bare hand's again. Both clients log every punch
     * of the caster's as they hear it.
     */
    private static final String[] STONEM1_SCRIPT={
        "5 STONE","6 WNOSTAND","8 NOCDOFF","30 HOME","35 HEAL",
        "45 M1",
        "60 Q","75 HOME","80 HEAL","90 M1+","135 M1-",
        "175 HOME","180 HEAL","185 GUARD+","200 M1+","245 M1-","255 GUARD-",
        "280 HOME","285 HEAL","300 M1+","306 HITME","330 M1-",
        "370 HOME","375 HEAL","385 M1+","394 E+","420 E-","425 M1-",
        "470 HOME","475 HEAL","485 M1+","494 R","520 M1-",
        "580 HOME","585 HEAL","595 M1+","604 T","630 M1-",
        "680 HOME","685 HEAL","690 CHEAL","695 CHURT","700 M1+","703 Y+","725 Y-","730 M1-",
        "780 HOME","785 HEAL","795 M1+","804 G","815 M1-",
        "1060 Q","1080 HOME","1085 HEAL","1095 M1",
        "1120 NOCDOFF","1130 END"};
    private static final String[] GOLDRUSH_SCRIPT={
        "5 GOLD","8 NOCDOFF","40 DIST25","45 HEAL",
        "55 E+","62 E-",
        "70 Q","95 E+","110 E-","118 E+","124 E-",
        "135 NOCDON","140 HOME","145 HEAL",
        "160 E+","250 E-",
        "265 HEAL","270 GUARD+","290 E+","330 E-","335 GUARD-",
        "350 HEAL","365 E+","385 HITME","400 E-",
        "415 Q","430 E+","436 E-",
        "450 STAND","470 Q","480 HOME","485 HEAL","500 E+","600 E-",
        "620 NOCDOFF","630 END"};
    /**
     * Crazy Diamond's dora rush (2.170.0, MP_ONLY=diamondrush): the caster takes Crazy Diamond, its cooldowns on. E with
     * the stand in: nothing. Q (the stand out: a player stand now), and E held a moment: the rush starts and stops as E
     * comes up (the tool puts the watcher back in front, so it is struck: a rush with no one near is filmed in single
     * player); E again at once: refused (its 10 s from its end). The cooldowns off, the
     * watcher 2.5 blocks in front: E held to the end: thirty-eight blows, 2.1 ticks apart on the whole, 1 each on the
     * watcher, which is held where it is; both clients hear it as Crazy Diamond's (its one sound, the user's recording,
     * starting a tick in, its stand in front of its user). Again on the watcher's guard ("GUARD+"): its blows taken on it.
     * Again, the caster struck in it ("HITME"): it stops. Q (the stand back): E: nothing. Then Gold Experience ("GOLD", Q
     * to have it out) and Star Platinum ("STAND": an admin's change from one stand that may be out to another leaves it
     * out, as it has since 2.146.0, so no Q), E held to the end: their own thirty and forty, as before.
     */
    private static final String[] DIAMONDRUSH_SCRIPT={
        "5 DIAMOND","8 NOCDOFF","40 DIST25","45 HEAL",
        "55 E+","62 E-",
        "70 Q","95 E+","110 E-","118 E+","124 E-",
        "135 NOCDON","140 HOME","145 HEAL",
        "160 E+","260 E-",
        "275 HEAL","280 GUARD+","300 E+","340 E-","345 GUARD-",
        "360 HEAL","375 E+","395 HITME","410 E-",
        "425 Q","440 E+","446 E-",
        "460 GOLD","480 Q","490 HOME","495 HEAL","510 E+","590 E-",
        "605 STAND","635 HOME","640 HEAL","655 E+","750 E-",
        "770 NOCDOFF","780 END"};
    /**
     * Stone Free's rush (2.199.0, MP_ONLY=stonerush): the caster takes Stone Free, its cooldowns on. E with the stand in:
     * nothing. Q (the stand out), and E held a moment: the rush starts and stops as E comes up (the tool puts the watcher
     * back in front, so it is struck); E again at once: refused (its 10 s from its end). The cooldowns off, the watcher
     * 2.5 blocks in front: E held to the end: thirty-seven blows, 2.5 ticks apart on the whole, 1 each on the watcher,
     * which is held where it is; both clients hear it as Stone Free's (its one sound, the user's recording, starting a
     * tick in, its stand in front of its user). Again on the watcher's guard ("GUARD+"): its blows taken on it. Again, the
     * caster struck in it ("HITME"): it stops. Q (the stand back): E: nothing. Then Crazy Diamond ("DIAMOND", Q to have
     * it out), Gold Experience ("GOLD") and Star Platinum ("STAND": an admin's change from one stand that may be out to
     * another leaves it out, so no Q), E held to the end: their own thirty-eight, thirty and forty, as before.
     */
    private static final String[] STONERUSH_SCRIPT={
        "5 STONE","8 NOCDOFF","40 DIST25","45 HEAL",
        "55 E+","62 E-",
        "70 Q","95 E+","110 E-","118 E+","124 E-",
        "135 NOCDON","140 HOME","145 HEAL",
        "160 E+","272 E-",
        "285 HEAL","290 GUARD+","310 E+","350 E-","355 GUARD-",
        "370 HEAL","385 E+","405 HITME","420 E-",
        "435 Q","450 E+","456 E-",
        "470 DIAMOND","490 Q","500 HOME","505 HEAL","520 E+","615 E-",
        "630 GOLD","660 HOME","665 HEAL","680 E+","765 E-",
        "780 STAND","810 HOME","815 HEAL","830 E+","925 E-",
        "945 NOCDOFF","955 END"};
    /**
     * Stone Free's R, the punch on a string (2.200.0, MP_ONLY=stonepunch): the caster takes Stone Free, its cooldowns
     * on, the watcher 8 blocks in front ("DIST8"). R with the stand in: nothing. Q, then R: the punch lands 12 ticks on:
     * 12 on the watcher eight blocks off, thrown the way it was punched; both clients hear the caster's recording once,
     * from the press, and draw the arm run out to it on its string. R again: refused (its 20 s from its end). The
     * cooldowns off: R on the watcher's guard ("GUARD+"): 8 through it, thrown. R and a guard raised just before it
     * lands ("PGUARD+": the watcher's F as the punch drawn there is 0.45 s in): taken perfectly, nothing through, no
     * throw. R, the caster struck as it winds up ("HITME"): stopped short. R with the watcher 9.5 blocks off: struck;
     * 12 blocks off ("DIST12"): on no one, the arm run out its ten blocks. R with the watcher 2.5 blocks in front
     * ("HOME"): struck as near. Then with 300 ms more on each ("LAG", "WLAG"): R struck again at eight blocks, and on the
     * guard. Q (the stand back): R: nothing.
     */
    private static final String[] STONEPUNCH_SCRIPT={
        "5 STONE","8 NOCDOFF","30 DIST8","35 HEAL",
        "45 R",
        "60 Q","72 DIST8","76 HEAL","85 R","140 R",
        "155 NOCDON","160 DIST8","165 HEAL",
        "175 GUARD+","190 R","230 GUARD-",
        "245 DIST8","250 HEAL","255 PGUARD+","265 R","300 PGUARD-",
        "315 DIST8","320 HEAL","330 R","334 HITME",
        "370 DIST9.5","375 HEAL","385 R",
        "425 DIST12","430 HEAL","440 R",
        "480 HOME","485 HEAL","495 R",
        "535 DIST8","540 HEAL","545 LAG","546 WLAG","560 R",
        "620 DIST8","625 HEAL","635 GUARD+","650 R","690 GUARD-",
        "705 LAGOFF","710 DIST8","715 Q","730 R",
        "750 NOCDOFF","760 END"};
    /**
     * Stone Free's Y, the thread body and the sewing (2.202.0, MP_ONLY=stoney): the caster takes Stone Free, the watcher
     * no stand ("WNOSTAND": its basic attack is the unarmed one), the cooldowns on, the watcher 2.5 blocks in front. Y
     * with the stand in: nothing. Q, then Y tapped: the thread body, drawn on both clients. The watcher strikes at the
     * caster every 12 ticks ("STRIKE+"): its first four basic attacks go through (no harm, no stagger; a hole on both
     * clients for each), the body winds back as the fourth does, and the ones after land. Y again: refused (its 30 s
     * from there). The caster hurt ("CHEAL", "CHURT"), Y held ("Y+", "Y-"): the sewing from 8 ticks held, 30 healed 20
     * ticks on. Held again: refused (its 45 s). The cooldowns off: Y, a blow that is no basic attack ("HITME"): it
     * lands and takes none of the four. Q: the body winds back with the stand in. Q, Y, the caster's guard up ("F+")
     * against three of the watcher's basic attacks: the guard takes them, none of the four taken. The guard down, two
     * more: through. The sewing with the thread body on: healed. The sewing, the caster struck 12 ticks in ("HITME"):
     * cut short, unhealed. The watcher takes Star Platinum and brings it out ("WSTAR", "WQ"): two of its basic attacks
     * go through, the last of the four. Then with 300 ms more on each ("LAG", "WLAG"): Y, two basic attacks through,
     * and the sewing healed. Then the cooldowns on: Y, and nothing for 20 s: it winds back by itself 400 ticks on; Y
     * 10 ticks later: refused; Y 605 ticks later: taken (its 30 s ran from its end). Q: over with the stand in; Q, Y:
     * refused (its 30 s from there).
     */
    private static final String[] STONEY_SCRIPT={
        "5 STONE","6 WNOSTAND","8 NOCDOFF","30 HOME","35 HEAL",
        "45 Y",
        "60 Q","80 Y",
        "100 STRIKE+","190 STRIKE-",
        "215 HOME","220 Y",
        "235 CHEAL","240 CHURT","260 Y+","275 Y-",
        "310 Y+","325 Y-",
        "340 NOCDON","345 HOME","350 HEAL",
        "360 Y","380 HITME",
        "400 Q","420 Q",
        "440 Y","455 F+","462 STRIKE+","492 STRIKE-","505 F-",
        "520 STRIKE+","538 STRIKE-",
        "555 CHEAL","560 CHURT","570 Y+","585 Y-",
        "615 CHEAL","620 CHURT","630 Y+","645 Y-","650 HITME",
        "680 WSTAR","700 WQ",
        "720 HOME","730 STRIKE+","748 STRIKE-",
        "770 HOME","780 LAG","781 WLAG",
        "800 Y","820 STRIKE+","838 STRIKE-",
        "845 CHEAL","850 CHURT","860 Y+","875 Y-",
        "900 LAGOFF","905 WNOSTAND","910 Q","925 Q",
        "935 NOCDOFF","940 HOME","945 Y",
        "1355 Y",
        "1950 Y",
        "1960 Q",
        "1975 Q","1985 Y",
        "1995 END"};
    /**
     * Stone Free's T, the thread that binds and severs (2.205.0, MP_ONLY=stonesever): the caster takes Stone Free, the
     * watcher no stand, the cooldowns on, the watcher 8 blocks in front ("DIST8"). T with the stand in: nothing. Q, then
     * T tapped: the thread reaches the watcher 8 ticks on and binds it, 20 ticks later its arm is off: 8 on it, then 2
     * a second five times; its basic attacks on the caster ("HOME", "STRIKE+") land seven tenths while the arm is off
     * and whole once it is back 200 ticks after the cut. T again: refused (its 30 s from its end). The cooldowns off: T
     * held ("T+", "T-"): the leg, the watcher's walk ("WALK+") three tenths slower until it is back. T held against the
     * watcher's guard ("GUARD+"): the arm all the same, 8 through the guard. T, the caster struck while it binds
     * ("HITME"): the thread snaps, nothing off. T, the stand put away while it binds ("Q"): snapped. T, the watcher's
     * evasive while bound ("WC": the file OUT/wc, its own C once): snapped if it gets out. T at 11.5 blocks: caught; at
     * 14 ("DIST14"): on no one. T at 2.5 blocks ("HOME"): caught as near. The watcher takes Stone Free, brings it out
     * ("WSTONE", "WQ") and taps its own T at the caster ("WT": the file OUT/wt): the caster's arm off and bleeding, and
     * the caster's Y held ("Y+", "Y-") sews: 30 healed and the bleeding stopped at once (a second of bleeding within
     * the sewing does not cut it short). Then with 300 ms more on each ("LAG", "WLAG"): T tapped and T held, caught
     * and cut. Then the cooldowns on: T, T 12 ticks after its end: refused; T 592 ticks after its end: refused; T 612
     * after: taken. Q (the stand back): T: nothing.
     */
    private static final String[] STONESEVER_SCRIPT={
        "5 STONE","6 WNOSTAND","8 NOCDOFF","30 DIST8","35 HEAL",
        "45 T",
        "60 Q","72 DIST8","76 HEAL","85 T",
        "130 HOME","136 STRIKE+","172 STRIKE-",
        "180 T",
        "330 HOME","336 STRIKE+","360 STRIKE-",
        "370 NOCDON","375 DIST8","380 HEAL","382 CHEAL",
        "390 T+","404 T-",
        "440 WALK+","470 WALK-",
        "640 DIST8","645 WALK+","675 WALK-",
        "700 DIST8","705 HEAL","710 GUARD+","722 T+","736 T-","775 GUARD-",
        "800 DIST8","805 HEAL","815 T","829 HITME",
        "860 DIST8","865 HEAL","867 CHEAL","875 T","889 Q",
        "905 Q",
        "920 DIST8","925 HEAL","935 T","949 WC",
        "975 DIST11.5","980 HEAL","990 T",
        "1040 DIST14","1045 HEAL","1055 T",
        "1090 HOME","1095 HEAL","1105 T",
        "1160 WSTONE","1175 WQ","1190 HOME","1192 CHEAL",
        "1200 WT",
        "1235 Y+","1270 Y-",
        "1330 WNOSTAND",
        "1340 DIST8","1345 HEAL","1347 CHEAL","1350 LAG","1351 WLAG","1365 T",
        "1430 DIST8","1435 HEAL","1445 T+","1460 T-",
        "1520 LAGOFF",
        "1530 NOCDOFF","1535 DIST8","1540 HEAL","1550 T",
        "1600 T",
        "2180 T",
        "2200 T",
        "2260 Q","2275 T",
        "2300 END"};
    /**
     * King Crimson's basic attack (2.244.0, MP_ONLY=crimsonm1): the caster takes King Crimson, the watcher no stand, 2.5 blocks
     * in front, the cooldowns on. The attack with the stand in: the bare hand's. Q, then held: the four at full speed (6, 6 and
     * 13 ticks apart): 5, 5, 6 and 10 on the watcher, each staggering it, the fourth throwing it. Again into the watcher's guard:
     * the first three taken on it, the fourth through it. Held, and the caster struck ("HITME"): stopped short. Held, then E; then
     * R tapped; (the cooldowns off) then R held; then T with no blow to meet (its failing: nothing for a second, the key held all the
     * while): each breaks the blow off and goes out at once. Y, and the attack held in the time erased: the four on the caster's
     * own screen alone, nothing on the watcher nor on its screen; once back an ordinary one. H, the attack held at the watcher's
     * front: ordinary blows; into its back: the back strike. Q (the stand in): the bare hand's. With 300 ms on each ("LAG",
     * "WLAG"): held whole; tapped three times; E in it; struck in it. Then the watcher with King Crimson: its blows into the
     * caster's clone (its blow goes on from its last fifth) and into the caster's T (caught). Both clients log every blow of
     * either's as they have it, the caster what its prediction had wrong.
     */
    private static final String[] CRIMSONM1_SCRIPT={
        "5 CRIMSON","6 WNOSTAND","8 NOCDOFF","28 SOUTH","30 DIST2.5","35 HEAL","36 CHEAL",
        "45 M1",
        "60 Q","85 SOUTH","87 DIST2.5","91 HEAL","100 M1+","145 M1-",
        "175 SOUTH","177 DIST2.5","181 HEAL","185 GUARD+","200 M1+","245 M1-","255 GUARD-",
        "285 SOUTH","287 DIST2.5","291 HEAL","300 M1+","309 HITME","330 M1-",
        "360 SOUTH","362 DIST2.5","366 HEAL","368 CHEAL","376 M1+","385 E+","410 E-","455 M1-",
        "490 SOUTH","492 DIST2.5","496 HEAL","504 M1+","513 R","560 M1-",
        "600 NOCDON","606 SOUTH","608 DIST2.5","612 HEAL","620 M1+","629 R+","643 R-","648 M1-",
        "760 SOUTH","762 DIST2.5","766 HEAL","768 CHEAL","776 M1+","785 T","840 M1-",
        "880 SOUTH","882 DIST2.5","886 HEAL","888 CHEAL","896 Y","910 M1+","955 M1-","1010 SOUTH","1012 DIST2.5","1016 M1",
        "1050 SOUTH","1052 DIST5","1056 HEAL","1058 CHEAL","1066 H","1080 SOUTH","1082 DIST2.5","1090 M1+","1130 M1-","1160 SOUTH","1162 BACK2.4","1166 HEAL","1174 M1",
        "1290 Q","1310 SOUTH","1312 DIST2.5","1316 HEAL","1322 M1",
        "1340 Q","1342 NOCDOFF","1350 LAG","1351 WLAG","1375 SOUTH","1379 DIST2.5","1385 HEAL","1400 M1+","1445 M1-",
        "1500 SOUTH","1504 DIST2.5","1510 HEAL","1525 M1","1532 M1","1539 M1",
        "1600 NOCDON","1604 SOUTH","1608 DIST2.5","1614 HEAL","1625 M1+","1636 E+","1662 E-","1668 M1-",
        "1730 SOUTH","1734 DIST2.5","1740 HEAL","1742 CHEAL","1755 M1+","1766 HITME","1790 M1-",
        "1830 LAGOFF","1850 WSTAND:king_crimson","1856 WK:OUT","1885 SOUTH","1887 DIST2.5","1891 HEAL","1893 CHEAL","1900 Y","1910 WK:M1+","1950 WK:M1-",
        "2030 SOUTH","2032 DIST2.5","2036 HEAL","2038 CHEAL","2050 T","2053 WK:M1",
        "2130 END"};
    /**
     * King Crimson's R, tapped and held (2.235.0, MP_ONLY=crimsonr): the caster takes King Crimson, the watcher no stand,
     * the cooldowns on, the watcher 3 blocks in front ("DIST3", after "SOUTH": the caster turned south again, where its
     * camera looks). R with the stand in: nothing. Q, R: 12 on the watcher 12 ticks on, thrown 3 later, the hole through
     * its belly on both clients, 2 a second five times; R again, and R held: both refused (one cooldown for the two, 25 s
     * from its end). The cooldowns off: R on the watcher's guard: 8, no hole, no bleeding. R and the caster struck as it winds up ("HITME"): stopped short. R held at
     * the watcher 8 blocks off: the time erased (the picture on the caster's screen alone), the caster behind the watcher
     * as it jumps, the watcher gone some way or its guard up, 6 ticks on the arm through it: 10, held up 60 ticks (its W
     * and its evasive do nothing, on its own screen neither), torn out: 10, 3 a second five times. Then four times with the
     * watcher's own Stone Free out ("WSTONE", "WQ"): one of its skills used, a way gone, or its guard. In the last the caster is struck as it holds
     * it ("HITME"): the arm slips out, no last harm, the bleeding all the same. R held with the watcher 14 blocks off: nothing
     * begins. With 300 ms on each ("LAG", "WLAG"): R tapped, and held. R held and Q as it holds it: nothing
     * (its stand stays out until its arm is out of them). R held at the watcher with 15 health left ("WLOW"), bleeding
     * still from the one before: it dies on the arm or as it is torn out, its user free at once, and comes back whole.
     */
    private static final String[] CRIMSONR_SCRIPT={
        "5 CRIMSON","6 WNOSTAND","8 NOCDOFF","28 SOUTH","30 DIST3","35 HEAL",
        "45 R",
        "60 Q","80 DIST3","84 HEAL","90 R",
        "130 R","150 R+","164 R-",
        "228 NOCDON","234 SOUTH","236 DIST3","240 HEAL","244 GUARD+","255 R","285 GUARD-",
        "298 SOUTH","300 DIST3","304 HEAL","312 R","318 HITME",
        "343 SOUTH","345 DIST8","350 HEAL","360 R+","374 R-","395 WALK+","410 WALK-","415 WC",
        "540 WSTONE","552 WQ",
        "562 SOUTH","564 DIST8","570 HEAL","580 R+","594 R-",
        "680 SOUTH","682 DIST8","686 HEAL","695 R+","709 R-",
        "795 SOUTH","797 DIST8","801 HEAL","810 R+","824 R-",
        "912 SOUTH","914 DIST8","918 HEAL","920 CHEAL","930 R+","944 R-","965 HITME",
        "1030 SOUTH","1032 DIST14","1045 R+","1059 R-",
        "1080 LAG","1081 WLAG","1084 WNOSTAND","1090 SOUTH","1094 DIST3","1098 HEAL","1112 R",
        "1230 SOUTH","1234 DIST8","1240 HEAL","1255 R+","1270 R-",
        "1370 LAGOFF",
        "1385 SOUTH","1387 DIST8","1391 HEAL","1400 R+","1414 R-","1440 Q",
        "1460 Q","1480 SOUTH","1482 DIST8","1486 HEAL","1492 WLOW","1500 R+","1514 R-",
        "1660 END"};
    /**
     * King Crimson's E, the heavy blows (2.241.0, MP_ONLY=crimsonheavy): the caster takes King Crimson, the watcher no
     * stand, 2.6 blocks in front ("DIST2.6"), the cooldowns on. E held with the stand in: nothing. Q, E held: 8, 8, 8, 8 and
     * 13 on the watcher at 8, 19, 30, 41 and 56 ticks, the last taking it 2.2 blocks off and up at once and throwing it some
     * twelve in all; E again: refused (12 s from its end). The cooldowns off: E tapped, one blow; let go of 26 ticks in, two;
     * against a guard ("WK:F+"), nothing until the third breaks it; the watcher's evasive after the first ("WK:C"): out of
     * the rest. The caster struck by the watcher from there ("HITME"): cut short; from 8 blocks off in front: knocked away,
     * the blows go on. The watcher with Stone Free 8 blocks off: its R and its T knocked away while E is held, and an R with
     * no E on: struck. With X Chara: its Y's blades knocked away. An arrow from in front ("ARROW") knocked away, the
     * caster's from then on; one with no E on: struck. The caster in the time it erased (Y), E held there: nothing on the
     * watcher, no cooldown. The watcher with King Crimson, striking the caster's clone with its own E: it goes on from its
     * last fifth. With 300 ms on each ("LAG", "WLAG"): held whole, let go of 26 ticks in, and Stone Free's R once more.
     */
    private static final String[] CRIMSONHEAVY_SCRIPT={
        "5 CRIMSON","6 WNOSTAND","8 NOCDOFF","28 SOUTH","30 DIST2.6","35 HEAL","36 CHEAL",
        "45 E+","62 E-",
        "70 Q","95 SOUTH","97 DIST2.6","101 HEAL","110 E+","190 E-","205 E+","215 E-",
        "230 NOCDON","236 SOUTH","238 DIST2.6","242 HEAL","250 E+","251 E-",
        "290 SOUTH","292 DIST2.6","296 HEAL","304 E+","330 E-",
        "365 SOUTH","367 DIST2.6","371 HEAL","376 WK:F+","390 E+","468 E-","472 WK:F-",
        "500 SOUTH","502 DIST2.6","506 HEAL","514 E+","526 WK:C","592 E-",
        "620 SOUTH","622 DIST2.6","626 HEAL","628 CHEAL","634 E+","650 HITME","706 E-",
        "726 SOUTH","728 DIST8","732 HEAL","734 CHEAL","740 E+","752 HITME","768 HITME","812 E-",
        "820 WSTAND:stone_free","826 WK:OUT","850 SOUTH","852 DIST8","856 HEAL","858 CHEAL","866 E+","870 WK:R","892 WK:T","940 E-",
        "965 SOUTH","967 DIST8","971 CHEAL","978 WK:R",
        "1020 WSTAND:x_chara","1040 SOUTH","1042 DIST8","1046 CHEAL","1054 E+","1060 WK:Y","1126 E-",
        "1145 WNOSTAND","1150 SOUTH","1152 DIST12","1156 CHEAL","1162 ARROW","1185 E+","1192 ARROW","1206 ARROW","1222 ARROW","1258 E-",
        "1280 SOUTH","1282 DIST2.6","1286 HEAL","1288 CHEAL","1296 Y","1304 E+","1375 E-",
        "1420 WSTAND:king_crimson","1426 WK:OUT","1450 SOUTH","1452 DIST2.6","1456 HEAL","1458 CHEAL","1466 Y","1476 WK:E+","1530 WK:E-",
        "1570 LAG","1571 WLAG","1574 WNOSTAND","1580 SOUTH","1584 DIST2.6","1590 HEAL","1592 CHEAL","1606 E+","1688 E-",
        "1730 SOUTH","1734 DIST2.6","1740 HEAL","1754 E+","1780 E-",
        "1830 WSTAND:stone_free","1838 WK:OUT","1864 SOUTH","1868 DIST8","1874 HEAL","1876 CHEAL","1890 E+","1896 WK:R","1964 E-",
        "2000 LAGOFF",
        "2040 END"};
    /**
     * King Crimson's T, the counter foreseen (2.242.0, MP_ONLY=crimsoncounter): the caster takes King Crimson, the watcher no
     * stand, 2.6 blocks in front, the cooldowns on. T with the stand in: nothing. Q, T and no blow: failed 12 ticks in, and for
     * twenty its guard, basic attack, E, R, dash and T are refused, walking ("W+") a fifth as fast; T again: refused (40 s
     * from its failing). The cooldowns off: T, and the watcher's bare fist 4 ticks on: no harm, the caster behind it 4 ticks
     * after it would have landed, 20 on the watcher 16 later (6 until 2.243.0), able to do nothing for 20 ("WK:E" and "WK:M1" there); once more
     * and its evasive ("WK:C") gets it out. The watcher with Star Platinum: into its rush, held ("WK:E+"), and its strong punch;
     * 6 ticks before Star Platinum's own cutscene punch lands (G): caught, no cutscene. With Stone Free 8 blocks off: its R and
     * its T. With Crazy Diamond: its R from in front. With Kageno: its R from 4 blocks; its H, T pressed as it is about to
     * strike: not caught, failed. With Lee So-sang: her R; her G, T as it is about to strike: not caught, failed. An arrow no one
     * shot ("ARROW"): it harms, nothing is caught and nothing fails for it. The caster struck by "/damage ... by Watcher"
     * ("HITME"): caught. With 300 ms on each: into the bare fist, and no blow.
     */
    private static final String[] CRIMSONCOUNTER_SCRIPT={
        "5 CRIMSON","6 WNOSTAND","8 NOCDOFF","28 SOUTH","30 DIST2.6","35 HEAL","36 CHEAL",
        "45 T",
        "60 Q","85 SOUTH","87 DIST2.6","91 HEAL",
        "100 T","114 F+","117 F-","118 M1","120 E","122 R","124 C","126 T","127 W+","150 W-",
        "170 T",
        "185 NOCDON","190 SOUTH","192 DIST2.6","196 HEAL","198 CHEAL","206 T","210 WK:M1","242 WK:E","247 WK:M1",
        "270 SOUTH","272 DIST2.6","276 HEAL","278 CHEAL","286 T","290 WK:M1","320 WK:C",
        "340 WSTAND:star_platinum","346 WK:OUT","370 SOUTH","372 DIST2.6","376 HEAL","378 CHEAL","386 T","388 WK:E+","430 WK:E-",
        "460 SOUTH","462 DIST2.6","466 HEAL","468 CHEAL","476 WK:R","479 T",
        "530 SOUTH","532 DIST2.6","536 HEAL","538 CHEAL","546 WK:G","562 T",
        "630 WSTAND:stone_free","636 WK:OUT","660 SOUTH","662 DIST8","666 HEAL","668 CHEAL","676 WK:R","680 T",
        "730 SOUTH","732 DIST8","736 HEAL","738 CHEAL","746 WK:T","748 T",
        "800 WSTAND:crazy_diamond","806 WK:OUT","830 SOUTH","832 DIST2.6","836 HEAL","838 CHEAL","846 WK:R","850 T",
        "900 WSTAND:kageno","906 SOUTH","908 DIST4","912 HEAL","914 CHEAL","922 WK:R","924 T",
        "980 SOUTH","982 DIST4","986 HEAL","988 CHEAL","996 WK:H","1002 T",
        "1140 WSTAND:isosang","1146 SOUTH","1148 DIST4","1152 HEAL","1154 CHEAL","1162 WK:R","1168 T",
        "1240 SOUTH","1242 DIST8","1246 HEAL","1248 CHEAL","1256 WK:G","1323 T",
        "1440 WNOSTAND","1446 SOUTH","1448 DIST12","1452 CHEAL","1460 T","1463 ARROW",
        "1510 SOUTH","1512 DIST6","1516 HEAL","1518 CHEAL","1526 T","1530 HITME",
        "1580 LAG","1581 WLAG","1590 SOUTH","1594 DIST2.6","1600 HEAL","1602 CHEAL","1616 T","1618 WK:M1","1660 T",
        "1720 LAGOFF",
        "1750 END"};
    /**
     * Every attack of every character met by King Crimson's T (2.242.0, MP_ONLY=crimsoncounters; "전부, 궁극기까지"): the caster
     * takes King Crimson, no cooldowns on either; the watcher takes each character in turn and uses each of its attacks twice:
     * once with no T ("TRY:"), which tells how many ticks after it was asked for it does the caster anything (harm, a stagger,
     * a hold), and once more ("MEET:") with T pressed 8 ticks before that; then what came of it in one line ("CASE", {@link
     * #met}): caught when, its hand down when, whether T failed, and what each lost. A case: the character ("=": as before),
     * how far off ("^": the user put that far before them where they stand, on a formation), the key ("+n": held for n ticks), then "@n": it is known to take n ticks (a cutscene begins, or nothing is
     * seen here as it lands), so it is used once; "#n": how long the first use is given; "set": it only prepares the next;
     * "!": one of the ultimates that go through (T must fail, or have no chance to begin); "vn": the watcher looks n degrees
     * down. Some characters alone, or one attack of theirs: MP_FAR=isosang,stone_free/T+14. Others than these: MP_CASES (2.243.0).
     */
    private static final String[] CRIMSONCOUNTERS_SCRIPT=crimsonCounters();
    private static String[] crimsonCounters(){
        var s=new ArrayList<>(List.of("5 CRIMSON","8 NOCOOL","9 WNOCOOL","24 Q"));int t=50;
        // (a stand's chain of punches rests over two seconds after one alone; what Gold Experience's R leaves lasts five, and what T
        // is to meet of Stone Free's is its thread, not the cut a second later)
        String[] cases={"none 2.6 M1 #90",
            "star_platinum 2.6 M1 #90","= 2.6 E+24","= 2.6 R","= 4.9 T","= 2.9 Y+24 @8","= 2.6 G @26",
            "gold_experience 2.6 M1 #90","= 2.6 E+24","= 2.6 R #150","= 2.6 G @26","= 2.6 T @8","= 4 H @10",
            "crazy_diamond 2.6 M1 #90","= 2.6 E+24","= 2.6 R","= 4.9 T #90","= 2.6 G @26","= 3.5 H #130",
            "stone_free 2.6 M1 #90","= 2.6 E+24","= 8 R","= 8 T @8","= 8 T+14 @10","= 2.6 G @26",
            "kageno 2.6 M1 #90","= 3 E #96","= 5 R #96","= 4 T #90","= 6 T+12 #90","= 3 Y #90","= 4 H @11 !","= 6 G @149 !",
            // (his Atomic opens from its middle: 6 blocks off its third beat, 152 ticks in, is the first to land)
            // (T, Y and the volley only on her formation, whose first blow at her she is moved out of; G holds whom it is for from its glow on)
            "isosang 2.6 M1 #90","= 4 R","= 8 H @16","= 8^ M1 @22","= 8^ T @5","= 8^ Y @12","= 8^ H @60 !","isosang 8 G @13 !",
            "x_chara 2.6 M1 #90","= 3 E","= 3 R #230","= 8 T #90","= 8 Y","= 6 G @68 v55","x_chara 8 Q set","= 8 T @15","= 8 Y @7","= 8 R","= 4 G @18",
            "samurai 5 G @20",
            "king_crimson 2.6 M1 #90","= 2.6 E+40","= 2.6 R #130","= 6 R+14 #200","= 5 H @2"};
        // (cases of one's own, one after another between semicolons: MP_CASES="kageno 5 R @15;= 5 R @16")
        String own=System.getProperty("botand.mp.cases","");if(!own.isBlank())cases=own.trim().split("\\s*;\\s*");
        boolean anew=false;String some=System.getProperty("botand.mp.far",""),who="";
        for(String c:cases){
            String[] a=c.split(" ");boolean same=a[0].equals("="),set=c.endsWith(" set"),through=c.endsWith(" !");int known=0,given=60;String view="";
            for(String x:a){if(x.matches("v\\d+"))view=x.substring(1);if(x.startsWith("@"))known=Integer.parseInt(x.substring(1));if(x.startsWith("#"))given=Integer.parseInt(x.substring(1));}
            if(!same){who=a[0];anew=true;}
            if(!some.isEmpty()&&!List.of(some.split(",")).contains(who)&&!List.of(some.split(",")).contains(who+"/"+a[2]))continue;
            if(anew){
                anew=false;
                // (taken anew each time it is named: a formation, a hack of before is gone)
                s.add(t+" WNOSTAND");t+=4;if(!who.equals("none"))s.add(t+" WSTAND:"+who);t+=14;
                if(List.of("star_platinum","gold_experience","crazy_diamond","stone_free","king_crimson").contains(who)){s.add(t+" WK:OUT");t+=26;}
            }
            int held=a[2].contains("+")?Integer.parseInt(a[2].split("\\+")[1]):0;String k=a[2].split("\\+")[0];
            for(int use=set||known>0||through?1:0;use<2;use++){
                if(a[1].endsWith("^"))s.add((t+2)+" BEFORE"+a[1].substring(0,a[1].length()-1));else{s.add(t+" SOUTH");s.add((t+2)+" DIST"+a[1]);}
                s.add((t+5)+" HEAL");s.add((t+7)+" CHEAL");if(!view.isEmpty())s.add((t+8)+" WK:VIEW"+view);if(k.equals("H")&&a.length>3)s.add((t+9)+" WGAUGE");t+=12;
                s.add(t+" "+(set?"WK:":use==0?"TRY:":"MEET:"+(known>0?known:"")+":")+k+(held>0?"+":""));if(held>0)s.add((t+held)+" WK:"+k+"-");
                if(set){t+=56;break;}
                int told=through?Math.max(130,known+50):Math.max(72,known+50);
                if(use==1)s.add((t+told)+" CASE:"+c.replace(' ','_'));
                t+=use==0?given:told+6;if(!view.isEmpty())s.add((t-2)+" WK:VIEW12");
            }
        }
        s.add(t+" END");return s.toArray(String[]::new);
    }
    /** Ticks T is pressed before what it is to meet lands: half its window, so that a few ticks either way (the two clients' clocks) do not matter. */
    private static final int CT_LEAD=6;
    private String ctKey;private int ctAskAt=-1;
    private int ctAsked=-1,ctLanded=-1,ctPress=-1;private float ctMine,ctTheirs;private String ctCourse="none";
    /** The one other player there, as this client has them. */
    private net.minecraft.entity.player.PlayerEntity other(){for(var p:mc.world.getPlayers())if(p!=mc.player)return p;return null;}
    /** An attack asked of the watcher ({@link #CRIMSONCOUNTERS_SCRIPT}): once to see when it lands, or to be met by T as it lands. */
    private void meet(String step,boolean first){
        String[] v=step.split(":");ctKey=v[v.length-1];ctAskAt=-1;
        ctMine=mc.player.getHealth();ctTheirs=other()==null?0:other().getHealth();ctCourse="none";ctAsked=age;
        if(first){ctLanded=-1;act("WK:"+ctKey,true);return;}
        int lands=v.length>2&&!v[1].isEmpty()?Integer.parseInt(v[1])+3:ctLanded;if(v.length>2&&!v[1].isEmpty())ctLanded=-1;
        ctAskAt=age+(lands<0?0:Math.max(0,CT_LEAD-lands));ctPress=age+Math.max(0,lands-CT_LEAD);
        if(ctAskAt==age)act("WK:"+ctKey,true);
        note("T is to meet it: "+(lands<0?"it did nothing before, pressed at once":"it does something "+lands+" ticks after it was asked for, T pressed "+(ctPress-ctAskAt)+" after"));
    }
    /** Every tick of the same: what lands on the caster is timed, and T pressed when it is to be. */
    private void met(){
        var p=mc.player;
        if(ctAsked>=0&&ctPress<0&&ctLanded<0&&age>ctAsked&&age<ctAsked+90&&(p.getHealth()<ctMine-.01f||p.hurtTime>0||StandClient.frozen(p)||dev.sangwoo.celestialfall.client.HitStunClient.localStunned())){
            ctLanded=age-ctAsked;note(String.format(Locale.ROOT,"it does something %d ticks after it was asked for (health %.1f to %.1f, held %s)",ctLanded,ctMine,p.getHealth(),StandClient.frozen(p)));
        }
        if(ctPress>=0){
            if(age==ctAskAt&&ctAskAt>ctAsked)act("WK:"+ctKey,true);
            if(age==ctPress)act("T",true);else if(age==ctPress+1)act("T",false);
            String d=dev.sangwoo.celestialfall.client.stand.CrimsonCounter.describe(p.getUuid(),0);if(d!=null&&age>ctPress&&Double.parseDouble(d.split(",")[0])*20<=age-ctPress+3)ctCourse=d;
        }
    }
    /** What came of it, in a line. */
    private void told(String name){
        String[] v=ctCourse.split(",");var w=other();
        note("CASE "+name.replace('_',' ')+": "+(v.length<8?"T never began":(v[1].equals("NaN")||v[1].startsWith("-")?"not caught":"caught "+v[1]+" ticks in")+(v[3].equals("NaN")||v[3].startsWith("-")?", no hand came down":", its hand down at "+v[3])+(v[5].equals("true")?", FAILED":""))
            +String.format(Locale.ROOT,"; the caster lost %.1f, the watcher %.1f",ctMine-mc.player.getHealth(),ctTheirs-(w==null?0:w.getHealth())));
        if(ctPress>=0&&age<=ctPress+1)act("T",false);
        ctAsked=ctPress=ctLanded=-1;
    }
    /**
     * What King Crimson's heavy blows knock away (2.241.0, MP_ONLY=crimsonfar): the caster takes King Crimson, no cooldowns
     * on either; the watcher takes each character in turn and uses what of theirs reaches out from beyond a stand's fists,
     * once 8 ticks into the caster's E (nothing may come of it: no harm, no hold, the count of what was knocked away up by
     * one or more) and, all of them over, once more with no E (each does what it does). In between, Kageno's H in the
     * caster's E (4.9 blocks off: within its reach): that one is not knocked away. A case: the character ("=": as before, and where they stand), how far off,
     * the key ("+n": held for n ticks), and "set" for one that only prepares the next (no E of the caster's). A character
     * with "!": taken anew (Lee So-sang's formation before is gone: H on it would be its finale). Some of the
     * characters alone: -Dbotand.mp.far=isosang,kageno (run_mp.py: MP_FAR).
     */
    private static final String FAR=System.getProperty("botand.mp.far","");
    private static final String[] CRIMSONFAR_SCRIPT=crimsonFars();
    private static String[] crimsonFars(){
        var s=new ArrayList<>(List.of("5 CRIMSON","8 NOCOOL","9 WNOCOOL","24 Q"));int t=50;
        String[] cases={"star_platinum 4.9 T","crazy_diamond 4.9 T","= 0 T set","= 0 Y set","crazy_diamond 8 T","stone_free 8 R","stone_free 8 T","stone_free 8 T+12","kageno 6 R","kageno 6 T","kageno 8 T+12","isosang 8 H set","= 0 Y",
            "x_chara 8 T","x_chara 8 Y","x_chara 8 Q set","x_chara 8 T","x_chara 8 Y","x_chara 8 R","isosang! 7.5 R","isosang 8 H set","= 0 M1","= 0 T"};
        for(boolean on:new boolean[]{true,false}){
            String last="";
            boolean in=true;
            for(String c:cases){
                String[] a=c.split(" ");boolean same=a[0].equals("="),set=a.length>3,anew=a[0].endsWith("!");String k=a[2];
                if(anew)a[0]=a[0].substring(0,a[0].length()-1);
                if(!same)in=FAR.isEmpty()||List.of(FAR.split(",")).contains(a[0]);
                if(!in)continue;
                if(!same){
                    boolean other=!a[0].equals(last)||anew;last=a[0];
                    if(anew){s.add(t+" WNOSTAND");t+=6;}
                    if(other)s.add(t+" WSTAND:"+a[0]);
                    s.add((t+3)+" SOUTH");s.add((t+6)+" DIST"+a[1]);
                    if(other&&List.of("star_platinum","gold_experience","crazy_diamond","stone_free").contains(a[0])){s.add((t+14)+" WK:OUT");t+=26;}
                    t+=10;
                }
                s.add((t+1)+" CHEAL");t+=6;
                if(k.equals("H"))s.add((t-3)+" WGAUGE");
                if(on&&!set){s.add(t+" E+");t+=8;}
                int held=k.contains("+")?Integer.parseInt(k.split("\\+")[1]):0;k=k.split("\\+")[0];
                if(held>0){s.add(t+" WK:"+k+"+");s.add((t+held)+" WK:"+k+"-");}else s.add(t+" WK:"+k);
                if(on&&!set){s.add((t+64)+" E-");t+=76;}else t+=set?66:58;
            }
            if(on){
                // an area attack is not knocked away (over before what follows)
                s.add(t+" WSTAND:kageno");s.add((t+3)+" SOUTH");s.add((t+6)+" DIST4.9");s.add((t+14)+" CHEAL");
                s.add((t+20)+" E+");s.add((t+28)+" WK:H");s.add((t+92)+" E-");t+=170;
            }
        }
        s.add(t+" END");return s.toArray(String[]::new);
    }
    /**
     * King Crimson's Y, the clone and the time erased (2.236.0, MP_ONLY=crimsony): the caster takes King Crimson, the
     * watcher no stand, the cooldowns on, the watcher 3 blocks in front ("DIST3" after "SOUTH"). Y with the stand in:
     * nothing. Q, Y: the time erased on the caster's screen at once, its body left standing for the watcher; W up to the
     * watcher, two punches and R tapped at it, then on through it: nothing on the watcher, nothing told of where the caster is; over
     * 100 ticks after the press, the caster seen where it walked to. Y again: refused (45 s from its end). The cooldowns
     * off: Y, W through the watcher, which then strikes the body ("STRIKE+"): no harm, over at once, the picture of time
     * going on the watcher's screen alone, the caster where it walked to. A punch, Y two ticks on (the punch broken off: it
     * lands on no one) and Y again ten ticks on: over where it is. Y,
     * W, Q (nothing: the stand stays out), and a blow by command ("HITME"): over too, no harm. With 300 ms on each ("LAG",
     * "WLAG"): Y, W, the watcher strikes; Y left to run its length, W through the watcher; the watcher striking the caster
     * as it presses Y (staggered on the server by then or not: whichever, both agree in the end); a punch, and
     * R two ticks on (the punch broken off, R thrown at once and never taken back); Y and Y again seven ticks on (over on
     * both); the punch and R once more with the lag gone.
     */
    private static final String[] CRIMSONY_SCRIPT={
        "5 CRIMSON","6 WNOSTAND","8 NOCDOFF","28 SOUTH","30 DIST3","35 HEAL",
        "45 Y",
        "60 Q","80 SOUTH","82 DIST3","86 HEAL","95 Y","102 W+","109 W-","114 M1","126 M1","136 R","158 W+","180 W-",
        "215 SOUTH","217 DIST3","225 Y",
        "240 NOCDON","246 SOUTH","248 DIST3","252 HEAL","254 CHEAL","262 Y","270 W+","292 W-","300 STRIKE+","308 STRIKE-",
        "345 SOUTH","347 DIST3","358 M1","360 Y","370 Y",
        "395 SOUTH","397 DIST3","401 HEAL","403 CHEAL","410 Y","416 W+","428 W-","434 Q","446 HITME",
        "480 LAG","481 WLAG","500 SOUTH","504 DIST3","508 HEAL","510 CHEAL","525 Y","533 W+","555 W-","565 STRIKE+","573 STRIKE-",
        "640 SOUTH","644 DIST3","660 Y","668 W+","690 W-",
        "800 SOUTH","804 DIST3","808 HEAL","810 CHEAL","820 STRIKE+","824 Y","840 STRIKE-",
        "920 SOUTH","924 DIST3","928 HEAL","930 CHEAL","940 M1","942 R",
        "1000 SOUTH","1004 DIST3","1010 Y","1017 Y",
        "1040 LAGOFF",
        "1060 SOUTH","1062 DIST3","1066 HEAL","1068 CHEAL","1080 M1","1082 R",
        "1200 END"};
    /**
     * Time erased of whoever strikes King Crimson's clone (2.238.0, MP_ONLY=crimsonskip): the caster takes King Crimson,
     * its own cooldowns off, and presses Y again and again; the watcher, 3 blocks in front, takes each stand in turn
     * ("WSTAND:name") and strikes the body the caster leaves with one attack of it ("WK:key", "WK:key+" and "WK:key-" to
     * hold it: pressed on the watcher's own client), the bare fists first. Both clients log every motion of the
     * watcher's they draw by the tick it began on (TimeSkips.describe): as the clone is struck each must go on from its
     * last fifth, by the same number of ticks on both, and the watcher's cooldown must begin as that end is over. Then
     * some of them with 300 ms on each ("LAG", "WLAG"): the word comes after the watcher's own client has drawn on for
     * so long, and the rest of what was predicted must not be taken back.
     */
    private static final String[] CRIMSONSKIP_SCRIPT=crimsonSkips();
    /**
     * King Crimson's H, the Epitaph (2.239.0; made anew in 2.240.0, MP_ONLY=crimsonepitaph): the caster takes King Crimson,
     * the watcher Star Platinum. H with the stand in: nothing. Q, H with the watcher 6 blocks in front, the cooldowns on:
     * branded on both clients at once, its own W, basic attacks, E held, guard, dash and jump ("WK:") each reach its body 30
     * ticks after its hands did them, and the caster is told where it will be and what it will do before that; the caster
     * walks half as fast again. Its S is down as the ten seconds are over: its body has it at once. H again: refused (2
     * minutes). The cooldowns off: the watcher 12 blocks off, no one is taken; Q: over at once with the stand.
     * The watcher 2.4 blocks off with its back to the caster ("BACKn"), H, a basic attack: King Crimson's arm goes through
     * it, H is over that very tick, its keys do nothing for three seconds, and are its own at once after that. Facing the
     * caster: an ordinary blow; its back to it with no H on: an ordinary blow. With 300 ms on each ("LAG", "WLAG"): H on
     * the watcher with Kageno, then the blow into its back. Last with Lee So-sang, the caster slain ("KILL"): over at once,
     * the watcher's keys its own; and with X Chara the watcher thrown out of the game ("WKICK"): nothing is left of it.
     */
    private static final String[] CRIMSONEPITAPH_SCRIPT={
        "5 CRIMSON","6 WSTAND:star_platinum","8 NOCDOFF","28 SOUTH","30 DIST6","35 HEAL","36 CHEAL",
        "45 H",
        "60 Q","62 WK:OUT","84 SOUTH","86 DIST6","90 HEAL","91 CHEAL",
        "100 H","110 WK:W+","128 WK:W-","132 WK:M1","142 WK:M1","154 WK:E+","170 WK:E-","184 WK:F+","196 WK:F-","200 S+","204 WK:C","214 WK:JUMP+","217 WK:JUMP-","222 WK:A+","225 S-","240 WK:A-",
        "290 WK:S+","315 WK:S-","322 WK:M1","345 H",
        "365 NOCDON","370 SOUTH","372 DIST12","376 HEAL","378 CHEAL","386 H","396 WK:A+","406 WK:A-","420 Q",
        "440 Q","460 SOUTH","462 BACK2.4","466 HEAL","468 CHEAL","476 H","492 M1","500 WK:W+","512 WK:W-","572 WK:S+","586 WK:S-",
        "610 SOUTH","612 DIST2.4","616 HEAL","618 CHEAL","626 H","640 M1","655 Q",
        "668 Q","675 SOUTH","677 BACK2.4","681 HEAL","692 M1",
        "720 LAG","721 WLAG","730 WSTAND:kageno","734 SOUTH","738 DIST6","744 HEAL","746 CHEAL","760 H","775 WK:W+","793 WK:W-","800 WK:M1","812 WK:M1","835 WK:R","860 S+","885 S-",
        "985 SOUTH","988 BACK2.4","994 HEAL","996 CHEAL","1010 H","1032 M1",
        "1120 LAGOFF","1125 WSTAND:isosang","1129 SOUTH","1133 DIST6","1137 HEAL","1139 CHEAL","1150 H","1160 WK:M1","1172 WK:M1","1190 WK:T","1235 KILL","1238 WK:S+","1250 WK:S-",
        "1365 Q","1385 WSTAND:x_chara","1389 SOUTH","1393 DIST6","1397 HEAL","1399 CHEAL","1410 H","1420 WK:M1","1475 WKICK",
        "1530 END"};
    private static String[] crimsonSkips(){
        var s=new ArrayList<>(List.of("5 CRIMSON","8 NOCOOL","24 Q"));int t=50;
        String[] cases={"none M1","star_platinum M1","star_platinum E+70","star_platinum R","gold_experience E+60","crazy_diamond E+60","crazy_diamond H",
            "stone_free E+60","stone_free R","kageno E","kageno R","kageno H","isosang R","isosang M1","x_chara E","x_chara Y",
            "LAG","star_platinum E+70","crazy_diamond R","kageno R","none M1","LAGOFF"};
        for(String c:cases){
            if(c.equals("LAG")){s.add(t+" LAG");s.add((t+1)+" WLAG");t+=12;continue;}
            if(c.equals("LAGOFF")){s.add(t+" LAGOFF");t+=10;continue;}
            String stand=c.split(" ")[0],k=c.split(" ")[1];
            boolean out=List.of("star_platinum","gold_experience","crazy_diamond","stone_free").contains(stand);
            s.add(t+" WSTAND:"+stand);s.add((t+3)+" SOUTH");s.add((t+6)+" DIST3");s.add((t+8)+" HEAL");s.add((t+9)+" CHEAL");
            if(out)s.add((t+14)+" WK:OUT");
            s.add((t+36)+" Y");
            if(k.contains("+")){int held=Integer.parseInt(k.split("\\+")[1]);k=k.split("\\+")[0];s.add((t+46)+" WK:"+k+"+");s.add((t+46+held)+" WK:"+k+"-");}
            else s.add((t+46)+" WK:"+k);
            t+=170;
        }
        s.add(t+" END");return s.toArray(String[]::new);
    }
    /**
     * Stone Free's H, the lasso (2.209.0, MP_ONLY=stonelasso): the caster takes Stone Free, the watcher no stand, the
     * cooldowns on, the watcher 4 blocks in front ("DIST4"). H with the stand in: nothing. Q, then H 6 blocks off: the
     * loop gets there 8 ticks on and catches the watcher, whose own client swings it up and round the swing's middle at
     * the caster's right twice, faster and faster, over and down onto the ground some 3.9 blocks before the caster 36
     * ticks after the catch: 30, the fall spared; the caster is held where it stands until then. H again: refused (its
     * 45 s from its end). The cooldowns off: H on the watcher's guard ("GUARD+"): bounced off, no one caught, nothing
     * through, the caster let go of as it gets there. H, the caster struck as it flies ("HITME"): stopped short, no one
     * caught. H, the caster struck in the swing: stopped, the watcher let go of at once, its fall spared. H, the watcher's
     * evasive in the swing ("WC": the file OUT/wc, its own C once): let go of. H with the watcher 12 blocks off: no one
     * caught; 9.5 blocks off: caught. Then with 300 ms more on each ("LAG", "WLAG"): caught and swung, and on the guard.
     * Then the cooldowns on, the watcher 12 blocks off: H (no one: its short 10 s from its end); 15 ticks before its
     * ready: refused; 10 after: taken (no one again). The watcher 5 blocks off, 10 ticks after that one is ready: H
     * (caught); 16 ticks after its end refused, 885 after refused, 910 after taken. Q (the stand back): H: nothing.
     * (2.210.0) H is the Möbius strip (MP_ONLY=stonemobius): the lasso is thrown by the OP command "/botand lasso"
     * ("LASSO") with no rest, so where it was refused on its rest it is thrown again; with the stand in the command says
     * so and nothing is thrown.
     */
    private static final String[] STONELASSO_SCRIPT={
        "5 STONE","6 WNOSTAND","8 NOCDOFF","30 DIST4","35 HEAL",
        "45 LASSO",
        "60 Q","72 DIST6","76 HEAL","85 LASSO",
        "175 LASSO",
        "190 NOCDON","195 DIST5","200 HEAL","205 GUARD+","215 LASSO","245 GUARD-",
        "260 DIST5","265 HEAL","267 CHEAL","275 LASSO","279 HITME",
        "310 DIST5","315 HEAL","317 CHEAL","325 LASSO","345 HITME",
        "390 DIST5","395 HEAL","397 CHEAL","405 LASSO","425 WC",
        "470 DIST12","475 HEAL","485 LASSO",
        "520 DIST9.5","525 HEAL","535 LASSO",
        "620 LAG","621 WLAG","625 DIST5","630 HEAL","640 LASSO",
        "730 GUARD+","735 DIST5","740 HEAL","750 LASSO","790 GUARD-",
        "800 LAGOFF",
        "810 NOCDOFF","815 DIST12","820 HEAL","830 LASSO",
        "1035 LASSO",
        "1060 LASSO",
        "1270 DIST5","1275 HEAL","1290 LASSO",
        "1360 LASSO",
        "2229 LASSO",
        "2254 LASSO",
        "2340 Q","2350 LASSO",
        "2365 END"};
    /**
     * Stone Free's H, the Möbius strip (2.211.0, MP_ONLY=stonemobius): the caster takes Stone Free, the watcher no stand,
     * the cooldowns on, the watcher 2.5 blocks in front ("HOME"). H with the stand in: nothing. The caster's bare-hand
     * jab at the watcher ("M1"): what it does as ever. Q, the caster hurt by no one ("CHURT", 120), then H: the strip on
     * both clients; the caster healed 2 a second (a tenth a tick) while it holds; its jab again (as the first was, the
     * combo come apart): half as much again, on the server and in the caster's own damage number. Struck by the watcher
     * ("HITME", 4): it slides (the caster loses nothing), and the strip is let go at once: 30 and the 4 that slid, 34,
     * on the watcher 2.5 blocks off, thrown out; its healing over, its rest 90 s from then. H again: refused. The
     * cooldowns off: H and nothing struck: its 10 s run out, it winds back, nothing given back. H, the watcher's guard up
     * ("GUARD+"), struck: let go at once, its guard takes it. H, the watcher 6 blocks off ("DIST6"), struck: let go,
     * out of its reach, nothing on anyone. H, then Q (the stand in): over, nothing given back. H and harm from no one
     * ("CPAIN", 2): it lands, the strip holds (and heals it back); struck: let go. With 300 ms more on each ("LAG",
     * "WLAG"): H and the watcher's blows ("STRIKE+", every 12 ticks): the first slides and lets it go; the watcher home
     * again, the blows after it land on the caster as ever. The lasso by the OP command ("LASSO") at the watcher 6
     * blocks off: caught and slammed for 30; at once again: thrown (no rest). Q (the stand in): H nothing, the lasso
     * refused with its word. (2.210.0's took in every blow for 3 s and gave it back as its time ran out.)
     */
    private static final String[] STONEMOBIUS_SCRIPT={
        "5 STONE","6 WNOSTAND","8 NOCDOFF","30 HOME","35 HEAL","36 CHEAL",
        "45 H",
        "52 M1",
        "60 Q","70 HOME","72 HEAL","75 CHURT","80 H",
        "100 HOME","105 HEAL","110 M1",
        "140 HOME","145 HEAL","150 HITME",
        "170 H",
        "180 NOCDON","185 HOME","190 HEAL","195 H",
        "400 HOME","405 HEAL","410 H","415 GUARD+","435 HITME","455 GUARD-",
        "470 HOME","475 HEAL","480 H","485 DIST6","495 HITME",
        "510 HOME","515 HEAL","520 H","530 Q","540 Q",
        "555 HOME","560 HEAL","561 CHEAL","565 H","575 CPAIN","585 HITME",
        "600 LAG","601 WLAG","605 HOME","610 HEAL","611 CHEAL","620 H","628 STRIKE+","645 HOME","675 STRIKE-",
        "700 LAGOFF",
        "710 DIST6","715 HEAL","720 LASSO",
        "790 DIST6","795 HEAL","800 LASSO",
        "870 Q","880 H","885 LASSO",
        "895 NOCDOFF","905 END"};
    /**
     * Crazy Diamond's R, the blow that comes back (2.171.0, MP_ONLY=diamondpunch): the caster takes Crazy Diamond, its
     * cooldowns on, the watcher 2.5 blocks in front. R with the stand in: nothing. Q, then R: the punch lands 12 ticks
     * on: 12 on the watcher, thrown some 8 blocks the way it was punched, a piece of the floor in it; 16 ticks after the
     * blow the floor is mended and the piece drags it back to where it was struck over 8 ticks (its own client drives
     * it there, the caster's draws it so). R again: refused (its 20 s from the watcher home). The cooldowns off: R on
     * the watcher's guard ("GUARD+"): 8 through it, thrown, not dragged back. R and a guard raised just before it lands
     * ("PGUARD+": the watcher's F as the punch drawn there is 0.35 s in): taken perfectly, nothing through, no throw.
     * R, the caster struck as it winds up ("HITME"): stopped short. R with the watcher out of reach ("AWAY"): on no
     * one. R, and the watcher taken 30 blocks off before the floor is mended ("DIST30"): the piece falls out, nothing
     * drags it back. Then with 300 ms more on each ("LAG", "WLAG"): R struck again (dragged home by its own client),
     * and on the guard. Q (the stand back): R: nothing.
     */
    private static final String[] DIAMONDPUNCH_SCRIPT={
        "5 DIAMOND","8 NOCDOFF","30 HOME","35 HEAL",
        "45 R",
        "60 Q","85 R","140 R",
        "155 NOCDON","160 HOME","165 HEAL",
        "175 GUARD+","190 R","230 GUARD-",
        "245 HOME","250 HEAL","255 PGUARD+","265 R","300 PGUARD-",
        "315 HOME","320 HEAL","330 R","334 HITME",
        "360 AWAY","365 HEAL","375 R",
        "405 HOME","410 HEAL","420 R","438 DIST30",
        "475 HOME","480 HEAL","485 LAG","486 WLAG","500 R",
        "560 HOME","565 HEAL","575 GUARD+","590 R","630 GUARD-",
        "645 LAGOFF","650 HOME","655 Q","670 R",
        "690 NOCDOFF","700 END"};
    /**
     * Crazy Diamond's Y, the restoration mode (2.172.0, MP_ONLY=diamondmode): the caster takes Crazy Diamond, its
     * cooldowns on, the watcher 2.5 blocks in front and hurt. Y with the stand in: nothing. Q, Y: on (the bit on both
     * clients, their auras yellow, the switch heard on both). Y and Y again 4 ticks on: off and on (no cooldown). E held
     * on the hurt watcher: the rush heals it 2 a blow and harms it not. The watcher hurt, R: the heal punch, 24. R again:
     * refused (its 20 s, the strong punch's). The cooldowns off, Y (off), R: the strong punch, 12, thrown, the piece in
     * the watcher and nothing pulling it back. Y (on), R some 43 ticks after the blow: called, the watcher dragged home
     * by its own client from 6 ticks on. Y (off), R, and the 5 s let run out: the piece falls out; the watcher brought back in
     * front, Y (on), R: the heal punch (12 healed, the watcher at its most again). (The server tops no one's health up in
     * this check: what heals shows.) Y (off), R, Y and R 3 ticks after the blow: the light at the
     * soonest, 10 ticks after the blow. With 300 ms more each way ("LAG", "WLAG"): Y twice (turned at once on the
     * caster's client), R, Y and R (called). Q (the stand in): the mode stays; Y: nothing; Q (out): on still. Killed:
     * off, and off as it comes back.
     */
    private static final String[] DIAMONDMODE_SCRIPT={
        "5 DIAMOND","8 NOCDOFF","30 HOME","35 HURT",
        "45 Y",
        "60 Q","80 Y",
        "100 Y","104 Y",
        "120 E+","168 E-",
        "185 HURT","195 R",
        "235 R",
        "250 NOCDON","255 Y",
        "270 HOME","275 HEAL","285 R",
        "335 Y","340 R",
        "390 Y",
        "400 HOME","405 HEAL","415 R",
        "531 HOME","535 Y","540 R",
        "580 Y",
        "590 HOME","595 HEAL","605 R",
        "619 Y","620 R",
        "665 Y",
        "675 LAG","676 WLAG",
        "690 HOME","695 HEAL","705 Y","712 Y",
        "725 R",
        "770 Y","775 R",
        "830 LAGOFF",
        "840 Q","855 Y","870 Q",
        "890 KILL",
        "1000 NOCDOFF","1010 END"};
    /**
     * Crazy Diamond's T, the blood and the glass (2.173.0; 2.174.0, MP_ONLY=diamondt): the caster takes Crazy Diamond, its
     * cooldowns on, the watcher 1.4 blocks in front (in the splash's reach: five blocks from its body's front). T with the
     * stand in: nothing. Q, Y (the restoration mode, no blood on anyone: T is still the splash), T: the splash lands 5
     * ticks on: 5 on the watcher, slowed 80% for 20 ticks, its screen covered with the blood a second, the blood on it for
     * 20 s (both clients draw it on the same side). Y (the mode off: with the blood on the watcher, T in the mode is the
     * bottle), T: refused (its 15 s); Y (on again). The watcher 6 blocks off ("DIST6"), T: the
     * bottle, bound to it (its blood is on it): smashed 9 ticks on, its shards caught, wetted and tucked into the coat,
     * the first drawn out and thrown 27 ticks on (each next one 7 ticks after its press), homing in for 6. T at once: refused (3 s from the last). T 3 s on: the second. On the watcher's guard ("GUARD+"): the third
     * blocked. With 300 ms more each way ("LAG", "WLAG"): the fourth, fifth and sixth, 3 s apart; the bottle over once
     * the sixth lands. T: a splash (the bottle on its 30 s), on no one. The cooldowns off, the mode off, the watcher back in
     * front: T on its guard: taken whole (nothing on it, no slow, no blood). The watcher 4.6 blocks off: T lands 7 ticks
     * on (the blood flies three ticks to it: 2.174.0). The watcher back in front: T, the caster struck as it winds ("HITME"):
     * stopped short. The watcher back in front (the blow knocked the caster back), T: struck (the blood on it again). The mode on, the watcher off: T and the caster struck before the
     * smash: the bottle stopped short (no shards). T: the bottle again, its shards out; Q (the stand in): the bottle put
     * away, its shards falling; T: nothing. Q (out), T: a bottle once more (the blood still on).
     */
    private static final String[] DIAMONDT_SCRIPT={
        "5 DIAMOND","8 NOCDOFF","30 WPOS1.4/0","35 HEAL",
        "45 T",
        "60 Q","70 Y","80 T",
        "90 Y","100 T","105 Y",
        "110 DIST6","120 T",
        "155 T",
        "205 T",
        "215 GUARD+","267 T","285 GUARD-",
        "300 LAG","301 WLAG",
        "328 T","393 T","460 T",
        "485 LAGOFF","495 T",
        "510 NOCDON","515 Y","520 WPOS1.4/0","525 HEAL",
        "535 GUARD+","550 T","570 GUARD-",
        "575 WPOS4.6/0","580 HEAL","585 T",
        "600 WPOS1.4/0","605 T","607 HITME",
        "625 WPOS1.4/0","630 T",
        "650 Y","655 DIST6",
        "670 T","673 HITME",
        "700 T","730 Q","745 T",
        "760 Q","780 T",
        "835 NOCDOFF","845 END"};
    /**
     * Crazy Diamond's H, break and restore (2.182.0; 2.183.0 the beast's reverse gravity, MP_ONLY=diamondh): the caster
     * takes Crazy Diamond, its cooldowns on, the watcher 2.5 blocks in front (0.8 from where the ground breaks, 1.7 before
     * the caster). H with the stand in: nothing. Q, H: the ground breaks 9 ticks on, the watcher takes 18 and is lifted
     * some 3.4 blocks (its own client lifting it, the server not taking it for flying) and hangs there; the ground is
     * mended 67 ticks on and the boulders slam it down (69 ticks on: 12, down within two ticks), its fall spared. H again:
     * refused (45 s from its end). The cooldowns off: H on the watcher's guard ("GUARD+"): taken on it, not lifted; a
     * perfect guard ("PGUARD+": F as the caster's smash drawn here is 0.3 s in) the same, the caster staggered. The
     * watcher 8 blocks off (6.3 from the break): H reaches no one; 6 blocks off (4.3 from the break, inside its five,
     * 2.186.0; it was 13 and 11 blocks off for its ten): lifted and slammed. Lifted, the watcher's evasive ("EVADE+": C as the caster's smash drawn here is 1.5 s in and it
     * hangs): out of it, falling where it hangs, spared, not slammed. H and the caster struck before the ground breaks
     * ("HITME"): stopped short, no one lifted. H and the caster's stand changed as the watcher hangs ("GOLD": Q cannot put
     * it in, the H holding its user until the slam): the mending lost, the watcher let go of where it hangs and not
     * slammed, falling on its own, spared; Crazy Diamond again ("DIAMOND", its stand still out). Y (the restoration
     * mode): H the same attack. With 300 ms more each way ("LAG", "WLAG"): H on the watcher, lifted and slammed.
     */
    private static final String[] DIAMONDH_SCRIPT={
        "5 DIAMOND","8 NOCDOFF","30 HOME","35 HEAL",
        "45 H",
        "60 Q","80 HOME","82 HEAL","85 H",
        "180 H",
        "190 NOCDON","195 HOME","200 HEAL",
        "205 GUARD+","215 H","300 GUARD-",
        "315 HOME","318 HEAL","320 PGUARD+","330 H","415 PGUARD-",
        "430 DIST8","435 HEAL","440 H",
        "530 DIST6","535 HEAL","540 H",
        "640 HOME","645 HEAL","650 EVADE+","655 H","760 EVADE-",
        "775 HOME","780 HEAL","785 H","788 HITME",
        "810 HOME","815 HEAL","820 H","850 GOLD",
        "875 DIAMOND","900 HOME","905 HEAL","910 Y","920 H","1010 Y",
        "1030 LAG","1031 WLAG","1040 HOME","1045 HEAL","1055 H",
        "1160 LAGOFF","1170 NOCDOFF","1180 END"};
    /**
     * Gold Experience's overdrive punch (2.148.0, MP_ONLY=goldover): the caster takes Gold Experience, its cooldowns
     * on, the watcher 2.5 blocks in front. R with the stand in: nothing. Q, then R: the punch lands 12 ticks on: 10 on
     * the watcher, knocked back a little, its soul out for 100 ticks: its body can do nothing and stands where it came
     * to rest while its own client walks its soul away from it and strikes with it ("SOUL+": the watcher holds W and
     * presses the attack while the file OUT/soul is there), which nobody else sees and the server knows nothing of. A
     * blow of 4 on the body meanwhile ("WHIT"): 8. R again: refused (its 40 s). The soul back, a blow of 4: 4. The
     * cooldowns off: R on the watcher's guard ("GUARD+"): taken on it, no soul out. R, the caster struck as it winds up
     * ("HITME"): stopped short. Q (the stand back): R: nothing.
     */
    private static final String[] GOLDOVER_SCRIPT={
        "5 GOLD","8 NOCDOFF","30 HOME","35 HEAL",
        "45 R",
        "60 Q","85 R","100 SOUL+","125 WHIT","150 R","185 SOUL-","215 WHIT",
        "230 NOCDON","235 HOME","240 HEAL",
        "250 GUARD+","270 R","300 GUARD-",
        "320 HOME","325 HEAL","340 R","346 HITME",
        "390 Q","410 R",
        "430 NOCDOFF","440 END"};
    /**
     * Gold Experience's healing (2.149.0, 2.153.0; MP_ONLY=goldheal): the caster takes Gold Experience, its cooldowns on,
     * the watcher 2.5 blocks in front and hurt. Y tapped with the stand in: nothing. Q, then Y tapped: the fist is in the
     * watcher 6 ticks on: 30 healed. Y tapped again: refused (its 45 s). The cooldowns off, the caster hurt: Y held 60
     * ticks: 8 ticks on it begins, one fist into the caster 6 ticks after: 30 at once, over 18 ticks in (Y still held),
     * the caster a tenth as fast meanwhile. Y held and the caster struck after the fist is in ("HITME"): healed, then
     * stopped there; struck again before the fist is in: stopped, no healing. The watcher out of reach ("AWAY"): Y
     * tapped: nothing. Y tapped through the rush: nothing. Q (the stand back): Y held: nothing.
     */
    private static final String[] GOLDHEAL_SCRIPT={
        "5 GOLD","8 NOCDOFF","30 HOME","35 HURT",
        "45 Y",
        "60 Q","85 Y","110 Y",
        "120 NOCDON","130 CHURT",
        "145 Y+","205 Y-",
        "225 Y+","245 HITME","265 Y-",
        "275 Y+","286 HITME","300 Y-",
        "310 AWAY","320 Y",
        "335 HOME","345 E+","351 Y","365 E-",
        "385 Q","405 Y+","425 Y-",
        "435 NOCDOFF","445 END"};
    /**
     * Gold Experience's T, giving life (2.151.0, MP_ONLY=goldlife): the caster takes Gold Experience, its cooldowns on,
     * the watcher 2.5 blocks in front. T with the stand in: nothing. Q, then T with a diamond sword in the main hand
     * ("SWORD"): the sword is the frog 6 ticks on (gone from the hand), on for 200 ticks: the watcher's blows on the
     * caster ("HITME", 4 each) do the caster nothing and the watcher 4; harm from no one ("CPAIN", 2) is taken as ever;
     * T again: refused. At its end the sword is back in the hand, and T ready again 1000 ticks on (refused before). The
     * cooldowns off, the hand empty ("EMPTY"): T punches the watcher 8 ticks on: 5, a part of the watcher struck off
     * as a fly of the watcher's, hovering before its face; the caster's blow at the watcher ("M1") goes through the fly;
     * the watcher striking at the caster ("STRIKE+": its attack every 12 ticks) swats its fly: 60 on the watcher, a
     * second down (incapacitated), the part back. The cooldowns on: T on the watcher's guard: no harm, an arm a fly,
     * which goes back into its place 20 s on untouched: T ready again 1000 ticks after that. The cooldowns off, T punched
     * and the caster struck before it lands ("HITME", 2.153.0): stopped short on both clients (told with the punch's own
     * start). Q (the stand back): T: nothing.
     */
    private static final String[] GOLDLIFE_SCRIPT={
        "5 GOLD","8 NOCDOFF","30 HOME","35 HEAL",
        "45 T",
        "60 Q","70 SWORD","85 T",
        "110 HITME","130 HITME","150 CPAIN","175 T",
        "310 T",
        "320 NOCDON","330 EMPTY","335 HOME","340 HEAL",
        "350 T","375 M1",
        "400 STRIKE+","470 STRIKE-",
        "500 NOCDOFF","505 HOME","510 HEAL",
        "520 GUARD+","530 T","560 GUARD-",
        "1000 T",
        "1010 NOCDON","1012 T","1015 HITME",
        "1030 Q","1050 T",
        "1060 NOCDOFF","1070 END"};
    /**
     * Gold Experience's beatdown (2.150.0, MP_ONLY=goldbeat): the caster takes Gold Experience, its cooldowns on, the
     * watcher 2.5 blocks in front. G with the stand in: nothing. Q, then G on the watcher's guard ("GUARD+"): the glow,
     * the opening punch 16 ticks after it, the guard broken, no cutscene, its 3 minutes on from the punch's end. G
     * again: refused. The cooldowns off: G and the watcher strikes as it glows ("JAB+"): cut short. G with the watcher
     * out of reach ("AWAY"): the punch on no one. G and the caster struck as its punch flies ("HITME", 2.153.0): stopped
     * short, the stand back to its guard on both clients (they are told with the punch's own start). G on the watcher:
     * the cutscene, both held, the watcher's health going
     * down through the rush and never under 1 before it lands, put down where the last blow sent it, 650 ticks from
     * the punch's start; each client's camera, sound and where it draws the watcher.
     */
    /**
     * Crazy Diamond's beatdown (2.176.0; 2.177.0 its clip's timings, MP_ONLY=diamondg): the caster takes Crazy Diamond, its cooldowns on, the watcher
     * 2.5 blocks in front. G with the stand in: nothing. Q, then G on the watcher's guard ("GUARD+"): the glow, the opening
     * punch 16 ticks after it, the guard broken, no cutscene, its 2.5 minutes on from the punch's end. G again: refused.
     * The cooldowns off: G and the watcher strikes as it glows ("JAB+"): cut short. G with the watcher out of reach
     * ("AWAY"): the punch on no one. G and the caster struck as its punch flies ("HITME"): stopped short. G on the
     * watcher: the cutscene (194 ticks from the punch's start: 2.177.0), both held, the watcher's health going down through it
     * (44 blows of the rush and the last), (2.180.0) the watcher pinned against the rock the pieces raised behind it, burst
     * with it 140 ticks on and closed in Angelo's rock 173 ticks on, the caster let go at the cutscene's end, the watcher
     * held in the rock 80 ticks more (incapacitated) and let out as it crumbles. Again, the watcher presses C as the rush
     * holds it ("BEATEVADE+"): the evasive must not take it out (still held, still struck); and C again once it is in the
     * rock: the evasive takes it out of the rock at once. Again with 300 ms more lag on both connections.
     */
    private static final String[] DIAMONDG_SCRIPT={
        "5 DIAMOND","8 NOCDOFF","30 HOME","35 HEAL",
        "45 G",
        "60 Q","85 GUARD+","95 G","140 GUARD-",
        "160 G",
        "170 NOCDON","175 HOME","180 HEAL","185 JAB+","190 G","215 JAB-",
        "235 AWAY","245 G",
        "290 HOME","295 HEAL","300 G","317 HITME",
        "345 HOME","350 HEAL","360 G",
        "720 HOME","725 HEAL","730 BEATEVADE+","735 G","1060 BEATEVADE-",
        "1070 LAG","1071 WLAG","1080 HOME","1085 HEAL","1095 G",
        "1560 LAGOFF","1570 NOCDOFF","1580 END"};
    /**
     * Stone Free's beatdown (2.212.0, MP_ONLY=stoneg): the caster takes Stone Free, the watcher no stand, its cooldowns
     * on, the watcher 2.5 blocks in front. G with the stand in: nothing. Q, then G on the watcher's guard ("GUARD+"): the
     * glow, the opening punch 16 ticks after it, the guard broken, no cutscene, its 2.5 minutes on from the punch's end.
     * G again: refused. The cooldowns off: G and the watcher strikes as it glows ("JAB+"): cut short. G with the watcher
     * out of reach ("AWAY"): the punch on no one. G and the caster struck as its punch flies ("HITME"): stopped short. G
     * on the watcher on open ground: the cutscene (215 ticks from the punch's start; (2.214.0) 292, through its user's line), both held, the watcher's health
     * going down through the rush (26 blows) and the last blow and never under 1 before the slam, put where it is sewn
     * to the ground 5.5 blocks on at the slam (179 ticks on), both let go at once at its end. A wall 6 blocks before the
     * caster ("BACKWALL+": five wide, four high) and G again, the watcher pressing C as the rush holds it ("BEATEVADE+":
     * the evasive must not take it out, still held, still struck): put on the ground with its back to the wall (drawn sewn
     * to it a little up), let go there. Again with 300 ms more lag on both connections.
     */
    private static final String[] STONEG_SCRIPT={
        "5 STONE","6 WNOSTAND","8 NOCDOFF","30 HOME","35 HEAL",
        "45 G",
        "60 Q","85 GUARD+","95 G","140 GUARD-",
        "160 G",
        "170 NOCDON","175 HOME","180 HEAL","185 JAB+","190 G","215 JAB-",
        "235 AWAY","245 G",
        "290 HOME","295 HEAL","300 G","317 HITME",
        "345 HOME","350 HEAL","360 G",
        "700 BACKWALL+","705 HOME","710 HEAL","715 BEATEVADE+","720 G","1060 BEATEVADE-",
        "1080 LAG","1081 WLAG","1090 HOME","1095 HEAL","1105 G",
        "1450 LAGOFF","1455 WALL-","1460 NOCDOFF","1470 END"};
    private static final String[] GOLDBEAT_SCRIPT={
        "5 GOLD","8 NOCDOFF","30 HOME","35 HEAL",
        "45 G",
        "60 Q","85 GUARD+","95 G","140 GUARD-",
        "160 G",
        "170 NOCDON","175 HOME","180 HEAL","185 JAB+","190 G","215 JAB-",
        "235 AWAY","245 G",
        "290 HOME","295 HEAL","300 G","317 HITME",
        "345 HOME","350 HEAL","360 G",
        "1070 NOCDOFF","1080 END"};
    /**
     * Gold Experience's H, the tree of life (2.152.0, MP_ONLY=goldtree): the caster takes Gold Experience, its cooldowns on.
     * H with the stand in: nothing. Q, the watcher 3 blocks ahead and 1.5 to the left, H: the caster held 10 ticks (the
     * stand's palm on the ground), then the tree bursts up under them: the watcher takes 30 and is pushed out from it, the
     * caster flung about 8 blocks up and 3 on, their fall spared. The caster out of the way and the watcher before the tree
     * ("TREEFRONT"), the watcher strikes it ("STRIKE+": its attack every 12 ticks): each blow comes back on the watcher,
     * nothing on the tree. H while it stands: refused. It withers and is gone 410 ticks after H (20 s after it burst up);
     * H again: refused (90 s from then). The cooldowns off, the watcher's guard up toward it: H takes nothing off it. Its
     * tree gone, the cooldowns on, the watcher strikes the caster as the palm goes down ("HITME"): stopped short, no tree,
     * H refused from then. Q (the stand back): H: nothing.
     */
    private static final String[] GOLDTREE_SCRIPT={
        "5 GOLD","8 NOCDOFF","30 HOME","35 HEAL",
        "45 H",
        "60 Q","70 WPOS3/-1.5","80 HEAL","85 H",
        "150 TREEFRONT","160 STRIKE+","205 STRIKE-",
        "245 H",
        "505 H",
        "515 NOCDON","520 HOME","525 HEAL","530 GUARD+","540 H","585 GUARD-",
        "960 NOCDOFF","970 HOME","975 HEAL","980 H","985 HITME",
        "1005 H",
        "1015 Q","1035 H",
        "1045 END"};
    /** (2.160.0) The characters' skills on the combat engine: one of MP_ONLY=goskills, xcskills, isskills, kgskills. */
    private static final boolean SKILLS2160=java.util.Set.of("goskills","xcskills","isskills","kgskills").contains(ONLY);
    private static final String[] STEPS=ONLY.equals("goskills")?GOSKILLS_SCRIPT:ONLY.equals("xcskills")?XCSKILLS_SCRIPT:ONLY.equals("isskills")?ISSKILLS_SCRIPT:ONLY.equals("kgskills")?KGSKILLS_SCRIPT:ONLY.equals("spskills")?SPSKILLS_SCRIPT:ONLY.equals("swings")?SWINGS_SCRIPT:ONLY.equals("engine")?ENGINE_SCRIPT:ONLY.equals("standskin")?STANDSKIN_SCRIPT:ONLY.equals("goldm1")?GOLDM1_SCRIPT:ONLY.equals("diamondm1")?DIAMONDM1_SCRIPT:ONLY.equals("stonem1")?STONEM1_SCRIPT:ONLY.equals("crimsonm1")?CRIMSONM1_SCRIPT:ONLY.equals("goldtree")?GOLDTREE_SCRIPT:ONLY.equals("goldlife")?GOLDLIFE_SCRIPT:ONLY.equals("goldbeat")?GOLDBEAT_SCRIPT:ONLY.equals("diamondg")?DIAMONDG_SCRIPT:ONLY.equals("stoneg")?STONEG_SCRIPT:ONLY.equals("goldheal")?GOLDHEAL_SCRIPT:ONLY.equals("goldover")?GOLDOVER_SCRIPT:ONLY.equals("stonerush")?STONERUSH_SCRIPT:ONLY.equals("stonesever")?STONESEVER_SCRIPT:ONLY.equals("crimsonheavy")?CRIMSONHEAVY_SCRIPT:ONLY.equals("crimsoncounter")?CRIMSONCOUNTER_SCRIPT:ONLY.equals("crimsoncounters")?CRIMSONCOUNTERS_SCRIPT:ONLY.equals("crimsonfar")?CRIMSONFAR_SCRIPT:ONLY.equals("crimsonr")?CRIMSONR_SCRIPT:ONLY.equals("crimsonepitaph")?CRIMSONEPITAPH_SCRIPT:ONLY.equals("crimsonskip")?CRIMSONSKIP_SCRIPT:ONLY.equals("crimsony")?CRIMSONY_SCRIPT:ONLY.equals("stonelasso")?STONELASSO_SCRIPT:ONLY.equals("stonemobius")?STONEMOBIUS_SCRIPT:ONLY.equals("stoney")?STONEY_SCRIPT:ONLY.equals("stonepunch")?STONEPUNCH_SCRIPT:ONLY.equals("diamondrush")?DIAMONDRUSH_SCRIPT:ONLY.equals("diamondpunch")?DIAMONDPUNCH_SCRIPT:ONLY.equals("diamondmode")?DIAMONDMODE_SCRIPT:ONLY.equals("diamondt")?DIAMONDT_SCRIPT:ONLY.equals("diamondh")?DIAMONDH_SCRIPT:ONLY.equals("goldrush")?GOLDRUSH_SCRIPT:ONLY.equals("samurai")?SAMURAI_SCRIPT:ONLY.equals("xcharax")?XCHARAX_SCRIPT:ONLY.equals("xcharaerase")?XCHARAERASE_SCRIPT:ONLY.equals("xcharaknives")?XCHARAKNIVES_SCRIPT:ONLY.equals("xcharashot")?XCHARASHOT_SCRIPT:ONLY.equals("xcharacut")?XCHARACUT_SCRIPT:ONLY.equals("xcharaslam")?XCHARASLAM_SCRIPT:ONLY.equals("xcharay")?XCHARAY_SCRIPT:ONLY.equals("xcharaz")?XCHARAZ_SCRIPT:ONLY.equals("xcharat")?XCHARAT_SCRIPT:ONLY.equals("xcharae")?XCHARAE_SCRIPT:ONLY.equals("xcharaplain")?XCHARAPLAIN_SCRIPT:ONLY.equals("xcharaq")?XCHARAQ_SCRIPT:ONLY.equals("xcharam1")?XCHARAM1_SCRIPT:ONLY.equals("isosanggauge")?ISOSANGGAUGE_SCRIPT:ONLY.equals("xchara")?XCHARA_SCRIPT:ONLY.equals("vanilla")?VANILLA_SCRIPT:ONLY.equals("glow")?GLOW_SCRIPT:ONLY.equals("death")?DEATH_SCRIPT:ONLY.equals("isosanghh")?ISOSANGHH_SCRIPT:ONLY.equals("isosangy")?ISOSANGY_SCRIPT:ONLY.equals("isosangt")?ISOSANGT_SCRIPT:ONLY.equals("isosangvolley")?ISOSANGVOLLEY_SCRIPT:ONLY.equals("isosangdodge")?ISOSANGDODGE_SCRIPT:ONLY.equals("isosangz")?ISOSANGZ_SCRIPT:ONLY.equals("isosangg")?ISOSANGG_SCRIPT:ONLY.equals("isosangh")?ISOSANGH_SCRIPT:ONLY.equals("isosangr")?ISOSANGR_SCRIPT:ONLY.equals("isosange")?ISOSANGE_SCRIPT:ONLY.equals("isosang")?ISOSANG_SCRIPT:ONLY.equals("resist")?RESIST_SCRIPT:ONLY.equals("fresh")?FRESH_SCRIPT:ONLY.equals("swap")?SWAP_SCRIPT:ONLY.equals("cooldowns")?COOLDOWNS_SCRIPT:ONLY.equals("call")?CALL_SCRIPT:ONLY.equals("beatdown")?BEATDOWN_SCRIPT:ONLY.equals("timestop")?TIMESTOP_SCRIPT:ONLY.equals("stagger")?STAGGER_SCRIPT:ONLY.equals("boss")?BOSS_SCRIPT:ONLY.equals("xcharaboss")?XCHARABOSS_SCRIPT:ONLY.equals("arrow")?ARROW_SCRIPT:SCRIPT;
    /** Walking speed windows (script ticks, inclusive) and the lens's FOV windows (script ticks) logged by the caster. */
    private static final int[][] SPEED={{282,312},{330,360},{3340,3375}},LENS={{126,142},{312,340},{3320,3400}};
    private final ExecutorService writer=Executors.newSingleThreadExecutor(r->{var t=new Thread(r,"mp-writer");t.setDaemon(true);return t;});
    private final Map<String,Object> flags=new HashMap<>();
    private final Map<UUID,long[]> casts=new HashMap<>();private net.minecraft.util.math.Vec3d lastPos;
    private MinecraftClient mc;private int phase,age,frames;private boolean caster;private final Set<Integer> held=new HashSet<>();
    private float quakePeak,overwhelmPeak,lightPeak,wallPeak;private net.minecraft.util.math.Vec3d walkLast;private long walkStart=-1;
    private final List<Double> steps=new ArrayList<>();
    private net.minecraft.util.math.Vec3d speedLast;private final List<Double> speedSteps=new ArrayList<>();private float lensMin=9,lensMax=0;

    @Override public void onInitializeClient(){
        if(ROLE==null)return;caster=ROLE.equals("caster");
        // (2.139.0) X Chara's H skills are the boss's alone; their own checks look at them from a player's hand
        dev.sangwoo.celestialfall.xchara.XCharaRules.playersH=ONLY.equals("xcharax")||ONLY.equals("xcharaerase");
        ClientTickEvents.END_CLIENT_TICK.register(client->{mc=client;try{tick();}catch(Throwable t){fail(t);}});
    }
    private Path dir(){return OUT.resolve(ROLE);}
    private void note(String line){
        String entry=(mc.world==null?-1:mc.world.getTime())+" ["+age+"] "+line+"\n";
        try{Files.createDirectories(dir());Files.writeString(dir().resolve("log.txt"),entry,StandardOpenOption.CREATE,StandardOpenOption.APPEND);}catch(Exception ignored){}
    }
    private void fail(Throwable t){
        var w=new java.io.StringWriter();t.printStackTrace(new java.io.PrintWriter(w));note("ERROR "+w);
    }
    private void flag(String name,Object value){if(!Objects.equals(flags.put(name,value),value))note(name+" = "+value);}
    private void key(int key,boolean down){mc.keyboard.onKey(mc.getWindow().getHandle(),key,0,down?GLFW_PRESS:GLFW_RELEASE,0);if(down)held.add(key);else held.remove(key);}
    /**
     * (2.107.0) One of Minecraft's own mouse handlers, by its name here (dev) or its intermediary one (the bot mod runs
     * remapped, with no refmap: names in strings are not remapped, as MpLateTimeMixin's are not).
     */
    private static java.lang.reflect.Method mouse(String named,String intermediary,Class<?>... types)throws ReflectiveOperationException{
        java.lang.reflect.Method m;
        try{m=net.minecraft.client.Mouse.class.getDeclaredMethod(named,types);}catch(NoSuchMethodException e){m=net.minecraft.client.Mouse.class.getDeclaredMethod(intermediary,types);}
        m.setAccessible(true);return m;
    }
    /** (2.107.0) A mouse button through Minecraft's own mouse handler (the right one turns the map's camera while held). */
    private void mouseButton(int button,boolean down){
        try{mouse("onMouseButton","method_1601",long.class,int.class,int.class,int.class).invoke(mc.mouse,mc.getWindow().getHandle(),button,down?GLFW_PRESS:GLFW_RELEASE,0);}catch(ReflectiveOperationException e){fail(e);}
    }
    /**
     * (2.107.0, MP_ONLY=death) Each tick: the caster's own death as its client has it (any screen it is shown, its
     * health, whether it is dead, its slot: each change), its drag moving the mouse 30 pixels a tick through Minecraft's
     * own cursor handler for 20 ticks and letting go (the camera's way before and after); the watcher's view of the
     * caster's body (there or not, alive or lying dead, where: each change).
     */
    private void deathWatch(){
        if(caster){
            flag("my health",String.format(Locale.ROOT,"%.1f (%s)",mc.player.getHealth(),mc.player.isAlive()?"alive":"dead"));
            flag("my slot",mc.player.getInventory().selectedSlot);
            flag("death view",DeathView.active());
            // (2.107.1) its own body in its own world (gone a second on, as Minecraft's), and the watcher (still told of)
            flag("my body",mc.world.getEntityById(mc.player.getId())==mc.player?"in my world":"gone ("+mc.player.getRemovalReason()+", death time "+mc.player.deathTime+")");
            var w=mc.world.getPlayers().stream().filter(q->q!=mc.player).findFirst().orElse(null);
            flag("the watcher",w==null?"not seen":String.format(Locale.ROOT,"seen at %.0f %.0f %.0f",w.getX(),w.getY(),w.getZ()));
            if(dragAt>=0&&age>dragAt&&age<=dragAt+20){
                try{mouse("onCursorPos","method_1600",long.class,double.class,double.class).invoke(mc.mouse,mc.getWindow().getHandle(),mc.mouse.getX()+30,mc.mouse.getY());}catch(ReflectiveOperationException e){fail(e);}
            }
            if(dragAt>=0&&age==dragAt+21){mouseButton(GLFW_MOUSE_BUTTON_RIGHT,false);
                note(String.format(Locale.ROOT,"right button up: the camera turned %.1f -> %.1f (body yaw %.1f, %s)",dragFrom,BotandCamera.STATE.yaw,mc.player.getYaw(),mc.player.isAlive()?"alive":"dead"));dragAt=-1;}
            return;
        }
        var c=mc.world.getPlayers().stream().filter(q->q!=mc.player).findFirst().orElse(null);
        flag("caster's body",c==null?"none":String.format(Locale.ROOT,"%s at %.0f %.0f %.0f",c.isAlive()?"alive":"lying dead",c.getX(),c.getY(),c.getZ()));
        // (2.107.1) the death time it was last seen at, dead, before it went (Minecraft's dead go at 20)
        if(c!=null&&!c.isAlive())bodyLast=c.deathTime;
        else if(c==null&&bodyLast>=0){note("the caster's body went after death time "+bodyLast);bodyLast=-1;}
        else if(c!=null)bodyLast=-1;
    }
    /** (2.107.1, MP_ONLY=death) The death time the watcher last saw the caster's dead body at (-1: none seen dead). */
    private int bodyLast=-1;
    /** (2.240.0: one whom King Crimson's Epitaph has caught has it late, as a mouse's button is: MouseMixin's way.) */
    private void attack(boolean down){
        if(dev.sangwoo.celestialfall.client.stand.CrimsonDelay.mouse(mc.getWindow().getHandle(),GLFW_MOUSE_BUTTON_LEFT,down?GLFW_PRESS:GLFW_RELEASE,0))return;
        var k=InputUtil.Type.MOUSE.createFromCode(GLFW_MOUSE_BUTTON_LEFT);KeyBinding.setKeyPressed(k,down);if(down)KeyBinding.onKeyPressed(k);
    }
    private String name(UUID id){var p=mc.world.getPlayerByUuid(id);return p==null?id.toString().substring(0,8):p.getGameProfile().getName();}
    /** The watcher looks a little up at G's pillar from outside; otherwise both look slightly down at each other. */
    /** (2.93.0) The sword of the caster's own formation nearest {@code deg} degrees clockwise of where the camera looks, 3.5 to 10 blocks off, not the one it stands on (-1 for none). */
    private int pickSword(float deg){
        var mids=dev.sangwoo.celestialfall.client.isosang.SwordStep.middles();if(mids==null)return -1;int on=dev.sangwoo.celestialfall.client.isosang.SwordStep.perchNow(),best=-1;double bestD=1e9;
        float want=BotandCamera.STATE.yaw+deg;var at=mc.player.getPos();
        for(int k=0;k<mids.length;k++){if(k==on)continue;double dx=mids[k].x-at.x,dz=mids[k].z-at.z,far=Math.hypot(dx,dz);if(far<3.5||far>10)continue;
            double off=Math.abs(net.minecraft.util.math.MathHelper.wrapDegrees((float)Math.toDegrees(Math.atan2(-dx,dz))-want));if(off<bestD){bestD=off;best=k;}}
        return best;
    }
    /** (2.93.0) The camera's yaw and pitch for its middle to fall on {@code target} (the shoulder camera's offset and H's pull taken in). */
    private float[] aimAt(net.minecraft.util.math.Vec3d target){
        float yaw=BotandCamera.STATE.yaw,pitch=BotandCamera.STATE.pitch,keepYaw=yaw,keepPitch=pitch;
        var eye=mc.player.getPos().add(0,mc.player.getStandingEyeHeight()+.8*Math.max(0,dev.sangwoo.celestialfall.client.isosang.IsosangClient.lift(mc.player.getUuid(),1)),0);
        double pull=dev.sangwoo.celestialfall.client.isosang.IsosangClient.cameraPull(1);
        for(int i=0;i<8;i++){
            BotandCamera.STATE.yaw=yaw;BotandCamera.STATE.pitch=pitch;var o=BotandCamera.STATE.offset(BotandCamera.STATE.distance,BotandCamera.shoulder(1));
            var off=new net.minecraft.util.math.Vec3d(o.x(),o.y(),o.z());var cam=eye.add(off).add(off.lengthSquared()>1e-6?off.normalize().multiply(pull):net.minecraft.util.math.Vec3d.ZERO);
            var d=target.subtract(cam);yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z));pitch=(float)-Math.toDegrees(Math.atan2(d.y,Math.hypot(d.x,d.z)));
        }
        BotandCamera.STATE.yaw=keepYaw;BotandCamera.STATE.pitch=keepPitch;
        return new float[]{yaw,pitch};
    }
    // (2.107.0, MP_ONLY=death) dead, the caster's camera is its own mouse's (it turns it): never set back
    private void face(){if(mc.player==null||ONLY.equals("death")&&caster&&!mc.player.isAlive())return;
        if(engineAim&&caster){aimAtOther();return;}BotandCamera.STATE.yaw=caster?0:180;BotandCamera.STATE.pitch=!caster&&!AtomicClient.CASTS.isEmpty()?-8:caster?casterPitch:watcherPitch;}
    /** The caster's camera pitch as it presses a key ("PITCHn", 2.81.1: all but level to reach a foe 25 blocks off with its crosshair). */
    private float casterPitch=12;
    /** The watcher's as it is asked for a key ("WK:VIEWn"). */
    private float watcherPitch=12;

    private void tick()throws Exception{
        age++;
        switch(phase){
            case 0->{if(mc.currentScreen!=null&&mc.getOverlay()==null&&age>40){
                var o=mc.options;o.getViewDistance().setValue(5);o.getMaxFps().setValue(30);o.getGuiScale().setValue(2);o.pauseOnLostFocus=false;
                mc.getTutorialManager().setStep(net.minecraft.client.tutorial.TutorialStep.NONE);
                note("connecting "+ADDRESS);ConnectScreen.connect(mc.currentScreen,mc,ServerAddress.parse(ADDRESS),new ServerInfo("mp",ADDRESS,false),false);phase=1;age=0;}}
            case 1->{
                if(age>2400){note("ERROR never ready");phase=3;age=0;return;}
                if(mc.world==null||mc.player==null)return;
                if(mc.currentScreen!=null){flag("screen",mc.currentScreen.getClass().getName());mc.setScreen(null);}
                boolean ready=mc.world.getPlayers().size()>=2&&age>100&&(!caster||ONLY.equals("arrow")||StandClient.visible(mc.player));
                if(ready){note("ready players="+mc.world.getPlayers().size()+" kageno="+StandClient.visible(mc.player));face();phase=2;age=0;}}
            case 2->{
                // (2.239.0) out of the world in the middle of it (kicked, as King Crimson's H has its watcher): nothing more to see
                if(mc.world==null||mc.player==null){note(ONLY.equals("crimsonepitaph")&&!caster?"kicked: the script's end for the watcher":"ERROR lost connection");phase=3;age=0;return;}
                mc.onWindowFocusChanged(true);
                if(mc.currentScreen!=null){flag("screen",mc.currentScreen.getClass().getName());if(!interfaceStep())mc.setScreen(null);}
                observe();
                if(traceUntil>0&&age<=traceUntil)trace();
                if(ONLY.equals("boss")||ONLY.equals("xcharaboss"))bossWatch();
                if(ONLY.equals("arrow"))arrowWatch();
                if(ONLY.equals("isosanggauge")||ONLY.equals("isosang")||ONLY.equals("isosange")||ONLY.equals("isosangr")||ONLY.equals("isosangh")||ONLY.equals("isosangg")||ONLY.equals("isosangz")||ONLY.equals("isosangdodge")||ONLY.equals("isosangvolley")||ONLY.equals("isosangt")||ONLY.equals("isosangy")||ONLY.equals("isosanghh"))isosangWatch();
                if(ONLY.equals("isosangvolley"))volleyWatch();
                if(ONLY.equals("isosangt"))tWatch();
                if(ONLY.equals("isosangy"))yWatch();
                if(ONLY.equals("isosanghh"))finaleWatch();
                if(ONLY.equals("isosangz")||ONLY.equals("isosangdodge"))zWatch();
                if(ONLY.equals("death"))deathWatch();
                if(ONLY.equals("xchara"))xcharaWatch();
                if(ONLY.equals("samurai"))samuraiWatch();
                if(ONLY.equals("xcharam1"))knifeWatch();
                if(ONLY.equals("xcharaq")||ONLY.equals("xcharaplain")){knifeWatch();hackWatch();}
                if(ONLY.equals("xcharae")){hackWatch();healWatch();xcharaWatch();knifeWatch();cloneWatch();}
                if(ONLY.equals("xcharat")){hackWatch();healWatch();knifeWatch();weakenWatch();}
                if(ONLY.equals("xcharay")){hackWatch();pullWatch();}
                if(ONLY.equals("xcharaz")){hackWatch();blinkWatch();}
                if(ONLY.equals("xcharaslam")){hackWatch();slamWatch();}
                if(ONLY.equals("xcharacut")){hackWatch();cutWatch();}
                if(ONLY.equals("xcharaerase")){hackWatch();eraseWatch();}
                if(ONLY.equals("xcharax")){hackWatch();xslashWatch();eraseWatch();}
                if(ONLY.equals("xcharashot")||ONLY.equals("xcharaknives")){hackWatch();shotWatch();}
                if(age%4==0)shot();
                if(caster){
                    if(age%40==0&&held.isEmpty()&&!(ONLY.equals("crimsonr")&&crimsonOn())&&!((ONLY.equals("crimsony")||ONLY.equals("crimsonskip"))&&dev.sangwoo.celestialfall.client.stand.CrimsonClone.own()!=null))face();
                    measure();
                    if(ONLY.equals("glow"))glowWatch();
                    if(ONLY.equals("vanilla"))vanillaWatch();
                    if(ONLY.equals("goldover"))soulWatch(false);
                    if(ONLY.equals("diamondpunch")||ONLY.equals("diamondmode"))diamondPunchWatch();
                    if(ONLY.equals("stonepunch"))stonePunchWatch();
                    if(ONLY.equals("stoney"))stoneYWatch();
                    if(ONLY.equals("stonesever"))stoneSeverWatch();
                    if(ONLY.equals("crimsonr"))crimsonWatch();
                    if(ONLY.equals("crimsonheavy")||ONLY.equals("crimsonfar"))crimsonHeavyWatch();
                    if(ONLY.startsWith("crimsoncounter"))crimsonCounterWatch();
                    if(ONLY.equals("crimsony"))crimsonCloneWatch();
                    if(ONLY.equals("crimsonskip"))crimsonSkipWatch();
                    if(ONLY.equals("crimsonepitaph"))crimsonEpitaphWatch();
                    if(ONLY.equals("stonelasso"))stoneLassoWatch();
                    if(ONLY.equals("stonemobius")){stoneMobiusWatch();stoneLassoWatch();}
                    if(ONLY.equals("diamondmode"))diamondModeWatch();
                    if(ONLY.equals("diamondt")){diamondModeWatch();diamondBloodWatch();}
                    if(ONLY.equals("diamondh")){diamondModeWatch();diamondBreakWatch();}
                    if(ONLY.equals("goldheal"))goldHealWatch();
                    if(ONLY.equals("goldm1"))goldComboWatch();
                    if(ONLY.equals("diamondm1"))diamondComboWatch();
                    if(ONLY.equals("stonem1"))stoneComboWatch();
                    if(ONLY.equals("crimsonm1"))crimsonComboWatch();
                    if(ONLY.equals("goldbeat")){glowWatch();goldBeatWatch();}
                    if(ONLY.equals("diamondg")){glowWatch();diamondBeatWatch();}
                    if(ONLY.equals("stoneg")){glowWatch();stoneBeatWatch();}
                    if(ONLY.equals("goldlife"))goldLifeWatch();
                    if(ONLY.equals("goldtree"))goldTreeWatch();
                    if(ONLY.equals("standskin"))standSkinWatch();
                    if(ONLY.equals("engine"))engineWatch();
                    if(ONLY.equals("swings")||ONLY.equals("spskills")||SKILLS2160)swingsWatch();
                    if(ONLY.equals("spskills"))spWatch();
                    for(String step:STEPS){String[] s=step.split(" ");int at=Integer.parseInt(s[0]);if(age==at)act(s[1],true);if(age==at+1&&!s[1].endsWith("+")&&!s[1].endsWith("-"))act(s[1],false);}
                    if(ONLY.equals("crimsoncounters"))met();
                }else{
                    if((age%20==0||!AtomicClient.CASTS.isEmpty()&&age%5==0)&&StandClient.cinematic()==null)face();
                    walk();
                    if(age%20==0&&Files.exists(OUT.resolve("done"))){note("caster done");phase=3;age=0;}
                    if(guardUntil>0&&age>=guardUntil){key(GLFW_KEY_F,false);note("release F (guard)");guardUntil=0;}
                    // 2.64.0: the guard the caster's script asks for (the file OUT/guard), and a respawn once dead
                    if(ONLY.equals("goldover"))soulWatch(true);
                    if(ONLY.equals("diamondpunch")||ONLY.equals("diamondmode"))diamondPunchWatch();
                    if(ONLY.equals("stonepunch"))stonePunchWatch();
                    if(ONLY.equals("stoney"))stoneYWatch();
                    if(ONLY.equals("stonesever"))stoneSeverWatch();
                    if(ONLY.equals("crimsonr"))crimsonWatch();
                    if(ONLY.equals("crimsonheavy")||ONLY.equals("crimsonfar"))crimsonHeavyWatch();
                    if(ONLY.startsWith("crimsoncounter"))crimsonCounterWatch();
                    if(ONLY.equals("crimsony"))crimsonCloneWatch();
                    if(ONLY.equals("crimsonskip"))crimsonSkipWatch();
                    if(ONLY.equals("crimsonepitaph"))crimsonEpitaphWatch();
                    if(ONLY.equals("stonelasso"))stoneLassoWatch();
                    if(ONLY.equals("stonemobius")){stoneMobiusWatch();stoneLassoWatch();}
                    if(ONLY.equals("diamondmode"))diamondModeWatch();
                    if(ONLY.equals("diamondt")){diamondModeWatch();diamondBloodWatch();}
                    if(ONLY.equals("diamondh")){diamondModeWatch();diamondBreakWatch();}
                    if(ONLY.equals("goldheal"))goldHealWatch();
                    if(ONLY.equals("goldm1"))goldComboWatch();
                    if(ONLY.equals("diamondm1"))diamondComboWatch();
                    if(ONLY.equals("stonem1"))stoneComboWatch();
                    if(ONLY.equals("crimsonm1"))crimsonComboWatch();
                    if(ONLY.equals("goldbeat")){glowWatch();goldBeatWatch();}
                    if(ONLY.equals("diamondg")){glowWatch();diamondBeatWatch();}
                    if(ONLY.equals("stoneg")){glowWatch();stoneBeatWatch();}
                    if(ONLY.equals("goldlife"))goldLifeWatch();
                    if(ONLY.equals("goldtree"))goldTreeWatch();
                    if(ONLY.equals("standskin"))standSkinWatch();
                    if(ONLY.equals("engine"))engineWatch();
                    if(ONLY.equals("swings")||ONLY.equals("spskills")||SKILLS2160)swingsWatch();
                    if(ONLY.equals("spskills"))spWatch();
                    boolean guard=Files.exists(OUT.resolve("guard"));
                    if(guard!=guardAsked){guardAsked=guard;key(GLFW_KEY_F,guard);note((guard?"press":"release")+" F (guard, asked by the caster)");}
                    if(!mc.player.isAlive()){if(++deadFor==40){note("dead: respawn requested");mc.player.requestRespawn();}}else deadFor=0;
                    if(ONLY.equals("stagger"))staggerWatch();
                    if(ONLY.equals("resist"))resistWatch();
                    if(ONLY.equals("glow"))glowWatch();
                    if(ONLY.equals("vanilla"))vanillaWatch();
                    if(ONLY.equals("isosanggauge")||ONLY.equals("isosang")||ONLY.equals("isosange")||ONLY.equals("isosangr")||ONLY.equals("isosangh")||ONLY.equals("isosangg")||ONLY.equals("isosangz")||ONLY.equals("isosangdodge")||ONLY.equals("isosangvolley")||ONLY.equals("isosangt")||ONLY.equals("isosangy")||ONLY.equals("isosanghh"))watcherStill();
                    if(age>(SKILLS2160?3700:ONLY.equals("engine")?1500:ONLY.equals("standskin")?1700:ONLY.equals("goldm1")?900:ONLY.equals("diamondm1")?1000:ONLY.equals("stonem1")?1350:ONLY.equals("crimsonm1")?2350:ONLY.equals("goldtree")?1300:ONLY.equals("goldlife")?1400:ONLY.equals("goldbeat")?1400:ONLY.equals("diamondg")?1650:ONLY.equals("stoneg")?1750:ONLY.equals("goldheal")?720:ONLY.equals("goldover")?700:ONLY.equals("stonerush")?1300:ONLY.equals("stonesever")?2700:ONLY.equals("crimsonheavy")?2300:ONLY.equals("crimsoncounter")?2000:ONLY.equals("crimsoncounters")?9600:ONLY.equals("crimsonfar")?4600:ONLY.equals("crimsonr")?2500:ONLY.equals("crimsonepitaph")?1800:ONLY.equals("crimsonskip")?4600:ONLY.equals("crimsony")?1700:ONLY.equals("stonelasso")?2700:ONLY.equals("stonemobius")?1150:ONLY.equals("stoney")?2400:ONLY.equals("stonepunch")?1100:ONLY.equals("diamondrush")?1100:ONLY.equals("diamondpunch")?1000:ONLY.equals("diamondmode")?1200:ONLY.equals("diamondt")?1100:ONLY.equals("diamondh")?1400:ONLY.equals("goldrush")?900:ONLY.equals("xcharax")?900:ONLY.equals("xcharaerase")?1700:ONLY.equals("xcharacut")?760:ONLY.equals("xcharaslam")?1000:ONLY.equals("xcharay")?700:ONLY.equals("xcharaz")?900:ONLY.equals("xcharat")?1500:ONLY.equals("xcharae")?2400:ONLY.equals("xcharaplain")?1000:ONLY.equals("xcharaq")?900:ONLY.equals("xcharam1")?1200:ONLY.equals("isosanggauge")?1000:ONLY.equals("xchara")?760:ONLY.equals("vanilla")?800:ONLY.equals("glow")?1500:ONLY.equals("isosangg")?700:ONLY.equals("isosangdodge")||ONLY.equals("isosangvolley")||ONLY.equals("isosangt")||ONLY.equals("isosangy")||ONLY.equals("isosanghh")?600:ONLY.equals("isosangh")||ONLY.equals("isosangz")?1300:ONLY.equals("isosangr")?1800:ONLY.equals("isosang")||ONLY.equals("isosange")?900:ONLY.equals("beatdown")?1600:ONLY.equals("timestop")||ONLY.equals("resist")?1000:ONLY.equals("stagger")?1400:ONLY.equals("boss")?2600:ONLY.equals("arrow")?1100:ONLY.equals("call")?900:ONLY.equals("cooldowns")?3400:ONLY.equals("swap")?1300:ONLY.equals("fresh")?1700:ONLY.equals("death")?1200:4400)){note("ERROR watcher timeout");phase=3;age=0;}
                }
                if(phase==2&&(mc.world==null||mc.player==null)){note("ERROR lost connection");phase=3;age=0;}
            }
            case 3->{if(age==20){writer.shutdown();writer.awaitTermination(60,TimeUnit.SECONDS);note("frames "+frames);mc.scheduleStop();}}
            // 2.73.0 (LEAVE): away from the server, then joining it again
            case 4->{
                if(mc.world!=null)return;
                if(age==1)note("left the server ("+(mc.currentScreen==null?"no screen":mc.currentScreen.getClass().getSimpleName())+")");
                if(age>=100&&mc.currentScreen!=null){note("joining again");ConnectScreen.connect(mc.currentScreen,mc,ServerAddress.parse(ADDRESS),new ServerInfo("mp",ADDRESS,false),false);phase=5;age=0;}
            }
            case 5->{
                if(age>2400){note("ERROR never back");phase=3;age=0;return;}
                if(mc.world!=null&&late&&++lateFor>30){late=false;note("the world's time let through again ("+dropped.get()+" time packets dropped since joining)");}
                if(mc.world!=null)trace();
                if(mc.world==null||mc.player==null)return;
                if(mc.currentScreen!=null){flag("screen",mc.currentScreen.getClass().getName());mc.setScreen(null);}
                // (2.107.1) the other one seen: one back dead has its own body gone from its world a second on (as Minecraft's)
                if(mc.world.getPlayers().stream().anyMatch(q->q!=mc.player)&&age>60){note("back in the game, the script at "+resumeAt+(mc.player.isAlive()?"":" (dead)"));flags.clear();face();age=resumeAt;phase=2;traceUntil=resumeAt+100;}
            }
        }
    }
    /**
     * During G the watcher walks forward for 30 ticks outside the column (cast age 280) and again inside it (325; the
     * server moves it in at 320 and out at 360) on the real movement path, and logs its walking speed: the median
     * distance per tick on the ground once it is up to speed, leaving out the ticks after a hit (knockback).
     */
    private void walk(){
        var cast=AtomicClient.CASTS.values().stream().findFirst().orElse(null);if(cast==null||mc.player==null)return;
        long a=mc.world.getTime()-cast.start;var p=mc.player.getPos();
        if(walkStart<0&&(a==280||a==325)){walkStart=a;walkLast=p;steps.clear();key(GLFW_KEY_W,true);return;}
        if(walkStart<0)return;
        if(a-walkStart>=6&&mc.player.isOnGround()&&mc.player.hurtTime==0)steps.add(Math.hypot(p.x-walkLast.x,p.z-walkLast.z));
        walkLast=p;
        if(a>=walkStart+30){
            key(GLFW_KEY_W,false);steps.sort(null);double median=steps.isEmpty()?0:steps.get(steps.size()/2);
            note(String.format(Locale.ROOT,"walking %.2f blocks/s on the ground at cast age %d (median of %d ticks, %s)",median*20,a,steps.size(),AtomicClient.held(mc.player)?"held":"free"));
            walkStart=-1;
        }
    }
    /** The caster's walking speed in each SPEED window (median per tick on the ground) and the lens's FOV multiplier range in each LENS window. */
    private void measure(){
        var p=mc.player.getPos();
        for(int[] w:SPEED){
            if(age==w[0]){speedLast=p;speedSteps.clear();}
            else if(age>w[0]&&age<=w[1]){if(mc.player.isOnGround())speedSteps.add(Math.hypot(p.x-speedLast.x,p.z-speedLast.z));speedLast=p;}
            if(age==w[1]){var sorted=new ArrayList<>(speedSteps);sorted.sort(null);double median=sorted.isEmpty()?0:sorted.get(sorted.size()/2);
                note(String.format(Locale.ROOT,"walking %.2f blocks/s from script tick %d to %d (median of %d ticks)",median*20,w[0],w[1],sorted.size()));}
        }
        for(int[] w:LENS){
            if(age>=w[0]&&age<=w[1]){float f=mc.player.getFovMultiplier();lensMin=Math.min(lensMin,f);lensMax=Math.max(lensMax,f);}
            if(age==w[1]){note(String.format(Locale.ROOT,"lens FOV multiplier %.3f to %.3f from script tick %d to %d",lensMin,lensMax,w[0],w[1]));lensMin=9;lensMax=0;}
        }
    }
    /** The 2.45.0 steps keep the pause menu and the death screen up (the rest of the script closes every screen). */
    private boolean interfaceStep(){return caster&&(age>=3060||ONLY.equals("cooldowns")||ONLY.equals("fresh"))&&(mc.currentScreen instanceof dev.sangwoo.celestialfall.client.ui.BotandPauseScreen||mc.currentScreen instanceof net.minecraft.client.gui.screen.DeathScreen)
        // (2.74.2: the Rokakaka's confirmation stays up for its 사용하고 초기화)
        ||caster&&ONLY.equals("swap")&&mc.currentScreen instanceof dev.sangwoo.celestialfall.client.commerce.CommerceScreen;}
    private void act(String step,boolean down){
        if(step.equals("END")){if(down){note("script end");try{Files.writeString(OUT.resolve("done"),"done");}catch(Exception ignored){}phase=3;age=0;}return;}
        if(step.startsWith("TURN")){if(down){BotandCamera.STATE.yaw=(caster?0:180)+Float.parseFloat(step.substring(4));note("camera turned to "+BotandCamera.STATE.yaw);}return;}
        if(step.equals("RESPAWN")){if(down){note("respawn requested (alive="+mc.player.isAlive()+")");mc.player.requestRespawn();}return;}
        // 2.73.0: leaving the server as the pause menu's 나가기 does (on the next frame, not in the middle of this tick),
        // and dying another way than the reset
        if(step.equals("LEAVE")){if(down){note("leave the server");resumeAt=age;phase=4;age=0;if(ONLY.equals("fresh")){late=true;lateFor=0;dropped.set(0);}mc.send(()->dev.sangwoo.celestialfall.client.title.TitlePortal.leaveMap(mc,true));}return;}
        if(step.equals("KILL")){if(down)command("kill @s");return;}
        // (2.157.0, MP_ONLY=engine) the combat engine's debug view and lag, its rewind off and on, and what the watcher is
        // asked to do (files in OUT: strafe, pguard, evade); "AIM+" keeps the caster's camera on the watcher as its client shows it
        if(step.equals("DEBUG")){if(down)command("botand engine debug on");return;}
        if(step.equals("WNOSTAND")){if(down)command("botand progress stand Watcher none");return;}
        // (2.238.0, MP_ONLY=crimsonskip) the watcher given a stand by its name, and asked for a key of its own (the file OUT/wk)
        if(step.startsWith("WSTAND:")){if(down)command("botand progress stand Watcher "+step.substring(7));return;}
        // (2.239.0, MP_ONLY=crimsonepitaph) the watcher thrown out of the game
        if(step.equals("WKICK")){if(down)command("kick Watcher");return;}
        if(step.startsWith("WK:")){if(down){try{Files.writeString(OUT.resolve("wk"),step.substring(3)+" "+age+"\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND);}catch(Exception e){fail(e);}note("the watcher asked for its "+step.substring(3));}return;}
        // (2.242.0, MP_ONLY=crimsoncounters) an attack once with no T, once met by it, and what came of it
        if(step.startsWith("TRY:")||step.startsWith("MEET:")){if(down)meet(step,step.startsWith("TRY:"));return;}
        if(step.startsWith("CASE:")){if(down)told(step.substring(5));return;}
        if(step.equals("LAG")){if(down)command("botand engine lag Caster 300");return;}
        if(step.equals("WLAG")){if(down)command("botand engine lag Watcher 300");return;}
        if(step.equals("LAGOFF")){if(down)command("botand engine lag @a 0");return;}
        if(step.equals("REWINDOFF")||step.equals("REWINDON")){if(down)command("botand engine rewind "+(step.equals("REWINDON")?"on":"off"));return;}
        if(step.startsWith("AIM")){if(down){engineAim=step.endsWith("+");note("aim "+(engineAim?"on the watcher":"off"));if(!engineAim)face();}return;}
        if(step.startsWith("STRAFE")||step.startsWith("PGUARD")||step.startsWith("EVADE")){if(down){String file=step.replaceAll("[+-]$","").toLowerCase(Locale.ROOT);
            try{if(step.endsWith("+"))Files.writeString(OUT.resolve(file),file);else Files.deleteIfExists(OUT.resolve(file));}catch(Exception e){fail(e);}
            note("watcher's "+file+(step.endsWith("+")?" asked for":" stopped"));}return;}
        // (2.109.0, MP_ONLY=glow) the cooldowns off or on for the caster; the watcher asked to strike as the caster's glow begins (the file OUT/jab)
        // (2.110.0, MP_ONLY=vanilla) the watcher's vanilla mode on or off, as it would type it (the caster's operator rights)
        if(step.equals("WVANILLA")){if(down)command("execute as Watcher run botand vanilla");return;}
        // (2.138.0) a wall three wide and three high, three blocks before the caster the way they look, and gone again.
        // (2.138.1) The caster is first stood on the middle of their block, looking south, so the wall is square to
        // them, and it is taken away where it was put (the caster has moved since). "PANE+": a row of glass panes two
        // blocks before them (the thinnest wall). "POST+": the caster stood 0.1 from their block's east edge and a
        // pillar one block wide in the next column three blocks on: the middle of their body passes it by 0.1, their
        // side would cut 0.2 into its corner.
        if(step.equals("WALL+")||step.equals("PANE+")||step.equals("POST+")){if(down){
            var q=mc.player;int bx=net.minecraft.util.math.MathHelper.floor(q.getX()),by=net.minecraft.util.math.MathHelper.floor(q.getY()+.01),bz=net.minecraft.util.math.MathHelper.floor(q.getZ());
            boolean post=step.startsWith("POST"),pane=step.startsWith("PANE");int n=pane?2:3;
            command(String.format(Locale.ROOT,"tp Caster %.2f %.2f %.2f 0 0",bx+(post?.9:.5),q.getY(),bz+.5));
            wallPut=post?new int[]{bx+1,by,bz+n,bx+1,by+2,bz+n}:new int[]{bx-1,by,bz+n,bx+1,by+2,bz+n};
            command(String.format(Locale.ROOT,"fill %d %d %d %d %d %d %s",wallPut[0],wallPut[1],wallPut[2],wallPut[3],wallPut[4],wallPut[5],pane?"minecraft:glass_pane":"minecraft:stone"));}return;}
        // (2.212.0, MP_ONLY=stoneg) a wall five wide and four high six blocks before the caster, stood on the middle of
        // its block looking south: what Stone Free's beatdown sews the watcher to ("WALL-" takes it away)
        if(step.equals("BACKWALL+")){if(down){
            var q=mc.player;int bx=net.minecraft.util.math.MathHelper.floor(q.getX()),by=net.minecraft.util.math.MathHelper.floor(q.getY()+.01),bz=net.minecraft.util.math.MathHelper.floor(q.getZ());
            command(String.format(Locale.ROOT,"tp Caster %.2f %.2f %.2f 0 0",bx+.5,q.getY(),bz+.5));
            wallPut=new int[]{bx-2,by,bz+6,bx+2,by+3,bz+6};
            command(String.format(Locale.ROOT,"fill %d %d %d %d %d %d minecraft:stone",wallPut[0],wallPut[1],wallPut[2],wallPut[3],wallPut[4],wallPut[5]));}return;}
        if(step.equals("WALL-")||step.equals("PANE-")||step.equals("POST-")){if(down&&wallPut!=null){command(String.format(Locale.ROOT,"fill %d %d %d %d %d %d minecraft:air",wallPut[0],wallPut[1],wallPut[2],wallPut[3],wallPut[4],wallPut[5]));wallPut=null;}return;}
        // (2.139.0) X Chara's H asked of the server as a client of old would ask it (the key itself is no longer theirs)
        if(step.equals("HRAW")){if(down){var b=net.fabricmc.fabric.api.networking.v1.PacketByteBufs.create();b.writeByte(dev.sangwoo.celestialfall.xchara.XCharaRules.H);
            boolean hack=dev.sangwoo.celestialfall.client.xchara.HackMode.on(mc.player);if(hack){b.writeDouble(mc.player.getX());b.writeDouble(mc.player.getY());b.writeDouble(mc.player.getZ()+6);}
            net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(dev.sangwoo.celestialfall.xchara.XCharaUltimate.INPUT,b);note("H's press sent to the server all the same (hack "+hack+")");}return;}
        if(step.equals("NOCDON")||step.equals("NOCDOFF")){if(down)command("botand nocooldown "+(step.equals("NOCDON")?"on":"off"));return;}
        // (2.179.0) the watcher's evasive as Crazy Diamond's rush holds it (the file OUT/beatevade: diamondBeatWatch)
        if(step.equals("BEATEVADE+")||step.equals("BEATEVADE-")){if(down){try{if(step.endsWith("+"))Files.writeString(OUT.resolve("beatevade"),"beatevade");else Files.deleteIfExists(OUT.resolve("beatevade"));}catch(Exception e){note("ERROR "+e);}note(step.endsWith("+")?"the watcher asked to evade as the rush holds it":"the watcher asked to evade no more");}return;}
        if(step.equals("JAB+")||step.equals("JAB-")){if(down){try{if(step.equals("JAB+"))Files.writeString(OUT.resolve("jab"),"jab");else Files.deleteIfExists(OUT.resolve("jab"));}catch(Exception e){note("ERROR "+e);}note(step.equals("JAB+")?"the watcher asked to strike as the glow begins":"the watcher asked to strike no more");}return;}
        if(step.equals("SLAIN")){if(down)command("damage @s 1000 minecraft:player_attack by Watcher");return;}
        if(step.equals("DUMMY")){if(down){note("command botand dummy atomic 30");mc.player.networkHandler.sendChatCommand("botand dummy atomic 30");}return;}
        if(step.equals("STAND")){if(down){note("command botand progress stand @s star_platinum");mc.player.networkHandler.sendChatCommand("botand progress stand @s star_platinum");}return;}
        // 2.74.2: the caster takes Kageno; a Rokakaka in its main hand, eaten as a left click with it asks and as the
        // confirmation's 사용하고 초기화 is pressed
        if(step.equals("STANDK")){if(down)command("botand progress stand @s kageno");return;}
        // 2.77.0: the caster takes Lee So-sang (MP_ONLY=isosang)
        if(step.equals("ISOSANG")){if(down)command("botand progress stand @s isosang");return;}
        // (2.113.0) the caster's H gauge full (H needs it), and the caster's cooldowns off
        if(step.equals("GAUGE")){if(down)command("botand gauge @s");return;}
        if(step.equals("WGAUGE")){if(down)command("botand gauge Watcher");return;}
        if(step.equals("NOCOOL")){if(down)command("botand nocooldown on @s");return;}
        if(step.equals("WNOCOOL")){if(down)command("botand nocooldown on Watcher");return;}
        // 2.112.0: the caster takes X Chara (MP_ONLY=xchara)
        if(step.equals("XCHARA")){if(down)command("botand progress stand @s x_chara");return;}
        // (2.147.0) the caster takes Gold Experience (MP_ONLY=goldrush)
        if(step.equals("GOLD")){if(down)command("botand progress stand @s gold_experience");return;}
        // (2.199.0) the caster takes Stone Free (MP_ONLY=stonerush; 2.200.0 stonepunch)
        if(step.equals("STONE")){if(down)command("botand progress stand @s stone_free");return;}
        // (2.235.0) the caster takes King Crimson (MP_ONLY=crimsonr), is turned south where it stands, as its camera is; the
        // watcher left with 15 of its 350
        if(step.equals("CRIMSON")){if(down)command("botand progress stand @s king_crimson");return;}
        // (in front of the watcher where they are held, on a formation's sword: the caster goes there)
        if(step.startsWith("BEFORE")){if(down){String c="execute as Watcher at @s rotated ~ 0 run tp Caster ^ ^ ^"+step.substring(6)+" facing entity Watcher feet";note("command "+c);mc.player.networkHandler.sendChatCommand(c);}return;}
        if(step.equals("SOUTH")){if(down){command("execute as Caster at @s run tp @s ~ ~ ~ 0 0");face();}return;}
        if(step.equals("WLOW")){if(down)command("damage Watcher 335 minecraft:generic");return;}
        // (2.170.0) the caster takes Crazy Diamond (MP_ONLY=diamondrush)
        if(step.equals("DIAMOND")){if(down)command("botand progress stand @s crazy_diamond");return;}
        // (2.156.0, MP_ONLY=standskin) the operator's stand skin and figure commands
        if(step.equals("SKINALL")){if(down)command("botand skin @a");return;}
        if(step.equals("SKINALLHQ")){if(down)command("botand skin @a hq");return;}
        if(step.equals("SKINWATCHER")){if(down)command("botand skin Watcher hq");return;}
        if(step.equals("SKINHQ")){if(down)command("botand skin @s hq");return;}
        if(step.equals("WORIG")){if(down)command("botand skin Watcher original");return;}
        if(step.equals("WGOLD")){if(down)command("botand progress stand Watcher gold_experience");return;}
        if(step.equals("FIGHQ")){if(down)command("botand gold hero hq");return;}
        if(step.equals("SKINCLASSIC")){if(down)command("botand skin @s classic");return;}
        if(step.equals("FIGCLASSIC")){if(down)command("botand gold hero classic");return;}
        if(step.equals("FIGIDLE")){if(down)command("botand gold idle original");return;}
        if(step.equals("FIGCLEAR")){if(down)command("botand gold clear");return;}
        // (2.164.0) Star Platinum's skin ("classic" since 2.166.0, "SKINCLASSIC" as Gold Experience's; "hq" for everyone
        // refused while the caster's Star Platinum has no such skin), the figure in it and cleared
        if(step.equals("FIGSPCLASSIC")){if(down)command("botand platinum hero classic");return;}
        if(step.equals("FIGPCLEAR")){if(down)command("botand platinum clear");return;}
        // (2.143.0) the test samurai
        if(step.equals("SAMURAI")){if(down)command("botand progress stand @s samurai");return;}
        // (2.160.0, MP_ONLY=kgskills) the caster back to Kageno after the samurai (the block runs again with lag)
        if(step.equals("KAGENOME")){if(down)command("botand progress stand @s kageno");return;}
        if(step.startsWith("PITCH")){if(down){casterPitch=Float.parseFloat(step.substring(5));note("caster's camera pitch "+casterPitch);}return;}
        // (2.133.0) X Chara's terrain delete aimed (ErasePress.aimAt): at the watcher's feet as this client has them
        // ("EAIMW"), 14 blocks to the caster's right of the way to the watcher ("EAIMS"), or at the middle of the screen again ("EAIM-")
        if(step.equals("EAIMW")||step.equals("EAIMS")||step.equals("EAIM-")){if(down){
            var w=mc.world.getPlayers().stream().filter(q->q!=mc.player).findFirst().orElse(null);
            net.minecraft.util.math.Vec3d at=null;
            if(w!=null&&step.equals("EAIMW"))at=w.getPos();
            else if(w!=null&&step.equals("EAIMS")){var d=w.getPos().subtract(mc.player.getPos()).multiply(1,0,1).normalize();at=mc.player.getPos().add(-d.z*14,0,d.x*14);}
            dev.sangwoo.celestialfall.client.xchara.ErasePress.aimAt=at;
            note("terrain delete aimed at "+(at==null?"the middle of the screen":at.toString()));}return;}
        // 2.93.0: Lee So-sang's Z: the camera onto a sword of the caster's formation ("ZAIMdeg"), and Z pressed where it looks
        if(step.startsWith("ZAIM")){if(down){var mids=dev.sangwoo.celestialfall.client.isosang.SwordStep.middles();int k=pickSword(Float.parseFloat(step.substring(4)));
            if(k<0||mids==null)note("ERROR no sword to aim at");
            else{float[] a=aimAt(mids[k]);BotandCamera.STATE.yaw=a[0];BotandCamera.STATE.pitch=a[1];
                note(String.format(Locale.ROOT,"aim at sword %d (on %d), %.1f blocks off (camera yaw %.1f pitch %.1f)",k,dev.sangwoo.celestialfall.client.isosang.SwordStep.perchNow(),Math.hypot(mids[k].x-mc.player.getX(),mids[k].z-mc.player.getZ()),a[0],a[1]));}}return;}
        // (2.95.0) Lee So-sang's H basic attack: the camera onto the watcher's chest ("VAIM") or onto the ground "VGROUNDdeg"
        // (deg degrees clockwise of where the camera looks, 10 blocks from the caster), and the attack where it looks ("VM1":
        // not turned back to the script's way first, as other keys are)
        if(step.equals("VAIM")||step.startsWith("VGROUND")){if(down){
            net.minecraft.util.math.Vec3d to;
            if(step.equals("VAIM")){var w=mc.world.getPlayers().stream().filter(q->q!=mc.player).findFirst().orElse(null);if(w==null){note("ERROR no watcher to aim at");return;}to=w.getPos().add(0,w.getHeight()*.55,0);}
            else{var f=net.minecraft.util.math.Vec3d.fromPolar(0,BotandCamera.STATE.yaw+Float.parseFloat(step.substring(7)));var at=mc.player.getPos().add(f.multiply(10));
                to=new net.minecraft.util.math.Vec3d(at.x,mc.world.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING,(int)Math.floor(at.x),(int)Math.floor(at.z))+.05,at.z);}
            float[] a=aimAt(to);BotandCamera.STATE.yaw=a[0];BotandCamera.STATE.pitch=a[1];
            note(String.format(Locale.ROOT,"camera onto %s (%.2f %.2f %.2f), yaw %.1f pitch %.1f",step.equals("VAIM")?"the watcher":"the ground",to.x,to.y,to.z,a[0],a[1]));}return;}
        if(step.equals("VM1")){if(down){var aim=dev.sangwoo.celestialfall.client.isosang.IsosangClient.aimNow(mc);
                note(aim==null?"press the attack: no volley aim (off the sword)":String.format(Locale.ROOT,"press the attack: its crosshair picks %s at %.2f %.2f %.2f",aim.target()<0?"no one":mc.world.getEntityById(aim.target())==mc.player?"me":mc.world.getEntityById(aim.target()) instanceof net.minecraft.entity.player.PlayerEntity q?q.getGameProfile().getName():"entity "+aim.target(),aim.point().x,aim.point().y,aim.point().z));
                attack(true);}else attack(false);return;}
        // (2.96.0) Lee So-sang's T where the camera looks ("VT": not turned back to the script's way first), its crosshair's pick logged
        if(step.equals("VT")){if(down){var aim=dev.sangwoo.celestialfall.client.isosang.IsosangClient.lungeAimNow(mc);
                note(aim==null?"press T: no aim (off the sword)":String.format(Locale.ROOT,"press T: its crosshair picks %s at %.2f %.2f %.2f",aim.target()<0?"no one":mc.world.getEntityById(aim.target())==mc.player?"me":mc.world.getEntityById(aim.target()) instanceof net.minecraft.entity.player.PlayerEntity q?q.getGameProfile().getName():"entity "+aim.target(),aim.point().x,aim.point().y,aim.point().z));
                key(GLFW_KEY_T,true);}else key(GLFW_KEY_T,false);return;}
        // (2.97.0) Lee So-sang's Y where the camera looks ("VY"), its crosshair's pick logged
        if(step.equals("VY")){if(down){var aim=dev.sangwoo.celestialfall.client.isosang.IsosangClient.cageAimNow(mc);
                note(aim==null?"press Y: no aim (off the sword)":String.format(Locale.ROOT,"press Y: its crosshair picks %s at %.2f %.2f %.2f",aim.target()<0?"no one":mc.world.getEntityById(aim.target())==mc.player?"me":mc.world.getEntityById(aim.target()) instanceof net.minecraft.entity.player.PlayerEntity q?q.getGameProfile().getName():"entity "+aim.target(),aim.point().x,aim.point().y,aim.point().z));
                key(GLFW_KEY_Y,true);}else key(GLFW_KEY_Y,false);return;}
        if(step.equals("Z")){if(down){note(String.format(Locale.ROOT,"press Z: it aims at sword %d (on %d, Z left %d)",dev.sangwoo.celestialfall.client.isosang.SwordStep.aimedForFilm(),dev.sangwoo.celestialfall.client.isosang.SwordStep.perchNow(),
                dev.sangwoo.celestialfall.client.isosang.IsosangClient.zState(mc.player.getUuid()).left(mc.world.getTime())));key(GLFW_KEY_Z,true);}else key(GLFW_KEY_Z,false);return;}
        // (2.151.0) a diamond sword in the caster's main hand, or nothing; harm from no one; the watcher asked to strike at the caster (the file OUT/strike)
        if(step.equals("SWORD")){if(down)command("item replace entity @s weapon.mainhand with minecraft:diamond_sword");return;}
        if(step.equals("EMPTY")){if(down)command("item replace entity @s weapon.mainhand with minecraft:air");return;}
        if(step.equals("CPAIN")){if(down)command("damage Caster 2 minecraft:generic");return;}
        // (2.152.0) the caster 4 blocks to the side of its tree (out of the watcher's way) and the watcher 2.2 blocks before it, facing it
        if(step.equals("TREEFRONT")){if(down){var t=dev.sangwoo.celestialfall.client.stand.GoldTree.of(mc.player.getUuid());
            if(t==null||t.spot==null){note("ERROR no tree to stand before");return;}
            command(String.format(Locale.ROOT,"tp Caster %.2f %.2f %.2f 0 12",t.spot.x+4,t.spot.y,t.spot.z));
            command(String.format(Locale.ROOT,"tp Watcher %.2f %.2f %.2f 180 12",t.spot.x,t.spot.y,t.spot.z+2.2));}return;}
        if(step.equals("STRIKE+")||step.equals("STRIKE-")){if(down){try{if(step.equals("STRIKE+"))Files.writeString(OUT.resolve("strike"),"strike");else Files.deleteIfExists(OUT.resolve("strike"));}catch(Exception e){note("ERROR "+e);}note(step.equals("STRIKE+")?"the watcher asked to strike at the caster":"the watcher asked to strike no more");}return;}
        if(step.equals("FRUIT")){if(down)command("item replace entity @s weapon.mainhand with celestialfall:rokakaka");return;}
        if(step.equals("EAT")){if(down){note("left click with "+mc.player.getMainHandStack().getItem()+" (the Rokakaka's ask)");dev.sangwoo.celestialfall.client.commerce.CommerceClient.clickFruit();}return;}
        if(step.equals("CONFIRM")){if(down){
            if(!(mc.currentScreen instanceof dev.sangwoo.celestialfall.client.commerce.CommerceScreen cs)||!cs.confirmation){note("ERROR no Rokakaka confirmation up ("+(mc.currentScreen==null?"no screen":mc.currentScreen.getClass().getSimpleName())+")");return;}
            for(var c:cs.children())if(c instanceof net.minecraft.client.gui.widget.PressableWidget b&&b.getMessage().getString().equals("사용하고 초기화")){note("press 사용하고 초기화 (active "+b.active+")");b.onPress();return;}
            note("ERROR no 사용하고 초기화 on the confirmation");}return;}
        // 2.59.0: the watcher back 2.5 blocks in front of the caster, facing it, for the heavy punch
        // 2.60.0: the watcher takes Kageno (its skills, refused while the Star Finger has it incapacitated)
        if(step.equals("KAGENO")){if(down){String c="botand progress stand Watcher kageno";note("command "+c);mc.player.networkHandler.sendChatCommand(c);}return;}
        // 2.75.0: the watcher given Star Platinum and the awakening (MP_ONLY=resist)
        if(step.equals("WSTAR")){if(down)command("botand progress stand Watcher star_platinum");return;}
        if(step.equals("WAWAKEN")){if(down)command("botand progress awaken Watcher");return;}
        // (2.68.0: "DISTn", n blocks in front: the time stop's 20 blocks)
        if(step.equals("HOME")||step.equals("FAR")||step.equals("AWAY")||step.startsWith("DIST")){if(down){String c="execute as Caster at @s rotated ~ 0 run tp Watcher ^ ^ ^"+(step.equals("FAR")?"4.5":step.equals("AWAY")?"8":step.startsWith("DIST")?step.substring(4):"2.5")+" facing entity Caster feet";note("command "+c);mc.player.networkHandler.sendChatCommand(c);}return;}
        // (2.240.0, MP_ONLY=crimsonepitaph) "BACKn": the watcher n blocks before the caster, its back to it
        if(step.startsWith("BACK")&&Character.isDigit(step.charAt(4))){if(down)command("execute as Caster at @s rotated ~ 0 run tp Watcher ^ ^ ^"+step.substring(4)+" 0 0");return;}
        // (2.101.0) "WPOSf/r": the watcher f blocks ahead of the caster and r to its right, facing it
        if(step.startsWith("WPOS")){if(down){String[] v=step.substring(4).split("/");String c="execute as Caster at @s rotated ~ 0 run tp Watcher ^"+(-Double.parseDouble(v[1]))+" ^ ^"+v[0]+" facing entity Caster feet";note("command "+c);mc.player.networkHandler.sendChatCommand(c);}return;}
        // 2.68.0: the watcher's walk asked for (the file OUT/walk), as its guard is
        if(step.startsWith("WALK")){if(down){try{if(step.endsWith("+"))Files.writeString(OUT.resolve("walk"),"walk");else Files.deleteIfExists(OUT.resolve("walk"));}catch(Exception e){fail(e);}note("watcher's walk "+(step.endsWith("+")?"asked for":"stopped"));}return;}
        // 2.64.0: the watcher at full health, or brought down to a quarter of it; its guard asked for
        // (2.94.0) the caster struck by the watcher (a blow from someone: Lee So-sang's H's dodge keeps the first from it)
        if(step.equals("CHURT")){if(down)command("damage Caster 120 minecraft:generic");return;}
        // (2.202.0, MP_ONLY=stoney) the caster at full health; the watcher asked to press its own Q (the file OUT/wq, read once)
        if(step.equals("CHEAL")){if(down)command("effect give Caster minecraft:instant_health 1 20 true");return;}
        if(step.equals("WQ")){if(down){try{Files.writeString(OUT.resolve("wq"),"q"+age);}catch(Exception e){note("ERROR "+e);}note("the watcher asked to press its Q");}return;}
        // (2.205.0, MP_ONLY=stonesever) the watcher takes Stone Free; asked to tap its own T at the caster (the file OUT/wt)
        // and to press its own evasive C (the file OUT/wc), each read once
        if(step.equals("WSTONE")){if(down)command("botand progress stand Watcher stone_free");return;}
        // (2.210.0, MP_ONLY=stonelasso, stonemobius) the lasso by its OP command
        if(step.equals("LASSO")){if(down)command("botand lasso");return;}
        if(step.equals("WT")||step.equals("WC")){if(down){try{Files.writeString(OUT.resolve(step.equals("WT")?"wt":"wc"),"k"+age);}catch(Exception e){note("ERROR "+e);}note("the watcher asked to press its "+step.substring(1));}return;}
        // (2.241.0, MP_ONLY=crimsonheavy) an arrow shot at the caster from ten blocks before it, where it was turned ("SOUTH")
        if(step.equals("ARROW")){if(down)command("execute as Caster at @s rotated 0 0 run summon minecraft:arrow ^ ^1.3 ^10 {Motion:[0.0d,0.06d,-2.4d],damage:3.0d}");return;}
        if(step.equals("HITME")){if(down)command("damage Caster 4 minecraft:player_attack by Watcher");return;}
        // (2.148.0) a blow of 4 on the watcher by the caster, and the watcher asked to walk its soul (the file OUT/soul)
        if(step.equals("WHIT")){if(down)command("damage Watcher 4 minecraft:player_attack by Caster");return;}
        if(step.equals("SOUL+")||step.equals("SOUL-")){if(down){try{if(step.equals("SOUL+"))Files.writeString(OUT.resolve("soul"),"soul");else Files.deleteIfExists(OUT.resolve("soul"));}catch(Exception e){note("ERROR "+e);}note(step.equals("SOUL+")?"the watcher asked to walk its soul":"the watcher asked to walk no more");}return;}
        if(step.equals("HEAL")||step.equals("HURT")){if(down){String c=step.equals("HEAL")?"effect give Watcher minecraft:instant_health 1 20 true":"damage Watcher 150 minecraft:generic";note("command "+c);mc.player.networkHandler.sendChatCommand(c);}return;}
        // 2.70.0: the stand arrow's steps (ARROW_SCRIPT)
        if(step.equals("NOSTAND")){if(down)command("botand progress stand @s none");return;}
        // 2.72.0: the awakening (Star Platinum's time stop is the awakened's), by the operator's command
        if(step.equals("AWAKEN")||step.equals("UNAWAKEN")){if(down)command("botand progress awaken @s"+(step.equals("AWAKEN")?"":" off"));return;}
        if(step.equals("ARROWS")){if(down)command("item replace entity @s weapon.mainhand with celestialfall:stand_arrow 2");return;}
        if(step.equals("USE")){if(down){note("use the item in the main hand ("+mc.player.getMainHandStack().getItem()+")");mc.interactionManager.interactItem(mc.player,net.minecraft.util.Hand.MAIN_HAND);}return;}
        // 2.74.1: the gacha, its next pull made an SSR by the operator's count, asked as the screen's 1회 does
        if(step.equals("PITY")){if(down)command("botand gacha set @s 99 0");return;}
        if(step.equals("PULL")){if(down){note("gacha: one pull asked");dev.sangwoo.celestialfall.client.gacha.GachaClient.request(1);}return;}
        if(step.equals("PULLED")){if(down)note("gacha answered: \""+dev.sangwoo.celestialfall.client.gacha.GachaClient.notice+"\", own stand "+stand(mc.player));return;}
        if(step.equals("RIGSTAR")||step.equals("RIGDIE")){if(down){try{Files.writeString(OUT.resolve("rig"),step.equals("RIGDIE")?"death":"star_platinum");}catch(Exception e){fail(e);}note("next arrow asked to "+(step.equals("RIGDIE")?"kill":"awaken Star Platinum"));}return;}
        // 2.69.0: the boss's steps (BOSS_SCRIPT)
        if(step.equals("WLOW")){if(down)command("damage Watcher 120 minecraft:generic");return;}
        if(step.equals("BOSSHERE")){if(down)command("execute at Caster rotated 90 0 positioned ^ ^ ^3 rotated 270 0 run botand boss "+(ONLY.equals("xcharaboss")?"xchara":"jotaro")+" spawn here");return;}
        if(step.equals("HITBOSS")){
            // the camera (and so the punch) on him, then the attack for a tick
            if(down){var b=boss();if(b==null){note("ERROR no boss to strike");return;}
                var v=b.getPos().add(0,1,0).subtract(mc.player.getEyePos());BotandCamera.STATE.yaw=(float)Math.toDegrees(Math.atan2(-v.x,v.z));BotandCamera.STATE.pitch=(float)-Math.toDegrees(Math.atan2(v.y,v.horizontalLength()));
                note(String.format(Locale.ROOT,"strike the boss %.1f blocks away (camera yaw %.0f)",b.distanceTo(mc.player),BotandCamera.STATE.yaw));attack(true);}
            else attack(false);
            return;}
        if(step.startsWith("BOSSDMG")){if(down){var b=boss();if(b==null)note("ERROR no boss");else command("damage "+b.getUuid()+" "+step.substring(7)+" minecraft:generic");}return;}
        if(step.equals("BOSSKILL")){if(down){var b=boss();if(b==null)note("ERROR no boss");else command("damage "+b.getUuid()+" 9999 minecraft:out_of_world by Caster");}return;}
        if(step.equals("OPENBOX")){if(down){try{Files.writeString(OUT.resolve("openbox"),"open");}catch(Exception e){fail(e);}note("the watcher is to open a box");}return;}
        if(step.equals("FLEE")){if(down){command("execute at Caster run tp Watcher ~42 ~ ~2");command("execute at Caster run tp Caster ~40 ~ ~");}return;}
        if(step.equals("RETURN")){if(down){var b=boss();if(b==null)note("ERROR no boss");else{command("execute at "+b.getUuid()+" run tp Caster ~ ~ ~6");command("execute at "+b.getUuid()+" run tp Watcher ~2 ~ ~7");}}return;}
        if(step.startsWith("GUARD")){if(down){try{if(step.endsWith("+"))Files.writeString(OUT.resolve("guard"),"guard");else Files.deleteIfExists(OUT.resolve("guard"));}catch(Exception e){fail(e);}note("watcher's guard "+(step.endsWith("+")?"asked for":"let down"));}return;}
        // (2.107.0, MP_ONLY=death) the right button held and the mouse moved 30 pixels a tick for 20 ticks, then let go
        // (deathWatch moves it), and the wheel turned down twice, all through Minecraft's own mouse handlers
        if(step.equals("DRAG")){if(down){dragAt=age;dragFrom=BotandCamera.STATE.yaw;mouseButton(GLFW_MOUSE_BUTTON_RIGHT,true);
            note(String.format(Locale.ROOT,"right button down (cursor %s), camera yaw %.1f",mc.mouse.isCursorLocked()?"captured":"free",dragFrom));}return;}
        if(step.equals("WHEELOUT")){if(down){double zoom=BotandCamera.STATE.targetDistance;
            try{var m=mouse("onMouseScroll","method_1598",long.class,double.class,double.class);for(int i=0;i<2;i++)m.invoke(mc.mouse,mc.getWindow().getHandle(),0d,-1d);}catch(ReflectiveOperationException e){fail(e);}
            note(String.format(Locale.ROOT,"wheel down twice: the camera's zoom %.2f -> %.2f, slot %d",zoom,BotandCamera.STATE.targetDistance,mc.player.getInventory().selectedSlot));}return;}
        // (2.159.0) Q only while the stand is in and this client knows its stand is Star Platinum, not twice within a second
        // (the sixth MP_ONLY=spskills: the server slow to come to the stand's command, Q pressed while this client still
        // took its player for Kageno, the stand never out and nothing of the script tried)
        if(step.equals("QOUT")){
            if(down){
                var h=(dev.sangwoo.celestialfall.stand.StandHolder)mc.player;String stand=dev.sangwoo.celestialfall.client.ProgressClient.profile.stand();
                if(h.botand$isStandOut())note("stand out already");
                // (2.160.0) Gold Experience's stand comes out by Q too (MP_ONLY=goskills)
                else if(!"star_platinum".equals(stand)&&!"gold_experience".equals(stand))note("no Q yet: the stand here "+stand);
                else if(age-qoutAt<20)note("no Q again so soon");
                else{qoutAt=age;note("press Q: the stand in");key(GLFW_KEY_Q,true);}
            }else key(GLFW_KEY_Q,false);
            return;
        }
        String k=step.replaceAll("[+-]$","");boolean press=step.endsWith("+")||!step.endsWith("-")&&down;
        if(down&&press&&!k.equals("W")&&!(ONLY.equals("crimsony")&&dev.sangwoo.celestialfall.client.stand.CrimsonClone.localAway()))face();
        if(down||!step.endsWith("+"))note((press?"press ":"release ")+k);
        switch(k){
            case "M1"->attack(press);
            case "F"->key(GLFW_KEY_F,press);
            case "E"->key(GLFW_KEY_E,press);case "R"->key(GLFW_KEY_R,press);case "T"->key(GLFW_KEY_T,press);case "Y"->key(GLFW_KEY_Y,press);case "Z"->key(GLFW_KEY_Z,press);
            case "Q"->key(GLFW_KEY_Q,press);case "G"->key(GLFW_KEY_G,press);case "H"->key(GLFW_KEY_H,press);case "P"->key(GLFW_KEY_P,press);
            case "W"->key(GLFW_KEY_W,press);case "C"->key(GLFW_KEY_C,press);case "S"->key(GLFW_KEY_S,press);
            case "TAB"->key(GLFW_KEY_TAB,press);case "ESC"->key(GLFW_KEY_ESCAPE,press);case "ENTER"->key(GLFW_KEY_ENTER,press);
            case "2"->key(GLFW_KEY_2,press);
            default->note("ERROR unknown step "+step);
        }
    }
    /** (2.159.0) When QOUT last pressed Q (the script's age). */
    private long qoutAt=-1000;
    private final java.util.Map<java.util.UUID,String> dhSeen=new java.util.HashMap<>();private boolean dhListening;private float dhShake;private double dhGround=Double.NaN;private long dhpguardSeen=Long.MIN_VALUE;private int dhpguardUntil;private long dhEvadeSeen=Long.MIN_VALUE;private int dhEvadeUntil;private long dhStalled=Long.MIN_VALUE;
    /**
     * Crazy Diamond's H as this client has it (2.182.0, MP_ONLY=diamondh): each player's smash as drawn here as it
     * changes (whom its blow reached, threw and the mending slammed, stopped short, lost, its sounds heard), with the
     * caster's prediction's counters; this client's own height over where it last stood and how far its body leans,
     * every other tick while a smash holds it; each of its sounds as it starts here (how loud, how far); the camera's
     * shake as it starts. The watcher raises a perfect guard ("PGUARD+") as the caster's smash drawn here is 0.3 s in,
     * three ticks before the ground breaks (its window is the 5 ticks after the guard goes up: the first check pressed at
     * 0.2 s, the guard up on the server 5 ticks before the blow and not taken perfectly, as R's first check was).
     */
    private void diamondBreakWatch(){
        if(!dhListening&&mc.getSoundManager()!=null){dhListening=true;mc.getSoundManager().registerListener((sound,set)->{
            String id=sound.getId().getPath();if(!id.startsWith("crazy_diamond_break"))return;
            note(String.format(Locale.ROOT,"sound %s heard (volume %.2f, %.1f blocks off)",id,sound.getVolume(),Math.sqrt(mc.player.squaredDistanceTo(sound.getX(),sound.getY(),sound.getZ()))));});}
        long now=mc.world.getTime();
        for(var p:mc.world.getPlayers()){
            String d=dev.sangwoo.celestialfall.client.stand.DiamondBreak.describe(p.getUuid(),0);if(d==null)continue;
            String shape=d.substring(d.indexOf(',')+1);
            if(!shape.equals(dhSeen.put(p.getUuid(),shape)))note(String.format(Locale.ROOT,"%s H (age,reached,lifted,slammed,stopped,lost,sounds,freed): %s, ready in %d%s",p==mc.player?"my":name(p.getUuid())+"'s",d,
                dev.sangwoo.celestialfall.client.stand.DiamondBreak.ready(p.getUuid())-now,p==mc.player?", "+dev.sangwoo.celestialfall.client.stand.DiamondBreak.predictedDescribe(p.getUuid()):""));
        }
        float lean=dev.sangwoo.celestialfall.client.stand.DiamondBreak.leanOf(mc.player.getId(),0);
        if(Float.isNaN(lean)){if(mc.player.isOnGround())dhGround=mc.player.getY();}
        else if(age%2==0||STALL)note(String.format(Locale.ROOT,"me in it: %.2f up from where I stood, leaning %.1f, on the ground %s, falling %.2f",mc.player.getY()-(Double.isNaN(dhGround)?mc.player.getY():dhGround),lean,mc.player.isOnGround(),mc.player.getVelocity().y));
        float shake=dev.sangwoo.celestialfall.client.stand.DiamondBreak.shake(0);
        if(shake>0&&dhShake<=0)note(String.format(Locale.ROOT,"camera shake from it %.2f",shake));
        dhShake=shake;
        if(caster)return;
        var c=mc.world.getPlayers().stream().filter(q->q!=mc.player).findFirst().orElse(null);
        // (2.182.0, MP_STALL) a frame stalled as the mending's slam brings this body down, under 2 blocks up: the server's
        // copy of it lands from this client's last report and the slam's 12 tells its velocity while this client is still
        // in the air (the float of the first check, on a slow software-rendered client); once a smash
        if(STALL&&c!=null){var cs=dev.sangwoo.celestialfall.client.stand.DiamondBreak.of(c.getUuid());double up=Double.isNaN(dhGround)?0:mc.player.getY()-dhGround;
            if(cs!=null&&cs.start!=dhStalled&&!mc.player.isOnGround()&&mc.player.getVelocity().y<-1.2&&up>.3&&up<2.04){dhStalled=cs.start;
                note(String.format(Locale.ROOT,"stall 400 ms at %.2f up, falling %.2f (the caster's smash from server tick %d)",up,mc.player.getVelocity().y,cs.start));
                try{Thread.sleep(400);}catch(InterruptedException e){Thread.currentThread().interrupt();}}}
        if(Files.exists(OUT.resolve("pguard"))&&c!=null){var cs=dev.sangwoo.celestialfall.client.stand.DiamondBreak.of(c.getUuid());
            if(cs!=null&&cs.start!=dhpguardSeen&&dhpguardUntil==0&&cs.age(0)>=.3f&&cs.age(0)<.45f){dhpguardSeen=cs.start;face();key(GLFW_KEY_F,true);dhpguardUntil=age+14;
                note(String.format(Locale.ROOT,"press F (a perfect guard): the caster's smash from server tick %d, %.2f s in here",cs.start,cs.age(0)));}}
        if(dhpguardUntil>0&&age>=dhpguardUntil){key(GLFW_KEY_F,false);dhpguardUntil=0;note("release F");}
        // (2.183.0) the evasive out of the hang: the dash key as the caster's smash drawn here is 1.5 s in and this client
        // hangs in it ("EVADE+": OUT/evade): let go of, falling where it hangs, its fall spared, not slammed
        if(Files.exists(OUT.resolve("evade"))&&c!=null){var cs=dev.sangwoo.celestialfall.client.stand.DiamondBreak.of(c.getUuid());
            if(cs!=null&&cs.start!=dhEvadeSeen&&dhEvadeUntil==0&&cs.age(0)>=1.5f&&dev.sangwoo.celestialfall.client.stand.DiamondBreak.localLifted()){dhEvadeSeen=cs.start;key(GLFW_KEY_C,true);dhEvadeUntil=age+1;
                note(String.format(Locale.ROOT,"press C (the evasive) hanging: the caster's smash from server tick %d, %.2f s in here, %.2f up, it goes: %s",cs.start,cs.age(0),
                    mc.player.getY()-(Double.isNaN(dhGround)?mc.player.getY():dhGround),dev.sangwoo.celestialfall.client.engine.EngineClient.evades()));}}
        if(dhEvadeUntil>0&&age>=dhEvadeUntil){key(GLFW_KEY_C,false);dhEvadeUntil=0;}
    }
    private final java.util.Map<java.util.UUID,String> spunchSeen=new java.util.HashMap<>();private long spguardSeen=Long.MIN_VALUE;private int spguardUntil;private final java.util.Map<java.util.UUID,Integer> spunchDrawn=new java.util.HashMap<>();
    /**
     * Stone Free's R as this client has it (2.200.0, MP_ONLY=stonepunch): each player's punch as drawn here as it changes
     * (landed, whom, what it did, stopped, its sound heard, how far its string is out), with the caster's prediction's
     * counters; every fourth tick while one is drawn, how far its fist is drawn from its shoulder and from this client's
     * own body. The watcher raises a perfect guard ("PGUARD+") as the caster's punch drawn here is 0.45 s in.
     */
    private void stonePunchWatch(){
        long now=mc.world.getTime();
        for(var p:mc.world.getPlayers()){
            String d=dev.sangwoo.celestialfall.client.stand.StonePunch.describe(p.getUuid(),0);if(d==null)continue;
            String shape=d.substring(d.indexOf(',')+1);shape=shape.substring(0,shape.lastIndexOf(','));
            if(!shape.equals(spunchSeen.put(p.getUuid(),shape)))note(String.format(Locale.ROOT,"%s stone punch (age,landed,struck,did,stopped,sounds,reach,blow): %s, ready in %d%s",p==mc.player?"my":name(p.getUuid())+"'s",d,
                dev.sangwoo.celestialfall.client.stand.StonePunch.ready(p.getUuid())-now,p==mc.player?", "+dev.sangwoo.celestialfall.client.stand.StonePunch.predictedDescribe(p.getUuid()):""));
            var at=dev.sangwoo.celestialfall.client.stand.StonePunch.drawnAt(p.getUuid());var sp=dev.sangwoo.celestialfall.client.stand.StonePunch.of(p.getUuid());
            if(at!=null&&sp!=null&&sp.age(0)>=0&&sp.age(0)<=1.5f&&age%4==0)note(String.format(Locale.ROOT,"%s stone punch drawn %.2f s in: its fist %.2f from its shoulder, %.2f from %s, %.2f from me",p==mc.player?"my":name(p.getUuid())+"'s",sp.age(0),
                at[1].distanceTo(at[0]),at[1].distanceTo(p.getPos()),p==mc.player?"me":"its user",at[1].distanceTo(mc.player.getPos())));
        }
        if(caster)return;
        var c=mc.world.getPlayers().stream().filter(q->q!=mc.player).findFirst().orElse(null);
        if(Files.exists(OUT.resolve("pguard"))&&c!=null){var cp=dev.sangwoo.celestialfall.client.stand.StonePunch.of(c.getUuid());
            if(cp!=null&&cp.start!=spguardSeen&&spguardUntil==0&&cp.age(0)>=.45f&&cp.age(0)<.6f){spguardSeen=cp.start;face();key(GLFW_KEY_F,true);spguardUntil=age+14;
                note(String.format(Locale.ROOT,"press F (a perfect guard): the caster's stone punch from server tick %d, %.2f s in here",cp.start,cp.age(0)));}}
        if(spguardUntil>0&&age>=spguardUntil){key(GLFW_KEY_F,false);spguardUntil=0;note("release F");}
    }
    private final java.util.Map<java.util.UUID,String> sySeen=new java.util.HashMap<>();private float syHealth=-1;private String syDrawn="",syAsked="";private boolean syStriking;private int syStrikeAt,syQUntil;
    /**
     * Stone Free's Y as this client has it (2.202.0, MP_ONLY=stoney): each player's thread body and sewing as they
     * change here (StoneBody.describe, its clocks apart: on, basic attacks gone through and left, holes, ended and why;
     * sewing, healed, cut short), when each is ready again, with the caster's predictions' counters; what of it was
     * drawn here last frame as that changes (loose threads, holes, stitches); this client's own health as it changes.
     * The watcher strikes at the caster every 12 ticks while asked ("STRIKE+") and presses its own Q once when asked
     * ("WQ").
     */
    private void stoneYWatch(){
        long now=mc.world.getTime();
        for(var p:mc.world.getPlayers()){
            String d=dev.sangwoo.celestialfall.client.stand.StoneBody.describe(p.getUuid(),0);
            if(d.equals("body=none sew=none"))continue;
            String shape=d.replaceAll("(body=\\d),[^,]*,(\\d+,\\d+,\\d+),[^,]*","$1,$2").replaceAll("(sew=\\d),[^,]*,[^,]*","$1");
            if(!shape.equals(sySeen.put(p.getUuid(),shape)))note(String.format(Locale.ROOT,"%s Y (body on,age,through,left,holes,open,ended,why; sewing on,age,stitched,healed,cut): %s; the body ready in %d, the sewing in %d%s",
                p==mc.player?"my":name(p.getUuid())+"'s",d,dev.sangwoo.celestialfall.client.stand.StoneBody.ready(p.getUuid())-now,dev.sangwoo.celestialfall.client.stand.StoneBody.sewReady(p.getUuid())-now,
                p==mc.player?"; "+dev.sangwoo.celestialfall.client.stand.StoneBody.predictedDescribe(p.getUuid()):""));
        }
        String drawn=String.format(Locale.ROOT,"%d loose threads, %d holes, %d stitches",dev.sangwoo.celestialfall.client.stand.StoneBodyFeature.looseDrawn,dev.sangwoo.celestialfall.client.stand.StoneBodyFeature.holesDrawn,
            dev.sangwoo.celestialfall.client.stand.StoneBodyFeature.stitchesDrawn);
        if(!drawn.equals(syDrawn)){note("drawn here last frame: "+drawn+" ("+dev.sangwoo.celestialfall.client.stand.StoneBodyFeature.piecesDrawn+" pieces of thread; the body's program "+(dev.sangwoo.celestialfall.client.stand.StoneBodyHoles.loaded()?"here":"missing")+")");syDrawn=drawn;}
        float h=mc.player.getHealth();
        if(syHealth>=0&&Math.abs(h-syHealth)>1e-3f)note(String.format(Locale.ROOT,"my health %.1f -> %.1f",syHealth,h));
        syHealth=h;
        if(caster)return;
        boolean strike=Files.exists(OUT.resolve("strike"));
        if(strike!=syStriking){syStriking=strike;syStrikeAt=age;note(strike?"striking at the caster":"striking no more");}
        if(strike&&(age-syStrikeAt)%12==0){face();attack(true);note("strike (my stand "+stand(mc.player)+", out "+((dev.sangwoo.celestialfall.stand.StandHolder)mc.player).botand$isStandOut()+")");}
        if(strike&&(age-syStrikeAt)%12==1)attack(false);
        try{
            var f=OUT.resolve("wq");String asked=Files.exists(f)?Files.readString(f):"";
            if(!asked.equals(syAsked)){syAsked=asked;if(!asked.isEmpty()){key(GLFW_KEY_Q,true);syQUntil=age+1;note("press my Q (my stand "+stand(mc.player)+")");}}
        }catch(Exception e){note("ERROR "+e);}
        if(syQUntil>0&&age>=syQUntil){key(GLFW_KEY_Q,false);syQUntil=0;}
    }
    private final java.util.Map<java.util.UUID,String> svSeen=new java.util.HashMap<>(),svOff=new java.util.HashMap<>();private float svHealth=-1;private String svAskedQ="",svAskedT="",svAskedC="";
    private boolean svStriking,svWalking;private int svStrikeAt,svWalkedAt,svQUntil,svTUntil,svCUntil;private net.minecraft.util.math.Vec3d svWalkFrom;
    /**
     * Stone Free's T as this client has it (2.205.0, MP_ONLY=stonesever): each player's severing thread as it changes
     * here (StoneSever.describe, its clocks apart: held, part, target, caught, cut, missed, snapped and why, predicted
     * here, its sounds, the target's pieces and stumps drawn), when it is ready again; whose arm and leg are drawn off
     * here as that changes, and how much of their blows this client shows landing; this client's own health as it
     * changes. The watcher strikes at the caster every 12 ticks while asked ("STRIKE+"), walks at it while asked
     * ("WALK+": how far in how many ticks as it stops), and presses its own Q, T and C once each time it is asked.
     */
    private void stoneSeverWatch(){
        long now=mc.world.getTime();
        for(var p:mc.world.getPlayers()){
            String who=p==mc.player?"my":name(p.getUuid())+"'s";
            String d=dev.sangwoo.celestialfall.client.stand.StoneSever.describe(p.getUuid());
            String shape=d.replaceAll("^t=[^ ]*","").replaceAll(" hand=[^ ]*","").replaceAll(" tip=[^ ]*","").replaceAll("arm:[^,]*,leg:[^,]*,bleeds:[^,]*","");
            if(!d.equals("none")&&!shape.equals(svSeen.put(p.getUuid(),shape)))note(String.format(Locale.ROOT,"%s T: %s; ready in %d",who,d,dev.sangwoo.celestialfall.client.stand.StoneSever.ready(p.getUuid())-now));
            String off=(dev.sangwoo.celestialfall.client.stand.StoneSever.off(p,dev.sangwoo.celestialfall.stand.StoneFreeRules.ARM)?"off":"on")+", leg "
                +(dev.sangwoo.celestialfall.client.stand.StoneSever.off(p,dev.sangwoo.celestialfall.stand.StoneFreeRules.LEG)?"off":"on")+String.format(Locale.ROOT,", blows shown x%.2f",dev.sangwoo.celestialfall.client.stand.StoneSever.dealt(p));
            if(!off.equals(svOff.put(p.getUuid(),off)))note(who+" arm here "+off);
        }
        float h=mc.player.getHealth();
        if(svHealth>=0&&Math.abs(h-svHealth)>1e-3f)note(String.format(Locale.ROOT,"my health %.1f -> %.1f",svHealth,h));
        svHealth=h;
        if(caster)return;
        boolean strike=Files.exists(OUT.resolve("strike"));
        if(strike!=svStriking){svStriking=strike;svStrikeAt=age;note(strike?"striking at the caster":"striking no more");}
        if(strike&&(age-svStrikeAt)%12==0){face();attack(true);note("strike");}
        if(strike&&(age-svStrikeAt)%12==1)attack(false);
        boolean walk=Files.exists(OUT.resolve("walk"));
        if(walk!=svWalking){
            svWalking=walk;if(walk)face();key(GLFW_KEY_W,walk);var at=mc.player.getPos();
            if(walk){svWalkFrom=at;svWalkedAt=age;note("press W (walk at the caster)");}
            else note(String.format(Locale.ROOT,"release W: walked %.3f blocks in %d ticks",Math.hypot(at.x-svWalkFrom.x,at.z-svWalkFrom.z),age-svWalkedAt));
        }
        try{
            var f=OUT.resolve("wq");String asked=Files.exists(f)?Files.readString(f):"";
            if(!asked.equals(svAskedQ)){svAskedQ=asked;if(!asked.isEmpty()){key(GLFW_KEY_Q,true);svQUntil=age+1;note("press my Q (my stand "+stand(mc.player)+")");}}
            f=OUT.resolve("wt");asked=Files.exists(f)?Files.readString(f):"";
            if(!asked.equals(svAskedT)){svAskedT=asked;if(!asked.isEmpty()){face();key(GLFW_KEY_T,true);svTUntil=age+1;note("press my T (my stand "+stand(mc.player)+", out "+((dev.sangwoo.celestialfall.stand.StandHolder)mc.player).botand$isStandOut()+")");}}
            f=OUT.resolve("wc");asked=Files.exists(f)?Files.readString(f):"";
            if(!asked.equals(svAskedC)){svAskedC=asked;if(!asked.isEmpty()){key(GLFW_KEY_C,true);svCUntil=age+1;note("press my C (evasive)");}}
        }catch(Exception e){note("ERROR "+e);}
        if(svQUntil>0&&age>=svQUntil){key(GLFW_KEY_Q,false);svQUntil=0;}
        if(svTUntil>0&&age>=svTUntil){key(GLFW_KEY_T,false);svTUntil=0;}
        if(svCUntil>0&&age>=svCUntil){key(GLFW_KEY_C,false);svCUntil=0;}
    }
    private final java.util.Map<java.util.UUID,String> crSeen=new java.util.HashMap<>();private float crHealth=-1,crYaw=Float.NaN;private net.minecraft.util.math.Vec3d crAt;
    private boolean crPictured,crWalking;private int crDrawn,crCUntil,crQUntil;private String crAskedQ="",crAskedC="";
    /** Whether the caster's R held is on as its own client has it (its camera is then where time left it). */
    private boolean crimsonOn(){var d=dev.sangwoo.celestialfall.client.stand.CrimsonErase.describe(mc.player.getUuid(),0);return d!=null&&dev.sangwoo.celestialfall.client.stand.CrimsonErase.localErasing();}
    /**
     * King Crimson's R as this client has it (2.235.0, MP_ONLY=crimsonr): each player's punch and hold as they change here
     * (CrimsonPunch's and CrimsonErase's describe, their clocks apart), the hole in them (open, bleeding, over) and when R
     * is ready again; this client's health; every step of its own body of more than half a block in a tick (from where to
     * where: time jumping), its camera as it turns by more than 5 degrees so; the picture of time going over its own screen
     * as it comes and goes, and for how many frames; whether its keys are held off it. The watcher walks while asked
     * ("WALK+": how far it got) and presses its own Q and C once each time it is asked.
     */
    private void crimsonWatch(){
        crimsonRs();
        float h=mc.player.getHealth();
        if(crHealth>=0&&Math.abs(h-crHealth)>1e-3f)note(String.format(Locale.ROOT,"my health %.1f -> %.1f",crHealth,h));crHealth=h;
        var at=mc.player.getPos();float yaw=BotandCamera.STATE.yaw;
        if(crAt!=null&&crAt.distanceTo(at)>.5)note(String.format(Locale.ROOT,"I am elsewhere at once: %.2f %.2f %.2f -> %.2f %.2f %.2f (%.2f blocks); my camera %.0f -> %.0f",crAt.x,crAt.y,crAt.z,at.x,at.y,at.z,crAt.distanceTo(at),crYaw,yaw));
        crAt=at;crYaw=yaw;
        String shown=dev.sangwoo.celestialfall.client.stand.CrimsonEraseHud.describe(0);boolean pictured=!shown.equals("none");
        if(pictured!=crPictured){crPictured=pictured;note(pictured?"time goes over my screen ("+shown+")":"it is gone from my screen ("+(dev.sangwoo.celestialfall.client.stand.CrimsonEraseHud.drawn-crDrawn)+" frames)");if(pictured)crDrawn=dev.sangwoo.celestialfall.client.stand.CrimsonEraseHud.drawn;}
        flag("my feet",dev.sangwoo.celestialfall.client.stand.CrimsonErase.movementLocked()?"held":"free");
        flag("I am",dev.sangwoo.celestialfall.client.stand.CrimsonErase.localHeld()?"on its arm":"not on its arm");
        if(caster)return;
        boolean walk=Files.exists(OUT.resolve("walk"));
        if(walk!=crWalking){crWalking=walk;if(walk){face();svWalkFrom=at;}key(GLFW_KEY_W,walk);note(walk?"press W":String.format(Locale.ROOT,"release W: %.3f blocks gone",Math.hypot(at.x-svWalkFrom.x,at.z-svWalkFrom.z)));}
        try{
            var f=OUT.resolve("wq");String asked=Files.exists(f)?Files.readString(f):"";
            if(!asked.equals(crAskedQ)){crAskedQ=asked;if(!asked.isEmpty()){key(GLFW_KEY_Q,true);crQUntil=age+1;note("press my Q (my stand "+stand(mc.player)+")");}}
            f=OUT.resolve("wc");asked=Files.exists(f)?Files.readString(f):"";
            if(!asked.equals(crAskedC)){crAskedC=asked;if(!asked.isEmpty()){key(GLFW_KEY_C,true);crCUntil=age+1;note("press my C (evasive)");}}
        }catch(Exception e){note("ERROR "+e);}
        if(crQUntil>0&&age>=crQUntil){key(GLFW_KEY_Q,false);crQUntil=0;}
        if(crCUntil>0&&age>=crCUntil){key(GLFW_KEY_C,false);crCUntil=0;}
    }
    /** Each player's R, tapped and held, and the hole it leaves, as they change here (also in MP_ONLY=crimsony). */
    private void crimsonRs(){
        long now=mc.world.getTime();
        for(var p:mc.world.getPlayers()){
            String who=p==mc.player?"my":name(p.getUuid())+"'s";
            var id=p.getUuid();String k=dev.sangwoo.celestialfall.client.stand.CrimsonPunch.describe(id,0),e=dev.sangwoo.celestialfall.client.stand.CrimsonErase.describe(id,0),w=dev.sangwoo.celestialfall.client.stand.CrimsonWound.describe(p,0);
            String[] kv=k==null?null:k.split(","),ev=e==null?null:e.split(","),wv=w.equals("none")?null:w.split(",");
            String shape=(kv==null?"none":"landed "+kv[1]+" struck "+kv[2]+" did "+kv[3]+" stopped "+kv[4])
                +"; hold "+(ev==null?"none":(ev[1].equals("NaN")?"erasing":"jumped")+(ev[2].equals("NaN")?"":", through them "+ev[2]+" s after")+(ev[3].equals("NaN")?"":", out "+ev[3]+" s after")+(ev[4].equals("NaN")?"":", over")+", target "+ev[5]+" did "+ev[6])
                +"; hole "+(wv==null?"none":(Float.parseFloat(wv[0])>0?"open":"shut")+" bleeds "+wv[2]+" over "+wv[3]);
            if(!shape.equals(crSeen.put(id,shape)))note(String.format(Locale.ROOT,"%s R: punch %s (%s; held %s); ready in %d; at %.2f %.2f %.2f yaw %.0f",who,shape,k+" | "+e+" | "+w,dev.sangwoo.celestialfall.client.stand.CrimsonPunch.held(id),
                dev.sangwoo.celestialfall.client.stand.CrimsonPunch.ready(id)-now,p.getX(),p.getY(),p.getZ(),p.getYaw()));
        }
    }
    private String cyOwn="",cyPainted="",cyWhere="";private boolean cyPictured,cyStriking,cyStunned;private int cyDrawn,cyStrikeAt,cyGoing;private float cyHealth=-1;private double cyNumber;
    private net.minecraft.util.math.Vec3d cyAt;private final java.util.Map<java.util.UUID,net.minecraft.util.math.Vec3d> cyBodies=new java.util.HashMap<>();
    /**
     * King Crimson's Y as this client has it (2.236.0, MP_ONLY=crimsony): its own time erased as it changes here
     * (CrimsonClone.describe, its clock apart), with where it is itself; how much of the world is broken up
     * (CrimsonVoid.describe); every step of its own body and of the other's of more than half a block in a tick; clones
     * going; the picture of time going over its own screen as it comes and goes, and for how many frames; its health and
     * its stagger as they change; what the prediction took back or up; the caster's own damage number on the watcher. The
     * watcher strikes at the caster's body every 12 ticks while asked ("STRIKE+").
     */
    private void crimsonCloneWatch(){
        crimsonRs();
        long now=mc.world.getTime();
        String d=dev.sangwoo.celestialfall.client.stand.CrimsonClone.describe(0),shape=d.replaceAll("[0-9.]+ s in","in");
        if(!shape.equals(cyOwn)){cyOwn=shape;note(String.format(Locale.ROOT,"Y: %s; %s; I am at %.2f %.2f %.2f; ready in %d",d,dev.sangwoo.celestialfall.client.stand.CrimsonVoid.describe(),mc.player.getX(),mc.player.getY(),mc.player.getZ(),
            dev.sangwoo.celestialfall.client.stand.CrimsonClone.ready(mc.player.getUuid())-now));}
        for(var p:mc.world.getPlayers()){
            var at=p.getPos();var was=cyBodies.put(p.getUuid(),at);
            if(was!=null&&was.distanceTo(at)>.5)note(String.format(Locale.ROOT,"%s elsewhere at once: %.2f %.2f %.2f -> %.2f %.2f %.2f (%.2f blocks); not drawn by the game: %s",p==mc.player?"I am":name(p.getUuid())+" is",was.x,was.y,was.z,at.x,at.y,at.z,was.distanceTo(at),dev.sangwoo.celestialfall.client.stand.CrimsonClone.hides(p)));
            if(p!=mc.player&&age%20==0){String w=String.format(Locale.ROOT,"%.1f %.1f %.1f",at.x,at.y,at.z);if(!w.equals(cyWhere)){cyWhere=w;note(name(p.getUuid())+" stands at "+w+" here");}}
        }
        String shown=dev.sangwoo.celestialfall.client.stand.CrimsonEraseHud.describe(0);boolean pictured=!shown.equals("none");
        if(pictured!=cyPictured){cyPictured=pictured;note(pictured?"time goes over my screen ("+shown+")":"it is gone from my screen ("+(dev.sangwoo.celestialfall.client.stand.CrimsonEraseHud.drawn-cyDrawn)+" frames)");if(pictured)cyDrawn=dev.sangwoo.celestialfall.client.stand.CrimsonEraseHud.drawn;}
        float h=mc.player.getHealth();if(cyHealth>=0&&Math.abs(h-cyHealth)>1e-3f)note(String.format(Locale.ROOT,"my health %.1f -> %.1f",cyHealth,h));cyHealth=h;
        boolean stunned=dev.sangwoo.celestialfall.client.HitStunClient.localStunned();if(stunned!=cyStunned){cyStunned=stunned;note(stunned?"I am staggered":"I am staggered no more");}
        flag("prediction",dev.sangwoo.celestialfall.client.engine.EngineClient.describe().replaceAll("^.*?(undone.*)$","$1"));
        if(caster){
            for(var p:mc.world.getPlayers())if(p!=mc.player){double n=damageNumber(p.getId());if(Math.abs(n-cyNumber)>1e-3){if(n>0)note(String.format(Locale.ROOT,"my damage number on %s %.2f",name(p.getUuid()),n));cyNumber=n;}}
            return;
        }
        boolean strike=Files.exists(OUT.resolve("strike"));
        if(strike!=cyStriking){cyStriking=strike;cyStrikeAt=age;note(strike?"striking at the caster":"striking no more");}
        if(strike&&(age-cyStrikeAt)%12==0){face();attack(true);note("strike");}
        if((age-cyStrikeAt)%12==1)attack(false);
    }
    private final java.util.Map<java.util.UUID,String> skSeen=new java.util.HashMap<>();private int skSkips,skUpAt;private String skKey="",skCounts="",skOwn="";private float skHealth=-1;private boolean skPictured;
    /**
     * Time erased of whoever strikes the clone, as this client has it (2.238.0, MP_ONLY=crimsonskip): every motion of each
     * player's attacks drawn here, by the tick it began on and its length, as they change (TimeSkips.describe: one that is
     * taken on begins that much sooner); what a skip did here (TimeSkips.last); the picture of time going over this screen
     * as it comes; how this client's predictions went; its own health; the caster's own Y as it changes. The watcher
     * presses its keys as asked ("WK:").
     */
    private void crimsonSkipWatch(){
        long now=mc.world.getTime();
        for(var p:mc.world.getPlayers()){
            String who=p==mc.player?"my":name(p.getUuid())+"'s",d=dev.sangwoo.celestialfall.client.engine.TimeSkips.describe(p.getUuid());var shape=new StringBuilder();
            if(!d.equals("none"))for(String m:d.split(" ")){int age=Integer.parseInt(m.split("/")[0]),length=Integer.parseInt(m.split("/")[1]);shape.append(" from ").append(now-age).append(" to ").append(now-age+length);}
            if(!shape.toString().equals(skSeen.getOrDefault(p.getUuid(),"")))note(who+" motions here at "+now+":"+(shape.isEmpty()?" none":shape)+" ("+d+")");
            skSeen.put(p.getUuid(),shape.toString());
        }
        if(dev.sangwoo.celestialfall.client.engine.TimeSkips.skips!=skSkips){
            skSkips=dev.sangwoo.celestialfall.client.engine.TimeSkips.skips;String last=dev.sangwoo.celestialfall.client.engine.TimeSkips.last;
            note("TIME ERASED here at "+now+" of "+name(UUID.fromString(last.substring(0,36)))+":"+(last.length()>36?last.substring(36):" nothing of theirs on"));
        }
        boolean pictured=!dev.sangwoo.celestialfall.client.stand.CrimsonEraseHud.describe(0).equals("none");
        if(pictured!=skPictured){skPictured=pictured;note(pictured?"time goes over my screen":"it is gone from my screen");}
        String own=dev.sangwoo.celestialfall.client.stand.CrimsonClone.describe(0).replaceAll("[0-9.]+ s in","in");
        if(!own.equals(skOwn)){skOwn=own;note("Y: "+own);}
        String desc=dev.sangwoo.celestialfall.client.engine.EngineClient.describe();
        var counts=new StringBuilder();var cm=java.util.regex.Pattern.compile("undone \\d+ adopted \\d+( left \\d+)?").matcher(desc);while(cm.find())counts.append(cm.group()).append(';');
        if(!counts.toString().equals(skCounts)){skCounts=counts.toString();note("prediction: "+desc);}
        float h=mc.player.getHealth();if(skHealth>=0&&Math.abs(h-skHealth)>1e-3f)note(String.format(Locale.ROOT,"my health %.1f -> %.1f",skHealth,h));skHealth=h;
        if(!caster)asked();
    }
    private int wkDone,wkAt=-1000,wkAsked=-1000;
    /**
     * The watcher presses its keys as asked ("WK:", a line each in the file OUT/wk; 2.240.0: one after another and as far
     * apart as they were asked for, up to 8 ticks: a client that had fallen behind missed one its next had been written over).
     */
    private void asked(){
        long now=mc.world.getTime();
        try{
            var f=OUT.resolve("wk");String all=Files.exists(f)?Files.readString(f):"";
            var lines=all.substring(0,all.lastIndexOf('\n')+1).split("\n");
            String asked=all.indexOf('\n')>=0&&wkDone<lines.length?lines[wkDone]:"";int at=asked.isEmpty()?0:Integer.parseInt(asked.split(" ")[1]);
            if(!asked.isEmpty()&&age-wkAt>=Math.min(8,at-wkAsked)){
                wkDone++;wkAt=age;wkAsked=at;String k=asked.split(" ")[0];boolean hold=k.endsWith("+"),up=k.endsWith("-");k=k.replaceAll("[+-]$","");
                // ("OUT": Q, unless its stand is out: it stays out from one case to the next, another given it too)
                if(k.equals("OUT"))k=((dev.sangwoo.celestialfall.stand.StandHolder)mc.player).botand$isStandOut()?"":"Q";
                if(k.startsWith("VIEW")){watcherPitch=Float.parseFloat(k.substring(4));k="";}
                if(k.isEmpty()){}else if(!up){face();skPress(k,true);skKey=k;skUpAt=hold?0:age+1;}else{skPress(k,false);skKey="";}
                note((up?"release ":hold?"hold ":"press ")+k+" at "+now+" (my stand "+stand(mc.player)+", out "+((dev.sangwoo.celestialfall.stand.StandHolder)mc.player).botand$isStandOut()+")");
            }
        }catch(Exception e){note("ERROR "+e);}
        if(skUpAt>0&&age>=skUpAt){skPress(skKey,false);skUpAt=0;}
    }
    private String ceOwn="",ceCounts="",ceScreen="";private final java.util.Map<java.util.UUID,String> ceMotions=new java.util.HashMap<>();private float ceHealth=-1;private boolean ceStunned,ceWalks;
    private net.minecraft.util.math.Vec3d ceAt;private final ArrayList<Double> ceSteps=new ArrayList<>();private final java.util.Set<String> ceTold=new java.util.HashSet<>();
    private String ceKeys="";private final java.util.Map<Long,String> cePlans=new java.util.HashMap<>();
    /**
     * King Crimson's H as this client has it (2.239.0, 2.240.0, MP_ONLY=crimsonepitaph): who looks into the future and whom
     * each has taken, as it changes (CrimsonEpitaph.describe, its clocks apart); every step told of what will be, as it
     * comes ("plan": the server's tick, where, what it does then; how many ticks ahead); every blow foretold, once, with how
     * many ticks before it lands it was; which keys this client's own body has down, as they change (late, while it is
     * caught); what each player's attacks drew here; steps of more than half a block in a tick; how fast it walks by its own
     * keys; what its screen shows, its health and its stagger as they change; the predictions' counters; each player's R and
     * the blow into a back, and its hole (crimsonRs). The watcher presses its keys as asked ("WK:").
     */
    private void crimsonEpitaphWatch(){
        crimsonRs();
        long now=mc.world.getTime();var me=mc.player.getUuid();var o=mc.options;
        String d=dev.sangwoo.celestialfall.client.stand.CrimsonEpitaph.describe(0),shape=d.replaceAll("(on|undone|over) [0-9.]+ s","$1").replaceAll("clock \\d+ to -?\\d+","").replaceAll("pending.*$","");
        if(!shape.equals(ceOwn)){ceOwn=shape;note(String.format(Locale.ROOT,"H here at %d: %s; ready in %d; I am at %.2f %.2f %.2f",now,d,dev.sangwoo.celestialfall.client.stand.CrimsonEpitaph.rests(me)-now,mc.player.getX(),mc.player.getY(),mc.player.getZ()));}
        String screen=dev.sangwoo.celestialfall.client.stand.CrimsonEpitaphHud.describe(0).split(" ")[0];
        if(!screen.equals(ceScreen)){ceScreen=screen;note("my screen shows: "+screen);}
        String keys=(o.forwardKey.isPressed()?"W":"")+(o.backKey.isPressed()?"S":"")+(o.leftKey.isPressed()?"A":"")+(o.rightKey.isPressed()?"D":"")+(o.jumpKey.isPressed()?" jump":"")+(o.attackKey.isPressed()?" attack":"")
            +(dev.sangwoo.celestialfall.client.CombatClient.guardKey().isPressed()?" guard":"")+(dev.sangwoo.celestialfall.client.CombatClient.dashKey().isPressed()?" dash":"");
        if(!keys.equals(ceKeys)){ceKeys=keys;note("my body's keys at "+now+": "+(keys.isEmpty()?"none":keys.trim())+(dev.sangwoo.celestialfall.client.stand.CrimsonDelay.late()?" (late)":""));}
        for(var p:mc.world.getPlayers()){
            String who=p==mc.player?"my":name(p.getUuid())+"'s";
            for(long[] s:dev.sangwoo.celestialfall.client.stand.CrimsonEpitaph.strikes(p.getUuid()))
                if(ceTold.add(p.getUuid()+"/"+s[0]))note(String.format(Locale.ROOT,"foretold: %s blow lands at tick %d, %d ticks from now (act %d, key %d, %d of its row)",who,s[0],s[0]-s[1],s[2],s[3],s[4]));
            for(int k=-26;k<=0;k++){
                var f=dev.sangwoo.celestialfall.client.stand.CrimsonEpitaph.foretold(p.getUuid(),k);if(f==null)continue;
                String step=String.format(Locale.ROOT,"%.3f %.3f %.3f %d",f[1],f[2],f[3],(int)f[4]);
                if(!step.equals(cePlans.put((long)f[0],step)))note("plan "+(long)f[0]+" "+step+" told "+(-k)+" ahead");
            }
            String m=dev.sangwoo.celestialfall.client.engine.TimeSkips.describe(p.getUuid());var motion=new StringBuilder();
            if(!m.equals("none"))for(String one:m.split(" ")){int age=Integer.parseInt(one.split("/")[0]),length=Integer.parseInt(one.split("/")[1]);motion.append(" from ").append(now-age).append(" to ").append(now-age+length);}
            if(!motion.toString().equals(ceMotions.getOrDefault(p.getUuid(),"")))note(who+" motions here at "+now+":"+(motion.isEmpty()?" none":motion));
            ceMotions.put(p.getUuid(),motion.toString());
        }
        var at=mc.player.getPos();
        if(ceAt!=null&&ceAt.distanceTo(at)>.9)note(String.format(Locale.ROOT,"I am elsewhere at once: %.2f %.2f %.2f -> %.2f %.2f %.2f (%.2f blocks)",ceAt.x,ceAt.y,ceAt.z,at.x,at.y,at.z,ceAt.distanceTo(at)));
        boolean walks=mc.options.forwardKey.isPressed()||mc.options.backKey.isPressed()||mc.options.leftKey.isPressed();
        if(walks&&ceAt!=null)ceSteps.add(Math.hypot(at.x-ceAt.x,at.z-ceAt.z));
        if(ceWalks&&!walks&&ceSteps.size()>6){var s=new ArrayList<>(ceSteps.subList(5,ceSteps.size()));s.sort(null);note(String.format(Locale.ROOT,"walking keys held for %d ticks: %.2f blocks a second in the middle of them",ceSteps.size(),s.get(s.size()/2)*20));}
        if(!walks)ceSteps.clear();ceWalks=walks;ceAt=at;
        float h=mc.player.getHealth();if(ceHealth>=0&&Math.abs(h-ceHealth)>1e-3f)note(String.format(Locale.ROOT,"my health %.1f -> %.1f at %d",ceHealth,h,now));ceHealth=h;
        boolean stunned=dev.sangwoo.celestialfall.client.HitStunClient.localStunned();if(stunned!=ceStunned){ceStunned=stunned;note(stunned?"I am staggered":"I am staggered no more");}
        String desc=dev.sangwoo.celestialfall.client.engine.EngineClient.describe();
        var counts=new StringBuilder();var cm=java.util.regex.Pattern.compile("undone \\d+ adopted \\d+( left \\d+)?").matcher(desc);while(cm.find())counts.append(cm.group()).append(';');
        if(!counts.toString().equals(ceCounts)){ceCounts=counts.toString();note("prediction: "+desc);}
        if(!caster)asked();
    }
    private final java.util.Map<java.util.UUID,String> cvSeen=new java.util.HashMap<>();private float cvHealth=-1;private boolean cvStunned;private net.minecraft.util.math.Vec3d cvAt;private String cvCounts="",cvPredicted="";
    /**
     * King Crimson's E as this client has it (2.241.0, MP_ONLY=crimsonheavy): each player's as it changes here (its last
     * blow landed, whom it met and what it did, the cut, let go of, stopped; what it has knocked away; when it is ready
     * again), with where on its clock it was; how the caster's own was predicted; this client's health, whether it is
     * staggered, and every step of its own body of more than .9 blocks in a tick. The watcher presses the keys it is asked
     * for ("WK:").
     */
    private void crimsonHeavyWatch(){
        long now=mc.world.getTime();var me=mc.player.getUuid();
        for(var p:mc.world.getPlayers()){
            var id=p.getUuid();String who=p==mc.player?"my":name(id)+"'s",d=dev.sangwoo.celestialfall.client.stand.CrimsonHeavy.describe(id,0),b=dev.sangwoo.celestialfall.client.stand.CrimsonHeavy.batsDescribe(id);
            String[] v=d==null?null:d.split(",");
            String shape=(v==null?"none":"blow "+v[1]+" met "+(v[2].equals("-1")?"no one":"someone")+" did "+v[3]+(v[4].equals("1")?", time has flown":"")+(v[5].startsWith("-1")?"":", let go at "+v[5])+(v[6].equals("1")?", cut short":""))+"; knocked away "+b;
            if(!shape.equals(cvSeen.put(id,shape)))note(String.format(Locale.ROOT,"%s E at %d: %s (%s s on its clock); ready in %d; it is %s",who,now,shape,v==null?"-":v[0],dev.sangwoo.celestialfall.client.stand.CrimsonHeavy.ready(id)-now,dev.sangwoo.celestialfall.client.stand.CrimsonHeavy.striking(id)?"on":"off"));
        }
        String how=dev.sangwoo.celestialfall.client.stand.CrimsonHeavy.predictedDescribe(me),kind=how.replaceAll("@[0-9.]+","");
        if(!kind.equals(cvPredicted)){cvPredicted=kind;note("my own E is "+how);}
        var at=mc.player.getPos();
        if(cvAt!=null&&cvAt.distanceTo(at)>.9)note(String.format(Locale.ROOT,"I am elsewhere at once at %d: %.2f %.2f %.2f -> %.2f %.2f %.2f (%.2f blocks)",now,cvAt.x,cvAt.y,cvAt.z,at.x,at.y,at.z,cvAt.distanceTo(at)));
        cvAt=at;
        float h=mc.player.getHealth();if(cvHealth>=0&&Math.abs(h-cvHealth)>1e-3f)note(String.format(Locale.ROOT,"my health %.1f -> %.1f at %d",cvHealth,h,now));cvHealth=h;
        boolean stunned=dev.sangwoo.celestialfall.client.HitStunClient.localStunned();if(stunned!=cvStunned){cvStunned=stunned;note(stunned?"I am staggered":"I am staggered no more");}
        String desc=dev.sangwoo.celestialfall.client.engine.EngineClient.describe();
        var counts=new StringBuilder();var cm=java.util.regex.Pattern.compile("undone \\d+ adopted \\d+( left \\d+)?").matcher(desc);while(cm.find())counts.append(cm.group()).append(';');
        if(!counts.toString().equals(cvCounts)){cvCounts=counts.toString();note("prediction: "+desc);}
        if(!caster)asked();
    }
    private String ctPicture="",ctShown="";private boolean ctDown,ctFailing,ctRooted;private float ctYaw=Float.NaN;
    /**
     * King Crimson's T as this client has it (2.242.0, MP_ONLY=crimsoncounter): each player's as it changes here (a blow
     * caught, time jumped, its hand down, over or failed, whom: CrimsonCounter.describe, its clock apart), when T is ready again;
     * how the caster's own was predicted; the picture of time flying away on this screen as it comes and goes; whether this
     * client lies struck down, may do nothing for a counter that failed, and may not walk; this client's health, every step of
     * its own body of more than .9 blocks in a tick and every turn of more than 40 degrees in one. The watcher presses the
     * keys it is asked for ("WK:").
     */
    private void crimsonCounterWatch(){
        long now=mc.world.getTime();var me=mc.player.getUuid();
        for(var p:mc.world.getPlayers()){
            var id=p.getUuid();String who=p==mc.player?"my":name(id)+"'s",d=dev.sangwoo.celestialfall.client.stand.CrimsonCounter.describe(id,0);
            String[] v=d==null?null:d.split(",");
            java.util.function.Function<String,String> at=x->x.startsWith("-")||x.length()>7||x.equals("NaN")?"-":x;
            String shape=v==null?"none":"caught "+at.apply(v[1])+", time jumped "+at.apply(v[2])+", its hand down "+at.apply(v[3])+", over "+at.apply(v[4])+(v[5].equals("true")?", FAILED":"")+", whose blow "+(v[6].equals("-1")?"none":"someone's")+", struck again "+at.apply(v[7]);
            if(!shape.equals(cvSeen.put(id,shape)))note(String.format(Locale.ROOT,"%s T at %d: %s (%s s on its clock); ready in %d",who,now,shape,v==null?"-":v[0],Math.max(0,dev.sangwoo.celestialfall.client.stand.CrimsonCounter.ready(id)-now)));
        }
        String how=dev.sangwoo.celestialfall.client.stand.CrimsonCounter.predicted();if(!how.equals(cvPredicted)){cvPredicted=how;note("my own T is predicted "+how);}
        String picture=dev.sangwoo.celestialfall.client.stand.CrimsonEraseHud.describe(0).equals("none")?"none":"on";if(!picture.equals(ctPicture)){ctPicture=picture;note("time flies away on my screen: "+picture+" at "+now);}
        boolean down=dev.sangwoo.celestialfall.client.stand.CrimsonCounter.localDown(),failing=dev.sangwoo.celestialfall.client.stand.CrimsonCounter.localFailing(),rooted=dev.sangwoo.celestialfall.client.stand.CrimsonErase.localRooted();
        if(down!=ctDown){ctDown=down;note((down?"I lie struck down at ":"I am up again at ")+now);}
        if(failing!=ctFailing){ctFailing=failing;note((failing?"my counter has failed, I can do nothing at ":"I can again at ")+now);}
        if(rooted!=ctRooted){ctRooted=rooted;note((rooted?"I may not walk at ":"I may walk at ")+now);}
        var at=mc.player.getPos();
        if(cvAt!=null&&cvAt.distanceTo(at)>.9)note(String.format(Locale.ROOT,"I am elsewhere at once at %d: %.2f %.2f %.2f -> %.2f %.2f %.2f (%.2f blocks), yaw %.0f",now,cvAt.x,cvAt.y,cvAt.z,at.x,at.y,at.z,cvAt.distanceTo(at),mc.player.getYaw()));
        cvAt=at;
        float yaw=net.minecraft.util.math.MathHelper.wrapDegrees(mc.player.getYaw());if(!Float.isNaN(ctYaw)&&Math.abs(net.minecraft.util.math.MathHelper.wrapDegrees(yaw-ctYaw))>40)note(String.format(Locale.ROOT,"I face another way at once at %d: %.0f -> %.0f",now,ctYaw,yaw));ctYaw=yaw;
        float h=mc.player.getHealth();if(cvHealth>=0&&Math.abs(h-cvHealth)>1e-3f)note(String.format(Locale.ROOT,"my health %.1f -> %.1f at %d",cvHealth,h,now));cvHealth=h;
        boolean stunned=dev.sangwoo.celestialfall.client.HitStunClient.localStunned();if(stunned!=cvStunned){cvStunned=stunned;note(stunned?"I am staggered":"I am staggered no more");}
        if(!caster)asked();
    }
    private void skPress(String k,boolean down){if(k.equals("M1"))attack(down);else if(k.equals("JUMP"))key(org.lwjgl.glfw.GLFW.GLFW_KEY_SPACE,down);else key(org.lwjgl.glfw.GLFW.GLFW_KEY_A+k.charAt(0)-'A',down);}
    private final java.util.Map<java.util.UUID,String> smSeen=new java.util.HashMap<>();private float smHealth=-1,smShake,smHealed;private boolean smStriking,smStunned;private int smStrikeAt,smHealTicks;private double smNumber;
    /**
     * Stone Free's H, the Möbius strip, as this client has it (2.210.0, MP_ONLY=stonemobius): each player's strip as it
     * changes here (StoneMobius.describe, its clock apart: on, what it has taken in, how many blows slid, whether it gives
     * back, when it came undone and why, what it gave back and to how many; predicted here), with when it is ready again;
     * this client's health and whether it is staggered as they change, and how fast it moves as it is struck; the camera's
     * shake as it starts. The watcher strikes at the caster every 12 ticks while asked ("STRIKE+"). (2.211.0) The strip's
     * healing (a tenth a tick, gains of under .2) told each second, summed; the caster's own damage number on the
     * watcher (HitFeedback's) as it changes.
     */
    private void stoneMobiusWatch(){
        long now=mc.world.getTime();
        for(var p:mc.world.getPlayers()){
            String who=p==mc.player?"my":name(p.getUuid())+"'s";
            String d=dev.sangwoo.celestialfall.client.stand.StoneMobius.describe(p.getUuid(),0);
            String shape=d.replaceAll("^(\\d),[^,]*,","$1,");
            if(!d.equals("none")&&!shape.equals(smSeen.put(p.getUuid(),shape)))note(String.format(Locale.ROOT,"%s Möbius strip: %s (%s); ready in %d",who,d,
                dev.sangwoo.celestialfall.client.stand.StoneMobius.predictedDescribe(p.getUuid()),dev.sangwoo.celestialfall.client.stand.StoneMobius.ready(p.getUuid())-now));
        }
        float shake=dev.sangwoo.celestialfall.client.stand.StoneMobius.shake(0);
        if(shake>0&&smShake<=0)note(String.format(Locale.ROOT,"camera shake from the Möbius strip %.2f",shake));
        smShake=shake;
        float h=mc.player.getHealth();
        if(smHealth>=0&&h>smHealth&&h-smHealth<.2f){
            // (2.211.0) the strip's healing: summed, told each second
            smHealed+=h-smHealth;
            if(++smHealTicks>=20){note(String.format(Locale.ROOT,"my health healed %.2f over %d ticks (now %.1f)",smHealed,smHealTicks,h));smHealed=0;smHealTicks=0;}
        }else if(smHealth>=0&&Math.abs(h-smHealth)>1e-3f){
            if(smHealTicks>0){note(String.format(Locale.ROOT,"my health healed %.2f over %d ticks",smHealed,smHealTicks));smHealed=0;smHealTicks=0;}
            note(String.format(Locale.ROOT,"my health %.1f -> %.1f (moving %.3f a tick)",smHealth,h,mc.player.getVelocity().horizontalLength()));
        }
        smHealth=h;
        boolean stunned=dev.sangwoo.celestialfall.client.HitStunClient.localStunned();
        if(stunned!=smStunned){smStunned=stunned;note(stunned?"I am staggered":"I am staggered no more");}
        if(caster){
            // (2.211.0) my damage number on the watcher, as HitFeedback has it (its total, x1.5 while my strip holds)
            for(var p:mc.world.getPlayers()){
                if(p==mc.player)continue;
                double n=damageNumber(p.getId());
                if(Math.abs(n-smNumber)>1e-3){if(n>0)note(String.format(Locale.ROOT,"my damage number on %s %.2f (was %.2f)",name(p.getUuid()),n,smNumber));smNumber=n;}
            }
            return;
        }
        boolean strike=Files.exists(OUT.resolve("strike"));
        if(strike!=smStriking){smStriking=strike;smStrikeAt=age;note(strike?"striking at the caster":"striking no more");}
        if(strike&&(age-smStrikeAt)%12==0){face();attack(true);note("strike");}
        if(strike&&(age-smStrikeAt)%12==1)attack(false);
    }
    /** (2.211.0) The damage number HitFeedback shows on {@code entity} now (its total; 0 if none, -1 if it cannot be read). */
    private static double damageNumber(int entity){
        try{
            var f=dev.sangwoo.celestialfall.client.kageno.HitFeedback.class.getDeclaredField("NUMBERS");f.setAccessible(true);
            Object n=((Map<?,?>)f.get(null)).get(entity);if(n==null)return 0;
            var t=n.getClass().getDeclaredField("total");t.setAccessible(true);return t.getDouble(n);
        }catch(ReflectiveOperationException e){return -1;}
    }
    private final java.util.Map<java.util.UUID,String> snSeen=new java.util.HashMap<>();private float snHealth=-1,snShake;private String snAskedC="",snDrag="none";
    private boolean snWalking;private int snWalkedAt,snCUntil;private net.minecraft.util.math.Vec3d snWalkFrom;
    /**
     * Stone Free's H as this client has it (2.209.0, MP_ONLY=stonelasso): each player's lasso as it changes here
     * (StoneLasso.describe, its clock, its drag and the stand's hand apart: caught, bounced, no one, let go of, slammed,
     * stopped and why, whom it caught, whom the swing and the slam struck and guarded, predicted here, ready again), with
     * when it is ready again; this client's own swing in a lasso as it changes and, every tick while it is on, where this
     * player is from the caster (ahead and to the right of the way the caster faces, and up); this client's health as it
     * changes; the camera's shake as it starts. The watcher presses its C once each time it is asked ("WC").
     */
    private void stoneLassoWatch(){
        long now=mc.world.getTime();
        for(var p:mc.world.getPlayers()){
            String who=p==mc.player?"my":name(p.getUuid())+"'s";
            String d=dev.sangwoo.celestialfall.client.stand.StoneLasso.describe(p.getUuid());
            String shape=d.replaceAll("^t=[^ ]*","").replaceAll(" hand=[^ ]*","").replaceAll(" drag=[^ ]*","");
            if(!d.equals("none")&&!shape.equals(snSeen.put(p.getUuid(),shape)))note(String.format(Locale.ROOT,"%s H: %s; ready in %d",who,d,dev.sangwoo.celestialfall.client.stand.StoneLasso.ready(p.getUuid())-now));
        }
        var other=mc.world.getPlayers().stream().filter(q->q!=mc.player).findFirst().orElse(null);
        var c=caster?mc.player:other;
        String drag=dev.sangwoo.celestialfall.client.stand.StoneLasso.dragDescribe();
        String dragShape=drag.replaceAll("^\\d+/","");
        if(!dragShape.equals(snDrag.replaceAll("^\\d+/",""))||drag.endsWith("/on")){
            String from="";
            if(c!=null&&c!=mc.player){var f=net.minecraft.util.math.Vec3d.fromPolar(0,c.getYaw());var right=new net.minecraft.util.math.Vec3d(-f.z,0,f.x);var dd=mc.player.getPos().subtract(c.getPos());
                from=String.format(Locale.ROOT,": %.2f ahead of the caster, %.2f to its right, %.2f up",dd.dotProduct(f),dd.dotProduct(right),dd.y);}
            note("my swing in the lasso "+drag+from);
        }
        snDrag=drag;
        float shake=dev.sangwoo.celestialfall.client.stand.StoneLasso.shake(0);
        if(shake>0&&snShake<=0)note(String.format(Locale.ROOT,"camera shake from the lasso %.2f",shake));
        snShake=shake;
        float h=mc.player.getHealth();
        if(snHealth>=0&&Math.abs(h-snHealth)>1e-3f)note(String.format(Locale.ROOT,"my health %.1f -> %.1f",snHealth,h));
        snHealth=h;
        if(caster)return;
        boolean walk=Files.exists(OUT.resolve("walk"));
        if(walk!=snWalking){
            snWalking=walk;if(walk)face();key(GLFW_KEY_W,walk);var at=mc.player.getPos();
            if(walk){snWalkFrom=at;snWalkedAt=age;note(String.format(Locale.ROOT,"press W (walk at the caster), my walking speed %.4f",mc.player.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MOVEMENT_SPEED)));}
            else note(String.format(Locale.ROOT,"release W: walked %.3f blocks in %d ticks",Math.hypot(at.x-snWalkFrom.x,at.z-snWalkFrom.z),age-snWalkedAt));
        }
        try{
            var f=OUT.resolve("wc");String asked=Files.exists(f)?Files.readString(f):"";
            if(!asked.equals(snAskedC)){snAskedC=asked;if(!asked.isEmpty()){key(GLFW_KEY_C,true);snCUntil=age+1;note("press my C (evasive)");}}
        }catch(Exception e){note("ERROR "+e);}
        if(snCUntil>0&&age>=snCUntil){key(GLFW_KEY_C,false);snCUntil=0;}
    }
    private final java.util.Map<java.util.UUID,String> dpunchSeen=new java.util.HashMap<>();private String dpunchDrag="none";private float dpunchShake;private long dpguardSeen=Long.MIN_VALUE;private int dpguardUntil;
    /**
     * Crazy Diamond's R as this client has it (2.171.0, MP_ONLY=diamondpunch): each player's punch as drawn here as it
     * changes (landed, whom, what it did, stopped, its sound heard, the piece fallen out), with the caster's prediction's
     * counters; everyone it threw (seconds since the blow, lean, piece in them, pulled home, fallen out) with where they
     * are drawn from where they were struck, every other tick while it lasts; this client's own drag home; the camera's
     * shake as it starts. The watcher raises a perfect guard ("PGUARD+") as the caster's punch drawn here is 0.35 s in.
     */
    private void diamondPunchWatch(){
        long now=mc.world.getTime();
        for(var p:mc.world.getPlayers()){
            String d=dev.sangwoo.celestialfall.client.stand.DiamondPunch.describe(p.getUuid(),0);if(d==null)continue;
            String shape=d.substring(d.indexOf(',')+1);
            if(!shape.equals(dpunchSeen.put(p.getUuid(),shape)))note(String.format(Locale.ROOT,"%s punch (age,landed,struck,did,stopped,sounds,dropped): %s, ready in %d%s",p==mc.player?"my":name(p.getUuid())+"'s",d,
                dev.sangwoo.celestialfall.client.stand.DiamondPunch.ready(p.getUuid())-now,p==mc.player?", "+dev.sangwoo.celestialfall.client.stand.DiamondPunch.predictedDescribe(p.getUuid()):""));
        }
        StringBuilder f=new StringBuilder();
        for(var e:mc.world.getEntitiesByClass(net.minecraft.entity.LivingEntity.class,mc.player.getBoundingBox().expand(48),x->true)){
            String fd=dev.sangwoo.celestialfall.client.stand.DiamondPunch.flungDescribe(e.getId(),0);if(fd==null)continue;
            var fl=dev.sangwoo.celestialfall.client.stand.DiamondPunch.flungOf(e.getId());var h=fl==null?null:fl.home();
            // (another's body dragged home is drawn on the piece's way here, off where the game has them: DiamondPunch.offset)
            var dragged=dev.sangwoo.celestialfall.client.stand.DiamondPunch.offset(e,0);
            f.append(String.format(Locale.ROOT,"[%s: %s%s%s]",e==mc.player?"me":e instanceof net.minecraft.entity.player.PlayerEntity q?q.getGameProfile().getName():e.getType().getUntranslatedName(),fd,
                h==null?"":String.format(Locale.ROOT,", %.2f flat %.2f up from where struck",Math.hypot(e.getX()-h.x,e.getZ()-h.z),e.getY()-h.y),
                dragged==null?"":String.format(Locale.ROOT,", drawn %.2f off where the game draws them, %.2f flat from where struck",dragged.length(),Math.hypot(e.getLerpedPos(0).x+dragged.x-h.x,e.getLerpedPos(0).z+dragged.z-h.z))));
        }
        if(f.length()>0&&age%2==0)note("thrown: "+f);
        String drag=dev.sangwoo.celestialfall.client.stand.DiamondPunch.dragDescribe();
        if(!drag.equals(dpunchDrag)){dpunchDrag=drag;note(String.format(Locale.ROOT,"my drag home %s at %.2f %.2f %.2f",drag,mc.player.getX(),mc.player.getY(),mc.player.getZ()));}
        float shake=dev.sangwoo.celestialfall.client.stand.DiamondPunch.shake(0);
        if(shake>0&&dpunchShake<=0)note(String.format(Locale.ROOT,"camera shake from it %.2f",shake));
        dpunchShake=shake;
        if(caster)return;
        // the watcher: a perfect guard, F as the caster's punch drawn here is 0.45 s in, for 14 ticks (its window is the 5
        // ticks after the guard goes up: the first check pressed at 0.35 s, the guard up on the server 6 ticks before the blow)
        var c=mc.world.getPlayers().stream().filter(q->q!=mc.player).findFirst().orElse(null);
        if(Files.exists(OUT.resolve("pguard"))&&c!=null){var cp=dev.sangwoo.celestialfall.client.stand.DiamondPunch.of(c.getUuid());
            if(cp!=null&&cp.start!=dpguardSeen&&dpguardUntil==0&&cp.age(0)>=.45f&&cp.age(0)<.6f){dpguardSeen=cp.start;face();key(GLFW_KEY_F,true);dpguardUntil=age+14;
                note(String.format(Locale.ROOT,"press F (a perfect guard): the caster's punch from server tick %d, %.2f s in here",cp.start,cp.age(0)));}}
        if(dpguardUntil>0&&age>=dpguardUntil){key(GLFW_KEY_F,false);dpguardUntil=0;note("release F");}
    }
    private final java.util.Map<java.util.UUID,Boolean> dmodeSeen=new java.util.HashMap<>();private int dmodeHeard;private float dmodeHealth=-1;
    /**
     * Crazy Diamond's restoration mode as this client has it (2.172.0, MP_ONLY=diamondmode): each player's mode as it
     * changes (drawn here, and the tracked bit; this client's own with its presses on their way), every second their
     * aura's yellow, each switch heard here (whose, on or off, how loud), and this client's own health as it changes.
     */
    private void diamondModeWatch(){
        for(var p:mc.world.getPlayers()){
            boolean cd=dev.sangwoo.celestialfall.stand.StandManager.crazyDiamond(p);
            if(!cd&&!dmodeSeen.containsKey(p.getUuid()))continue;
            boolean on=dev.sangwoo.celestialfall.client.stand.DiamondMode.on(p);
            Boolean was=dmodeSeen.put(p.getUuid(),on);
            if(was==null||was!=on)note(String.format(Locale.ROOT,"%s restoration mode %s (the bit %s)%s",p==mc.player?"my":name(p.getUuid())+"'s",on?"on":"off",
                ((dev.sangwoo.celestialfall.stand.StandHolder)p).botand$isRestoring(),p==mc.player?", "+dev.sangwoo.celestialfall.client.stand.DiamondMode.describe():""));
            if(age%20==0&&cd)note(String.format(Locale.ROOT,"%s aura yellow %.2f, the stand %s",p==mc.player?"my":name(p.getUuid())+"'s",dev.sangwoo.celestialfall.client.stand.DiamondMode.amount(p,0),
                ((dev.sangwoo.celestialfall.stand.StandHolder)p).botand$isStandOut()?"out":"in"));
        }
        var heard=dev.sangwoo.celestialfall.client.stand.DiamondMode.heard();int count=dev.sangwoo.celestialfall.client.stand.DiamondMode.heardCount;
        for(int i=Math.max(0,heard.size()-(count-dmodeHeard));i<heard.size();i++)note("switch heard: "+heard.get(i));
        dmodeHeard=count;
        float h=mc.player.getHealth();
        if(dmodeHealth>=0&&Math.abs(h-dmodeHealth)>1e-3f)note(String.format(Locale.ROOT,"my health %.1f -> %.1f",dmodeHealth,h));
        dmodeHealth=h;
    }
    private final java.util.Map<java.util.UUID,String> dtSeen=new java.util.HashMap<>(),dtFlights=new java.util.HashMap<>();private String dtMarks="",dtSpeedSeen="";private float dtBlind,dtBlindMost;private int dtBlindFrom;private boolean dtListening;
    /**
     * Crazy Diamond's T as this client has it (2.173.0, MP_ONLY=diamondt): each player's splash and bottle as drawn here
     * as they change (how it came, landed, on whom, what it did, stopped; its presses, flights, hits, how it ended, the
     * prediction's counters), its shards' flights as they change (how far along, what they did), the blood on everyone
     * here (whose, how old, on which side), each of its sounds as it starts here, this client's own screen of blood (when
     * it comes, how much, how long) and how fast it may walk against its base as that changes.
     */
    private void diamondBloodWatch(){
        if(!dtListening&&mc.getSoundManager()!=null){dtListening=true;mc.getSoundManager().registerListener((sound,set)->{
            String id=sound.getId().getPath();if(!id.startsWith("crazy_diamond_blood")&&!id.startsWith("crazy_diamond_bottle")&&!id.startsWith("crazy_diamond_shard")&&!id.equals("stand_arrow_cloth_2"))return;
            note(String.format(Locale.ROOT,"sound %s heard (volume %.2f, %.1f blocks off)",id,sound.getVolume(),Math.sqrt(mc.player.squaredDistanceTo(sound.getX(),sound.getY(),sound.getZ()))));});}
        for(var p:mc.world.getPlayers()){
            String d=dev.sangwoo.celestialfall.client.stand.DiamondBlood.describe(p.getUuid(),0);
            if(d.startsWith("splash=none bottle=none"))continue;
            // the shape without the clocks (seconds)
            String shape=d.replaceAll("@[0-9.]+","");
            if(!shape.equals(dtSeen.put(p.getUuid(),shape)))note(String.format(Locale.ROOT,"%s T: %s, splash ready in %d, bottle ready in %d, shards left %d",p==mc.player?"my":name(p.getUuid())+"'s",d,
                dev.sangwoo.celestialfall.client.stand.DiamondBlood.splashReady(p.getUuid())-mc.world.getTime(),dev.sangwoo.celestialfall.client.stand.DiamondBlood.bottleReady(p.getUuid())-mc.world.getTime(),
                dev.sangwoo.celestialfall.client.stand.DiamondBlood.shardsLeft(p.getUuid())));
            String fl=dev.sangwoo.celestialfall.client.stand.DiamondBlood.flightsDescribe(p.getUuid(),0);
            String flShape=fl.replaceAll(":[0-9.]+","");
            if(!flShape.equals(dtFlights.put(p.getUuid(),flShape)))note((p==mc.player?"my":name(p.getUuid())+"'s")+" shards in flight:"+fl);
        }
        StringBuilder marks=new StringBuilder();
        for(var e:mc.world.getEntitiesByClass(net.minecraft.entity.LivingEntity.class,mc.player.getBoundingBox().expand(48),x->true))
            for(var m:dev.sangwoo.celestialfall.client.stand.DiamondBlood.marksOn(e))marks.append(String.format(Locale.ROOT," [%s on %s, side %.0f]",name(m.user()),e==mc.player?"me":e.getName().getString(),m.side()));
        if(!marks.toString().equals(dtMarks)){dtMarks=marks.toString();note("blood here:"+(marks.length()==0?" none":marks));}
        float b=dev.sangwoo.celestialfall.client.stand.DiamondBlood.blind(0);
        if(b>0&&dtBlind==0){dtBlindFrom=age;dtBlindMost=0;}
        dtBlindMost=Math.max(dtBlindMost,b);
        if(b==0&&dtBlind>0)note(String.format(Locale.ROOT,"my screen covered with blood for %d ticks (at most %.2f)",age-dtBlindFrom,dtBlindMost));
        if(b>0&&dtBlind==0)note(String.format(Locale.ROOT,"my screen covered with blood (%.2f)",b));
        dtBlind=b;
        var speed=mc.player.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MOVEMENT_SPEED);
        String sp=String.format(Locale.ROOT,"x%.2f",speed.getValue()/speed.getBaseValue());
        if(!sp.equals(dtSpeedSeen)){dtSpeedSeen=sp;note("my speed "+sp);}
    }
    private final java.util.Map<java.util.UUID,String> beatsSeen=new java.util.HashMap<>();private boolean beatCamera,beatDrawn;private float beatHealth=-1;private long beatHealthAt;
    /**
     * Gold Experience's beatdown as this client has it (2.150.0, MP_ONLY=goldbeat): each player's beatdown as it changes
     * (its punch, whether a cutscene came of it, its end), whether this client's camera is the cutscene's, whether its
     * sound plays here, where this client draws itself while it is the one struck, and its own health as it goes down.
     */
    private void goldBeatWatch(){
        for(var p:mc.world.getPlayers()){
            String beat=dev.sangwoo.celestialfall.client.stand.GoldBeatdown.describe(p,0);if(beat==null)continue;
            String shape=beat.substring(beat.indexOf(',')+1,beat.lastIndexOf(','));
            if(!shape.equals(beatsSeen.put(p.getUuid(),shape))){
                var b=dev.sangwoo.celestialfall.client.stand.GoldBeatdown.of(p.getUuid());
                note((p==mc.player?"my":name(p.getUuid())+"'s")+" beatdown (age,scene,ended,cut,landed,met,broke,stopped): "+beat+", ready in "+(dev.sangwoo.celestialfall.client.stand.GoldBeatdown.ready(p.getUuid())-mc.world.getTime())
                    +(b!=null&&b.voice()!=null?", its sound "+(mc.getSoundManager().isPlaying(b.voice())?"playing":"queued or over"):", no sound of it here"));
            }
        }
        boolean camera=dev.sangwoo.celestialfall.client.stand.GoldBeatdown.cinematic()!=null;
        if(camera!=beatCamera){beatCamera=camera;note("my camera is "+(camera?"the cutscene's":"my own again")+String.format(Locale.ROOT,", held %s, action locked %s",dev.sangwoo.celestialfall.client.stand.GoldBeatdown.holds(mc.player),dev.sangwoo.celestialfall.client.CombatClient.actionLocked()));}
        var shown=dev.sangwoo.celestialfall.client.stand.GoldBeatdown.shown(mc.player,0);
        if((shown!=null)!=beatDrawn){beatDrawn=shown!=null;note(beatDrawn?"I am drawn where the cutscene shows me":String.format(Locale.ROOT,"I am drawn where I am again, at %.2f %.2f %.2f",mc.player.getX(),mc.player.getY(),mc.player.getZ()));}
        if(shown!=null&&age%100==0)note(String.format(Locale.ROOT,"drawn %.2f blocks up and %.2f along from where I am, leaning %.0f",shown.feet().y-mc.player.getY(),Math.hypot(shown.feet().x-mc.player.getX(),shown.feet().z-mc.player.getZ()),shown.lean()));
        float h=mc.player.getHealth();
        if(beatHealth>=0&&h<beatHealth-1e-3f&&(beatHealth-h>2||age-beatHealthAt>=100)){note(String.format(Locale.ROOT,"my health down to %.1f",h));beatHealthAt=age;}
        beatHealth=h;
    }
    private final java.util.Map<java.util.UUID,String> dBeatsSeen=new java.util.HashMap<>();private boolean dBeatCamera,dBeatDrawn,dBeatHeld,dEvadeTried,dBeatFlying,dRockEvadeTried,dRockEarlyTried;private String dRockSeen="none";private float dBeatHealth=-1;private long dBeatHealthAt;private int dEvadeKeyUntil;private net.minecraft.util.math.Vec3d dBeatWhere;
    /**
     * Crazy Diamond's beatdown as this client has it (2.176.0, MP_ONLY=diamondg): each player's beatdown as it changes
     * (age,scene,ended,cut,landed,met,broke,stopped,killed), when it is ready again and how the caster's prediction went
     * ("glow@tick" its glow drawn here, "here" its punch drawn here and not yet bound, "bound", "word" the server's only);
     * this client's camera (the cutscene's or its own), whether it is held (its movement), where it draws itself (2.180.0:
     * pinned against the rock, burst with it, closed in Angelo's rock), the rock round it as this client knows it (when it
     * closed, when it crumbles, whether it holds it), where the server puts it, its health; while the caster asks
     * (OUT/beatevade), the watcher presses C once as the rush holds it (the evasive must not take it out) and once more a
     * second into the rock (it takes it out at once).
     */
    private void diamondBeatWatch(){
        for(var p:mc.world.getPlayers()){
            String beat=dev.sangwoo.celestialfall.client.stand.DiamondBeatdown.describe(p,0);if(beat==null)continue;
            String shape=beat.substring(beat.indexOf(',')+1);
            if(!shape.equals(dBeatsSeen.put(p.getUuid(),shape)))
                note((p==mc.player?"my":name(p.getUuid())+"'s")+" diamond beatdown (age,scene,ended,cut,landed,met,broke,stopped,killed): "+beat+", ready in "+(dev.sangwoo.celestialfall.client.stand.DiamondBeatdown.ready(p.getUuid())-mc.world.getTime())
                    +", "+dev.sangwoo.celestialfall.client.stand.DiamondBeatdown.predictedDescribe(p.getUuid()));
        }
        boolean camera=dev.sangwoo.celestialfall.client.stand.DiamondBeatdown.cinematic()!=null;
        if(camera!=dBeatCamera){dBeatCamera=camera;note("my camera is "+(camera?"the cutscene's":"my own again")+String.format(Locale.ROOT,", held %s, action locked %s",dev.sangwoo.celestialfall.client.stand.DiamondBeatdown.holds(mc.player),CombatClient.actionLocked()));}
        var shown=dev.sangwoo.celestialfall.client.stand.DiamondBeatdown.shown(mc.player,0);
        if((shown!=null)!=dBeatDrawn){dBeatDrawn=shown!=null;note(dBeatDrawn?"I am drawn where the beatdown shows me":String.format(Locale.ROOT,"I am drawn where I am again, at %.2f %.2f %.2f",mc.player.getX(),mc.player.getY(),mc.player.getZ()));}
        if(shown!=null&&age%40==0)note(String.format(Locale.ROOT,"drawn %.2f blocks up and %.2f along from where I am, leaning %.0f",shown.feet().y-mc.player.getY(),Math.hypot(shown.feet().x-mc.player.getX(),shown.feet().z-mc.player.getZ()),shown.lean()));
        // (2.180.0) burst with the rock off the last blow and closed in Angelo's rock, as this client draws it; the rock round it
        var run=dev.sangwoo.celestialfall.client.stand.DiamondBeatdown.running(mc.player);
        float beatAge=run==null?-1:run.age(0);
        boolean flying=shown!=null&&beatAge>=7.14f&&beatAge<8.62f;
        if(flying!=dBeatFlying){dBeatFlying=flying;
            if(flying)note(String.format(Locale.ROOT,"I am drawn burst off the rock with the last blow at %.2f s, %.2f blocks from where I am",beatAge,shown.feet().distanceTo(mc.player.getPos())));
            else if(shown!=null)note(String.format(Locale.ROOT,"I am drawn closed in the rock at %.2f s, %.2f blocks from where I am (%.2f up), leaning %.0f",beatAge,shown.feet().distanceTo(mc.player.getPos()),shown.feet().y-mc.player.getY(),shown.lean()));}
        String rock=dev.sangwoo.celestialfall.client.stand.DiamondBeatdown.rockDescribe(mc.player,0);
        String rockShape=rock.indexOf(',')<0?rock:rock.substring(rock.indexOf(',',rock.indexOf(',')+1)+1);
        if(!rockShape.equals(dRockSeen)){dRockSeen=rockShape;note("the rock round me (since,freed,encased): "+rock+String.format(Locale.ROOT,", held %s, at %.2f %.2f %.2f",dev.sangwoo.celestialfall.client.stand.DiamondBeatdown.holds(mc.player),mc.player.getX(),mc.player.getY(),mc.player.getZ()));}
        if(run!=null&&dBeatWhere!=null&&mc.player.getPos().distanceTo(dBeatWhere)>2)note(String.format(Locale.ROOT,"the server put me %.2f blocks off at %.2f s, at %.2f %.2f %.2f",mc.player.getPos().distanceTo(dBeatWhere),beatAge,mc.player.getX(),mc.player.getY(),mc.player.getZ()));
        dBeatWhere=mc.player.getPos();
        boolean held=dev.sangwoo.celestialfall.client.stand.DiamondBeatdown.holds(mc.player);
        if(held!=dBeatHeld){dBeatHeld=held;note("held by the beatdown here: "+held+(run==null?"":String.format(Locale.ROOT," (at %.2f s)",beatAge)));}
        // the evasive as the rush holds them: C once, mid-rush; it must not take them out
        if(Files.exists(OUT.resolve("beatevade"))){
            if(!dEvadeTried&&run!=null&&beatAge>3.5f&&beatAge<6f){
                dEvadeTried=true;key(GLFW_KEY_C,true);dEvadeKeyUntil=age+1;
                note(String.format(Locale.ROOT,"press C as the rush holds me at %.2f s: ",beatAge)+dev.sangwoo.celestialfall.client.engine.EngineClient.describe()+", it goes: "+dev.sangwoo.celestialfall.client.engine.EngineClient.evades());}
            // (2.180.0) in the rock: once as the cutscene still has it (the key does nothing: none gets out of a cutscene),
            // once more after the cutscene has ended (the evasive takes it out of the rock at once)
            if(!dRockEvadeTried&&dEvadeKeyUntil==0&&rock.indexOf(',')>0&&rock.endsWith(",1")){
                float since=Float.parseFloat(rock.substring(0,rock.indexOf(',')));
                boolean early=!dRockEarlyTried&&since>.5f&&run!=null,late=since>1.6f&&run==null;
                if(early||late){if(early)dRockEarlyTried=true;else dRockEvadeTried=true;key(GLFW_KEY_C,true);dEvadeKeyUntil=age+1;
                    note(String.format(Locale.ROOT,"press C in the rock %.2f s after it closed, %s: ",since,early?"the cutscene still on":"the cutscene over")+dev.sangwoo.celestialfall.client.engine.EngineClient.describe()+", it goes: "+CombatClient.dashInput());}
            }
        }else{dEvadeTried=false;dRockEvadeTried=false;dRockEarlyTried=false;}
        if(dEvadeKeyUntil>0&&age>=dEvadeKeyUntil){key(GLFW_KEY_C,false);dEvadeKeyUntil=0;}
        if(dEvadeKeyUntil==0&&dEvadeTried&&age%5==0&&dev.sangwoo.celestialfall.client.engine.EngineClient.evadingHere())note(String.format(Locale.ROOT,"evading here at %.2f %.2f %.2f (held %s)",mc.player.getX(),mc.player.getY(),mc.player.getZ(),held));
        float h=mc.player.getHealth();
        if(dBeatHealth>=0&&h<dBeatHealth-1e-3f&&(dBeatHealth-h>2||age-dBeatHealthAt>=40)){note(String.format(Locale.ROOT,"my health down to %.1f",h));dBeatHealthAt=age;}
        dBeatHealth=h;
    }
    private final java.util.Map<java.util.UUID,String> sBeatsSeen=new java.util.HashMap<>();private boolean sBeatCamera,sBeatDrawn,sBeatHeld,sEvadeTried,sBeatSewn;private float sBeatHealth=-1;private long sBeatHealthAt;private int sEvadeKeyUntil;private net.minecraft.util.math.Vec3d sBeatWhere;
    /**
     * Stone Free's beatdown as this client has it (2.212.0, MP_ONLY=stoneg): each player's beatdown as it changes
     * (age,scene,ended,cut,landed,met,broke,stopped,killed,wall), when it is ready again and how the caster's prediction
     * went ("glow@tick" its glow drawn here, "here" its punch drawn here and not yet bound, "bound", "word" the server's
     * only); this client's camera (the cutscene's or its own), whether it is held, where it draws itself (thrown up,
     * sewn: how far from where it is and how high), where the server puts it, its health; while the caster asks
     * (OUT/beatevade), the watcher presses C once as the rush holds it (the evasive must not take it out).
     */
    private void stoneBeatWatch(){
        for(var p:mc.world.getPlayers()){
            String beat=dev.sangwoo.celestialfall.client.stand.StoneBeatdown.describe(p,0);if(beat==null)continue;
            String shape=beat.substring(beat.indexOf(',')+1);
            if(!shape.equals(sBeatsSeen.put(p.getUuid(),shape)))
                note((p==mc.player?"my":name(p.getUuid())+"'s")+" stone beatdown (age,scene,ended,cut,landed,met,broke,stopped,killed,wall): "+beat+", ready in "+(dev.sangwoo.celestialfall.client.stand.StoneBeatdown.ready(p.getUuid())-mc.world.getTime())
                    +", "+dev.sangwoo.celestialfall.client.stand.StoneBeatdown.predictedDescribe(p.getUuid()));
        }
        boolean camera=dev.sangwoo.celestialfall.client.stand.StoneBeatdown.cinematic()!=null;
        if(camera!=sBeatCamera){sBeatCamera=camera;note("my camera is "+(camera?"the cutscene's":"my own again")+String.format(Locale.ROOT,", held %s, action locked %s",dev.sangwoo.celestialfall.client.stand.StoneBeatdown.holds(mc.player),CombatClient.actionLocked()));}
        var shown=dev.sangwoo.celestialfall.client.stand.StoneBeatdown.shown(mc.player,0);
        if((shown!=null)!=sBeatDrawn){sBeatDrawn=shown!=null;note(sBeatDrawn?"I am drawn where the beatdown shows me":String.format(Locale.ROOT,"I am drawn where I am again, at %.2f %.2f %.2f",mc.player.getX(),mc.player.getY(),mc.player.getZ()));}
        if(shown!=null&&age%40==0)note(String.format(Locale.ROOT,"drawn %.2f blocks up and %.2f along from where I am, leaning %.0f",shown.feet().y-mc.player.getY(),Math.hypot(shown.feet().x-mc.player.getX(),shown.feet().z-mc.player.getZ()),shown.lean()));
        var run=dev.sangwoo.celestialfall.client.stand.StoneBeatdown.running(mc.player);
        float beatAge=run==null?-1:run.age(0);
        // sewn (on the wall or the ground) as this client draws it, against where the server has it
        boolean sewn=shown!=null&&run!=null&&beatAge>=9.03f;// StoneBeatdown.SLAM and a tenth
        if(sewn!=sBeatSewn){sBeatSewn=sewn;
            if(sewn)note(String.format(Locale.ROOT,"I am drawn sewn at %.2f s (%s), %.2f blocks from where I am (%.2f up), leaning %.0f, at %.2f %.2f %.2f",beatAge,run.wall()?"to the wall":"to the ground",shown.feet().distanceTo(mc.player.getPos()),shown.feet().y-mc.player.getY(),shown.lean(),mc.player.getX(),mc.player.getY(),mc.player.getZ()));}
        if(run!=null&&sBeatWhere!=null&&mc.player.getPos().distanceTo(sBeatWhere)>2)note(String.format(Locale.ROOT,"the server put me %.2f blocks off at %.2f s, at %.2f %.2f %.2f",mc.player.getPos().distanceTo(sBeatWhere),beatAge,mc.player.getX(),mc.player.getY(),mc.player.getZ()));
        sBeatWhere=mc.player.getPos();
        boolean held=dev.sangwoo.celestialfall.client.stand.StoneBeatdown.holds(mc.player);
        if(held!=sBeatHeld){sBeatHeld=held;note("held by the beatdown here: "+held+(run==null?"":String.format(Locale.ROOT," (at %.2f s)",beatAge))+String.format(Locale.ROOT,", at %.2f %.2f %.2f, on the ground %s",mc.player.getX(),mc.player.getY(),mc.player.getZ(),mc.player.isOnGround()));}
        // the evasive as the rush holds them: C once, mid-rush; it must not take them out
        if(Files.exists(OUT.resolve("beatevade"))){
            if(!sEvadeTried&&run!=null&&beatAge>4f&&beatAge<6f){
                sEvadeTried=true;key(GLFW_KEY_C,true);sEvadeKeyUntil=age+1;
                note(String.format(Locale.ROOT,"press C as the rush holds me at %.2f s: ",beatAge)+dev.sangwoo.celestialfall.client.engine.EngineClient.describe()+", it goes: "+dev.sangwoo.celestialfall.client.engine.EngineClient.evades());}
        }else sEvadeTried=false;
        if(sEvadeKeyUntil>0&&age>=sEvadeKeyUntil){key(GLFW_KEY_C,false);sEvadeKeyUntil=0;}
        if(sEvadeKeyUntil==0&&sEvadeTried&&age%5==0&&dev.sangwoo.celestialfall.client.engine.EngineClient.evadingHere())note(String.format(Locale.ROOT,"evading here at %.2f %.2f %.2f (held %s)",mc.player.getX(),mc.player.getY(),mc.player.getZ(),held));
        float h=mc.player.getHealth();
        if(sBeatHealth>=0&&h<sBeatHealth-1e-3f&&(sBeatHealth-h>2||age-sBeatHealthAt>=40)){note(String.format(Locale.ROOT,"my health down to %.1f",h));sBeatHealthAt=age;}
        sBeatHealth=h;
    }
    private final java.util.Map<java.util.UUID,String> livesSeen=new java.util.HashMap<>();private float lifeHealth=-1;private String lifeHand;private int lifeMissing;private boolean lifeDown,lifeStriking;private int lifeStrikeAt;
    /**
     * Gold Experience's T as this client has it (2.151.0, MP_ONLY=goldlife): each player's T as it changes (frog or
     * punch, reflected blows, landed on whom, guarded, the part and its fly), when it is ready again, this client's own
     * health, what its own main hand holds, each fly here (whose, which part, where it is drawn about its owner, whether
     * this client can hit it), which parts of each body are flies, who lies knocked down; the watcher strikes at the
     * caster while the caster asks (OUT/strike).
     */
    private void goldLifeWatch(){
        for(var p:mc.world.getPlayers()){
            String life=dev.sangwoo.celestialfall.client.stand.GoldLife.describe(p.getUuid(),0);if(life==null)continue;
            String[] v=life.split(",");String shape=v[0];for(int i=2;i<v.length;i++)shape+=","+v[i];
            if(!shape.equals(livesSeen.put(p.getUuid(),shape)))note((p==mc.player?"my":name(p.getUuid())+"'s")+" T (frog,age,early,reflected,landed,struck,guarded,part,fly,stopped): "+life+", ready in "+(dev.sangwoo.celestialfall.client.stand.GoldLife.ready(p.getUuid())-mc.world.getTime()));
        }
        float h=mc.player.getHealth();
        if(lifeHealth>=0&&Math.abs(h-lifeHealth)>1e-3f)note(String.format(Locale.ROOT,"my health %.1f -> %.1f",lifeHealth,h));
        lifeHealth=h;
        var held=mc.player.getMainHandStack();String hand=held.isEmpty()?"nothing":net.minecraft.registry.Registries.ITEM.getId(held.getItem())+" x"+held.getCount();
        if(!hand.equals(lifeHand)){note("my main hand holds "+hand);lifeHand=hand;}
        for(var e:mc.world.getEntities()){
            if(e instanceof dev.sangwoo.celestialfall.stand.GoldFlyEntity fly&&age%20==0){
                var at=dev.sangwoo.celestialfall.client.stand.GoldLife.flyAt(fly,0);var o=mc.world.getEntityById(fly.ownerId());
                if(at!=null&&o instanceof net.minecraft.entity.LivingEntity lo){var f=net.minecraft.util.math.Vec3d.fromPolar(0,dev.sangwoo.celestialfall.stand.GoldFlyEntity.facing(lo));var right=new net.minecraft.util.math.Vec3d(-f.z,0,f.x);var d=at.subtract(o.getPos());
                    var syncd=fly.getPos().add(0,fly.getHeight()/2,0);
                    note(String.format(Locale.ROOT,"a fly of %s here: part %d, drawn %.2f ahead %.2f right %.2f up of it, %.2f blocks from where the server put it, I can hit it %s, crosshair on it %s; world %d, drawn at %.2f %.2f %.2f, the entity at %.2f %.2f %.2f, its owner at %.2f %.2f %.2f head %.1f, age %.1f (by the world's time %d), heading %.1f",
                        o==mc.player?"mine":o.getName().getString(),fly.part(),d.dotProduct(f),d.dotProduct(right),d.y,at.distanceTo(syncd),fly.canHit(),
                        mc.crosshairTarget instanceof net.minecraft.util.hit.EntityHitResult hit&&hit.getEntity()==fly,
                        mc.world.getTime(),at.x,at.y,at.z,syncd.x,syncd.y,syncd.z,o.getX(),o.getY(),o.getZ(),lo.getHeadYaw(),fly.clientAge(0),mc.world.getTime()-fly.born(),fly.clientHeading));}
            }
        }
        int theirs=0;for(var p:mc.world.getPlayers())theirs|=dev.sangwoo.celestialfall.client.stand.GoldLife.missing(p)<<(p==mc.player?0:8);
        if(theirs!=lifeMissing){note(String.format(Locale.ROOT,"parts that are flies: mine %d, the other's %d",theirs&255,theirs>>8));lifeMissing=theirs;}
        boolean anyDown=false;String who="";for(var p:mc.world.getPlayers())if(dev.sangwoo.celestialfall.client.stand.GoldLife.down(p)){anyDown=true;who=p==mc.player?"I":p.getGameProfile().getName();}
        if(anyDown!=lifeDown){note(anyDown?who+" knocked down here":"no one knocked down here");lifeDown=anyDown;}
        // the watcher strikes at the caster while asked
        if(!caster){
            boolean strike=Files.exists(OUT.resolve("strike"));
            if(strike!=lifeStriking){lifeStriking=strike;lifeStrikeAt=age;note(strike?"striking at the caster":"striking no more");}
            if(strike&&(age-lifeStrikeAt)%12==0){face();attack(true);note("strike");}
            if(strike&&(age-lifeStrikeAt)%12==1)attack(false);
        }
    }
    private final java.util.Map<java.util.UUID,String> treesSeen=new java.util.HashMap<>();private float treeHealth=-1;private boolean treeStriking,treeOnIt;private int treeStrikeAt;private long treeBurstSeen=-1;
    /**
     * Gold Experience's H as this client has it (2.152.0, MP_ONLY=goldtree): each player's tree as it changes (age, burst,
     * stopped, the tree's entity, whom it struck, blows turned back), when it is ready again, this client's own health, each
     * tree here (how old by its clock and the world's, whether it turns blows back, its trunk's and a twig's size, where),
     * this client's own height as it is flung, whether its crosshair is on the tree; the watcher strikes before it while asked.
     */
    private void goldTreeWatch(){
        for(var p:mc.world.getPlayers()){
            String tree=dev.sangwoo.celestialfall.client.stand.GoldTree.describe(p.getUuid(),0);if(tree==null)continue;
            String[] v=tree.split(",");String shape=v[1]+","+v[2]+","+v[3]+","+v[4]+","+v[5];
            if(!shape.equals(treesSeen.put(p.getUuid(),shape)))note((p==mc.player?"my":name(p.getUuid())+"'s")+" tree (age,burst,stopped,tree,hits,turned): "+tree+", ready in "+(dev.sangwoo.celestialfall.client.stand.GoldTree.ready(p.getUuid())-mc.world.getTime()));
            var t=dev.sangwoo.celestialfall.client.stand.GoldTree.of(p.getUuid());
            if(p==mc.player&&t!=null&&t.burst()){float since=t.age(0)-dev.sangwoo.celestialfall.client.stand.GoldTree.BURST;
                if(t.start!=treeBurstSeen&&since>=0){treeBurstSeen=t.start;}
                if(since>=0&&since<2&&age%2==0){var f=net.minecraft.util.math.Vec3d.fromPolar(0,t.yaw);var d=mc.player.getPos().subtract(t.spot);
                    note(String.format(Locale.ROOT,"I am flung: %.2f up over where I stood, %.2f on, on the ground %s",d.y,d.x*f.x+d.z*f.z,mc.player.isOnGround()));}}
        }
        float h=mc.player.getHealth();
        if(treeHealth>=0&&Math.abs(h-treeHealth)>1e-3f)note(String.format(Locale.ROOT,"my health %.1f -> %.1f",treeHealth,h));
        treeHealth=h;
        for(var e:mc.world.getEntities())if(e instanceof dev.sangwoo.celestialfall.stand.GoldTreeEntity g&&age%10==0)
            note(String.format(Locale.ROOT,"a tree here: age %.1f (the world's %d), turns blows back %s, trunk %.3f, twig %.3f, at %.2f %.2f %.2f, mine %s",g.clientAge(0),g.age(),g.standing(),
                dev.sangwoo.celestialfall.client.stand.GoldTreeGrowth.size(g.clientAge(0),g.witherAt()-g.born(),0,0),dev.sangwoo.celestialfall.client.stand.GoldTreeGrowth.size(g.clientAge(0),g.witherAt()-g.born(),3,5),g.getX(),g.getY(),g.getZ(),g.ownedBy(mc.player)));
        boolean on=mc.crosshairTarget instanceof net.minecraft.util.hit.EntityHitResult hit&&hit.getEntity() instanceof dev.sangwoo.celestialfall.stand.GoldTreeEntity;
        if(on!=treeOnIt){note(on?"my crosshair is on a tree":"my crosshair is off the tree");treeOnIt=on;}
        // the watcher strikes before it (at the tree) while asked
        if(!caster){
            boolean strike=Files.exists(OUT.resolve("strike"));
            if(strike!=treeStriking){treeStriking=strike;treeStrikeAt=age;note(strike?"striking before me":"striking no more");}
            if(strike&&(age-treeStrikeAt)%12==0){BotandCamera.STATE.yaw=180;BotandCamera.STATE.pitch=12;attack(true);note("strike (crosshair on "+(mc.crosshairTarget instanceof net.minecraft.util.hit.EntityHitResult x?x.getEntity().getName().getString():"nothing")+")");}
            if(strike&&(age-treeStrikeAt)%12==1)attack(false);
        }
    }
    private final java.util.Map<java.util.UUID,String> healsSeen=new java.util.HashMap<>();private float goldHealth=-1;
    /**
     * Gold Experience's healing as this client has it (2.149.0, MP_ONLY=goldheal): each player's healing as it changes
     * (which, what its hand touched and healed, how many blows, whether let go or stopped), when it is ready again, and
     * this client's own health as it goes up.
     */
    private void goldHealWatch(){
        for(var p:mc.world.getPlayers()){
            String heal=dev.sangwoo.celestialfall.client.stand.GoldHeal.describe(p.getUuid(),0);if(heal==null)continue;
            String[] v=heal.split(",");String shape=v[0]+","+v[2]+","+v[3]+","+v[4]+","+v[6]+","+v[7]+(v[0].equals("1")?","+(Integer.parseInt(v[5])/5):"");
            if(!shape.equals(healsSeen.put(p.getUuid(),shape)))note((p==mc.player?"my":name(p.getUuid())+"'s")+" healing (self,age,touched,whom,healed,sounds,ended,stopped): "+heal+", ready in "+(dev.sangwoo.celestialfall.client.stand.GoldHeal.ready(p.getUuid())-mc.world.getTime())
                +String.format(Locale.ROOT,", my speed %.4f",mc.player.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MOVEMENT_SPEED)));
        }
        float h=mc.player.getHealth();
        if(goldHealth>=0&&h>goldHealth+1e-3f&&(h-goldHealth>1.5f||age%10==0))note(String.format(Locale.ROOT,"my health up to %.1f",h));
        goldHealth=h;
    }
    private final java.util.Map<java.util.UUID,String> combosSeen=new java.util.HashMap<>();
    private final java.util.Map<java.util.UUID,String> skinsSeen=new java.util.HashMap<>();private String figuresSeen="";private final long[] drawnSeen=new long[3],spDrawnSeen=new long[2];
    /**
     * Stand skins as this client has them (2.156.0, MP_ONLY=standskin): every player's stand, its tracked skin, the skin
     * this client would draw it in and the one it was last drawn in (when it is out), as they change; the Gold Experience
     * figures in sight and their skins; every second, how many bodies were drawn in each skin since the last.
     */
    private void standSkinWatch(){
        for(var p:mc.world.getPlayers()){
            var h=(dev.sangwoo.celestialfall.stand.StandHolder)p;var drawn=dev.sangwoo.celestialfall.client.stand.GoldPresence.drawnIn(p.getUuid());
            // (2.164.0) Star Platinum's too: the skin this client would draw it in and the one it was last drawn in
            var spDrawn=dev.sangwoo.celestialfall.client.stand.StandPresence.drawnIn(p.getUuid());
            String now=String.format(Locale.ROOT,"stand %s, tracked skin %d, drawn as %s, out %s, last drawn in %s; star platinum drawn as %s, last drawn in %s",h.botand$getStand(),h.botand$standSkin(),
                dev.sangwoo.celestialfall.client.stand.GoldSkin.of(p),h.botand$isStandOut(),drawn==null?"none":drawn,
                dev.sangwoo.celestialfall.client.stand.StarPlatinumSkin.of(p),spDrawn==null?"none":spDrawn);
            if(!now.equals(skinsSeen.put(p.getUuid(),now)))note((p==mc.player?"my":name(p.getUuid())+"'s")+" "+now);
        }
        var figures=new StringBuilder();
        for(var e:mc.world.getEntities()){
            if(e instanceof dev.sangwoo.celestialfall.stand.GoldExperienceEntity g)figures.append(String.format(Locale.ROOT," figure %d in skin %d (%s), stance %s;",g.getId(),g.skin(),dev.sangwoo.celestialfall.client.stand.GoldSkin.of(g.skin()),dev.sangwoo.celestialfall.stand.GoldExperienceStance.NAMES.get(g.stance())));
            if(e instanceof dev.sangwoo.celestialfall.stand.StarPlatinumEntity sp)figures.append(String.format(Locale.ROOT," star platinum figure %d in skin %d (%s), stance %s;",sp.getId(),sp.skin(),dev.sangwoo.celestialfall.client.stand.StarPlatinumSkin.of(sp.skin()),dev.sangwoo.celestialfall.stand.StarPlatinumStance.NAMES.get(sp.stance())));
        }
        if(!figures.toString().equals(figuresSeen)){figuresSeen=figures.toString();note("figures:"+(figuresSeen.isEmpty()?" none":figuresSeen));}
        if(age%20==0){var d=dev.sangwoo.celestialfall.client.stand.GoldExperienceRenderer.DRAWN;
            // (2.162.0) the three bodies: the original, hq and classic
            if(d[0]!=drawnSeen[0]||d[1]!=drawnSeen[1]||d[2]!=drawnSeen[2])note(String.format(Locale.ROOT,"bodies drawn in the last second: its own look %d, hq %d, classic %d",d[0]-drawnSeen[0],d[1]-drawnSeen[1],d[2]-drawnSeen[2]));
            drawnSeen[0]=d[0];drawnSeen[1]=d[1];drawnSeen[2]=d[2];
            // (2.164.0) Star Platinum's two: its own look and (2.166.0) "classic"
            var e=dev.sangwoo.celestialfall.client.stand.StarPlatinumRenderer.DRAWN;
            if(e[0]!=spDrawnSeen[0]||e[1]!=spDrawnSeen[1])note(String.format(Locale.ROOT,"star platinum bodies drawn in the last second: its own look %d, classic %d",e[0]-spDrawnSeen[0],e[1]-spDrawnSeen[1]));
            spDrawnSeen[0]=e[0];spDrawnSeen[1]=e[1];}
    }
    /**
     * Gold Experience's punches as this client hears them (2.154.0, MP_ONLY=goldm1): each player's newest punch as it
     * changes (which, landed, whom it struck, whose guard took it, stopped, its sounds and blows heard), when the attack
     * is ready again after its rest, and this client's own health as it goes down.
     */
    private boolean engineAim,strafing,strafeLeft;private long pguardSeen=-1;private int pguardUntil,evadeUntil;private boolean evadeTried;
    private String engineState,engineCounts,engineDebug,engineFx;private final java.util.Map<java.util.UUID,String> othersEngine=new java.util.HashMap<>();
    /** The caster's camera on the watcher's middle as this client shows it (its interpolated body: as a player aims). */
    private void aimAtOther(){
        var o=mc.world.getPlayers().stream().filter(q->q!=mc.player).findFirst().orElse(null);if(o==null)return;
        var v=o.getPos().add(0,1.0,0).subtract(mc.player.getEyePos());
        BotandCamera.STATE.yaw=(float)Math.toDegrees(Math.atan2(-v.x,v.z));BotandCamera.STATE.pitch=(float)-Math.toDegrees(Math.atan2(v.y,v.horizontalLength()));
    }
    /**
     * The combat engine as this client has it (2.157.0, MP_ONLY=engine): its own state as it changes (strike, guard,
     * stagger, evasive, cooldown), the other's (as told), how its prediction went (EngineClient: presses answered, undone,
     * taken up), the blows its debug view was shown (EngineDebugClient) and the engine's events it heard (DefenseFx); the
     * caster aims at the watcher each tick ("AIM+"); the watcher strafes, raises its guard for a perfect one and presses
     * the dash key for the evasive as asked.
     */
    private void engineWatch(){
        long now=mc.world.getTime();
        var me=CombatClient.snapshot(mc.player.getUuid());
        String state=String.format(Locale.ROOT,"strike %d@%d guard %b (up %d, window %d) staggered %b held %b evading %b (from %d, ready %d) dash %d",
            me.attack(),me.attackStart(),me.guard(),me.guardUpAt(),me.perfectAt(),me.staggered(now),me.locked(now)||HitStunClient.localStunned(),me.evading(now),me.evadeStart(),me.evadeReady(),me.dashStart());
        if(!state.equals(engineState)){engineState=state;note(String.format(Locale.ROOT,"my state at %d (world %d): %s, at %.2f %.2f %.2f",age,now,state,mc.player.getX(),mc.player.getY(),mc.player.getZ()));}
        String desc=dev.sangwoo.celestialfall.client.engine.EngineClient.describe();String counts=desc.substring(desc.indexOf("acked"));
        if(!counts.equals(engineCounts)){engineCounts=counts;note("prediction: "+desc);}
        String debug=dev.sangwoo.celestialfall.client.engine.EngineDebugClient.describe();
        if(!debug.equals(engineDebug)){engineDebug=debug;note("debug view: "+debug);}
        String fx=dev.sangwoo.celestialfall.client.engine.DefenseFx.describe();fx=fx.substring(0,fx.indexOf(" mine"));
        if(!fx.equals(engineFx)){engineFx=fx;note("engine events drawn: "+fx+", my last perfect guard "+String.format(Locale.ROOT,"%.2f",dev.sangwoo.celestialfall.client.engine.DefenseFx.perfectAgo(0))+" s ago");}
        for(var q:mc.world.getPlayers()){if(q==mc.player)continue;var o=CombatClient.snapshot(q.getUuid());
            String os=String.format(Locale.ROOT,"strike %d@%d guard %b staggered %b evading %b (from %d)",o.attack(),o.attackStart(),o.guard(),o.staggered(now),o.evading(now),o.evadeStart());
            if(!os.equals(othersEngine.put(q.getUuid(),os)))note(String.format(Locale.ROOT,"%s's state as told at %d (world %d): %s, drawn at %.2f %.2f %.2f",name(q.getUuid()),age,now,os,q.getX(),q.getY(),q.getZ()));}
        if(caster){if(engineAim)aimAtOther();return;}
        // the watcher: from side to side (A then D, 16 ticks each), facing the caster
        boolean strafe=Files.exists(OUT.resolve("strafe"));
        if(strafe){boolean left=(age/16)%2==0;if(!strafing||left!=strafeLeft){key(GLFW_KEY_A,left);key(GLFW_KEY_D,!left);strafeLeft=left;strafing=true;}}
        else if(strafing){key(GLFW_KEY_A,false);key(GLFW_KEY_D,false);strafing=false;note("strafing stopped");}
        // a perfect guard: the guard key the moment this client sees the caster's next strike begin, for 12 ticks
        var c=mc.world.getPlayers().stream().filter(q->q!=mc.player).findFirst().orElse(null);
        if(Files.exists(OUT.resolve("pguard"))&&c!=null){var cs=CombatClient.snapshot(c.getUuid());
            if(cs.attack()>0&&cs.attackStart()!=pguardSeen&&pguardUntil==0){pguardSeen=cs.attackStart();face();key(GLFW_KEY_F,true);pguardUntil=age+12;
                note(String.format(Locale.ROOT,"press F (a perfect guard): the caster's strike %d began on server tick %d, this client at %d, its blow due on %d",cs.attack(),cs.attackStart(),now,cs.attackStart()+dev.sangwoo.celestialfall.combat.CombatState.WINDUP[cs.attack()]));}}
        if(pguardUntil>0&&age>=pguardUntil){key(GLFW_KEY_F,false);pguardUntil=0;note("release F");}
        // the evasive: the dash key the moment this client knows it is held (pressed whatever its cooldown: refused, it is a dash that cannot go)
        if(Files.exists(OUT.resolve("evade"))){
            if(!evadeTried&&(me.locked(now)||HitStunClient.localStunned())){evadeTried=true;key(GLFW_KEY_C,true);evadeUntil=age+1;
                note("press C (the evasive) held: "+dev.sangwoo.celestialfall.client.engine.EngineClient.describe()+", it goes: "+dev.sangwoo.celestialfall.client.engine.EngineClient.evades());}
        }else evadeTried=false;
        if(evadeUntil>0&&age>=evadeUntil){key(GLFW_KEY_C,false);evadeUntil=0;}
    }
    private String swingSeen,swingCounts;private float swingHealth=-1;
    /**
     * A character's basic attack as this client has it (2.158.0, MP_ONLY=swings): its own swing as its prediction has it
     * (the character's machine on this client's clock: SwingClient.active), as it changes, how the prediction went
     * (EngineClient.describe: presses answered, undone, taken up) and its health as it changes.
     */
    private void swingsWatch(){
        long now=mc.world.getTime();
        var k=dev.sangwoo.celestialfall.client.engine.SwingClient.active();
        if(k!=null){
            var m=k.machine;String sw=k.name+" "+m.swing()+"@"+m.start()+(m.queued()?" kept":"")+" ready "+m.ready();
            if(!sw.equals(swingSeen)){swingSeen=sw;note(String.format(Locale.ROOT,"my swing here at %d (world %d): %s",age,now,sw));}
        }
        String desc=dev.sangwoo.celestialfall.client.engine.EngineClient.describe();
        // (every prediction's counts: presses answered, undone, taken up, left; 2.159.0's first runs printed the last one's only)
        var counts=new StringBuilder();var cm=java.util.regex.Pattern.compile("acked \\d+ undone \\d+ adopted \\d+( left \\d+)?").matcher(desc);
        while(cm.find())counts.append(cm.group()).append(';');
        if(!counts.toString().equals(swingCounts)){swingCounts=counts.toString();note("prediction: "+desc);}
        // (2.160.0) Kageno's casts and the samurai's G as their predictions draw them ahead of the server's word
        if(SKILLS2160){
            spNote("kageno's prediction",dev.sangwoo.celestialfall.client.KagenoCastClient.describe());
            spNote("the samurai's prediction",dev.sangwoo.celestialfall.client.samurai.SamuraiClient.describePrediction());
            spNote("gold experience's prediction",dev.sangwoo.celestialfall.client.stand.GoldCasts.describe());
            spNote("lee so-sang's prediction",dev.sangwoo.celestialfall.client.isosang.IsosangClient.describe());
        }
        float h=mc.player.getHealth();
        if(swingHealth>=0&&Math.abs(h-swingHealth)>1e-3f)note(String.format(Locale.ROOT,"my health %.1f -> %.1f at %d (world %d)",swingHealth,h,age,now));
        swingHealth=h;
    }
    private final java.util.Map<String,String> spSeen=new java.util.HashMap<>();
    /**
     * Star Platinum's skills as this client has them (2.159.0, MP_ONLY=spskills): every player's rush, inhale and time
     * stop as they change (its start here, the server's start of one predicted here, whether it is on), and the
     * predictions of the local player's (EngineClient.describe: their presses answered, undone, taken up).
     */
    private void spWatch(){
        long now=mc.world.getTime();
        for(var p:mc.world.getPlayers()){
            String who=p==mc.player?"my":name(p.getUuid())+"'s";
            var r=dev.sangwoo.celestialfall.client.stand.StandRush.of(p.getUuid());
            var i=dev.sangwoo.celestialfall.client.stand.StandInhale.of(p.getUuid());
            var s=dev.sangwoo.celestialfall.client.stand.StandTimeStop.of(p.getUuid());
            spNote(who+" rush",r==null?"none":r.describe());
            spNote(who+" inhale",i==null?"none":i.describe());
            spNote(who+" time stop",s==null?"none":s.describe());
        }
        // (the caster's own machine as its beatdown glows: whether it may throw the punch as the glow ends, and why)
        if(caster)spNote("my machine's glow",dev.sangwoo.celestialfall.client.stand.StandAttack.describeGlow());
    }
    private void spNote(String what,String now){
        String was=spSeen.put(what,now);
        if(!now.equals(was))note(String.format(Locale.ROOT,"%s at %d (world %d): %s",what,age,mc.world.getTime(),now));
    }
    /** Stone Free's punches as this client hears them (2.222.0, MP_ONLY=stonem1), as diamondComboWatch has Crazy Diamond's; and its sewing as it comes. */
    private void stoneComboWatch(){
        for(var p:mc.world.getPlayers()){
            String combo=dev.sangwoo.celestialfall.client.stand.StoneCombo.describe(p.getUuid(),0);if(combo==null)continue;
            String[] v=combo.split(",");String shape=v[0]+","+v[2]+","+v[3]+","+v[4]+","+v[5]+","+v[6]+","+v[7];
            if(!shape.equals(combosSeen.put(p.getUuid(),shape)))note((p==mc.player?"my":name(p.getUuid())+"'s")+" stone punch (combo,age,landed,struck,guarded,stopped,sounds,blows): "+combo
                +", ready in "+(dev.sangwoo.celestialfall.client.stand.StoneCombo.ready(p.getUuid())-mc.world.getTime()));
        }
        float h=mc.player.getHealth();
        if(goldHealth>=0&&h<goldHealth-1e-3f)note(String.format(Locale.ROOT,"my health down to %.1f",h));
        if(goldHealth>=0&&h>goldHealth+1e-3f)note(String.format(Locale.ROOT,"my health up to %.1f",h));
        goldHealth=h;
    }
    private String cmWas="";
    /**
     * King Crimson's blows as this client has them (2.244.0, MP_ONLY=crimsonm1), each player's, as any of one changes; whether
     * it stands before its user here; what its prediction had to undo or take up; the skills that broke one off (its E, R and T
     * as they begin here); this client's health, whether it is staggered. The watcher presses the keys it is asked for ("WK:").
     */
    private void crimsonComboWatch(){
        long now=mc.world.getTime();
        for(var p:mc.world.getPlayers()){
            var id=p.getUuid();String who=p==mc.player?"my":name(id)+"'s",combo=dev.sangwoo.celestialfall.client.stand.CrimsonCombo.describe(id,0);
            if(combo!=null){
                String[] v=combo.split(",");String shape=v[0]+","+v[2]+","+v[3]+","+v[4]+","+v[5]+","+v[6]+","+v[7];
                if(!shape.equals(combosSeen.put(id,shape)))note(who+" blow at "+now+" (combo,age,landed,struck,guarded,stopped,sounds,blows): "+combo+", ready in "+(dev.sangwoo.celestialfall.client.stand.CrimsonCombo.ready(id)-now)
                    +", its motions here "+dev.sangwoo.celestialfall.client.engine.TimeSkips.describe(id));
            }
            String e=dev.sangwoo.celestialfall.client.stand.CrimsonHeavy.describe(id,0),t=dev.sangwoo.celestialfall.client.stand.CrimsonCounter.describe(id,0),r=dev.sangwoo.celestialfall.client.stand.CrimsonPunch.describe(id,0),h=dev.sangwoo.celestialfall.client.stand.CrimsonErase.describe(id,0);
            String on=(on(e)?" E":"")+(on(t)?" T":"")+(on(r)?" R":"")+(on(h)?" R held":"");
            if(!on.equals(cvSeen.getOrDefault(id,"")))note(who+" skills on at "+now+":"+(on.isEmpty()?" none":on));cvSeen.put(id,on);
        }
        float h=mc.player.getHealth();if(cvHealth>=0&&Math.abs(h-cvHealth)>1e-3f)note(String.format(Locale.ROOT,"my health %.1f -> %.1f at %d",cvHealth,h,now));cvHealth=h;
        boolean stunned=dev.sangwoo.celestialfall.client.HitStunClient.localStunned();if(stunned!=cvStunned){cvStunned=stunned;note((stunned?"I am staggered at ":"I am staggered no more at ")+now);}
        String desc=dev.sangwoo.celestialfall.client.engine.EngineClient.describe();
        var counts=new StringBuilder();var cm=java.util.regex.Pattern.compile("undone \\d+ adopted \\d+( left \\d+)?").matcher(desc);while(cm.find())counts.append(cm.group()).append(';');
        if(!counts.toString().equals(cmWas)){cmWas=counts.toString();note("prediction: "+desc);}
        if(!caster)asked();
    }
    private static boolean on(String of){return of!=null&&!of.isEmpty()&&!of.equals("none")&&!of.startsWith("-");}
    /** Crazy Diamond's punches as this client hears them (2.184.0, MP_ONLY=diamondm1), as goldComboWatch has Gold Experience's. */
    private void diamondComboWatch(){
        for(var p:mc.world.getPlayers()){
            String combo=dev.sangwoo.celestialfall.client.stand.DiamondCombo.describe(p.getUuid(),0);if(combo==null)continue;
            String[] v=combo.split(",");String shape=v[0]+","+v[2]+","+v[3]+","+v[4]+","+v[5]+","+v[6]+","+v[7];
            if(!shape.equals(combosSeen.put(p.getUuid(),shape)))note((p==mc.player?"my":name(p.getUuid())+"'s")+" diamond punch (combo,age,landed,struck,guarded,stopped,sounds,blows): "+combo
                +", ready in "+(dev.sangwoo.celestialfall.client.stand.DiamondCombo.ready(p.getUuid())-mc.world.getTime()));
        }
        float h=mc.player.getHealth();
        if(goldHealth>=0&&h<goldHealth-1e-3f)note(String.format(Locale.ROOT,"my health down to %.1f",h));
        goldHealth=h;
    }
    private void goldComboWatch(){
        for(var p:mc.world.getPlayers()){
            String combo=dev.sangwoo.celestialfall.client.stand.GoldCombo.describe(p.getUuid(),0);if(combo==null)continue;
            String[] v=combo.split(",");String shape=v[0]+","+v[2]+","+v[3]+","+v[4]+","+v[5]+","+v[6]+","+v[7];
            if(!shape.equals(combosSeen.put(p.getUuid(),shape)))note((p==mc.player?"my":name(p.getUuid())+"'s")+" punch (combo,age,landed,struck,guarded,stopped,sounds,blows): "+combo
                +", ready in "+(dev.sangwoo.celestialfall.client.stand.GoldCombo.ready(p.getUuid())-mc.world.getTime()));
        }
        float h=mc.player.getHealth();
        if(goldHealth>=0&&h<goldHealth-1e-3f)note(String.format(Locale.ROOT,"my health down to %.1f",h));
        goldHealth=h;
    }
    private String soulPunch,soulMine;private boolean soulKeys;private final java.util.Map<Integer,Boolean> soulOut=new java.util.HashMap<>();
    /**
     * Gold Experience's overdrive as this client has it (2.148.0, MP_ONLY=goldover): each player's punch as it changes,
     * whose soul is out of their body by this client's word, where each other body is drawn, and this client's own soul
     * (where it walks, how fast, its blows) and body; the watcher walks its soul while the caster asks (OUT/soul).
     */
    private void soulWatch(boolean watcher){
        for(var p:mc.world.getPlayers()){
            String punch=dev.sangwoo.celestialfall.client.stand.GoldPunch.describe(p.getUuid(),0);
            if(p!=mc.player&&!watcher)continue;
            String shape=punch==null?null:punch.substring(punch.indexOf(','));
            if(shape!=null&&!shape.equals(soulPunch)){soulPunch=shape;note(name(p.getUuid())+"'s overdrive punch (age,landed,struck,guarded,hit,stopped): "+punch+", ready in "+(dev.sangwoo.celestialfall.client.stand.GoldPunch.ready(p.getUuid())-mc.world.getTime()));}
        }
        if(!watcher){String punch=dev.sangwoo.celestialfall.client.stand.GoldPunch.describe(mc.player.getUuid(),0);String shape=punch==null?null:punch.substring(punch.indexOf(','));
            if(shape!=null&&!shape.equals(soulPunch)){soulPunch=shape;note("my overdrive punch (age,landed,struck,guarded,hit,stopped): "+punch+", ready in "+(dev.sangwoo.celestialfall.client.stand.GoldPunch.ready(mc.player.getUuid())-mc.world.getTime()));}}
        for(var p:mc.world.getPlayers()){
            boolean out=dev.sangwoo.celestialfall.client.stand.SoulClient.soulless(p);Boolean was=soulOut.put(p.getId(),out);
            if(was==null?out:was!=out)note(String.format(Locale.ROOT,"%s's soul is %s its body by this client's word; the body at %.2f %.2f %.2f",p==mc.player?"my own":name(p.getUuid()),out?"out of":"back in",p.getX(),p.getY(),p.getZ()));
            if(out&&p!=mc.player&&age%20==0)note(String.format(Locale.ROOT,"%s's body (soulless) is drawn at %.2f %.2f %.2f, %.2f blocks from me",name(p.getUuid()),p.getX(),p.getY(),p.getZ(),p.distanceTo(mc.player)));
        }
        String soul=dev.sangwoo.celestialfall.client.stand.SoulClient.describe();
        if(soul!=null&&(soulMine==null||age%10==0))note(String.format(Locale.ROOT,"my soul (x,y,z,yaw,speed,combo,back): %s; my body at %.2f %.2f %.2f, health %.1f, the camera %.2f blocks from my body",soul,mc.player.getX(),mc.player.getY(),mc.player.getZ(),mc.player.getHealth(),
            mc.gameRenderer.getCamera().getPos().distanceTo(mc.player.getEyePos())));
        if(soul==null&&soulMine!=null)note(String.format(Locale.ROOT,"my soul is back in my body at %.2f %.2f %.2f; the camera %.2f blocks from it",mc.player.getX(),mc.player.getY(),mc.player.getZ(),mc.gameRenderer.getCamera().getPos().distanceTo(mc.player.getEyePos())));
        soulMine=soul;
        if(watcher){
            boolean keys=Files.exists(OUT.resolve("soul"));
            if(keys!=soulKeys){soulKeys=keys;key(GLFW_KEY_W,keys);note((keys?"press":"release")+" W (asked by the caster)");}
            if(keys&&age%14==0){attack(true);release=age+1;note("the attack pressed");}
        }
    }
    private void observe(){
        long now=mc.world.getTime();
        for(var c:StandClient.CASTS.values())if(!casts.containsKey(c.id())){
            casts.put(c.id(),new long[]{c.skill(),c.start()});
            note("cast "+(c.skill()<SKILLS.length?SKILLS[c.skill()]:c.skill())+" combo="+c.combo()+" by "+name(c.caster())+" age="+String.format(Locale.ROOT,"%.1f",c.age(0))+" targets="+c.targets().size());
        }
        for(var it=casts.entrySet().iterator();it.hasNext();){var e=it.next();if(!StandClient.CASTS.containsKey(e.getKey())){note("end "+SKILLS[(int)e.getValue()[0]]+" age~"+(now-e.getValue()[1]));it.remove();}}
        flag("cinematic",StandClient.cinematic()!=null);flag("mono",StandClient.monochrome());flag("frozen",StandClient.frozen(mc.player));flag("locked",StandClient.locked());
        // 2.42.0: the cooldown list (top first) and whether the danger banner is up for this player
        flag("cooldowns",CooldownHud.shown());
        flag("danger_banner",AtomicClient.CASTS.values().stream().anyMatch(c->c.caster.equals(mc.player.getUuid())&&c.age(0)<dev.sangwoo.celestialfall.AtomicTimeline.END));
        // G seen from here: the strongest camera quake and Veil screen treatment while it lasts, logged when it ends.
        if(!AtomicClient.CASTS.isEmpty()){
            var s=dev.sangwoo.celestialfall.client.AtomicImmersion.at(mc.gameRenderer.getCamera().getPos(),0);
            quakePeak=Math.max(quakePeak,Math.max(Math.abs(s.yaw()),Math.abs(s.pitch())));
            overwhelmPeak=Math.max(overwhelmPeak,dev.sangwoo.celestialfall.client.integration.AtomicOverwhelm.strength());
            lightPeak=Math.max(lightPeak,dev.sangwoo.celestialfall.client.integration.AtomicOverwhelm.radiance());
            // The wall shake this camera gets (degrees, with the shake setting) from the nearest cast.
            for(var c:AtomicClient.CASTS.values()){
                var cam=mc.gameRenderer.getCamera().getPos();float sec=c.age(0)/20f;
                double r=dev.sangwoo.celestialfall.client.atomic.AtomicPillarShape.radius(dev.sangwoo.celestialfall.client.atomic.AtomicStage.visual(sec),c.radius);
                if(!dev.sangwoo.celestialfall.client.atomic.AtomicPillar.interior(c,cam,sec))
                    wallPeak=Math.max(wallPeak,dev.sangwoo.celestialfall.client.atomic.AtomicStage.wallShake(sec,dev.sangwoo.celestialfall.client.AtomicImmersion.wallDistance(cam,c.origin,0),r,c.radius)
                        *(float)dev.sangwoo.celestialfall.CelestialFall.CONFIG.screenShakeStrength);
            }
            flag("veil_overwhelm_active",dev.sangwoo.celestialfall.client.integration.AtomicOverwhelm.active());
        }else if(quakePeak>0||overwhelmPeak>0||lightPeak>0){
            note(String.format(Locale.ROOT,"G seen: quake peak %.2f deg, wall shake amplitude peak %.2f deg, overwhelm peak %.2f, light peak %.2f, veil frames %d",quakePeak,wallPeak,overwhelmPeak,lightPeak,
                dev.sangwoo.celestialfall.client.integration.AtomicOverwhelm.renderedFrames()));
            quakePeak=0;overwhelmPeak=0;lightPeak=0;wallPeak=0;
        }
        flag("atomic",AtomicClient.CASTS.size());flag("overdrive",StandClient.OVERDRIVE.size());flag("hits",dev.sangwoo.celestialfall.client.HitCounterHud.count);
        flag("health",Math.round(mc.player.getHealth()));
        // 2.45.0: the player list (its names, and whether Tab sent it away), the pause menu and its reset question, deaths and chat
        flag("player_list",mc.player.networkHandler.getListedPlayerListEntries().stream().map(e->e.getProfile().getName()).sorted().toList());
        flag("player_list_away",dev.sangwoo.celestialfall.client.ui.PlayerPanel.hidden());
        flag("pause_menu",mc.currentScreen instanceof dev.sangwoo.celestialfall.client.ui.BotandPauseScreen);
        flag("reset_question",mc.currentScreen instanceof dev.sangwoo.celestialfall.client.ui.BotandPauseScreen s&&s.asking());
        flag("alive",mc.player.isAlive());
        // the death message itself is in each client's own log as a [CHAT] line (logs/ROLE-latest.log)
        // G's hold on this player: its speed against its base, and that the slowdown is not taken for an optical zoom.
        var speed=mc.player.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MOVEMENT_SPEED);
        flag("atomic_hold",AtomicClient.held(mc.player)?String.format(Locale.ROOT,"speed x%.2f fov x%.2f",speed.getValue()/speed.getBaseValue(),mc.player.getFovMultiplier()):"off");
        if(lastPos==null||lastPos.squaredDistanceTo(mc.player.getPos())>1){lastPos=mc.player.getPos();note(String.format(Locale.ROOT,"selfpos %.2f %.2f %.2f",lastPos.x,lastPos.y,lastPos.z));}
        var other=mc.world.getPlayers().stream().filter(p->p!=mc.player).findFirst().orElse(null);
        if(other!=null){flag("other_marked",StandClient.shadowMarked(other));flag("other_outlined",StandClient.shadowOutlined(other));}
        // 2.51.0: each player's Star Platinum as this client sees it, and every half second while one is drawn how it
        // follows its user (how far it leans into the walk and how fast it goes)
        flag("own_stand",stand(mc.player));if(other!=null)flag("other_stand",stand(other));
        // 2.54.0: Star Platinum's punches heard here, whether each landed and on whom, and when its shout started
        punches();
        // 2.57.0: its rush heard here, and this player's own cries of pain (only the first blow on them cries out)
        rushes();flag("hurt_cries",hurtCries);
        // 2.61.0: its inhale heard here; held by it, the watcher tries everything and to walk away
        inhales();
        // 2.64.0: its beatdown heard here: its cutscene, its camera and bars here, where its one struck is shown
        beats();
        // 2.67.0: its time stop heard here; stopped, the watcher tries everything and its screen is held
        stops();
        // 2.72.0: each player's stand's call sound playing here, and whether this client's player is awakened
        calls();flag("awakened",dev.sangwoo.celestialfall.client.ProgressClient.awakened);
        // 2.73.0: the long cooldowns this client is told, and the cooldown list's entries
        if(ONLY.equals("cooldowns")||ONLY.equals("swap")||ONLY.equals("fresh"))longCooldowns();
        // 2.74.2: the stand this client is told the player has (whose cooldowns its list shows)
        flag("profile_stand",dev.sangwoo.celestialfall.client.ProgressClient.profile.stand());
        boolean fast=mc.player.getVelocity().horizontalLength()>.6;
        if(fast&&!Boolean.TRUE.equals(flags.get("thrown")))note(String.format(Locale.ROOT,"thrown at %.2f blocks a tick",mc.player.getVelocity().horizontalLength()));
        flag("thrown",fast);
        if(age%10==0)for(var p:mc.world.getPlayers()){var look=dev.sangwoo.celestialfall.client.stand.StandPresence.shown(p.getUuid());
            if(look!=null)note(String.format(Locale.ROOT,"stand of %s drawn: out %.2f, solid %.2f, glow %.2f, aura %.2f on %d bodies, lean %.1f deg, speed %.2f blocks/s (%s)",p.getGameProfile().getName(),look.out,look.alpha,look.glow,
                dev.sangwoo.celestialfall.client.stand.StandPresence.aura(p.getUuid()),dev.sangwoo.celestialfall.client.stand.StandAuraLayer.drawnLast(),look.lean,look.speed,dev.sangwoo.celestialfall.client.stand.StandPresence.describe(p.getUuid())));}
        try{var f=dev.sangwoo.celestialfall.client.kageno.HitFeedback.class.getDeclaredField("NUMBERS");f.setAccessible(true);flag("damage_numbers",((Map<?,?>)f.get(null)).size());}catch(ReflectiveOperationException e){flag("damage_numbers","n/a");}
    }
    private int resumeAt;private String longLogged="";private int traceUntil;private String traced="";
    /**
     * 2.74.3 (MP_ONLY=fresh): from leaving until 30 ticks after the world is back, the world's time packets are dropped
     * (MpLateTimeMixin), as if the server's time came late; how many were.
     */
    private static volatile boolean late;private static final java.util.concurrent.atomic.AtomicInteger dropped=new java.util.concurrent.atomic.AtomicInteger();private int lateFor;
    public static boolean lateTime(){if(late)dropped.incrementAndGet();return late;}
    /**
     * 2.74.3: from joining again until 100 ticks into the resumed script, whenever any changes: the world's time (each
     * line's first number), whether the server has set it yet (CooldownHud.timed: the list reads nothing before), the map
     * on or off here, the long cooldowns told (Atomic's ready tick and length), the stand this client is told, the
     * Atomic sword's cooldown share, and the cooldown list's entries and the ones waiting to come in.
     */
    private void trace(){
        try{
            var listField=CooldownHud.class.getDeclaredField("LIST");listField.setAccessible(true);var list=listField.get(null);
            var waitingField=list.getClass().getDeclaredField("waiting");waitingField.setAccessible(true);
            var clock=CooldownHud.class.getDeclaredMethod("clock",float.class);clock.setAccessible(true);double t=(double)clock.invoke(null,0f);
            // (a jar from before 2.74.3 has no such field: the list then reads at once)
            String timed;try{var timedField=CooldownHud.class.getDeclaredField("timed");timedField.setAccessible(true);timed=timedField.get(null)==mc.world?"set":"not set yet";}catch(NoSuchFieldException e){timed="not waited for (no CooldownHud.timed)";}
            var entries=new ArrayList<String>();
            for(var e:((CooldownList)list).entries())entries.add(String.format(Locale.ROOT,"%s %.0f..%.0f%s",e.name,e.start-t,e.end-t,e.leaving()?" leaving":""));
            String line=String.format(Locale.ROOT,"clock %s, map=%s known=%s atomic=%d len=%d stand=%s sword=%.4f list=%s waiting=%s",timed,
                dev.sangwoo.celestialfall.client.MapClient.enabled(),dev.sangwoo.celestialfall.client.LongCooldownsClient.known(),
                dev.sangwoo.celestialfall.client.LongCooldownsClient.ready(dev.sangwoo.celestialfall.LongCooldowns.Skill.ATOMIC),
                dev.sangwoo.celestialfall.client.LongCooldownsClient.length(dev.sangwoo.celestialfall.LongCooldowns.Skill.ATOMIC),
                dev.sangwoo.celestialfall.client.ProgressClient.profile.stand(),
                mc.player==null?-1:mc.player.getItemCooldownManager().getCooldownProgress(dev.sangwoo.celestialfall.CelestialFall.ATOMIC_SWORD,0),entries,waitingField.get(list));
            if(!line.equals(traced)){traced=line;note("trace (list clock "+String.format(Locale.ROOT,"%.0f",t)+"): "+line);}
        }catch(ReflectiveOperationException e){note("ERROR trace "+e);}
    }
    /**
     * The long cooldowns as this client is told them (2.73.0): whenever they change, each one's ready tick, the seconds
     * from now and its length; and whenever the cooldown list changes, each entry with its length and what is left.
     */
    private void longCooldowns(){
        var c=dev.sangwoo.celestialfall.client.LongCooldownsClient.class;long now=mc.world.getTime();
        var line=new StringBuilder();
        for(var skill:dev.sangwoo.celestialfall.LongCooldowns.Skill.values()){
            long ready=dev.sangwoo.celestialfall.client.LongCooldownsClient.ready(skill);int length=dev.sangwoo.celestialfall.client.LongCooldownsClient.length(skill);
            line.append(String.format(Locale.ROOT," %s ready %d (%s) of %.0f s;",skill.name().toLowerCase(Locale.ROOT),ready,ready>now?String.format(Locale.ROOT,"%.1f s from now",(ready-now)/20.):"none",length/20.));
        }
        String key=dev.sangwoo.celestialfall.client.LongCooldownsClient.known()+line.toString().replaceAll("\\([0-9.]+ s from now\\)","");
        if(!key.equals(longLogged)){longLogged=key;note("long cooldowns told (known "+dev.sangwoo.celestialfall.client.LongCooldownsClient.known()+"):"+line);}
        try{
            var listField=CooldownHud.class.getDeclaredField("LIST");listField.setAccessible(true);var list=(CooldownList)listField.get(null);
            var clock=CooldownHud.class.getDeclaredMethod("clock",float.class);clock.setAccessible(true);double t=(double)clock.invoke(null,0f);
            var shown=new ArrayList<String>();
            for(var e:list.entries())if(!e.leaving())shown.add(String.format(Locale.ROOT,"%s %.0f s, %.1f s left",e.name,(e.end-e.start)/20,(e.end-t)/20));
            String names=list.entries().stream().filter(e->!e.leaving()).map(e->e.name+" "+Math.round((e.end-e.start)/20)).toList().toString();
            if(!names.equals(flags.get("list_lengths"))){flags.put("list_lengths",names);note("cooldown list "+shown);}
        }catch(ReflectiveOperationException e){flag("list_lengths","n/a "+e);}
        var sword=mc.player.getItemCooldownManager();
        flag("atomic_sword_cooling",sword.isCoolingDown(dev.sangwoo.celestialfall.CelestialFall.ATOMIC_SWORD));
    }
    private final Map<String,int[]> heard=new HashMap<>(),rushHeard=new HashMap<>(),inhaleHeard=new HashMap<>();private int hurtCries,inhalesHeard;private boolean listening;
    private final Map<UUID,net.minecraft.client.sound.SoundInstance> callsHeard=new HashMap<>();
    /**
     * Each player's stand's call sound as it starts here (2.72.0, StandCall): which (the call as it comes out, the
     * sound of it going as it goes back), how loud, and how far into its coming out or going back the stand was on this
     * client's clock then (it starts as the stand does: 0.00 s), whether the server has it out and called.
     */
    private void calls(){
        for(var p:mc.world.getPlayers()){
            var s=dev.sangwoo.celestialfall.client.stand.StandCall.playing(p.getUuid());
            if(s==null||callsHeard.get(p.getUuid())==s)continue;
            callsHeard.put(p.getUuid(),s);
            var st=dev.sangwoo.celestialfall.client.stand.StandPresence.state(p.getUuid());var h=(dev.sangwoo.celestialfall.stand.StandHolder)p;
            note(String.format(Locale.ROOT,"call sound %s for %s: volume %.2f, its stand %s %.2f s on this client's clock, server: out %s, called %s",s.getId().getPath(),p.getGameProfile().getName(),
                s.getVolume(),st==null?"none":st[1]>0?"coming out":"going back",st==null?-1f:st[0],h.botand$isStandOut(),h.botand$standCalled()));
        }
    }
    /**
     * Each player's inhale heard here (2.61.0; held down since 2.62.0): as it starts, its sound starting (its tick on its
     * clock), each catch (whom), each guard seen holding it off, its end. The watcher holds its guard up for 40 ticks
     * against the second it hears; held, it tries the attack, the dash and E, and walks (W) for 25 ticks, and logs where
     * it is from the caster; let go, it tries the attack 3 ticks after (incapacitated half a second more) and 14 after.
     */
    private void inhales(){
        for(var p:mc.world.getPlayers()){
            var i=dev.sangwoo.celestialfall.client.stand.StandInhale.of(p.getUuid());if(i==null)continue;
            String key=p.getUuid()+"/"+i.start;int[] st=inhaleHeard.get(key);String who=p.getGameProfile().getName()+"'s inhale";
            if(st==null){inhaleHeard.put(key,st=new int[5]);inhalesHeard++;note(String.format(Locale.ROOT,"%s heard (server tick %d, its tick here %d)",who,i.start,i.ticksIn()));
                if(!caster&&inhalesHeard==2){key(GLFW_KEY_F,true);guardUntil=age+40;note("press F (guard) against inhale "+inhalesHeard);}}
            if(st[0]==0&&i.sound()!=null&&mc.getSoundManager().isPlaying(i.sound())){st[0]=1;note(String.format(Locale.ROOT,"%s: its sound started at its tick %d here",who,i.ticksIn()));}
            for(;st[1]<i.caught.size();st[1]++){
                var c=i.caught.get(st[1]);var e=mc.world.getEntityById(c.id);
                note(String.format(Locale.ROOT,"%s caught %s at %.2f s on its clock, heard at its tick %d here",who,e instanceof net.minecraft.entity.player.PlayerEntity q?q.getGameProfile().getName():String.valueOf(c.id),c.at,i.ticksIn()));
                if(!caster&&c.id==mc.player.getId()){tries.put(age+3,"M1");tries.put(age+10,"C");tries.put(age+17,"E");tries.put(age+20,"W+");tries.put(age+45,"W-");heldSince=age;st[3]=1;}
            }
            int seen=(int)i.blocks.stream().filter(b->b.at()*20>lastBlock(key)).count();
            if(seen>0){var last=i.blocks.get(i.blocks.size()-1);blockSeen.put(key,last.at()*20);
                var e=mc.world.getEntityById(last.id());note(String.format(Locale.ROOT,"%s held off by %s's guard at %.2f s on its clock",who,e instanceof net.minecraft.entity.player.PlayerEntity q?q.getGameProfile().getName():String.valueOf(last.id()),last.at()));}
            if(st[2]==0&&!i.on()){st[2]=1;note(String.format(Locale.ROOT,"%s ended at %.2f s on its clock here",who,i.ends()));
                // let go: incapacitated half a second more (the attack refused), then free (it swings)
                if(!caster&&st[3]==1){tries.put(age+3,"M1");tries.put(age+14,"M1");heldSince=-1;}}
        }
        flag("held_by_inhale",dev.sangwoo.celestialfall.client.stand.StandInhale.localHeld());
        // held: where this player is from the caster (ahead along the way it faces, to its right), every 10 ticks
        if(!caster&&heldSince>=0&&(age-heldSince)%10==0&&age-heldSince<=120){
            var c=mc.world.getPlayers().stream().filter(q->q!=mc.player).findFirst().orElse(null);
            if(c!=null){var d=mc.player.getPos().subtract(c.getPos());var f=net.minecraft.util.math.Vec3d.fromPolar(0,c.getHeadYaw());
                note(String.format(Locale.ROOT,"%d ticks after the catch: %.2f blocks ahead of the caster, %.2f to its right, %.2f up; held %s",age-heldSince,d.x*f.x+d.z*f.z,-d.x*f.z+d.z*f.x,d.y,dev.sangwoo.celestialfall.client.stand.StandInhale.localHeld()));}
        }
    }
    private int heldSince=-1;private final Map<String,Float> blockSeen=new HashMap<>();
    /** The clock (ticks) of the last guard seen holding this inhale off (-1 if none yet). */
    private float lastBlock(String key){return blockSeen.getOrDefault(key,-1f);}
    /** Each player's rush heard here (2.57.0): as it starts, its voice starting, every tenth blow (whom it struck, how loud its blows sound) and its end. */
    private void rushes(){
        if(!listening&&mc.getSoundManager()!=null){listening=true;mc.getSoundManager().registerListener((sound,set)->{if(sound.getId().getPath().equals("entity.player.hurt"))hurtCries++;});}
        for(var p:mc.world.getPlayers()){
            var r=dev.sangwoo.celestialfall.client.stand.StandRush.of(p.getUuid());if(r==null)continue;
            String key=p.getUuid()+"/"+r.start;int[] st=rushHeard.get(key);String who=p.getGameProfile().getName()+"'s rush";
            if(st==null){rushHeard.put(key,st=new int[3]);note(String.format(Locale.ROOT,"%s heard (server tick %d, its tick here %d): %s",who,r.start,r.ticksIn(),r.gold()?"Gold Experience's muda rush":r.diamond()?"Crazy Diamond's dora rush":r.stone()?"Stone Free's rush":"Star Platinum's"));}
            // (2.147.0) Gold Experience's as it is drawn here, once it has come round: its stand's place, its sound
            if(r.gold()&&st[0]<2&&r.ticksIn()>=12){st[0]=2;note(String.format(Locale.ROOT,"%s: %s; sound %s",who,dev.sangwoo.celestialfall.client.stand.GoldPresence.describe(p,0),r.voice()==null?"none":r.voice().getId()+(mc.getSoundManager().isPlaying(r.voice())?" playing":" not playing")+(r.blowsSound()==null?", no second sound":", a second sound")));}
            // (2.170.0) Crazy Diamond's the same way: its stand's place (in front of its user, its arms' afterimages) and its sound
            if(r.diamond()&&st[0]<2&&r.ticksIn()>=12){st[0]=2;note(String.format(Locale.ROOT,"%s: %s; sound %s",who,dev.sangwoo.celestialfall.client.stand.DiamondPresence.describe(p,0),r.voice()==null?"none":r.voice().getId()+(mc.getSoundManager().isPlaying(r.voice())?" playing":" not playing")+(r.blowsSound()==null?", no second sound":", a second sound")));}
            // (2.199.0) Stone Free's the same way
            if(r.stone()&&st[0]<2&&r.ticksIn()>=12){st[0]=2;note(String.format(Locale.ROOT,"%s: %s; sound %s",who,dev.sangwoo.celestialfall.client.stand.StonePresence.describe(p,0),r.voice()==null?"none":r.voice().getId()+(mc.getSoundManager().isPlaying(r.voice())?" playing":" not playing")+(r.blowsSound()==null?", no second sound":", a second sound")));}
            if(st[0]==0&&r.voice()!=null&&mc.getSoundManager().isPlaying(r.voice())){st[0]=1;note(String.format(Locale.ROOT,"%s: its voice started at its tick %d here",who,r.ticksIn()));}
            if(r.blows>st[1]){
                var all=r.blowsHeard();var last=all.isEmpty()?null:all.get(all.size()-1);
                if(last!=null&&(r.blows==1||r.blows%10==0)){var names=new ArrayList<String>();
                    for(int id:last.ids()){var e=mc.world.getEntityById(id);names.add(e instanceof net.minecraft.entity.player.PlayerEntity q?q.getGameProfile().getName():String.valueOf(id));}
                    note(String.format(Locale.ROOT,"%s: blow %d heard at its tick %d here, struck %s, its blows sounding at %.2f",who,r.blows,r.ticksIn(),names,r.striking()));}
                st[1]=r.blows;
            }
            if(st[2]==0&&!r.on()){st[2]=1;note(String.format(Locale.ROOT,"%s ended at %.2f s on its clock here, %d blows heard",who,r.ends(),r.blows));}
        }
    }
    /** Each punch of every player heard here, as it is heard, as it lands, and as its shout starts (its tick on the punch's clock). */
    private void punches(){
        for(var p:mc.world.getPlayers())for(var seen:dev.sangwoo.celestialfall.client.stand.StandAttack.punches(p.getUuid())){
            String key=p.getUuid()+"/"+seen.start;int[] state=heard.get(key);
            String who=p.getGameProfile().getName()+"'s punch "+seen.punch.combo();
            if(state==null){heard.put(key,state=new int[5]);note(String.format(Locale.ROOT,"%s heard (server tick %d, its tick here %d)",who,seen.start,seen.ticksIn()));}
            if(state[0]==0&&seen.landed){state[0]=1;var names=new ArrayList<String>();
                for(int id:seen.struck){var e=mc.world.getEntityById(id);names.add(e instanceof net.minecraft.entity.player.PlayerEntity q?q.getGameProfile().getName():String.valueOf(id));}
                note(String.format(Locale.ROOT,"%s landed on %s at its tick %d here",who,names,seen.ticksIn()));}
            if(state[1]==0&&seen.voice()!=null&&mc.getSoundManager().isPlaying(seen.voice())){state[1]=1;note(String.format(Locale.ROOT,"%s: its shout started at its tick %d here",who,seen.ticksIn()));}
            // 2.56.0: the jab and the cross shout nothing; the hook's shout fades as the finisher's comes
            // (the heavy punch and the Star Finger are no punches of the combo: they have sounds of their own, logged below)
            if(state[3]==0&&seen.ticksIn()>=4&&!dev.sangwoo.celestialfall.stand.StarPlatinumRules.skill(seen.punch.combo())&&!dev.sangwoo.celestialfall.stand.StarPlatinumRules.shouts(seen.punch.combo())){state[3]=1;note(who+(seen.voice()==null?": no shout (by the rule)":": a shout, against the rule"));}
            if(state[4]==0&&seen.voice() instanceof dev.sangwoo.celestialfall.client.stand.StandAttack.Shout shout&&shout.fading()){state[4]=1;note(String.format(Locale.ROOT,"%s: its shout fading out at its tick %d here",who,seen.ticksIn()));}
            if(state[2]==0&&!Float.isNaN(seen.punch.stopped())){state[2]=1;note(who+" stopped short");}
            // 2.59.0: the heavy punch: its voice and its blow starting here, the blow's loudness once it lands, whose
            // guard it broke; the watcher holds its guard up against the second it hears
            if(seen.punch.combo()==dev.sangwoo.celestialfall.stand.StarPlatinumRules.HEAVY){
                int[] h=heavyHeard.computeIfAbsent(key,k->new int[4]);
                if(h[0]==0){h[0]=1;heavies++;if(!caster&&heavies==2){key(GLFW_KEY_F,true);guardUntil=age+40;note("press F (guard) against heavy punch "+heavies);}}
                if(h[1]==0&&seen.heavyVoice()!=null&&mc.getSoundManager().isPlaying(seen.heavyVoice())){h[1]=1;note(String.format(Locale.ROOT,"%s: its voice started at its tick %d here",who,seen.ticksIn()));}
                if(h[2]==0&&seen.heavyBlow()!=null&&mc.getSoundManager().isPlaying(seen.heavyBlow())){h[2]=1;note(String.format(Locale.ROOT,"%s: its blow started at its tick %d here",who,seen.ticksIn()));}
                if(h[3]==0&&seen.landed&&seen.ticksIn()>=dev.sangwoo.celestialfall.stand.StarPlatinumRules.CONTACT[seen.punch.combo()]+2){h[3]=1;var broke=new ArrayList<String>();
                    for(int id:seen.broke){var e=mc.world.getEntityById(id);broke.add(e instanceof net.minecraft.entity.player.PlayerEntity q?q.getGameProfile().getName():String.valueOf(id));}
                    note(String.format(Locale.ROOT,"%s: its blow sounding at %.2f at its tick %d here, broke the guard of %s",who,seen.heavyBlow()==null?-1:seen.heavyBlow().loudness(),seen.ticksIn(),broke));
                    // 2.60.0: its guard broken, the watcher is incapacitated: its attack is refused
                    if(!caster&&seen.broke.length>0)tries.put(age+3,"M1");}
            }
            // 2.60.0: the Star Finger: its sound starting here and whom it struck; the watcher, struck, tries everything
            if(seen.punch.combo()==dev.sangwoo.celestialfall.stand.StarPlatinumRules.FINGER){
                int[] h=fingerHeard.computeIfAbsent(key,k->new int[2]);
                if(h[0]==0&&seen.voice()!=null&&mc.getSoundManager().isPlaying(seen.voice())){h[0]=1;note(String.format(Locale.ROOT,"%s: its sound started at its tick %d here",who,seen.ticksIn()));}
                if(h[1]==0&&seen.landed){h[1]=1;
                    boolean me=false;for(int id:seen.struck)me|=id==mc.player.getId();
                    // (not in MP_ONLY=spskills: the watcher's blow back would stagger the caster through its next skill)
                    if(!caster&&me&&!ONLY.equals("spskills")){tries.put(age+3,"M1");tries.put(age+10,"C");tries.put(age+17,"E");tries.put(age+20,"W+");tries.put(age+45,"W-");tries.put(age+68,"M1");
                        fingerWalk=new int[]{age+20,age+45};}}
            }
        }
        // this player's own guard as its client knows it (2.59.0: broken by the heavy punch)
        var mine=CombatClient.snapshot(mc.player.getUuid());flag("guard",mine.broken(mc.world.getTime())?"broken":mine.guard()?"up":"down");
        // 2.68.0: staggered by a basic attack's blow as its client knows it (until when), and whether its client lets it act
        flag("staggered",mine.staggered(mc.world.getTime())?"until "+mine.staggerUntil():"no");flag("action_locked",CombatClient.actionLocked());
        // 2.60.0: incapacitated as its client knows it, and its speed against its base
        var speed=mc.player.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MOVEMENT_SPEED);
        flag("incapacitated",mine.disabled(mc.world.getTime())||mine.broken(mc.world.getTime()));
        flag("speed",String.format(Locale.ROOT,"x%.2f",speed.getValue()/speed.getBaseValue()));
        // the watcher's tries while incapacitated (and once it is over), and how fast it walked
        if(!caster){
            String t=tries.remove(age);
            if(t!=null){note("try "+t+(dev.sangwoo.celestialfall.client.stand.StandTimeStop.stillView()?" (stopped in time)":mine.locked(mc.world.getTime())?" (incapacitated)":" (free)"));
                switch(t){case "M1"->{attack(true);release=age+1;}case "C"->{key(GLFW_KEY_C,true);releaseKey=GLFW_KEY_C;release=age+1;}case "E"->{key(GLFW_KEY_E,true);releaseKey=GLFW_KEY_E;release=age+1;}
                    // (2.75.0: its own Q, H, Y and G tapped, and walking back)
                    case "Q"->{key(GLFW_KEY_Q,true);releaseKey=GLFW_KEY_Q;release=age+1;}case "H"->{key(GLFW_KEY_H,true);releaseKey=GLFW_KEY_H;release=age+1;}
                    case "Y"->{key(GLFW_KEY_Y,true);releaseKey=GLFW_KEY_Y;release=age+1;}case "G"->{key(GLFW_KEY_G,true);releaseKey=GLFW_KEY_G;release=age+1;}
                    case "S+"->key(GLFW_KEY_S,true);case "S-"->key(GLFW_KEY_S,false);
                    case "W+"->key(GLFW_KEY_W,true);case "W-"->key(GLFW_KEY_W,false);case "F+"->key(GLFW_KEY_F,true);case "F-"->key(GLFW_KEY_F,false);default->{}}
                if(stoppedAt!=null&&(t.equals("W-")||t.equals("F-")))note(String.format(Locale.ROOT,"%.2f blocks from where time stopped it (its guard %s)",mc.player.getPos().distanceTo(stoppedAt),mine.guard()?"up":"down"));}
            if(age==release){attack(false);if(releaseKey!=0)key(releaseKey,false);releaseKey=0;}
            if(fingerWalk!=null){
                var p=mc.player.getPos();
                if(age==fingerWalk[0]){walkFrom=p;walkSteps.clear();}
                else if(age>fingerWalk[0]&&age<=fingerWalk[1]){if(age>fingerWalk[0]+4&&mc.player.isOnGround())walkSteps.add(Math.hypot(p.x-walkFrom.x,p.z-walkFrom.z));walkFrom=p;}
                if(age==fingerWalk[1]){var sorted=new ArrayList<>(walkSteps);sorted.sort(null);double median=sorted.isEmpty()?0:sorted.get(sorted.size()/2);
                    note(String.format(Locale.ROOT,"walking %.2f blocks/s while struck by the Star Finger (median of %d ticks)",median*20,sorted.size()));fingerWalk=null;}
            }
            boolean dashing=mine.dashStart()>mc.world.getTime()-8&&mine.dashStart()<=mc.world.getTime();
            flag("dashing",dashing);
        }
    }
    private final Map<String,int[]> heavyHeard=new HashMap<>(),fingerHeard=new HashMap<>();private int heavies,guardUntil;
    /** The vanilla mode's check (2.110.0): what this client last logged of itself and of the other. */
    private String vanillaSelf="",vanillaOther="";
    /**
     * The vanilla mode's check (2.110.0, MP_ONLY=vanilla): this client's map, its player's game mode, vanilla mode, inventory
     * key and view; the other player's vanilla mode as heard here and whether its body is drawn as Botand's (the rig).
     */
    private void vanillaWatch(){
        var gm=mc.interactionManager==null?null:mc.interactionManager.getCurrentGameMode();
        String self=String.format(Locale.ROOT,"map %s, game mode %s, vanilla %s, inventory key %s, view %s",dev.sangwoo.celestialfall.client.MapClient.enabled(),gm,
            dev.sangwoo.celestialfall.map.VanillaMode.on(mc.player),mc.options.inventoryKey.getBoundKeyTranslationKey(),mc.options.getPerspective());
        if(!self.equals(vanillaSelf)){vanillaSelf=self;note("self: "+self);}
        net.minecraft.client.network.AbstractClientPlayerEntity other=null;for(var p:mc.world.getPlayers())if(p!=mc.player)other=p;
        if(other!=null){String o=String.format(Locale.ROOT,"vanilla %s, drawn with the rig %s, stand out %s",dev.sangwoo.celestialfall.map.VanillaMode.on(other),CombatClient.animate(other),((dev.sangwoo.celestialfall.stand.StandHolder)other).botand$isStandOut());
            if(!o.equals(vanillaOther)){vanillaOther=o;note("the other ("+other.getGameProfile().getName()+"): "+o);}}
    }
    /** The glow's check (2.109.0): the other's glow as drawn here (its strength last tick, when it began, how many), this one's own. */
    private float glowSeen;private int glowBegan,glowCount;private boolean ownGlow;
    /**
     * The glow's check (2.109.0, MP_ONLY=glow): the other player's glow as this client draws it (CutsceneFlash: when it
     * begins and how long it shows), the watcher striking as it begins if the caster asks (the file OUT/jab); and this
     * one's own glow: its client's lock, its speed against its base, its own flash.
     */
    private void glowWatch(){
        net.minecraft.entity.player.PlayerEntity other=null;for(var p:mc.world.getPlayers())if(p!=mc.player)other=p;
        float a=other==null?0:dev.sangwoo.celestialfall.client.CutsceneFlash.strength(other,0);
        if(a>0&&glowSeen==0){glowCount++;glowBegan=age;note(String.format(Locale.ROOT,"the other's glow %d begins here (strength %.2f)",glowCount,a));
            if(!caster&&Files.exists(OUT.resolve("jab"))){tries.put(age+1,"M1");note("strike asked: the attack at "+(age+1));}}
        if(a==0&&glowSeen>0)note(String.format(Locale.ROOT,"the other's glow %d gone after %d ticks",glowCount,age-glowBegan));
        glowSeen=a;
        boolean mine=dev.sangwoo.celestialfall.client.CutsceneFlash.localGlowing();
        if(mine!=ownGlow){ownGlow=mine;var speed=mc.player.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MOVEMENT_SPEED);
            note(String.format(Locale.ROOT,"its own glow %s (action locked %s, speed x%.2f, its flash %.2f)",mine?"begins":"ends",CombatClient.actionLocked(),speed.getValue()/speed.getBaseValue(),dev.sangwoo.celestialfall.client.CutsceneFlash.local(0)));}
    }
    /** The stagger's check (2.68.0): until when the watcher mashes its attack, its last health and strike, its walk. */
    private int mashUntil,mashRelease=-1,lastHurt;private long lastStrike=-1000;private boolean walking;
    private net.minecraft.util.math.Vec3d walkAt;private final List<Double> walkStaggered=new ArrayList<>(),walkFree=new ArrayList<>();
    /**
     * The watcher in the stagger's check (2.68.0): struck, it mashes its own attack every 3 ticks for 36 ticks (each try
     * logged as its client sees it: staggered or free; a free one starts a strike, which strikes the caster back); it
     * logs each strike of its own its client starts; while the caster asks it to walk (the file OUT/walk) it holds W and
     * measures its speed on the ground, staggered and free apart.
     */
    private int[] wallPut;
    private void command(String c){note("command "+c);mc.player.networkHandler.sendChatCommand(c);}
    /** The boss's body as this client has it (2.69.0), if any. */
    private net.minecraft.entity.player.PlayerEntity boss(){
        for(var info:dev.sangwoo.celestialfall.client.boss.BossClient.all()){var e=mc.world.getPlayerByUuid(info.id());if(e!=null)return e;}
        return null;
    }
    /**
     * Kujo Jotaro (2.69.0) as this client knows him: in its list of bosses and whether it has his body, the skin it draws
     * him with, his outfit, the boss bar showing, his anger, his stand out, his health in tenths, whether this client's
     * screen is held by a time stop, and the boxes within 32 blocks (and how many of them opened).
     */
    private void bossWatch(){
        var list=dev.sangwoo.celestialfall.client.boss.BossClient.all();
        flag("boss_known",list.stream().map(i->i.title()+(mc.world.getPlayerByUuid(i.id())!=null?" (body)":" (no body)")).toList());
        var b=boss();
        if(b instanceof net.minecraft.client.network.AbstractClientPlayerEntity c){
            flag("boss_skin",c.getSkinTexture().toString());
            var info=dev.sangwoo.celestialfall.client.boss.BossClient.info(c.getUuid());
            flag("boss_outfit",dev.sangwoo.celestialfall.client.boss.BossOutfit.model(info==null?"jotaro":info.kind())!=null);
            // (2.137.0) X Chara: its slim model, its hack as this client sees it, its aura (strength, anger)
            if(info!=null&&"xchara".equals(info.kind())){
                flag("boss_model",c.getModel());flag("boss_hack",((dev.sangwoo.celestialfall.stand.StandHolder)c).botand$isHacking());
                String aura=dev.sangwoo.celestialfall.client.xchara.BossAura.describe();flag("boss_aura",aura.isEmpty()?"-":aura.replaceAll("\\.\\d+",""));
            }
            flag("boss_angry",list.stream().anyMatch(i->i.id().equals(c.getUuid())&&i.angry()));
            flag("boss_stand_out",((dev.sangwoo.celestialfall.stand.StandHolder)c).botand$isStandOut());
            flag("boss_health_tenths",Math.round(c.getHealth()/c.getMaxHealth()*10));
            flag("boss_alive",c.isAlive());
        }else flag("boss_skin","-");
        flag("boss_bar",dev.sangwoo.celestialfall.client.boss.BossBar.shown()>.5f);
        flag("screen_held",dev.sangwoo.celestialfall.client.stand.StandTimeStop.stopped(mc.player));
        var boxes=mc.world.getEntitiesByClass(dev.sangwoo.celestialfall.loot.FieldLootEntity.class,mc.player.getBoundingBox().expand(32),e->e.loose());
        flag("boxes_seen",boxes.size()+" ("+boxes.stream().filter(e->e.opened()).count()+" opened)");
    }
    private final Set<UUID> swingsSeen=new HashSet<>();private final Map<UUID,Integer> swingStruck=new HashMap<>();private boolean swingListening;
    private net.minecraft.util.math.Vec3d stillAt;private boolean stillStaggered;
    /**
     * Lee So-sang's basic attack as this client knows it (2.77.0): every hit seen (whose, its number, the tick it began
     * on and its age as this client heard of it), whom its blows struck as they are told, and its sounds as they start
     * (at what age of the newest hit).
     */
    private final java.util.Set<String> swordsSeen=new java.util.HashSet<>();private String eSeen="";
    /** (2.113.0) The gauge, the formations' planned ends and the slow last noted. */
    private String gaugeSeen="",slowSeen="";private final java.util.Set<String> planSeen=new java.util.HashSet<>();private final java.util.Map<java.util.UUID,Float> formAge=new java.util.HashMap<>();
    private void isosangWatch(){
        if(!swingListening&&mc.getSoundManager()!=null){swingListening=true;mc.getSoundManager().registerListener((sound,set)->{
            String id=sound.getId().getPath();if(!id.startsWith("isosang_m1")&&!id.equals("isosang_r")&&!id.startsWith("isosang_h")&&!id.startsWith("isosang_g")&&!id.equals("isosang_z")&&!id.equals("isosang_volley")&&!id.equals("isosang_t")&&!id.equals("isosang_y"))return;
            var newest=dev.sangwoo.celestialfall.client.isosang.IsosangClient.SWINGS.values().stream().reduce((a,b)->b).orElse(null);
            note(String.format(Locale.ROOT,"sound %s at hit %s's age %.2f ticks (volume %.2f)",id,newest==null?"-":String.valueOf(newest.combo()),newest==null?-1:newest.age(0),sound.getVolume()));});}
        long now=mc.world.getTime();
        for(var c:dev.sangwoo.celestialfall.client.isosang.IsosangClient.SWINGS.values()){
            if(swingsSeen.add(c.id())){
                note(String.format(Locale.ROOT,"%s's hit %d seen (began on world tick %d, its age %.0f ticks as heard)",name(c.caster()),c.combo(),now-(long)Math.floor(c.age(0)),c.age(0)));
                // (2.81.0) R: where its sweep stands, against where its caster is
                var sw=dev.sangwoo.celestialfall.client.isosang.IsosangClient.sweep(c.id());var who=mc.world.getPlayerByUuid(c.caster());
                if(sw!=null&&who!=null){var f=net.minecraft.util.math.Vec3d.fromPolar(0,sw.yaw());var d=sw.at().subtract(who.getPos());
                    note(String.format(Locale.ROOT,"%s's R stands %.2f ahead (%.2f to the side, %.2f up) of it, facing %.1f, aimed at %s",name(c.caster()),d.dotProduct(f),d.dotProduct(new net.minecraft.util.math.Vec3d(-f.z,0,f.x)),d.y,sw.yaw(),
                        sw.target()<0?"no one":mc.world.getEntityById(sw.target())==mc.player?"me":String.valueOf(sw.target())));}
            }
            int n=c.targets().size();Integer was=swingStruck.put(c.id(),n);
            if(was==null?n>0:n>was)note(String.format(Locale.ROOT,"%s's hit %d struck %d (at its age %.0f ticks)",name(c.caster()),c.combo(),n,c.age(0)));
            // (2.80.0) the empowered first's swords: each as it is thrown and where it stopped
            var swords=dev.sangwoo.celestialfall.client.isosang.IsosangClient.swords(c.id());
            if(swords!=null)for(int i=0;i<swords.length;i++){
                var w=swords[i];if(w==null)continue;String key=c.id()+"/"+i+"/"+w.landed();
                if(swordsSeen.add(key))note(String.format(Locale.ROOT,"%s's sword %d %s: from %.2f %.2f %.2f way %.2f %.2f %.2f, %s %.2f blocks (thrown %.0f ticks in; heard at its age %.0f)",
                    name(c.caster()),i,w.landed()?"stopped":"thrown",w.from().x,w.from().y,w.from().z,w.dir().x,w.dir().y,w.dir().z,w.landed()?"flew":"may fly",w.end(),w.thrown(),c.age(0)));
            }
        }
        // (2.113.0) own H gauge as the HUD has it (every second while it drains), each formation's planned end as told and
        // when it is gone here, and own slow (the combat's speed modifier)
        {
            String g=dev.sangwoo.celestialfall.client.isosang.IsosangGaugeHud.units()+"/"+dev.sangwoo.celestialfall.client.isosang.IsosangGaugeHud.onH();
            if(!g.equals(gaugeSeen)){gaugeSeen=g;note(String.format(Locale.ROOT,"own H gauge: %d/%d%s, shown %.3f (world tick %d)",dev.sangwoo.celestialfall.client.isosang.IsosangGaugeHud.units(),dev.sangwoo.celestialfall.isosang.IsosangRules.GAUGE_FULL,
                dev.sangwoo.celestialfall.client.isosang.IsosangGaugeHud.onH()?" on H":"",dev.sangwoo.celestialfall.client.isosang.IsosangGaugeHud.fillNow(),mc.world.getTime()));}
            if(dev.sangwoo.celestialfall.client.isosang.IsosangGaugeHud.onH()&&mc.world.getTime()%20==0)note(String.format(Locale.ROOT,"own H gauge on H: %.3f left (world tick %d)",dev.sangwoo.celestialfall.client.isosang.IsosangGaugeHud.fillNow(),mc.world.getTime()));
            var seenNow=new java.util.HashSet<java.util.UUID>();
            for(var c:dev.sangwoo.celestialfall.client.isosang.IsosangClient.SWINGS.values()){
                if(c.combo()!=dev.sangwoo.celestialfall.isosang.IsosangRules.FORMATION)continue;
                seenNow.add(c.id());formAge.put(c.id(),c.age(0)/20f);
                float plan=dev.sangwoo.celestialfall.client.isosang.IsosangClient.plannedEnd(c.id());
                if(planSeen.add(c.id()+"/"+plan))note(String.format(Locale.ROOT,"%s's formation: its swords flare %.2f s in (as told; its age %.2f s)",name(c.caster()),plan,c.age(0)/20));
                if(c.age(0)/20>=plan&&planSeen.add(c.id()+"/flared"))note(String.format(Locale.ROOT,"%s's formation flares here at its age %.2f s (planned %.2f s)",name(c.caster()),c.age(0)/20,plan));
            }
            for(var e:new java.util.ArrayList<>(formAge.entrySet()))if(!seenNow.contains(e.getKey())){note(String.format(Locale.ROOT,"a formation is gone here (last at its age %.2f s)",e.getValue()));formAge.remove(e.getKey());}
            var sp=mc.player.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MOVEMENT_SPEED);var mod=sp==null?null:sp.getModifier(dev.sangwoo.celestialfall.combat.CombatManager.SLOW);
            String w=mod==null?"none":String.format(Locale.ROOT,"%.2f",mod.getValue());
            if(!w.equals(slowSeen)){slowSeen=w;note("own slow: "+w+" (world tick "+mc.world.getTime()+")");}
        }
        var self=mc.player;boolean charged=dev.sangwoo.celestialfall.client.isosang.IsosangClient.charged(self.getUuid());long eReady=dev.sangwoo.celestialfall.client.isosang.IsosangClient.eReady(self.getUuid());
        String e=charged+"/"+eReady;if(!e.equals(eSeen)){eSeen=e;note("own E: "+(charged?"empowered":"not empowered")+", ready again at "+eReady+" (world tick "+now+")");}
        long rReady=dev.sangwoo.celestialfall.client.isosang.IsosangClient.rReady(self.getUuid());
        if(rReady!=rSeen){rSeen=rReady;note("own R: ready again at "+rReady+" (world tick "+now+")");}
        // (2.82.0) H's formation: its middle as told, and every second the caster's height over it, as it is and as drawn
        // (2.83.0) G: its recording and where it strikes as told, then every half second this client's space (the world
        // hidden for the caster's cutscene only) and camera, and whether its landing is drawn here
        long gReady=dev.sangwoo.celestialfall.client.isosang.IsosangClient.gReady(self.getUuid());
        if(gReady!=gSeen){gSeen=gReady;note("own G: ready again at "+gReady+" (world tick "+now+")");}
        for(var c:dev.sangwoo.celestialfall.client.isosang.IsosangClient.SWINGS.values()){
            if(c.combo()!=dev.sangwoo.celestialfall.isosang.IsosangRules.ULTIMATE)continue;
            var u=dev.sangwoo.celestialfall.client.isosang.IsosangClient.ultimate(c.id());var who=mc.world.getPlayerByUuid(c.caster());
            if(u!=null&&who!=null&&ultSeen.add(c.id()+"/told")){var f=net.minecraft.util.math.Vec3d.fromPolar(0,c.yaw());var d=u.strike().subtract(c.origin());
                note(String.format(Locale.ROOT,"%s's G: recording %d, it strikes %.2f ahead (%.2f to the side, %.2f up) of where it stood",name(c.caster()),u.variant()+1,d.dotProduct(f),d.dotProduct(new net.minecraft.util.math.Vec3d(-f.z,0,f.x)),d.y));}
            int half=(int)Math.floor(c.age(0)/10);
            if(ultSeen.add(c.id()+"/"+half))note(String.format(Locale.ROOT,"%s's G at %.1f s: here the space is %d (-1 the world), the camera %s, its landing %s",name(c.caster()),c.age(0)/20,
                dev.sangwoo.celestialfall.client.isosang.GStage.space(0),dev.sangwoo.celestialfall.client.CinematicDirector.isActive()?"in its cutscene":"the game's",
                dev.sangwoo.celestialfall.client.meteor.MeteorFx.blasting(c.id())?"drawn":"not drawn"));
        }
        long hReady=dev.sangwoo.celestialfall.client.isosang.IsosangClient.hReady(self.getUuid());
        if(hReady!=hSeen){hSeen=hReady;note("own H: ready again at "+hReady+" (world tick "+now+")");}
        for(var c:dev.sangwoo.celestialfall.client.isosang.IsosangClient.SWINGS.values()){
            if(c.combo()!=dev.sangwoo.celestialfall.isosang.IsosangRules.FORMATION)continue;
            var form=dev.sangwoo.celestialfall.client.isosang.IsosangClient.formation(c.id());var who=mc.world.getPlayerByUuid(c.caster());if(form==null||who==null)continue;
            int sec=(int)Math.floor(c.age(0)/20);float end=dev.sangwoo.celestialfall.client.isosang.IsosangClient.formationEnd(c.id());
            // (2.82.3: every other tick as the caster leaps across, 1.1 to 2.1 s; else every second)
            int tick=(int)Math.floor(c.age(0));boolean leap=tick>=22&&tick<=42;
            String key=c.id()+"/"+(leap?"t"+(tick/2):sec)+"/"+(Float.isNaN(end)?"":"end");
            if(formationSeen.add(key)){
                // (as the body is drawn at the frame's start: where it is between ticks, getLerpedPos, moved as the plan has it)
                var at=who.getLerpedPos(0);var d=at.subtract(form.centre());
                // (2.82.3) and where the plan has them level (2.82.4: where they stood, on the formation's outer ring, its
                // middle ahead): how far off it they are and are drawn (drawn where they are: no lag to make up level)
                var plan=dev.sangwoo.celestialfall.client.isosang.IsosangClient.spot(form);
                var drawn=at;
                note(String.format(Locale.ROOT,"%s's formation at its age %.2f s: the caster %.2f over its middle (%.2f off it level; %.2f off the plan, drawn %.2f off it, the plan %.2f from the middle), drawn %.2f over it (planned %.2f)%s",name(c.caster()),c.age(0)/20,d.y,Math.hypot(d.x,d.z),
                    Math.hypot(at.x-plan.x,at.z-plan.z),Math.hypot(drawn.x-plan.x,drawn.z-plan.z),Math.hypot(plan.x-form.centre().x,plan.z-form.centre().z),
                    d.y+dev.sangwoo.celestialfall.client.isosang.IsosangClient.lift(c.caster(),0),Math.max(0,dev.sangwoo.celestialfall.isosang.IsosangRules.planned(c.age(0)/20.0)),
                    Float.isNaN(end)?"":String.format(Locale.ROOT," (ended early at %.2f s)",end)));
            }
        }
    }
    /** (2.95.0) H basic attack volleys seen (by swing and what of it was logged), and the own one's ready tick last logged. */
    private final java.util.Set<String> volleySeen=new java.util.HashSet<>();private long vReadySeen=-1;
    /**
     * H's basic attack as this client sees it (2.95.0): each volley as it is heard (whose, on whom: me or another, how
     * late), where its swords come down as drawn here against the watcher's chest as drawn here, how many of its swords
     * are drawn as they fan out (6 ticks in), fly (14) and strike (22), and gone (30); the own one's ready tick as told.
     */
    private void volleyWatch(){
        for(var c:dev.sangwoo.celestialfall.client.isosang.IsosangClient.SWINGS.values()){
            if(c.combo()!=dev.sangwoo.celestialfall.isosang.IsosangRules.VOLLEY)continue;
            var v=dev.sangwoo.celestialfall.client.isosang.IsosangClient.volley(c.id());if(v==null)continue;
            if(volleySeen.add(c.id()+"/heard")){var e=mc.world.getEntityById(v.target());
                note(String.format(Locale.ROOT,"%s's volley heard %.1f ticks into it: on %s, at %.2f %.2f %.2f",name(c.caster()),c.age(0),v.target()<0?"no one":e==mc.player?"me":e instanceof net.minecraft.entity.player.PlayerEntity q?q.getGameProfile().getName():"entity "+v.target(),v.point().x,v.point().y,v.point().z));}
            int age=(int)Math.floor(c.age(0));
            for(int at:new int[]{6,14,22,30})if(age>=at&&volleySeen.add(c.id()+"/"+at)){
                var to=dev.sangwoo.celestialfall.client.isosang.IsosangClient.volleyAt(c.id(),0);var w=v.target()>=0?mc.world.getEntityById(v.target()):null;
                note(String.format(Locale.ROOT,"%s's volley +%d: %d swords drawn, coming down %s",name(c.caster()),age,dev.sangwoo.celestialfall.client.isosang.IsosangClient.volleyDrawn(c.id(),0),
                    to==null?"nowhere":w==null?String.format(Locale.ROOT,"at %.2f %.2f %.2f",to.x,to.y,to.z):String.format(Locale.ROOT,"%.2f off its foe's chest as drawn here",to.distanceTo(w.getLerpedPos(0).add(0,w.getHeight()*.55,0)))));
            }
        }
        long vr=dev.sangwoo.celestialfall.client.isosang.IsosangClient.vReady(mc.player.getUuid());
        if(vr!=vReadySeen){vReadySeen=vr;note("own volley: ready again at "+vr+" (world tick "+mc.world.getTime()+")");}
    }
    /** (2.96.0) T's seen (by swing and its tick), and the own T's readiness last logged. */
    private final java.util.Set<String> tSeen=new java.util.HashSet<>();private long tReadySeen=-1;
    /**
     * T as this client sees it (2.96.0): each as it is heard (on whom, where she lands against the watcher's feet as drawn
     * here, the swords she flies from and to, how late), every tick of it the caster hidden or not, how far off the plan
     * (the formation's, IsosangClient.spot) it is and is drawn level and how high it is drawn over the plan's height, how
     * many swords are drawn; the own T's readiness as the server told it.
     */
    private void tWatch(){
        for(var c:dev.sangwoo.celestialfall.client.isosang.IsosangClient.SWINGS.values()){
            if(c.combo()!=dev.sangwoo.celestialfall.isosang.IsosangRules.LUNGE)continue;
            var run=dev.sangwoo.celestialfall.client.isosang.IsosangClient.lunge(c.id());var v=dev.sangwoo.celestialfall.client.isosang.IsosangClient.volley(c.id());if(run==null||v==null)continue;
            var who=mc.world.getPlayerByUuid(c.caster());
            if(tSeen.add(c.id()+"/heard")){var e=mc.world.getEntityById(v.target());var w=mc.world.getPlayers().stream().filter(q->q!=who).findFirst().orElse(null);
                note(String.format(Locale.ROOT,"%s's T heard %.1f ticks into it: on %s, at %.2f %.2f %.2f; lands at %.2f %.2f %.2f (%s), from sword %d to sword %d",name(c.caster()),c.age(0),
                    v.target()<0?"no one":e==mc.player?"me":e instanceof net.minecraft.entity.player.PlayerEntity q?q.getGameProfile().getName():"entity "+v.target(),v.point().x,v.point().y,v.point().z,
                    run.past().x,run.past().y,run.past().z,w==null?"no watcher":String.format(Locale.ROOT,"%.2f from the watcher's feet",run.past().distanceTo(w.getLerpedPos(0))),run.from(),run.to()));}
            int age=(int)Math.floor(c.age(0));
            if(who!=null&&age>=0&&age<=dev.sangwoo.celestialfall.isosang.IsosangRules.LUNGE_LENGTH&&tSeen.add(c.id()+"/"+age)){
                var formSwing=dev.sangwoo.celestialfall.client.isosang.IsosangClient.formationOf(c.caster());
                var form=formSwing==null?null:dev.sangwoo.celestialfall.client.isosang.IsosangClient.formation(formSwing.id());
                if(form!=null){
                    double fa=formSwing.age(0);var plan=dev.sangwoo.celestialfall.client.isosang.IsosangClient.spot(formSwing.id(),form,fa);var at=who.getLerpedPos(0);
                    var drawn=at.add(dev.sangwoo.celestialfall.client.isosang.IsosangClient.shift(c.caster(),0));
                    double high=at.y+dev.sangwoo.celestialfall.client.isosang.IsosangClient.lift(c.caster(),0)-form.centre().y,planned=dev.sangwoo.celestialfall.client.isosang.IsosangClient.raised(formSwing.id(),fa/20.0);
                    note(String.format(Locale.ROOT,"%s's T +%d: hidden %s, %.2f off the plan level (drawn %.2f), drawn %.2f over its ground (planned %.2f), %d swords drawn",name(c.caster()),age,
                        dev.sangwoo.celestialfall.client.isosang.SwordStep.hides(who),Math.hypot(at.x-plan.x,at.z-plan.z),Math.hypot(drawn.x-plan.x,drawn.z-plan.z),high,planned,
                        dev.sangwoo.celestialfall.client.isosang.IsosangClient.volleyDrawn(c.id(),0)));
                }
            }
        }
        long tr=dev.sangwoo.celestialfall.client.isosang.IsosangClient.tReady(mc.player.getUuid());
        if(tr!=tReadySeen){tReadySeen=tr;note("own T: ready again at "+tr+" (world tick "+mc.world.getTime()+")");}
    }
    /** (2.97.0) Y's ticks seen (by swing and its tick), and the own Y's readiness last logged. */
    private final java.util.Set<String> ySeen=new java.util.HashSet<>();private long yReadySeen=-1;private boolean heldSeen;
    /** (2.112.0) X Chara's G as this client has it: its moments last logged, whether its camera was in its strange space, whether it was held, the marks logged. */
    private String xState="";private boolean xCamera,xHeld;private final java.util.Set<String> xSeen=new java.util.HashSet<>();
    /** (2.114.0) X Chara's basic attack as this client has it: the swing last logged, the sounds logged so far, the hit count last logged. */
    private String knifeState="";private int knifeHeard,knifeHits=-1;private final java.util.Set<String> knifeSeen=new java.util.HashSet<>();
    /**
     * X Chara's basic attack as this client sees it (2.114.0, MP_ONLY=xcharam1): every swing as it is heard (whose, which
     * hit, how many ticks into it, whether it stopped short), each blow's struck as the server told it, every sound this
     * client started, its own hit count as its HUD has it, and for the watcher whether a blow holds it (its action locked).
     */
    private void knifeWatch(){
        for(var p:mc.world.getPlayers()){
            String desc=dev.sangwoo.celestialfall.client.xchara.KnifeClient.describe(p,0);if(desc==null)continue;
            String[] v=desc.split(",");var cast=dev.sangwoo.celestialfall.client.xchara.KnifeClient.SWINGS.values().stream().filter(c->c.caster().equals(p.getUuid())).reduce((a,b)->b).orElse(null);
            if(cast==null)continue;
            String key=cast.id()+":"+v[2];
            if(!key.equals(knifeState)){knifeState=key;note(String.format(Locale.ROOT,"%s's hit %s (began %d): heard %s ticks into it, stopped short %s, the body driven %s",name(p.getUuid()),v[0],cast.start(),v[1],v[2],
                dev.sangwoo.celestialfall.client.xchara.KnifeClient.animated(p.getUuid())!=null));}
            for(int i=0;i<dev.sangwoo.celestialfall.xchara.XCharaCombo.blows(cast.combo());i++){
                boolean me=cast.targets().stream().anyMatch(t->t.entity()==mc.player.getId());
                if(cast.age(0)>=dev.sangwoo.celestialfall.xchara.XCharaCombo.blowAt(cast.combo(),i)+3&&knifeSeen.add(cast.id()+"/"+i))
                    note(String.format(Locale.ROOT,"  its blow %d: %d struck so far by the server's word (%s)",i,cast.targets().size(),me?"me among them":"not me"));
            }
        }
        var heard=dev.sangwoo.celestialfall.client.xchara.KnifeClient.HEARD;
        if(heard.size()<knifeHeard)knifeHeard=0;
        for(;knifeHeard<heard.size();knifeHeard++)note("  sound: "+heard.get(knifeHeard));
        int hits=dev.sangwoo.celestialfall.client.HitCounterHud.count;
        if(hits!=knifeHits){knifeHits=hits;note("my hit count "+hits);}
        boolean locked=dev.sangwoo.celestialfall.client.CombatClient.actionLocked();
        flag("action_locked",locked);
        // (2.124.0) the jab: whose face its X is on here, and whether it lights a knife here with the hack off
        String marks=dev.sangwoo.celestialfall.client.xchara.CorruptionJab.describe(0);var on=new StringBuilder();
        if(!marks.isEmpty())for(String k:marks.split(" ")){
            int id=Integer.parseInt(k.substring(0,k.indexOf(':')));
            if(dev.sangwoo.celestialfall.client.xchara.CorruptionJab.marked(id))on.append(id==mc.player.getId()?"me":mc.world.getEntityById(id) instanceof net.minecraft.entity.player.PlayerEntity q?name(q.getUuid()):"entity "+id).append(' ');
        }
        if(!on.toString().equals(jabMarks)){jabMarks=on.toString();note("the jab's X here: "+(jabMarks.isEmpty()?"on no one":"on "+jabMarks.trim()+" ("+marks+")"));}
        for(var p:mc.world.getPlayers()){
            boolean lit=dev.sangwoo.celestialfall.client.xchara.CorruptionJab.knife(p.getUuid(),0)!=null;
            if(lit!=jabLit.contains(p.getUuid())){
                if(lit)jabLit.add(p.getUuid());else jabLit.remove(p.getUuid());
                note(String.format(Locale.ROOT,"%s's knife lit by the jab here: %s (their hack %s)",name(p.getUuid()),lit,dev.sangwoo.celestialfall.client.xchara.HackMode.on(p)?"on":"off"));
            }
        }
    }
    private String jabMarks="";private final java.util.Set<UUID> jabLit=new java.util.HashSet<>();
    private final Map<UUID,String> cloneState=new HashMap<>(),cloneSounds=new HashMap<>();private boolean cloneHeld;
    /**
     * (2.125.0) X Chara's double as this client sees it: each player's as it changes here (seized, in the wall, ended and
     * how), whether the double is drawn here, where the one seized is drawn against where this client has them, and
     * whether it holds this client's player where they stand.
     */
    private String weakenState="";private final Map<UUID,String> weakenSounds=new HashMap<>();private boolean weakenHeld;
    /** (2.126.0, MP_ONLY=xcharat) X Chara's weakening as this client has it: whom it holds weakened and the casts it heard of as they change, the warning sound begun, whether it holds this player, and its cooldown here. */
    private void weakenWatch(){
        String desc=dev.sangwoo.celestialfall.client.xchara.WeakenClient.describe(0);
        String key=desc.replaceAll(":[0-9.]+","").replaceAll("@[0-9.]+","");
        if(!key.equals(weakenState)){
            weakenState=key;
            var b=new StringBuilder();
            for(String part:desc.split(" ")){if(part.isEmpty()||part.startsWith("cast"))continue;int id=Integer.parseInt(part.substring(0,part.indexOf(':')));var e=mc.world.getEntityById(id);
                b.append(' ').append(e==null?"entity "+id+" (not here)":e==mc.player?"me":e.getName().getString()).append(part.substring(part.indexOf(':'))).append("s");}
            note("weakened here:"+(b.length()==0?" nobody":b)+" ["+desc+"]; a blow of mine at the other is x"+factor());
        }
        for(var p:mc.world.getPlayers()){
            String sounds=dev.sangwoo.celestialfall.client.xchara.WeakenClient.sounds(p.getUuid());if(sounds==null||sounds.equals(weakenSounds.get(p.getUuid())))continue;
            weakenSounds.put(p.getUuid(),sounds);
            note("  "+name(p.getUuid())+"'s weakening's warning sound here: "+(sounds.equals("1")?"begun":sounds.equals("0")?"asked for":"none"));
        }
        boolean held=dev.sangwoo.celestialfall.client.xchara.WeakenClient.holds(mc.player);
        if(held!=weakenHeld){weakenHeld=held;note("the weakening holds me here: "+held);}
        long ready=dev.sangwoo.celestialfall.client.xchara.WeakenClient.ready(mc.player.getUuid());
        Object was=flags.get("weaken_ready");if(was==null||(Long)was!=ready){flags.put("weaken_ready",ready);if(ready>Long.MIN_VALUE)note("my weakening ready again at "+ready+" here (now "+mc.world.getTime()+": "+String.format(Locale.ROOT,"%.1f",(ready-mc.world.getTime())/20.0)+" s)");}
    }
    private final Map<UUID,String> shotState=new HashMap<>();private int shotHeard;
    /**
     * (2.130.0, MP_ONLY=xcharashot) X Chara's knives shot as this client draws them: each player's four knives as they
     * change (shown, flying, whom each struck and how far along, whether they took it), their sounds as they are
     * started, and the cooldown here.
     */
    private void shotWatch(){
        for(var p:mc.world.getPlayers()){
            StringBuilder s=new StringBuilder();boolean any=false;
            // (2.131.0, MP_ONLY=xcharaknives: the three small knives thrown instead, as CorruptionKnives draws them)
            boolean small=ONLY.equals("xcharaknives");
            for(int k=0;k<(small?3:4);k++){
                String d=small?dev.sangwoo.celestialfall.client.xchara.CorruptionKnives.describe(p,k,0):dev.sangwoo.celestialfall.client.xchara.BladeShot.describe(p,k,0);if(d==null){s.setLength(0);break;}
                String[] v=d.split(",");any=true;int at=small?5:6;
                s.append(' ').append(k).append(':').append(Float.parseFloat(v[0])<=0?"-":v[1].equals("1")?"flying":small?"in hand":"hangs").append(v[at].equals("-1")?"":"/struck "+v[at]+" at "+v[at+1]+(v[at+2].equals("1")?" took":" not taken"));
            }
            String key=any?s.toString():"";
            if(key.equals(shotState.getOrDefault(p.getUuid(),"")))continue;
            shotState.put(p.getUuid(),key);
            note(name(p.getUuid())+"'s knives here:"+(any?key+" ("+dev.sangwoo.celestialfall.client.xchara.KnifeClient.describe(p,0)+")":" none"));
        }
        var heard=dev.sangwoo.celestialfall.client.xchara.KnifeClient.HEARD;
        if(heard.size()<shotHeard)shotHeard=0;
        for(;shotHeard<heard.size();shotHeard++)if(heard.get(shotHeard).contains("kni"))note("  knives' sound: "+heard.get(shotHeard));
        long ready=ONLY.equals("xcharaknives")?dev.sangwoo.celestialfall.client.xchara.KnifeClient.knivesReady(mc.player.getUuid()):dev.sangwoo.celestialfall.client.xchara.KnifeClient.shotReady(mc.player.getUuid());
        Object was=flags.get("shot_ready");if(was==null||(Long)was!=ready){flags.put("shot_ready",ready);if(ready>0)note("my knives ready again at "+ready+" here (now "+mc.world.getTime()+": "+String.format(Locale.ROOT,"%.1f",(ready-mc.world.getTime())/20.0)+" s)");}
    }
    private String xslashKnown="";private int xslashHeard;private boolean xslashSealed,xslashGuard;private long xslashReadyHere=Long.MIN_VALUE;
    /**
     * (2.134.0, MP_ONLY=xcharax) X Chara's great X slash as this client has it: the X it knows of as they change (how far
     * each goes, how many it struck, gone early) and whom it holds glitched; this client's own player's glitch by the
     * server's word (what its HUD's "가드 불가" shows) and its guard; the sounds as they are started; and its cooldown here.
     */
    private void xslashWatch(){
        String d=dev.sangwoo.celestialfall.client.xchara.XSlash.describe(0);
        var kb=new StringBuilder();
        for(String tok:d.split(" ")){if(tok.isEmpty())continue;kb.append(' ').append(tok.startsWith("x")?tok:tok.substring(0,tok.indexOf(':')));}
        String key=kb.toString();
        if(!key.equals(xslashKnown)){
            xslashKnown=key;var b=new StringBuilder();
            for(String tok:d.split(" ")){
                if(tok.isEmpty())continue;
                if(tok.startsWith("x")){b.append(" X (reach:struck) ").append(tok.substring(1));continue;}
                int id=Integer.parseInt(tok.substring(0,tok.indexOf(':')));var e=mc.world.getEntityById(id);
                b.append(" glitched ").append(e==null?"entity "+id:e==mc.player?"me":e.getName().getString()).append(' ').append(tok.substring(tok.indexOf(':')+1)).append(" s left");
            }
            note("X slash here:"+(b.length()==0?" nothing":b));
        }
        var snap=dev.sangwoo.celestialfall.client.CombatClient.snapshot(mc.player.getUuid());long now=mc.world.getTime();
        boolean sealed=snap.sealed(now);
        if(sealed!=xslashSealed){xslashSealed=sealed;note(String.format(Locale.ROOT,"I am glitched here (the server's word, as the HUD's \"가드 불가\" shows): %s, until %d (now %d)",sealed,snap.sealedUntil(),now));}
        boolean guard=snap.guard();
        if(guard!=xslashGuard){xslashGuard=guard;note("my guard by the server's word: "+guard+" (the guard key asked for: "+Files.exists(OUT.resolve("guard"))+")");}
        var heard=dev.sangwoo.celestialfall.client.xchara.KnifeClient.HEARD;
        if(heard.size()<xslashHeard)xslashHeard=0;
        for(;xslashHeard<heard.size();xslashHeard++)note("  sound: "+heard.get(xslashHeard));
        long ready=dev.sangwoo.celestialfall.client.xchara.KnifeClient.xslashReady(mc.player.getUuid());
        if(ready!=xslashReadyHere){xslashReadyHere=ready;if(ready>0)note("my X slash ready again at "+ready+" here (now "+now+": "+String.format(Locale.ROOT,"%.1f",(ready-now)/20.0)+" s)");}
    }
    private final Map<String,String> eraseState=new HashMap<>();private int eraseHeard;private boolean eraseWalking;private net.minecraft.util.math.Vec3d eraseWalkAt;
    /**
     * (2.133.0, MP_ONLY=xcharaerase) X Chara's terrain delete as this client has it: each player's press as it begins or
     * stops short, and a tick at a time through it how far its panel's arm is up and its hand down and how lit the panel
     * is; every call it knows of as it comes and as whom its bursts struck changes (whose, its grounds: what each is, its
     * corner, its top, whom it is under, where its "!!!" shows; its cubes' lift, cut); its cubes here a second at a time
     * and whether this client stands its own player on one; the caster's own aim as it presses; its sounds as they are
     * started; and its cooldown here. The watcher walks to its left while the caster asks ("WALK+").
     */
    private void eraseWatch(){
        for(var p:mc.world.getPlayers()){
            var c=dev.sangwoo.celestialfall.client.xchara.KnifeClient.eraseOf(p.getUuid());
            String key=c==null?"-":c.id()+"/"+(dev.sangwoo.celestialfall.client.xchara.KnifeClient.until(c.id())<1e6f);
            if(!key.equals(eraseState.get("cast "+p.getUuid()))){
                eraseState.put("cast "+p.getUuid(),key);
                if(c!=null)note(String.format(Locale.ROOT,"%s's press here: %d ticks in%s",name(p.getUuid()),(int)Math.floor(c.age(0)),key.endsWith("true")?" (stopped short)":""));
            }
            if(c!=null&&c.age(0)<=dev.sangwoo.celestialfall.xchara.EraseRules.LENGTH+2){
                float[] pr=dev.sangwoo.celestialfall.client.xchara.ErasePress.press(p.getUuid(),0);
                if(pr!=null)note(String.format(Locale.ROOT,"  %s's panel %d ticks in: arm %.2f, hand %.2f, lit %.2f",name(p.getUuid()),(int)Math.floor(c.age(0)),pr[0],pr[1],pr[2]));
            }
        }
        var lines=dev.sangwoo.celestialfall.client.xchara.EraseClient.all(0);
        String all=String.join(" | ",lines.stream().map(l->l.replaceAll("age [0-9.]+","").replaceAll("lift [-0-9.]+","lift up")).toList());
        if(!all.equals(eraseState.get("calls"))){eraseState.put("calls",all);note("terrain deletes here: "+(lines.isEmpty()?"none":String.join(" | ",lines)));}
        // its cubes here, a second at a time: their tops, and whether this client stands its own player on one
        if(!lines.isEmpty()&&mc.world.getTime()%20==0){
            double on=dev.sangwoo.celestialfall.xchara.EraseCubes.on(mc.player);
            note(String.format(Locale.ROOT,"  cubes here: %s; me at feet %.2f, on the ground %s, on a cube %s",
                String.join(", ",dev.sangwoo.celestialfall.xchara.EraseCubes.cubes(mc.world).stream().map(c->String.format(Locale.ROOT,"%d,%d top %.2f",c.x0(),c.z0(),c.top())).toList()),
                mc.player.getY(),mc.player.isOnGround(),Double.isNaN(on)?"no":String.format(Locale.ROOT,"top %.2f",on)));
        }
        // the caster's own: where the middle of its screen points as it presses (the point sent with H)
        if(caster){
            var c=dev.sangwoo.celestialfall.client.xchara.KnifeClient.eraseOf(mc.player.getUuid());
            if(c!=null&&!String.valueOf(c.id()).equals(eraseState.get("aimed"))){
                eraseState.put("aimed",String.valueOf(c.id()));
                var at=dev.sangwoo.celestialfall.client.xchara.ErasePress.aimPoint(mc);
                note(String.format(Locale.ROOT,"my press here: aimed at %.2f %.2f %.2f by this client",at.x,at.y,at.z));
            }
        }
        var heard=dev.sangwoo.celestialfall.client.xchara.KnifeClient.HEARD;
        if(heard.size()<eraseHeard)eraseHeard=0;
        for(;eraseHeard<heard.size();eraseHeard++)if(heard.get(eraseHeard).contains("erase")||heard.get(eraseHeard).contains("hit 16"))note("  terrain delete's sound: "+heard.get(eraseHeard));
        long ready=dev.sangwoo.celestialfall.client.xchara.KnifeClient.eraseReady(mc.player.getUuid());
        Object was=flags.get("erase_ready");if(was==null||(Long)was!=ready){flags.put("erase_ready",ready);if(ready>0)note("my terrain delete ready again at "+ready+" here (now "+mc.world.getTime()+": "+String.format(Locale.ROOT,"%.1f",(ready-mc.world.getTime())/20.0)+" s)");}
        if(!caster){
            boolean walk=Files.exists(OUT.resolve("walk"));
            if(walk!=eraseWalking){eraseWalking=walk;key(GLFW_KEY_A,walk);eraseWalkAt=mc.player.getPos();note((walk?"press":"release")+" A (walk to its left, asked by the caster)");}
            else if(eraseWalking){var p=mc.player.getPos();note(String.format(Locale.ROOT,"walked %.3f blocks, feet %.2f%s",Math.hypot(p.x-eraseWalkAt.x,p.z-eraseWalkAt.z),p.y,CombatClient.actionLocked()?" (its actions locked)":""));eraseWalkAt=p;}
        }
    }
    private final Map<UUID,String> cutState=new HashMap<>();private int cutHeard;
    /**
     * (2.129.0, MP_ONLY=xcharacut) X Chara's three cuts as this client has them: each player's as they change (their
     * kind, their clock, whether they stopped short, where a going forward ends), and tick by tick through the going
     * where that player is here and how far from there this client draws them; their sound as it is started; and their
     * cooldown here.
     */
    private void cutWatch(){
        for(var p:mc.world.getPlayers()){
            var c=dev.sangwoo.celestialfall.client.xchara.KnifeClient.cutterOf(p.getUuid());
            if(c==null){if(cutState.remove(p.getUuid())!=null)note(name(p.getUuid())+"'s cuts gone here");continue;}
            var to=dev.sangwoo.celestialfall.client.xchara.KnifeClient.dash(c.id());int age=(int)Math.floor(c.age(0));
            boolean stopped=dev.sangwoo.celestialfall.client.xchara.KnifeClient.until(c.id())<1e6f;
            String key=c.id()+"/"+stopped+"/"+(age<=14||age==20||age==26?age:-1);
            if(key.equals(cutState.get(p.getUuid())))continue;
            cutState.put(p.getUuid(),key);
            var off=dev.sangwoo.celestialfall.client.xchara.EdgeCutter.offset(p.getUuid(),0);
            note(String.format(Locale.ROOT,"%s's cuts here: kind %d, %d ticks in%s, goes forward %s; they are (%.2f, %.2f, %.2f) from where it began here, drawn %s from there",name(p.getUuid()),c.combo(),age,stopped?" (stopped short)":"",
                to==null?"nowhere":String.format(Locale.ROOT,"to (%.2f, %.2f, %.2f) from where it began",to.x-c.origin().x,to.y-c.origin().y,to.z-c.origin().z),
                p.getX()-c.origin().x,p.getY()-c.origin().y,p.getZ()-c.origin().z,off==null?"nowhere else":String.format(Locale.ROOT,"(%.2f, %.2f, %.2f)",off.x,off.y,off.z)));
        }
        var heard=dev.sangwoo.celestialfall.client.xchara.KnifeClient.HEARD;
        if(heard.size()<cutHeard)cutHeard=0;
        for(;cutHeard<heard.size();cutHeard++)if(heard.get(cutHeard).contains("cutter"))note("  cuts' sound: "+heard.get(cutHeard));
        long ready=dev.sangwoo.celestialfall.client.xchara.KnifeClient.cutterReady(mc.player.getUuid());
        Object was=flags.get("cutter_ready");if(was==null||(Long)was!=ready){flags.put("cutter_ready",ready);if(ready>0)note("my cuts ready again at "+ready+" here (now "+mc.world.getTime()+": "+String.format(Locale.ROOT,"%.1f",(ready-mc.world.getTime())/20.0)+" s)");}
    }
    private final Map<UUID,String> slamState=new HashMap<>();private int slamHeard;
    /**
     * (2.128.0, MP_ONLY=xcharaslam) X Chara's slam as this client has it: each player's slam as it changes (its clock,
     * whether it stopped short, how high it rises, where it comes down once that is heard and how far into it), and at
     * a few ticks of it where that player is here and how far from there this client draws them, and whether their
     * knife is lit; its sounds as they are started; and its cooldown here.
     */
    private void slamWatch(){
        for(var p:mc.world.getPlayers()){
            var c=dev.sangwoo.celestialfall.client.xchara.KnifeClient.slamOf(p.getUuid());
            boolean lit=dev.sangwoo.celestialfall.client.xchara.HackMode.knifeLook(p.getUuid(),0)!=null;
            if(c==null){if(slamState.remove(p.getUuid())!=null)note(name(p.getUuid())+"'s slam gone here; their knife lit "+lit);continue;}
            var info=dev.sangwoo.celestialfall.client.xchara.KnifeClient.slam(c.id());int age=(int)Math.floor(c.age(0));
            boolean stopped=dev.sangwoo.celestialfall.client.xchara.KnifeClient.until(c.id())<1e6f;
            String key=c.id()+"/"+stopped+"/"+(info!=null&&info.land!=null)+"/"+(age==2||age==12||age==25||age==40||age==60||age==64||age==66||age==68||age==70||age==74||age==80||age==90?age:-1)+"/"+lit;
            if(key.equals(slamState.get(p.getUuid())))continue;
            slamState.put(p.getUuid(),key);
            var off=dev.sangwoo.celestialfall.client.xchara.OverwriteSlam.offset(p.getUuid(),0);
            note(String.format(Locale.ROOT,"%s's slam here: %d ticks in%s, rise %s, comes down %s; they are at (%.2f, %.2f, %.2f) here (%.2f, %.2f, %.2f from where it began), drawn %s from there; knife lit %s",name(p.getUuid()),age,stopped?" (stopped short)":"",
                info==null?"?":String.format(Locale.ROOT,"%.2f",info.rise),info==null||info.land==null?"not heard":String.format(Locale.ROOT,"(%.2f, %.2f, %.2f) from where it began, heard %.0f ticks in",info.land.x-c.origin().x,info.land.y-c.origin().y,info.land.z-c.origin().z,info.heard),
                p.getX(),p.getY(),p.getZ(),p.getX()-c.origin().x,p.getY()-c.origin().y,p.getZ()-c.origin().z,off==null?"nowhere else":String.format(Locale.ROOT,"(%.2f, %.2f, %.2f)",off.x,off.y,off.z),lit));
        }
        var heard=dev.sangwoo.celestialfall.client.xchara.KnifeClient.HEARD;
        if(heard.size()<slamHeard)slamHeard=0;
        for(;slamHeard<heard.size();slamHeard++)if(heard.get(slamHeard).contains("slam"))note("  slam sound: "+heard.get(slamHeard));
        long ready=dev.sangwoo.celestialfall.client.xchara.KnifeClient.slamReady(mc.player.getUuid());
        Object was=flags.get("slam_ready");if(was==null||(Long)was!=ready){flags.put("slam_ready",ready);if(ready>0)note("my slam ready again at "+ready+" here (now "+mc.world.getTime()+": "+String.format(Locale.ROOT,"%.1f",(ready-mc.world.getTime())/20.0)+" s)");}
    }
    private String blinkState="";private final Map<UUID,String> blinkSounds=new HashMap<>();
    /**
     * (2.138.0, MP_ONLY=xcharaz) X Chara's teleport as this client has it: the casts it heard of as they change (and
     * then where the other player is here, how far from me, and how far from there they are drawn), its sound begun,
     * and its cooldown here.
     */
    private void blinkWatch(){
        String desc=dev.sangwoo.celestialfall.client.xchara.BlinkClient.describe(0);
        String key=desc.replaceAll("@[0-9.]+,(-?[0-9]+),-?[0-9.]+,","@,$1,");
        if(!key.equals(blinkState)){
            blinkState=key;
            var b=new StringBuilder();
            for(var p:mc.world.getPlayers()){if(p==mc.player)continue;var off=dev.sangwoo.celestialfall.client.xchara.BlinkClient.offset(p,0);
                b.append(String.format(Locale.ROOT,"; %s at (%.2f, %.2f, %.2f) here, %.2f from me, drawn %.2f from there, yaw %.0f",p.getName().getString(),p.getX(),p.getY(),p.getZ(),Math.hypot(p.getX()-mc.player.getX(),p.getZ()-mc.player.getZ()),off==null?0:off.length(),p.getYaw()));}
            note("teleport here: ["+desc+"]; I am at "+String.format(Locale.ROOT,"(%.2f, %.2f, %.2f), yaw %.0f",mc.player.getX(),mc.player.getY(),mc.player.getZ(),mc.player.getYaw())+b);
        }
        for(var p:mc.world.getPlayers()){
            String sounds=dev.sangwoo.celestialfall.client.xchara.BlinkClient.sounds(p.getUuid());if(sounds==null||sounds.equals(blinkSounds.get(p.getUuid())))continue;
            blinkSounds.put(p.getUuid(),sounds);
            note("  "+name(p.getUuid())+"'s teleport's sound here (1 begun, 0 asked for, - not asked for): "+sounds);
        }
        long ready=dev.sangwoo.celestialfall.client.xchara.BlinkClient.ready(mc.player.getUuid());
        Object was=flags.get("blink_ready");if(was==null||(Long)was!=ready){flags.put("blink_ready",ready);if(ready>Long.MIN_VALUE)note("my teleport ready again at "+ready+" here (now "+mc.world.getTime()+": "+String.format(Locale.ROOT,"%.1f",(ready-mc.world.getTime())/20.0)+" s)");}
    }
    private String pullState="";private final Map<UUID,String> pullSounds=new HashMap<>();private boolean pullHeld;
    /**
     * (2.127.0, MP_ONLY=xcharay) X Chara's pull as this client has it: the casts it heard of as they change (and then
     * where the other player is here, how far from me, and how far from there they are drawn), its two sounds begun,
     * whether it holds this player, and its cooldown here.
     */
    private void pullWatch(){
        String desc=dev.sangwoo.celestialfall.client.xchara.PullClient.describe(0);
        String key=desc.replaceAll("@[0-9.]+,(-?[0-9]+),-?[0-9.]+,","@,$1,");
        if(!key.equals(pullState)){
            pullState=key;
            var b=new StringBuilder();
            for(var p:mc.world.getPlayers()){if(p==mc.player)continue;var off=dev.sangwoo.celestialfall.client.xchara.PullClient.offset(p,0);
                b.append(String.format(Locale.ROOT,"; %s at (%.2f, %.2f, %.2f) here, %.2f from me, drawn %.2f from there, yaw %.0f",p.getName().getString(),p.getX(),p.getY(),p.getZ(),Math.hypot(p.getX()-mc.player.getX(),p.getZ()-mc.player.getZ()),off==null?0:off.length(),p.getYaw()));}
            note("pull here: ["+desc+"]; I am at "+String.format(Locale.ROOT,"(%.2f, %.2f, %.2f), yaw %.0f",mc.player.getX(),mc.player.getY(),mc.player.getZ(),mc.player.getYaw())+b);
        }
        for(var p:mc.world.getPlayers()){
            String sounds=dev.sangwoo.celestialfall.client.xchara.PullClient.sounds(p.getUuid());if(sounds==null||sounds.equals(pullSounds.get(p.getUuid())))continue;
            pullSounds.put(p.getUuid(),sounds);
            note("  "+name(p.getUuid())+"'s pull's sounds here (warning,burst; 1 begun, 0 asked for): "+sounds);
        }
        boolean held=dev.sangwoo.celestialfall.client.xchara.PullClient.holds(mc.player);
        if(held!=pullHeld){pullHeld=held;note("the pull holds me here: "+held);}
        long ready=dev.sangwoo.celestialfall.client.xchara.PullClient.ready(mc.player.getUuid());
        Object was=flags.get("pull_ready");if(was==null||(Long)was!=ready){flags.put("pull_ready",ready);if(ready>Long.MIN_VALUE)note("my pull ready again at "+ready+" here (now "+mc.world.getTime()+": "+String.format(Locale.ROOT,"%.1f",(ready-mc.world.getTime())/20.0)+" s)");}
    }
    private String factor(){
        for(var p:mc.world.getPlayers())if(p!=mc.player)return String.format(Locale.ROOT,"%.4f",dev.sangwoo.celestialfall.client.xchara.WeakenClient.factor(mc.player,p));
        return "?";
    }
    private void cloneWatch(){
        for(var p:mc.world.getPlayers()){
            String desc=dev.sangwoo.celestialfall.client.xchara.CloneClient.describe(p,0);if(desc==null)continue;
            String key=desc.substring(desc.indexOf(',')+1);
            if(key.equals(cloneState.get(p.getUuid())))continue;
            cloneState.put(p.getUuid(),key);
            var d=dev.sangwoo.celestialfall.client.xchara.CloneClient.of(p.getUuid());
            var e=mc.world.getEntityById(d.target);var off=e==null?null:dev.sangwoo.celestialfall.client.xchara.CloneClient.offset(e,0);
            note(String.format(Locale.ROOT,"%s's double here (seized,in the wall,ended,how) %s, %s ticks into it; the one marked %s, drawn %s from where this client has them; the wall's foot %.2f blocks along",
                name(p.getUuid()),key,desc.substring(0,desc.indexOf(',')),e==null?"not here":e==mc.player?"me":e.getName().getString(),off==null?"where they are":String.format(Locale.ROOT,"%.2f up %.2f off",off.y,Math.hypot(off.x,off.z)),
                d.wall.subtract(d.targetFrom).horizontalLength()));
        }
        for(var p:mc.world.getPlayers()){
            String sounds=dev.sangwoo.celestialfall.client.xchara.CloneClient.sounds(p.getUuid());if(sounds==null||sounds.equals(cloneSounds.get(p.getUuid())))continue;
            cloneSounds.put(p.getUuid(),sounds);
            String desc=dev.sangwoo.celestialfall.client.xchara.CloneClient.describe(p,0);
            note(String.format(Locale.ROOT,"  %s's double's sounds begun here (coming,throw,wall) %s, %s ticks into it",name(p.getUuid()),sounds,desc.substring(0,desc.indexOf(','))));
        }
        boolean held=dev.sangwoo.celestialfall.client.xchara.CloneClient.holds(mc.player);
        if(held!=cloneHeld){cloneHeld=held;note("the double holds me here: "+held);}
    }
    /** (2.115.0) X Chara's hack as this client has it: each player's state last logged, the sounds logged so far. */
    private final Map<UUID,String> hackState=new HashMap<>();private int hackHeard;
    /**
     * X Chara's hack as this client sees it (2.115.0, MP_ONLY=xcharaq): each player's as it changes here (on or off, and
     * whether the panel is drawn in their other hand), and every sound this client started for it.
     */
    private void hackWatch(){
        for(var p:mc.world.getPlayers()){
            String desc=dev.sangwoo.celestialfall.client.xchara.HackMode.describe(p,0);
            boolean panel=dev.sangwoo.celestialfall.client.xchara.HackMode.panel(p)!=null,lit=dev.sangwoo.celestialfall.client.xchara.HackMode.look(p.getUuid(),0)!=null;
            String key=(desc==null?"none":desc.substring(0,desc.indexOf(',')))+"/"+panel+"/"+lit;
            if(!key.equals(hackState.get(p.getUuid()))){
                hackState.put(p.getUuid(),key);
                note(String.format(Locale.ROOT,"%s's hack here: %s (its look drawn %s, the panel in their other hand %s, their body %d)",name(p.getUuid()),desc==null?"not known":desc.startsWith("1")?"on":"off",lit,panel,p.getId()));
            }
        }
        var heard=dev.sangwoo.celestialfall.client.xchara.HackMode.HEARD;
        if(heard.size()<hackHeard)hackHeard=0;
        for(;hackHeard<heard.size();hackHeard++)note("  hack sound: "+heard.get(hackHeard));
    }
    private int healHeard;private float healHealth=-1;
    /** X Chara's E as this client hears of it (2.119.0, MP_ONLY=xcharae): every line HealClient logged, and the caster's health here at each change. */
    private void healWatch(){
        var heard=dev.sangwoo.celestialfall.client.xchara.HealClient.HEARD;
        if(heard.size()<healHeard)healHeard=0;
        for(;healHeard<heard.size();healHeard++)note("  E here: "+heard.get(healHeard));
        for(var p:mc.world.getPlayers())if(name(p.getUuid()).equals("Caster")&&Math.abs(p.getHealth()-healHealth)>.01f){
            note(String.format(Locale.ROOT,"the caster's health here %.1f -> %.1f",healHealth,p.getHealth()));healHealth=p.getHealth();
        }
    }
    private String sState="",sPart="";private boolean sHeld;
    /** The samurai's G as this client hears of it (2.143.0, MP_ONLY=samurai): each one's moments as they change and whom it marks, the part of its cutscene this client's camera is in as it changes (and where the camera is then), and whether this player is held. */
    private void samuraiWatch(){
        for(var p:mc.world.getPlayers()){
            var d=dev.sangwoo.celestialfall.client.samurai.SamuraiClient.of(p.getUuid());if(d==null)continue;
            String desc=dev.sangwoo.celestialfall.client.samurai.SamuraiClient.describe(p,0);if(desc==null)continue;
            String[] part=desc.split(",");String key=d.cast.start()+":"+part[1]+","+part[2]+","+part[3];
            boolean me=d.targetId.equals(mc.player.getUuid());
            if(!key.equals(sState)){sState=key;note(String.format(Locale.ROOT,"%s's G (began %d): age %s, scene/ended/how %s,%s,%s; it marks %s",name(p.getUuid()),d.cast.start(),part[0],part[1],part[2],part[3],me?"me":"the other"));}
        }
        var cine=dev.sangwoo.celestialfall.client.samurai.SamuraiClient.cinematic();
        String now=cine==null?"":dev.sangwoo.celestialfall.client.samurai.SamuraiScene.part(cine.age(0)/20f).name();
        if(!now.equals(sPart)){
            sPart=now;
            if(cine==null)note("my camera back");
            else{var camera=mc.gameRenderer.getCamera().getPos();
                note(String.format(Locale.ROOT,"my camera in its cutscene: %s (its age %.1f), %.2f from the one marked, %.2f over their feet; the world hidden %s",now,cine.age(0),
                    Math.hypot(camera.x-cine.hold.x,camera.z-cine.hold.z),camera.y-cine.hold.y,dev.sangwoo.celestialfall.client.samurai.SamuraiClient.flat()));}
        }
        boolean held=dev.sangwoo.celestialfall.client.samurai.SamuraiClient.holds(mc.player);
        if(held!=sHeld){sHeld=held;note(held?"held by the samurai's G":"free of the samurai's G");}
    }
    private void xcharaWatch(){
        for(var p:mc.world.getPlayers()){
            var d=dev.sangwoo.celestialfall.client.xchara.XCharaClient.of(p.getUuid());if(d==null)continue;
            String desc=dev.sangwoo.celestialfall.client.xchara.XCharaClient.describe(p,0);if(desc==null)continue;
            int comma=desc.indexOf(',');String key=d.cast.start()+":"+desc.substring(comma+1);
            boolean me=d.targetId.equals(mc.player.getUuid());
            if(!key.equals(xState)){xState=key;note(String.format(Locale.ROOT,"%s's G (began %d): age %s, space/ended/how %s; it marks %s",name(p.getUuid()),d.cast.start(),desc.substring(0,comma),desc.substring(comma+1),me?"me":"the other"));}
            float t=d.age(0);int tick=(int)Math.floor(t);
            // the "!!!" as this client draws it, every other tick while it shows (and the tick it goes)
            if(tick>=0&&tick<=dev.sangwoo.celestialfall.xchara.XCharaRules.WARN+8&&xSeen.add(d.cast.start()+"/mark/"+tick)){
                float shown=dev.sangwoo.celestialfall.client.xchara.SwordDance.markShown(d,t);
                if(tick%2==0||shown<=0&&xSeen.add(d.cast.start()+"/markgone"))note(String.format(Locale.ROOT,"  its \"!!!\" at %d: %.2f",tick,shown));
            }
        }
        var cine=dev.sangwoo.celestialfall.client.xchara.XCharaClient.cinematic();
        boolean cam=cine!=null;
        if(cam!=xCamera){xCamera=cam;note(cam?String.format(Locale.ROOT,"my camera in its strange space (its age %.1f)",cine.age(0)):"my camera back");}
        if(cine!=null){
            int tick=(int)Math.floor(cine.age(0));var camera=mc.gameRenderer.getCamera().getPos();
            if((tick==dev.sangwoo.celestialfall.xchara.XCharaRules.WARN+2||tick==dev.sangwoo.celestialfall.xchara.XCharaRules.WARN+10||tick==dev.sangwoo.celestialfall.xchara.XCharaRules.SHOT_C+2||tick==dev.sangwoo.celestialfall.xchara.XCharaRules.VANISH+2)&&xSeen.add(cine.cast.start()+"/cam/"+tick))
                note(String.format(Locale.ROOT,"  my camera at %d: %.2f from where the caster stands, %.2f over its feet; the world hidden %s",tick,Math.hypot(camera.x-cine.from.x,camera.z-cine.from.z),camera.y-cine.from.y,dev.sangwoo.celestialfall.client.xchara.XCharaClient.spaceHidden()));
        }
        boolean held=dev.sangwoo.celestialfall.client.xchara.XCharaClient.holds(mc.player);
        if(held!=xHeld){xHeld=held;note(held?"held by a sword dance":"free of the sword dance");}
    }
    /**
     * Y as this client sees it (2.97.0): each one as it is heard (on whom, its ring against the watcher's feet, how late),
     * and every tick through it the ring as drawn against the watcher's feet, the caster's height drawn over its formation's
     * ground and planned (her leap), how many swords are drawn and, for the watcher, whether it is held (its action locked)
     * as it changes; the own Y as the server told it.
     */
    private void yWatch(){
        for(var c:dev.sangwoo.celestialfall.client.isosang.IsosangClient.SWINGS.values()){
            if(c.combo()!=dev.sangwoo.celestialfall.isosang.IsosangRules.CAGE)continue;
            var v=dev.sangwoo.celestialfall.client.isosang.IsosangClient.volley(c.id());var cage=dev.sangwoo.celestialfall.client.isosang.IsosangClient.cage(c.id());if(v==null||cage==null)continue;
            var who=mc.world.getPlayerByUuid(c.caster());var w=mc.world.getPlayers().stream().filter(q->q!=who).findFirst().orElse(null);
            if(ySeen.add(c.id()+"/heard")){var e=mc.world.getEntityById(v.target());
                note(String.format(Locale.ROOT,"%s's Y heard %.1f ticks into it: on %s, its ring at %.2f %.2f %.2f (%s)",name(c.caster()),c.age(0),
                    v.target()<0?"no one":e==mc.player?"me":e instanceof net.minecraft.entity.player.PlayerEntity q?q.getGameProfile().getName():"entity "+v.target(),cage.at().x,cage.at().y,cage.at().z,
                    w==null?"no watcher":String.format(Locale.ROOT,"%.2f from the watcher's feet",Math.hypot(cage.at().x-w.getX(),cage.at().z-w.getZ()))));}
            int age=(int)Math.floor(c.age(0));
            if(who!=null&&age>=0&&age<=dev.sangwoo.celestialfall.isosang.IsosangRules.CAGE_LENGTH+2&&ySeen.add(c.id()+"/"+age)){
                var ring=dev.sangwoo.celestialfall.client.isosang.IsosangClient.cageRingNow(c.id());
                var formSwing=dev.sangwoo.celestialfall.client.isosang.IsosangClient.formationOf(c.caster());
                var form=formSwing==null?null:dev.sangwoo.celestialfall.client.isosang.IsosangClient.formation(formSwing.id());
                double high=Double.NaN,planned=Double.NaN;
                if(form!=null){high=who.getLerpedPos(0).y+dev.sangwoo.celestialfall.client.isosang.IsosangClient.lift(c.caster(),0)-form.centre().y;planned=dev.sangwoo.celestialfall.client.isosang.IsosangClient.raised(formSwing.id(),formSwing.age(0)/20.0);}
                note(String.format(Locale.ROOT,"%s's Y +%d: ring %s, set %s; the caster drawn %.2f over its ground (planned %.2f); %d swords drawn",name(c.caster()),age,
                    ring==null||w==null?"none":String.format(Locale.ROOT,"%.2f from the watcher's feet",Math.hypot(ring.x-w.getLerpedPos(0).x,ring.z-w.getLerpedPos(0).z)),cage.planted(),high,planned,
                    dev.sangwoo.celestialfall.client.isosang.IsosangClient.cageSwordsDrawn(c.id(),0)));
            }
        }
        if(!caster){boolean held=CombatClient.actionLocked();if(held!=heldSeen){heldSeen=held;note(held?"held (its actions locked)":"free (its actions unlocked)");}
            // the watcher walks sideways (to its left: neither into the formation nor out of Y's reach) while the caster asks
            // ("WALK+"): its ring follows it until set, and caged its steps are a fifth as long
            boolean walk=Files.exists(OUT.resolve("walk"));
            if(walk!=walking){walking=walk;key(GLFW_KEY_A,walk);walkAt=mc.player.getPos();note((walk?"press":"release")+" A (walk to its left, asked by the caster)");}
            else if(walking){var p=mc.player.getPos();note(String.format(Locale.ROOT,"walked %.3f blocks%s",Math.hypot(p.x-walkAt.x,p.z-walkAt.z),held?" (held)":""));walkAt=p;}}
        long yr=dev.sangwoo.celestialfall.client.isosang.IsosangClient.yReady(mc.player.getUuid());
        if(yr!=yReadySeen){yReadySeen=yr;note("own Y: ready again at "+yr+" (world tick "+mc.world.getTime()+")");}
    }
    /** (2.101.0) H again's swings seen (and each tick of them logged), and the own H's ready tick last logged. */
    private final java.util.Set<String> finaleSeen=new java.util.HashSet<>();private long hhReadySeen=-1;
    /**
     * H again as this client sees it (2.101.0): as it is heard (its recording, where she stands against where the caster
     * is, the formation it takes, how late); every 4 ticks through it the formation's swords still drawn by the formation
     * and the finale's swords drawn, how high the caster is drawn and really is over where she stands, (2.101.1) how far
     * from where she stands she is drawn round her lap against its plan, whether her hand is empty, and (the caster)
     * whether her cutscene is on and her camera; the own H's ready tick as the server told it.
     */
    private void finaleWatch(){
        for(var c:dev.sangwoo.celestialfall.client.isosang.IsosangClient.SWINGS.values()){
            if(c.combo()!=dev.sangwoo.celestialfall.isosang.IsosangRules.FINALE)continue;
            var r=dev.sangwoo.celestialfall.client.isosang.IsosangClient.finale(c.id());if(r==null)continue;
            var who=mc.world.getPlayerByUuid(c.caster());
            if(finaleSeen.add(c.id()+"/heard"))note(String.format(Locale.ROOT,"%s's H again heard %.1f ticks into it: recording %d, she stands %s, it takes formation %s (%s)",name(c.caster()),c.age(0),r.variant()+1,
                who==null?"(no caster)":String.format(Locale.ROOT,"%.2f from the caster",Math.hypot(r.spot().x-who.getX(),r.spot().z-who.getZ())),r.form().toString().substring(0,8),
                dev.sangwoo.celestialfall.client.isosang.IsosangClient.takenBy(r.form())==c?"taken":"not taken"));
            int age=(int)Math.floor(c.age(0));
            if(who!=null&&age>=0&&age<=dev.sangwoo.celestialfall.isosang.IsosangRules.FINALE_LENGTH+4&&age%4==0&&finaleSeen.add(c.id()+"/"+age)){
                double real=who.getLerpedPos(0).y-r.spot().y,drawn=real+dev.sangwoo.celestialfall.client.isosang.IsosangClient.lift(c.caster(),0);
                // (2.101.1) and level: where her body is drawn round her lap against where it plans her
                var level=who.getLerpedPos(0).add(dev.sangwoo.celestialfall.client.isosang.IsosangClient.shift(c.caster(),0));
                var plan=dev.sangwoo.celestialfall.client.isosang.IsosangClient.finaleOver(c,c.age(0)/20.0);
                note(String.format(Locale.ROOT,"%s's H again +%d: formation swords standing %d, its own swords drawn %d; the caster %.2f up (drawn %.2f, planned %.2f), %.2f off where she stands, drawn %.2f off it (planned %.2f, %.2f apart), hand %s%s",name(c.caster()),age,
                    dev.sangwoo.celestialfall.client.isosang.IsosangClient.finaleFormationStanding(r.form()),dev.sangwoo.celestialfall.client.isosang.IsosangClient.finaleSwordsDrawn(c.id()),real,drawn,
                    dev.sangwoo.celestialfall.isosang.IsosangRules.finaleDrawn(c.age(0)/20.0,dev.sangwoo.celestialfall.client.isosang.IsosangClient.finalePommel(c.id())),
                    Math.hypot(who.getX()-r.spot().x,who.getZ()-r.spot().z),Math.hypot(level.x-r.spot().x,level.z-r.spot().z),Math.hypot(plan.x-r.spot().x,plan.z-r.spot().z),Math.hypot(level.x-plan.x,level.z-plan.z),
                    dev.sangwoo.celestialfall.client.isosang.IsosangCinema.emptyHanded(who)?"empty":"holding her sword",
                    caster?String.format(Locale.ROOT,", cutscene %s",dev.sangwoo.celestialfall.client.isosang.IsosangCinema.active()):""));
            }
        }
        long hr=dev.sangwoo.celestialfall.client.isosang.IsosangClient.hReady(mc.player.getUuid());
        if(hr!=hhReadySeen){hhReadySeen=hr;note("own H: ready again at "+hr+" (world tick "+mc.world.getTime()+")");}
    }
    /** (2.93.0) Z's flights seen (by swing and its tick), and the own Z last logged. */
    private final java.util.Set<String> zFlightSeen=new java.util.HashSet<>();private dev.sangwoo.celestialfall.isosang.IsosangRules.ZState zStateSeen;
    /**
     * Z as this client sees it (2.93.0): each flight as it is heard (from which sword to which, how late), and every tick
     * for 14 ticks from its start the caster hidden or not, how far off the formation's plan it is and is drawn (level:
     * where it is between ticks, and that moved as the client draws it, IsosangClient.shift) and how high it is drawn over
     * the plan's height; the own Z as the server told it.
     */
    private void zWatch(){
        for(var c:dev.sangwoo.celestialfall.client.isosang.IsosangClient.SWINGS.values()){
            if(c.combo()!=dev.sangwoo.celestialfall.isosang.IsosangRules.FORMATION)continue;
            var form=dev.sangwoo.celestialfall.client.isosang.IsosangClient.formation(c.id());var who=mc.world.getPlayerByUuid(c.caster());if(form==null||who==null)continue;
            for(var fl:dev.sangwoo.celestialfall.client.isosang.IsosangClient.flights(c.id())){
                double since=c.age(0)-(fl.moved()-c.start());String key=c.id()+"/z"+fl.moved();
                if(zFlightSeen.add(key))note(String.format(Locale.ROOT,"%s's Z heard: from sword %d to sword %d, %.1f ticks into its flight here",name(c.caster()),fl.from(),fl.to(),since));
                if(since>=0&&since<=14&&zFlightSeen.add(key+"/"+(int)Math.floor(since))){
                    var at=who.getLerpedPos(0);var plan=dev.sangwoo.celestialfall.client.isosang.IsosangClient.spot(c.id(),form,c.age(0));var drawn=at.add(dev.sangwoo.celestialfall.client.isosang.IsosangClient.shift(c.caster(),0));
                    double high=at.y+dev.sangwoo.celestialfall.client.isosang.IsosangClient.lift(c.caster(),0)-form.centre().y,planned=dev.sangwoo.celestialfall.client.isosang.IsosangClient.raised(c.id(),c.age(0)/20.0);
                    note(String.format(Locale.ROOT,"%s's Z %d->%d +%.0f: hidden %s, %.2f off the plan level (drawn %.2f), drawn %.2f over its ground (planned %.2f)",name(c.caster()),fl.from(),fl.to(),Math.floor(since),
                        dev.sangwoo.celestialfall.client.isosang.SwordStep.hides(who),Math.hypot(at.x-plan.x,at.z-plan.z),Math.hypot(drawn.x-plan.x,drawn.z-plan.z),high,planned));
                }
            }
        }
        var zs=dev.sangwoo.celestialfall.client.isosang.IsosangClient.zState(mc.player.getUuid());
        if(!zs.equals(zStateSeen)){zStateSeen=zs;note(String.format(Locale.ROOT,"own Z: first %d, used %d, ready again at %d (world tick %d)",zs.first(),zs.uses(),zs.ready(),mc.world.getTime()));}
    }
    /** The watcher (2.77.0): its staggers as its client knows them, and every move of its body (a blow throws no one). */
    private long rSeen=-1,hSeen=-1,gSeen=-1;private final java.util.Set<String> formationSeen=new java.util.HashSet<>(),ultSeen=new java.util.HashSet<>();
    private void watcherStill(){
        long now=mc.world.getTime();var mine=CombatClient.snapshot(mc.player.getUuid());
        boolean st=mine.staggered(now);if(st!=stillStaggered){stillStaggered=st;note(st?"staggered (until "+mine.staggerUntil()+")":"free of its stagger");}
        var p=mc.player.getPos();
        if(stillAt!=null&&p.distanceTo(stillAt)>.01)note(String.format(Locale.ROOT,"moved %.3f blocks (velocity %.3f %.3f %.3f)",p.distanceTo(stillAt),mc.player.getVelocity().x,mc.player.getVelocity().y,mc.player.getVelocity().z));
        stillAt=p;
    }
    private void staggerWatch(){
        long now=mc.world.getTime();var mine=CombatClient.snapshot(mc.player.getUuid());
        // struck: its hurt time comes back up (its health may be healed back before this client hears of it)
        int hurt=mc.player.hurtTime;
        if(hurt>lastHurt){note(String.format(Locale.ROOT,"struck (health %.1f)",mc.player.getHealth()));if(mashUntil<age)note("mashing its attack");mashUntil=age+36;}
        lastHurt=hurt;
        if(age<mashUntil&&age%3==0){note("try M1 ("+(mine.staggered(now)?"staggered":"free")+(CombatClient.actionLocked()?", its client holds it":", its client lets it")+")");attack(true);mashRelease=age+1;}
        if(age==mashRelease)attack(false);
        if(mine.attack()>0&&mine.attackStart()!=lastStrike){lastStrike=mine.attackStart();note("its own strike "+mine.attack()+" started at "+lastStrike);}
        boolean walk=Files.exists(OUT.resolve("walk"));
        if(walk!=walking){walking=walk;key(GLFW_KEY_W,walk);note((walk?"press":"release")+" W (walk, asked by the caster)");
            if(walk){walkAt=mc.player.getPos();walkStaggered.clear();walkFree.clear();}
            else{var a=new ArrayList<>(walkStaggered);var b=new ArrayList<>(walkFree);a.sort(null);b.sort(null);
                note(String.format(Locale.ROOT,"walked %.2f blocks/s while staggered (median of %d ticks), %.2f blocks/s while free (median of %d ticks)%s",
                    a.isEmpty()?0:a.get(a.size()/2)*20,a.size(),b.isEmpty()?0:b.get(b.size()/2)*20,b.size(),dev.sangwoo.celestialfall.client.stand.StandTimeStop.stillView()?" (stopped in time)":""));}}
        if(walking){var p=mc.player.getPos();if(mc.player.isOnGround())(mine.staggered(now)?walkStaggered:walkFree).add(Math.hypot(p.x-walkAt.x,p.z-walkAt.z));walkAt=p;}
    }
    /**
     * The stand arrow as this client knows it (2.70.0): every stab heard (when, what it chose and when this client heard
     * it, cut short), the caster's body as drawn here (the stab's pose on and off, at what age; how far down it went;
     * lying where it fell as it dies), and the stab's sounds as they start (at what age of the stab).
     */
    private void arrowWatch(){
        if(!arrowListening&&mc.getSoundManager()!=null){arrowListening=true;mc.getSoundManager().registerListener((sound,set)->{
            // (2.71.0: the ground's own sounds it plays for the knees and the fall, and any cry: none at the arrow's death)
            String id=sound.getId().getPath();if(!id.startsWith("stand_arrow")&&!id.endsWith(".fall")&&!id.endsWith(".step")&&!id.contains("player.death")&&!id.contains("player.hurt"))return;
            var s=dev.sangwoo.celestialfall.client.stand.StandArrowClient.all().values().stream().findFirst().orElse(null);
            note(String.format(Locale.ROOT,"sound %s at stab age %.2f (volume %.2f)",id,s==null?-1:s.age(0),sound.getVolume()));});}
        for(var s:dev.sangwoo.celestialfall.client.stand.StandArrowClient.all().values()){
            String key=s.user+"@"+s.start;
            var seen=arrowSeen.get(key);
            if(seen==null){arrowSeen.put(key,seen=new String[]{"","",""});note(String.format(Locale.ROOT,"stab heard: %s from tick %d, heard at its age %.2f",name(s.user),s.start,s.age(0)));}
            String fate=s.cutShort()?"cut short at "+String.format(Locale.ROOT,"%.2f",s.cut):s.fate.name()+(Float.isNaN(s.known)?"":String.format(Locale.ROOT," (%s, heard at %.2f)",s.outcome,s.known));
            if(!fate.equals(seen[0])){seen[0]=fate;note("stab of "+name(s.user)+": "+fate);}
            var body=mc.world.getPlayerByUuid(s.user);
            var f=body==null?null:dev.sangwoo.celestialfall.client.stand.StandArrowClient.frame(body,0);
            String pose=f==null?"off":"on";
            if(!pose.equals(seen[1])){seen[1]=pose;note(String.format(Locale.ROOT,"stab pose of %s %s at its age %.2f",name(s.user),pose,s.age(0)));}
            if(f!=null&&f.fallen()>arrowFallen+.2f){arrowFallen=f.fallen();note(String.format(Locale.ROOT,"%s fallen %.2f at its age %.2f",name(s.user),f.fallen(),s.age(0)));}
            String lying=body!=null&&dev.sangwoo.celestialfall.client.stand.StandArrowClient.lying(body)?"lying (death time "+body.deathTime+")":"";
            if(!lying.isEmpty()&&seen[2].isEmpty()){seen[2]=lying;note(name(s.user)+" "+lying+" at its age "+String.format(Locale.ROOT,"%.2f",s.age(0)));}
        }
        if(dev.sangwoo.celestialfall.client.stand.StandArrowClient.all().isEmpty())arrowFallen=0;
    }
    private boolean arrowListening;private float arrowFallen;private final Map<String,String[]> arrowSeen=new HashMap<>();
    private boolean guardAsked;private int deadFor;private final Map<Object,int[]> beatHeard=new IdentityHashMap<>();
    /** Per beatdown here: its one struck's hurt time last seen, how often their body flashed red and when it last did (its clock). */
    private final Map<Object,float[]> beatFlash=new IdentityHashMap<>();
    /**
     * Each player's beatdown heard here (2.64.0): as it starts (its age here, whom it struck, its damage, where they come
     * down), its cutscene's sound starting (its tick on its clock here: StarPlatinumRules.BEAT_SOUND), where its one
     * struck is shown twice a second (ahead of its user along the blow and up, and where they really are), and its end
     * with how often the one struck's body flashed red here (a blow's hurt time) and when last (its clock: every blow
     * to the last, even those that find them at one health, StarPlatinumBeatdown.blow); and whether this client's
     * camera is the cutscene's, its black bars, the sky-blue glow of this player's body, and (2.65.0) whether this client
     * drew a body glowing sky blue.
     */
    private void beats(){
        for(var p:mc.world.getPlayers()){
            var b=dev.sangwoo.celestialfall.client.stand.StandBeatdown.of(p.getUuid());if(b==null)continue;
            int[] st=beatHeard.computeIfAbsent(b,k->new int[3]);String who=p.getGameProfile().getName()+"'s beatdown";float t=b.age(0);
            var v=mc.world.getEntityById(b.victim);
            if(st[0]==0){st[0]=1;note(String.format(Locale.ROOT,"%s heard at %.2f s on its clock here, on %s, its damage %.1f, they come down %.2f blocks ahead of its user",who,t,
                v instanceof net.minecraft.entity.player.PlayerEntity q?q.getGameProfile().getName():String.valueOf(b.victim),b.damage,b.land.subtract(b.from).dotProduct(b.f)));}
            if(st[1]==0&&b.voice()!=null&&mc.getSoundManager().isPlaying(b.voice())){st[1]=1;note(String.format(Locale.ROOT,"%s: its cutscene's sound started at its tick %.0f here",who,t*20));}
            if(v!=null&&age%10==0&&!b.ended()){var off=dev.sangwoo.celestialfall.client.stand.StandBeatdown.offset(v,0);
                if(off!=null){var d=v.getPos().add(off).subtract(b.from);note(String.format(Locale.ROOT,"%s at %.2f s: its one struck shown %.2f blocks ahead, %.2f up (really %.2f ahead)",who,t,d.dotProduct(b.f),d.y,v.getPos().subtract(b.from).dotProduct(b.f)));}}
            float[] fl=beatFlash.computeIfAbsent(b,k->new float[]{0,0,Float.NaN});
            if(v instanceof net.minecraft.entity.LivingEntity l){if(l.hurtTime>fl[0]){fl[1]++;fl[2]=t;}fl[0]=l.hurtTime;}
            if(st[2]==0&&b.ended()){st[2]=1;note(String.format(Locale.ROOT,"%s %s at %.2f s on its clock here; its one struck flashed red %.0f times here, last at %.2f s",who,b.wasCut()?"cut short":"over",t,fl[1],fl[2]));}
        }
        flag("beat_camera",dev.sangwoo.celestialfall.client.stand.StandBeatdown.cinematic()!=null);
        float bars=dev.sangwoo.celestialfall.client.stand.StandBeatdown.bars(0);
        flag("beat_bars",bars<=0?"none":bars>=dev.sangwoo.celestialfall.client.stand.StandBeatdown.BAR-1e-4f?"full":"sliding");
        flag("flash",dev.sangwoo.celestialfall.client.CutsceneFlash.local(0)>0);
        // 2.65.0: whether this client drew any body glowing sky blue last frame (its own, or the other player's)
        flag("glowing",dev.sangwoo.celestialfall.client.stand.StandAuraLayer.glowedLast()>0);
    }
    private final Map<Object,int[]> stopHeard=new IdentityHashMap<>();private final Set<String> stillSounds=new LinkedHashSet<>();private boolean stillListening;private int stillTicks;
    private net.minecraft.util.math.Vec3d stoppedAt;
    /**
     * Each player's time stop heard here (2.67.0): as it is called (its tick here), its call's sound starting (its tick
     * on its clock: StarPlatinumRules.TS_SOUND), time stopping (whom it stopped), its end's sound starting, time moving
     * again (the harm that came to each); whether this client draws the other player held still; for the one it
     * stopped, whether its screen is held still and every sound that played meanwhile (only the time stop's own may).
     * Stopped, the watcher tries the attack, the dash, walking and its guard, and logs how far it moved.
     */
    private void stops(){
        if(!stillListening&&mc.getSoundManager()!=null){stillListening=true;
            mc.getSoundManager().registerListener((sound,set)->{if(dev.sangwoo.celestialfall.client.stand.StandTimeStop.stillView())stillSounds.add(sound.getId().toString());});}
        for(var p:mc.world.getPlayers()){
            var s=dev.sangwoo.celestialfall.client.stand.StandTimeStop.of(p.getUuid());if(s==null)continue;
            int[] st=stopHeard.computeIfAbsent(s,k->new int[6]);String who=p.getGameProfile().getName()+"'s time stop";
            if(st[0]==0){st[0]=1;note(String.format(Locale.ROOT,"%s heard (server tick %d, its tick here %d)",who,s.start(),s.ticksHere()));}
            if(st[1]==0&&s.voiceSound()!=null&&mc.getSoundManager().isPlaying(s.voiceSound())){st[1]=1;note(String.format(Locale.ROOT,"%s: its call's sound started at its tick %d here",who,s.ticksHere()));}
            if(st[2]==0&&s.timeStopped()){st[2]=1;var names=new ArrayList<String>();
                for(int id:s.whom()){var e=mc.world.getEntityById(id);names.add(e instanceof net.minecraft.entity.player.PlayerEntity q?q.getGameProfile().getName():String.valueOf(id));}
                note(String.format(Locale.ROOT,"%s: time stopped at its tick %d here, stopping %s",who,s.ticksHere(),names));
                if(!caster&&s.whom().contains(mc.player.getId())){tries.put(age+5,"M1");tries.put(age+12,"C");tries.put(age+20,"W+");tries.put(age+40,"W-");tries.put(age+50,"F+");tries.put(age+60,"F-");stoppedAt=mc.player.getPos();}
                // 2.75.0 (MP_ONLY=resist): not stopped, a Star Platinum user resisting it: its own skills tried, a jab at the
                // caster, then a walk back through its two seconds and on
                else if(!caster&&ONLY.equals("resist")&&p!=mc.player){
                    tries.put(age+2,"H");tries.put(age+4,"Y");tries.put(age+6,"G");tries.put(age+8,"M1");tries.put(age+16,"S+");tries.put(age+64,"S-");
                    resistFrom=age;resistAt=mc.player.getPos();resistStart=mc.player.getPos();note(String.format(Locale.ROOT,"not stopped by it: resisting (at %.2f %.2f)",resistAt.x,resistAt.z));}}
            // (2.75.0) whom it holds grown after time stopped: Star Platinum's users stopped as their two seconds ran out (LATE)
            if(st[2]==1&&st[5]==0)st[5]=s.whom().size()+1;
            if(st[2]==1&&Float.isNaN(s.endedAt())&&s.whom().size()+1!=st[5]){var names=new ArrayList<String>();
                for(int id:s.whom()){var e=mc.world.getEntityById(id);names.add(e instanceof net.minecraft.entity.player.PlayerEntity q?q.getGameProfile().getName():String.valueOf(id));}
                note(String.format(Locale.ROOT,"%s: now holds %s, at its tick %d here",who,names,s.ticksHere()));st[5]=s.whom().size()+1;}
            if(st[3]==0&&s.endSound()!=null&&mc.getSoundManager().isPlaying(s.endSound())){st[3]=1;note(String.format(Locale.ROOT,"%s: its end's sound started at its tick %d here",who,s.ticksHere()));}
            if(st[4]==0&&!Float.isNaN(s.endedAt())){st[4]=1;var owed=new ArrayList<String>();
                for(var e:s.owedHarm().entrySet()){var x=mc.world.getEntityById(e.getKey());owed.add(String.format(Locale.ROOT,"%s %.1f",x instanceof net.minecraft.entity.player.PlayerEntity q?q.getGameProfile().getName():String.valueOf(e.getKey()),e.getValue()));}
                note(String.format(Locale.ROOT,"%s %s at %.2f s on its clock here (its tick %d); the harm owed: %s",who,s.wasCut()?"cut short":"over, time moves again",s.endedAt(),s.ticksHere(),owed));stoppedAt=null;}
        }
        var other=mc.world.getPlayers().stream().filter(q->q!=mc.player).findFirst().orElse(null);
        if(other!=null){
            boolean held=dev.sangwoo.celestialfall.client.stand.StandTimeStop.stopped(other);
            flag("other_held_still",held);
            // (2.67.0) a blow on one stopped holds nothing besides: no flinch is drawn on it until time moves again
            if(held){otherHeldTicks++;if(dev.sangwoo.celestialfall.client.HitStunClient.reaction(other)!=null)otherFlinched++;}
            else if(otherHeldTicks>0){note("while the other player stood stopped ("+otherHeldTicks+" ticks) it was drawn flinching on "+otherFlinched);otherHeldTicks=0;otherFlinched=0;}
        }
        boolean view=dev.sangwoo.celestialfall.client.stand.StandTimeStop.stillView();
        flag("screen_held_still",view);
        if(view){stillTicks++;if(dev.sangwoo.celestialfall.client.HitStunClient.localStunned())stillStunned++;}
        else if(stillTicks>0){note("while its screen was held ("+stillTicks+" ticks) the sounds that played: "+stillSounds+"; held by a blow (its hit-stun notice) on "+stillStunned);stillTicks=0;stillStunned=0;stillSounds.clear();}
    }
    private int otherHeldTicks,otherFlinched,stillStunned;
    /** 2.75.0 (MP_ONLY=resist): when the watcher heard time stop without stopping it, where it was then and last tick, whether it brought its stand out. */
    private int resistFrom=-1;private net.minecraft.util.math.Vec3d resistAt,resistStart;private boolean resistQ;
    /**
     * The watcher in the resisting check (2.75.0): brings its Star Platinum out once it has it; from hearing time stop
     * without being stopped until 75 ticks on, each tick it moved (how far, how far from where time stopped), and each
     * tick its screen held or its client holding it changed.
     */
    private void resistWatch(){
        if(!resistQ&&dev.sangwoo.celestialfall.stand.StandManager.starPlatinum(mc.player)&&!((dev.sangwoo.celestialfall.stand.StandHolder)mc.player).botand$isStandOut()&&age>20){resistQ=true;tries.put(age+2,"Q");note("bring my own Star Platinum out");}
        if(resistFrom<0||resistAt==null)return;
        int in=age-resistFrom;
        if(in>75){note(String.format(Locale.ROOT,"resisting check over: %.2f blocks from where time stopped",mc.player.getPos().distanceTo(resistStart)));resistFrom=-1;return;}
        var p=mc.player.getPos();double step=p.distanceTo(resistAt);resistAt=p;
        String state=String.format(Locale.ROOT,"screen %s, %s",dev.sangwoo.celestialfall.client.stand.StandTimeStop.stillView()?"held":"moving",StandClient.frozen(mc.player)?"held by its client":"free");
        if(step>1e-4||!state.equals(resistState))note(String.format(Locale.ROOT,"resisting %d ticks in: moved %.3f blocks (%.2f from where time stopped), %s",in,step,p.distanceTo(resistStart),state));
        resistState=state;
    }
    private String resistState="";
    private final Map<Integer,String> tries=new HashMap<>();private int release=-1,releaseKey;private int[] fingerWalk;
    private net.minecraft.util.math.Vec3d walkFrom;private final List<Double> walkSteps=new ArrayList<>();
    /** A player's stand as this client sees it: its id, out or in as the server tracks it, and the stand drawn here. */
    private String stand(net.minecraft.entity.player.PlayerEntity p){
        var h=(dev.sangwoo.celestialfall.stand.StandHolder)p;var st=dev.sangwoo.celestialfall.client.stand.StandPresence.state(p.getUuid());
        String shown=st==null?"none":st[1]==0?"going back":st[0]<dev.sangwoo.celestialfall.client.stand.StandTimeline.SETTLED?"coming out":"at rest";
        return h.botand$getStand()+(h.botand$isStandOut()?" out":" in")+", here "+shown+(dev.sangwoo.celestialfall.client.stand.StandPresence.shown(p.getUuid())!=null?" (drawn)":"");
    }
    private void shot(){
        var image=ScreenshotRecorder.takeScreenshot(mc.getFramebuffer());frames++;
        Path p=dir().resolve(String.format(Locale.ROOT,"%06d.png",mc.world.getTime()));
        writer.submit(()->{try(image){Files.createDirectories(p.getParent());image.writeTo(p);}catch(Exception e){throw new RuntimeException(e);}});
    }
}
