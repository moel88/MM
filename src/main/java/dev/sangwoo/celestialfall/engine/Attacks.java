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

    /**
     * (2.159.0) A character's skill on the server's side of the engine: its key's press comes in the engine's input
     * (EngineNet.SKILL, with the key's code, its flags and what it aims at), numbered and with the world time its client
     * showed, as an attack's does, and goes in the same line as its presser's attacks (taken in the order they came).
     */
    public interface Skill {
        /** Whether {@code p}'s key {@code code} (Skills) is this skill now. */
        boolean skills(ServerPlayerEntity p,int code);
        /**
         * Whether a press is judged on its presser's clock against the swing under way, as an attack's (the skills a
         * stand's punches give way to or wait for: one made in time counts in time); else it counts as it comes.
         */
        default boolean anchored(){return false;}
        /** A press counted at {@code t} (made at {@code pressed} on its presser's clock; negative: none), with its flags and what it aims at: whether it began (or was kept for when it may). */
        boolean press(ServerPlayerEntity p,int code,int flags,long t,long pressed,byte[] payload);
        /** A held skill's key let go, counted at {@code t} (as it comes: a blow landed cannot be taken back). */
        default void release(ServerPlayerEntity p,int code,long t,long pressed){}
    }
    private static final List<Skill> SKILLS=new ArrayList<>();
    /** Registers a character's skill (as its server side starts). */
    public static void register(Skill s){if(!SKILLS.contains(s))SKILLS.add(s);}
    /** The skill {@code p}'s key {@code code} is now (null: none). */
    public static Skill skill(ServerPlayerEntity p,int code){for(var s:SKILLS)if(s.skills(p,code))return s;return null;}

    /**
     * A press waiting until it counts: its number, when it counts, when it was made there; (2.159.0) for a skill's, the
     * skill, its key's code, whether it was let go, its flags and what it aims at (null for an attack's).
     */
    private record Waiting(int seq,long t,long pressed,Skill skill,int code,boolean up,int flags,byte[] payload){
        Waiting(int seq,long t,long pressed){this(seq,t,pressed,null,0,false,0,null);}
    }
    private static final Map<UUID,ArrayDeque<Waiting>> WAITING=new HashMap<>();
    /** How a press was taken: its number and whether it went through. */
    public record Taken(int seq,boolean ok){}

    /** (2.241.0) The attack each one here began last: its key's code (SkillKeys), 0 a basic attack. */
    private static final Map<UUID,Integer> LAST=new HashMap<>();
    /** {@code by} has begun an attack: a skill's key's code, or 0 for a basic attack. Every press taken here says so by itself; a boss's mind, which presses no key, tells of its great ones. */
    public static void began(net.minecraft.entity.LivingEntity by,int code){int c=noted(code);if(c>=0)LAST.put(by.getUuid(),c);}
    /**
     * What a key's code is noted as: a skill's as it is (E to H); a basic attack that comes in as a skill does, with a code
     * beyond the keys' (SkillKeys.BACK, Lee So-sang's swords on her formation), as the basic attack it is (0); and one that
     * is no attack (Z, Q, F, P) not at all (-1: what was begun last stays).
     */
    static int noted(int code){return code<=SkillKeys.H?code:code>SkillKeys.P?0:-1;}
    /**
     * Whether the last attack {@code by} began is one of a character's two great ones: G, the ultimate, or H, the area
     * attack (the keys' concept every character follows: CLAUDE.md). What may be turned aside asks it of whoever a blow
     * comes from (KingCrimsonHeavy.bats).
     */
    public static boolean great(net.minecraft.entity.LivingEntity by){int code=last(by);return code==SkillKeys.G||code==SkillKeys.H;}
    /** (2.242.0) The key's code of the attack {@code by} began last (0: a basic attack, or none yet). */
    public static int last(net.minecraft.entity.LivingEntity by){return LAST.getOrDefault(by.getUuid(),0);}
    /** What {@code p} was said to have begun did not begin after all: the one before it ({@code before}, null: none) is their last still. */
    private static void still(ServerPlayerEntity p,Integer before){if(before==null)LAST.remove(p.getUuid());else LAST.put(p.getUuid(),before);}
    /** A basic attack's press, taken (told of before it begins, as a skill's is: {@link #take}). */
    private static boolean basic(ServerPlayerEntity p,Attack a,long t,long pressed){
        Integer before=LAST.get(p.getUuid());began(p,0);
        boolean did=a.press(p,t,pressed);if(!did)still(p,before);return did;
    }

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
        return new Taken(seq,basic(p,a,t,pressed));
    }
    /**
     * (2.159.0) A skill's press of {@code p}'s ({@code up}: its key let go), number {@code seq}, made at {@code pressed}
     * on its client's clock, reaching the server at {@code now}: taken now (its answer), or left waiting behind the
     * presses before it or until it counts (null; {@link #tick} takes it then). A skill judged on its presser's clock
     * ({@link Skill#anchored}) counts against the swing under way as an attack's press does; the rest, and every
     * release, count as they come.
     */
    public static Taken skill(ServerPlayerEntity p,Skill s,boolean up,int code,int flags,byte[] payload,int seq,long now,long pressed){
        var queue=WAITING.get(p.getUuid());
        long t=now;
        if(!up&&s.anchored()){
            var a=of(p);long[] anchor=a==null?null:a.anchor(p,now);
            t=Swings.at(now,pressed,anchor==null?0:anchor[0],anchor==null?-1:anchor[1]);
            if(t>now+Swings.SLACK)t=now;
        }
        if(t>now||queue!=null&&!queue.isEmpty()){
            WAITING.computeIfAbsent(p.getUuid(),k->new ArrayDeque<>()).addLast(new Waiting(seq,Math.max(t,now),pressed,s,code,up,flags,payload));
            return null;
        }
        return new Taken(seq,take(p,s,up,code,flags,payload,t,pressed));
    }
    private static boolean take(ServerPlayerEntity p,Skill s,boolean up,int code,int flags,byte[] payload,long t,long pressed){
        if(up){s.release(p,code,t,pressed);dev.sangwoo.celestialfall.stand.KingCrimsonEpitaph.used(p,code,flags,true);return true;}
        // (2.241.0) told of before it begins: what it takes hold of as it does (Kageno's R) asks of this one, not of the one before
        Integer before=LAST.get(p.getUuid());began(p,code);
        boolean did=s.press(p,code,flags,t,pressed,payload);
        // (2.240.0) what is foretold of one King Crimson's Epitaph has caught is held to what they do
        if(did)dev.sangwoo.celestialfall.stand.KingCrimsonEpitaph.used(p,code,flags,false);else still(p,before);
        return did;
    }
    /** The presses of {@code p}'s that count by {@code now}, taken in order (their answers, the last one last). */
    public static List<Taken> tick(ServerPlayerEntity p,long now){
        var queue=WAITING.get(p.getUuid());
        if(queue==null||queue.isEmpty())return List.of();
        List<Taken> out=new ArrayList<>();
        var a=of(p);
        while(!queue.isEmpty()&&queue.peekFirst().t()<=now){
            var w=queue.removeFirst();
            // (2.159.0) a skill's press as its skill is now (the stand put away since: none)
            if(w.skill()!=null){var s=w.skill().skills(p,w.code())?w.skill():skill(p,w.code());out.add(new Taken(w.seq(),s!=null&&take(p,s,w.up(),w.code(),w.flags(),w.payload(),w.t(),w.pressed())));continue;}
            out.add(new Taken(w.seq(),a!=null&&basic(p,a,w.t(),w.pressed())));
        }
        if(queue.isEmpty())WAITING.remove(p.getUuid());
        return out;
    }
    public static void leave(UUID id){WAITING.remove(id);LAST.remove(id);}
    public static void clear(){WAITING.clear();LAST.clear();}
}
