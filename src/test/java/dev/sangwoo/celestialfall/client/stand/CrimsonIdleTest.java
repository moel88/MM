package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.stand.KingCrimsonLook;
import dev.sangwoo.celestialfall.stand.KingCrimsonStance;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** (2.232.0, user request: "이제 킹크림슨에게 생기를 넣자") What King Crimson does now and then at rest (CrimsonIdle), and when its figure does it (CrimsonFigure). */
class CrimsonIdleTest {
    private static final int ACTS=CrimsonIdle.LENGTHS.length;
    private static KingCrimsonLook at(int act,double u){var l=new KingCrimsonLook();CrimsonIdle.at(l,u,new StandIdle.Plan(act,0,CrimsonIdle.LENGTHS[act]),1);return l;}
    private static ArrayList<CrimsonIdle.Phantom> phantoms(int act,double u){var out=new ArrayList<CrimsonIdle.Phantom>();CrimsonIdle.phantoms(at(act,u),out);return out;}

    /** Each act begins and ends as it floats at rest, all of it home before its time is up. */
    @Test void eachActBeginsAndEndsAtRest(){
        assertEquals(ACTS,CrimsonIdle.NAMES.length);
        var poses=new KingCrimsonPoses();
        for(int a=0;a<ACTS;a++){
            assertTrue(CrimsonIdle.track(a).end()<=CrimsonIdle.LENGTHS[a],CrimsonIdle.NAMES[a]+" is home at "+CrimsonIdle.track(a).end());
            for(double u:new double[]{0,CrimsonIdle.LENGTHS[a]-1e-3})for(var b:CrimsonRig.BONES){
                float[] p=new float[6],still=new float[6];
                // (at a moment its habit is not on: the act has it give way)
                poses.pose(b.name(),at(a,u),6.5,p);poses.pose(b.name(),new KingCrimsonLook(),6.5,still);
                assertTrue(GoldRushTest.turn(p,still)<.1,CrimsonIdle.NAMES[a]+" at "+u+": "+b.name()+" "+GoldRushTest.turn(p,still)+" degrees off");
                for(int k=3;k<6;k++)assertEquals(still[k],p[k],.01,CrimsonIdle.NAMES[a]+" at "+u+": "+b.name());
            }
            assertTrue(phantoms(a,0).isEmpty()&&phantoms(a,CrimsonIdle.LENGTHS[a]-.05).isEmpty(),"no phantom of it left");
        }
    }
    /**
     * Its bones turn a little from frame to frame at 60 fps, but in the blow it strikes (EPITAPH; drawing its fist back for
     * it, somewhat) and the time it erases (ERASE), an eighth and a sixth of a second long: there too no more than a blow
     * of the stands' turns.
     */
    @Test void itsBonesTurnSmoothly(){
        var poses=new KingCrimsonPoses();
        for(int a=0;a<ACTS;a++)for(var b:CrimsonRig.BONES){
            float[] last=null;
            for(int f=0;f<=Math.round(CrimsonIdle.LENGTHS[a]*60);f++){
                double u=f/60.0;float[] p=new float[6];poses.pose(b.name(),at(a,u),u,p);
                boolean draw=a==CrimsonIdle.EPITAPH&&u>1.55&&u<=2.25,blow=a==CrimsonIdle.EPITAPH&&u>2.25&&u<CrimsonIdle.STRIKES+.1||a==CrimsonIdle.ERASE&&u>=CrimsonIdle.GONE_FROM&&u<CrimsonIdle.GONE_TO+.1;
                if(last!=null){
                    double t=GoldRushTest.turn(last,p);
                    assertTrue(t<(blow?36:draw?8:6),CrimsonIdle.NAMES[a]+": "+b.name()+" turns "+t+" degrees in a frame at "+u);
                    for(int k=3;k<6;k++)assertTrue(Math.abs(p[k]-last[k])<(blow?5:.5),CrimsonIdle.NAMES[a]+": "+b.name()+" goes "+(p[k]-last[k])+" units in a frame at "+u);
                }
                last=p;
            }
        }
    }
    /** Its fists go into nothing: not its head's block, whatever it does; and nothing of it comes down to the ground, however its breath has it. */
    @Test void itsFistsStayOutOfItsHeadAndItOffTheGround(){
        var rig=new CrimsonRig();
        for(int a=-1;a<ACTS;a++){
            double length=a<0?KingCrimsonMotion.HABIT:CrimsonIdle.LENGTHS[a];String what=a<0?"at rest":CrimsonIdle.NAMES[a];
            for(double u=0;u<length;u+=.05){
                rig.pose(a<0?new KingCrimsonLook():at(a,u),u+a*1.7);
                for(String side:new String[]{"right","left"}){double deep=rig.inHead(rig.fist(side));assertTrue(deep<.35,what+": its "+side+" fist "+deep+" units into its head at "+u);}
            }
            for(double breath=0;breath<KingCrimsonMotion.BREATH;breath+=1.25)for(double u=0;u<length;u+=.25){
                float low=rig.pose(a<0?new KingCrimsonLook():at(a,u),u+breath).lowest();
                assertTrue(low>.3,what+": "+low+" units off the ground at "+u);
            }
        }
    }
    /** EPITAPH: it puts its fist to its brow; its phantom steps out ahead and strikes; and then it strikes itself, where that did, and that is gone. */
    @Test void itDoesWhatItsPhantomDidBeforeIt(){
        var rig=new CrimsonRig();int a=CrimsonIdle.EPITAPH;
        rig.pose(at(a,1.2),0);
        var fist=rig.within("head",rig.point("right_hand",-5.75,12.5,0));
        assertTrue(fist.x<-5&&fist.x>-8.5&&fist.y>26&&fist.y<32&&Math.abs(fist.z)<5,"its fist by its temple: "+fist);
        assertTrue(phantoms(a,CrimsonIdle.PARTS).isEmpty(),"no phantom before that");
        // the phantom's fist is as far ahead as it will be while its own is still at its brow
        double far=0,own=0,when=0;
        for(double u=1;u<2.1;u+=1/60.0)for(var p:phantoms(a,u)){
            assertTrue(p.into()>=u,"ahead of it");
            float z=rig.pose(at(a,p.into()),u).point("right_hand",-5.75,12.5,0).z;if(z<far){far=z;when=u;own=rig.pose(at(a,u),u).point("right_hand",-5.75,12.5,0).z;}
        }
        assertTrue(far<-20,"its phantom's fist driven ahead: "+far);assertTrue(own>-10,"its own not yet: "+own);
        double struck=0,at=0;for(double u=2;u<3;u+=1/60.0){float z=rig.pose(at(a,u),u).point("right_hand",-5.75,12.5,0).z;if(z<struck){struck=z;at=u;}}
        assertEquals(far,struck,1.5,"and then its own, as far");assertTrue(at-when>.4,"later: "+(at-when)+" seconds");
        // from its own blow on its phantom is where it is (nothing of either before the other), and then gone into it
        for(double u=CrimsonIdle.STRIKES;u<3;u+=1/60.0)for(var p:phantoms(a,u))assertEquals(u,p.into(),1e-4,"its phantom not where it is at "+u);
        for(double u=1.7;u<CrimsonIdle.STRIKES;u+=1/60.0)for(var p:phantoms(a,u)){
            float z=rig.pose(at(a,p.into()),u).point("chest",0,20,0).z;assertTrue(rig.pose(at(a,u),u).point("chest",0,20,0).z>z-.05,"it goes past its phantom at "+u);
        }
        assertTrue(phantoms(a,CrimsonIdle.STRIKES+.4).isEmpty(),"its phantom gone into it");
        float last=0;for(double u=1;u<2.1;u+=1/60.0){float s=0;for(var p:phantoms(a,u))s=p.alpha();assertTrue(Math.abs(s-last)<.12,"it comes block by block, not at once: "+last+" to "+s);last=s;}
    }
    /** ERASE: it is on one side, and an eighth of a second later on the other; only then are there phantoms, of the way between, and the first it left goes first. */
    @Test void onlyPhantomsAreLeftOfTheTimeErased(){
        var rig=new CrimsonRig();int a=CrimsonIdle.ERASE;
        float before=rig.pose(at(a,CrimsonIdle.GONE_FROM),0).point("chest",0,20,0).x,after=rig.pose(at(a,CrimsonIdle.GONE_TO+.05),0).point("chest",0,20,0).x;
        assertTrue(before<-6&&after>6,"from its right to its left: "+before+" to "+after);
        assertTrue(phantoms(a,CrimsonIdle.GONE_FROM).isEmpty());
        double x=-99;
        for(float at:CrimsonIdle.LEFT){assertTrue(at>=CrimsonIdle.GONE_FROM&&at<CrimsonIdle.GONE_TO,"of the time erased");float there=rig.pose(at(a,at),0).point("chest",0,20,0).x;assertTrue(there>x+3,"each further on: "+x+" to "+there);x=there;}
        assertTrue(x<after-3,"the last of them short of where it is: "+x+", "+after);
        assertEquals(CrimsonIdle.LEFT.length,phantoms(a,1.8).size(),"all of them there once it is across");
        float[] gone=new float[CrimsonIdle.LEFT.length];
        for(double u=1.8;u<3.5;u+=.01)for(var p:phantoms(a,u))for(int i=0;i<gone.length;i++)if(p.into()==CrimsonIdle.LEFT[i])gone[i]=(float)u;
        for(int i=1;i<gone.length;i++)assertTrue(gone[i]>gone[i-1]+.1,"one after another: "+java.util.Arrays.toString(gone));
        assertTrue(gone[gone.length-1]<2.9,"all gone before it goes back");
    }
    /** Its eyes are never hid by its own fists, seen from straight ahead: held to its brow or up before its face, they are beside or under them. */
    @Test void itsFistsNeverHideItsEyes(){
        var rig=new CrimsonRig();
        for(int a:new int[]{CrimsonIdle.EPITAPH,CrimsonIdle.GRASP})for(double u=.6;u<CrimsonIdle.LENGTHS[a]-.6;u+=.05){
            if(a==CrimsonIdle.EPITAPH&&u>1.75)break;       // (drawn back and thrown it passes: that is a blow)
            rig.pose(at(a,u),u);
            for(double x:new double[]{-2.4,-1.1,1.1,2.4}){
                var eye=rig.point("head",x,27.4,-4.2);
                for(var p:rig.fist("right"))assertFalse(p.z<eye.z&&Math.abs(p.x-eye.x)<.5&&Math.abs(p.y-eye.y)<.5,CrimsonIdle.NAMES[a]+" at "+u+": its fist over its eye");
            }
        }
    }
    /** GRIP and LOOM: its fist trembles only as it clenches it, and is still when it lets go; its head tips over and comes back. */
    @Test void itsFistTremblesAndItsHeadTips(){
        assertEquals(0,CrimsonIdle.tremble(1),0);assertEquals(1,CrimsonIdle.tremble(2.6f),1e-3);assertEquals(0,CrimsonIdle.tremble(2.9f),0);
        assertEquals(0,CrimsonIdle.lolled(1),0);assertTrue(CrimsonIdle.lolled(2.5f)>20);assertEquals(0,CrimsonIdle.lolled(4.2f),0);
    }
    /** Its figure does its first act within a few seconds of coming into sight and none before it is at rest; then one now and then, every one of them in turn. */
    @Test void itsFigureDoesOneNowAndThen(){
        for(int k=0;k<40;k++){
            long seed=StandIdle.mix(k*7919L+3);double first=-1;int on=0,n=0;var seen=new java.util.HashSet<Integer>();var l=new KingCrimsonLook();
            for(double t=0;t<600;t+=.05){
                l.only(KingCrimsonStance.IDLE);CrimsonFigure.acting(seed,t,l);n++;
                if(l.act<0)continue;
                on++;seen.add(l.act);if(first<0)first=t-l.into;
            }
            assertTrue(first>=CrimsonFigure.START&&first<CrimsonFigure.START+StandIdle.FROM+StandIdle.SPREAD+.1,"its first at "+first);
            assertTrue(first>CrimsonTimeline.SETTLED,"once it is out");
            assertEquals(ACTS,seen.size(),"every one of them");
            assertTrue(on>.2*n&&on<.55*n,"doing something "+on+" of "+n);
        }
    }
    /**
     * (2.234.0) Its aura burns brighter at the height of what it does: as it strikes where its phantom did, as the time it
     * erases is gone, as it stands as an emperor, as its fist trembles. Not at rest, nor at an act's beginning or end.
     */
    @Test void itsAuraBurnsAtTheHeightOfWhatItDoes(){
        for(int a=0;a<ACTS;a++){
            float most=0,last=CrimsonIdle.flare(a,0);assertEquals(0,last,1e-4,CrimsonIdle.NAMES[a]);
            for(int f=1;f<=Math.round(CrimsonIdle.LENGTHS[a]*120);f++){
                float now=CrimsonIdle.flare(a,f/120f);most=Math.max(most,now);
                assertTrue(now>=0&&now<=1);assertTrue(now-last<.23f&&last-now<.06f,CrimsonIdle.NAMES[a]+" by "+(now-last)+" in half a frame at "+f/120f);last=now;
            }
            assertEquals(0,last,.01,CrimsonIdle.NAMES[a]+" at its end");
            assertTrue(a==CrimsonIdle.LEAN?most==0:most>.4f,CrimsonIdle.NAMES[a]+" burns "+most);
        }
        assertTrue(CrimsonIdle.flare(CrimsonIdle.EPITAPH,CrimsonIdle.STRIKES)>.7f&&CrimsonIdle.flare(CrimsonIdle.EPITAPH,CrimsonIdle.STRIKES-.1f)<.01f,"with the blow");
        assertTrue(CrimsonIdle.flare(CrimsonIdle.ERASE,CrimsonIdle.GONE_FROM+.05f)>.95f,"with the time gone");
    }
}
