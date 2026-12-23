package dev.sangwoo.celestialfall.client.engine;

import dev.sangwoo.celestialfall.engine.TimeSkip;
import java.util.ArrayList;
import java.util.List;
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
 * Every attack's class says so as it begins to draw one, heard or predicted ({@link #motion}, one line); what stays in
 * the world by itself, or strikes no one, does not (TimeSkipTest lists those, with why).
 */
public final class TimeSkips {
    private TimeSkips(){}
    /** How long after its length a motion is kept at the most (ticks): one told of late, or begun a few ticks on, is still here. */
    private static final int KEPT=100;
    private static final class Motion {
        final UUID user;final int length;final LongSupplier age;final IntConsumer on;int left;
        Motion(UUID user,int length,LongSupplier age,IntConsumer on){this.user=user;this.length=length;this.age=age;this.on=on;left=length+KEPT;}
    }
    private static final List<Motion> MOTIONS=new ArrayList<>();
    public static void initialize(){
        ClientTickEvents.START_CLIENT_TICK.register(mc->tick());
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->mc.execute(MOTIONS::clear));
    }
    /**
     * A motion of an attack of {@code user}'s begins to be drawn here, {@code length} ticks long. {@code age}: how many
     * ticks into it this client is now, below 0 while time cannot be erased out of it (it is over, or stopped short; or
     * this client predicted it and the server has not told of it yet: it began after the time erased then). {@code on}
     * takes its clock on by so many ticks.
     */
    public static void motion(UUID user,int length,LongSupplier age,IntConsumer on){MOTIONS.add(new Motion(user,length,age,on));}
    /** The time of {@code user} is erased (the server's word): what is drawn of their attacks goes on from its last fifth. */
    public static void skip(UUID user){
        for(var m:new ArrayList<>(MOTIONS)){
            if(!m.user.equals(user))continue;
            int n=TimeSkip.ticks(m.age.getAsLong(),m.length);
            if(n>0)m.on.accept(n);
        }
    }
    /** Those over long since are let go. */
    static void tick(){MOTIONS.removeIf(m->--m.left<=0);}
    /** For the tests: how many are kept. */
    static int kept(){return MOTIONS.size();}
    static void clear(){MOTIONS.clear();}
}
