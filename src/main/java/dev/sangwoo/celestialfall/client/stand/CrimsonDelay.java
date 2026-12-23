package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.client.BotandCamera;
import dev.sangwoo.celestialfall.client.CombatClient;
import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.client.menu.MenuClient;
import dev.sangwoo.celestialfall.combat.OrbitCameraState;
import dev.sangwoo.celestialfall.engine.SkillKeys;
import dev.sangwoo.celestialfall.mixin.client.TickShareAccess;
import dev.sangwoo.celestialfall.stand.EpitaphWill;
import dev.sangwoo.celestialfall.stand.KingCrimsonEpitaph;
import dev.sangwoo.celestialfall.stand.KingCrimsonRules;
import dev.sangwoo.celestialfall.stand.StandHolder;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/**
 * What King Crimson's H does to whom it caught, on their own client (2.240.0, CrimsonEpitaph; user request: "자동으로 싸우는거
 * 말고 적의 공격을 1.5초 지연시키는 방법을 사용하는건 어때?", and the choices "몸 전체가 1.5초 늦게" and "가드·대시까지 전부"): every key and
 * every button of theirs, and the way they look, reaches their body EPITAPH_DELAY ticks later than their hands and their
 * eyes had it ({@link CrimsonLine}).
 * <p>
 * <b>It is the keys themselves that are late</b>, as the game hears of them ({@link #key}, KeyboardMixin before anything
 * else; {@link #mouse}, MouseMixin): they are held here and given to the game again when their time has come, and whatever
 * they do then is what they always do. So their walk, their jumps, their guard and their dash, their basic attack and all
 * the skills of every character are late by themselves, those of characters still to be made too: nothing asks for a line
 * of theirs. What is not their body's comes at once ({@link #aside}: the pause, the menus, the chat, the camera's own keys);
 * the camera turns with their mouse as ever, and their body looks where it looked then ({@link #view}: BotandCamera's
 * faces, aims and walks by it).
 * <p>
 * What their hands do is told the server the tick they do it ({@link EpitaphWill}): it is their body's future, and King
 * Crimson's user sees it a second ahead of them (EpitaphForecast).
 * <p>
 * As they are free again ({@link CrimsonLine#ends}) what was on its way does not come, and their body has the keys their
 * hands have at once.
 */
public final class CrimsonDelay {
    private static final CrimsonLine LINE=new CrimsonLine(KingCrimsonRules.EPITAPH_DELAY);
    /** This client's ticks, counted as each begins, before anything else of the mod's has its turn in it. */
    private static long ticks;
    /** The time their body lives in now, as it is asked for: as a tick begins, or this frame's. */
    private static double now;
    /** A key is being given to the game now that waited here: it does not wait again. */
    private static boolean giving;
    /** What of a tick's keys is told as it ends: how often the attack key went down, the skill keys down and up, the dash; whether what was told before is void. */
    private static int presses,downs,ups;private static boolean dash,vain;
    /** Nothing has been told yet since they were caught. */
    private static boolean fresh;
    private static final OrbitCameraState VIEW=new OrbitCameraState();
    private static Object world;
    private CrimsonDelay(){}

    static void initialize(){
        // (before all the rest of a tick: what is due by then is done as if it had been pressed between the two ticks)
        var first=CelestialFall.id("epitaph_first");
        ClientTickEvents.START_CLIENT_TICK.addPhaseOrdering(first,Event.DEFAULT_PHASE);
        ClientTickEvents.START_CLIENT_TICK.register(first,CrimsonDelay::begins);
        // (and after all the rest of it: their body has gone, and what it did is on its way already)
        var last=CelestialFall.id("epitaph_last");
        ClientTickEvents.END_CLIENT_TICK.addPhaseOrdering(Event.DEFAULT_PHASE,last);
        ClientTickEvents.END_CLIENT_TICK.register(last,CrimsonDelay::ends);
    }

