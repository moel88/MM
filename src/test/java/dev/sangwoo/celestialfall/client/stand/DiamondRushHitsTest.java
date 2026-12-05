package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.combat.MotionPose;
import dev.sangwoo.celestialfall.stand.CrazyDiamondRules;
import dev.sangwoo.celestialfall.stand.RushKinds;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.stand.CrazyDiamondStance.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * How Crazy Diamond's rush lands (2.170.1, "러쉬 타격감이 없는듯"): each fist snapping out and stopping dead as it lands,
 * held there, every few fists a heavy one; whom it lands on jolted by each as it lands (and only from when this client
 * knows of them, so nothing jumps in late), a heavy fist harder and white an instant, a guard taking less; its arms
 * driving in as they land; all smooth at 60 fps.
 */
class DiamondRushHitsTest {
    static final float FRAME=1/60f;
    static float clock(float t){return DiamondRushTest.clock(t);}
    static StandRush.Rush rush(int seed){var r=new StandRush.Rush(0,0,0,seed);r.kind=RushKinds.DIAMOND;return r;}
    static final int[] SEEDS={11,7,3,5,19,23,29,31,1234567};

    @Test void everyFewFistsOneLandsHard(){
        for(int seed:SEEDS){
            List<Integer> heavy=new ArrayList<>();
            for(int k=0;k<60;k++)if(DiamondRushHits.heavy(k,seed))heavy.add(k);
            assertEquals(DiamondRushHits.FIRST_HEAVY,heavy.get(0),"the first heavy fist (seed "+seed+")");
            for(int i=1;i<heavy.size();i++){
                int gap=heavy.get(i)-heavy.get(i-1);
                assertTrue(gap>=DiamondRushHits.FEW&&gap<DiamondRushHits.FEW+DiamondRushHits.SPREAD,"fists between heavy ones: "+gap+" (seed "+seed+")");
            }
            // the same everywhere: asked again, the same answer
            for(int k=0;k<60;k++)assertEquals(heavy.contains(k),DiamondRushHits.heavy(k,seed));
        }
    }
    @Test void eachFistLandsWithinItsTimeAndNoneAfterTheRushEnds(){
        int seed=11;float last=-1;
        for(int k=0;k<60;k++){
            float at=DiamondRushHits.lands(k,seed);
            assertTrue(at>last,"in order");last=at;
            assertTrue(at>k*DiamondRush.HALF&&at<(k+1)*DiamondRush.HALF,"within its own time");
        }
        var r=rush(seed);
        for(float t=0;t<5;t+=.013f){
            int n=DiamondRushHits.landed(r,t),count=0;
            for(int k=0;k<80;k++)if(DiamondRushHits.lands(k,seed)<=Math.min(t,r.ends()))count++;
            assertEquals(count,n,"landed by "+t);
        }
        // let go: a fist under way never lands
        r.ended=.5f;
        int n=DiamondRushHits.landed(r,3);
        assertTrue(DiamondRushHits.lands(n-1,seed)<=.5f&&DiamondRushHits.lands(n,seed)>.5f);
        assertEquals(CrazyDiamondRules.RUSH_LENGTH/20f,rush(seed).ends(),1e-6);
    }
    @Test void eachFistSnapsOutFasterAndFasterStopsDeadAsItLandsAndIsHeld(){
        int seed=7;float[] w=new float[NAMES.size()];
        for(int k=1;k<30;k++){
            int stance=DiamondRush.fist(k,seed);float at=DiamondRushHits.lands(k,seed),next=(k+1)*DiamondRush.HALF;
            // held at full stretch from its landing to the end of its time (its hit-stop)
            for(float t=at+1e-4f;t<next-1e-4f;t+=.002f){java.util.Arrays.fill(w,0);DiamondRush.barrage(t,seed,w,1);assertEquals(1,w[stance],1e-5,"fist "+k+" held at "+t);}
            // a little before, not yet there
            java.util.Arrays.fill(w,0);DiamondRush.barrage(at-.01f,seed,w,1);assertTrue(w[stance]<.97f,"fist "+k+" still on its way");
            // faster and faster: the last stretch before it lands covers more than any before it
            float impact=DiamondRushHits.impact(k,seed),step=.05f,prev=-1;
            for(float f=step;f<=impact+1e-6f;f+=step){
                float d=DiamondRushHits.out(f,impact)-DiamondRushHits.out(f-step,impact);
                assertTrue(d>prev-1e-6f,"quicker and quicker ("+k+", "+f+")");prev=d;
            }
        }
        assertEquals(0,DiamondRushHits.out(0,.7f),0);assertEquals(1,DiamondRushHits.out(.7f,.7f),1e-6);assertEquals(1,DiamondRushHits.out(.9f,.7f),0);
        // a heavy fist lands sooner in its time and is held longer
        assertTrue(DiamondRushHits.HEAVY_IMPACT<DiamondRushHits.IMPACT);
    }
    @Test void itsArmsDriveInAsTheirFistsLandAndComeBack(){
        int seed=11;var r=rush(seed);float end=r.ends(),prev=0,prevR=0,most=0;
        for(float t=0;t<end;t+=FRAME/4){
            float l=DiamondRushHits.drive(0,t,seed,end),rr=DiamondRushHits.drive(1,t,seed,end);
            assertTrue(l>=0&&l<=DiamondRushHits.HEAVY_DRIVE+1e-4&&rr>=0&&rr<=DiamondRushHits.HEAVY_DRIVE+1e-4,"at "+t);
            assertTrue(Math.abs(l-prev)<.03&&Math.abs(rr-prevR)<.03,"no jump at "+t);
            prev=l;prevR=rr;most=Math.max(most,Math.max(l,rr));
        }
        assertTrue(most>DiamondRushHits.DRIVE*.8f);
        // nothing before its first fist lands, and only the arm whose fist it is
        float first=DiamondRushHits.lands(0,seed);
        assertEquals(0,DiamondRushHits.drive(0,first-.001f,seed,end),1e-6);
        assertTrue(DiamondRushHits.drive(0,first+.03f,seed,end)>DiamondRushHits.DRIVE*.6f,"the left arm drives in as the first (left) fist lands");
        assertEquals(0,DiamondRushHits.drive(1,first+.03f,seed,end),1e-6,"not the right");
    }

