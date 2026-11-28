package dev.sangwoo.celestialfall.client.engine;

import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.client.StandClient;
import dev.sangwoo.celestialfall.engine.EngineDebug;
import dev.sangwoo.celestialfall.engine.EngineNet;
import dev.sangwoo.celestialfall.engine.Moves;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * The combat engine's debug view on the client (2.157.0, {@code /botand engine debug}, EngineDebug): what the server
 * judged near this player for a second and a half. A blow's ray (green where it met someone, white where it did not),
 * each body it was judged against where it stood as the striker saw it (orange: wound back) and where it stands (grey);
 * and in the corner the last move's frame data (its startup, active frames and recovery, from the move as the engine
 * runs it, Moves) with how many ticks its targets were wound back, and this client's prediction.
 */
public final class EngineDebugClient {
    private EngineDebugClient(){}
    /** How long a judged blow is shown (client ticks). */
    static final int SHOWN=30;
    /** A blow judged: a ray (bare hands: from {@code eye} to {@code end}) or (2.158.0) a lane ahead of {@code eye} (the feet) facing {@code yaw} ({@code lane} non-null: a character's swing). */
    private record Judged(int attacker,int move,int seen,Vec3d eye,Vec3d end,double pad,int struck,List<Box> then,List<Box> now,int heard,float yaw,dev.sangwoo.celestialfall.engine.Hitbox.Lane lane){}
    private static final List<Judged> JUDGED=new ArrayList<>();
    private static Judged last;
    private static Object world;
    /** For the checks: how many judged blows this client has been shown, and how many met someone. */
    private static int judged,met;