    /** Whether this client's player's body goes by what they did a while ago now. */
    public static boolean late(){return LINE.on();}
    private static double time(MinecraftClient mc){return ticks+Math.max(0,Math.min(.999,mc.getTickDelta()));}
    private static boolean caught(MinecraftClient mc){return mc.player!=null&&mc.world!=null&&world==mc.world&&mc.player.isAlive()&&MapClient.enabled()&&CrimsonEpitaph.localCaught();}

    // ───────────────────────────── the hands ─────────────────────────────

    /** A key goes down, is held on or goes up (KeyboardMixin, before anything else hears of it). Returns whether it waits here. */
    public static boolean key(long window,int key,int scan,int action,int mods){
        var mc=MinecraftClient.getInstance();
        if(giving||mc.player==null||window!=mc.getWindow().getHandle())return false;
        if(aside(mc,key,scan))return false;
        return hands(mc,new CrimsonLine.Done(time(mc),key,scan,action,mods));
    }
    /** A button of the mouse, in play (MouseMixin; the right one is the camera's). Returns whether it waits here. */
    public static boolean mouse(long window,int button,int action,int mods){
        var mc=MinecraftClient.getInstance();
        if(giving||mc.player==null||window!=mc.getWindow().getHandle())return false;
        return hands(mc,new CrimsonLine.Done(time(mc),-1-button,0,action,mods));
    }
    /** A button of the mouse let go of while the game does not have the cursor (its window left: MouseMixin): the hands have it no more. */
    public static void let(long window,int button,int action,int mods){
        var mc=MinecraftClient.getInstance();
        if(!giving&&action==CrimsonLine.UP&&mc.player!=null&&window==mc.getWindow().getHandle()&&LINE.down(-1-button))hands(mc,new CrimsonLine.Done(time(mc),-1-button,0,action,mods));
    }
    private static boolean hands(MinecraftClient mc,CrimsonLine.Done d){
        if(mc.currentScreen!=null){lets();return false;}
        watch(mc);
        boolean was=LINE.down(d.key()),waits=LINE.hand(d);
        if(waits)means(mc,d,was);
        return waits;
    }
    /** What is not their body's to do and comes at once: the pause, the menus, the chat, the function keys, the camera's own keys. */
    private static boolean aside(MinecraftClient mc,int key,int scan){
        if(key==GLFW.GLFW_KEY_ESCAPE||key==GLFW.GLFW_KEY_ENTER||key==GLFW.GLFW_KEY_KP_ENTER||key>=GLFW.GLFW_KEY_F1&&key<=GLFW.GLFW_KEY_F25)return true;
        var o=mc.options;
        for(var b:new KeyBinding[]{o.commandKey,o.playerListKey,o.togglePerspectiveKey,o.screenshotKey,o.fullscreenKey,o.smoothCameraKey,o.advancementsKey})if(b.matchesKey(key,scan))return true;
        // (the chat's key is most characters' T: theirs waits, and their chat is on Enter)
        if(o.chatKey.matchesKey(key,scan))return key!=GLFW.GLFW_KEY_T||!(mc.player instanceof StandHolder h)||"none".equals(h.botand$getStand())||"king_crimson".equals(h.botand$getStand());
        return BotandCamera.locks(key,scan)||MenuClient.opens(key,scan);
    }
    /** Something else has the keys (a screen of theirs): their body lets go of all it held, as Minecraft has it, and what was on its way does not come. */
    private static void lets(){
        if(LINE.on())vain=true;
        LINE.lets();presses=downs=ups=0;dash=false;
    }

    // ───────────────────────────── the body ─────────────────────────────

