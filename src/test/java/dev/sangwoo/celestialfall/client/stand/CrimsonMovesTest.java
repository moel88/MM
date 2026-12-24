package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.stand.KingCrimsonLook;
import dev.sangwoo.celestialfall.stand.KingCrimsonRules;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.client.stand.CrimsonMoves.*;
import static dev.sangwoo.celestialfall.stand.KingCrimsonStance.*;
import static org.junit.jupiter.api.Assertions.*;

/** (2.235.0) King Crimson's body through its R (CrimsonMoves): on the server's times, from rest and back to rest, no jump at 60 fps, its fist fastest as it goes through them, and where on its arm they are. */
class CrimsonMovesTest {
    private static final float FRAME=1/60f;
    private static final String[] SKILLS={"the punch","the time erased","its arm through them","its blow into a back","its heavy blows","the last of them, its time gone","foreseeing a blow","its hand brought down on their neck",
        "the back of its left fist","its right fist","its left hand across them","its right hand down through them"};
    /** Whether one of the heavy blows is on its way in, or just in, {@code u} seconds in. */
    private static boolean heavyBlow(float u){for(int k=0;k<KingCrimsonRules.HEAVY_CUT;k++)if(u>lands(k)-.14f&&u<lands(k)+.12f)return true;return false;}
    /** (2.244.0) Whether a blow of its basic attack is on its way ({@code early} seconds before it goes to {@code late} after it is through them); the first two's whole quick winding up too. */
    private static boolean comboBlow(int s,float u,float early,float late){
        int c=s-COMBO;return c>=0&&c<4&&(u>M1_HITS[c]-M1_GOES[c]-early&&u<M1_HITS[c]+M1_THRU[c]+late||c<2&&u<M1_HITS[c]);
    }
    private static KingCrimsonLook at(int skill,float u){var l=new KingCrimsonLook();CrimsonPunch.take(l,skill,u,1);return l;}
    private static double far(float[] a,float[] b){return Math.sqrt((a[0]-b[0])*(a[0]-b[0])+(a[1]-b[1])*(a[1]-b[1])+(a[2]-b[2])*(a[2]-b[2]));}

