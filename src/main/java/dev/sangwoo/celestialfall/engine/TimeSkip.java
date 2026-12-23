package dev.sangwoo.celestialfall.engine;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Time erased out of the middle of what someone is doing (2.238.0, user request: '적은 시전자의 분신을 때렸을때 그 스킬의 모션이
 * 끊겨있어야함 … 러쉬를 날리는 시간을 삭제해서 끝러쉬만 조금 날리는거지 … 이걸 적이 사용하는 모든 스킬에 전부 적용해줘'): whoever strikes
 * King Crimson's clone (stand/KingCrimsonClone) finds the rest of the skill, or of the basic attack, they struck it with
 * gone but for its last fifth. A rush of five seconds that meets the clone a second in goes on from its fourth; the arm of
 * a single blow is being drawn back already. What would have struck in the time gone never did.
 * <p>
 * One device for everyone's attacks: a motion is taken on from where it is to {@link #from}, {@link #ticks} further.
 * <ul>
 * <li>Here, what still has blows or an end of its own to come on the server (a rush, an inhale, a cast of many strokes) is
 * taken on by its own class: a {@link Cast}, registered as its server side starts. What has struck its one blow by the
 * time it meets the clone has nothing more to do here. Nor have the basic attacks: their combo's rhythm stays as it is
 * (its user's client goes by the same machine: Swings, SwingPrediction), only their picture is taken on.</li>
 * <li>Every client near is told whose time it is (EngineNet.skipped) and takes on what it draws of their attacks
 * (client/engine/TimeSkips).</li>
 * </ul>
 * What stays in the world by itself (a formation, a tree, a mark, what was thrown) keeps its own time (user's choice:
 * '공격 동작만 끊음'). TimeSkipTest holds every attack to it: a new one that does not say how it takes a skip fails there,
 * and with it the build.
 */
public final class TimeSkip {
    private TimeSkip(){}
    /** What is left of a motion: one part in LEFT of its length (user's choice: '5분의 1 남김'). */
    public static final int LEFT=5;
    /** How far into a motion {@code length} ticks long it goes on from: its last fifth, a tick at the least. */
    public static int from(int length){return length-Math.max(1,Math.round(length/(float)LEFT));}
    /** How many ticks are gone from one {@code age} ticks into its {@code length}: none if it has not begun (below 0), or is as far as that by itself. */
    public static int ticks(long age,int length){return age<0?0:(int)Math.max(0,from(length)-age);}

    /** Something of a player's that goes on by itself on the server: blows still to come, or its end. */
    public interface Cast {
        /**
         * The time of {@code p} is erased at {@code now}: theirs, if one is on, goes on {@link TimeSkip#ticks} further (its
         * start that much sooner), the blows between never struck. Its news from then on names it by the start it had.
         */
        void skip(ServerPlayerEntity p,long now);
    }
    private static final List<Cast> CASTS=new ArrayList<>();
    /** Registers what of a character's goes on by itself on the server (as its server side starts). */
    public static void register(Cast c){if(!CASTS.contains(c))CASTS.add(c);}
    /** {@code p} struck King Crimson's clone: the time of what they are doing is erased at {@code now}, here and on every client near. */
    public static void skip(ServerPlayerEntity p,long now){
        for(var c:CASTS)c.skip(p,now);
        EngineNet.skipped(p,now);
    }
}
