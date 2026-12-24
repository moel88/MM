package dev.sangwoo.celestialfall.stand;

/**
 * King Crimson's numbers and what follows from them alone (2.235.0), the server's and the clients' both.
 * <p>
 * <b>R</b> (user request: "R스킬 만들자 R스킬은 홀드와 그냥 R이 있고 쿨타임은 둘이 공유해 그냥 R을 누르면 적에게 강펀치를 날리고 배가
 * 동그라미 모양으로 뚫려 그리고 출혈 R홀드는 시간이 날아가고 적의 뒤로 순식간에 이동해서 적의 배에 손을 넣고 뚫은 상태에서 3초동안 넣고
 * 빼버려 이것도 출혈데미지가 있어 시간이 날아갈때는 적이 자기도 모르게 자동으로 스킬 하나를 쓰거나 2~5칸 랜덤한 방향으로 움직이거나
 * (움직인거지만 시간이 날아가서 적 입장에서는 그냥 순간이동 한 거 처럼 보임) 가드를 올릴 수 있어"). Let go within R_HOLD ticks it is the
 * tap, held that long the hold; both share one cooldown, COOLDOWN from the end of whichever was used.
 * <ul>
 * <li>Tapped ({@link KingCrimsonPunch}): one strong punch the way its user faced, on the first one in its way (the other
 * strong punches' way, StarPlatinumRules), PUNCH_CONTACT ticks on. It goes right through their belly: PUNCH_DAMAGE, a round
 * hole, and PUNCH_BLEED a second for the bleed's five; PUNCH_THROWS ticks later they fly off its arm. A guard lets
 * PUNCH_GUARDED through and keeps its owner whole (no hole, no bleed); a perfect one takes it all.</li>
 * <li>Held ({@link KingCrimsonErase}): the time is erased for the one its user looks at, as far as ERASE_REACH off and in
 * sight. In that time, not knowing it, they use one of their skills, go 2 to 5 blocks some way or raise their guard; then
 * its user and it are behind them, and its arm goes through their belly from the back STAB_AFTER ticks on: STAB_DAMAGE,
 * held HELD_TICKS (the user's three seconds) off their feet, and torn out: RIP_DAMAGE and ERASE_BLEED a second.</li>
 * </ul>
 * The numbers are mine (offered with the questions of 2.235.0 as what I would take, and told as to be changed): what the
 * tap deals with its bleed is 22, the hold 35, the cooldown 25 seconds. How far the tap throws, that a guard keeps the
 * belly whole, how far off the hold takes hold of time and that it takes someone to use it on are mine too.
 * <p>
 * <b>Y</b> (2.236.0, user request: "Y스킬 만들자 Y를 누르면 내 캐릭터의 분신이 생기고 시간이 날아가고 본체는 투명인 상태에서 적을
 * 관통하거나 공격을 아예 안 맞아 그리고 분신은 가만히 서 있고 적이 분신을 때리는 순간 시간 날아가는게 끝나고 분신은 사라지고 내가
 * 투명위치에서 서있던 자리에서 투명이 풀려 적은 분신을 때리는 순간 저 영상의 이펙트가 나오게 시전자는 안 나오게"; asked and answered: five
 * seconds if no one strikes the clone, "공격해도 주먹이나 스킬이 적을 관통해서 데미지가 안 들어감", a cooldown of 45 seconds, the
 * original's dark sky of stars on its user's own screen). {@link KingCrimsonClone} has all of it: a clone of its user
 * stands where they stood, for CLONE_LENGTH ticks at most, while they walk unseen and untouched in the time erased.
 * <p>
 * <b>H</b>, the Epitaph (2.239.0, user request: "이번에는 H 에피타프 플레이어 머리에서 에피타프가 생기고 미래를 예지 할 수 있어 미래예지를
 * 사용하면 일단 속도가 1.5배 올라가고 … 킹크림슨 플레이어는 미래 예지로 상대가 미래에 어떻게 때릴지 붉은색 잔상으로 궤적을 읽을 수 있어 광역
 * 스킬이야"; made anew in 2.240.0, user request: "자동으로 싸우는거 말고 적의 공격을 1.5초 지연시키는 방법을 사용하는건 어때?", "그럼 1초 뒤에
 * 미래를 볼 수 있지 않나 애피타프로"; asked and answered: "몸 전체가 1.5초 늦게", "가드·대시까지 전부", how one caught is to know of it "몸에
 * 낙인이 찍힘", how far it takes them "8칸", its cooldown "2분"). {@link KingCrimsonEpitaph} has all of it: for EPITAPH_LENGTH
 * ticks the bodies of all enemies within EPITAPH_RANGE as H is pressed do what their players' hands do EPITAPH_DELAY ticks
 * later, all of it; its user sees it EPITAPH_LEAD ticks before it comes, as red phantoms ({@link EpitaphForecast}). The
 * bosses and the training dummies, who have no hands at any key, fight its user by a mind that makes itself up as long
 * before ({@link EpitaphMind}). That it is seen a second ahead, who counts as an enemy, that it begins even with no one near
 * and what ends it sooner are mine.
 * <p>
 * <b>The blow into a back</b> (2.240.0, user request: "그리고 미래예지 상태에서 아무 적 뒤로 이동하여 등을 평타로 치면 매우 큰 데미지와 팔을 몸에
 * 3초동안 넣어 구멍이 뚫리고 무릎읗 꿇게 하게 등을 쳐서 구멍을 뚫는순간 미래예지는 끝나게", and right after: "아무적이 아니고 미래예지를 맞은
 * 적에게만"): while H is on, the basic attack of its user into the back of one it has caught ({@link #strikesBack}) is King
 * Crimson's arm through the brand there STAB_AFTER ticks later: BACK_DAMAGE, on their knees on it for HELD_TICKS (the
 * user's three seconds), torn out BACK_RIP and BACK_BLEED a second for the bleed's five; H is over the tick it goes through
 * them ({@link KingCrimsonErase} has it, as R held's second half). How much "매우 큰" is (115 in all, a third of King
 * Crimson's own health) and how much of what is behind them is their back are mine.
 * <p>
 * <b>E</b>, the heavy blows (2.241.0, user request: "이번에는 e스킬 만들자 얘는 러시대신에 묵직하게 여러번 때리는걸로"; asked and answered: five
 * of them, 45 in all, a cooldown of 12 seconds, "마지막타만 시간이 날아가서 모션이 끊겨보이게", the last throws them far off; and right
 * after: "그리고 e스킬은 원거리공격 쳐낼 수 있게", "e스킬 누를때마다 한 방 말고 홀드로 다시 바꾸자"). {@link KingCrimsonHeavy} has all of it: as
 * long as E is held its fists come down one after another, each wound up slowly and driven in at once ({@link #heavyAt}),
 * and as it is let go it stops; out of the fifth its time is erased, so that its fist is through and whom it met is flying
 * off already in the very moment after it was still wound up. What comes at its user from far off meanwhile, from the front,
 * its fists knock out of the way. When each lands, that a tap is one blow, how far they are thrown, and what is far off and
 * in front, and that an ultimate or an area attack (G, H) is not to be knocked away are mine.
 * <p>
 * <b>T</b>, the counter foreseen (2.242.0, user request: "2번으로 가자", of four I had offered: for 0.6 seconds the Epitaph on
 * its user's forehead shines, and a blow that comes then does no harm, for its time is erased, and King Crimson is behind
 * its striker already, its hand coming down on the nape of their neck; asked and answered: every attack, "전부, 궁극기까지",
 * whoever it strikes "바닥에 엎어져 1초 기절", the picture of time flying away on both their screens, "피해 20 쿨타임 40초"; and
 * right after: "그대신 반격기 실패하면 1초 80% 둔화에 스킬 사용 못 함 그리고 매우 강력한 궁극기는 반격 못 함 아케노 G H와 이소상 G같은
 * 것들", "가드 대시도 안되게", "평타도"). {@link KingCrimsonCounter} has all of it: COUNTER_WINDOW ticks from the press it catches
 * the first blow of another's; COUNTER_JUMP ticks on time jumps, and COUNTER_CHOP ticks on its hand comes down. With none
 * caught, or struck by one of those it cannot turn aside, its user can do nothing but walk slowly for COUNTER_FAIL ticks.
 * That its user stands still meanwhile, which other great ultimates count as those of the user's words, how long each of its
 * steps is, and that bosses, who see it, hold back from it are mine.
 * <p>
 * <b>M1</b>, the basic attack (2.244.0, user request: "평타를 만들자"; four things asked and answered: how it strikes, "손날을 섞은
 * 4타 (추천)", offered as "왼 손등으로 후려치기 → 오른 주먹 → 왼 손날로 가로 베기 → 온몸을 실은 오른 손날"; its fourth, "날려 보냄 (추천)"; how
 * hard and how fast, "스타플래티나와 같게"; its sound, "모드에 있는 타격음으로 (추천)"). {@link KingCrimsonAttack} has all of it: with the
 * stand out the attack key throws its four, the back of its left hand, its right fist, the edge of its left hand level
 * across them, and the edge of its right hand with all its body behind it; until then it was its user's bare hands. How each
 * goes is mine.
 * <p>
 * <b>G</b>, the fate foreseen (2.245.0, user request: "G 스킬을 만들자 G를 2초동안 꾹 누르면 발동이 되고 반격기야 2초가 되기 전에 맞으면 그냥
 * 끊겨 반격기가 성공하면 컷씬이 나오고 시전자의 머리에 에피타프가 생겨나고 Y스킬의 우주공간이 생기고 상대가 나를 때리는 미래를 예지해 그러고 적이 나를
 * 때리려고 하는데 궤도를 읽어서 피하고 천천히 적의 뒤로 돌아가고 우주공간에서 원래 공간으로 돌아와 그리고 적의 복부에 스탠드가 주먹을 꽂아넣고 빼고
 * 적이 무릎을 꿇는걸로 컷씬이 끝나"; asked and answered: it catches a blow for a second, whatever T would catch, its cutscene as I had put
 * it to them ("맞음, 이대로"), and in their own words: "둘 다 쿨타임 처음부터 돌고 T랑 똑같은 패널티" (cut short before the two seconds are up,
 * and no blow come), "얘는 고정 120에 3분" (and then: "고정 120말고 그냥 120으로 너프"), "모션 하나를 공통적으로 사용 기본 주먹을 휘두르는 모션을 따로 제작" (how whoever struck strikes in
 * it), "아직은 컷씬만" (no sound yet)). {@link KingCrimsonFate} has all of it: FATE_HOLD ticks of the key held, FATE_WINDOW ticks to
 * be struck in, and the cutscene, FATE_LENGTH ticks long. That the key let go sooner costs nothing, that its user walks
 * slowly while they hold it (as before every cutscene) and stands still in the second it catches a blow, how long each part
 * of the cutscene is and how its harm is shared out are mine.
 */
