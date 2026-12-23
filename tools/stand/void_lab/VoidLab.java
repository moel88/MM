package dev.sangwoo.voidlab;

import dev.sangwoo.celestialfall.client.BotandCamera;
import dev.sangwoo.celestialfall.client.CinematicDirector;
import dev.sangwoo.celestialfall.client.stand.CrimsonClone;
import dev.sangwoo.celestialfall.progression.ProgressManager;
import dev.sangwoo.celestialfall.stand.*;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gl.ShaderStage;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceFactory;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;

/**
 * A tool, never shipped (2.237.0): keeps the game open with King Crimson out and somebody before its user, and takes
 * pictures of the time its Y erases at any moment of it, its shaders made anew from the source each time. run_lab.py
 * starts it, ask.py asks. The erased time is this client's alone here (the server is not told).
 */
public final class VoidLab implements ClientModInitializer {
    public static final Path DIR=Path.of(System.getProperty("botand.lab.dir")),SRC=Path.of(System.getProperty("botand.lab.src"));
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
    static final List<Mate> MATES=new java.util.concurrent.CopyOnWriteArrayList<>();
    static int waited;static boolean spawned;static Vec3d at;
    /** One picture to take: the moment (seconds after the press), and the camera (null: the game's own). */
    record Shot(String name,double t,double[] cam){}
    static final Deque<Shot> TODO=new ArrayDeque<>();static Shot armed;static int settle;static String serving;static long started;
    /** The erased time's clock as asked for (NaN: its own). */
    public static float clock=Float.NaN;
    static float yaw,pitch;static Object erased;static long begunAt;
    /** How they move as asked for (CrimsonRush.IS: right, ahead, fast, dash, turned right, down); and themselves left behind them, how far apart to their right and ahead (null: none). */
    public static float[] move;public static double[] trail;
    /** Where the key was pressed, off where they stand (right, ahead): their clone is there. */
    static double[] from={0,0};
    @Override public void onInitializeClient(){}

