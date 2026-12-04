package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.stand.GoldExperienceLook;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * (2.162.0, "기본 애니메이션이나 모션 같은 걸 엄청 부드럽게") How Gold Experience follows its user (GoldFollow): drawn at 60
 * frames a second it gathers speed and slows to a stop with no jerk and no corner at a tick's edge, lags at a walk as far
 * as it did, and what trails and swings on it (its legs, its hide, its rings, its head looking round) comes and goes
 * without a jump and settles when its user stands still.
 */
class GoldFollowTest {
    /** Its user, as the test walks them: where they stand and face each tick. */
    private static final class User {double x,z;float yaw;}
    /** Its place beside its user (GoldPresence's slot): to their right and behind them, a little up. */
    private static double[] slot(User u,double yaw){
        double r=Math.toRadians(yaw),fx=-Math.sin(r),fz=Math.cos(r);
        return new double[]{u.x-fz*StandPresence.RIGHT-fx*StandPresence.BACK,StandPresence.UP,u.z+fx*StandPresence.RIGHT-fz*StandPresence.BACK};
    }
    private static void tick(GoldFollow f,User u){
        if(!f.started){var s=slot(u,u.yaw);f.start(s[0],s[1],s[2],u.yaw);return;}
        f.turn(u.yaw);var s=slot(u,f.yaw);f.move(s[0],s[1],s[2],u.x,u.z,StandPresence.GAP,StandPresence.JUMP);
    }
    /** Where it is drawn, frame by frame at 60 fps, as its user walks {@code speed(t)} blocks a second south and faces {@code yaw(t)}. */
    private interface Walk {double speed(double t);default float yaw(double t){return 0;}}
    private static final class Frames {final java.util.List<double[]> at=new java.util.ArrayList<>();final java.util.List<GoldExperienceLook> looks=new java.util.ArrayList<>();}
    private static Frames run(Walk w,double seconds){
        var f=new GoldFollow();var u=new User();var out=new Frames();
        int ticks=(int)Math.round(seconds*20);
        for(int t=0;t<ticks;t++){
            u.z+=w.speed(t/20.0)/20;u.yaw=w.yaw(t/20.0);tick(f,u);
            for(int k=0;k<3;k++){
                float s=k/3f;out.at.add(new double[]{f.x(s),f.y(s),f.z(s),f.yaw(s)});
                var look=new GoldExperienceLook();f.trail(s,1,look);out.looks.add(look);
            }
        }
        return out;
    }

    @Test void itSetsOffAndStopsWithNoJerkAndNoCornerAtATicksEdge(){
        // its user standing, then walking south at a walk, then sprinting, then stopping dead
        Walk w=t->t<1?0:t<3?4.317:t<4.5?5.612:0;
        var fr=run(w,7);double dt=1/60.0,lastV=Double.NaN,worst=0;
        for(int i=1;i<fr.at.size();i++){
            double v=(fr.at.get(i)[2]-fr.at.get(i-1)[2])/dt;
            if(!Double.isNaN(lastV))worst=Math.max(worst,Math.abs(v-lastV));
            lastV=v;
        }
        // its speed never changes by more than a block a second from one frame to the next, though its user's goes from
        // nothing to a walk in a tick (the first-order follow it replaces went from still to over a block a second in one)
        assertTrue(worst<1.0,"its speed changes "+worst+" blocks a second in a frame");
        // at a steady walk it lags as far behind its place as before (two over the spring's rate: the old follow's, a
        // share of the way a tick) and goes as fast as its user
        var f=new GoldFollow();var u=new User();for(int t=0;t<60;t++){u.z+=4.317/20;tick(f,u);}
        double lag=slot(u,f.yaw)[2]-f.z,old=4.317*GoldFollow.DT*Math.exp(-GoldFollow.DT/StandPresence.FOLLOW)/(1-Math.exp(-GoldFollow.DT/StandPresence.FOLLOW));
        assertEquals(old,lag,.01,"lag "+lag);assertEquals(4.317,f.vz,.01);
        // and stopped, it comes to rest at its place without going past it
        double end=fr.at.get(fr.at.size()-1)[2],far=-1e9;for(int i=(int)(4.6*60);i<fr.at.size();i++)far=Math.max(far,fr.at.get(i)[2]);
        assertTrue(far-end<.02,"it goes "+(far-end)+" blocks past its place");
    }