public final class KingCrimsonRules {
    private KingCrimsonRules(){}

    /** R let go before it has been held this long (ticks) is the tap; held this long, the hold. */
    public static final int R_HOLD=StoneFreeRules.T_HOLD;
    /** Both share it (ticks, from the end of whichever was used). */
    public static final int COOLDOWN=500;
    public static long ready(long end){return end+COOLDOWN;}

    // ───────────────────────────── the wound: the hole and the bleed ─────────────────────────────

    /** The bleed: every so many ticks, so many times (five seconds), from the punch, or from its arm torn out. */
    public static final int BLEED_EVERY=20,BLEED_TICKS=5,BLEED_LENGTH=BLEED_EVERY*BLEED_TICKS;
    /** What each of them deals after the tap and after the hold. */
    public static final float PUNCH_BLEED=2,ERASE_BLEED=3;
    /** Whether the bleed deals its harm {@code age} ticks after it began. */
    public static boolean bleeds(long age){return age>0&&age<=BLEED_LENGTH&&age%BLEED_EVERY==0;}

    // ───────────────────────────── tapped: the strong punch ─────────────────────────────

    /** From the press: its fist is through them, they fly off its arm so many ticks after that, and it is over (ticks). */
    public static final int PUNCH_CONTACT=12,PUNCH_THROWS=3,PUNCH_LENGTH=28;
    /** What it deals, and what goes through a guard. */
    public static final float PUNCH_DAMAGE=12,PUNCH_GUARDED=8;
    /** How they fly off its arm: along the blow and up (blocks a tick: some four blocks on flat ground); from a guard, only that share of it. */
    public static final double FLING=.85,FLING_UP=.32,FLING_GUARDED=.6;
    /** The strong punches' way (StarPlatinumRules: as long, as wide, as low and as high). */
    public static boolean punchLane(double forward,double side,double height,double halfWidth){
        return forward>=StarPlatinumRules.NEAR-halfWidth&&forward<=StarPlatinumRules.REACH_BIG+halfWidth
            &&Math.abs(side)<=StarPlatinumRules.HALF_WIDTH+halfWidth&&height>=StarPlatinumRules.LOW&&height<=StarPlatinumRules.HIGH;
    }

