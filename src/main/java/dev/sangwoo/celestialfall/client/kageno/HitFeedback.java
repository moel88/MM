package dev.sangwoo.celestialfall.client.kageno;

import dev.sangwoo.celestialfall.client.EffectMesh;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The game's generic hit feedback seen in every dummy demo of the review, shown to the attacker:
 * a red cumulative damage number with a dark outline on the target's chest (reset per combo) and
 * a dark-red blood streak with splatter along the attack direction.
 */
public final class HitFeedback {
    private HitFeedback(){}
    private static final class Number{double total;long last;int pop;}
    private record Blood(int entity,Vec3d at,Vec3d dir,long born,int seed){}
    private static final Map<Integer,Number> NUMBERS=new HashMap<>();
    private static final List<Blood> BLOOD=new ArrayList<>();
    /** Seconds without a hit before the number fades and the next hit starts a new total. */
    private static final float COMBO=1.6f;
    public static void hit(MinecraftClient mc,int entity,float amount,float yaw){hit(mc,entity,amount,yaw,true);}
    /** A hit, with a blood streak or without (a rush's many blows bleed only now and then). */
    public static void hit(MinecraftClient mc,int entity,float amount,float yaw,boolean blood){
        if(mc.world==null)return;long now=mc.world.getTime();var e=mc.world.getEntityById(entity);if(e==null)return;
        var n=NUMBERS.computeIfAbsent(entity,k->new Number());if((now-n.last)/20f>COMBO)n.total=0;
        // (2.126.0) what X Chara's weakening makes of it (XCharaWeaken: dealt by one weakened x0.75, taken by one x1.25), as
        // this client knows who is weakened: the number its dealer sees is what went in
        amount*=dev.sangwoo.celestialfall.client.xchara.WeakenClient.factor(mc.player,e);
        // (2.205.0) and of an arm cut off by Stone Free's T (StoneFreeSever: all its dealer deals x0.7)
        amount*=dev.sangwoo.celestialfall.client.stand.StoneSever.dealt(mc.player);
        // (2.211.0) and while Stone Free's Möbius strip holds on its dealer (StoneFreeMobius: all its dealer deals x1.5)
        amount*=dev.sangwoo.celestialfall.client.stand.StoneMobius.dealt(mc.player);
        // (2.148.0) and twice for a body whose soul Gold Experience's overdrive has out of it
        amount*=dev.sangwoo.celestialfall.client.stand.SoulClient.taken(e);
        n.total+=amount;n.last=now;n.pop++;
        if(!blood)return;
        // (2.179.0) none on one Crazy Diamond's beatdown draws elsewhere (held up, flying): drawn where the game has them,
        // it was a red streak along the ground under them; its blows have their own
        if(dev.sangwoo.celestialfall.client.stand.DiamondBeatdown.offset(e,0)!=null)return;
        // (2.212.0) nor on one Stone Free's beatdown draws elsewhere (knocked back, thrown up, sewn to the wall)
        if(dev.sangwoo.celestialfall.client.stand.StoneBeatdown.offset(e,0)!=null)return;
        if(BLOOD.size()>64)BLOOD.remove(0);
        // (2.182.0) and one Crazy Diamond's H throws and slams bleeds where its body is drawn (the game has it some ticks
        // behind: the slam's blood was a red streak up in the sky where it had been)
        BLOOD.add(new Blood(entity,dev.sangwoo.celestialfall.client.stand.DiamondBreak.drawn(e,1).add(0,e.getHeight()*.62,0),Vec3d.fromPolar(0,yaw),now,(int)(now*31+entity)));
    }
    public static void clear(){NUMBERS.clear();BLOOD.clear();}
    /** Alpha pass: blood streaks and droplets. */
    public static void blood(MinecraftClient mc,EffectMesh m,float delta){
        if(mc.world==null)return;long now=mc.world.getTime();
        BLOOD.removeIf(b->(now-b.born())/20f>.7f);
        for(var b:BLOOD){
            float t=(now-b.born()+delta)/20f,a=1-Ease.smooth(t,.35f,.7f);
            Vec3d side=new Vec3d(-b.dir().z,0,b.dir().x);
            // A long thin streak through the target along the hit, growing out in 0.08 s.
            double len=1.8*(.6+.4*Ease.hash(b.seed()))*Ease.out(t,0,.08f);
            Vec3d from=b.at().subtract(b.dir().multiply(.15)),to=b.at().add(b.dir().multiply(len)).add(side.multiply((Ease.hash(b.seed()+1)-.5)*.4)).add(0,(Ease.hash(b.seed()+2)-.5)*.3,0);
            m.needle(from,to,.12,.25,0x650206,a*.9f);m.needle(from,to,.05,.25,0xc43b39,a*.8f);
            for(int k=0;k<9;k++){
                double sp=1.5+2*Ease.hash(b.seed()+k*7);Vec3d v=b.dir().multiply(sp).add(side.multiply((Ease.hash(b.seed()+k*11)-.5)*2)).add(0,1+1.5*Ease.hash(b.seed()+k*13),0);
                Vec3d p=b.at().add(v.multiply(t)).add(0,-4.9*t*t,0);double s=.03+.04*Ease.hash(b.seed()+k*17);
                int col=k%3==0?0x87070a:k%3==1?0x701c26:0xc43b39;
                m.needle(p.add(0,s,0),p.subtract(0,s,0),s*1.6,.5,col,a);
            }
        }
    }
    /** Text pass: the red cumulative numbers. */
    public static void numbers(MinecraftClient mc,MatrixStack matrices,float delta){
        if(mc.world==null)return;long now=mc.world.getTime();var vertices=mc.getBufferBuilders().getEntityVertexConsumers();boolean drew=false;
        NUMBERS.entrySet().removeIf(en->(now-en.getValue().last)/20f>COMBO+.3f||mc.world.getEntityById(en.getKey())==null);
        for(var en:NUMBERS.entrySet()){
            Entity e=mc.world.getEntityById(en.getKey());var n=en.getValue();
            // H: the total pops up at the target once the cutscene cuts back, as in the review.
            if(dev.sangwoo.celestialfall.client.StandClient.cutsceneHidden(e))continue;
            // (2.175.0) Crazy Diamond's T: up as its blade (a shard) is drawn landing on them, not as the server's word comes
            if(dev.sangwoo.celestialfall.client.stand.DiamondBloodHits.held(e,delta))continue;
            // (2.180.0) Crazy Diamond's beatdown: off its user's cutscene screen as they hang among the pieces and the rock closes
            if(dev.sangwoo.celestialfall.client.stand.DiamondBeatdown.numberHidden(e,delta))continue;
            // (2.212.0) Stone Free's beatdown: off its user's cutscene screen until they are sewn to the wall
            if(dev.sangwoo.celestialfall.client.stand.StoneBeatdown.numberHidden(e,delta))continue;
            // (2.243.0) King Crimson's T: out as its hand goes on through them, not while all of it stops on their neck
            float late=dev.sangwoo.celestialfall.client.stand.CrimsonCounter.late(e,delta);if(late<0)continue;
            float since=Math.max(0,(now-n.last+delta)/20f-late),a=1-Ease.smooth(since,COMBO,COMBO+.3f);if(a<=0)continue;
            float pop=1+.35f*(1-Ease.smooth(since,0,.12f));
            // On the chest, but in front of the body as seen from the camera so the model never hides it.
            // (2.171.0) on one dragged home by Crazy Diamond's piece of the floor as they are drawn (on its way, ahead of where the game has them)
            Vec3d feet=e.getLerpedPos(delta),dragged=dev.sangwoo.celestialfall.client.stand.DiamondPunch.offset(e,delta);double out=0;
            // (2.182.0) or on one Crazy Diamond's H threw, as they are drawn up and down their flight
            if(dragged==null)dragged=dev.sangwoo.celestialfall.client.stand.DiamondBreak.offset(e,delta);
            if(dragged!=null)feet=feet.add(dragged);
            // (2.176.0) on one Crazy Diamond's beatdown draws elsewhere (2.180.0: knocked back, pinned against the rock, in it) as they are drawn, and out of the rock
            else{var shown=dev.sangwoo.celestialfall.client.stand.DiamondBeatdown.offset(e,delta);if(shown!=null){feet=feet.add(shown);out=dev.sangwoo.celestialfall.client.stand.DiamondBeatdown.clearance(e,delta);}
                // (2.212.0) or on one Stone Free's beatdown draws elsewhere, as they are drawn
                else{var sewn=dev.sangwoo.celestialfall.client.stand.StoneBeatdown.offset(e,delta);if(sewn!=null)feet=feet.add(sewn);
                    // (2.235.0) or on one on King Crimson's arm, up off their feet as they are drawn, before the game has them there
                    else{var pierced=dev.sangwoo.celestialfall.client.stand.CrimsonErase.offset(e,delta);if(pierced!=null)feet=feet.add(pierced);
                        // (2.241.0) or on one its heavy blows knock about
                        else{var struck=dev.sangwoo.celestialfall.client.stand.CrimsonHeavy.offset(e,delta);if(struck!=null)feet=feet.add(struck);
                            // (2.242.0) or on one its T has caught, kept where they struck from
                            else{var countered=dev.sangwoo.celestialfall.client.stand.CrimsonCounter.offset(e,delta);if(countered!=null)feet=feet.add(countered);
                                // (2.243.0) and before them, not over the hand that cleaves them
                                var aside=dev.sangwoo.celestialfall.client.stand.CrimsonCounter.numbered(e,delta);if(aside!=null)feet=feet.add(aside);}}}}}
            // (2.235.0) and up clear of the hole King Crimson's arm left in their belly: it is there for as long as they bleed, a hit a second
            Vec3d chest=feet.add(0,e.getHeight()*.62+dev.sangwoo.celestialfall.client.stand.CrimsonWound.clear(e,delta),0),toCam=mc.gameRenderer.getCamera().getPos().subtract(chest);
            Vec3d at=toCam.lengthSquared()<1e-4?chest:chest.add(toCam.normalize().multiply(e.getWidth()*.5+.35+out));
            matrices.push();matrices.translate(at.x,at.y,at.z);matrices.multiply(mc.gameRenderer.getCamera().getRotation());
            float s=.026f*pop;matrices.scale(-s,-s,s);
            var text=Text.literal(HealNumbers.format(n.total)).asOrderedText();float w=mc.textRenderer.getWidth(text);
            int alpha=Math.max(8,(int)(a*255))<<24;
            mc.textRenderer.drawWithOutline(text,-w/2,-4,alpha|0xe0242a,alpha|0x2a0606,matrices.peek().getPositionMatrix(),vertices,LightmapTextureManager.MAX_LIGHT_COORDINATE);
            matrices.pop();drew=true;
        }
        if(drew)vertices.draw();
    }
}
