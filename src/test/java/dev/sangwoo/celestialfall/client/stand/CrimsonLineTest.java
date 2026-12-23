package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.stand.CrimsonLine.Done;
import dev.sangwoo.celestialfall.client.stand.CrimsonLine.Look;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** The hands and the eyes of one King Crimson's H has caught, between them and their body (2.240.0, CrimsonLine): all of it comes, in its order, a second and a half later, and no key is ever left down. */
class CrimsonLineTest {
    private static final int LATE=30,W=87,E=69,LEFT=-1;
    private static Done d(double at,int key,int action){return new Done(at,key,key+1000,action,0);}
    private static List<Done> all(CrimsonLine l,double now){var out=new ArrayList<Done>();for(Done d;(d=l.next(now,true))!=null;)out.add(d);return out;}

    @Test void everythingComesAsMuchLater(){
        var l=new CrimsonLine(LATE);
        // (not caught: nothing waits)
        assertFalse(l.hand(d(1,W,CrimsonLine.DOWN)));assertTrue(l.down(W)&&!l.on());
        l.begins(null);assertTrue(l.on());
        var done=List.of(d(10.2,W,CrimsonLine.UP),d(10.4,E,CrimsonLine.DOWN),d(10.4,LEFT,CrimsonLine.DOWN),d(12,E,CrimsonLine.ON),d(13.9,E,CrimsonLine.UP));
        for(var x:done)assertTrue(l.hand(x));
        assertTrue(!l.down(W)&&l.down(LEFT)&&!l.down(E)&&l.waiting()==5);
        assertEquals(List.of(),all(l,40.19));assertEquals(done.subList(0,1),all(l,40.2));assertEquals(done.subList(1,3),all(l,41));
        // a tick that begins takes what was done before it, not what is done at that very moment
        assertNull(l.next(42,false));assertEquals(done.get(3),l.next(42.01,false));
        assertEquals(done.subList(4,5),all(l,99));assertEquals(0,l.waiting());
    }
    /** Free again, their body has the keys their hands have: what is told to it for that is what differs, and nothing else. */
    @Test void asTheyAreFreeTheKeysAreTheirs(){
        var random=new Random(7);
        for(int round=0;round<300;round++){
            var l=new CrimsonLine(LATE);var body=new java.util.TreeMap<Integer,Boolean>();double t=0;int[] keys={W,E,LEFT,70,71};var hands=new java.util.TreeSet<Integer>();
            boolean caught=false;
            for(int i=0;i<60;i++){
                t+=random.nextDouble()*4;
                if(i==15){l.begins(null);caught=true;}
                int k=keys[random.nextInt(keys.length)];int a=hands.contains(k)?random.nextInt(3)==0?CrimsonLine.ON:CrimsonLine.UP:CrimsonLine.DOWN;
                if(a==CrimsonLine.UP)hands.remove(k);else hands.add(k);
                var x=d(t,k,a);if(l.hand(x))assertTrue(caught);else body.put(k,a!=CrimsonLine.UP);
                if(caught)for(var y:all(l,t))body.put(y.key(),y.action()!=CrimsonLine.UP);
            }
            for(var y:l.ends(t)){
                assertNotEquals(y.action()!=CrimsonLine.UP,body.getOrDefault(y.key(),false),"told what it has already");
                body.put(y.key(),y.action()!=CrimsonLine.UP);
            }
            for(int k:keys)assertEquals(hands.contains(k),body.getOrDefault(k,false),"key "+k);
            assertTrue(!l.on()&&l.waiting()==0);
        }
    }
    /** A screen took their keys: nothing on its way comes, and none is down. */
    @Test void aScreenTakesThemAll(){
        var l=new CrimsonLine(LATE);l.hand(d(0,W,CrimsonLine.DOWN));l.begins(null);l.hand(d(1,E,CrimsonLine.DOWN));l.lets();
        assertTrue(l.on()&&l.waiting()==0&&l.hands().isEmpty()&&l.body().isEmpty());assertEquals(List.of(),all(l,99));assertEquals(List.of(),l.ends(5));
    }
    /** What their body holds as they are caught is told apart from what their hands do since. */
    @Test void whatItHeldAsTheyWereCaught(){
        var l=new CrimsonLine(LATE);l.hand(d(0,W,CrimsonLine.DOWN));l.begins(null);l.hand(d(1,W,CrimsonLine.UP));l.hand(d(2,E,CrimsonLine.DOWN));
        assertEquals(Map.of(W,W+1000),l.body());assertEquals(Map.of(E,E+1000),l.hands());
        all(l,31);assertEquals(Map.of(),l.body());all(l,32);assertEquals(Map.of(E,E+1000),l.body());
    }
    /** The eyes come as late, smoothly between the frames, the short way round; till then their body looks as it did. */
    @Test void theirEyesComeAsLate(){
        var l=new CrimsonLine(LATE);l.begins(new Look(100,170,0,4,.5,false));
        for(int i=1;i<=200;i++)l.looks(new Look(100+i*.25,(float)turn(170+i),(float)Math.sin(i*.1)*30,4,.5,i>100));
        for(double t=100;t<130;t+=.3)assertEquals(170,l.look(t).yaw(),1e-3);
        float was=170;
        for(double t=130;t<=179.9;t+=.13){
            var v=l.look(t);double i=(t-130)*4;
            assertEquals(0,Math.abs(turn(v.yaw()-(170+i))),1e-2);assertEquals(Math.sin(i*.1)*30,v.pitch(),.05);assertEquals(i>101||i<100?i>100:v.lock(),v.lock());
            assertTrue(Math.abs(turn(v.yaw()-was))<1);was=v.yaw();
        }
    }
    private static double turn(double a){a%=360;return a>=180?a-360:a<-180?a+360:a;}
}