    // ───────────────────────────── held: the time erased ─────────────────────────────

    /** How far off it takes someone (blocks, from its user's eyes to the near side of them), and how far past their sides its user may look (blocks, and more so by the share of the way to them). */
    public static final double ERASE_REACH=12,ERASE_WIDE=.35,ERASE_WIDER=.035;
    /**
     * From the press: time jumps (ERASE_JUMP: as the picture its user sees has covered their whole screen; no sooner than
     * ERASE_LEAST after the server hears of it, for the word to be out before it); from the jump: its arm is through them
     * (STAB_AFTER: as that picture has cleared, so that its user sees it go through; they stand there till then, whatever
     * they did in the time erased there to be seen, and get nowhere: KingCrimsonErase.held);
     * from there: it drives its arm further in, and tears it out (the user's three seconds); from there: its user is free
     * and it is over (ticks).
     */
    public static final int ERASE_JUMP=9,ERASE_LEAST=2,STAB_AFTER=6,DEEPER_AFTER=30,HELD_TICKS=60,RECOVERY=10;
    /** Torn off its arm, they can do nothing for so much longer (ticks). */
    public static final int DOWN=10;
    /** What its arm deals as it goes through them, and as it is torn out. */
    public static final float STAB_DAMAGE=10,RIP_DAMAGE=10;
    /** What the one it erases time for does in it, not knowing it: uses one of their skills, goes some way, raises their guard, or (none of them may be) nothing. */
    public static final int SKILL=0,MOVED=1,GUARDS=2,NOTHING=3;
    /** How far they go (blocks). */
    public static final double MOVE_LEAST=2,MOVE_MOST=5;
    /** Where its user is then: behind them, and to their left (blocks from their middle), King Crimson itself between the two, right behind them. */
    public static final double BEHIND=1.95,BESIDE=.8;
    /** How far off their feet its arm holds them up (blocks), and how fast it has them up and down (ticks). */
    public static final double LIFT=.45;public static final int LIFT_TICKS=4;
    /** How it throws them off its arm as it tears it out: ahead of them and up (blocks a tick). */
    public static final double RIP_FLING=.42,RIP_UP=.12;

