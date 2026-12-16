package dev.sangwoo.celestialfall;

import dev.sangwoo.celestialfall.stand.CrazyDiamondRules;
import dev.sangwoo.celestialfall.stand.GoldExperienceRules;
import dev.sangwoo.celestialfall.stand.RushKinds;
import dev.sangwoo.celestialfall.stand.StarPlatinumRules;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.stand.CrazyDiamondRules.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Crazy Diamond's rush (E, 2.170.0, user request: "E스킬 러쉬부터 만들어줘", with the recording "Dorararara 2 (SFX)";
 * asked and answered: "스타플래티나 보다는 조금 약하게 골익보다는 세게", no finisher: "아니요, 연타만"): its blows between
 * Star Platinum's and Gold Experience's in speed, what it deals between theirs, Star Platinum's cooldown, and as long as
 * the recording of its voice; the server's one rush knows it as its third kind.
 */
class CrazyDiamondRulesTest {
    @Test void itsBlowsFallBetweenStarPlatinumsAndGoldExperiences(){
        assertEquals(StarPlatinumRules.RUSH_FIRST,RUSH_FIRST,"its first blow as soon as it has come round");
        int blows=0;long last=-1;
        for(long age=0;age<=RUSH_LENGTH+10;age++){
            if(!rushBlow(age)){assertEquals(blows,rushBlows(age));continue;}
            assertEquals(rushBlowAt(blows),age,"blow "+blows);
            if(last>=0){long gap=age-last;assertTrue(gap==2||gap==3,"blows "+gap+" ticks apart");}
            last=age;blows++;
            assertEquals(blows,rushBlows(age));
        }
        assertEquals(RUSH_HITS,blows);assertEquals(RUSH_LAST,last);assertEquals(RUSH_LAST+3,RUSH_LENGTH);
        // 2.1 ticks from one to the next on the whole: Star Platinum's 2, Gold Experience's 2.2
        double step=(RUSH_LAST-RUSH_FIRST)/(double)(RUSH_HITS-1);
        assertEquals(2.1,step,.03);
        double theirs=(GoldExperienceRules.RUSH_LAST-GoldExperienceRules.RUSH_FIRST)/(double)(GoldExperienceRules.RUSH_HITS-1);
        assertTrue(step>StarPlatinumRules.RUSH_EVERY&&step<theirs,"slower than Star Platinum's, faster than Gold Experience's");
        // each of its blows never before Star Platinum's of that number and never after Gold Experience's
        for(int k=0;k<RUSH_HITS;k++){
            assertTrue(rushBlowAt(k)>=StarPlatinumRules.RUSH_FIRST+StarPlatinumRules.RUSH_EVERY*k,"blow "+k+" not before Star Platinum's");
            if(k<GoldExperienceRules.RUSH_HITS)assertTrue(rushBlowAt(k)<=GoldExperienceRules.rushBlowAt(k),"blow "+k+" not after Gold Experience's");
        }
        for(long age=0;age<=RUSH_LENGTH;age++){
            assertTrue(rushBlows(age)<=StarPlatinumRules.rushBlows(age),"at "+age);
            assertTrue(rushBlows(age)>=GoldExperienceRules.rushBlows(age),"at "+age);
        }
        assertTrue(rushBlows(60)<StarPlatinumRules.rushBlows(60)&&rushBlows(60)>GoldExperienceRules.rushBlows(60),"between them before long");
    }
    @Test void itDealsLessThanStarPlatinumsAndMoreThanGoldExperiences(){
        assertEquals(RUSH_HITS*RUSH_DAMAGE,RUSH_TOTAL,1e-6);
        assertTrue(RUSH_DAMAGE<=StarPlatinumRules.RUSH_DAMAGE&&RUSH_DAMAGE>=GoldExperienceRules.RUSH_DAMAGE,"no blow harder than Star Platinum's, none weaker than Gold Experience's");
        assertTrue(RUSH_TOTAL<StarPlatinumRules.RUSH_TOTAL&&RUSH_TOTAL>GoldExperienceRules.RUSH_TOTAL,"in all between them: "+RUSH_TOTAL);
        // and a second of it
        double each=RUSH_DAMAGE*20/2.1,sp=StarPlatinumRules.RUSH_DAMAGE*20.0/StarPlatinumRules.RUSH_EVERY,ge=GoldExperienceRules.RUSH_DAMAGE*20/2.2;
        assertTrue(each<sp&&each>ge,each+" a second, between "+ge+" and "+sp);
        assertEquals(500+RUSH_COOLDOWN,rushReady(500),"its cooldown from its end");
        assertEquals(StarPlatinumRules.RUSH_COOLDOWN,RUSH_COOLDOWN,"Star Platinum's ten seconds");
        // a blow holds whom it strikes past the next
        assertTrue(RUSH_HOLD>3);
    }
    @Test void itIsAsLongAsTheRecordingOfItsVoice()throws Exception{
        // the sound starts a tick in (StandRush.LEAD); its voice runs to its last blow, its last thud rings out after the rush
        double sound=StarPlatinumRulesTest.seconds("crazy_diamond_dora"),from=dev.sangwoo.celestialfall.client.stand.StandRush.LEAD/20.0;
        assertTrue(sound+from>=RUSH_LENGTH/20.0,"the voice lasts the rush: "+sound+" s");
        assertTrue(sound+from<=RUSH_LENGTH/20.0+.6,"and rings out a little after it: "+sound+" s");
        assertEquals(4.05,RUSH_LAST/20.0,.01,"its last blow on its last shout, 4.05 s after it starts");
    }
    @Test void theServersOneRushKnowsItsThreeKinds(){
        assertEquals(0,RushKinds.STAR);assertEquals(1,RushKinds.GOLD);assertEquals(2,RushKinds.DIAMOND);
        assertEquals("star_platinum",RushKinds.stand(RushKinds.STAR));assertEquals("gold_experience",RushKinds.stand(RushKinds.GOLD));assertEquals("crazy_diamond",RushKinds.stand(RushKinds.DIAMOND));
        assertEquals(RUSH_LENGTH,RushKinds.length(RushKinds.DIAMOND));assertEquals(RUSH_TOTAL,RushKinds.total(RushKinds.DIAMOND),1e-6);
        assertEquals(RUSH_DAMAGE,RushKinds.damage(RushKinds.DIAMOND),1e-6);assertEquals(RUSH_HOLD,RushKinds.hold(RushKinds.DIAMOND));
        assertEquals(rushReady(900),RushKinds.readyAfter(RushKinds.DIAMOND,900));
        for(long age=0;age<=RUSH_LENGTH;age++)assertEquals(rushBlow(age),RushKinds.blowAt(RushKinds.DIAMOND,age),"at "+age);
        // the other two as they were
        assertEquals(StarPlatinumRules.RUSH_LENGTH,RushKinds.length(RushKinds.STAR));assertEquals(GoldExperienceRules.RUSH_LENGTH,RushKinds.length(RushKinds.GOLD));
        assertEquals(StarPlatinumRules.RUSH_TOTAL,RushKinds.total(RushKinds.STAR),1e-6);assertEquals(GoldExperienceRules.RUSH_TOTAL,RushKinds.total(RushKinds.GOLD),1e-6);
        for(long age=0;age<=90;age++){
            assertEquals(StarPlatinumRules.rushBlow(age),RushKinds.blowAt(RushKinds.STAR,age));
            assertEquals(GoldExperienceRules.rushBlow(age),RushKinds.blowAt(RushKinds.GOLD,age));
        }
    }