    public static void initialize(){
        ClientPlayNetworking.registerGlobalReceiver(EngineNet.DEBUG,(mc,handler,b,response)->{
            int kind=b.readUnsignedByte();Identifier dim=b.readIdentifier();
            if(kind==EngineDebug.LANE){
                int attacker=b.readVarInt(),move=b.readVarInt();long tick=b.readLong();int seen=b.readVarInt();
                Vec3d feet=new Vec3d(b.readDouble(),b.readDouble(),b.readDouble());float yaw=b.readFloat();
                var lane=new dev.sangwoo.celestialfall.engine.Hitbox.Lane(b.readDouble(),b.readDouble(),b.readDouble(),b.readDouble(),b.readDouble());
                boolean hit=b.readVarInt()>0;int n=Math.min(16,b.readVarInt());
                List<Box> then=new ArrayList<>(),now=new ArrayList<>();
                for(int i=0;i<n;i++){b.readVarInt();then.add(box(b));now.add(box(b));}
                mc.execute(()->{
                    if(!MapClient.enabled()||mc.world==null||!mc.world.getRegistryKey().getValue().equals(dim))return;
                    if(world!=mc.world){JUDGED.clear();world=mc.world;}
                    var j=new Judged(attacker,move,seen,feet,feet,0,hit?1:-1,then,now,StandClient.ticks(),yaw,lane);
                    JUDGED.add(j);last=j;judged++;if(hit)met++;while(JUDGED.size()>32)JUDGED.remove(0);
                });
                return;
            }
            if(kind!=EngineDebug.RAY)return;
            int attacker=b.readVarInt(),move=b.readVarInt(),hit=b.readVarInt();long tick=b.readLong();int seen=b.readVarInt();
            Vec3d eye=new Vec3d(b.readDouble(),b.readDouble(),b.readDouble()),end=new Vec3d(b.readDouble(),b.readDouble(),b.readDouble());double pad=b.readDouble();
            int struck=b.readVarInt(),n=Math.min(16,b.readVarInt());
            List<Box> then=new ArrayList<>(),now=new ArrayList<>();
            for(int i=0;i<n;i++){b.readVarInt();then.add(box(b));now.add(box(b));}
            mc.execute(()->{
                if(!MapClient.enabled()||mc.world==null||!mc.world.getRegistryKey().getValue().equals(dim))return;
                if(world!=mc.world){JUDGED.clear();world=mc.world;}
                var j=new Judged(attacker,move,seen,eye,end,pad,struck,then,now,StandClient.ticks(),0,null);
                JUDGED.add(j);last=j;judged++;if(struck>=0)met++;while(JUDGED.size()>32)JUDGED.remove(0);
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->mc.execute(()->{JUDGED.clear();last=null;world=null;}));
        WorldRenderEvents.LAST.register(EngineDebugClient::render);
        HudRenderCallback.EVENT.register(EngineDebugClient::hud);
    }
    /** For the checks: the judged blows shown so far (how many, how many met someone) and the last (its move, met or not, how far wound back). */
    public static String describe(){
        var move=last==null?null:Moves.byNumber(last.move);
        return "judged "+judged+" met "+met+(last==null?"":" last "+(move==null?"?":move.id)+(last.struck>=0?" HIT":" miss")+" rewound "+last.seen);
    }
    private static Box box(net.minecraft.network.PacketByteBuf b){return new Box(b.readDouble(),b.readDouble(),b.readDouble(),b.readDouble(),b.readDouble(),b.readDouble());}
    private static void render(WorldRenderContext ctx){
        var mc=MinecraftClient.getInstance();
        if(JUDGED.isEmpty()||mc.world==null||ctx.consumers()==null)return;
        JUDGED.removeIf(j->StandClient.ticks()-j.heard>SHOWN);
        var cam=ctx.camera().getPos();var m=ctx.matrixStack();var lines=ctx.consumers().getBuffer(RenderLayer.getLines());
        m.push();m.translate(-cam.x,-cam.y,-cam.z);
        for(var j:JUDGED){
            float fade=1-(StandClient.ticks()-j.heard)/(float)SHOWN;
            boolean met=j.struck>=0;
            if(j.lane!=null)lane(m,lines,j,met?.3f:1f,1f,met?.4f:1f,fade);
            else line(m,lines,j.eye,j.end,met?.3f:1f,1f,met?.4f:1f,fade);
            for(int i=0;i<j.then.size();i++){
                WorldRenderer.drawBox(m,lines,j.now.get(i),.6f,.6f,.6f,.6f*fade);
                WorldRenderer.drawBox(m,lines,j.then.get(i).expand(j.pad),1f,.55f,.1f,fade);
            }
        }
        m.pop();
    }
    /** (2.158.0) A lane's outline: the box ahead of the feet it was judged in (its targets' feet within it count). */
    private static void lane(net.minecraft.client.util.math.MatrixStack m,net.minecraft.client.render.VertexConsumer v,Judged j,float r,float g,float bl,float alpha){
        var l=j.lane;double rad=Math.toRadians(j.yaw);
        Vec3d f=new Vec3d(-Math.sin(rad),0,Math.cos(rad)),side=new Vec3d(Math.cos(rad),0,Math.sin(rad));
        Vec3d[] c=new Vec3d[8];
        for(int i=0;i<8;i++){
            double a=(i&1)==0?l.fwdMin():l.fwdMax(),s=(i&2)==0?-l.half():l.half(),h=(i&4)==0?l.low():l.high();
            c[i]=j.eye.add(f.multiply(a)).add(side.multiply(s)).add(0,h,0);
        }
        int[][] edges={{0,1},{2,3},{4,5},{6,7},{0,2},{1,3},{4,6},{5,7},{0,4},{1,5},{2,6},{3,7}};
        for(var e:edges)line(m,v,c[e[0]],c[e[1]],r,g,bl,alpha);
    }
    private static void line(net.minecraft.client.util.math.MatrixStack m,net.minecraft.client.render.VertexConsumer v,Vec3d a,Vec3d b,float r,float g,float bl,float alpha){
        var e=m.peek();Vec3d d=b.subtract(a).normalize();
        v.vertex(e.getPositionMatrix(),(float)a.x,(float)a.y,(float)a.z).color(r,g,bl,alpha).normal(e.getNormalMatrix(),(float)d.x,(float)d.y,(float)d.z).next();
        v.vertex(e.getPositionMatrix(),(float)b.x,(float)b.y,(float)b.z).color(r,g,bl,alpha).normal(e.getNormalMatrix(),(float)d.x,(float)d.y,(float)d.z).next();
    }
    private static void hud(DrawContext c,float delta){
        var mc=MinecraftClient.getInstance();
        if(last==null||mc.world==null||mc.options.hudHidden||!MapClient.enabled()||StandClient.ticks()-last.heard>200)return;
        var move=Moves.byNumber(last.move);if(move==null)return;
        int x=8,y=c.getScaledWindowHeight()/2-30;
        String[] text={
            "[engine] "+move.id+(last.struck>=0?"  HIT":"  miss"),
            "startup "+move.startup()+"  active "+move.active()+"  recovery "+move.recovery()+"  (ticks)",
            "rewound "+last.seen+" ticks ("+last.seen*50+" ms)",
            EngineClient.describe()
        };
        int wide=Math.max(120,c.getScaledWindowWidth()-x*2),row=0;
        for(int i=0;i<text.length;i++)for(var piece:mc.textRenderer.wrapLines(net.minecraft.text.Text.literal(text[i]),wide))
            c.drawTextWithShadow(mc.textRenderer,piece,x,y+10*row++,i==0?0xff9fe6ff:0xffe6f3ff);
    }
}