    // ───────────────────────────── Y: the clone, and its user in the time erased ─────────────────────────────

    /** How long the time stays erased if no one strikes the clone (the user's five seconds), and Y's cooldown from its end (their 45) (ticks). */
    public static final int CLONE_LENGTH=100,CLONE_COOLDOWN=900;
    public static long cloneReady(long end){return end+CLONE_COOLDOWN;}
    /**
     * Y pressed again ends it where its user is, no sooner than CLONE_LEAST after it began (a key pressed twice in a hurry
     * does not); once it is over nothing reaches its user for CLONE_SAFE more (mine: a blow already on its way to the
     * clone, judged where its striker saw it, engine.Rewind, does not strike them where they come out) (ticks).
     */
    public static final int CLONE_LEAST=6,CLONE_SAFE=10;
    /** How far its user may get in one move of theirs (blocks: what their client says is not taken past that). */
    public static final double CLONE_STEP=10;
    /** What the clone keeps of the way its user was going, each tick, on the ground and off it (the game's own: it comes to a halt as one who lets go of their keys does), and what pulls it down. */
    public static final double CLONE_GRIP=.546,CLONE_DRIFT=.91,CLONE_FALL=.08,CLONE_DRAG=.98;
    /** The clone's way next tick after {@code x, y, z} this one (blocks a tick), it standing on the ground or not. */
    public static double[] cloneWay(double x,double y,double z,boolean ground){
        double k=ground?CLONE_GRIP:CLONE_DRIFT;
        return new double[]{x*k,((ground?0:y)-CLONE_FALL)*CLONE_DRAG,z*k};
    }

    // ───────────────────────────── H: the Epitaph ─────────────────────────────

    /** How far from its user it takes an enemy, on the level to their near side and up or down (blocks: the user's eight). */
    public static final double EPITAPH_RANGE=8;
    /** How long it lasts (the user's ten seconds), and its cooldown from its end (their two minutes) (ticks). */
    public static final int EPITAPH_LENGTH=200,EPITAPH_COOLDOWN=2400;
    public static long epitaphReady(long end){return end+EPITAPH_COOLDOWN;}
    /** How much faster its user is while it lasts (of their speed: the user's 1.5 times). */
    public static final double EPITAPH_SPEED=.5;
    /**
     * (2.240.0) How late all that a player it has caught does with their keys and their mouse reaches their body, their
     * walk, their guard and their dash too (the user's second and a half: "적의 공격을 1.5초 지연시키는 방법", "몸 전체가 1.5초 늦게",
     * "가드·대시까지 전부"); the bosses and the dummies make up their minds as long before they strike (ticks).
     */
    public static final int EPITAPH_DELAY=30;
    /**
     * How far ahead its user sees (EPITAPH_LEAD: a second), and how far ahead what a caught player's keys will do is worked
     * out (PLAN: a little further, for the word to be there in time; what is left of the delay tells a key tapped from one
     * held) (ticks).
     */
    public static final int EPITAPH_LEAD=20,EPITAPH_PLAN=EPITAPH_LEAD+2;
    /** Whether one {@code dx, dy, dz} from its user, {@code half} wide to each side, is within its reach. */
    public static boolean epitaphTakes(double dx,double dy,double dz,double half){
        return Math.hypot(dx,dz)-half<=EPITAPH_RANGE&&Math.abs(dy)<=EPITAPH_RANGE;
    }