    // ---- R, the blow that comes back (2.171.0): asked and answered "피해 12, 20초", "가드로 막으면 8데미지로 들어가고
    // 날아가기만하고 끌려오지 않음", "경직 없음"; no second "도라" ("2번으로 하는데 한 번 더 도라는 안 꽂게")

    @Test void itsRIsTheUsersNumbersOnGoldExperiencesOverdrivesTimingAndWay(){
        assertEquals(12,PUNCH_DAMAGE,1e-6,"its blow");assertEquals(8,PUNCH_GUARDED,1e-6,"what goes through a guard");
        assertEquals(20,PUNCH_COOLDOWN/20.0,1e-9,"twenty seconds");assertEquals(700+PUNCH_COOLDOWN,punchReady(700),"from its end (2.44.0's rule)");
        assertEquals(GoldExperienceRules.OVER_CONTACT,PUNCH_CONTACT,"wound up as Gold Experience's overdrive is: there is time to see it coming");
        assertEquals(GoldExperienceRules.OVER_LENGTH,PUNCH_LENGTH);
        for(double f=-1;f<=5;f+=.25)for(double side=-2;side<=2;side+=.25)for(double h=-2;h<=3.2;h+=.4)
            assertEquals(GoldExperienceRules.overLane(f,side,h,.3),punchLane(f,side,h,.3),"its way at "+f+","+side+","+h);
    }
    /** Where a body thrown with {@code out}, {@code up} (blocks a tick) is each tick on flat ground, as the game moves it (StarPlatinumRulesTest.thrown's): {x, y} by tick. */
    static double[][] flight(double out,double up,int ticks){
        double x=0,y=0,vx=out,vy=up;boolean ground=true;double[][] at=new double[ticks+1][];at[0]=new double[]{0,0};
        for(int t=1;t<=ticks;t++){
            double f=ground?.6*.91:.91;
            x+=vx;y+=vy;ground=y<=0;if(ground)y=0;
            vx*=f;vy=ground?0:(vy-.08)*.98;
            at[t]=new double[]{x,y};
        }
        return at;
    }
    @Test void itThrowsThemSomeEightBlocksAndTheyAreDownBeforeThePieceDragsThemHome(){
        double far=StarPlatinumRulesTest.thrown(FLING,FLING_UP);
        assertTrue(far>7.5&&far<8.5,"some eight blocks on flat ground: "+far);
        var at=flight(FLING,FLING_UP,PULL_AFTER);
        int landed=-1;for(int t=1;t<=PULL_AFTER;t++)if(at[t][1]<=0){landed=t;break;}
        assertTrue(landed>0&&landed<=13,"down some twelve ticks on: "+landed);
        assertTrue(at[PULL_AFTER][0]-at[PULL_AFTER-1][0]<.05,"all but at rest as the floor is mended");
        assertTrue(at[PULL_AFTER][0]>far-.1,"as far as it throws them");
        // not as far as a basic attack's finisher nor Star Platinum's heavy punch throw: the floor is to pull them back from there
        assertTrue(far<StarPlatinumRulesTest.thrown(StarPlatinumRules.FLY,StarPlatinumRules.FLY_UP)&&far<StarPlatinumRulesTest.thrown(StarPlatinumRules.FLY_HEAVY,StarPlatinumRules.FLY_HEAVY_UP));
    }
    @Test void thePieceDragsThemHomeFasterAndFasterLiftedALittleOnTheWay(){
        assertEquals(16,PULL_AFTER,"the floor mended 0.8 s after the blow");assertEquals(8,PULL_TICKS,"them home 0.4 s on");
        assertEquals(PUNCH_CONTACT+PULL_AFTER,PULL_FROM);assertEquals(PULL_FROM+PULL_TICKS,PULL_BACK);
        double fx=8,fy=0,fz=3,hx=0,hy=1,hz=0;
        double[] a=pullAt(fx,fy,fz,hx,hy,hz,0),b=pullAt(fx,fy,fz,hx,hy,hz,1);
        assertArrayEquals(new double[]{fx,fy,fz},a,1e-9,"from where they were");
        assertArrayEquals(new double[]{hx,hy,hz},b,1e-9,"to where they were struck, exactly");
        assertEquals(PULL_ARC,lifted(.5),1e-9,"lifted most halfway");assertEquals(0,lifted(0),1e-9);assertEquals(0,lifted(1),1e-9);
        // each tick further than the last (faster and faster), home at full speed
        double last=0,straight=Math.hypot(Math.hypot(hx-fx,hz-fz),hy-fy);double[] prev=a;
        for(int k=1;k<=PULL_TICKS;k++){
            double[] q=pullAt(fx,fy,fz,hx,hy,hz,k/(double)PULL_TICKS);
            double flat=Math.hypot(q[0]-prev[0],q[2]-prev[2]);
            assertTrue(flat>last,"tick "+k+" goes further than the one before: "+flat+" after "+last);
            last=flat;prev=q;
        }
        assertTrue(last>straight/PULL_TICKS,"home at more than its average speed");
        // as far off as it pulls from, never more in a tick than the server lets a player move (10 blocks)
        double most=0;prev=pullAt(PULL_RANGE,0,0,0,0,0,0);
        for(int k=1;k<=PULL_TICKS;k++){double[] q=pullAt(PULL_RANGE,0,0,0,0,0,k/(double)PULL_TICKS);most=Math.max(most,Math.hypot(Math.hypot(q[0]-prev[0],q[2]-prev[2]),q[1]-prev[1]));prev=q;}
        assertTrue(most<10,"its last tick from "+PULL_RANGE+" blocks off: "+most);
        assertEquals(1,pulled(2),1e-9);assertEquals(0,pulled(-1),1e-9);
    }
    // ---- (2.172.0) Y, the restoration mode (user request: "Y스킬을 만들자 모드 전환이고 … 평타 러쉬가 전부 힐로 바뀌고 지금
    // R스킬은 그냥 강펀치만 나가게 바꾸고 5초안에 Y로 모드전환해서 수복 모드로 다시 R 누르면 돌아오게", "그냥 Y 수복모드 상태에서
    // R을 쓰면 강펀치 힐이 나가게"; asked and answered: what it heals "피해의 2배", the heal punch's cooldown "강펀치와 함께 20초",
    // Y's "아니다 Y쿨 X")

