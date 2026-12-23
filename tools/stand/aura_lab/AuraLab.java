package dev.sangwoo.auralab;

import dev.sangwoo.celestialfall.client.CinematicDirector;
import dev.sangwoo.celestialfall.progression.*;
import dev.sangwoo.celestialfall.stand.*;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;

/**
 * A tool, never shipped (2.233.0): keeps the game open with the four stands out in a row (and, 2.234.0, King Crimson's
 * figure after them) and takes pictures on request, the auras' shaders read anew each time and their clock set by hand.
 * run_lab.py starts it, ask.py asks.
 */
public final class AuraLab implements ClientModInitializer {
    public static final Path DIR=Path.of(System.getProperty("botand.lab.dir"));
    static final class Mate extends ServerPlayerEntity {
        Mate(net.minecraft.server.world.ServerWorld w,com.mojang.authlib.GameProfile profile){
            super(w.getServer(),w,profile);
            new net.minecraft.server.network.ServerPlayNetworkHandler(w.getServer(),new net.minecraft.network.ClientConnection(net.minecraft.network.NetworkSide.SERVERBOUND),this){
                @Override public void sendPacket(net.minecraft.network.packet.Packet<?> packet,net.minecraft.network.PacketCallbacks callbacks){}
                @Override public void disconnect(net.minecraft.text.Text reason){}
            };
        }
        @Override public void tick(){super.tick();if(!isRemoved()){playerTick();if(isAlive()&&getHealth()<20)setHealth(20);}}
    }
    static final String[] STANDS={"gold_experience","crazy_diamond","stone_free"};
    static final List<Mate> MATES=new java.util.concurrent.CopyOnWriteArrayList<>();
    static final double GAP=Double.parseDouble(System.getProperty("botand.lab.gap","5"));
    /** (2.234.0) King Crimson's figure, the fifth in the row; and whose look is drawn as whose ("wear"). */
    static KingCrimsonEntity crimson;static String[] worn;
    static long lastTime=-1;static int waited;static boolean spawned;static Vec3d at;static float yaw=180;
    /** The request now being served: its pictures still to take, and the one armed for the next frame. */
    record Shot(String name,double[] cam,double clock,long time){}
    static final Deque<Shot> TODO=new ArrayDeque<>();static Shot armed;static int settle;static String serving;static long started;
    public static double clock=Double.NaN;
    @Override public void onInitializeClient(){}

    public static CinematicDirector.Pose pose(){
        var s=armed;if(s==null||at==null||s.cam[0]<0)return null;double[] o=s.cam;
        // pair/R/UP/ANGLE/FW/RT/CY/FOV
        var f=Vec3d.fromPolar(0,yaw);var right=new Vec3d(-f.z,0,f.x);
        var spot=at.add(right.multiply(o[0]*GAP));
        var centre=spot.add(f.multiply(o[4])).add(right.multiply(o[5])).add(0,o[6],0);
        double a=Math.toRadians(o[3]);
        var eye=centre.add(f.multiply(-Math.cos(a)*o[1])).add(right.multiply(Math.sin(a)*o[1])).add(0,o[2]-o[6],0);
        var v=centre.subtract(eye).normalize();
        return new CinematicDirector.Pose(eye,(float)Math.toDegrees(Math.atan2(-v.x,v.z)),(float)-Math.toDegrees(Math.asin(v.y)),0);
    }
    public static double fov(){return armed==null||armed.cam[0]<0?0:armed.cam[7];}