    /**
     * (2.240.0) The blow into the brand on their back: its user's basic attack from behind one that H has caught, while H is
     * on. King Crimson runs them through where the brand lies, STAB_AFTER ticks on as its R held does (BACK_DAMAGE), and H is
     * over that moment; its arm stays in them HELD_TICKS (the user's three seconds), they on their knees, driven further in
     * DEEPER_AFTER ticks on, and is torn out (BACK_RIP, and they bleed BACK_BLEED a second): 115 in all, more than any
     * other blow of this mod (mine: the user's "매우 큰 데미지"). They can do nothing for BACK_DOWN ticks more, fallen forward
     * onto their hands. It has no cooldown but H's own.
     */
    public static final float BACK_DAMAGE=80,BACK_RIP=20,BACK_BLEED=3;
    public static final int BACK_DOWN=16;
    /**
     * How near their near side its user is for it (as far as a bare fist reaches), how far above or below their feet, how far
     * from straight behind them (degrees), and how far off them their eyes may be (degrees); and how much more of each the
     * server lets through (by as much as the two may see them differently).
     */
    public static final double BACK_REACH=3.15,BACK_HIGH=1.6,BACK_ASIDE=75,BACK_LOOK=60,BACK_REACH_MORE=.6,BACK_HIGH_MORE=.6,BACK_ASIDE_MORE=25,BACK_LOOK_MORE=20;
    /**
     * Whether a basic attack goes into the back of one that stands {@code dx, dy, dz} from its user (feet to feet), {@code
     * half} wide to each side, their body facing {@code faces} and its user looking {@code looks} (yaws, degrees); {@code
     * more}: how much of what the server lets through beyond that (0 the client, 1 the server).
     */
    public static boolean strikesBack(double dx,double dy,double dz,double half,float faces,float looks,double more){
        double flat=Math.hypot(dx,dz);
        if(flat-half>BACK_REACH+BACK_REACH_MORE*more||Math.abs(dy)>BACK_HIGH+BACK_HIGH_MORE*more)return false;
        // (the way from its user to them; right on top of them, the way its user looks)
        double way=flat<.25?looks:Math.toDegrees(Math.atan2(-dx,dz));
        return apart(way,faces)<=BACK_ASIDE+BACK_ASIDE_MORE*more&&apart(way,looks)<=BACK_LOOK+BACK_LOOK_MORE*more;
    }
    /** When its arm is through them for a basic attack at {@code pressed} on its presser's clock (negative: none) that the server takes at {@code now}: STAB_AFTER ticks after the press, if there are two left to tell everyone. */
    public static long stabs(long now,long pressed){return Math.max(now+2,(pressed<0?now:Math.min(now,pressed))+STAB_AFTER);}
    private static double apart(double a,double b){double d=Math.abs(a-b)%360;return d>180?360-d:d;}

    /**
     * Whether one looking from {@code ex, ey, ez} along the unit {@code lx, ly, lz} looks at a body (its middle at {@code x,
     * z}, from {@code y0} to {@code y1}, {@code half} wide to each side): how far off their line it is as a share of what
     * may be (0 right at it, 1 the farthest; the least is whom it takes), or NaN if they do not, or it is too far off.
     */
    public static double looks(double ex,double ey,double ez,double lx,double ly,double lz,double x,double y0,double y1,double z,double half){
        double dx=x-ex,dz=z-ez,flat=Math.hypot(dx,dz);
        if(flat-half>ERASE_REACH)return Double.NaN;
        // the point of their line nearest to the middle line of the body, and what of the body is level with it
        double y=Math.max(y0,Math.min(y1,ey+ly*flat/Math.max(1e-6,Math.hypot(lx,lz))));
        double dy=y-ey,along=dx*lx+dy*ly+dz*lz;
        if(along<=0)return Double.NaN;
        double far=Math.sqrt(dx*dx+dy*dy+dz*dz);
        if(far-half>ERASE_REACH)return Double.NaN;
        double off=Math.sqrt(Math.max(0,far*far-along*along)),may=half+ERASE_WIDE+ERASE_WIDER*far;
        return off<=may?off/may:Double.NaN;
    }
    /** Which of those they look at it takes: the least of this, how far off their line one is ({@link #looks}; NaN: not looked at) and, less, how far away ({@code flat}, blocks). */
    public static double chooses(double off,double flat){return off+flat*.05;}
    /** When time jumps for a press at {@code pressed} on its presser's clock (negative: none) that the server takes at {@code now}. */
    public static long jump(long now,long pressed){return Math.max(now+ERASE_LEAST,(pressed<0?now:Math.min(now,pressed))+ERASE_JUMP);}
    /** How far off their feet they are {@code age} ticks after its arm went through them (0 to 1 of LIFT), held up till it is torn out. */
    public static double lifted(double age){
        double k=Math.max(0,Math.min(1,age/LIFT_TICKS));
        return 1-(1-k)*(1-k)*(1-k);
    }