    @Test void yTurnsTheModeOnAndOffWithNoCooldown(){
        assertTrue(modeAfter(false,true),"on");assertFalse(modeAfter(true,true),"off again");
        assertFalse(modeAfter(false,false),"never on for one who may not have it");assertFalse(modeAfter(true,false));
        assertTrue(MODE_RATE<=2,"no cooldown: only a double press's guard ("+MODE_RATE+" ticks)");
    }
    @Test void inItItsRushAndItsRHealTwiceWhatTheyDeal(){
        assertEquals(2*RUSH_DAMAGE,RUSH_HEAL,1e-6,"each of the rush's blows");assertEquals(2*RUSH_TOTAL,RUSH_HEAL_TOTAL,1e-6);assertEquals(76,RUSH_HEAL_TOTAL,1e-6);
        assertEquals(2*PUNCH_DAMAGE,PUNCH_HEAL,1e-6,"the heal punch: twice the strong punch's");assertEquals(24,PUNCH_HEAL,1e-6);
    }
    @Test void thePieceWaitsFiveSecondsAndACallBringsThemHomeAs2171sDidAtTheSoonest(){
        assertEquals(5,WINDOW/20.0,1e-9,"five seconds");
        long struck=1000;
        assertFalse(waits(struck-1,struck));assertTrue(waits(struck,struck));assertTrue(waits(struck+WINDOW-1,struck));
        assertFalse(waits(struck+WINDOW,struck),"fallen out of them then");
        // R pressed at once: the light at the soonest, the pull and home at 2.171's fixed times
        assertEquals(10,CALL_SOONEST);assertEquals(struck+CALL_SOONEST,callAt(struck,struck));
        assertEquals(struck+PULL_AFTER,pullBegins(callAt(struck,struck)),"pulled no sooner than 2.171's");
        assertEquals(struck+PULL_AFTER+PULL_TICKS,homeBy(callAt(struck,struck)));
        // pressed later: the light at once
        for(long press=struck+CALL_SOONEST;press<struck+WINDOW;press+=7){
            assertEquals(press,callAt(press,struck));
            assertEquals(press+RESTORE_LEAD,pullBegins(press));assertEquals(press+RESTORE_LEAD+PULL_TICKS,homeBy(press));
        }
        // the light half a second before the pull (2.171.1's: from 0.5 s to 0.8 s, its two tugs between)
        assertEquals(.3,RESTORE_LEAD/20.0,1e-9);
        // its cooldown runs from no later than the window's last call brings them home, never sooner than its punch's end
        assertEquals(homeBy(struck+WINDOW-1),latestHome(struck));
        assertTrue(latestHome(struck)>struck-PUNCH_CONTACT+PUNCH_LENGTH);
    }