    /** Caught, or free again: looked after before anything goes in or comes out. */
    private static void watch(MinecraftClient mc){
        if(world!=mc.world){world=mc.world;LINE.lets();if(LINE.on())LINE.ends(time(mc));clear();}
        boolean caught=caught(mc);
        if(caught==LINE.on())return;
        if(caught){
            LINE.begins(eyes(time(mc)));clear();now=time(mc);fresh=true;
            return;
        }
        for(var d:LINE.ends(time(mc)))if(mc.currentScreen==null)gives(mc,d);
        clear();
    }
    private static void clear(){presses=downs=ups=0;dash=vain=false;}
    /** A tick begins: what they did before the tick as long ago began. */
    private static void begins(MinecraftClient mc){
        ticks++;now=ticks;
        if(mc.world==null||mc.player==null){if(LINE.on())LINE.ends(now);LINE.lets();world=null;return;}
        watch(mc);
        // (a key let go of on a screen is not heard of here: they are all taken as let go, caught or not)
        if(mc.currentScreen!=null){if(LINE.waiting()>0||!LINE.hands().isEmpty())lets();return;}
        if(!LINE.on())return;
        // (as far into the tick before as it was pressed: a cast's clock runs from its press)
        var clock=((TickShareAccess)mc).botand$ticks();float share=clock.tickDelta;
        try{
            for(CrimsonLine.Done d;(d=LINE.next(ticks,false))!=null;){
                clock.tickDelta=(float)Math.max(0,Math.min(.999,d.at()+KingCrimsonRules.EPITAPH_DELAY-(ticks-1)));
                if(!gives(mc,d))break;
            }
        }finally{clock.tickDelta=share;}
    }
    /** A frame is about to be drawn (BotandCamera.frame, its camera turned already): what was done as long ago as this very moment of it is. */
    public static void frame(MinecraftClient mc){
        if(mc.player==null||mc.world==null)return;
        watch(mc);if(!LINE.on())return;
        now=time(mc);LINE.looks(eyes(now));
        if(mc.currentScreen!=null||mc.isPaused())return;
        for(CrimsonLine.Done d;(d=LINE.next(now,true))!=null;)if(!gives(mc,d))break;
    }
    /** {@code d} is done: the game hears of the key as if it had just been pressed. Returns false if a screen has opened by it (their body has no key any more). */
    private static boolean gives(MinecraftClient mc,CrimsonLine.Done d){
        // (the brand on their back flares as something of theirs comes out late: CrimsonBrand)
        if(d.action()==CrimsonLine.DOWN&&mc.player!=null&&(pressed(mc.options.attackKey,d)||pressed(CombatClient.dashKey(),d)||code(d.key())!=0))CrimsonBrand.flare(mc.player.getUuid());
        giving=true;
        try{
            if(d.key()<0)button(-1-d.key(),d.action()!=CrimsonLine.UP);
            else mc.keyboard.onKey(mc.getWindow().getHandle(),d.key(),d.scan(),d.action(),d.mods());
        }finally{giving=false;}
        if(mc.currentScreen==null)return true;
        lets();return false;
    }
    /** A button of the mouse as the game has it in play (MouseMixin's own way). */
    public static void button(int button,boolean down){
        var key=InputUtil.Type.MOUSE.createFromCode(button);KeyBinding.setKeyPressed(key,down);
        if(down)KeyBinding.onKeyPressed(key);
    }

    // ───────────────────────────── the eyes ─────────────────────────────

    private static CrimsonLine.Look eyes(double at){
        var s=BotandCamera.STATE;return new CrimsonLine.Look(at,s.yaw,s.pitch,s.distance,s.shoulder,s.shiftLock);
    }
    /** The camera their body goes by now: theirs, or, caught, theirs as it was a while ago ({@link CrimsonLine#look}). */
    public static OrbitCameraState view(OrbitCameraState theirs){
        if(!LINE.on())return theirs;
        var l=LINE.look(now);if(l==null)return theirs;
        VIEW.yaw=OrbitCameraState.wrap(l.yaw());VIEW.pitch=l.pitch();VIEW.distance=VIEW.targetDistance=VIEW.collisionDistance=l.distance();VIEW.shoulder=l.shoulder();VIEW.shiftLock=l.lock();VIEW.run=theirs.run;
        return VIEW;
    }

    // ───────────────────────────── what is to come ─────────────────────────────