    public static CinematicDirector.Pose pose(){
        var s=armed;if(s==null||at==null||s.cam==null)return null;double[] o=s.cam;
        // right/up/forward of the player's feet, yaw off theirs, pitch
        var f=Vec3d.fromPolar(0,yaw);var right=new Vec3d(-f.z,0,f.x);
        return new CinematicDirector.Pose(at.add(right.multiply(o[0])).add(0,o[1],0).add(f.multiply(o[2])),(float)(yaw+o[3]),(float)o[4],0);
    }
    public static double fov(){return armed==null||armed.cam==null||armed.cam.length<6?0:armed.cam[5];}
    public static void afterFrame(){try{frame();}catch(Throwable t){t.printStackTrace();try{var w=new java.io.StringWriter();t.printStackTrace(new java.io.PrintWriter(w));Files.writeString(DIR.resolve("lab_error.txt"),w.toString());}catch(Exception ignored){}TODO.clear();armed=null;serving=null;}}
    static void frame()throws Exception{
        var mc=MinecraftClient.getInstance();
        if(mc.world==null||mc.player==null||mc.getServer()==null)return;
        if(!spawned){
            var out=dev.sangwoo.celestialfall.client.stand.CrimsonPresence.state(mc.player.getUuid());if(!StandManager.kingCrimson(mc.player)||out==null||out[1]<1||out[0]<1.5f)return;
            if(++waited<20)return;
            spawned=true;waited=0;var me=mc.player.getUuid();
            mc.getServer().submit(()->{
                var p=mc.getServer().getPlayerManager().getPlayer(me);var w=p.getServerWorld();at=p.getPos();yaw=p.getYaw();
                var f=Vec3d.fromPolar(0,yaw);var right=new Vec3d(-f.z,0,f.x);
                String[] stands={"star_platinum","stone_free"};double[][] where={{5,.4},{8.5,-4}};
                for(int i=0;i<2;i++){
                    var m=new Mate(w,new com.mojang.authlib.GameProfile(new UUID(78,i+1),i==0?"Enemy":"Other"));
                    var to=at.add(f.multiply(where[i][0])).add(right.multiply(where[i][1]));m.refreshPositionAndAngles(to.x,at.y,to.z,yaw+180,0);m.setHeadYaw(yaw+180);m.setBodyYaw(yaw+180);
                    ProgressManager.set(m,ProgressManager.profile(m).withStand(stands[i]));
                    for(var q:p.getServer().getPlayerManager().getPlayerList())q.networkHandler.sendPacket(net.minecraft.network.packet.s2c.play.PlayerListS2CPacket.entryFromPlayer(List.of(m)));
                    m.changeGameMode(GameMode.SURVIVAL);w.spawnEntity(m);
                    ((StandHolder)(Object)m).botand$callStand(true);MATES.add(m);
                }
            }).join();
            return;
        }
        if(waited<30){waited++;if(waited==30)Files.writeString(DIR.resolve("ready"),"ready\n");return;}
        if(armed!=null){
            if(settle-->0)return;
            var image=ScreenshotRecorder.takeScreenshot(mc.getFramebuffer());
            Path p=DIR.resolve("out/"+armed.name+".png");Files.createDirectories(p.getParent());
            try(image){image.writeTo(p);}
            armed=null;
        }
        if(!TODO.isEmpty()){armed=TODO.poll();arm(mc,armed.t);settle=1;return;}
        if(serving!=null){
            own(null);clock=Float.NaN;
            Files.writeString(DIR.resolve("done"),serving+" "+(System.currentTimeMillis()-started)+" ms "+dev.sangwoo.celestialfall.client.stand.CrimsonVoid.describe()+"\n");serving=null;
        }
        Path req=DIR.resolve("request.txt");
        if(!Files.exists(req))return;
        var lines=Files.readAllLines(req);Files.delete(req);started=System.currentTimeMillis();
        String name="x";var times=new ArrayList<Double>();var cams=new ArrayList<double[]>();boolean reload=false;
        for(var l:lines){int e=l.indexOf('=');if(e<0)continue;String k=l.substring(0,e).trim(),v=l.substring(e+1).trim();
            switch(k){case "name"->name=v;case "t"->{for(var s:v.split(","))times.add(Double.parseDouble(s));}
                case "cam"->{String[] s=v.split("/");double[] d=new double[s.length];for(int i=0;i<s.length;i++)d[i]=Double.parseDouble(s[i]);cams.add(d);}
                case "look"->{String[] s=v.split("/");float y=yaw+Float.parseFloat(s[0]),q=Float.parseFloat(s[1]);mc.player.setYaw(y);mc.player.setPitch(q);BotandCamera.STATE.yaw=y;BotandCamera.STATE.pitch=q;}
                case "persp"->BotandCamera.STATE.targetDistance=BotandCamera.STATE.distance=BotandCamera.STATE.collisionDistance=v.equals("0")?0:dev.sangwoo.celestialfall.combat.OrbitCameraState.DEFAULT_DISTANCE;
                case "from"->{String[] s=v.split("/");from=new double[]{Double.parseDouble(s[0]),Double.parseDouble(s[1])};erased=null;}
                case "move"->{if(v.equals("0"))move=null;else{String[] s=v.split("/");move=new float[6];for(int i=0;i<s.length;i++)move[i]=Float.parseFloat(s[i]);}}
                case "trail"->{String[] s=v.split("/");trail=v.equals("0")?null:new double[]{Double.parseDouble(s[0]),Double.parseDouble(s[1])};}
                case "time"->{long t=Long.parseLong(v);mc.world.setTimeOfDay(t);mc.getServer().submit(()->mc.getServer().getOverworld().setTimeOfDay(t));}
                case "hud"->mc.options.hudHidden=v.equals("0");
                case "reload"->reload=true;case "quit"->mc.scheduleStop();default->{}}}
        if(reload)reload(mc);
        if(cams.isEmpty())cams.add(null);
        for(int i=0;i<times.size();i++)for(int c=0;c<cams.size();c++)TODO.add(new Shot(name+"_"+String.format(Locale.ROOT,"%02d_%d",i,c),times.get(i),cams.get(c)));
        serving=name;
    }
    // ───────────────────────────── the erased time ─────────────────────────────
    /** How old one they left behind is (seconds). */
    public static float age(Object t){try{var m=t.getClass().getDeclaredMethod("born");m.setAccessible(true);return (float)(-(double)m.invoke(t)/20);}catch(ReflectiveOperationException e){return 9;}}
    static Object field(Class<?> c,String n,Object on)throws Exception{var f=c.getDeclaredField(n);f.setAccessible(true);return f.get(on);}
    static void own(Object o)throws Exception{var f=CrimsonClone.class.getDeclaredField("own");f.setAccessible(true);f.set(null,o);}
    /** The erased time t seconds after its press (less than 0: not pressed); from as long before its end as the world begins to come back, coming back. */
    static void arm(MinecraftClient mc,double t)throws Exception{
        if(t<0){own(null);clock=Float.NaN;return;}
        var c=Class.forName("dev.sangwoo.celestialfall.client.stand.CrimsonClone$Erased");
        float lead=(float)field(CrimsonClone.class,"LEAD",null),length=KingCrimsonRules.CLONE_LENGTH/20f;
        // (one kept while it is young: its pictures share a burst)
        if(erased==null||CrimsonClone.own()!=erased||mc.world.getTime()-begunAt>60||t<clock){
            var k=c.getDeclaredConstructors()[0];k.setAccessible(true);
            clock=0;var f0=Vec3d.fromPolar(0,yaw);var p=mc.player.getPos().add(new Vec3d(-f0.z,0,f0.x).multiply(from[0])).add(f0.multiply(from[1]));erased=k.newInstance(mc,mc.world.getTime(),0L,0f,p,p,mc.player.getYaw());begunAt=mc.world.getTime();
            own(erased);var b=dev.sangwoo.celestialfall.client.stand.CrimsonVoid.class.getDeclaredMethod("began",MinecraftClient.class,c);b.setAccessible(true);b.invoke(null,mc,erased);
        }
        var back=c.getDeclaredField("backAt");back.setAccessible(true);
        if(t>=length-lead&&Float.isNaN(back.getFloat(erased))){
            clock=length-lead;var b=CrimsonClone.class.getDeclaredMethod("back",MinecraftClient.class,c,float.class);b.setAccessible(true);b.invoke(null,mc,erased,clock);
        }
        clock=(float)t;
        var rush=Class.forName("dev.sangwoo.celestialfall.client.stand.CrimsonRush");
        for(String n:new String[]{"WAS","IS"}){var a=(float[])field(rush,n,null);for(int i=0;i<6;i++)a[i]=move==null?0:move[i];}
        var trails=(List<Object>)field(dev.sangwoo.celestialfall.client.stand.CrimsonBodies.class,"TRAILS",null);trails.clear();
        if(trail!=null){
            var k=Class.forName("dev.sangwoo.celestialfall.client.stand.CrimsonBodies$Trail").getDeclaredConstructors()[0];k.setAccessible(true);
            // (their ages stand still here, VoidLabBodiesMixin: born less than 0 is how old)
            var f=Vec3d.fromPolar(0,yaw);var right=new Vec3d(-f.z,0,f.x);
            for(int i=4;i>=1;i--)trails.add(k.newInstance(mc.player.getPos().add(right.multiply(trail[0]*i)).add(f.multiply(trail[1]*i)),mc.player.bodyYaw,mc.player.headYaw,0f,dev.sangwoo.celestialfall.client.CombatClient.pose(mc.player,1),-i*2.1));
        }
    }
    // ───────────────────────────── its shaders, from the source ─────────────────────────────
    static void reload(MinecraftClient mc)throws Exception{
        for(String n:new String[]{"crimson_void","crimson_pane","crimson_shard","crimson_lay","crimson_rush","stand_phantom_lay"})for(var type:ShaderStage.Type.values())type.getLoadedShaders().keySet().removeIf(k->k.contains(n));
        make(mc,"crimson_void",VertexFormats.POSITION_TEXTURE,"CrimsonVoid","space");make(mc,"crimson_pane",VertexFormats.POSITION_COLOR_TEXTURE_LIGHT_NORMAL,"CrimsonVoid","glass");
        make(mc,"crimson_shard",VertexFormats.POSITION_COLOR_TEXTURE_LIGHT_NORMAL,"CrimsonVoid","shard");make(mc,"crimson_lay",VertexFormats.POSITION_TEXTURE,"CrimsonBodies","lay");
        make(mc,"crimson_rush",VertexFormats.POSITION_TEXTURE,"CrimsonRush","program");
        mc.getTextureManager().destroyTexture(new Identifier("celestialfall","textures/effect/crimson_space.png"));
        for(String n:new String[]{"CrimsonVoid","CrimsonBodies","CrimsonRush"})try{var f=Class.forName("dev.sangwoo.celestialfall.client.stand."+n).getDeclaredField("failed");f.setAccessible(true);f.set(null,false);}catch(ClassNotFoundException|NoSuchFieldException ignored){}
    }
    static void make(MinecraftClient mc,String name,VertexFormat format,String owner,String field)throws Exception{
        if(!Files.exists(SRC.resolve("assets/celestialfall/shaders/core/"+name+".json")))return;
        ResourceFactory from=id->{
            Path p=SRC.resolve("assets/"+id.getNamespace()+"/"+id.getPath());var own=mc.getResourceManager().getResource(id);
            if(!Files.exists(p))return own;
            var pack=own.isPresent()?own.get().getPack():mc.getResourceManager().getResource(new Identifier("celestialfall","sounds.json")).get().getPack();
            return Optional.of(new Resource(pack,()->Files.newInputStream(p)));
        };
        ShaderProgram made=new net.fabricmc.fabric.impl.client.rendering.FabricShaderProgram(from,new Identifier("celestialfall",name),format);
        try{var f=Class.forName("dev.sangwoo.celestialfall.client.stand."+owner).getDeclaredField(field);f.setAccessible(true);f.set(null,made);}catch(ClassNotFoundException ignored){}
    }
}
