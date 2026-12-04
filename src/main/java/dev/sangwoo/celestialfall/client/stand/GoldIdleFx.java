package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.EffectMesh;
import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.kageno.FxLib;
import dev.sangwoo.celestialfall.client.vfx.FxFrame;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.client.stand.GoldHealFx.LEAF;
import static dev.sangwoo.celestialfall.client.stand.GoldHealFx.LEAF_DEEP;
import static dev.sangwoo.celestialfall.client.stand.GoldHealFx.LEAF_INK;
import static dev.sangwoo.celestialfall.client.stand.GoldHealFx.LEAF_PALE;
import static dev.sangwoo.celestialfall.client.stand.GoldRushFx.AMBER;
import static dev.sangwoo.celestialfall.client.stand.GoldRushFx.GOLD;
import static dev.sangwoo.celestialfall.client.stand.GoldRushFx.PALE;
import static dev.sangwoo.celestialfall.client.stand.GoldRushFx.WHITE;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.right;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.way;

/**
 * (2.166.0) The little golden flower in Gold Experience's palm as it holds its hand out at rest (GoldIdle's PALM: it
 * gives life), drawn with its rush's on the effect layer (StandRushFx calls it pass by pass), on the palm where its right
 * hand is drawn (GoldExperienceRenderer tells: the hand it holds out to its right), so it goes with the hand as the
 * body breathes and floats. Small and soft, a little wider than the hand when it is open:
 * <ul>
 * <li>A mote of gold comes down turning into the palm (0.9 to 1.4 s) and a ring of light opens on it as it lands.</li>
 * <li>A green shoot grows up out of the palm (1.4 to 2.2 s), two leaves unfolding from it as it passes them.</li>
 * <li>At its top a bud opens into six golden petals (2.25 to 3.1 s), held there swaying a little, their tips glinting.</li>
 * <li>From 3.85 s the flower goes up in motes of light and the shoot fades, gone by 4.55 s, before the hand is lowered.</li>
 * </ul>
 * None of it over the screen. Every part is a function of how far into the act it is and how far it is let be.
 */
final class GoldIdleFx {
    /** Its times (seconds into the act): the mote comes down, lands, the shoot grows, the bud shows, the flower is open, goes, is gone. */
    static final float MOTE=.9f,LANDS=1.4f,GROWN=2.2f,BUD=2.05f,OPEN_FROM=2.25f,OPEN=3.1f,FADE=3.85f,GONE=4.55f;
    /** Above the hand's middle the palm is (blocks, at its size): half the hand's thickness and a little. */
    static final double PALM=.16;
    /** The shoot's height, a leaf's and a petal's length (blocks, at the stand's size, before SIZE). */
    static final double STEM=.28,LEAF_LEN=.105,PETAL=.12;
    /** How much larger than these all of it is drawn (the shoot, its leaves and petals, its lines, the mote, the glows): seen from behind its user in the game's camera, a little flower must still read as one. */
    static final double SIZE=1.6;
    static final int PETALS=6,MOTES=8;
    /** The petals' dark edge. */
    static final int PETAL_INK=0x6a3a06;
    record Shown(GoldPresence.Palm palm,Vec3d base,Vec3d forward,Vec3d right,double scale,double size){}
    private static final List<Shown> FRAME=new ArrayList<>();
    private GoldIdleFx(){}

    /** Gathers this frame's flowers (within 64 blocks of the camera); returns whether any show. */
    static boolean prepare(MinecraftClient mc,float tickDelta,Vec3d camera){
        FRAME.clear();
        for(var p:GoldPresence.palms()){
            if(p.hand()==null||p.body()==null||p.hand().squaredDistanceTo(camera)>64*64)continue;
            double scale=p.body().scale();
            Vec3d f=way(p.body().yaw());
            FRAME.add(new Shown(p,p.hand().add(0,PALM*scale,0),f,right(f),scale,scale*SIZE));
        }
        return !FRAME.isEmpty();
    }