    // ───────────────────────────── E: the heavy blows ─────────────────────────────

    /** How many there are, and the one time is erased out of (the fifth). */
    public static final int HEAVY_BLOWS=5,HEAVY_CUT=HEAVY_BLOWS-1;
    /** From the press: when each lands (ticks), and what it deals (45 in all: the user's). */
    private static final int[] HEAVY_AT={8,19,30,41,56};
    private static final float[] HEAVY_DEALS={8,8,8,8,13};
    public static int heavyAt(int blow){return HEAVY_AT[blow];}
    public static float heavyDeals(int blow){return HEAVY_DEALS[blow];}
    /**
     * An arm is on its way in from so many ticks before its blow lands: E let go from there on, that blow still lands
     * (HEAVY_GOES). Let go, its user is free HEAVY_AFTER ticks after the last blow; held to the end, as its stand has come
     * out of the fifth (HEAVY_LENGTH) (ticks).
     */
    public static final int HEAVY_GOES=3,HEAVY_AFTER=3,HEAVY_LENGTH=68;
    /** E's cooldown, from its end (ticks: the user's twelve seconds). */
    public static final int HEAVY_COOLDOWN=240;
    public static long heavyReady(long end){return end+HEAVY_COOLDOWN;}
    /** Still held: how long E was held as long as it is not let go. */
    public static final long HEAVY_HELD=Long.MAX_VALUE;
    /** The blow that lands {@code age} ticks in (-1: none). */
    public static int heavyBlow(long age){for(int k=0;k<HEAVY_BLOWS;k++)if(HEAVY_AT[k]==age)return k;return -1;}
    /** The last blow it throws, E held for {@code held} ticks: the first at the least (a tap is one heavy blow). */
    public static int heavyLast(long held){int last=0;for(int k=1;k<HEAVY_BLOWS;k++)if(HEAVY_AT[k]-HEAVY_GOES<=held)last=k;return last;}
    /** When it is over, E held for {@code held} ticks (ticks from the press). */
    public static long heavyOver(long held){int last=heavyLast(held);return last==HEAVY_CUT?HEAVY_LENGTH:Math.max(held,HEAVY_AT[last]+HEAVY_AFTER);}
    /** For how long whom blow {@code blow} struck can do nothing: until the next could land and two ticks more (as every basic attack's); after the last, as they fly. */
    public static int heavyHolds(int blow){return blow==HEAVY_CUT?HEAVY_DOWN:HEAVY_AT[blow+1]-HEAVY_AT[blow]+2;}
    public static final int HEAVY_DOWN=16;
    /**
     * The fifth: whom it meets are HEAVY_GONE blocks along its way and HEAVY_UP off the ground in the moment it lands (that
     * much of their flight is in the time erased, as far as there is room), and go on from there at HEAVY_THROW and
     * HEAVY_THROW_UP (blocks a tick: some twelve blocks on flat ground, all told). A guard keeps them where they are, but
     * for a slide back (HEAVY_SHOVE).
     */
    public static final double HEAVY_GONE=2.2,HEAVY_UP=.75,HEAVY_THROW=1.3,HEAVY_THROW_UP=.36,HEAVY_SHOVE=.5;
    /** Its way: as wide, as low and as high as a rush's, and as long as a strong punch's. */
    public static boolean heavyLane(double forward,double side,double height,double halfWidth){
        return forward>=StarPlatinumRules.NEAR-halfWidth&&forward<=StarPlatinumRules.REACH_BIG+halfWidth
            &&Math.abs(side)<=StarPlatinumRules.RUSH_HALF_WIDTH+halfWidth&&height>=StarPlatinumRules.LOW&&height<=StarPlatinumRules.HIGH;
    }
    /**
     * What it knocks out of the way: what comes at its user from HEAVY_BATS ticks in until it is over, no further than
     * HEAVY_FRONT degrees off the way they face; what flies by itself (an arrow) as it is HEAVY_NEAR blocks from them; and
     * a blow whose striker stands farther off than any fist of a stand reaches (HEAVY_FAR, middle to middle).
     */
    public static final int HEAVY_BATS=3;
    public static final double HEAVY_FRONT=75,HEAVY_NEAR=2.4,HEAVY_FAR=4.5;
    /** Whether something {@code dx, dz} from its user (its striker, or where it comes flying from) is in front of them as they face {@code yaw}. */
    public static boolean heavyFront(double dx,double dz,float yaw){
        return dx*dx+dz*dz>1e-8&&apart(Math.toDegrees(Math.atan2(-dx,dz)),yaw)<=HEAVY_FRONT;
    }
    /** Whether a blow comes from far off: from a striker {@code dx, dz} away. */
    public static boolean heavyFar(double dx,double dz){return dx*dx+dz*dz>=HEAVY_FAR*HEAVY_FAR;}
    /**
     * When, within the next tick, something at {@code x, y, z} (from the middle of its user) going {@code vx, vy, vz} (blocks
     * a tick) is within HEAVY_NEAR of them (0 to 1; it is already: 0), or NaN: it is not, or it is going away from them.
     */
    public static double heavyMeets(double x,double y,double z,double vx,double vy,double vz){
        double vv=vx*vx+vy*vy+vz*vz,xv=x*vx+y*vy+z*vz,xx=x*x+y*y+z*z-HEAVY_NEAR*HEAVY_NEAR;
        if(vv<1e-6||xv>=0)return Double.NaN;
        if(xx<=0)return 0;
        double in=xv*xv-vv*xx;if(in<0)return Double.NaN;
        double t=(-xv-Math.sqrt(in))/vv;
        return t<=1?t:Double.NaN;
    }
    /** Something that reaches out of the distance is headed for them if its line goes by no further than this from their middle (blocks). */
    public static final double HEAVY_HEADED=1;
    /**
     * How far along its way (0 to 1) something that reaches out {@code wx, wz} from {@code x, z} (level, from the middle of
     * its user) is met by their fists, HEAVY_NEAR from them; NaN: it does not come so far, or is not headed for them.
     */
    public static double heavyStops(double x,double z,double wx,double wz){
        double ww=wx*wx+wz*wz,xw=x*wx+z*wz,xx=x*x+z*z;
        if(ww<1e-6||xw>=0||xx-xw*xw/ww>HEAVY_HEADED*HEAVY_HEADED)return Double.NaN;
        double s=(-xw-Math.sqrt(Math.max(0,xw*xw-ww*(xx-HEAVY_NEAR*HEAVY_NEAR))))/ww;
        return s<=1?Math.max(0,s):Double.NaN;
    }

