package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.stand.KingCrimsonLook;
import dev.sangwoo.celestialfall.stand.KingCrimsonStance;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** (2.232.0, user request: "이제 킹크림슨에게 생기를 넣자") How King Crimson moves floating at rest (KingCrimsonMotion). */
class KingCrimsonMotionTest {
    private static final double BREATH=KingCrimsonMotion.BREATH,HABIT=KingCrimsonMotion.HABIT;
    private static float[] moved(String bone,double t,float calm,float habit){float[] p=new float[6];KingCrimsonMotion.of(bone).add(p,t,calm,habit);return p;}

    /** It breathes in quicker than out, all the way in and all the way out, over and over the same. */
    @Test void itBreathesInQuickerThanOut(){
        double top=0,bottom=0;float high=-9,low=9;
        for(int i=0;i<5000;i++){double t=i*BREATH/5000;float b=KingCrimsonMotion.breath(t,0);if(b>high){high=b;top=t;}if(b<low){low=b;bottom=t;}assertEquals(b,KingCrimsonMotion.breath(t+BREATH,0),1e-5);}
        assertEquals(1,high,1e-3);assertEquals(-1,low,1e-3);
        double in=((top-bottom)%BREATH+BREATH)%BREATH;
        assertTrue(in>.3*BREATH&&in<.45*BREATH,"in over "+in+" of "+BREATH+" seconds");
    }
    /** Nothing of it jumps in a 60 fps frame, and nothing has a corner: its speed changes little from one moment to the next. */
    @Test void everyMovementIsSmooth(){
        for(var b:CrimsonRig.BONES){
            float[] last=null,speed=null;
            for(int i=0;i<=(int)(2*HABIT*240);i++){
                float[] p=moved(b.name(),i/240.0,1,1);
                if(last!=null){
                    float[] now=new float[6];for(int k=0;k<6;k++)now[k]=(p[k]-last[k])*240;
                    for(int k=0;k<6;k++)assertTrue(Math.abs(now[k])<(k<3?90:3),b.name()+" goes "+now[k]+" a second at "+i/240.0);
                    if(speed!=null)for(int k=0;k<6;k++)assertTrue(Math.abs(now[k]-speed[k])<(k<3?20:.2),b.name()+"'s speed breaks at "+i/240.0+": "+speed[k]+" to "+now[k]);
                    speed=now;
                }
                last=p;
            }
        }
    }
    /** Its eyes never leave what is before it: its chest heaves and sways, its head stays turned as it was (but for its habit). */
    @Test void itsHeadStaysWhereItLooksAsItsBodyMoves(){
        var rig=new CrimsonRig();var look=new KingCrimsonLook();
        // (asked of the movement alone: the habit left out by an act at rest's having it, whole)
        look.act=CrimsonIdle.EMPEROR;look.into=2.5f;look.go=0;
        var still=new CrimsonRig();double head=0,chest=0;var first=new org.joml.Quaternionf[2];
        for(int i=0;i<=60*20;i++){
            double t=i/20.0;
            float[] p=new float[6];double pitch=0,yaw=0,roll=0;
            for(String b:new String[]{"root","hips","torso","chest","neck","head"}){p=moved(b,t,1,0);pitch+=p[0];yaw+=p[1];roll+=p[2];}
            assertEquals(0,pitch,.02,"its head turned back by what its body turned at "+t);assertEquals(0,yaw,.02);assertEquals(0,roll,.02);
        }
        for(int i=0;i<=20*20;i++){
            double t=i/20.0;float tip=KingCrimsonMotion.tip(t);if(tip>1e-3)continue;
            rig.pose(new KingCrimsonLook(),t);
            var h=rig.turn("head");var c=rig.turn("chest");
            if(first[0]==null){first[0]=h;first[1]=c;continue;}
            head=Math.max(head,CrimsonRig.between(first[0],h));chest=Math.max(chest,CrimsonRig.between(first[1],c));
        }
        assertTrue(head<1.2,"its head turned "+head+" degrees");assertTrue(chest>2.5,"its chest only "+chest);
    }
    /** Its habit, once every two breaths: its right fist comes up and clenches, its head tips to one side after it, and both let go. */
    @Test void itsHabitIsItsFistClenchingAndItsHeadTipping(){
        assertEquals(2*BREATH,HABIT,1e-9);
        int fists=0,tips=0;boolean fist=false,tipped=false;double fistAt=0,tipAt=0;
        for(int i=0;i<=3*HABIT*60;i++){
            double t=i/60.0;boolean f=KingCrimsonMotion.clench(t)>.99,h=KingCrimsonMotion.tip(t)>.99;
            if(f&&!fist){fists++;fistAt=t;}if(h&&!tipped){tips++;tipAt=t;assertTrue(tipAt>fistAt&&tipAt-fistAt<1.2,"its head after its fist: "+fistAt+", "+tipAt);}
            fist=f;tipped=h;
        }
        assertEquals(3,fists);assertEquals(3,tips);
        double t=2.7;
        assertTrue(moved("right_forearm",t,1,1)[0]-moved("right_forearm",t,1,0)[0]<-14,"its right forearm comes up");
        assertTrue(Math.abs(moved("left_forearm",t,1,1)[0]-moved("left_forearm",t,1,0)[0])<6,"its left hardly");
        assertEquals(KingCrimsonMotion.TIP,moved("head",3.3,1,1)[2]-moved("head",3.3,1,0)[2],.2);
        assertEquals(0,KingCrimsonMotion.clench(6.5),0);assertEquals(0,KingCrimsonMotion.tip(6.5),0);
    }
    /** Standing to be looked at it breathes, and nothing else of it stirs. */
    @Test void standingItOnlyBreathes(){
        for(var b:CrimsonRig.BONES)for(double t=0;t<10;t+=.25){
            float[] p=moved(b.name(),t,0,0);
            if(java.util.Set.of("torso","chest","neck","head").contains(b.name())||b.name().endsWith("_arm")){for(int k=0;k<6;k++)assertTrue(Math.abs(p[k])<3,b.name());continue;}
            assertArrayEquals(new float[6],p,1e-6f,b.name()+" at "+t);
        }
        var rig=new CrimsonRig();float low=rig.pose(new KingCrimsonLook().only(KingCrimsonStance.STAND),1.3).lowest();
        assertEquals(0,low,.05,"its feet on the ground: "+low);
    }
}
