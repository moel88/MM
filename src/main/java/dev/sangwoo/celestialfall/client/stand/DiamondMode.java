package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.BotandCamera;
import dev.sangwoo.celestialfall.client.CombatClient;
import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.engine.Prediction;
import dev.sangwoo.celestialfall.engine.SkillKeys;
import dev.sangwoo.celestialfall.stand.CrazyDiamondMode;
import dev.sangwoo.celestialfall.stand.CrazyDiamondRules;
import dev.sangwoo.celestialfall.stand.StandHolder;
import dev.sangwoo.celestialfall.stand.StandManager;
import dev.sangwoo.celestialfall.xchara.HackToggles;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import org.lwjgl.glfw.GLFW;

/**
 * Crazy Diamond's restoration mode as the clients see it (2.172.0; the server's CrazyDiamondMode, the rules in
 * CrazyDiamondRules). Its user's Y turns it here at once (as X Chara's hack turns: HackToggles, the mode drawn here being
 * the tracked bit turned once more for each press on its way), held to the bit once the server turns it, turned back if
 * it does not. Every client sees every Crazy Diamond's mode by the bit (StandHolder.botand$isRestoring).
 * <p>
 * As it changes ({@link #tick}, and at the press for its user), its aura and its user's go from pink to yellow or back
 * over {@link #TURN} ({@link #amount}: StandAuraLayer), flaring as it turns ({@link #flare}), the stand's light bursts
 * round it in its new colour (DiamondModeFx) and the switch is heard ({@link #SOUND}, the user's recording: loud for its
 * user, fading out to 40 blocks for the rest). One that comes into sight already in it shows it with no turn.
 */
public final class DiamondMode {
    private DiamondMode(){}
    /** How long its aura takes from one colour to the other (seconds), and how long its flare and burst last. */
    static final float TURN=.3f,BURST=.6f;
    /** The switch's sound (the user's recording, tools/stand/cut_diamond_mode.py). */
    static final String SOUND="crazy_diamond_mode";
    /** The local player's turns predicted here. */
    static final HackToggles TOGGLES=new HackToggles();
    /** Its presses on the engine (what it did, its answer): one the server did not take is turned back here. */
    static final dev.sangwoo.celestialfall.engine.CastPrediction PREDICTION=dev.sangwoo.celestialfall.client.engine.EngineClient.register(
        new dev.sangwoo.celestialfall.engine.CastPrediction("crazy_diamond_mode",here->{if(TOGGLES.refused(here))refresh();}));
    /** Each one's mode as last drawn here and when it last changed (this client's clock, ticks), and when they were last seen. */
    private static final class Turn {boolean on;float changed=-1e6f,seen;}
    private static final Map<UUID,Turn> TURNS=new HashMap<>();
    /** For the checks: the switches heard here ("name on|off at volume", the last 64), and how many in all. */
    static final List<String> HEARD=new ArrayList<>();
    public static int heardCount;
    public static List<String> heard(){return java.util.Collections.unmodifiableList(HEARD);}
    private static Object world;
    private static boolean heldY;

    public static void initialize(){
        ClientTickEvents.END_CLIENT_TICK.register(DiamondMode::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->mc.execute(DiamondMode::clear));
    }
    static void clear(){TURNS.clear();TOGGLES.clear();PREDICTION.clear();world=null;heldY=false;}
    /** This client's clock (ticks, with the frame's share of one). */
    static float clock(float delta){return StandRush.ticks+delta;}

    /** Whether this player's restoration mode is on as drawn here (the local player's turned once more for each press on its way). */
    public static boolean on(PlayerEntity p){
        if(p==null||!MapClient.enabled()||!StandManager.crazyDiamond(p)||!(p instanceof StandHolder h))return false;
        boolean bit=h.botand$isRestoring();
        var mc=MinecraftClient.getInstance();
        if(p!=mc.player||mc.world==null)return bit;
        long took=TOGGLES.observe(bit);
        // the server turned it for a press of this client's: that press's turn is the server's now
        if(took!=Long.MIN_VALUE)PREDICTION.began(took,mc.world.getTime());
        return TOGGLES.on(bit);
    }
    /** How far its aura has gone to yellow (0 pink, 1 yellow) this frame: over TURN from its last change. */
    public static float amount(PlayerEntity p,float delta){
        var s=p==null?null:TURNS.get(p.getUuid());
        if(s==null)return on(p)?1:0;
        float k=Ease.smooth((clock(delta)-s.changed)/20f,0,TURN);
        return s.on?k:1-k;
    }
    /** How it flares as it turns (0 to 1: in at once, gone over BURST). */
    public static float flare(PlayerEntity p,float delta){
        var s=p==null?null:TURNS.get(p.getUuid());if(s==null)return 0;
        float a=(clock(delta)-s.changed)/20f;
        return a<0||a>BURST?0:Ease.smooth(a,0,.04f)*(1-Ease.smooth(a,.08f,BURST));
    }
    /** Seconds since this player's mode last changed here (NaN: it has not since they came into sight), and to what. */
    static float since(UUID id,float delta){var s=TURNS.get(id);return s==null||s.changed<-1e5f?Float.NaN:(clock(delta)-s.changed)/20f;}
    static boolean turnedOn(UUID id){var s=TURNS.get(id);return s!=null&&s.on;}
    /** Every one whose mode has changed lately (for the burst): their ids. */
    static Iterable<UUID> turned(){return TURNS.keySet();}

