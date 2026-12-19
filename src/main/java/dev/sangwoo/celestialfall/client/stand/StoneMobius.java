package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.CombatClient;
import dev.sangwoo.celestialfall.client.HitStunClient;
import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.client.engine.EngineClient;
import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.engine.CastPrediction;
import dev.sangwoo.celestialfall.engine.SkillKeys;
import dev.sangwoo.celestialfall.stand.StandManager;
import dev.sangwoo.celestialfall.stand.StoneFreeMobius;
import dev.sangwoo.celestialfall.stand.StoneFreeRules;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

/**
 * Stone Free's H on the client, the Möbius strip (2.210.0; the server's StoneFreeMobius judges it, and StoneFreeRules has
 * its numbers). As the anime draws it (the user's picture): its user's body comes undone at the right of the chest into
 * two upright figure eights of blue thread, a big one from the chest to the waist and a small one at the collarbone, the
 * inside of each loop a hole through the body; each eight twisted half round at its crossing, so that it has but one
 * side (StoneEight has its shape, StoneMobiusFeature draws it, StoneBodyHoles cuts the holes, StoneMobiusFx its light).
 * Each strip is drawn on its own clock, everything of it a function of that clock:
 * <ul>
 * <li>it is drawn out of the chest along each eight from its crossing both ways, a little bigger than it is and back,
 * the body coming undone into thread for a moment, the holes opening;</li>
 * <li>while it is worn packets of light run round and round each eight, through its twist and its crossing, each a
 * bright head with a tail fading behind it;</li>
 * <li>a blow that slides along it twists the band over where it came, and two swells run from there along it both ways,
 * through the crossing and round the whole of it;</li>
 * <li>(2.211.0) and that blow lets it go at once: it is flung out big as it gives back, the holes closing (2.210.0 took in
 * every blow for its length and was drawn tight as its time ran out, its light running round fast, before it gave all of
 * it back);</li>
 * <li>its time run out with no blow, or cut short (the stand gone in), it winds back into the chest.</li>
 * </ul>
 * The key: H tapped begins it here at once (the engine's prediction; it takes nothing of its user's hands), its rest's
 * edge left to the server; one the server never began winds back. Its sounds: StoneMobiusSounds.
 */
public final class StoneMobius {
    /** Its length (seconds: StoneFreeRules.MOBIUS_LENGTH). */
    static final float LENGTH=StoneFreeRules.MOBIUS_LENGTH/20f;
    /**
     * Seconds: it is drawn out of the chest; is flung out as it gives back, and is gone; winds back into the chest
     * (nothing given back); and how long a blow's swells run along it.
     */
    static final float FORM=.42f,FLING=.24f,FLUNG=.6f,WIND=.45f,SLIDE=.9f;
    /** How long with no word of a strip before it is taken to be over (ticks: the server tells of it each second). */
    static final int SILENT=50;
    /**
     * (2.210.0, as it was polished) How fast the light in it goes round it (laps of an eight a second) while it is worn:
     * its packets of light run round each eight on and on, through its twist.
     */
    static final float ROUND=.75f;
    /** How many packets of light run round the big eight and round the small one at once. */
    static final int PACKETS=3,PACKETS_SMALL=2;
    /**
     * A blow: how far it twists the band over where it came (radians), how far the swells running from there both ways
     * twist it and stand it out (blocks of the model), and how fast they run along it (radians of an eight a second:
     * round the whole of it in half a second, through its crossing).
     */
    static final float FLICK=1.1f,SWELL_TWIST=.55f,SWELL=.022f,RUN=12.5f;
    /**
     * Flung out as it gives back: how much bigger it grows (of its size), and how much narrower its band is drawn (of its
     * width: it is a ribbon of thread flying out, not a sheet; its width else grows with its size), and how much light it
     * holds (blue still, white only in its packets' heads: 2.210.0's shots, flung out wide and white, it was a sheet of paper).
     */
    static final float FLUNG_SIZE=2.2f,FLUNG_THIN=.55f,FLUNG_LIGHT=.25f;