    public static void afterFrame(){try{frame();}catch(Throwable t){t.printStackTrace();try{Files.writeString(DIR.resolve("lab_error.txt"),t.toString());}catch(Exception ignored){}TODO.clear();armed=null;serving=null;}}
    static void frame()throws Exception{
        var mc=MinecraftClient.getInstance();
        if(mc.world==null||mc.player==null||mc.getServer()==null)return;
        if(!spawned){
            // (the player's own stand out first: the capture tool is through its set-up)
            if(!StandManager.starPlatinum(mc.player)||dev.sangwoo.celestialfall.client.stand.StandPresence.aura(mc.player.getUuid())<.5f)return;
            if(++waited<20)return;
            spawned=true;var me=mc.player.getUuid();
            mc.getServer().submit(()->{
                var p=mc.getServer().getPlayerManager().getPlayer(me);var w=p.getServerWorld();yaw=180;
                var f=Vec3d.fromPolar(0,yaw);var right=new Vec3d(-f.z,0,f.x);at=p.getPos();
                for(int i=0;i<3;i++){
                    var m=new Mate(w,new com.mojang.authlib.GameProfile(new UUID(77,i+1),"Mate"+i));
                    var to=p.getPos().add(right.multiply((i+1)*GAP));m.refreshPositionAndAngles(to.x,p.getY(),to.z,yaw,0);m.setHeadYaw(yaw);m.setBodyYaw(yaw);
                    ProgressManager.set(m,ProgressManager.profile(m).withStand(STANDS[i]));
                    for(var q:p.getServer().getPlayerManager().getPlayerList())q.networkHandler.sendPacket(net.minecraft.network.packet.s2c.play.PlayerListS2CPacket.entryFromPlayer(List.of(m)));
                    m.changeGameMode(GameMode.SURVIVAL);w.spawnEntity(m);
                    ((StandHolder)(Object)m).botand$callStand(true);MATES.add(m);
                }
                crimson(w,false);
            }).join();
            waited=0;return;
        }
        if(waited<30){waited++;if(waited==30)Files.writeString(DIR.resolve("ready"),"ready\n");return;}
        if(worn!=null)wear(worn[0],worn[1]);
        // the frame just drawn was drawn as the armed shot asks
        if(armed!=null){
            if(settle-->0)return;
            var image=ScreenshotRecorder.takeScreenshot(mc.getFramebuffer());
            Path p=DIR.resolve("out/"+armed.name+".png");Files.createDirectories(p.getParent());
            try(image){image.writeTo(p);}
            armed=null;
        }
        if(!TODO.isEmpty()){armed=TODO.poll();clock=armed.clock;boolean turned=armed.time!=lastTime;lastTime=armed.time;time(mc,armed.time);settle=turned?4:1;return;}
        if(serving!=null){Files.writeString(DIR.resolve("done"),serving+" "+(System.currentTimeMillis()-started)+" ms failed="+failed()+"\n");serving=null;}
        Path req=DIR.resolve("request.txt");
        if(!Files.exists(req))return;
        var lines=Files.readAllLines(req);Files.delete(req);started=System.currentTimeMillis();
        String name="x";double from=0,step=0;int n=1;long time=6000;var cams=new ArrayList<double[]>();boolean reload=false;var toggles=new ArrayList<String>();
        for(var l:lines){int e=l.indexOf('=');if(e<0)continue;String k=l.substring(0,e).trim(),v=l.substring(e+1).trim();
            switch(k){case "name"->name=v;case "clock"->from=Double.parseDouble(v);case "step"->step=Double.parseDouble(v);case "frames"->n=Integer.parseInt(v);case "time"->time=Long.parseLong(v);
                case "cam"->{String[] s=v.split("/");double[] d=new double[8];for(int i=0;i<8;i++)d[i]=Double.parseDouble(s[i]);cams.add(d);}
                case "reload"->reload=true;case "call"->toggles.add(v);default->{}}}
        if(reload)reload();
        for(var t:toggles)call(mc,t);
        for(int f=0;f<n;f++)for(int c=0;c<cams.size();c++)TODO.add(new Shot(name+"_"+String.format(Locale.ROOT,"%02d_%d",f,c),cams.get(c),from+f*step,time));
        serving=name;
    }
    /** King Crimson's figure summoned (anew), coming out as it does or there already. */
    static void crimson(net.minecraft.server.world.ServerWorld w,boolean fresh){
        if(crimson!=null)crimson.discard();
        var f=Vec3d.fromPolar(0,yaw);var right=new Vec3d(-f.z,0,f.x);var to=at.add(right.multiply(4*GAP));
        crimson=new KingCrimsonEntity(KingCrimson.TYPE,w);crimson.refreshPositionAndAngles(to.x,at.y,to.z,yaw,0);crimson.setHeadYaw(yaw);crimson.setBodyYaw(yaw);crimson.setFresh(fresh);
        w.spawnEntity(crimson);
    }
    /** One look's aura drawn as another's: how a stand and its user would wear it (made for King Crimson's before it was a stand of its own). */
    @SuppressWarnings({"unchecked","rawtypes"}) static void wear(String look,String as)throws Exception{
        Object to=null,from=null;
        for(Object l:Class.forName(layer().getName()+"$Look").getEnumConstants()){if(l.toString().equals(look))to=l;if(l.toString().equals(as))from=l;}
        for(String m:new String[]{"HAZES","THINGS"}){var f=layer().getDeclaredField(m);f.setAccessible(true);var map=(Map)f.get(null);if(map.get(from)!=null)map.put(to,map.get(from));}
        var v=to.getClass().getDeclaredField("vertices");v.setAccessible(true);v.setInt(to,v.getInt(from));
    }
    /** "yellow": Crazy Diamond's restoration mode turned over; "stand N": pair N's stand called out or back. */
    static void call(MinecraftClient mc,String what){
        mc.getServer().submit(()->{
            if(what.startsWith("stand")){int i=Integer.parseInt(what.substring(5).trim());var p=i==0?mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid()):MATES.get(i-1);StandSummon.toggle(p);}
            if(what.startsWith("persp"))mc.execute(()->mc.options.setPerspective(net.minecraft.client.option.Perspective.values()[Integer.parseInt(what.substring(5).trim())]));
            if(what.startsWith("cmd ")){var p=mc.getServer().getPlayerManager().getPlayer(mc.player.getUuid());mc.getServer().getCommandManager().executeWithPrefix(p.getCommandSource().withLevel(4),what.substring(4));}
            if(what.startsWith("put ")){String[] a=what.substring(4).trim().split(" ");var m=MATES.get(Integer.parseInt(a[0])-1);var f=Vec3d.fromPolar(0,yaw);var right=new Vec3d(-f.z,0,f.x);var to=at.add(right.multiply(Double.parseDouble(a[1]))).add(f.multiply(Double.parseDouble(a[2])));m.refreshPositionAndAngles(to.x,at.y,to.z,yaw,0);}
            if(what.equals("quit"))mc.execute(mc::scheduleStop);
            if(what.startsWith("turn")){float y=Float.parseFloat(what.substring(4).trim());for(var m:MATES){m.setYaw(y);m.setHeadYaw(y);m.setBodyYaw(y);}}
            if(what.startsWith("crimson")){
                // "crimson out": summoned anew, coming out; "crimson act N": doing that act from now on, one after another; "crimson rest"
                String[] a=what.split(" ");
                try{var d=Class.forName("dev.sangwoo.celestialfall.client.stand.CrimsonFigure").getDeclaredField("demo");d.setAccessible(true);d.set(null,a[1].equals("act")?new int[]{Integer.parseInt(a[2])}:null);}catch(Exception e){throw new RuntimeException(e);}
                crimson(mc.getServer().getOverworld(),a[1].equals("out"));
            }
            if(what.startsWith("wear ")){String[] a=what.split(" ");worn=new String[]{a[1],a[2]};}
            if(what.startsWith("count "))try{String[] a=what.split(" ");for(Object l:Class.forName(layer().getName()+"$Look").getEnumConstants())if(l.toString().equals(a[1])){var v=l.getClass().getDeclaredField("vertices");v.setAccessible(true);v.setInt(l,Integer.parseInt(a[2]));}}catch(Exception e){throw new RuntimeException(e);}
            if(what.equals("yellow"))CrazyDiamondMode.toggle(MATES.get(1));
        }).join();
    }
    static void time(MinecraftClient mc,long t){mc.world.setTimeOfDay(t);mc.getServer().submit(()->mc.getServer().getOverworld().setTimeOfDay(t));}
    static Class<?> layer()throws Exception{return Class.forName("dev.sangwoo.celestialfall.client.stand.StandAuraLayer");}
    static Object failed()throws Exception{var f=layer().getDeclaredField("failed");f.setAccessible(true);return f.get(null);}
    static void reload()throws Exception{
        var v=layer().getDeclaredField("vao");v.setAccessible(true);v.set(null,0);
        var f=layer().getDeclaredField("failed");f.setAccessible(true);f.set(null,false);
    }
}
