package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.EffectMesh;
import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.kageno.FxLib;
import dev.sangwoo.celestialfall.client.vfx.FxFrame;
import dev.sangwoo.celestialfall.client.vfx.FxTex;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Paint;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Shape;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;

/**
 * Crazy Diamond's restoration mode turning (2.172.0, DiamondMode): the stand's light bursts round it in its new colour
 * (the restoring light's yellow as it turns on, the pink of its body as it turns off), drawn with the textured effects
 * (a new character's are: "새 방식"), small (user request, 2.167.0: "너무 큰 이펙트가 아니고 퀄리티가 좋게"), nothing over
 * the screen: a flash on its chest and a glow breathing out, a ring of light running out round it at its waist and
 * another round its user's feet, glints spiralling up round it, the world round it lit. Every piece is a function of the
 * seconds since the mode changed as seen here (DiamondMode.since: smooth at any frame rate). Only for a change seen here:
 * one who comes into sight already in it shows no burst. Should the textured effects not be drawable, a plain flash and
 * ring are drawn flat.
 */
final class DiamondModeFx {
    private DiamondModeFx(){}
    static final FxTex.Palette PINK=FxTex.Palette.DIAMOND,YELLOW=FxTex.Palette.RESTORE;
    /** How long the burst plays (seconds: the mode's flare). */
    static final float LIFE=DiamondMode.BURST;
    /** Where each ring shape's front lies (of its half). */
    static final double RING_B_FRONT=.76;
    /** How high its chest and its waist are over the stand's feet (blocks at its size 1). */
    static final double CHEST=1.3,WAIST=.95;
    /** How many glints spiral up round it. */
    static final int GLINTS=14;
    /** Flat colours for the plain version. */
    static final int GOLD=0xffd84a,LEMON=0xfff6b0,PINKC=0xff79c8,PALE=0xffd4ee;

    /** One turning this frame: whose, how long since (seconds), to what, the stand's body where it was drawn (null if it was not), its user's feet and height. */
    record Shown(UUID user,float t,boolean on,StandPresence.Body body,Vec3d feet,double tall){
        FxTex.Palette pal(){return on?YELLOW:PINK;}
        int seed(){return (int)(user.getLeastSignificantBits()*31)+(on?7:3);}
        double scale(){return body==null?1:body.scale();}
        /** Where the burst is: the stand's chest, or its user's should it not be drawn. */
        Vec3d chest(){return body!=null?body.at().add(0,CHEST*body.scale(),0):feet.add(0,tall*.6,0);}
        Vec3d waist(){return body!=null?body.at().add(0,WAIST*body.scale(),0):feet.add(0,tall*.45,0);}
    }
    private static final List<Shown> FRAME=new ArrayList<>();

    /** Gathers this frame's turns (within 96 blocks of the camera); returns whether any show. */
    static boolean prepare(MinecraftClient mc,float delta,Vec3d camera){
        FRAME.clear();
        if(mc.world==null)return false;
        for(UUID id:DiamondMode.turned()){
            float t=DiamondMode.since(id,delta);if(Float.isNaN(t)||t<0||t>=LIFE)continue;
            var p=mc.world.getPlayerByUuid(id);
            if(p==null||p.isInvisible()||p.getPos().squaredDistanceTo(camera)>96*96)continue;
            FRAME.add(new Shown(id,t,DiamondMode.turnedOn(id),DiamondPresence.body(id),p.getLerpedPos(delta),p.getHeight()));
        }
        return !FRAME.isEmpty();
    }

    static Paint light(FxTex.Palette pal,float alpha,float heat){return Paint.light(pal,alpha,heat);}
    /** 0 within a block of the camera, 1 from 2.6 blocks: what passes by the lens is not laid over the screen. */
    static float near(FxTex.Mesh m,Vec3d p){return Ease.smooth((float)p.distanceTo(m.camera()),1f,2.6f);}