    // ───────────────────────────── T: the counter foreseen ─────────────────────────────

    /** From the press: for how long it catches a blow (the 0.6 seconds its user was told), and T's cooldown from its end, whatever came of it (the user's forty seconds) (ticks). */
    public static final int COUNTER_WINDOW=12,COUNTER_COOLDOWN=800;
    public static long counterReady(long end){return end+COUNTER_COOLDOWN;}
    /**
     * From the blow caught: time jumps, its striker with King Crimson and its user behind them (COUNTER_JUMP: as the picture
     * both see has closed over); its hand comes down on the nape of their neck (COUNTER_CHOP: 10 until 2.243.0, as that
     * picture was torn away; it was over the blow still: "뒤로 이동하고 좀 나중에 내려찍자 저거 화면이 가려서 잘 안보임". It is gone from both
     * screens a third of a second after the jump, and as long again its hand is seen up over them before it falls); from
     * there: its user is free to go on (COUNTER_FREE: E or R after it reaches them before they are up) (ticks).
     */
    public static final int COUNTER_JUMP=4,COUNTER_CHOP=20,COUNTER_FREE=4;
    /** What its hand deals (the user's twenty), and for how long whom it strikes lies on the ground and can do nothing (the user's second: ticks). */
    public static final float COUNTER_DAMAGE=20;
    public static final int COUNTER_DOWN=20;
    /** With no blow caught, or struck by one it cannot turn aside: for how long its user can do nothing but walk, and how much slower (the user's second, and 80%). */
    public static final int COUNTER_FAIL=20;
    public static final double COUNTER_FAIL_SLOW=.8;
    /** How long it is on before a boss, whose mind is quicker than any hand, takes it in and holds back from it (ticks: a blow already begun then comes). */
    public static final int COUNTER_READ=3;
    /** From how high up in the air whoever struck is set down on the ground as time jumps (blocks): past the highest any of them is flung by their own skill (Gold Experience's tree). */
    public static final double COUNTER_LANDS=12;

