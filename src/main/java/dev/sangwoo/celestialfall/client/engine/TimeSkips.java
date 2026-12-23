package dev.sangwoo.celestialfall.client.engine;

import dev.sangwoo.celestialfall.engine.TimeSkip;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntConsumer;
import java.util.function.LongSupplier;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

/**
 * What this client draws of everyone's attacks, for the time erased out of them (2.238.0, engine.TimeSkip): whoever
 * strikes King Crimson's clone, the motion of theirs that is on here goes on from its last fifth at once. All they draw is
 * a function of the clock each motion keeps (seconds since it began), so taking that clock on cuts the picture, its
 * effects and its cues together; nothing between is seen or heard.
 * <p>
 * Every attack's class says so as it begins to draw one, heard or predicted, in one line: a basic attack, or a skill
 * whose server side is taken on too ({@link #motion}); a skill of a single blow, which has nothing left to do on the
 * server once it has landed ({@link #blow}). What stays in the world by itself, or strikes no one, does not (TimeSkipTest
 * lists those, with why).
 */
public final class TimeSkips {
    private TimeSkips(){}
    /** How long after its length a motion is kept at the most (ticks): one told of late, or begun a few ticks on, is still here. */
    private static final int KEPT=100;
    /** How long before a single blow lands here the server's may have, by how the line jitters (ticks). */
    private static final int EARLY=4;
    /** {@code contact}: the tick a single blow lands on ({@link #blow}); -1: none told ({@link #motion}). */
    private static final class Motion {
        final UUID user;final int contact,length;final LongSupplier age;final IntConsumer on;int left;
        Motion(UUID user,int contact,int length,LongSupplier age,IntConsumer on){this.user=user;this.contact=contact;this.length=length;this.age=age;this.on=on;left=length+KEPT;}
    }
    private static final List<Motion> MOTIONS=new ArrayList<>();
    /** Until when (this class's ticks) the server holds each one whose single blow's end was erased here ({@link #held}). */
    private static final Map<UUID,Long> HELD=new HashMap<>();
    private static long now;
    public static void initialize(){
        ClientTickEvents.START_CLIENT_TICK.register(mc->tick());
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->mc.execute(TimeSkips::clear));
    }
    /**
     * A motion of an attack of {@code user}'s begins to be drawn here, {@code length} ticks long. {@code age}: how many
     * ticks into it this client is now, below 0 while time cannot be erased out of it (it is over, or stopped short; or
     * this client predicted it and the server has not told of it yet: it began after the time erased then). {@code on}
     * takes its clock on by so many ticks.
     */
    public static void motion(UUID user,int length,LongSupplier age,IntConsumer on){MOTIONS.add(new Motion(user,-1,length,age,on));}
    /**
     * The same of a skill of a single blow, landing {@code contact} ticks in, whose class on the server is not taken on
     * (it has nothing left to do there but wait for its end): time is erased only out of one whose blow has landed (one
     * still to come lands on the server when it would have: what struck the clone was something else of theirs), and its
     * user, held there until the end it would have had, begins nothing here on their own word till then ({@link #held}).
     */
    public static void blow(UUID user,int contact,int length,LongSupplier age,IntConsumer on){MOTIONS.add(new Motion(user,contact,length,age,on));}
    /** The time of {@code user} is erased (the server's word): what is drawn of their attacks goes on from its last fifth. */
    public static void skip(UUID user){
        var did=new StringBuilder();
        for(var m:new ArrayList<>(MOTIONS)){
            if(!m.user.equals(user))continue;
            long age=m.age.getAsLong();
            int n=m.contact>=0&&age<m.contact-EARLY?0:TimeSkip.ticks(age,m.length);
            if(age>=0)did.append(' ').append(age).append('>').append(age+Math.max(0,n)).append('/').append(m.length);
            if(n<=0)continue;
            m.on.accept(n);
            if(m.contact>=0)HELD.merge(user,now+m.length-age,Math::max);
        }
        skips++;last=user+did.toString();
    }
    /** For the capture tools and the checks: how many times time was erased here, and the last: whose, and each motion of theirs that was on ("from>to/length", ticks). */
    public static int skips;public static String last="";
    /** For the same: every motion of {@code user}'s that is on here, "its age/its length" (ticks). */
    public static String describe(UUID user){
        var s=new StringBuilder();
        for(var m:MOTIONS)if(m.user.equals(user)){long age=m.age.getAsLong();if(age>=0&&age<m.length)s.append(s.isEmpty()?"":" ").append(age).append('/').append(m.length);}
        return s.isEmpty()?"none":s.toString();
    }
    /**
     * Whether the server still holds {@code user} in a single blow whose end was erased here: their client begins nothing
     * ahead of the server's word then (it would take it back; EngineClient.free), and leaves their presses to the server.
     */
    public static boolean held(UUID user){var until=HELD.get(user);return until!=null&&now<until;}
    /** Those over long since are let go. */
    static void tick(){now++;MOTIONS.removeIf(m->--m.left<=0);HELD.values().removeIf(until->now>=until);}
    /** For the tests: how many are kept. */
    static int kept(){return MOTIONS.size();}
    static void clear(){MOTIONS.clear();HELD.clear();}
}