    /** A blow that slid along it. */
    public static final class Slide {
        /** Its clock when it came, the way the blow went across the ground (a yaw, the world's), how high on its user it came (0 to 1), what harm it would have done, its striker (entity id, -1 none). */
        final float at,yaw,height,amount;final int striker,seed;
        /** Where round its user it came: its angle about them, 0 ahead of them and a right angle to their right (set as it is heard, by how they faced then). */
        final float round;
        /** Which face of the eights it met (1 the front, -1 the back), and where along the big eight (StoneEight's v). */
        final int face;final float contact;
        Slide(float at,float yaw,float height,float amount,int striker,int seed,float round){
            this.at=at;this.yaw=yaw;this.height=height;this.amount=amount;this.striker=striker;this.seed=seed;this.round=round;
            face=Math.cos(round)>=0?1:-1;contact=contact(round,height);
        }
        /** Where along the big eight a blow from {@code round} round its user, {@code height} up them, meets it: on the side of it the blow came from, its upper loop for a blow at the chest. */
        static float contact(float round,float height){
            boolean right=Math.sin(round)>=0,up=height>=.6f;
            float q=MathHelper.PI*.25f;
            return up?(right?q:7*q):(right?5*q:3*q);
        }
        /** How hard it was (.55 to 1, by its harm). */
        float weight(){return .55f+.45f*Math.min(1,amount/10f);}
        public float round(){return round;}
        public float at(){return at;}
    }
    /** A strip as heard. */
    public static final class Strip {
        public final long start;final long serverAge,received;final int seed;
        /** Its clock (seconds) when it came undone (NaN: it is on), why (StoneFreeMobius's; -1 not told) and what it gave back (NaN: not told). */
        float ended=Float.NaN;int why=-1;float back=Float.NaN;
        /** What it has taken in as last told, and how many blows have slid along it. */
        float taken;int slid;
        final List<Slide> slides=new ArrayList<>();
        /** Whom its giving back reached, and what it did to each (StoneFreeMobius's). */
        int[] hit=new int[0],did=new int[0];
        /** The world tick it is ready again. */
        long ready;
        /** First heard of partway through (someone who came near): it is drawn out already. */
        boolean late;
        /** The client tick the server last told of it. */
        long heard;
        /** Drawn here as its user's key said it (the local player's): its press's tick here, the server's start once told (MIN_VALUE: not yet), and the ready it had before. */
        boolean here;long pressedAt=Long.MIN_VALUE,serverStart=Long.MIN_VALUE,prior;
        boolean is(long s){return start==s||serverStart==s;}
        /** Where it was drawn last on its user: the strip's own space (StoneEight's) as the world has it, and the frame it was drawn in (StoneMobiusFeature; its light is drawn there, StoneMobiusFx). */
        final Matrix4f worn=new Matrix4f();long wornAt=Long.MIN_VALUE;
        Strip(long start,long serverAge,long received,int seed){this.start=start;this.serverAge=serverAge;this.received=received;this.seed=seed;this.heard=received;}
        /** Seconds on its clock this frame. */
        public float age(float delta){return (serverAge+StandRush.ticks-received+Math.max(0,Math.min(1,delta)))/20f;}
        public boolean on(){return Float.isNaN(ended);}
        public int seed(){return seed;}
        public List<Slide> slides(){return slides;}
        /** When it ends on its clock: as told, or (on still) as its length runs out. */
        public float end(){return Float.isNaN(ended)?LENGTH:ended;}
        /** Whether it gives back as it ends: as told; not yet told, if a blow has slid along it (2.211.0: that lets it go at once). */
        public boolean gives(){return !Float.isNaN(back)?back>0:!slides.isEmpty()&&why!=StoneFreeMobius.AWAY&&why!=StoneFreeMobius.TIME;}
        /** What it gives back (as told; not yet told, MOBIUS_BLAST and what has slid along it). */
        public float back(){return !Float.isNaN(back)?back:StoneFreeRules.mobiusBack(taken);}
        /** How far it has come out of the chest at {@code t} (0 to 1). */
        public float formed(float t){return late?1:clamp(t/FORM);}
        /** How far along each eight it has been drawn from its crossing both ways at {@code t} (0 to 1: all of it; the small one a little after the big one). */
        public float drawn(float t,boolean small){return late?1:smooth((t-(small?.08f:0))/(FORM*.8f));}
        /** Seconds since it came undone at {@code t} (below 0: on still). */
        public float since(float t){return t-end();}
        /** How far it has been flung out as it gives back (0 to 1). */
        public float flung(float t){float e=since(t);return gives()&&e>0?Ease.out(e,0,FLING):0;}
        /** How far it has wound back into the chest, giving nothing back (0 to 1). */
        public float wound(float t){float e=since(t);return !gives()&&e>0?smooth(e/WIND):0;}
        /** How much of it shows at {@code t} (0 to 1). */
        public float shown(float t){
            if(t<0)return 0;
            float e=since(t),in=late?1:smooth(t/.06f);
            if(e<=0)return in;
            if(gives())return in*(1-smooth((e-.08f)/(FLUNG-.08f)));
            return in*(1-smooth((e-WIND*.45f)/(WIND*.55f)));
        }
        /** Whether anything of it shows at {@code t}. */
        public boolean shows(float t){return t>=0&&(on()||since(t)<Math.max(FLUNG,WIND)+.02f);}
        /** How much light it holds at {@code t} (0 to 1): what has slid along it, coming in as the blow slides (as much as MOBIUS_BLAST: all of it). */
        public float charge(float t){
            float c=0;
            for(var s:slides){float a=t-s.at;if(a>=0)c+=s.amount*smooth(a/.12f);}
            return Math.min(1,c/StoneFreeRules.MOBIUS_BLAST);
        }
        /** How big its eights are at {@code t} (of their size, each about its crossing): grown out a little past it and back, flung out big, wound back to nothing. */
        public float size(float t){
            float k=.55f+.45f*(late?1:overshoot(formed(t)));
            float f=flung(t);if(f>0)k*=1+FLUNG_SIZE*f;
            float w=wound(t);if(w>0)k*=1-w;
            return k*(1+.012f*MathHelper.sin(1.7f*t+(seed&31)));
        }
        /** How wide its band is at {@code t} (of its width): breathing a little while it is worn. */
        public float band(float t){
            float g=late?1:smooth(formed(t)*1.4f);
            float b=(.25f+.75f*g)*(1+.06f*MathHelper.sin(2.3f*t));
            float f=flung(t);if(f>0)b*=1-FLUNG_THIN*f;
            return b*(1-wound(t));
        }
        /** How far the holes inside its loops are open at {@code t} (0 to 1). */
        public float holes(float t){
            if(t<0)return 0;
            float open=late?1:overshoot(clamp((t-.04f)/.3f));
            float e=since(t);
            if(e>0)open*=gives()?1-smooth((e-.06f)/.25f):1-smooth(e/(WIND*.8f));
            return Math.max(0,open);
        }
        /**
         * What the blows that slid along face {@code face} do to it at {@code v} along the big eight at {@code t}, into
         * {@code out}: how far it stands out of the body (blocks of the model), how far its threads spread (below 0:
         * squeezed), how much more it is twisted there (radians) and how much light they put in it there (0 to about
         * 2). Where a blow came it is twisted over, squeezed and lit, and two swells run from there along it both ways,
         * through the crossing, standing out, spread, twisting it and lighting it as they pass.
         */
        public void ripple(float v,int face,float t,float[] out){
            float push=0,spread=0,turn=0,lit=0;
            for(var s:slides){
                if(s.face!=face)continue;
                float a=t-s.at;if(a<0||a>SLIDE)continue;
                float g=s.weight();
                float flick=Ease.smooth(a,0,.03f)*(float)Math.exp(-a/.16f);
                float d=StoneEight.wrap(v-s.contact),near=(float)Math.exp(-(d*d)/(.4f*.4f));
                turn+=FLICK*g*flick*near;spread-=.45f*g*flick*near;lit+=1.4f*g*flick*near;
                float env=Ease.smooth(a,0,.05f)*(float)Math.exp(-a/.3f);
                float d1=StoneEight.wrap(v-s.contact-RUN*a),d2=StoneEight.wrap(v-s.contact+RUN*a);
                float w1=(float)Math.exp(-(d1*d1)/(.45f*.45f)),w2=(float)Math.exp(-(d2*d2)/(.45f*.45f));
                push+=SWELL*g*env*(w1+w2);spread+=g*env*(w1+w2);turn+=SWELL_TWIST*g*env*(w1-w2);lit+=1.5f*g*env*(w1+w2);
            }
            out[0]=push;out[1]=Math.max(-.6f,Math.min(1.5f,spread));out[2]=turn;out[3]=Math.min(2,lit);
        }
        /** How far its light has gone round it by {@code t} (laps of each eight): steadily. */
        public float circulated(float t){return ROUND*Math.max(0,t)+(seed&255)*.0039f;}
        /** How strong a blow's flash in all of it is at {@code t} (0 to 1). */
        public float flash(float t){
            float f=0;
            for(var x:slides){float a=t-x.at;if(a>=0&&a<.6f)f=Math.max(f,x.weight()*Ease.smooth(a,0,.02f)*(float)Math.exp(-a/.14f));}
            return f;
        }
    }
    /** Where one point of a strip is at {@code t}: its user's right, up and forward of its middle (blocks of the model), and how much of it shows there (0 to 1). */
    static final class Point {float r,h,f,shown;}
    private static final float[] AT=new float[4],RIPPLE=new float[4];
    /**
     * (2.210.0, as it was polished) The band of one eight at one point along it, in the strip's own space: its middle,
     * the way across it and the way out of it (unit: the way across lies in the body's plane but where it is twisted,
     * and the way out is the band's own face), the way along it (in the body's plane), its half width and half thickness
     * there, how much of it shows, how far its ends have come to a point (1: not at an end) and the light a blow put in
     * it there.
     */
    static final class Frame {float r,h,f,wr,wh,wf,qr,qh,qf,tr,th,half,thick,shown,taper,lit;}
    private static final Frame F=new Frame();
    /**
     * Eight {@code e}'s band on face {@code face} (1 its front, -1 its back) at {@code v} along it at {@code t}, into
     * {@code p}; {@code size}, {@code band} and {@code drawn} its measures then (Strip's, gathered once a frame). Its
     * way along, across and out are a right-handed set on the front, a left-handed one on the back.
     */
    static void frame(Strip s,StoneEight.Shape e,int face,float v,float t,float size,float band,float drawn,Frame p){
        StoneEight.at(e,v,size,AT);
        // across it in its face, square to the way it goes
        float nr=-AT[3],nh=AT[2];
        float push=0,spread=0,turn=0,lit=0;
        if(e==StoneEight.BIG){s.ripple(v,face,t,RIPPLE);push=RIPPLE[0];spread=RIPPLE[1];turn=RIPPLE[2];lit=RIPPLE[3];}
        // (twisted half round at its crossing, and where a blow turns it)
        float tau=StoneEight.twist(v)+turn,ct=MathHelper.cos(tau),st=MathHelper.sin(tau);
        p.wr=ct*nr;p.wh=ct*nh;p.wf=st*face;
        p.qr=-st*nr;p.qh=-st*nh;p.qf=ct*face;
        p.tr=AT[2];p.th=AT[3];
        p.r=AT[0];p.h=AT[1];
        p.f=face*(StoneEight.FACE+StoneEight.over(v)*Math.min(size,1.2f)+push);
        // drawn out from its crossing both ways, its two ends coming to a point
        float from=StoneEight.apart(v,StoneEight.CROSS);
        float ends=drawn>=1?1:smooth((drawn*MathHelper.PI-from)/.3f);
        p.shown=drawn>=1?1:smooth((drawn*MathHelper.PI-from)/.35f+.5f);
        p.taper=ends;
        p.half=e.band()*.5f*band*size*(1+.6f*spread)*(.12f+.88f*ends);
        p.thick=e.thick()*.5f*Math.min(size,1.6f)*(.45f+.55f*Math.min(band,1.4f))*(1+.25f*Math.max(0,spread))*(.3f+.7f*ends);
        p.lit=lit;
    }
    /**
     * Where eight {@code e}'s band is on face {@code face} (1 its front, -1 its back) at {@code v} along it and
     * {@code across} it (-1 its one edge, 1 its other: after once round, a thread at one edge has come to the other),
     * {@code weave} off its band (blocks of the model), at {@code t}; {@code size}, {@code band} and {@code drawn} its
     * measures then (Strip's, gathered once a frame).
     */
    static void place(Strip s,StoneEight.Shape e,int face,float across,float weave,float v,float t,float size,float band,float drawn,Point p){
        frame(s,e,face,v,t,size,band,drawn,F);
        float off=across*F.half;
        p.r=F.r+F.wr*off+F.qr*weave;
        p.h=F.h+F.wh*off+F.qh*weave;
        p.f=F.f+F.wf*off+F.qf*weave;
        p.shown=F.shown;
    }
    /**
     * (2.210.0, as it was polished) How much light is in eight {@code e}'s band at {@code v} along it ({@code s} laps
     * round it by its length) at {@code t} (0 to 2), with {@code lit} a blow's there (Frame's) and {@code flash} all of
     * it lit by a blow (Strip's): a little always, more as a blow slides along it; packets of it running round and round
     * each eight, through its twist and its crossing, each a bright head with a tail fading behind it; each end bright
     * as it is drawn out; all of it a little as it is flung out (its own blue, white only in its packets' heads).
     */
    static float light(Strip st,StoneEight.Shape e,float v,float s,float t,float drawn,float lit,float flash){
        float charge=st.charge(t);
        float rest=.1f+.38f*charge;
        float packet=packet(e,s,st.circulated(t))*(1.2f+.6f*charge)*Ease.smooth(t,.15f,.45f);
        float head=0;
        if(drawn<1){float d=drawn*MathHelper.PI-StoneEight.apart(v,StoneEight.CROSS);head=1.4f*(float)Math.exp(-(d*d)/(.2f*.2f));}
        return Math.min(2,rest+packet+lit+head+.6f*flash+FLUNG_LIGHT*st.flung(t));
    }
    /**
     * How far behind its packet's head a packet's tail runs (of the way between two heads), how long its head is, and how
     * far behind it its tail comes up to its full light (its head and its tail run on into each other: no edge).
     */
    static final float TAIL=.27f,HEAD=.045f,RISE=.06f;
    /**
     * The light of eight {@code e}'s packets {@code s} laps round it (0 to about 1) when they have gone {@code round}
     * laps round it (Strip.circulated): its heads evenly round it, each bright, its tail fading behind it.
     */
    static float packet(StoneEight.Shape e,float s,float round){
        int n=e==StoneEight.BIG?PACKETS:PACKETS_SMALL;
        // how far behind the head ahead of it (of the way between two heads; 0 at a head)
        float q=n*(round-s);q-=(float)Math.floor(q);
        float near=q>.5f?q-1:q;
        // (its tail gone by the next head: nothing of it left at the head)
        return .85f*(float)Math.exp(-q/TAIL)*smooth(q/RISE)*(1-q)+(float)Math.exp(-(near*near)/(HEAD*HEAD));
    }