    @Test void itsTimesAreTheServers(){
        assertEquals(KingCrimsonRules.PUNCH_CONTACT/20f,MEETS,0);assertEquals(KingCrimsonRules.PUNCH_LENGTH/20f,HOME,0);
        assertTrue(0<WOUND&&WOUND<GOES&&GOES<MEETS&&MEETS<THRU&&THRU<LEAVES&&LEAVES<TORN&&TORN<HOME);
        // it strikes no longer than an eighth of a second or so after it was still, and its arm is in them until after they fly off it
        assertTrue(MEETS-GOES<=.15f);assertTrue(LEAVES>=MEETS+KingCrimsonRules.PUNCH_THROWS/20f-1e-6);
        assertEquals(KingCrimsonRules.STAB_AFTER/20f,STABS,0);assertEquals(3,OUT-STABS,1e-6,"the user's three seconds");
        assertEquals((KingCrimsonRules.STAB_AFTER+KingCrimsonRules.HELD_TICKS+KingCrimsonRules.RECOVERY)/20f,REST,1e-6);
        assertTrue(STABS<DEEPER&&DEEPER<OUT&&OUT<TORN_OUT&&TORN_OUT<REST);
        assertTrue(GATHERED<OPEN&&OPEN<KingCrimsonRules.ERASE_JUMP/20f,"open as time jumps");
        // (2.244.0) the basic attack's blows land on the server's ticks, each begun no sooner than the one before it has landed, and is home well after the next may begin
        for(int c=0;c<4;c++){
            assertEquals(KingCrimsonRules.M1_CONTACT[c+1]/20f,M1_HITS[c],0);assertEquals(M1_HOME[c],LENGTHS[COMBO+c],0);
            assertTrue(M1_HITS[c]+M1_THRU[c]<M1_STAYS[c]&&M1_STAYS[c]<M1_HOME[c]);
            if(c<3){assertTrue(KingCrimsonRules.M1_STEP[c+1]/20f>=M1_HITS[c]+M1_THRU[c],"through them before the next begins");assertTrue(M1_STAYS[c]>=KingCrimsonRules.M1_STEP[c+1]/20f,"still there as the next begins");}
        }
        for(int s=0;s<LENGTHS.length;s++)assertTrue(track(s).end()<=LENGTHS[s]+.03,SKILLS[s]+" is home at "+track(s).end());
    }
    /**
     * PUNCH and ERASE begin and end as it floats at rest, IMPALE ends so. (IMPALE begins wound up: time has jumped; HEAVY ends
     * wound up for its last blow, and HEAVY_CUT begins at the end of that: let go of before it, it goes home from wherever it
     * is. (2.242.0) COUNTER waits with its fist at its brow, and (2.243.0) COUNTER_CHOP begins so: time has jumped. (2.244.0)
     * COMBO's first begins at rest, the others where the one before left it.)
     */
    @Test void itGoesFromRestAndBackToRest(){
        var poses=new KingCrimsonPoses();
        for(int s=0;s<LENGTHS.length;s++)for(var b:CrimsonRig.BONES){
            float[] still=new float[6],p=new float[6];poses.pose(b.name(),new KingCrimsonLook(),6.5,still);
            for(float u:s==IMPALE||s==HEAVY_CUT||s==COUNTER_CHOP||s>COMBO?new float[]{LENGTHS[s]}:s==HEAVY||s==COUNTER?new float[]{0}:new float[]{0,LENGTHS[s]}){
                poses.pose(b.name(),at(s,u),6.5,p);
                assertTrue(GoldRushTest.turn(p,still)<2,SKILLS[s]+" at "+u+": "+b.name()+" "+GoldRushTest.turn(p,still)+" degrees off");
                for(int k=3;k<6;k++)assertEquals(still[k],p[k],.5,SKILLS[s]+" at "+u+": "+b.name());
            }
        }
    }
    /** A frame's turn is a little one but in the blows, and no more there than in the other stands' blows. */
    @Test void itsBonesTurnWithoutAJump(){
        var poses=new KingCrimsonPoses();
        for(int s=0;s<LENGTHS.length;s++)for(var b:CrimsonRig.BONES){
            float[] last=null;
            for(float u=0;u<=LENGTHS[s]+.1f;u+=FRAME){
                float[] p=new float[6];poses.pose(b.name(),at(s,u),u,p);
                boolean blow=s==PUNCH&&u>GOES-.03f&&u<TORN+.06f||s==IMPALE&&(u<STABS+.1f||Math.abs(u-DEEPER)<.12f||u>OUT-.03f&&u<TORN_OUT+.08f)
                    ||s==BACKSTAB&&(Math.abs(u-STABS)<.14f||Math.abs(u-DEEPER)<.12f||u>OUT-.03f&&u<TORN_OUT+.08f)||s==HEAVY&&heavyBlow(u)||s==COUNTER_CHOP&&Math.abs(u-CHOPS)<.13f||comboBlow(s,u,.03f,.05f);
                if(last!=null){
                    double t=GoldRushTest.turn(last,p);
                    assertTrue(t<(blow?48:s>=COMBO?18:15),SKILLS[s]+": "+b.name()+" turns "+t+" degrees in a frame at "+u);
                    for(int k=3;k<6;k++)assertTrue(Math.abs(p[k]-last[k])<(blow?4.5:1),SKILLS[s]+": "+b.name()+" goes "+(p[k]-last[k])+" units in a frame at "+u);
                }
                last=p;
            }
        }
    }
    /** Its fist is fastest just as it goes through them: still before, still in them after. */
    @Test void itsFistIsFastestAsItGoesThroughThem(){
        float[][] when={{PUNCH,GOES,THRU+.02f},{IMPALE,STABS-.11f,STABS+.03f},{BACKSTAB,STABS-.11f,STABS+.03f}};
        for(float[] w:when){
            int s=(int)w[0];double most=0;float at=0;
            for(float u=0;u<=(s==PUNCH?LEAVES:STABS+1);u+=FRAME){double d=far(along(s,u,false),along(s,u+FRAME,false));if(d>most){most=d;at=u;}}
            assertTrue(at>=w[1]&&at<=w[2],SKILLS[s]+": fastest at "+at);assertTrue(most>.14,SKILLS[s]+": "+most+" blocks in a frame");
        }
        // held in them it hardly moves
        for(int s:new int[]{IMPALE,BACKSTAB})for(float u=STABS+(s==IMPALE?.3f:.8f);u<DEEPER-.1f;u+=FRAME)assertTrue(far(along(s,u,false),along(s,u+FRAME,false))<.01,SKILLS[s]+" at "+u);
        // and the arm comes out as fast as a blow goes in
        for(int s:new int[]{IMPALE,BACKSTAB}){
            double out=0;for(float u=OUT-.02f;u<TORN_OUT;u+=FRAME)out=Math.max(out,far(along(s,u,false),along(s,u+FRAME,false)));
            assertTrue(out>.1,SKILLS[s]+": torn out "+out+" blocks in a frame");
        }
    }
    /** Where the middle of whom it goes through is on its arm: between its fist, all of it out in front of them, and its shoulder; as its body is drawn it is the same place. */
    @Test void itsForearmIsWhatIsInThem(){
        for(int stance:new int[]{THROUGH,HELD,DEEP}){
            float[] f=knuckles(stance),s=shoulder(stance),m=through(stance);
            double arm=far(f,s);assertTrue(arm>.5,"its arm is out: "+arm);
            assertEquals(BEYOND,far(f,m),1e-4);assertEquals(arm-BEYOND,far(m,s),1e-4,"on the way to its shoulder");
            assertTrue(f[0]>s[0]+.4,stanceName(stance)+": ahead of it: "+f[0]+" from "+s[0]);
            // a body is a quarter of a block thick: its fist (an eighth) is all out of them
            assertTrue(BEYOND>.125+.1);
        }
        // the places the tool wrote are where the rig has them
        var rig=new CrimsonRig();
        for(int stance:new int[]{COIL,THRUST,THROUGH,RIP,HELD,DEEP,DIVE,BORNE,BORNE_DEEP}){
            var look=new KingCrimsonLook();look.only(stance);
            var hand=rig.pose(look,0).point("right_hand",-5.75,12.5,0);
            float[] f=knuckles(stance);
            double d=Math.sqrt(Math.pow(-hand.z/16-f[0],2)+Math.pow(-hand.x/16-f[1],2)+Math.pow(hand.y/16-f[2],2));
            assertTrue(d<.22,stanceName(stance)+": its hand is "+d+" blocks from where its knuckles are said to be");
        }
    }
    /** (2.241.0) Where its fists and shoulders truly go is where its body as it is drawn has them; and in a stance it is wholly in, where the tool wrote they are. */
    @Test void itsArmsGoWhereItsBodyHasThem(){
        var rig=new CrimsonRig();
        for(int s=0;s<LENGTHS.length;s++)for(float u=0;u<LENGTHS[s];u+=.03f){
            rig.pose(at(s,u),u);
            for(boolean left:new boolean[]{false,true})for(boolean shoulder:new boolean[]{false,true}){
                var p=shoulder?rig.point(left?"left_arm":"right_arm",left?6:-6,22,0):rig.point(left?"left_hand":"right_hand",left?5.75:-5.75,11.5,0);
                float[] now={-p.z/16,-p.x/16,p.y/16};
                double off=far(now,swung(s,u,shoulder,left));
                // (its breathing and its trembling are no part of the way)
                assertTrue(off<.09,SKILLS[s]+" at "+u+": its "+(left?"left ":"right ")+(shoulder?"shoulder":"fist")+" is "+off+" blocks off");
            }
        }
        assertTrue(far(swung(HEAVY_CUT,STAYS,false,false),knuckles(LAST_THROUGH))<.04);
        assertTrue(far(swung(PUNCH,0,false,true),left(IDLE))<.001);
    }
    private static String stanceName(int stance){return dev.sangwoo.celestialfall.stand.KingCrimsonStance.NAMES.get(stance);}
    /** It trembles only wound up, and strains only as it holds them up. */
    @Test void itTremblesWoundUpAndStrainsHoldingThem(){
        assertEquals(0,coiled(0),0);assertTrue(coiled(GOES-.04f)>.9f);assertEquals(0,coiled(GOES+.02f),1e-6);assertEquals(0,coiled(MEETS),0);
        assertEquals(0,strained(0),0);assertTrue(strained(STABS+.1f)>.8f);assertTrue(strained(DEEPER-.05f)<.45f);assertTrue(strained(DEEPER+.05f)>.8f,"harder again as it is driven in");assertEquals(0,strained(OUT+.01f),0);
        float last=0;for(float u=0;u<REST;u+=FRAME){float now=strained(u);assertTrue(now>=0&&now<=1.0001f&&Math.abs(now-last)<.75f);last=now;}
    }
    /** Seen from ahead its fists are never over its eyes, but as a blow goes by. */
    @Test void itsFistsNeverHideItsEyes(){
        var rig=new CrimsonRig();
        for(int s=0;s<LENGTHS.length;s++)for(float u=0;u<LENGTHS[s];u+=.05f){
            if(s==PUNCH&&u>GOES-.05f&&u<TORN+.1f||s==IMPALE&&(u<STABS||u>OUT-.05f&&u<TORN_OUT+.1f)||s==BACKSTAB&&(Math.abs(u-STABS)<.1f||u>OUT-.05f&&u<TORN_OUT+.1f)||s==HEAVY&&(heavyBlow(u)||heavyBlow(u-.2f))||s==COUNTER_CHOP&&Math.abs(u-CHOPS-.1f)<.24f||comboBlow(s,u,.03f,.06f))continue;
            rig.pose(at(s,u),u);
            for(double x:new double[]{-2.4,-1.1,1.1,2.4}){
                var eye=rig.point("head",x,27.4,-4.2);
                for(String side:new String[]{"right","left"})for(var p:rig.fist(side))
                    assertFalse(p.z<eye.z&&Math.abs(p.x-eye.x)<.5&&Math.abs(p.y-eye.y)<.5,SKILLS[s]+" at "+u+": its "+side+" fist over its eye");
            }
        }
    }
    /** Nor do they go into its head, nor does anything of it come down to the ground it floats over. */
    @Test void itsFistsStayOutOfItsHeadAndItOffTheGround(){
        var rig=new CrimsonRig();
        for(int s=0;s<LENGTHS.length;s++)for(float u=0;u<LENGTHS[s];u+=.05f){
            rig.pose(at(s,u),u);
            for(String side:new String[]{"right","left"}){double deep=rig.inHead(rig.fist(side));assertTrue(deep<.35,SKILLS[s]+" at "+u+": its "+side+" fist "+deep+" units into its head");}
            assertTrue(rig.lowest()>-2.5,SKILLS[s]+" at "+u+": "+rig.lowest());
        }
    }
}