    /** How far the whole of it shows {@code u} seconds in (0 to 1): from the mote's coming till it is gone. */
    static float shown(float u){return Ease.smooth(u,MOTE-.05f,MOTE+.1f)*(1-Ease.smooth(u,FADE+.1f,GONE));}
    /** How far the shoot has grown (0 to 1). */
    static float grown(float u){return Ease.out(u,LANDS+.05f,GROWN);}
    /** How far the flower has opened (0 to 1), and how much of the bud shows. */
    static float open(float u){return Ease.out(u,OPEN_FROM,OPEN);}
    static float bud(float u){return Ease.smooth(u,BUD,BUD+.25f);}
    /** How far it sways (radians, about the way the stand faces) {@code u} seconds in: a little, slowly. */
    static double sway(float u){return Math.toRadians(6)*Math.sin(Math.PI*2*u/2.3)*grown(u);}
    /** The way up the shoot (a unit vector), swayed. */
    static Vec3d up(Shown s,float u){double a=sway(s.palm.u());return new Vec3d(0,Math.cos(a),0).add(s.right.multiply(Math.sin(a)));}
    /** The shoot's top (where the flower is). */
    static Vec3d top(Shown s){float u=s.palm.u();return s.base.add(up(s,u).multiply(STEM*grown(u)*s.size));}
    /** A point {@code k} of the way up the shoot (bent a little toward the top). */
    static Vec3d along(Shown s,double k){
        float u=s.palm.u();double a=sway(u)*k;
        Vec3d d=new Vec3d(0,Math.cos(a),0).add(s.right.multiply(Math.sin(a)));
        return s.base.add(d.multiply(STEM*grown(u)*s.size*k));
    }
    /** How much of something at {@code p} shows this near the camera: nothing within a third of a block, all of it from one block. */
    static float clear(EffectMesh m,Vec3d p){return Ease.smooth((float)m.camera().distanceTo(p),.35f,1f);}

    // ───────────────────────────── the passes ─────────────────────────────

    /** Under the light: the shoot, its leaves and the petals, each over its dark edge. */
    static void alpha(EffectMesh m){
        for(var s:FRAME){
            float u=s.palm.u(),a=s.palm.go()*shown(u)*clear(m,s.base);if(a<=0)continue;
            float g=grown(u);
            if(g>0){
                Vec3d mid=along(s,.5),top=top(s);
                double w=.022*s.size;
                m.line(s.base,mid,w*1.6,LEAF_INK,.8f*a);m.line(mid,top,w*1.4,LEAF_INK,.8f*a);
                m.line(s.base,mid,w,LEAF_DEEP,a);m.line(mid,top,w*.8,LEAF,a);
                leaves(m,s,u,a,true);leaves(m,s,u,a,false);
            }
            petals(m,s,u,a,true);petals(m,s,u,a,false);
        }
    }
    /** Its two leaves, each unfolding from the shoot as the shoot grows past it. */
    private static void leaves(EffectMesh m,Shown s,float u,float a,boolean ink){
        for(int k=0;k<2;k++){
            double at=k==0?.38:.62;
            float unfold=Ease.out((float)(grown(u)-at),0,.35f);if(unfold<=0)continue;
            Vec3d root=along(s,at);
            // out to either side, a little turned from its right so it shows from in front and from the side
            double turn=Math.toRadians(k==0?25:205);
            Vec3d out=s.right.multiply(Math.cos(turn)).add(s.forward.multiply(Math.sin(turn)));
            Vec3d upway=up(s,u);
            double rise=Math.toRadians(80-50*unfold);
            Vec3d dir=upway.multiply(Math.cos(rise)).add(out.multiply(Math.sin(rise))).normalize();
            double len=LEAF_LEN*s.size*(.3+.7*unfold);
            Vec3d tip=root.add(dir.multiply(len));
            Vec3d across=dir.crossProduct(out).normalize();if(!Double.isFinite(across.x))across=s.forward;
            if(ink)m.needle(root.subtract(dir.multiply(len*.08)),tip.add(dir.multiply(len*.1)),across,len*.62,.42,LEAF_INK,.85f*a);
            else{m.needle(root,tip,across,len*.46,.42,LEAF,a);m.needle(root.add(dir.multiply(len*.1)),tip.subtract(dir.multiply(len*.14)),across,len*.14,.45,LEAF_PALE,.9f*a);}
        }
    }
    /** The bud at the shoot's top, opening into six petals; shrinking as the flower goes up in motes. */
    private static void petals(EffectMesh m,Shown s,float u,float a,boolean ink){
        float b=bud(u);if(b<=0)return;
        float o=open(u),going=Ease.smooth(u,FADE,GONE-.15f);
        Vec3d top=top(s),upway=up(s,u);
        double tilt=Math.toRadians(14+60*o),len=PETAL*s.size*(.45+.55*Math.max(b,o))*(1-.6*going);
        double spin=Math.toRadians(20)*u;
        for(int k=0;k<PETALS;k++){
            double ang=spin+k*Math.PI*2/PETALS;
            Vec3d radial=s.right.multiply(Math.cos(ang)).add(s.forward.multiply(Math.sin(ang)));
            Vec3d dir=upway.multiply(Math.cos(tilt)).add(radial.multiply(Math.sin(tilt))).normalize();
            Vec3d across=dir.crossProduct(radial).normalize();if(!Double.isFinite(across.x))across=s.forward;
            Vec3d tip=top.add(dir.multiply(len));
            float pa=a*b;
            if(ink)m.needle(top.subtract(dir.multiply(len*.06)),tip.add(dir.multiply(len*.1)),across,len*.7,.55,PETAL_INK,.85f*pa);
            else{m.needle(top,tip,across,len*.55,.55,GOLD,pa);m.needle(top.add(dir.multiply(len*.12)),tip.subtract(dir.multiply(len*.2)),across,len*.2,.5,PALE,.85f*pa);}
        }
    }