    /** What a key they have just used will do is noted, to be told as this tick ends; {@code was}: it was down already. */
    private static void means(MinecraftClient mc,CrimsonLine.Done d,boolean was){
        boolean down=d.action()==CrimsonLine.DOWN;
        if(down&&pressed(mc.options.attackKey,d))presses++;
        if(d.key()<0)return;
        if(down&&pressed(CombatClient.dashKey(),d))dash=true;
        int code=code(d.key());if(code==0)return;
        if(down&&!was)downs|=1<<code;else if(d.action()==CrimsonLine.UP&&was)ups|=1<<code;
    }
    private static boolean pressed(KeyBinding b,CrimsonLine.Done d){return d.key()<0?b.matchesMouse(-1-d.key()):b.matchesKey(d.key(),d.scan());}
    private static boolean held(Map<Integer,Integer> keys,KeyBinding b){
        for(var e:keys.entrySet())if(e.getKey()<0?b.matchesMouse(-1-e.getKey()):b.matchesKey(e.getKey(),e.getValue()))return true;
        return false;
    }
    /** A skill key's code (engine.SkillKeys), 0 for any other. */
    private static int code(int key){
        return switch(key){case GLFW.GLFW_KEY_E->SkillKeys.E;case GLFW.GLFW_KEY_R->SkillKeys.R;case GLFW.GLFW_KEY_T->SkillKeys.T;case GLFW.GLFW_KEY_Y->SkillKeys.Y;case GLFW.GLFW_KEY_G->SkillKeys.G;
            case GLFW.GLFW_KEY_H->SkillKeys.H;case GLFW.GLFW_KEY_Z->SkillKeys.Z;case GLFW.GLFW_KEY_Q->SkillKeys.Q;case GLFW.GLFW_KEY_F->SkillKeys.F;case GLFW.GLFW_KEY_P->SkillKeys.P;default->0;};
    }
    /** A tick ends: what their hands and their eyes were at in it goes to the server (and first of all what their body was at as they were caught, which goes on until what they do since has come). */
    private static void ends(MinecraftClient mc){
        if(!LINE.on()||mc.player==null||mc.world==null||mc.isPaused()||!ClientPlayNetworking.canSend(KingCrimsonEpitaph.WILL))return;
        var s=BotandCamera.STATE;
        if(fresh){fresh=false;tells(mc,(int)ticks-1,LINE.body(),s.run,0);clear();}
        // (whether they run once all that is on its way has come: each press of its key, or it held on, turns it over)
        boolean run=s.run;for(var d:LINE.line())if(d.action()!=CrimsonLine.UP&&pressed(BotandCamera.runKey(),d))run=!run;
        tells(mc,(int)ticks,LINE.hands(),run,(vain?EpitaphWill.VOID:0)|(dash?EpitaphWill.DASH:0));clear();
    }
    private static void tells(MinecraftClient mc,int tick,Map<Integer,Integer> keys,boolean run,int bits){
        var o=mc.options;var s=BotandCamera.STATE;int forward=0,side=0;
        if(mc.currentScreen==null){
            forward=(held(keys,o.forwardKey)?1:0)-(held(keys,o.backKey)?1:0);side=(held(keys,o.leftKey)?1:0)-(held(keys,o.rightKey)?1:0);
            bits|=(held(keys,o.jumpKey)?EpitaphWill.JUMP:0)|(held(keys,o.attackKey)?EpitaphWill.ATTACK:0)|(held(keys,o.useKey)?EpitaphWill.USE:0)|(held(keys,CombatClient.guardKey())?EpitaphWill.GUARD:0);
        }
        bits|=(run?EpitaphWill.RUN:0)|(s.shiftLock||s.firstPerson()?EpitaphWill.LOCK:0);
        var b=PacketByteBufs.create();
        var p=mc.player;var v=p.getVelocity();
        var body=new EpitaphWill.Body((float)v.x,(float)v.y,(float)v.z,p.getYaw(),p.isOnGround(),p.horizontalCollision,p.getMovementSpeed());
        new EpitaphWill(tick,bits,forward,side,s.yaw,s.pitch,(float)s.shoulder,(float)s.distance,Math.min(255,presses),downs,ups,body).write(b);
        ClientPlayNetworking.send(KingCrimsonEpitaph.WILL,b);
    }
}