    /** Runs a rush on one it lands on from its start, the server's word of its blows coming every 2.1 ticks (as it strikes them); returns the knock at each frame. */
    static List<DiamondRushHits.Knock> run(StandRush.Rush r,DiamondRushHits.Victim v,float until,float silentFrom,float silentTo){
        var out=new ArrayList<DiamondRushHits.Knock>();
        long lastTick=-1;
        for(float t=0;t<=until;t+=FRAME){
            float delta=clock(t);long tick=StandRush.ticks;
            if(tick!=lastTick){
                lastTick=tick;
                // a blow heard on every one of its ticks (as near as a 20 Hz world gets), save for a silence
                float now=r.age(0);
                if(now<=r.ends()&&(now<silentFrom||now>=silentTo)&&CrazyDiamondRules.rushBlow(tick))DiamondRushHits.heard(r,new int[]{v.id},new boolean[]{v.guarded});
            }
            DiamondRushHits.update(r,r.age(delta));
            out.add(DiamondRushHits.knock(r,v,r.age(delta),0));
        }
        return out;
    }
    @Test void whomItLandsOnIsJoltedByEveryFistAsItLandsWithoutAJump(){
        for(int seed:new int[]{11,7}){
            var r=rush(seed);clock(0);
            var v=new DiamondRushHits.Victim(42,0);r.victims.put(42,v);
            var knocks=run(r,v,r.ends()+.6f,9,9);
            DiamondRushHits.Knock prev=null;double most=0;
            for(int i=0;i<knocks.size();i++){
                var k=knocks.get(i);float t=i*FRAME;
                assertTrue(k.back()>=-1e-9&&k.back()<.4,"knocked back, not forward or far, at "+t+": "+k.back());
                if(prev!=null){
                    assertTrue(Math.abs(k.back()-prev.back())<.16,"no jump back at "+t+": "+prev.back()+" to "+k.back());
                    assertTrue(Math.abs(k.lean()-prev.lean())<22&&Math.abs(k.spin()-prev.spin())<22&&Math.abs(k.roll()-prev.roll())<22,"no jump in its turn at "+t);
                }
                prev=k;most=Math.max(most,k.back());
            }
            assertTrue(most>.07,"it is knocked visibly: "+most);
            // still again once the rush is over
            var after=knocks.get(knocks.size()-1);assertEquals(0,after.back(),1e-3);assertEquals(0,after.lean(),.05);
            // every fist that lands jolts it: just after each its knock is up on just before
            for(int k=1;k<45;k++){
                float at=DiamondRushHits.lands(k,seed);if(at>r.ends())break;
                var before=DiamondRushHits.knock(r,v,at-.006f,0);var then=DiamondRushHits.knock(r,v,at+.02f,0);
                assertTrue(then.back()>before.back()+.02,"fist "+k+" knocks it back as it lands: "+before.back()+" to "+then.back());
            }
        }
    }
    @Test void aHeavyFistJoltsHarderAndFlashesAGuardTakesLess(){
        int seed=11;var r=rush(seed);clock(0);
        var v=new DiamondRushHits.Victim(1,0);r.victims.put(1,v);
        run(r,v,r.ends(),9,9);
        // the jolt of a fist alone: its own kick, by whether it is heavy
        int heavy=-1,plain=-1;
        // (an ordinary one well after a heavy one: the heavy one's flash gone by then)
        for(int k=DiamondRushHits.FIRST_HEAVY;k<40;k++){if(DiamondRushHits.heavy(k,seed)&&heavy<0)heavy=k;if(plain<0&&!DiamondRushHits.heavy(k,seed)&&!DiamondRushHits.heavy(k-1,seed)&&!DiamondRushHits.heavy(k-2,seed)&&k>DiamondRushHits.FIRST_HEAVY)plain=k;}
        float jh=DiamondRushHits.jolt(r,v,heavy,DiamondRushHits.lands(heavy,seed)+.02f),jp=DiamondRushHits.jolt(r,v,plain,DiamondRushHits.lands(plain,seed)+.02f);
        assertTrue(jh>jp*1.6f,"heavy "+jh+", ordinary "+jp);
        // white an instant at a heavy fist, not at an ordinary one
        assertTrue(DiamondRushHits.flash(r,v,DiamondRushHits.lands(heavy,seed)+.01f)>.5f);
        assertEquals(0,DiamondRushHits.flash(r,v,DiamondRushHits.lands(plain,seed)+.01f),.02f,"no flash at an ordinary fist");
        for(float t=0;t<r.ends();t+=.01f)assertTrue(DiamondRushHits.flash(r,v,t)<=1);
        // drawn instead of the red of being hurt only while it shows white: in at the fist, gone a tenth of a second on
        float at=DiamondRushHits.lands(heavy,seed);
        assertTrue(DiamondRushHits.flash(r,v,at+.02f)>DiamondRushHits.FLASH_SHOWS,"white as it lands");
        float shown=0;for(float t=at-.02f;t<at+.3f;t+=.001f)if(DiamondRushHits.flash(r,v,t)>DiamondRushHits.FLASH_SHOWS)shown+=.001f;
        assertTrue(shown>.04f&&shown<.1f,"white for "+shown+" s, then red again");
        // a guard: a third of the jolt, no flash
        var g=rush(seed);clock(0);var gv=new DiamondRushHits.Victim(2,0);gv.guarded=true;g.victims.put(2,gv);
        run(g,gv,g.ends(),9,9);
        float jg=DiamondRushHits.jolt(g,gv,plain,DiamondRushHits.lands(plain,seed)+.02f);
        assertEquals(jp*DiamondRushHits.GUARDED,jg,1e-4,"a guard takes most of it");
        assertEquals(0,DiamondRushHits.flash(g,gv,DiamondRushHits.lands(heavy,seed)+.01f),1e-6);
    }
    @Test void oneItComesToHaveLateIsJoltedFromThenNothingJumpsIn(){
        int seed=7;var r=rush(seed);
        // known of only at 1.0 s (the word of its first blow on them came then): the fists before do nothing to them
        float joined=1.0f;clock(joined);
        var v=new DiamondRushHits.Victim(9,r.age(0));r.victims.put(9,v);
        var prev=DiamondRushHits.knock(r,v,joined,0);
        assertEquals(0,prev.back(),1e-9,"nothing at once");
        boolean rose=false;
        for(float t=joined;t<joined+.5f;t+=FRAME){
            clock(t);v.last=r.age(0);DiamondRushHits.update(r,t);
            var k=DiamondRushHits.knock(r,v,t,0);
            assertTrue(Math.abs(k.back()-prev.back())<.16,"no jump at "+t);
            rose|=k.back()>.05;prev=k;
        }
        assertTrue(rose,"jolted from the next fist on");
        for(int k=0;k<40;k++)if(DiamondRushHits.lands(k,seed)<joined)assertFalse(v.struck(k),"fist "+k+" landed before they were known of");
        // a silence in the server's word (a lag): the fists in it stay as they were when they landed, the word coming again
        var s=rush(seed);clock(0);var sv=new DiamondRushHits.Victim(3,0);s.victims.put(3,sv);
        var knocks=run(s,sv,s.ends(),1.0f,2.0f);
        for(int k=0;k<50;k++){
            float at=DiamondRushHits.lands(k,seed);if(at>s.ends())break;
            if(at>1.0f+DiamondRushHits.KEEP+.11f&&at<2.0f)assertFalse(sv.struck(k),"fist "+k+" in the silence");
            if(at>2.06f)assertTrue(sv.struck(k),"fist "+k+" after it");
        }
        for(int i=1;i<knocks.size();i++)assertTrue(Math.abs(knocks.get(i).back()-knocks.get(i-1).back())<.16,"no jump as the word comes again ("+i*FRAME+")");
    }
    @Test void theirLimbsAreFlungAndTheHeadSnapsByWhereEachFistLands(){
        int seed=19;var r=rush(seed);clock(0);
        var v=new DiamondRushHits.Victim(5,0);r.victims.put(5,v);
        run(r,v,r.ends(),9,9);
        // nothing before the first fist lands
        var p=DiamondRushHits.limbs(r,v,DiamondRushHits.lands(0,seed)-.02f,new MotionPose());
        for(var j:p.joint)for(float a:j)assertEquals(0,a,1e-6);
        // a fist to the face turns the head away from the side it comes in on
        for(int k=2;k<40;k++){
            int h=DiamondRushHits.height(DiamondRush.fist(k,seed));if(h!=1)continue;
            float at=DiamondRushHits.lands(k,seed);
            var before=DiamondRushHits.limbs(r,v,at-.005f,new MotionPose());var then=DiamondRushHits.limbs(r,v,at+.025f,new MotionPose());
            float turned=then.joint[MotionPose.HEAD][1]-before.joint[MotionPose.HEAD][1];
            assertTrue(turned*DiamondRushHits.side(k)>4,"fist "+k+" to the face turns it "+turned);
            assertTrue(then.joint[MotionPose.HEAD][0]<before.joint[MotionPose.HEAD][0],"and snaps it back");
            break;
        }
        // all within a few tens of degrees, and smooth at 60 fps
        MotionPose prev=null;
        for(float t=0;t<r.ends()+.4f;t+=FRAME){
            var q=DiamondRushHits.limbs(r,v,t,new MotionPose());
            for(var j:q.joint)for(float a:j)assertTrue(Math.abs(a)<60,"at "+t);
            if(prev!=null)for(int i=0;i<6;i++)for(int c=0;c<3;c++)assertTrue(Math.abs(q.joint[i][c]-prev.joint[i][c])<30,"joint "+i+" jumps at "+t);
            prev=q;
        }
    }
    @Test void theCameraShakeComesInOverAFrameOrTwoAndDiesAway(){
        float at=1;
        assertEquals(0,DiamondRushHits.bump(at-.03f,at,.05f),0);
        assertTrue(DiamondRushHits.bump(at+.015f,at,.05f)>.99f);
        assertTrue(DiamondRushHits.bump(at+.2f,at,.05f)<.05f);
        float prev=0;for(float t=at-.05f;t<at+.3f;t+=FRAME){float b=DiamondRushHits.bump(t,at,.05f);assertTrue(Math.abs(b-prev)<.8f);prev=b;}
        assertTrue(DiamondRushHits.HEAVY_SHAKE>DiamondRushHits.SHAKE*2,"a heavy fist shakes it harder");
        assertTrue(DiamondRushHits.SHAKE<.35f,"an ordinary fist little (twelve a second)");
    }
}
