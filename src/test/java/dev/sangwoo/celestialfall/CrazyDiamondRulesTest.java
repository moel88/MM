package dev.sangwoo.celestialfall;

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
}
