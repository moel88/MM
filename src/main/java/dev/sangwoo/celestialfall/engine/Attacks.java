package dev.sangwoo.celestialfall.engine;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * The characters' basic attacks on the server's side of the engine (2.158.0, Swings): whose attack a press is, and
 * when it counts. A press of the attack key comes in the engine's input with the world time its client showed; it is
 * judged on its presser's clock (Swings.at), as far after the swing under way's start as it was after that swing's
 * start there. One that counts later than now (it came sooner than the press before, as the round trip goes) waits
 * here until then ({@link #tick}); the presses of a player are taken in the order they came. Each is answered as it
 * is taken (CombatManager: the number of the last input gone through, and the swing as the server has it).
 */
public final class Attacks {
    private Attacks(){}
    /** A character's basic attack on the server. */
    public interface Attack {
        /** Whether {@code p}'s attack key is this attack now. */
        boolean attacks(ServerPlayerEntity p);
        /** The swing a press of {@code p}'s at {@code now} is judged against: {its start here, its start on its presser's clock (negative: none)}; null if none (no combo open). */
        long[] anchor(ServerPlayerEntity p,long now);
        /** A press counted at {@code t} (made at {@code pressed} on its presser's clock; negative: none): whether a swing began or it is kept for the next. */
        boolean press(ServerPlayerEntity p,long t,long pressed);
        /** The swing as the server has it now (for the answer to a press). */
        Swings.Told told(ServerPlayerEntity p);
    }
    private static final List<Attack> ATTACKS=new ArrayList<>();
    /** Registers a character's basic attack (as its server side starts). */
    public static void register(Attack a){if(!ATTACKS.contains(a))ATTACKS.add(a);}
    /** The basic attack {@code p}'s attack key is now (null: bare hands, or none). */
    public static Attack of(ServerPlayerEntity p){for(var a:ATTACKS)if(a.attacks(p))return a;return null;}

    /** A press waiting until it counts: its number, when it counts, when it was made there. */
    private record Waiting(int seq,long t,long pressed){}
    private static final Map<UUID,ArrayDeque<Waiting>> WAITING=new HashMap<>();
    /** How a press was taken: its number and whether it went through. */
    public record Taken(int seq,boolean ok){}

    /**
     * A press of {@code p}'s, number {@code seq}, made at {@code pressed} on its client's clock, reaching the server at
     * {@code now}: taken now (its answer), or left waiting until it counts (null; {@link #tick} takes it then).
     */
    public static Taken press(ServerPlayerEntity p,Attack a,int seq,long now,long pressed){
        var queue=WAITING.get(p.getUuid());
        long[] anchor=a.anchor(p,now);
        long t=Swings.at(now,pressed,anchor==null?0:anchor[0],anchor==null?-1:anchor[1]);
        // (as it comes if it would count more than SLACK on, its swing's news being stale)
        if(t>now+Swings.SLACK)t=now;
        if(t>now||queue!=null&&!queue.isEmpty()){
            WAITING.computeIfAbsent(p.getUuid(),k->new ArrayDeque<>()).addLast(new Waiting(seq,Math.max(t,now),pressed));
            return null;
        }
        return new Taken(seq,a.press(p,t,pressed));
    }
    /** The presses of {@code p}'s that count by {@code now}, taken in order (their answers, the last one last). */
    public static List<Taken> tick(ServerPlayerEntity p,long now){
        var queue=WAITING.get(p.getUuid());
        if(queue==null||queue.isEmpty())return List.of();
        List<Taken> out=new ArrayList<>();
        var a=of(p);
        while(!queue.isEmpty()&&queue.peekFirst().t()<=now){
            var w=queue.removeFirst();
            out.add(new Taken(w.seq(),a!=null&&a.press(p,w.t(),w.pressed())));
        }
        if(queue.isEmpty())WAITING.remove(p.getUuid());
        return out;
    }
    public static void leave(UUID id){WAITING.remove(id);}
    public static void clear(){WAITING.clear();}
}
