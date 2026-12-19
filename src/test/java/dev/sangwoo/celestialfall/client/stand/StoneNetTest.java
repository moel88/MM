package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.combat.MotionPose;
import dev.sangwoo.celestialfall.stand.StoneFreeLook;
import dev.sangwoo.celestialfall.stand.StoneFreeNet;
import dev.sangwoo.celestialfall.stand.StoneFreeRules;
import java.util.function.Consumer;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.client.stand.StoneNet.*;
import static dev.sangwoo.celestialfall.stand.StoneFreeStance.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Stone Free's H, the net drawn tight, as it is drawn (2.208.0; asked and answered: "합 30·반경 6·45초", "끌려오되 피해는
 * 막힘", "바닥의 거미줄", "소리 없이 먼저"): the stand and the web smooth at 60 fps however the cast goes (whom it caught
 * told at once or a round trip late, none caught, all it caught let go of first, stopped short at any moment, never
 * told); the web laid at knee height
 * round its user and drawn in on the server's beat; whom it caught wound round, dragged in on the server's own curve,
 * bound and squeezed, and let go of; the stand's arms flung out, hauled back, hauled hard on the squeeze.
 */
class StoneNetTest {
    static final float FRAME=1/60f;
    static Cast cast(){return new Cast(0,0,0,30,Vec3d.ZERO,9);}
    private static void caught(Cast c,float at,boolean guarded){
        c.tightAt=at;
        c.caught.add(new Victim(7,guarded,new Vec3d(4,0,1),new Vec3d(0,0,1.8),at,77));
    }
    /**
     * Runs a cast frame by frame from the stand at rest beside its user, the server's word coming as it would ({@code told}
     * is given the cast and the clock each frame before it is drawn); no bone, place, web or coil jumps; it ends at rest.
     */
    private void watch(Cast c,Consumer<Float> told,String what)throws Exception{
        var names=StoneFreeMotionTest.bones();var poses=new StoneFreePoses();var look=new StoneFreeLook();var shape=new GoldRush.Shape();
        float[] scratch=new float[NAMES.size()],q=new float[6];float[][] last=new float[names.size()][];
        float engage=0,drawn=0,web=1,hauled=0,wound=0,tight=0,loose=0,bound=0,dragged=0;boolean shown=false;
        float[] laid=new float[RINGS+1],flown=new float[SPOKES],settled=new float[SPOKES];
        for(float t=0;t<=6f;t+=FRAME){
            float delta=StoneRushTest.clock(t);
            if(told!=null)told.accept(t);
            look.only(IDLE);look.armL=look.armR=1;
            boolean on=pose(c,delta,look,shape,scratch);shown|=on;
            if(!on)shape.engage=0;
            float sum=0;for(float w:look.weights){assertTrue(w>=-1e-5,what+" at "+t);sum+=w;}
            assertEquals(1,sum,1e-4,"weights at "+t+" ("+what+")");
            for(int b=0;b<names.size();b++){
                poses.blend(names.get(b),look,t,q);
                if(last[b]!=null)assertTrue(DiamondRushTest.turn(last[b],q)<45,names.get(b)+" turns "+DiamondRushTest.turn(last[b],q)+" degrees in a frame at "+t+" ("+what+")");
                if(last[b]!=null)for(int i=3;i<6;i++)assertTrue(Math.abs(q[i]-last[b][i])<2.2f,names.get(b)+" moves "+(q[i]-last[b][i])+" units in a frame at "+t+" ("+what+")");
                last[b]=q.clone();
            }
            assertTrue(Math.abs(shape.engage-engage)<.25,"it jumps round at "+t+" ("+what+")");
            if(on&&shape.engage>.05f){assertEquals(OUT,shape.ahead,1e-6);assertEquals(SIDE,shape.side,1e-6);assertEquals(c.yaw,shape.yaw,1e-6,"facing the way its user faces");}
            float age=c.age(delta);assertEquals(t,age,2e-3,"the cast's clock");
            // the web: laid, drawn in, gone, each a little at a time
            float d=drawn(c,age),w=web(c,age),g=glow(c,age),h=hauled(c,age);
            for(float v:new float[]{d,w,g,h})assertTrue(v>=-1e-5&&v<=1+1e-4,what+" at "+t+": "+v);
            assertTrue(Math.abs(d-drawn)<.25,"the web jumps in at "+t+" ("+what+"): "+drawn+" to "+d);
            assertTrue(Math.abs(w-web)<.25,"the web jumps out of sight at "+t+" ("+what+"): "+web+" to "+w);
            assertTrue(Math.abs(h-hauled)<.25,"its haul jumps at "+t+" ("+what+"): "+hauled+" to "+h);
            for(int k=0;k<=RINGS;k++){float l=laid(k-1,age);assertTrue(Math.abs(l-laid[k])<.2f,"ring "+k+" jumps round at "+t);laid[k]=l;}
            for(int i=0;i<SPOKES;i++){
                float f=flown(c,i,age),s=settled(c,i,age);
                assertTrue(Math.abs(f-flown[i])<.25f,"spoke "+i+" jumps out at "+t+": "+flown[i]+" to "+f);
                assertTrue(Math.abs(s-settled[i])<.2f,"spoke "+i+" jumps onto the web at "+t);
                flown[i]=f;settled[i]=s;
            }
            // whom it caught: wound, drawn tight, dragged, held, let go of
            if(!c.caught.isEmpty()){
                var v=c.caught.get(0);
                float wo=wound(v,age),ti=tight(c,v,age),lo=loose(c,v,age),bo=bound(c,v,age),dr=dragged(v,age);
                for(float x:new float[]{wo,ti,lo,bo,dr})assertTrue(x>=-1e-5&&x<=1+1e-4,what+" at "+t+": "+x);
                assertTrue(Math.abs(wo-wound)<.2,"the coils jump round at "+t+" ("+what+")");
                assertTrue(Math.abs(ti-tight)<.35,"the coils jump tight at "+t+" ("+what+"): "+tight+" to "+ti);
                assertTrue(Math.abs(lo-loose)<.2,"the coils jump off at "+t+" ("+what+")");
                assertTrue(Math.abs(bo-bound)<.35,"the hold jumps at "+t+" ("+what+"): "+bound+" to "+bo);
                assertTrue(Math.abs(dr-dragged)<.3,"they jump along their way in at "+t+" ("+what+")");
                wound=wo;tight=ti;loose=lo;bound=bo;dragged=dr;
            }
            engage=shape.engage;drawn=d;web=w;hauled=h;
        }
        assertTrue(shown,what);
        assertEquals(0,engage,.02,"back at its user's shoulder ("+what+")");assertEquals(0,web,1e-5,"nothing of the web is left ("+what+")");
        assertEquals(0,bound,1e-6,"no one is held any more ("+what+")");
        assertFalse(shows(c,6f),what);
    }
    @Test void itMovesWithoutAJumpAt60fpsHoweverItGoes()throws Exception{
        // the server's word comes as things happen: at once, or a round trip late on a cast drawn here ahead of it
        for(float lag:new float[]{0,.05f,.12f,.25f}){
            for(boolean guarded:new boolean[]{false,true}){
                var c=cast();
                watch(c,t->{
                    if(t>=TIGHT+lag&&!c.tightened())caught(c,t,guarded);
                    if(t>=SQUEEZE+lag&&!c.squeezed()){c.squeezedAt=t;c.caught.get(0).did=guarded?StoneFreeNet.GUARDED:StoneFreeNet.STRUCK;}
                },"someone caught and squeezed"+(guarded?" (guarding)":"")+", told "+lag+" late");
                assertEquals(c.squeezedAt+LOOSE,c.end(),1e-5);
            }
            // no one caught: its threads come home empty and it is over (the server's NET_EMPTY), no squeeze
            var none=cast();
            watch(none,t->{
                if(t>=TIGHT+lag&&!none.tightened())none.tightAt=t;
            },"no one caught, told "+lag+" late");
            assertTrue(none.empty());assertEquals(none.tightAt+EMPTY,none.end(),1e-5,"over a while after it caught no one");
            assertTrue(none.end()<SQUEEZE,"long before the squeeze it would have had");
            // the only one it caught let go of before the squeeze (their evasive): over a while after, no squeeze
            var out=cast();
            watch(out,t->{
                if(t>=TIGHT+lag&&!out.tightened())caught(out,t,false);
                if(t>=BOUND+.3f+lag&&!out.caught.get(0).freed())out.caught.get(0).freedAt=t;
            },"the only one let go of before the squeeze, told "+lag+" late");
            assertTrue(out.empty());assertEquals(out.caught.get(0).freedAt+EMPTY,out.end(),1e-5);
            // one of two let go of before the squeeze: the other is squeezed as ever
            var two=cast();
            watch(two,t->{
                if(t>=TIGHT+lag&&!two.tightened()){caught(two,t,false);two.caught.add(new Victim(8,false,new Vec3d(-3,0,2),new Vec3d(.75,0,1.8),t,78));}
                if(t>=BOUND+.3f+lag&&!two.caught.get(0).freed())two.caught.get(0).freedAt=t;
                if(t>=SQUEEZE+lag&&!two.squeezed()){two.squeezedAt=t;two.caught.get(1).did=StoneFreeNet.STRUCK;}
            },"one of two let go of before the squeeze, told "+lag+" late");
            assertFalse(two.empty());assertEquals(two.squeezedAt+LOOSE,two.end(),1e-5);
        }
        // stopped short at any moment: as it is thrown, while it is laid, as it is drawn tight, as it holds them, at the squeeze
        for(float at:new float[]{.02f,.1f,.2f,.33f,.5f,1f,TIGHT-.01f,TIGHT+.05f,TIGHT+.3f,BOUND+.2f,SQUEEZE-.02f}){
            var c=cast();
            watch(c,t->{
                if(t>=TIGHT&&t<at&&!c.tightened())caught(c,TIGHT,false);
                if(t>=at&&!c.stopped())c.stoppedAt=at;
            },"stopped at "+at);
            assertEquals(at+GONE,c.end(),1e-5,"a net stopped short is gone at once");assertFalse(c.squeezed());
        }
        // the server saying nothing at all (its word lost): the cast still comes to its end
        watch(cast(),null,"never told");
    }
    @Test void itsBeatIsTheServers(){
        assertEquals(StoneFreeRules.NET_SPREAD/20f,SPREAD,1e-6);assertEquals(StoneFreeRules.NET_TIGHT/20f,TIGHT,1e-6);
        assertEquals(StoneFreeRules.NET_PULL/20f,PULL,1e-6);assertEquals(StoneFreeRules.NET_BOUND/20f,BOUND,1e-6);
        assertEquals(StoneFreeRules.NET_SQUEEZE/20f,SQUEEZE,1e-6);assertEquals(StoneFreeRules.NET_LENGTH/20f,LENGTH,1e-6);
        assertEquals(StoneFreeRules.NET_HOLD/20f,HOLD,1e-6);assertEquals(StoneFreeRules.NET_EMPTY/20f,EMPTY,1e-6);
        assertEquals(1.5f,TIGHT-SPREAD,1e-6,"slowed a second and a half (asked and answered)");assertEquals(1,SQUEEZE-BOUND,1e-6,"bound a second");
        // the web is laid by the time the server starts slowing whoever is in it (its last ring a moment after)
        for(int i=0;i<SPOKES;i++){assertEquals(1,flown(cast(),i,SPREAD),1e-5,"spoke "+i+" has landed");assertTrue(landed(cast(),i)<=SPREAD);}
        assertTrue(laid(RINGS-1,SPREAD+.15f)>.99f,"its last ring laid just after");
        assertEquals(0,flown(cast(),0,THROW-.01f),1e-6,"nothing out before the throw");
        // drawn in on the server's own curve, in the server's time
        var c=cast();
        assertEquals(0,drawn(c,TIGHT),1e-6);assertEquals(1,drawn(c,TIGHT+PULL),1e-6);
        assertEquals((float)StoneFreeRules.netPulled(.5),drawn(c,TIGHT+PULL*.5f),1e-5);
        assertEquals(0,web(c,TIGHT+PULL),1e-6,"gone into the bundle as it is drawn in");assertEquals(1,web(c,1f),1e-6);
        // stopped before it was drawn tight: nothing is drawn in, it springs off and is gone
        var s=cast();s.stoppedAt=1f;
        assertEquals(0,drawn(s,TIGHT+.2f),1e-6);assertEquals(0,web(s,1f+GONE),1e-6);assertTrue(s.early());
        // with no word of the squeeze it does not hang on for ever
        assertEquals(LENGTH+WAIT,cast().end(),1e-6);assertTrue(WAIT>=.5f,"a word late by a round trip still comes to a net that is there");
    }
    /** The web: twelve spokes all round, five rings out to the rim, at knee height, pegged at the rim; its middle its user's feet. */
    @Test void itsWebLiesAtKneeHeightAllRoundItsUser(){
        var c=cast();
        for(int i=0;i<SPOKES;i++){
            double gap=StoneNetRender.gap(c,i);
            assertTrue(gap>Math.toRadians(18)&&gap<Math.toRadians(42),"spokes about evenly round: "+Math.toDegrees(gap));
        }
        double all=0;for(int i=0;i<SPOKES;i++)all+=StoneNetRender.gap(c,i);
        assertEquals(Math.PI*2,all,1e-6,"all the way round");
        float was=HUB;
        for(int k=0;k<RINGS;k++){float r=ring(k);assertTrue(r>was+.6f,"rings apart: "+r);assertTrue(r<=StoneFreeRules.NET_RADIUS,"inside the rim");was=r;}
        assertTrue(ring(RINGS-1)>StoneFreeRules.NET_RADIUS-.3,"the last at the rim");
        assertEquals(KNEE,lift(HUB),1e-6);assertEquals(KNEE,lift(3),1e-6);assertTrue(lift((float)StoneFreeRules.NET_RADIUS)<.08f,"pegged at the rim");
        float last=KNEE;for(float r=0;r<=6;r+=.01f){float l=lift(r);assertTrue(Math.abs(l-last)<.02f,"its height jumps at "+r);assertTrue(l<=last+1e-6);last=l;}
        assertTrue(KNEE>.3f&&KNEE<.55f,"knee height");
        // a ring sags in between two spokes, as a spider's does, and meets them
        assertEquals(StoneNet.HUB,StoneNetRender.ringAt(0,0),1e-6);assertEquals(ring(2),StoneNetRender.ringAt(3,0),1e-6);
        assertTrue(StoneNetRender.ringAt(3,SUB/2)<ring(2)*.95f);
        // the bundle's middle before its user, as the server's
        var b=bundle(c);double r=Math.toRadians(c.yaw);
        assertEquals(StoneFreeRules.NET_FRONT,b.length(),1e-9);assertEquals(-Math.sin(r),b.x/b.length(),1e-9);assertEquals(Math.cos(r),b.z/b.length(),1e-9);
        // the stand stands clear of it, at its user's right
        double a=Math.toRadians(SIDE),ahead=Math.cos(a)*OUT,right=Math.sin(a)*OUT;
        assertTrue(right>1&&Math.hypot(right,StoneFreeRules.NET_FRONT-ahead)>1.5,"clear of the bundle: "+ahead+", "+right);
    }
    @Test void itsArmsAreFlungOutHauledBackAndHauledHardAsItSqueezes(){
        float[] w=new float[NAMES.size()];
        var c=cast();caught(c,TIGHT,false);c.squeezedAt=SQUEEZE;
        for(float t=0;t<=5;t+=FRAME){
            java.util.Arrays.fill(w,0);stances(c,t,w);
            float sum=0;for(int i=0;i<w.length;i++){assertTrue(w[i]>=-1e-5,NAMES.get(i)+" at "+t);sum+=w[i];}
            assertEquals(1,sum,1e-4,"at "+t);
            for(int i=0;i<w.length;i++)if(i!=GUARD&&i!=NET_CAST&&i!=NET_HAUL)assertEquals(0,w[i],1e-6,NAMES.get(i)+" is none of the cast's");
        }
        java.util.Arrays.fill(w,0);stances(c,0,w);assertEquals(1,w[GUARD],1e-5,"from its guard");
        java.util.Arrays.fill(w,0);stances(c,SPREAD,w);assertTrue(w[NET_CAST]>.95f,"its arms flung out as the web is laid: "+w[NET_CAST]);
        java.util.Arrays.fill(w,0);stances(c,TIGHT-.05f,w);assertTrue(w[NET_CAST]>.95f,"held out over it while it is laid");
        java.util.Arrays.fill(w,0);stances(c,TIGHT+.15f,w);assertTrue(w[NET_HAUL]>.95f,"hauled back as it is drawn tight: "+w[NET_HAUL]);
        java.util.Arrays.fill(w,0);stances(c,SQUEEZE-.1f,w);float eased=w[NET_HAUL];assertTrue(eased>.6f&&eased<.8f,"easing a little forward as it holds them: "+eased);
        java.util.Arrays.fill(w,0);stances(c,SQUEEZE+.08f,w);assertTrue(w[NET_HAUL]>.97f,"hauled hard as it squeezes");
        java.util.Arrays.fill(w,0);stances(c,SQUEEZE+.65f,w);assertEquals(1,w[GUARD],1e-4,"back in its guard");
        // drawn tight on no one: hauled in all the same, then back in its guard once the empty web is in, and over
        var n=cast();n.tightAt=TIGHT;
        java.util.Arrays.fill(w,0);stances(n,TIGHT+.15f,w);assertTrue(w[NET_HAUL]>.95f,"it hauls the empty web in: "+w[NET_HAUL]);
        java.util.Arrays.fill(w,0);stances(n,TIGHT+PULL+.31f,w);assertEquals(1,w[GUARD],1e-4,"back in its guard as the empty web is in");
        assertTrue(TIGHT+PULL+.3f<n.end(),"back in its guard before it is over");
        // the only one it held let go of before the squeeze: never hauled hard, back in its guard a moment after
        var f=cast();caught(f,TIGHT,false);f.caught.get(0).freedAt=2.6f;
        for(float t=2.6f;t<=5;t+=FRAME){java.util.Arrays.fill(w,0);stances(f,t,w);assertTrue(w[NET_HAUL]<=.81f,"no hard haul on no one at "+t+": "+w[NET_HAUL]);}
        java.util.Arrays.fill(w,0);stances(f,2.6f+.41f,w);assertEquals(1,w[GUARD],1e-4,"back in its guard");
        // stopped while it is laid: never hauled
        var s=cast();s.stoppedAt=1f;
        for(float t=0;t<=3;t+=FRAME){java.util.Arrays.fill(w,0);stances(s,t,w);assertEquals(0,w[NET_HAUL],1e-6);}
        // its aura: as it throws, as it hauls, as it squeezes
        assertEquals(0,glow(c,0),1e-6);assertTrue(glow(c,.13f)>.5f);assertTrue(glow(c,TIGHT+.02f)>.45f);assertTrue(glow(c,SQUEEZE+.02f)>.9f);assertTrue(glow(c,SQUEEZE+1.5f)<.01f);
    }
    @Test void whomItCatchesAreWoundDraggedInBoundAndLetGoOf(){
        var c=cast();caught(c,TIGHT+.05f,false);var v=c.caught.get(0);
        assertEquals(0,wound(v,v.caughtAt),1e-6);assertEquals(1,wound(v,v.caughtAt+WRAP),1e-6,"round them before they are in");assertTrue(WRAP<=PULL);
        // dragged on the server's curve, in its time
        assertEquals(0,dragged(v,v.caughtAt),1e-6);assertEquals(1,dragged(v,v.caughtAt+PULL),1e-6);
        assertEquals((float)StoneFreeRules.netPulled(.3),dragged(v,v.caughtAt+PULL*.3f),1e-5);
        assertTrue(bound(c,v,v.caughtAt+.15f)>.99f);assertTrue(bound(c,v,SQUEEZE-.01f)>.99f,"held until the squeeze");
        // drawn tight as they wind, then all the way in a snap as it is squeezed
        assertEquals(.5f,tight(c,v,BOUND+.3f),1e-4);
        c.squeezedAt=SQUEEZE;
        assertTrue(tight(c,v,SQUEEZE+.07f)>.99f,"tightest as it squeezes");
        assertEquals(0,loose(c,v,SQUEEZE+.08f),1e-6);assertEquals(1,loose(c,v,SQUEEZE+.081f+LOOSE*.8f),1e-6,"sprung off before it is over");
        assertTrue(SQUEEZE+.08f+LOOSE*.8f<=c.end()+1e-5);
        assertTrue(bound(c,v,SQUEEZE+.08f+.22f)<1e-5,"let go of a moment after the squeeze");
        // let go of before the squeeze (their evasive): off them from then
        var f=cast();caught(f,TIGHT,false);var u=f.caught.get(0);u.freedAt=2.6f;
        assertEquals(0,loose(f,u,2.6f),1e-6);assertEquals(1,loose(f,u,2.601f+GONE),1e-6);assertTrue(bound(f,u,2.6f+.22f)<1e-5);
        assertFalse(shows(f,u,2.6f+GONE+.01f));
    }
    @Test void whomItCatchesStrainInItWithoutAJump(){
        MotionPose last=null;
        for(float time=0;time<=3;time+=FRAME){
            var p=wrapped(time,Math.min(1,time/2f));
            for(float[] j:p.joint)for(float x:j)assertTrue(Float.isFinite(x)&&Math.abs(x)<75,"a joint at "+x+" degrees");
            if(last!=null)for(int i=0;i<6;i++)for(int k=0;k<3;k++)assertTrue(Math.abs(p.joint[i][k]-last.joint[i][k])<4,"a joint jumps at "+time);
            last=p;
        }
        // their arms pinned (as the thread pins them on the arm) and their legs lashed (as on the leg)
        var p=wrapped(1,1);var arms=StoneSever.tied(StoneFreeRules.ARM,1,1);var legs=StoneSever.tied(StoneFreeRules.LEG,1,1);
        assertArrayEquals(arms.joint[MotionPose.RIGHT_ARM],p.joint[MotionPose.RIGHT_ARM],1e-6f);
        assertArrayEquals(legs.joint[MotionPose.LEFT_LEG],p.joint[MotionPose.LEFT_LEG],1e-6f);
        assertEquals(legs.knee[0],p.knee[0],1e-6);
    }
}