    @Test void whatHangsFromItTrailsAndSwingsAndSettles(){
        Walk w=t->t<1?0:t<3?4.317:0;
        var fr=run(w,7);
        // walking, it trails: its speed forward is its user's
        var walking=fr.looks.get((int)(2.6*60));
        assertEquals(4.317,walking.trailF,.05,"its speed forward");assertEquals(0,walking.trailS,.05);
        // setting off the hanging things swing back, stopping they swing on past their rest and come back
        float most=0,least=0;
        for(int i=60;i<(int)(1.6*60);i++)most=Math.max(most,fr.looks.get(i).swingF);
        for(int i=(int)(3*60);i<(int)(3.8*60);i++)least=Math.min(least,fr.looks.get(i).swingF);
        assertTrue(most>6&&most<20,"set off, they swing back "+most+" degrees");
        assertTrue(least<-6,"stopped, they swing on past their rest "+least+" degrees");
        // standing still a while, all of it is at rest
        var still=fr.looks.get(fr.looks.size()-1);
        for(float v:new float[]{still.trailF,still.trailS,still.lagF,still.lagS,still.swingF,still.swingS,still.lead})assertEquals(0,v,.05,"at rest");
        // and every bone it moves goes without a jump from frame to frame
        String[] bones={"head","neck","chest","left_leg","right_shin","left_foot","right_arm","left_forearm","hide_1","hide_1_1","left_ring","right_wing"};
        for(String b:bones){
            float[] last=null;
            for(var look:fr.looks){
                float[] p=new float[6];GoldFollow.add(b,look,p);
                if(last!=null)for(int i=0;i<3;i++)assertTrue(Math.abs(p[i]-last[i])<3.5f,b+" turns "+(p[i]-last[i])+" in a frame");
                last=p;
            }
        }
        // its legs trail behind as it goes (their ends back), its hide streams out
        float[] leg=new float[6],hide=new float[6];GoldFollow.add("left_leg",walking,leg);GoldFollow.add("hide_1",walking,hide);
        assertTrue(leg[0]>10&&hide[0]>15,"trailing: legs "+leg[0]+", hide "+hide[0]);
    }

    @Test void asItsUserLooksRoundItsHeadTurnsFirstAndItsBodyComesRoundWithoutOvershooting(){
        // its user flicks half round to their right in a tick and stands so
        Walk w=new Walk(){public double speed(double t){return 0;}public float yaw(double t){return t<1?0:150;}};
        var fr=run(w,4);
        float lead=0;int at=0;for(int i=0;i<fr.looks.size();i++)if(fr.looks.get(i).lead>lead){lead=fr.looks.get(i).lead;at=i;}
        assertTrue(lead>30,"its head looks round "+lead+" degrees ahead of it");
        assertTrue(at>=60&&at<=60+30,"first: at "+at/60.0+" s");
        double end=fr.at.get(fr.at.size()-1)[3],most=0;for(var a:fr.at)most=Math.max(most,a[3]);
        assertEquals(150,end,.5,"come round");assertTrue(most-150<1.5,"no swing past: "+most);
        assertEquals(0,fr.looks.get(fr.looks.size()-1).lead,.2,"its head back over its body");
        // looking round as fast as a hand turns a mouse (a full turn a second), its facing has no corner at a tick's edge
        // and its turning gathers speed and slows without a jerk
        Walk turning=new Walk(){public double speed(double t){return 0;}public float yaw(double t){return (float)(t<1?0:t<1.5?360*(t-1):180);}};
        var tr=run(turning,4);double lastV=Double.NaN,worst=0;
        for(int i=1;i<tr.at.size();i++){double v=(tr.at.get(i)[3]-tr.at.get(i-1)[3])*60;if(!Double.isNaN(lastV))worst=Math.max(worst,Math.abs(v-lastV));lastV=v;}
        assertTrue(worst<150,"its turning changes "+worst+" degrees a second in a frame");
        assertEquals(180,tr.at.get(tr.at.size()-1)[3],.5);
    }

    @Test void farFromItsPlaceItIsPutThereAtOnceAndKeptOffItsUser(){
        var f=new GoldFollow();var u=new User();tick(f,u);
        u.x=40;tick(f,u);
        var s=slot(u,f.yaw);assertEquals(s[0],f.x,1e-9);assertEquals(s[2],f.z,1e-9);
        assertEquals(f.x,f.x(0),1e-9,"drawn there from the first frame");assertEquals(0,f.vx,0);
        // its user walking straight at it: it never comes nearer their middle than the gap
        for(int t=0;t<40;t++){u.x-=.25;u.z+=.1;tick(f,u);assertTrue(Math.hypot(f.x-u.x,f.z-u.z)>=StandPresence.GAP-1e-9);}
    }
}