    // ---- T (2.173.0; 2.174.0): the blood and the glass

    @Test void theSplashReachesFiveBlocksFromTheFrontOfItsUsersBody(){
        // as answered (2.174.0): five blocks forward, a block wide, one
        assertEquals(5,SPLASH_REACH,1e-9);
        // a player-sized body (half width .3, 1.8 tall) standing on the same ground
        double h=.3,tall=1.8;
        assertTrue(splashLane(1.0,0,0,h,tall),"a body right in front");
        assertTrue(splashLane(4.0,0,0,h,tall),"a body four blocks off");
        assertTrue(splashLane(BODY_HALF+SPLASH_REACH+h-.01,0,0,h,tall),"its near side just within five blocks of the front of its user's body");
        assertFalse(splashLane(BODY_HALF+SPLASH_REACH+h+.01,0,0,h,tall),"just beyond");
        assertFalse(splashLane(-h-.01,0,0,h,tall),"behind its user");
        assertTrue(splashLane(.8,SPLASH_HALF+h-.01,0,h,tall),"a block wide");assertFalse(splashLane(.8,SPLASH_HALF+h+.01,0,h,tall),"off to the side");
        assertFalse(splashLane(.8,0,SPLASH_TOP+.01,h,tall),"over their head");assertFalse(splashLane(.8,0,SPLASH_LOW-tall-.01,h,tall),"under their feet");
        // what it does, as answered: 5, a fifth of their speed for a second, their screen for a second, the blood for 20
        assertEquals(5,SPLASH_DAMAGE,1e-9);assertEquals(.8,SPLASH_SLOW,1e-9);assertEquals(20,SPLASH_SLOW_TICKS);assertEquals(20,BLIND_TICKS);
        assertEquals(20,BLOOD_TICKS/20.0,1e-9,"twenty seconds of blood");
        assertTrue(bloodied(1000,1000));assertTrue(bloodied(1000+BLOOD_TICKS-1,1000));assertFalse(bloodied(1000+BLOOD_TICKS,1000));assertFalse(bloodied(999,1000));
        assertTrue(SPLASH_LATEST<SPLASH_LENGTH,"it lands before it is over, however far it flies");
        // its cooldown 15 s from its end, the bottle's 30 s from its
        assertEquals(15,SPLASH_COOLDOWN/20.0,1e-9);assertEquals(1000+SPLASH_COOLDOWN,splashReady(1000));
        assertEquals(30,BOTTLE_COOLDOWN/20.0,1e-9);assertEquals(1000+BOTTLE_COOLDOWN,bottleReady(1000));
    }
    @Test void theBottlesSixShardsGoOneAtLeastThreeSecondsAfterTheLast(){
        assertEquals(6,SHARDS);assertEquals(6,SHARD_DAMAGE,1e-9);assertEquals(36,SHARDS_TOTAL,1e-9);
        assertEquals(3,SHARD_EVERY/20.0,1e-9,"three seconds from one press to the next");
        assertTrue(BOTTLE_BREAK<BOTTLE_FIRST,"smashed before the first flies");
        long last=1000;
        assertFalse(mayThrow(1,last+SHARD_EVERY-1,last));assertTrue(mayThrow(1,last+SHARD_EVERY,last));
        assertFalse(mayThrow(SHARDS,last+10_000,last),"no seventh");
        // six presses, the first the bottle's own: each next one SHARD_EVERY on
        int thrown=1;long at=last;
        for(long now=last;now<last+20*SHARD_EVERY&&thrown<SHARDS;now++)if(mayThrow(thrown,now,at)){assertEquals(at+SHARD_EVERY,now);at=now;thrown++;}
        assertEquals(SHARDS,thrown);
    }
    @Test void aShardFliesFasterAsItComesAndTakesAsLongAsItsDistanceWithinItsBounds(){
        assertEquals(SHARD_LEAST,CrazyDiamondRules.flight(0));assertEquals(SHARD_LEAST,CrazyDiamondRules.flight(SHARD_SPEED*SHARD_LEAST));
        assertEquals(SHARD_MOST,CrazyDiamondRules.flight(SHARD_RANGE),"thirty blocks: as long as the most");
        for(double d=0;d<=SHARD_RANGE;d+=.37){int t=CrazyDiamondRules.flight(d);assertTrue(t>=SHARD_LEAST&&t<=SHARD_MOST,"at "+d);if(d>.37)assertTrue(t>=CrazyDiamondRules.flight(d-.37),"never shorter for further");}
        double[] from={0,1.2,0},to={0,1,12},out={1,0,0};
        double[] bend=bend(from,to,out);
        // it leaves out to its side, then comes in on them; (2.175.0) flat as a discus: never above the higher of its ends nor below the lower
        assertTrue(bend[0]>0,"out to the side it hung on");assertTrue(bend[2]>0&&bend[2]<to[2],"on its way");
        for(double[] up:new double[][]{{0,1.2,0},{0,.8,0},{0,2.5,0}})for(int i=0;i<=40;i++){
            double[] b=bend(up,to,out),q=shardAt(up,b,to,i/40.0);
            assertTrue(q[1]<=Math.max(up[1],to[1])+1e-9&&q[1]>=Math.min(up[1],to[1])-1e-9,"flat: "+q[1]+" between "+up[1]+" and "+to[1]);
        }
        // its ends exactly where it left and where they are
        assertArrayEquals(from,shardAt(from,bend,to,0),1e-12);assertArrayEquals(to,shardAt(from,bend,to,1),1e-12);
        // faster and faster: each step along the curve longer than the last after its first leg, and never a jump
        double[] prev=shardAt(from,bend,to,0);double prevStep=-1;int longer=0,steps=60;
        for(int i=1;i<=steps;i++){
            double[] p=shardAt(from,bend,to,i/(double)steps);double step=Math.sqrt(Math.pow(p[0]-prev[0],2)+Math.pow(p[1]-prev[1],2)+Math.pow(p[2]-prev[2],2));
            assertTrue(step<1.0,"no jump at "+i);if(prevStep>=0&&step>prevStep-1e-9)longer++;prevStep=step;prev=p;
        }
        assertTrue(longer>steps*.6,"it speeds up as it comes ("+longer+" of "+steps+")");
        // its curve moves with them: the end follows where they are now
        double[] moved={3,1,12};assertArrayEquals(moved,shardAt(from,bend,moved,1),1e-12);
        // a bend from nowhere stays put
        assertArrayEquals(from,bend(from,from.clone(),out),1e-12);
    }
    @Test void theBloodLandsLaterTheFurtherItFlies(){
        // from the front of its user's body at 30 blocks a second, a tick at the least: point blank and a block and a half
        // off alike in a tick, the far end of its reach in four
        assertEquals(1,splashFlight(0));assertEquals(1,splashFlight(BODY_HALF));assertEquals(1,splashFlight(BODY_HALF+SPLASH_SPEED));
        assertEquals(2,splashFlight(BODY_HALF+SPLASH_SPEED+.01));
        assertEquals(4,SPLASH_FLIGHT_MOST);assertEquals(SPLASH_FLIGHT_MOST,splashFlight(BODY_HALF+SPLASH_REACH));
        for(double d=0;d<=BODY_HALF+SPLASH_REACH;d+=.13)assertTrue(splashFlight(d+.13)>=splashFlight(d),"never sooner for further: "+d);
        assertEquals(SPLASH_LEAVES+SPLASH_FLIGHT_MOST,SPLASH_LATEST);
        // whom it flies at may step back on its way and still be met, as far as three blocks past its reach
        assertTrue(SPLASH_HOLDS>BODY_HALF+SPLASH_REACH+SPLASH_FLIGHT_MOST/20.0*8,"a sprint over its flight");
    }
    @Test void aShardLeavesTheThrowingHandSwervedALittle(){
        // facing south (+z), right-handed: ahead, up at the hand, off to its right (the game's west, -x)
        double[] f=thrownFrom(10,64,20,0,true);
        assertArrayEquals(new double[]{10-THROW_SIDE,64+THROW_UP,20+THROW_AHEAD},f,1e-9);
        // left-handed: off to its left
        assertArrayEquals(new double[]{10+THROW_SIDE,64+THROW_UP,20+THROW_AHEAD},thrownFrom(10,64,20,0,false),1e-9);
        // facing west (-x): ahead is -x, its right north (-z)
        assertArrayEquals(new double[]{10-THROW_AHEAD,64+THROW_UP,20-THROW_SIDE},thrownFrom(10,64,20,90,true),1e-9);
        // each shard swerves off its thrower's facing a little, no two alike
        java.util.Set<Long> seen=new java.util.HashSet<>();
        for(int k=0;k<SHARDS;k++){
            double[] o=thrownOut(0,k);
            assertEquals(1,Math.hypot(o[0],o[2]),1e-9);assertEquals(0,o[1],1e-12);
            double off=Math.toDegrees(Math.atan2(-o[0],o[2]));
            assertTrue(Math.abs(off)>5&&Math.abs(off)<25,"shard "+k+" swerves "+off);
            assertTrue(seen.add(Math.round(off*100)),"no two alike");
        }
    }

