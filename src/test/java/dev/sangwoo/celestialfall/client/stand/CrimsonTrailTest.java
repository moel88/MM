package dev.sangwoo.celestialfall.client.stand;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleFunction;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;

/** The way of a blow to come (2.239.0, CrimsonTrail), read off the body that strikes it: what strikes, from where it was drawn back to where it lands. */
class CrimsonTrailTest {
    private static final double APART=.2;
    /** A body facing south (yaw 0: +z) at {@code feet}: its head's top, a hand hanging at its side, hair far up and behind, and its fist where {@code fist} has it. */
    private static List<CrimsonTrail.Sample> seen(Vec3d feet,float yaw,double from,double to,DoubleFunction<Vec3d> fist){
        var out=new ArrayList<CrimsonTrail.Sample>();
        for(double t=from;t<=to+1e-6;t+=.5){
            var f=fist.apply(t);
            out.add(new CrimsonTrail.Sample(t,feet,feet,yaw,new float[][]{{0,1.8f,.25f,.4f,.8f,0},{0,3.4f,9,(float)f.x,(float)f.y,(float)f.z,0,2,-.4f}}));
        }
        return out;
    }
    /** Drawn back to half a block behind, out to three before it at tick 10, and slower on past. */
    private static Vec3d straight(double t){
        double z=t<4?-t*.125:t<=10?-.5+3.5*(t-4)/6:3+.15*(t-10);return new Vec3d(.3,1.4,z);
    }
    @Test void itGoesFromWhereItIsDrawnBackToWhereItLands(){
        var way=CrimsonTrail.way(seen(Vec3d.ZERO,0,0,11.5,CrimsonTrailTest::straight),10,APART);
        assertNotNull(way);
        assertEquals(3,way.tip().z,1e-6);assertEquals(way.tip(),way.at()[way.lands()]);assertEquals(10,way.ticks()[way.lands()],1e-9);
        assertTrue(way.at()[0].z<-.25&&way.at()[0].z>-.51,"from "+way.at()[0]);
        for(int i=1;i<way.at().length;i++){
            assertEquals(APART,way.at()[i].distanceTo(way.at()[i-1]),1e-3);
            assertTrue(way.ticks()[i]>way.ticks()[i-1],"one after the other");
        }
        assertTrue(way.at()[way.at().length-1].z>3&&way.at()[way.at().length-1].z<=3.25,"and a little past it");
        assertEquals(way.at().length,way.ticks().length);
    }
    @Test void whatIsHighOverItOrFarAsideDoesNotStrike(){
        // (the hair, nine blocks before it, is over what may strike)
        var way=CrimsonTrail.way(seen(Vec3d.ZERO,0,0,11.5,CrimsonTrailTest::straight),10,APART);
        assertEquals(1.4,way.tip().y,1e-6);
        var aside=CrimsonTrail.way(seen(Vec3d.ZERO,0,0,11.5,t->straight(t).add(2,0,0)),10,APART);
        assertEquals(1.8,aside.tip().y,1e-6,"a fist two blocks to its side is not on its way: the head is what is furthest out");
    }
    @Test void aFistDrawnBackAtOnceGoesNoFurther(){
        var way=CrimsonTrail.way(seen(Vec3d.ZERO,0,0,11.5,t->t<=10?straight(t):straight(10-(t-10)*2)),10,APART);
        assertEquals(way.at().length-1,way.lands());
    }
    @Test void itIsWhereItsBodyIsAndTheWayItFaces(){
        var feet=new Vec3d(100,64,-30);float yaw=90;               // (west: -x)
        var way=CrimsonTrail.way(seen(feet,yaw,0,11.5,t->{var s=straight(t);return new Vec3d(-s.z,s.y,s.x);}),10,APART);
        assertEquals(97,way.tip().x,1e-4);assertEquals(65.4,way.tip().y,1e-4);assertEquals(90,way.yaw(),0);
        var a=CrimsonTrail.facing(90);assertEquals(-1,a.x,1e-9);assertEquals(0,a.z,1e-9);
    }
    @Test void aLongOneIsShownNearWhereItLands(){
        var way=CrimsonTrail.way(seen(Vec3d.ZERO,0,0,11.5,t->new Vec3d(0,1.2,t<=10?t*1.2:12)),10,APART);
        assertTrue(way.at()[0].distanceTo(way.tip())<=4.6&&way.at()[0].distanceTo(way.tip())>=4.2,"from "+way.at()[0]);
    }
    /** Where what strikes is at a moment on its way, and where the feet are of the one who strikes. */
    @Test void itIsKnownWhereItIsOnItsWay(){
        var feet=new Vec3d(5,70,2);var way=CrimsonTrail.way(seen(feet,0,0,11.5,CrimsonTrailTest::straight),10,APART);
        assertEquals(feet,way.feet());
        assertEquals(0,way.at(10).distanceTo(way.tip()),1e-6);assertEquals(0,way.at(-5).distanceTo(way.at()[0]),1e-6);assertEquals(0,way.at(99).distanceTo(way.at()[way.at().length-1]),1e-6);
        Vec3d last=way.at(way.ticks()[0]);
        for(double t=way.ticks()[0];t<=10;t+=.05){var at=way.at(t);assertTrue(at.z>=last.z-1e-6&&at.distanceTo(last)<.08,"it goes on and does not jump: "+t);last=at;}
        assertEquals(2+straight(8).z,way.at(8).z,.12);
    }
    /** How much of the one who strikes is the arm: a body's own as far as it reaches; a stand's about the same for every stand, but as long as the fingers it stretches out. */
    @Test void howLongTheArmIs(){
        for(double out:new double[]{1.2,3}){
            // (its own hand, or the blade in it)
            var samples=new ArrayList<CrimsonTrail.Sample>();
            for(double t=0;t<=11.5;t+=.5)samples.add(new CrimsonTrail.Sample(t,Vec3d.ZERO,Vec3d.ZERO,0,new float[][]{{0,1.8f,.25f,.2f,1.4f,(float)(out*Math.min(1,t/10))},{}}));
            float limb=CrimsonTrail.way(samples,10,APART).limb();
            if(out<2)assertTrue(limb>=CrimsonTrail.SHORT&&limb<1.3f,"a fist by the body: "+limb);else assertEquals(CrimsonTrail.LONG,limb,1e-6,"a blade's point three blocks out");
        }
        for(double out:new double[]{1.2,4}){
            var samples=new ArrayList<CrimsonTrail.Sample>();
            for(double t=0;t<=11.5;t+=.5){
                // its body a block and a half before its user, a fist or its fingers going out from it
                float z=1.5f+(float)(out*Math.min(1,t/10));var spots=new float[60];
                for(int i=0;i<19;i++){spots[i*3]=.2f*(i%3-1);spots[i*3+1]=1+.08f*i;spots[i*3+2]=1.5f;}
                spots[57]=.2f;spots[58]=1.5f;spots[59]=z;
                samples.add(new CrimsonTrail.Sample(t,Vec3d.ZERO,Vec3d.ZERO,0,new float[][]{{0,1.8f,.25f},spots}));
            }
            var way=CrimsonTrail.way(samples,10,APART);assertEquals(1.5+out,way.tip().z,1e-5);
            if(out<2)assertEquals(CrimsonTrail.STAND,way.limb(),1e-6);else assertTrue(way.limb()>3&&way.limb()<4,"its fingers and its arm: "+way.limb());
        }
    }
    /** Only the arm is left of a blow: its middle goes through its fist and its forearm, near enough that the head over it is not it; where they are not seen, back to the body, and wider. */
    @Test void onlyTheArmIsLeft(){
        for(double turned:new double[]{0,.5}){
            // a stand's forearm (a fifth of a block about its middle) out before it to the fist, coming in from the side; its head and its chest a block behind
            var samples=new ArrayList<CrimsonTrail.Sample>();Vec3d along=new Vec3d(-turned,0,-1).normalize();
            for(double t=0;t<=11.5;t+=.5){
                var spots=new float[3*58];var fist=new Vec3d(.3,1.5,1+1.2*Math.min(1,t/10));
                for(int i=0;i<48;i++){var c=fist.add(along.multiply(.1*(i/4))).add(i%2==0?.15:-.15,i/2%2==0?.15:-.15,0);spots[i*3]=(float)c.x;spots[i*3+1]=(float)c.y;spots[i*3+2]=(float)c.z;}
                for(int i=48;i<58;i++){spots[i*3]=.05f*(i-53);spots[i*3+1]=1.2f+.09f*(i-48);spots[i*3+2]=.3f;}
                samples.add(new CrimsonTrail.Sample(t,Vec3d.ZERO,Vec3d.ZERO,0,new float[][]{{0,1.8f,.25f},spots}));
            }
            var way=CrimsonTrail.way(samples,10,APART);
            for(double t:new double[]{8,10,11}){
                var arm=way.arm(t);assertEquals(CrimsonTrail.FIST,arm.thick(),0);assertEquals(0,arm.widens(),0);assertEquals(1,arm.back().length(),1e-6);
                assertTrue(arm.back().dotProduct(along)>.985,"along the forearm at "+t+": "+arm.back());
                // from the fist to the elbow the middle of the forearm is the line's, and every corner of it is of the arm
                Vec3d fist=new Vec3d(.3,1.5,1+1.2*Math.min(1,t/10)),tip=samples.get((int)(t*2)).at(CrimsonGhost.STAND,tipOf(samples.get((int)(t*2))));
                for(double d=0;d<=.9;d+=.1)for(int k=0;k<4;k++){
                    Vec3d o=fist.add(along.multiply(d)).add(k%2==0?.15:-.15,k<2?.15:-.15,0).subtract(tip.add(arm.from()));
                    assertTrue(o.subtract(arm.back().multiply(o.dotProduct(arm.back()))).length()<CrimsonTrail.FIST,"it is of the arm "+d+" back at "+t);
                }
            }
        }
        var few=CrimsonTrail.way(seen(Vec3d.ZERO,0,0,11.5,CrimsonTrailTest::straight),10,APART).arm(10);
        assertEquals(1,few.back().length(),1e-6);assertTrue(few.back().z<-.5,"back to the body: "+few.back());assertTrue(few.widens()>0);
    }
    /** The corner of a stand furthest out south of it. */
    private static int tipOf(CrimsonTrail.Sample s){
        var c=s.spots()[CrimsonGhost.STAND];int at=0;for(int i=0;i<c.length;i+=3)if(c[i+2]>c[at+2])at=i;return at;
    }
    /** The ground a far-reaching blow passes over: a row the way it goes; of one that sweeps the bow of its end; a ring of one that goes all round. */
    @Test void theGroundItPassesOver(){
        var feet=new Vec3d(10,64,-4);
        var row=CrimsonTrail.tiles(feet,90,10,0);
        assertTrue(row.size()>=8&&row.size()<=9,"a square a block or so: "+row.size());float before=-1;
        for(var t:row){
            assertEquals(-4,t.at().z,1e-6);assertTrue(t.at().x<10-1.2&&t.at().x>=0,"west, within its reach");assertEquals(-1,t.out().x,1e-9);
            assertTrue(t.along()>before&&t.along()<=1);before=t.along();
        }
        var bow=CrimsonTrail.tiles(feet,0,8.5,100);int ends=0;double widest=0;
        for(var t:bow){
            var d=t.at().subtract(feet);assertTrue(d.horizontalLength()<=8.5+1e-6&&t.along()>0&&t.along()<=1);assertEquals(0,d.normalize().distanceTo(t.out()),1e-6);
            if(d.horizontalLength()>8.4){ends++;widest=Math.max(widest,Math.abs(Math.toDegrees(Math.atan2(-d.x,d.z))));}
        }
        assertTrue(ends>=18,"the bow of its end: "+ends);assertEquals(100,widest,1e-3);
        var ring=CrimsonTrail.tiles(feet,0,4,180);
        for(int i=0;i<ring.size();i++)for(int j=0;j<i;j++)assertTrue(ring.get(i).at().distanceTo(ring.get(j).at())>.6,"no two of them in one place");
        for(double reach:new double[]{0,1,3,24})for(int wide:new int[]{0,45,180})assertTrue(CrimsonTrail.tiles(feet,0,reach,wide).size()<=CrimsonTrail.TILES);
    }
    @Test void nothingSeenIsNoWay(){
        assertNull(CrimsonTrail.way(List.of(),10,APART));
        assertNull(CrimsonTrail.way(seen(Vec3d.ZERO,0,0,6,CrimsonTrailTest::straight),10,APART),"it was not seen as it lands");
        // another body from then on (its stand went in and came out): only as far back as it is the same one
        var samples=seen(Vec3d.ZERO,0,0,11.5,CrimsonTrailTest::straight);
        for(int i=0;i<14;i++){var s=samples.get(i);samples.set(i,new CrimsonTrail.Sample(s.tick(),s.anchor(),s.feet(),s.yaw(),new float[][]{{0,1,0},{0,1,0}}));}
        var way=CrimsonTrail.way(samples,10,APART);assertTrue(way.ticks()[0]>=7-1e-6,"from "+way.ticks()[0]);
    }
}