    /** The light: the mote coming down, the ring as it lands, the palm's glow, the flower's heart and its tips' glints, and the motes it goes up in. */
    static void additive(EffectMesh m){
        for(var s:FRAME){
            float u=s.palm.u(),go=s.palm.go(),near=clear(m,s.base);if(go*near<=0)continue;
            // the mote: down from above the palm, turning, into it
            float v=Ease.unit(u,MOTE,LANDS);
            if(u>MOTE-.05f&&u<LANDS+.05f){
                double fall=Math.pow(1-v,1.5),ang=6*v;
                Vec3d q=s.base.add(s.right.multiply(Math.cos(ang)*.12*(1-v)*s.size)).add(s.forward.multiply(Math.sin(ang)*.12*(1-v)*s.size)).add(0,.55*fall*s.size,0);
                float a=go*near*Ease.smooth(u,MOTE-.05f,MOTE+.08f)*(1-Ease.smooth(u,LANDS-.02f,LANDS+.05f));
                m.softDisc(q,.08*s.size,AMBER,.4f*a);m.star(q,.05*s.size,PALE,.9f*a);
            }
            // a ring of light opens on the palm as it lands
            float r=Ease.unit(u,LANDS,LANDS+.4f);
            if(r>0&&r<1)FxLib.ringPlane(m,s.base,s.right,s.forward,(.04+.2*Ease.out(r,0,1))*s.size,.02*s.size,PALE,.7f*go*near*(1-r));
            // the palm glows while the flower is in it
            float glow=glow(u);
            if(glow>0){
                float breathe=.85f+.15f*(float)Math.sin(u*Math.PI*2/1.6);
                m.softDisc(s.base,.18*s.size*breathe,GOLD,.22f*glow*go*near);m.softDisc(s.base,.08*s.size,PALE,.3f*glow*go*near);
            }
            // the flower's heart, and its tips glinting now and then
            float b=bud(u)*(1-Ease.smooth(u,FADE,GONE-.15f));
            if(b>0){
                Vec3d top=top(s);
                m.softDisc(top,.07*s.size,AMBER,.45f*b*go*near);m.star(top,.045*s.size*(.6+.4*open(u)),WHITE,.7f*b*go*near);
                float o=open(u);
                if(o>.9f)for(int k=0;k<2;k++){
                    float tw=(float)Math.max(0,Math.sin((u-OPEN)*Math.PI*1.5+k*2.1));
                    double ang=Math.toRadians(20)*u+(k*3)*Math.PI*2/PETALS,tilt=Math.toRadians(74);
                    Vec3d radial=s.right.multiply(Math.cos(ang)).add(s.forward.multiply(Math.sin(ang)));
                    Vec3d tip=top.add(up(s,u).multiply(Math.cos(tilt)*PETAL*s.size)).add(radial.multiply(Math.sin(tilt)*PETAL*s.size));
                    m.star(tip,.035*s.size,PALE,.8f*tw*tw*b*go*near);
                }
            }
            // it goes up in motes of light
            float rise=Ease.unit(u,FADE-.1f,GONE);
            if(rise>0&&rise<1)for(int k=0;k<MOTES;k++){
                float mine=(rise-.25f*(float)Ease.hash(k*17+3))/.75f;if(mine<=0||mine>=1)continue;
                double ang=Ease.hash(k*13+5)*Math.PI*2+mine*2.2;
                Vec3d q=top(s).add(s.right.multiply(Math.cos(ang)*(.03+.09*mine)*s.size)).add(s.forward.multiply(Math.sin(ang)*(.03+.09*mine)*s.size)).add(0,(.05+.45*mine)*s.size,0);
                float a=(float)Math.sin(mine*Math.PI)*go*near;
                m.softDisc(q,.05*s.size,k%3==0?LEAF_DEEP:AMBER,.35f*a);m.star(q,(.03+.02*Ease.hash(k*7))*s.size,k%3==0?LEAF_PALE:PALE,.85f*a);
            }
        }
    }
    /** How strongly the palm glows {@code u} seconds in. */
    static float glow(float u){return Ease.smooth(u,LANDS-.05f,LANDS+.2f)*(1-Ease.smooth(u,FADE+.2f,GONE));}

    /** The effect layer: the flower lights the hand about it a little, gold. */
    static void frame(FxFrame f,Vec3d camera){
        for(var s:FRAME){
            float g=glow(s.palm.u())*s.palm.go();
            if(g>0)f.light(s.base.add(0,.08,0),0xffe6a0,3,.9f*g);
        }
    }
}
