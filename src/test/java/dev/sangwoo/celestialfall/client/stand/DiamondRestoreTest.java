package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.combat.MotionPose;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.client.stand.DiamondRestore.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Crazy Diamond's R as the floor is restored and the piece of it drags whom it struck home (2.171.1, "원작은 복원할때
 * 노란색 이펙트가 둘러지거든 바위에 노란색 이펙트 둘러줘 원작처럼 그리고 뭔가 끌려오는게 슴슴해 너무"): the restoring light
 * coming at the call, all there as the piece pulls; the body tugged, yanked round to face home, dragged belly first and
 * set down with a whiplash, every joint smooth at 60 fps; the floor's chips called up off it and back down into the gash
 * one after another, all before the last of it (the piece) brings them home; none of it jumping, however it goes.
 * (2.172.0) On the call's clock: the chips rest on the floor through the piece's window, are called up whenever R calls
 * it back, and shrink away if the piece falls out of them at its end.
 */
class DiamondRestoreTest {
    static final float FRAME=1/60f;
    static final Vec3d HOME_AT=new Vec3d(3.5,64,-2.5),GO=new Vec3d(1,0,0);
    static final double FLOOR=64;
    static final int[] SEEDS={13,7,3,5,19,1234567};

    @Test void theRestoringLightComesAtTheCallIsAllThereAsItPullsAndGoesHome(){
        assertEquals(0,light(CALL-.01f),1e-6,"none before the call");
        assertTrue(light(PULL_AFTER)>.97f,"all there as the piece pulls: "+light(PULL_AFTER));
        assertTrue(light(HOME-.01f)>.97f,"and while it drags them");
        assertEquals(0,light(HOME+.2f),1e-6,"gone once it is back in the floor");
        assertTrue(snapFlash(PULL_AFTER+.01f)>.6f&&snapFlash(PULL_AFTER-.1f)==0,"a flash as it yanks them");
        assertTrue(homeFlash(HOME+.01f)>.6f&&homeFlash(HOME-.1f)==0,"a flash as it goes back in");
        assertTrue(tremble(PULL_AFTER-.1f)>.5f&&tremble(PULL_AFTER+.1f)<.01f,"trembling as it is called, not once it pulls");
        float[] last=null;
        for(float t=0;t<=2.5f;t+=FRAME){
            float[] now={light(t),snapFlash(t),homeFlash(t),floorLight(t),tremble(t),tug(t),yanked(t),facing(t),crouch(t)};
            // the flashes and the tugs come in over a frame or two (as every flash does); the rest no faster than this
            if(last!=null)for(int i=0;i<now.length;i++){
                boolean bump=i==1||i==2||i==5;
                assertTrue(Math.abs(now[i]-last[i])<(bump?.8f:.42f),"part "+i+" jumps "+(now[i]-last[i])+" at "+t);
            }
            last=now;
        }
    }
    static float most(MotionPose a,MotionPose b){
        float m=0;
        for(int j=0;j<6;j++)for(int i=0;i<3;i++)m=Math.max(m,Math.abs(a.joint[j][i]-b.joint[j][i]));
        for(int i=0;i<2;i++){m=Math.max(m,Math.abs(a.elbow[i]-b.elbow[i]));m=Math.max(m,Math.abs(a.knee[i]-b.knee[i]));}
        return m;
    }
    @Test void theBodyIsTuggedYankedDraggedAndSetDownWithoutAJointJumping(){
        var base=new MotionPose();
        for(float on:new float[]{1,.5f}){
            MotionPose last=null;
            for(float t=0;t<=2.6f;t+=FRAME){
                var p=limbs(base,t,on,t+.37f);
                if(last!=null)assertTrue(most(p,last)<30,"a joint turns "+most(p,last)+" degrees in a frame at "+t);
                last=p;
            }
            assertEquals(0,most(limbs(base,2.6f,on,2.97f),base),1e-4,"themselves again");
        }
        // dragged: belly first, the head thrown back, the arms flung out behind, the knees bent
        var d=limbs(base,HOME-.1f,1,1.3f);
        assertTrue(d.joint[MotionPose.HEAD][0]<-15&&d.joint[MotionPose.BODY][0]<-5,"the torso and the head thrown back");
        assertTrue(d.joint[MotionPose.RIGHT_ARM][0]>40&&d.joint[MotionPose.LEFT_ARM][0]>40,"the arms flung out behind");
        assertTrue(d.knee[0]>25&&d.knee[1]>25,"the legs trailing, knees bent");
        assertTrue(lean(HOME-.1f)<-10,"tipped on toward home, the feet trailing");
        assertEquals(1,facing(HOME-.1f),1e-3,"turned to face home");
        // set down: what trailed swings on through; the knees give
        float most=0;for(float t=HOME;t<HOME+.2f;t+=FRAME)most=Math.min(most,lean(t));
        assertTrue(most<-12,"swung on through toward home as they are set down: "+most);
        assertTrue(crouch(HOME+.05f)>.8f,"crouched as they land");
        // nothing of it on one a piece no longer holds
        assertEquals(0,most(limbs(base,HOME-.1f,0,1.3f),base),1e-6);
    }
    /** (2.172.0) When a call at {@code calledAt} (seconds after the blow) puts {@code r} on the restore's clock (2.171.1's). */
    static float at(float calledAt,float r){return r-CALL+calledAt;}
    @Test void theFloorsChipsAreCalledUpAndGoBackDownIntoTheGashBeforeThePieceBringsThemHome(){
        // (2.172.0) called at the soonest (2.171's fixed time), or later in the piece's window
        for(float called:new float[]{CALL,1.7f,4.9f})for(int seed:SEEDS)for(int k=0;k<CHIPS;k++){
            Vec3d target=chipTarget(HOME_AT,FLOOR,GO,k,seed);
            assertTrue(Math.abs(target.x-HOME_AT.x)<.7&&Math.abs(target.z-HOME_AT.z)<.32&&target.y<FLOOR,"into the gash, under the floor's top");
            float in=chipHome(k,seed);
            assertTrue(in>PULL_AFTER&&in<HOME-.04f,"down before the piece brings them home: "+in);
            float home=at(called,in);
            Chip last=null;float lastAt=-1;Chip rest=null;
            for(float t=0;t<=at(called,HOME)+.3f;t+=FRAME){
                var c=chip(HOME_AT,FLOOR,GO,k,seed,t,called,Float.NaN);
                if(c==null){
                    if(t>.05f&&t<home-.02f)fail("chip "+k+" gone at "+t);
                    continue;
                }
                assertTrue(t<home+.001f,"chip "+k+" still out at "+t+" (home at "+home+")");
                if(last!=null){
                    assertTrue(c.at().distanceTo(last.at())<.5,"chip "+k+" jumps "+c.at().distanceTo(last.at())+" at "+t);
                    assertTrue(Math.abs(c.size()-last.size())<.03,"chip "+k+" grows or shrinks at once at "+t);
                    assertTrue(Math.abs(c.pitch()-last.pitch())<45&&Math.abs(c.roll()-last.roll())<45&&Math.abs(c.yaw()-last.yaw())<45,"chip "+k+" turns at once at "+t);
                    assertTrue(Math.abs(c.glow()-last.glow())<.2f,"its light jumps at "+t);
                }
                assertTrue(c.at().y>=FLOOR-.3,"never down through the floor but into the gash at the last: "+c.at().y);
                if(t<called-.01f)assertEquals(0,c.glow(),1e-6,"no restoring light before the call");
                if(t>at(called,PULL_AFTER)-.05f&&t<home-.1f)assertTrue(c.glow()>.95f,"wrapped in it as it is called back");
                // at rest on the floor while it waits: still
                if(t>1.6f&&t<called-.02f){
                    if(rest!=null)assertEquals(0,c.at().distanceTo(rest.at()),1e-6,"still on the floor while the piece waits, at "+t);
                    rest=c;
                }
                last=c;lastAt=t;
            }
            // its last place, going in: at the gash, upright again
            assertTrue(lastAt>home-.04f,"chip "+k+" out until it goes in");
            var going=chip(HOME_AT,FLOOR,GO,k,seed,home-.002f,called,Float.NaN);
            assertTrue(going.at().distanceTo(target)<.08,"chip "+k+" goes in at the gash: "+going.at().distanceTo(target)+" off");
            assertEquals(0,going.pitch()-Math.round(going.pitch()/360f)*360,3,"upright as it goes in");
            assertEquals(0,going.roll()-Math.round(going.roll()/360f)*360,3,"upright as it goes in");
            // risen off the floor as it is called
            var risen=chip(HOME_AT,FLOOR,GO,k,seed,at(called,PULL_AFTER),called,Float.NaN);
            double over=risen.at().y-(FLOOR+risen.size()*.5);
            assertTrue(over>.2,"risen off the floor as it is called: "+over);
        }
    }
    @Test void chipsNoPieceCallsBackShrinkAwayAndOnesCalledStopWhereTheyAreWithoutAJump(){
        float window=dev.sangwoo.celestialfall.stand.CrazyDiamondRules.WINDOW/20f;
        for(int seed:SEEDS)for(int k=0;k<CHIPS;k++){
            // fallen out of them early: they shrink away as before, never lit, never back
            for(float t=0;t<=1.5f;t+=FRAME){
                var c=chip(HOME_AT,FLOOR,GO,k,seed,t,Float.NaN,.3f);
                if(t>CHIP_SHRINK+CHIP_FADE+.02f)assertNull(c,"gone at "+t);
                if(c!=null)assertEquals(0,c.glow(),1e-6);
            }
            // (2.172.0) never called: at rest through the window, unlit, then shrunk away as the piece falls out at its end
            Chip last=null;
            for(float t=0;t<=window+1;t+=FRAME){
                var c=chip(HOME_AT,FLOOR,GO,k,seed,t,Float.NaN,t<window?Float.NaN:window);
                if(t>.05f&&t<window)assertNotNull(c,"chip "+k+" on the floor through the window, at "+t);
                if(t>window+CHIP_FADE+.02f)assertNull(c,"gone after the window, at "+t);
                if(c!=null){
                    assertEquals(0,c.glow(),1e-6,"never lit");
                    if(last!=null){assertTrue(c.at().distanceTo(last.at())<.5,"chip "+k+" jumps at "+t);assertTrue(Math.abs(c.size()-last.size())<.03,"chip "+k+" shrinks at once at "+t);}
                    last=c;
                }
            }
            // fallen out of them as they were called, or on their way back down: no jump, gone soon after
            for(float called:new float[]{CALL,2.2f})for(float dropped:new float[]{.7f,.84f,.9f}){
                float fell=at(called,dropped);last=null;
                for(float t=0;t<=fell+.8f;t+=FRAME){
                    var c=chip(HOME_AT,FLOOR,GO,k,seed,t,called,t<fell?Float.NaN:fell);
                    if(t>fell+CHIP_FADE+.02f){assertNull(c,"gone at "+t+" (fell out at "+fell+")");continue;}
                    if(c!=null&&last!=null)assertTrue(c.at().distanceTo(last.at())<.5,"chip "+k+" jumps at "+t+" (fell out at "+fell+")");
                    if(c!=null)last=c;
                }
            }
        }
    }
    @Test void theSilhouettesCloseUpOnThemWithoutAJump(){
        for(int k=1;k<=DiamondPunch.GHOSTS;k++){
            double last=-2;
            for(float t=PULL_AFTER;t<=HOME+.3f;t+=FRAME){
                double u=DiamondPunch.ghostAt(t,k);
                if(u<0)continue;
                if(last>=0)assertTrue(Math.abs(u-last)<.12,"silhouette "+k+" jumps at "+t);
                assertTrue(u<=1.0001,"never ahead of them");
                last=u;
            }
            assertEquals(1,DiamondPunch.ghostAt(HOME+.2f,k),1e-6,"closed up on them");
        }
        // (2.171.1) none by the lens, all of them from 3.2 blocks, thinning out smoothly between
        assertEquals(0,DiamondPunch.ghostNear(1.4),1e-6);assertEquals(1,DiamondPunch.ghostNear(3.3),1e-6);
        float was=0;for(double d=1.4;d<=3.3;d+=.05){float n=DiamondPunch.ghostNear(d);assertTrue(n>=was-1e-6&&n-was<.1f,"thins smoothly at "+d);was=n;}
    }
}