    /** Brought up to the mode as drawn now (the local player's turned here at Y's press, or turned back): at once, not at the next tick. */
    static void refresh(){var mc=MinecraftClient.getInstance();if(mc.world!=null&&MapClient.enabled()&&world==mc.world)tick(mc);}
    private static void tick(MinecraftClient mc){
        if(mc.world==null||!MapClient.enabled()){if(!TURNS.isEmpty()||world!=null)clear();return;}
        if(world!=mc.world){clear();world=mc.world;}
        float now=clock(0);
        for(var p:mc.world.getPlayers()){
            UUID id=p.getUuid();var s=TURNS.get(id);
            if(s==null&&!StandManager.crazyDiamond(p))continue;
            boolean d=on(p);
            // as first seen: just so (one who comes into sight in it is in it, no turn)
            if(s==null){s=new Turn();s.on=d;TURNS.put(id,s);}
            else if(d!=s.on){
                s.on=d;
                // (a change of its own: not as its user dies, nor as their stand is taken from them)
                if(now-s.seen<5&&p.isAlive()&&StandManager.crazyDiamond(p)){s.changed=now;sound(mc,p,d);}else s.changed=-1e6f;
            }
            s.seen=now;
        }
        TURNS.values().removeIf(s->now-s.seen>200);
    }
    /** Its sound as it turns: loud for its user, fading out to 40 blocks from them for the rest. */
    private static void sound(MinecraftClient mc,PlayerEntity p,boolean on){
        if(mc.player==null)return;
        boolean ours=p==mc.player;
        float v=GoldSounds.volume(mc,ours,p.getPos());
        HEARD.add(String.format(java.util.Locale.ROOT,"%s %s at %.2f",p.getGameProfile().getName(),on?"on":"off",v));
        heardCount++;while(HEARD.size()>64)HEARD.remove(0);
        GoldSounds.play(mc,SOUND,v,1);
    }

    /** Whether the server takes Crazy Diamond's Y (one of 2.172.0's says so, CrazyDiamondMode.ENGINE) through the engine's input. */
    static boolean engine(){
        return dev.sangwoo.celestialfall.client.engine.EngineClient.canEngine()&&ClientPlayNetworking.canSend(CrazyDiamondMode.ENGINE);
    }
    /**
     * Whether the local player may turn it now as far as this client knows: the stand out, its user free, no skill of the
     * stand's under way whose kind was set as it began (its rush, its R before its blow lands, a call until they are home).
     */
    static boolean free(MinecraftClient mc){
        var p=mc.player;if(p==null||!p.isAlive()||p.isSpectator()||p.isSleeping()||p.hasVehicle())return false;
        return DiamondPresence.out(p)&&CombatClient.combatInput()&&!StandRush.localRushing()&&!DiamondPunch.localWinding()&&!DiamondPunch.localRestoring();
    }
    /** Y for Crazy Diamond's user on the map: the mode, if the stand is out. Returns whether it took the key. */
    public static boolean key(long window,int key,int action,int modifiers){
        var mc=MinecraftClient.getInstance();if(key!=GLFW.GLFW_KEY_Y||window!=mc.getWindow().getHandle())return false;
        if(action==GLFW.GLFW_RELEASE){if(!heldY)return false;heldY=false;return true;}
        if(heldY)return true;
        if(action!=GLFW.GLFW_PRESS||mc.currentScreen!=null||!MapClient.enabled()||!StandManager.crazyDiamond(mc.player))return false;
        heldY=true;
        if(DiamondPresence.out(mc.player)&&CombatClient.combatInput()&&engine()&&mc.world!=null){
            long now=mc.world.getTime();
            // (the server hears Y no more often than MODE_RATE: a press sooner is left to it)
            boolean may=free(mc)&&now-TOGGLES.last>=CrazyDiamondRules.MODE_RATE;
            int did=PREDICTION.press(now,may);
            if(did==Prediction.STARTED){TOGGLES.pressed(now);refresh();}
            BotandCamera.prepareInteraction();
            dev.sangwoo.celestialfall.client.engine.EngineClient.skill(PREDICTION,SkillKeys.Y,0,null,did);
        }
        return true;
    }
    /** For the checks: the local player's mode as drawn and the presses on their way ("on|off[+waiting]"). */
    public static String describe(){
        var mc=MinecraftClient.getInstance();
        return (on(mc.player)?"on":"off")+(TOGGLES.waiting()?"+waiting":"")+"["+GoldCasts.counters(PREDICTION)+"]";
    }
}