    // ---- G, the beatdown (2.176.0; 2.179.0: on the user's clip's sound; 2.180.0: beaten against a rock, Angelo's rock) ----
    @Test void theBeatdownGoesInTheOrderOfItsScriptOnItsRecordings()throws Exception{
        int[] order={BEAT_OPENER_SOUND,BEAT_CUT,BEAT_SOUND,BEAT_RUSH_FIRST,BEAT_RUSH_LAST,BEAT_FINAL,BEAT_FUSED,BEAT_END};
        for(int i=1;i<order.length;i++)assertTrue(order[i-1]<order[i],"step "+i);
        // the opening "도라!" (R's recording) cracks on the blow: its crack .4 s in, eight ticks
        assertEquals(BEAT_CUT,BEAT_OPENER_SOUND+8);
        // the clip's sound from its 0.9 s (the line before it left out), from 1.7 s; its first crack at 2.4 s the first blow
        // of the rush, its "도라라라…" over by 6.7 s, the last blow at 7 s, its boom at 8.62 s (measured in it) the rock closing round them
        assertEquals(BEAT_CUT+18,BEAT_SOUND);assertEquals(48,BEAT_RUSH_FIRST);assertEquals(134,BEAT_RUSH_LAST);
        assertEquals(140,BEAT_FINAL);assertEquals(8.62,BEAT_FUSED/20.0,.05,"the rock closing on the clip's boom");
        // its sound covers the cutscene from its start to past its boom, and is over by its end
        double sound=StarPlatinumRulesTest.seconds("crazy_diamond_beatdown");
        assertTrue(sound>(BEAT_FUSED-BEAT_SOUND)/20.0+.3,"the clip's sound goes on past its boom: "+sound);
        assertTrue(sound<(BEAT_END-BEAT_SOUND)/20.0+1,"and is over by the cutscene's end: "+sound);
        // the rush's blows all before the last: one every two ticks through the clip's "도라라라…"
        assertEquals(44,BEAT_RUSH_HITS);assertEquals(2,BEAT_RUSH_EVERY);assertTrue(BEAT_RUSH_LAST<BEAT_FINAL-4);
        // the rock closes round them a second before it is over, and holds them four seconds past its end (the user's 4 s)
        assertTrue(BEAT_END-BEAT_FUSED>=20,"a second in the rock before its end");
        assertEquals(80,ROCK_HOLD);assertEquals(1000+BEAT_END+80,rockUntil(1000));
        // slammed back against the rock behind them: pinned a little behind where they were knocked, the rock's middle behind that
        assertTrue(BEAT_SLAM>.3&&BEAT_SLAM<1,"pinned "+BEAT_SLAM+" behind");assertTrue(BEAT_WALL>BEAT_SLAM&&BEAT_WALL<2,"its rock's middle "+BEAT_WALL+" behind them");
        // nudged off its place by more than ROCK_SLIP, the rock lets them go
        assertTrue(ROCK_SLIP>.3&&ROCK_SLIP<1.5);
    }
    @Test void theBeatdownDealsBetweenGoldExperiencesAndStarPlatinumsAllInItsBlows(){
        float sum=0;int blows=0;
        for(long age=0;age<=BEAT_END;age++){float s=beatShare(age);if(s>0){blows++;sum+=s;}}
        assertEquals(1,sum,1e-5,"all its damage in its blows");assertEquals(BEAT_RUSH_HITS+1,blows);
        assertEquals(BEAT_FINAL_SHARE,beatShare(BEAT_FINAL),1e-6,"its last blow the most");
        for(float health:new float[]{400,300,150,40,1}){
            float d=beatdownDamage(health,400);
            assertTrue(d>GoldExperienceRules.beatdownDamage(health,400)&&d<StarPlatinumRules.beatdownDamage(health,400),"at "+health+": "+d);
        }
        assertEquals(55,beatdownDamage(400,400),1e-4);assertTrue(beatdownDamage(1,400)>109);
        // its cooldown between theirs, from its end
        assertTrue(BEAT_COOLDOWN>StarPlatinumRules.BEATDOWN_COOLDOWN&&BEAT_COOLDOWN<GoldExperienceRules.BEAT_COOLDOWN);
        assertEquals(5000+BEAT_COOLDOWN,beatReady(5000));
        // held a little past where they stood, never too near or too far
        assertEquals(3.4,beatHold(3),1e-9);assertEquals(BEAT_HOLD_MIN,beatHold(.5),1e-9);assertEquals(BEAT_HOLD_MAX,beatHold(9),1e-9);
    }
    // ---- H, break and restore (2.182.0: "1번으로 해줘", "합 30 · 반경 6 · 45초", "가드로 막힘", "같은 공격";
    //      2.183.0, the Full-Grown Fallingstar Beast's Reverse Gravity: "원작처럼 약 3초 붙잡음", "맞는 범위도 넓힘 (약 10블록)";
    //      2.186.0: "범위를 대폭 줄이고", "5블록") ----
    @Test void theBreakLiftsWhomItReachesHangsThemAboutThreeSecondsAndTheMendingSlamsThemDown(){
        // its fists land, the ground is mended, whom it lifted strike the ground, it ends: in that order
        int[] order={0,BREAK_AT,BREAK_AT+LIFT_TICKS,RESTORE_AT,SLAM_AT,BREAK_LENGTH};
        for(int i=1;i<order.length;i++)assertTrue(order[i-1]<order[i],"step "+i);
        assertEquals(RESTORE_AT,BREAK_AT+RESTORE_AFTER);assertEquals(SLAM_AT,RESTORE_AT+SLAM_LAG);
        // "about three seconds" held up: from the blow to the mending 2.9 s, of it hanging (risen) 2.4 s
        assertEquals(2.9,RESTORE_AFTER/20.0,1e-9);assertTrue((RESTORE_AFTER-LIFT_TICKS)/20.0>=2.3);
        // its user held where they stand from the press until the slam; it ends 4 s in
        assertEquals(SLAM_AT,HOLD);assertEquals(80,BREAK_LENGTH);
        // the user's numbers: 30 in all (18 the blow, 12 the slam), radius 5 (2.186.0: "범위를 대폭 줄이고", "5블록"), 45 s from its end
        assertEquals(18,BREAK_DAMAGE,1e-6);assertEquals(12,SLAM_DAMAGE,1e-6);assertEquals(30,BREAK_TOTAL,1e-6);
        assertEquals(5,BREAK_RADIUS,1e-9);assertEquals(900,BREAK_COOLDOWN);assertEquals(45*20,BREAK_COOLDOWN);
        assertEquals(1000+80+900,breakReady(1000+BREAK_LENGTH));
        // where the ground breaks: 1.7 in front of its user (the game's yaw: 0 faces south, +z; 90 west, -x)
        double[] c=breakCenter(10,64,20,0);assertArrayEquals(new double[]{10,64,21.7},c,1e-9);
        c=breakCenter(10,64,20,90);assertArrayEquals(new double[]{8.3,64,20},c,1e-9);
        c=breakCenter(10,64,20,180);assertArrayEquals(new double[]{10,64,18.3},c,1e-9);
        // its reach: within 5 of it by their near side, from 1.5 under its ground to 3 over it
        assertTrue(breakArea(4.9,0,0,0));assertTrue(breakArea(5.2,0,0,.3));assertFalse(breakArea(5.4,0,0,.3));
        assertTrue(breakArea(3.5,0,3.7,.3),"5.09 off flat, their near side 4.79");assertFalse(breakArea(3.9,0,3.9,.3),"5.52 off, their near side 5.22");
        // (2.183.0's 10 and 2.182.0's 6 are out of it now)
        assertFalse(breakArea(6.5,0,0,.3));assertFalse(breakArea(9.9,0,0,.3));
        assertTrue(breakArea(0,-1.5,0,.3));assertFalse(breakArea(0,-1.6,0,.3));
        assertTrue(breakArea(0,3,0,.3));assertFalse(breakArea(0,3.1,0,.3));
        // the mending reaches farther than the blow (whom it lifted drift a little) and spares them the fall long enough
        assertTrue(SLAM_REACH>BREAK_RADIUS);assertTrue(SPARED>=BREAK_LENGTH);
        // a moment's stagger on the ground after the slam, no more; held by a stagger renewed before it runs out
        assertTrue(SLAM_STAGGER>0&&SLAM_STAGGER<=10);assertTrue(HELD_EVERY<HELD_FOR);
    }
    @Test void eachHangsAtItsOwnHeightAsMuchAsTheSpaceOverItLets(){
        double lo=9,hi=0;java.util.Set<Long> seen=new java.util.HashSet<>();
        for(int e=0;e<400;e++){
            double h=liftTop(e,99);lo=Math.min(lo,h);hi=Math.max(hi,h);seen.add(Math.round(h*100));
            assertTrue(h>=FLOAT-FLOAT_SPREAD-1e-9&&h<=FLOAT+FLOAT_SPREAD+1e-9,"entity "+e+": "+h);
            // the same on the server and every client
            assertEquals(h,liftTop(e,99),0);
        }
        assertTrue(hi-lo>.6,"spread out: "+lo+".."+hi);assertTrue(seen.size()>40,"no two alike, mostly");
        // under a low ceiling only as high as leaves room to drift and bob; under none, not at all
        for(int e=0;e<50;e++){
            assertEquals(Math.min(liftTop(e,99),2-DRIFT-BOB),liftTop(e,2),1e-9);
            assertEquals(0,liftTop(e,DRIFT+BOB),1e-9);assertEquals(0,liftTop(e,0),1e-9);
        }
        assertTrue(ROOM>=FLOAT+FLOAT_SPREAD+DRIFT+BOB);
        for(long s=-5;s<500;s++){double u=unit(s);assertTrue(u>=0&&u<1);}
    }
    @Test void theLiftRisesFastThenHangsDriftingAndBobbingWithoutAJump(){
        for(int e:new int[]{0,7,123,98765}){
            double top=liftTop(e,99);
            assertEquals(0,lifted(0,top,e),1e-12);assertEquals(0,lifted(-3,top,e),1e-12);
            // rising: fast at first, slowing to a stop at its top
            assertEquals(top,lifted(LIFT_TICKS,top,e),1e-9);
            double half=lifted(LIFT_TICKS/2.0,top,e);assertTrue(half>.8*top,"most of the way up halfway: "+half);
            double prev=0;
            for(double t=1/3.0;t<=LIFT_TICKS;t+=1/3.0){double h=lifted(t,top,e);assertTrue(h>=prev-1e-9,"rising at "+t);prev=h;}
            // hanging: within the drift and bob of its top, never under the ground, and no jump in a 60 fps frame
            double last=lifted(0,top,e);
            for(double t=0;t<=RESTORE_AFTER+5;t+=1/3.0){
                double h=lifted(t,top,e);
                assertTrue(h>=0,"under the ground at "+t);
                if(t>=LIFT_TICKS)assertTrue(h>=top-BOB-1e-9&&h<=top+DRIFT+BOB+1e-9,"hanging off its height at "+t+": "+h);
                assertTrue(Math.abs(h-last)<(t<=LIFT_TICKS+.5?.5:.05),"a jump at "+t+": "+(h-last));
                last=h;
            }
        }
        // none lifted with no room
        assertEquals(0,lifted(20,0,3),1e-12);
    }
    @Test void theSlamBringsTheHighestDownWithinItsLag(){
        // from as high as anyone hangs, they strike the ground as the pieces come home (within the slam's lag)
        double highest=FLOAT+FLOAT_SPREAD+DRIFT+BOB;
        int fall=slamFall(highest);
        assertTrue(fall>=1&&fall<=SLAM_LAG,"they fall "+fall+" ticks");
        for(int e=0;e<200;e++){double h=lifted(RESTORE_AFTER,liftTop(e,99),e);assertTrue(slamFall(h)<=SLAM_LAG,"entity "+e+" from "+h);}
        // and from a jump over that, not much later
        assertTrue(slamFall(highest+3)<=4);
    }
}
