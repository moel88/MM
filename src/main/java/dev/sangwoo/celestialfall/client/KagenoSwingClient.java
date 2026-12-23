package dev.sangwoo.celestialfall.client;

import dev.sangwoo.celestialfall.client.engine.EngineClient;
import dev.sangwoo.celestialfall.client.engine.SwingClient;
import dev.sangwoo.celestialfall.engine.SwingPrediction;
import dev.sangwoo.celestialfall.stand.KagenoRules;
import dev.sangwoo.celestialfall.stand.KagenoSwings;
import dev.sangwoo.celestialfall.stand.StandManager;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;

/**
 * Kageno's sword (M1) as its user's client predicts it (2.158.0: on the combat engine, engine.Swings). A press begins
 * the next hit here the frame the key goes down (KagenoSwings, the server's very machine, on this client's clock), drawn
 * as any hit of his is (a cast: its body, its sword's effects, its sound) under an id of this client's own; the press
 * goes in the engine's input with its number and this client's time, and the server judges it on that clock. As the
 * server's news of each hit comes ({@link #heard}), the hit drawn here that it is takes the server's id
 * (its later news, and its stop, go to the hit drawn here); one the server began that this client never drew is drawn
 * from its word, as before, and the prediction takes it up; one drawn here the server never came to stops short.
 */
public final class KagenoSwingClient {
    private KagenoSwingClient(){}
    static final SwingClient.Kind PREDICTED=SwingClient.register(new SwingClient.Kind("kageno",new KagenoSwings(),new SwingClient.Hooks(){
        @Override public boolean mine(){var mc=MinecraftClient.getInstance();return MapClient.enabled()&&StandManager.kageno(mc.player);}
        @Override public boolean able(){var mc=MinecraftClient.getInstance();return StandManager.kageno(mc.player)&&CombatClient.combatInput()&&EngineClient.free();}
        @Override public void prepare(dev.sangwoo.celestialfall.engine.Swings.Machine m){((KagenoSwings)m).able=able();}
        @Override public void draw(int swing,long start){predicted(swing,start);}
        @Override public void stop(int swing,long start){undo(swing,start);}
    }));
    /** A hit of the local player's the server told of: the hit drawn here it is (null: none), and when it was heard (this client's world tick). */
    private record Heard(UUID here,long at){}
    /** The server's hits of the local player's lately heard, by the server's id (kept a while past their end: a late word of one goes to the hit drawn here, or nowhere). */
    private static final Map<UUID,Heard> HEARD=new HashMap<>();
    /** Each predicted hit's start on this client's world clock, by its id here. */
    private static final Map<UUID,Long> HERE=new HashMap<>();
    private static KagenoSwings machine(){return (KagenoSwings)PREDICTED.machine;}

    /** The attack key, held or pressed: the hit begun here at once and the press sent (a server without the engine: asked as before). */
    static void press(){if(!EngineClient.swing(PREDICTED))StandClient.send(KagenoRules.M1);}

    /** A hit the prediction began here now, at {@code start} on this client's world clock: drawn at once, the way he faces. */
    static void predicted(int combo,long start){
        var mc=MinecraftClient.getInstance();if(mc.player==null||mc.world==null||combo<1||combo>4)return;
        UUID id=UUID.randomUUID();
        var cast=new StandClient.Cast(id,mc.player.getUuid(),mc.world.getRegistryKey().getValue(),KagenoRules.M1,combo,start,start,StandClient.ticks(),mc.player.getPos(),MathHelper.wrapDegrees(mc.player.getYaw()),List.of());
        HERE.put(id,start);
        StandClient.acceptCast(cast);
    }
    /** A hit drawn here the server never came to: it stops short. */
    static void undo(int combo,long start){
        for(var e:HERE.entrySet()){
            var c=StandClient.CASTS.get(e.getKey());
            if(c!=null&&c.combo()==combo&&e.getValue()==start){StandClient.CASTS.remove(c.id());KagenoAudio.stop(c.id());}
        }
    }
    /** (2.238.0) Whether the hit with this id is one drawn here that the server has not told of yet (time erased before its word is not out of it: engine/TimeSkips). */
    static boolean waiting(UUID id){
        if(!HERE.containsKey(id))return false;
        for(var h:HEARD.values())if(id.equals(h.here()))return false;
        return true;
    }
    private static UUID drawnAt(long start,int combo){
        for(var e:HERE.entrySet()){var c=StandClient.CASTS.get(e.getKey());if(c!=null&&c.combo()==combo&&e.getValue()==start)return c.id();}
        return null;
    }

    /**
     * The server's news of a cast (as it came): for the local player's own hits, predicted here, the hit drawn here that
     * it is (the server's id known for it from now on), or the server's own to draw (one this client never drew, the
     * prediction taking it up), or none (one drawn here and over already). Anything else as it came.
     */
    static StandClient.Cast heard(MinecraftClient mc,StandClient.Cast c){
        if(c.skill()!=KagenoRules.M1||mc.player==null||mc.world==null||!mc.player.getUuid().equals(c.caster())||EngineClient.swinging()!=PREDICTED)return c;
        long now=mc.world.getTime();
        var h=HEARD.get(c.id());
        if(h!=null)return h.here()==null?c:as(c,h.here());
        long here=PREDICTED.began(c.combo(),c.start(),KagenoSwings.mayHit(c.combo(),c.start()),now);
        if(here!=SwingPrediction.NONE&&here!=SwingPrediction.UPCOMING){
            var drawn=drawnAt(here,c.combo());
            HEARD.put(c.id(),new Heard(drawn,now));
            // (the hit drawn here is over already, its word late: nothing more of it is drawn)
            return drawn==null?null:as(c,drawn);
        }
        // never drawn here: drawn from the server's word, as before, and the prediction takes it up
        PREDICTED.prediction.adopted(c.combo(),PREDICTED.prediction.here(c.start()),false,now);
        HEARD.put(c.id(),new Heard(null,now));
        return c;
    }
    /** The server's word of a cast, as the hit drawn here with id {@code here} (its targets and aims; its clock the one here). */
    private static StandClient.Cast as(StandClient.Cast c,UUID here){
        return new StandClient.Cast(here,c.caster(),c.dimension(),c.skill(),c.combo(),c.start(),c.serverNow(),c.received(),c.origin(),c.yaw(),c.targets(),c.aims());
    }
    /**
     * The server stopped a cast (its id there): the id of the cast here it is. One of the local player's hits drawn here
     * stopped short there (its user struck): the machine's hit too (it holds the input no longer), the combo where it was.
     */
    static UUID stopped(MinecraftClient mc,UUID id){
        var h=HEARD.get(id);
        if(h==null)return id;
        if(h.here()==null)return id;
        var start=HERE.get(h.here());var c=StandClient.CASTS.get(h.here());
        if(start!=null&&c!=null&&mc.world!=null&&machine().combo==c.combo()&&machine().start==start&&c.age(0)<KagenoRules.DURATION[KagenoRules.M1]-2)machine().stop(mc.world.getTime());
        return h.here();
    }
    /** Each tick: what is long over is let go. */
    static void tick(MinecraftClient mc){
        if(mc.world==null)return;long now=mc.world.getTime();
        HERE.keySet().removeIf(id->!StandClient.CASTS.containsKey(id));
        HEARD.values().removeIf(h->dev.sangwoo.celestialfall.engine.CastPrediction.over(now,h.at(),60));
    }
    static void clear(){HEARD.clear();HERE.clear();}
    /** Registers the prediction (as the client starts). */
    static void initialize(){}
}