    private static final Map<UUID,Strip> STRIPS=new HashMap<>();
    /** The local player's H as this client predicts it: begun here as the key says, the press going in the engine's input. */
    static final CastPrediction PREDICTION=EngineClient.register(new CastPrediction("stone_free_mobius",StoneMobius::undo));
    private static Object world;
    private static boolean heldH;
    /** Frames drawn (the strip's places noted in a frame are good for that frame). */
    private static long frames;
    private StoneMobius(){}

    public static void initialize(){
        ClientPlayNetworking.registerGlobalReceiver(StoneFreeMobius.EVENT,(mc,handler,b,response)->{
            int type=b.readUnsignedByte();UUID user=b.readUuid();Identifier dimension=b.readIdentifier();
            long now=b.readLong();boolean on=b.readBoolean();long start=b.readLong(),ready=b.readLong();float taken=b.readFloat();int slid=b.readVarInt();
            int what=b.readUnsignedByte();float a=b.readFloat(),c=b.readFloat(),d=b.readFloat();int other=b.readInt();
            int n=Math.min(64,b.readVarInt());int[] ids=new int[n],did=new int[n];
            for(int i=0;i<n;i++){ids[i]=b.readInt();did[i]=b.readUnsignedByte();}
            if(!Float.isFinite(a)||!Float.isFinite(c)||!Float.isFinite(d)||!Float.isFinite(taken))return;
            mc.execute(()->{
                if(!MapClient.enabled()||mc.world==null||!mc.world.getRegistryKey().getValue().equals(dimension))return;
                changed(mc);
                event(mc,user,type,now,on,start,ready,taken,slid,what,a,c,d,other,ids,did);
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->mc.execute(()->{STRIPS.clear();PREDICTION.clear();world=null;heldH=false;StoneMobiusFx.clear();StoneMobiusSounds.clear(mc);}));
        ClientTickEvents.END_CLIENT_TICK.register(StoneMobius::tick);
        // (a frame begins: places noted before it are of the last one)
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.START.register(c->frames++);
    }
    private static void changed(MinecraftClient mc){
        if(world==mc.world)return;
        STRIPS.clear();PREDICTION.clear();world=mc.world;StoneMobiusFx.clear();StoneMobiusSounds.clear(mc);
    }
    private static int seed(long start,UUID id){return (int)(start*31+id.getLeastSignificantBits())^0x3b91;}
    private static void event(MinecraftClient mc,UUID id,int type,long now,boolean on,long start,long ready,float taken,int slid,int what,float a,float c,float d,int other,int[] ids,int[] did){
        long time=mc.world.getTime();
        var s=STRIPS.get(id);
        switch(type){
            case StoneFreeMobius.MADE->{
                if(what==0){
                    // the local player's, predicted here: the strip drawn here that it is now knows the server's start;
                    // one this client never drew is drawn from the word, and the prediction takes it up
                    if(own(mc,id)){
                        long here=PREDICTION.began(start,time);
                        if(here==CastPrediction.NONE){PREDICTION.took(start,time);s=STRIPS.get(id);}
                        else if(s!=null&&s.here&&s.pressedAt==here){s.serverStart=start;s.heard=StandRush.ticks;s.ready=ready;return;}
                    }
                    s=new Strip(start,now-start,StandRush.ticks,seed(start,id));s.ready=ready;STRIPS.put(id,s);
                }else if(s!=null&&s.is(start)){
                    // told again: it is on still
                    s.heard=StandRush.ticks;s.taken=Math.max(s.taken,taken);s.slid=Math.max(s.slid,slid);
                }else if(on){
                    // someone who came near since it began: drawn out already
                    s=late(id,start,now,ready,taken,slid);
                }
            }
            case StoneFreeMobius.SLID->{
                if(s==null||!s.is(start)){if(!on)return;s=late(id,start,now,ready,taken,Math.max(0,slid-1));}
                s.heard=StandRush.ticks;s.taken=Math.max(s.taken,taken);s.slid=Math.max(s.slid,slid);
                float t=Math.max(0,s.age(0));
                var user=mc.world.getPlayerByUuid(id);
                float body=user==null?a+180:user.bodyYaw;
                s.slides.add(new Slide(t,a,c,d,other,s.seed*131+s.slides.size()*17+7,round(body,a)));
                while(s.slides.size()>12)s.slides.remove(0);
                // (2.211.0) the blow lets it go at once (the server's word of it comes this same tick): flung out from now
                if(s.on())s.ended=t;
                var me=mc.player;
                StoneMobiusSounds.block(mc,me!=null&&(me.getUuid().equals(id)||me.getId()==other),user==null?null:user.getPos());
            }
            case StoneFreeMobius.UNDONE->{
                if(s==null||!s.is(start))return;
                s.heard=StandRush.ticks;s.ready=ready;s.why=what;s.back=d;s.hit=ids;s.did=did;s.taken=Math.max(s.taken,taken);
                if(s.on()){
                    // (its time run out: it ends at its length on its clock, as drawn here already; let go or cut short: now)
                    float t=Math.max(0,s.age(0));
                    s.ended=what==StoneFreeMobius.TIME?Math.min(t,LENGTH):GoldCasts.when(s.here,now,start,t);
                }
                // (2.211.0) let go by a blow: flung out, giving back
                if(what==StoneFreeMobius.LET_GO&&d>0){
                    var me=mc.player;boolean ours=me!=null&&me.getUuid().equals(id);
                    if(me!=null)for(int x:ids)if(x==me.getId())ours=true;
                    var user=mc.world.getPlayerByUuid(id);
                    StoneMobiusSounds.release(mc,ours,user==null?null:user.getPos());
                }
            }
            default->{}
        }
    }
    /** A strip first heard of partway through. */
    private static Strip late(UUID id,long start,long now,long ready,float taken,int slid){
        var s=new Strip(start,now-start,StandRush.ticks,seed(start,id));
        s.late=now-start>2;s.ready=ready;s.taken=taken;s.slid=slid;
        STRIPS.put(id,s);
        return s;
    }
    /** Where round its user a blow going {@code way} (a yaw) came to them, facing {@code body} (a yaw): 0 ahead, a right angle to their right. */
    static float round(float body,float way){
        double b=Math.toRadians(body),w=Math.toRadians(way);
        // toward its striker, against the way the blow went; their forward and their right
        double sx=Math.sin(w),sz=-Math.cos(w),fx=-Math.sin(b),fz=Math.cos(b),rx=-Math.cos(b),rz=-Math.sin(b);
        return (float)Math.atan2(sx*rx+sz*rz,sx*fx+sz*fz);
    }
    private static void tick(MinecraftClient mc){
        if(mc.world==null||mc.isPaused())return;
        changed(mc);
        for(var it=STRIPS.entrySet().iterator();it.hasNext();){
            var s=it.next().getValue();float t=s.age(0);
            // no word of it for long (its user went far off, or it ended unheard): it winds back
            if(s.on()&&(t>LENGTH+1.5f||StandRush.ticks-s.heard>SILENT&&!(s.here&&s.serverStart==Long.MIN_VALUE))){s.ended=Math.max(0,Math.min(t,LENGTH));if(Float.isNaN(s.back))s.back=0;}
            s.slides.removeIf(x->t>x.at+SLIDE+1);
        }
        StoneMobiusSounds.tick(mc,STRIPS);
        if(heldH&&(mc.player==null||mc.currentScreen!=null))heldH=false;
    }
    /** The frame being drawn (counted as each begins: a strip's place noted in it is good for it alone). */
    static long frames(){return frames;}

    // ───────────────────────────── the key ─────────────────────────────

    /** Whether the server takes Stone Free's H as the Möbius strip (StoneFreeMobius.ENGINE) through the engine's input. */
    static boolean engine(){return EngineClient.canEngine()&&ClientPlayNetworking.canSend(StoneFreeMobius.ENGINE);}
    private static boolean own(MinecraftClient mc,UUID id){return mc.player!=null&&mc.player.getUuid().equals(id)&&engine();}
    /** H: the Möbius strip. Whether the key was this skill's (Stone Free's user's on the map). */
    public static boolean key(long window,int key,int action,int modifiers){
        var mc=MinecraftClient.getInstance();
        if(key!=GLFW.GLFW_KEY_H||mc.player==null||window!=mc.getWindow().getHandle())return false;
        if(action==GLFW.GLFW_RELEASE){if(!heldH)return false;heldH=false;return true;}
        if(heldH)return true;
        if(action!=GLFW.GLFW_PRESS||mc.currentScreen!=null||!MapClient.enabled()||!StandManager.stoneFree(mc.player))return false;
        heldH=true;
        if(StonePresence.out(mc.player)&&CombatClient.combatInput()&&engine()){
            changed(mc);
            // (it takes nothing of its user's hands: a punch in flight does not give way to it)
            EngineClient.skill(PREDICTION,SkillKeys.H,SkillKeys.TAP,null,predict(mc),false);
        }
        return true;
    }
    /**
     * H pressed here: the strip is made at once if it may be as far as this client knows (the stand out, its user not
     * held, staggered or riding, it not on; it ready again: the rest's edge left to the server). What it did.
     */
    private static int predict(MinecraftClient mc){
        var pl=mc.player;long now=mc.world.getTime();UUID id=pl.getUuid();var old=STRIPS.get(id);
        boolean free=StandManager.stoneFree(pl)&&StonePresence.out(pl)&&!pl.hasVehicle()&&!pl.isSleeping()&&!HitStunClient.localStunned()&&!(old!=null&&old.on());
        int did=PREDICTION.press(now,free,GoldCasts.ready(old==null?0:old.ready));
        if(GoldCasts.started(did)){
            var s=new Strip(now,0,StandRush.ticks,seed(now,id));
            s.here=true;s.pressedAt=now;s.prior=old==null?0:old.ready;s.ready=s.prior;
            STRIPS.put(id,s);
        }
        return did;
    }
    /** A strip predicted here that the server never began (CastPrediction: {@code start} its press's tick here): it winds back, its rest as it was. */
    static void undo(long start){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return;
        var s=STRIPS.get(mc.player.getUuid());
        if(s==null||!s.here||s.pressedAt!=start||s.serverStart!=Long.MIN_VALUE)return;
        if(s.on()){s.ended=Math.max(0,s.age(0));s.why=StoneFreeMobius.AWAY;s.back=0;}
        s.ready=s.prior;
    }

    // ───────────────────────────── what others ask ─────────────────────────────

    /** This player's strip (null if none was heard). */
    public static Strip of(UUID id){return STRIPS.get(id);}
    /** Every strip heard of (StoneMobiusFx draws their light). */
    static Map<UUID,Strip> all(){return STRIPS;}
    /** Whether this player's chest is a Möbius strip now (as far as this client knows). */
    public static boolean wearing(UUID id){var s=STRIPS.get(id);return s!=null&&s.on()&&s.age(0)>=0;}
    /**
     * (2.211.0, "10초동안은 데미지 1.5배 상승") What of its harm {@code dealer} deals now (MOBIUS_DEALT while their strip
     * holds, or 1): the damage numbers this client shows of what its player deals (HitFeedback), as the server deals it.
     */
    public static float dealt(net.minecraft.entity.Entity dealer){return dealer!=null&&wearing(dealer.getUuid())?StoneFreeRules.MOBIUS_DEALT:1;}
    /** Whether this client's player wears it now: nothing of a blow moves them (their own client moves them: the server's pushes are let go by). */
    public static boolean localWearing(){var p=MinecraftClient.getInstance().player;return p!=null&&wearing(p.getUuid());}
    /** The world tick this player's strip is ready again (0 if it was not made, or it is on still: its rest runs from its end). */
    public static long ready(UUID id){var s=STRIPS.get(id);return s==null||s.on()?0:s.ready;}
    /** This player's stand is not Stone Free: its rest is gone, as the server forgets it. */
    public static void forget(UUID id){var s=STRIPS.get(id);if(s!=null)s.ready=0;}
    /**
     * How far this player's body comes undone into thread for their strip this frame (StoneBodyHoles: the body's shader;
     * 0 none): for a moment as it is drawn out of the chest, as a blow slides along it, and as it ends.
     */
    public static float chest(UUID id,float delta){
        var s=STRIPS.get(id);if(s==null)return 0;
        float t=s.age(delta);if(!s.shows(t))return 0;
        float c=s.late?0:CHEST*smooth(t/.08f)*(1-smooth((t-.22f)/.3f));
        for(var x:s.slides){float a=t-x.at;if(a>=0&&a<.6f)c=Math.max(c,.16f*x.weight()*smooth(a/.04f)*(1-smooth((a-.05f)/.4f)));}
        float e=s.since(t);
        if(e>0)c=Math.max(c,CHEST*.8f*smooth(e/.04f)*(1-smooth((e-.1f)/.35f)));
        return c;
    }
    /** How far its user's body comes undone for it at most (the shader's own measure: its upper body thread, its legs whole). */
    static final float CHEST=.34f;
    /** How far the holes inside this player's eights are open this frame (0 none: StoneBodyHoles cuts them). */
    public static float holes(UUID id,float delta){
        var s=STRIPS.get(id);if(s==null)return 0;
        float t=s.age(delta);
        return s.shows(t)?s.holes(t):0;
    }
    /** How hard a blow sliding along it throws its user's threads out (the shader's pulse, 0 to 1). */
    public static float pulse(UUID id,float delta){
        var s=STRIPS.get(id);if(s==null)return 0;
        float t=s.age(delta),p=0;
        for(var x:s.slides){float a=t-x.at;if(a<0)continue;p=Math.max(p,smooth(a/.05f)*(1-smooth((a-.05f)/.5f)));}
        return p;
    }
    /**
     * How much the strip shakes this client's camera now (degrees, 0 if none; KagenoCamera): its user's, a small jolt as
     * the blow slides along it and the giving back with it; whom the giving back struck and everyone near it, the giving
     * back, less the farther off.
     */
    public static float shake(float delta){
        var mc=MinecraftClient.getInstance();if(mc.player==null||STRIPS.isEmpty())return 0;
        float most=0;UUID me=mc.player.getUuid();int mine=mc.player.getId();
        for(var entry:STRIPS.entrySet()){
            var s=entry.getValue();float t=s.age(delta);if(!s.shows(t))continue;
            boolean own=entry.getKey().equals(me);
            if(own)for(var x:s.slides)most=Math.max(most,.9f*x.weight()*DiamondRushHits.bump(t,x.at,.09f));
            if(!s.gives())continue;
            float burst=DiamondRushHits.bump(t,s.end(),.14f)*(.6f+.4f*Math.min(1,s.back()/30f));
            if(burst<=0)continue;
            if(own){most=Math.max(most,2.4f*burst);continue;}
            boolean struck=false;for(int id:s.hit)if(id==mine)struck=true;
            if(struck){most=Math.max(most,3f*burst);continue;}
            var user=mc.world.getPlayerByUuid(entry.getKey());if(user==null)continue;
            float near=MathHelper.clamp((float)(1-(mc.player.distanceTo(user)-4)/10),0,1);
            most=Math.max(most,1.6f*burst*near);
        }
        return most;
    }
    /** For the checks: this player's strip as "on,age,taken,slid,slides,gives,ended,why,back,hit", or "none". */
    public static String describe(UUID id,float delta){
        var s=STRIPS.get(id);if(s==null)return "none";
        float t=s.age(delta);
        return String.format(java.util.Locale.ROOT,"%d,%.2f,%.1f,%d,%d,%d,%.2f,%d,%.1f,%d",s.on()?1:0,t,s.taken,s.slid,s.slides.size(),s.gives()?1:0,Float.isNaN(s.ended)?-1f:s.ended,s.why,Float.isNaN(s.back)?-1f:s.back,s.hit.length);
    }
    /** For the checks: the local player's strip as drawn here or not, and its prediction's counters. */
    public static String predictedDescribe(UUID id){
        var s=STRIPS.get(id);
        return (s==null?"none":s.here?(s.serverStart!=Long.MIN_VALUE?"bound":"here"):"word")+"["+GoldCasts.counters(PREDICTION)+"]";
    }

    static float smooth(float v){v=v<0?0:v>1?1:v;return v*v*(3-2*v);}
    static float clamp(float v){return v<0?0:v>1?1:v;}
    /** Past its end a little and back (0 at 0, about 1.05 on the way, 1 at 1). */
    static float overshoot(float v){
        if(v<=0)return 0;if(v>=1)return 1;
        float x=v-1;
        return 1+2.2f*x*x*x+1.2f*x*x;
    }
    /** The way round from {@code b} to {@code a} (radians, -π to π). */
    static float gap(float a,float b){
        float d=(a-b)%MathHelper.TAU;
        if(d>MathHelper.PI)d-=MathHelper.TAU;else if(d<-MathHelper.PI)d+=MathHelper.TAU;
        return d;
    }
}