    /** The textured burst (its light only: nothing of it is ink). */
    static void tex(FxTex.Mesh m){
        if(!m.light())return;
        for(var s:FRAME){
            float t=s.t,life=t/LIFE,la=Ease.smooth(t,0,.02f),kick=la*(1-life)*(1-life);
            var pal=s.pal();double sc=s.scale();int seed=s.seed();
            Vec3d chest=s.chest(),waist=s.waist();float nc=near(m,chest);
            // a flash on its chest, and a glow breathing out
            m.sprite(chest,.72*sc,Ease.hash(seed)*6+t*1.2,Shape.FLARE,light(pal,kick*nc,1.6f).seed(seed));
            m.sprite(chest,.42*sc,Ease.hash(seed+1)*6-t*1.8,Shape.FLARE_B,light(pal,kick*nc,1.85f).seed(seed+1));
            m.sprite(chest,(.8+.5*Ease.out(life,0,.6f))*sc,0,Shape.GLOW,light(pal,.42f*la*(1-Ease.smooth(life,.15f,1))*nc,1.05f));
            // a ring running out round it at its waist, and one round its user's feet
            double R=(.25+1.15*Ease.out(life,0,1))*sc/RING_B_FRONT;
            m.plane(waist,new Vec3d(R,0,0),new Vec3d(0,0,R),Shape.RING_B,light(pal,.6f*la*(1-life)*near(m,waist),.9f).worn(Ease.smooth(life,.35f,1),.2f).seed(seed+2));
            float lf=Math.min(1,life*1.3f);double RF=(.3+1.25*Ease.out(lf,0,1))/RING_B_FRONT;
            Vec3d floor=s.feet.add(0,.05,0);
            m.plane(floor,new Vec3d(RF,0,0),new Vec3d(0,0,RF),Shape.RING_B,light(pal,.5f*la*(1-lf)*near(m,floor),.85f).worn(Ease.smooth(lf,.35f,1),.2f).seed(seed+3));
            // glints spiralling up round it
            Vec3d base=s.body!=null?s.body.at():s.feet;
            for(int k=0;k<GLINTS;k++){
                float born=.014f*k,u=(t-born)/(.36f+.14f*(float)Ease.hash(seed+k*3));if(u<0||u>=1)continue;
                double az=Ease.hash(seed+k*5)*Math.PI*2+u*2.4,r=(.42+.22*Ease.hash(seed+k*7))*sc*(1-.35*u);
                Vec3d q=base.add(Math.cos(az)*r,(.15+2.0*Ease.out(u,0,1))*sc,Math.sin(az)*r);
                m.sprite(q,(.07+.05*(1-u))*sc,u*3+k,Shape.FLARE_B,light(pal,(1-u)*(1-u)*la*near(m,q),1.6f).seed(seed+k*11));
            }
        }
    }
    /** The plain version (only when the textured effects cannot be drawn): a flash and a ring. */
    static void additive(EffectMesh m){
        if(FxTex.ready())return;
        for(var s:FRAME){
            float life=s.t/LIFE,k=Ease.smooth(s.t,0,.02f)*(1-life);
            m.softDisc(s.chest(),.6*s.scale(),s.on?LEMON:PALE,.7f*k*(1-life));
            FxLib.ringPlane(m,s.waist(),new Vec3d(1,0,0),new Vec3d(0,0,1),(.25+1.15*Ease.out(life,0,1))*s.scale(),.07,s.on?GOLD:PINKC,.75f*k);
        }
    }
    /** The effect layer: the world round it lit in its new colour as it turns. */
    static void frame(FxFrame f,Vec3d camera){
        for(var s:FRAME){
            float life=s.t/LIFE,k=Ease.smooth(s.t,0,.02f)*(1-Ease.smooth(life,.1f,1));
            if(k>.01f)f.light(s.chest(),s.on?0xffd84a:0xff79c8,5,1.8f*k);
        }
    }
}