    // ───────────────────────────── G: the fate foreseen ─────────────────────────────

    /** How long G is held before it catches a blow, how long it catches one from then on (the user's two seconds, and one), and G's cooldown from its end, whatever came of it (the user's three minutes) (ticks). */
    public static final int FATE_HOLD=40,FATE_WINDOW=20,FATE_COOLDOWN=3600;
    public static long fateReady(long end){return end+FATE_COOLDOWN;}
    /** What it deals (the user's 120, "고정 120말고 그냥 120으로 너프": armour and the like take from it as from any blow's): as King Crimson's fist goes through them, and as it is drawn out of them. */
    public static final float FATE_STAB_DAMAGE=80,FATE_RIP_DAMAGE=40,FATE_DAMAGE=FATE_STAB_DAMAGE+FATE_RIP_DAMAGE;
    /**
     * Its cutscene, from the blow caught (ticks; client.stand.CrimsonFate has all its moments): the stars are gone and the
     * world is back, its user behind whoever struck (FATE_BACK); King Crimson's fist goes through them from the back
     * (FATE_STAB); it is drawn out again (FATE_RIP); they are down on their knees, and it is over (FATE_LENGTH).
     */
    public static final int FATE_BACK=176,FATE_STAB=196,FATE_RIP=216,FATE_LENGTH=246;
    /** How far before whoever struck its user stands as it begins (blocks): they strike from a step off. */
    public static final double FATE_FRONT=2.3;
    /** How long whoever struck may be in the middle of something no one takes them out of (their own cutscene) before nothing comes of it (ticks). */
    public static final int FATE_WAITS=10;

    // ───────────────────────────── M1: the basic attack ─────────────────────────────

    // Each lands M1_CONTACT ticks in on everyone in its way (Star Platinum's punches' way, StarPlatinumRules.lane, the
    // fourth's 4.2 blocks). The first three a guard takes, and they stagger whom they strike; the fourth no guard takes and it
    // throws them along it (Star Platinum's finisher's throw, some nine blocks). The next may start M1_STEP ticks after one
    // began (a press up to M1_BUFFER ticks before is kept); begun later than M1_GRACE after that, the combo is broken and
    // rests M1_REST ticks; after the fourth it rests that long once it is over. Every number is Star Platinum's (the user's
    // answer), written out here so that a change to one stand's does not change the other's.

    /** Ticks into each of the four (1 to 4) it lands (Star Platinum's). */
    public static final int[] M1_CONTACT={0,4,4,9,10};
    /** Ticks from the start of one until the next may start (none after the fourth: the rest). */
    public static final int[] M1_STEP={0,6,6,13,0};
    /** How long each is (ticks): King Crimson standing as it does again. */
    public static final int[] M1_LENGTH={0,10,10,17,23};
    /** What each deals (26 in all, Star Platinum's). */
    public static final float[] M1_DAMAGE={0,5,5,6,10};
    /** A press this many ticks before the next may start is kept for it; begun no later than M1_GRACE after it may, the combo holds; it rests M1_REST (Star Platinum's) (ticks). */
    public static final int M1_BUFFER=8,M1_GRACE=20,M1_REST=24;
    /** The fourth's throw (blocks a tick, along it and up: Star Platinum's finisher's). */
    public static final double M1_FLY=StarPlatinumRules.FLY,M1_FLY_UP=StarPlatinumRules.FLY_UP;
    /** Whether a body ahead along one of them (blocks from its user's feet) is in its way: Star Platinum's punches' (the fourth's longer). */
    public static boolean m1Lane(int combo,double forward,double side,double height,double halfWidth){return StarPlatinumRules.lane(combo>=4?4:combo,forward,side,height,halfWidth);}
    /**
     * Until when blow {@code combo} begun at {@code start} and landing {@code now} staggers whom it strikes: until the next
     * could land if it came as soon as it may, and {@code past} ticks more; the fourth, which throws them, {@code last}.
     */
    public static long m1Stagger(int combo,long start,long now,int past,int last){
        return combo>=1&&combo<4?Math.max(now,start+M1_STEP[combo]+M1_CONTACT[combo+1])+past:now+last;
    }
}
