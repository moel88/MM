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
    @Test void nothingSeenIsNoWay(){
        assertNull(CrimsonTrail.way(List.of(),10,APART));
        assertNull(CrimsonTrail.way(seen(Vec3d.ZERO,0,0,6,CrimsonTrailTest::straight),10,APART),"it was not seen as it lands");
        // another body from then on (its stand went in and came out): only as far back as it is the same one
        var samples=seen(Vec3d.ZERO,0,0,11.5,CrimsonTrailTest::straight);
        for(int i=0;i<14;i++){var s=samples.get(i);samples.set(i,new CrimsonTrail.Sample(s.tick(),s.anchor(),s.feet(),s.yaw(),new float[][]{{0,1,0},{0,1,0}}));}
        var way=CrimsonTrail.way(samples,10,APART);assertTrue(way.ticks()[0]>=7-1e-6,"from "+way.ticks()[0]);
    }
}
