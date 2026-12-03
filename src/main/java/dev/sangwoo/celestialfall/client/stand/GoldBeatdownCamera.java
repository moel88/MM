package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.stand.GoldBeatdown.Beat;
import dev.sangwoo.celestialfall.client.stand.StandBeatdown.Body;
import dev.sangwoo.celestialfall.client.stand.StandBeatdownCamera.Jolt;
import dev.sangwoo.celestialfall.client.stand.StandBeatdownCamera.Shot;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.client.stand.GoldBeatdown.*;

/**
 * The shots of Gold Experience's beatdown's cutscene, as its user and the one struck see it: where the eye is, what it
 * looks at, its lens, its roll, whether the eye is inside the one struck (they are not drawn) and how hard the fists
 * shake it (StandBeatdownCamera's Shot and Jolt). Each shot moves within itself and cuts hard to the next. Laid out on
 * the blow's line: its user's feet, the way it went and its right.
 * <p>
 * (2.161.1, "wryyy 끝나고 컷씬이 많이 다르다 이거 고치고 전체적으로 컷씬이 너무 어지러워 7페이지 무다 러쉬 검색해서 참고하면서
 * 리메이크 조금씩 해", with the anime's scene itself, Golden Wind's 31st episode (the user's earlier video of it): its shots
 * are held some seconds each and move slowly, its fists and its bubbles doing the rushing. So each shot here is one
 * level eye moving slowly (2.161.0 cut between three ways in with every fist, and between the close shots' chest and
 * face, its eyes rolled over and every fist shook it: with the world behind, sky and ground went round at every cut),
 * and over them the stand is over them as the anime's is (2.161.0 kept it under them and turned the camera upside
 * down, the ground at the top of the frame).)
 * <p>
 * (2.161.0, the remake: "지금 버전은 거의 갈아엎고 이 영상처럼 만들자", with the user's video of the scene made over in
 * Minecraft, cut for cut the anime's; asked and answered: its reading "배경만 실제 월드 그대로" (its shots and its
 * effects, the world behind them), the eyes "넣음 (영상처럼)", the end "지금처럼") The shots are the video's, cut where it
 * cuts (its seconds, {@link GoldBeatdown#vid}), closer than 2.150.0's were:
 * <ol>
 * <li>Its user's eyes (0 to 0.617 s): straight in front of their face, the eyes and the brows across the frame (lines
 * down its sides: CinematicHud), then a few frames of black (to 0.7 s).</li>
 * <li>The one struck's face, startled, close and tipped (0.7 s).</li>
 * <li>"Muda muda" (0.75 to 4.2 s): from their side, level, the one struck on the left and the stand on the right
 * throwing its fists in at them, the eye drifting in.</li>
 * <li>Over the one struck's shoulder (4.2 to 7.4 s): the back of their head on the left, the stand throwing its fists
 * at the lens.</li>
 * <li>Close on them from where the stand is (7.4 to 10.48 s): their chest, the eye rising slowly to their face, the
 * stand itself not drawn (only what its fists do shows).</li>
 * <li>The stand from their eyes (10.48 to 15.28 s): its fists and their afterimages straight into the lens.</li>
 * <li>"WRYYY" (15.28 to 20.23 s): from in front of the stand, low, looking up at them as it drives them up from under
 * them, slowly coming down until its face is in the frame under them.</li>
 * <li>Over them (20.23 to 28.28 s): from their side a little under them, the stand over them pitched down at them at
 * the top of the frame, its fists rained down on them at the bottom; the eye coming down to them.</li>
 * <li>The last blow (28.28 s on, as the anime's): from their eyes, looking up at it slanting, the stand risen off them
 * whole and nearly still as it winds; in at them in a moment at 28.86 s, its face filling the frame; on slowly; cut at
 * 29.48 s a little wider, its fist straight into the lens.</li>
 * <li>Sent flying (the end as it was): from behind the stand after them, then beside their fall to where they lie.</li>
 * </ol>
 */
public final class GoldBeatdownCamera {
    private GoldBeatdownCamera(){}
    /** The video's cuts (its seconds). */
    static final float V_BLACK=.617f,V_FACE=.700f,V_PINK=.750f,V_BEHIND=4.200f,V_CLOSE=7.400f,V_EYES=10.483f,V_WRY=15.283f,
        V_OVER=20.233f,V_WIND=28.283f,V_STAND_FACE=28.917f,V_FIST=29.483f;
    /** The cuts on the beatdown's clock. */
    static final float C_BLACK=vid(V_BLACK),C_FACE=vid(V_FACE),C_PINK=vid(V_PINK),C_BEHIND=vid(V_BEHIND),C_CLOSE=vid(V_CLOSE),
        C_EYES=vid(V_EYES),C_WRY=vid(V_WRY),C_OVER=vid(V_OVER),C_WIND=vid(V_WIND),C_STAND_FACE=vid(V_STAND_FACE),C_FIST=vid(V_FIST),
        C_AFTER=FINAL+.1f,C_FALL=FINAL+.7f;
    /** The cuts in order (the first shot from CUT). (2.161.1: the last blow one shot from C_WIND to its fist at C_FIST, as the anime's: C_STAND_FACE is a moment in it.) */
    static final float[] CUTS={CUT,C_BLACK,C_FACE,C_PINK,C_BEHIND,C_CLOSE,C_EYES,C_WRY,C_OVER,C_WIND,C_FIST,C_AFTER,C_FALL};
    /** How high its user's eyes are over their feet (a player's). */
    static final double USER_EYES=1.62;
    static float u(float t,float a,float b){return smooth((t-a)/(b-a));}
    /** Which shot shows at {@code t}: its number among the cuts (2.161.1: no shot cuts with every fist any more). */
    static int shot(float t){
        int shot=0;while(shot+1<CUTS.length&&t>=CUTS[shot+1])shot++;
        return shot;
    }
    /**
     * Whether the stand is not drawn at {@code t} for the cutscene's camera: through its user's eyes (it is behind the
     * eye), their startled face and the close shots of them (the eye where it is): nothing of it is in the video's,
     * only what its fists do.
     */
    static boolean standHidden(float t){return t>=CUT&&t<C_PINK||t>=C_CLOSE&&t<C_EYES;}
    /** Whether the frame is all black at {@code t}: the few frames after the eyes. */
    static boolean black(float t){return t>=C_BLACK&&t<C_FACE;}

    /** (2.161.1) The last blow's lens as it begins, whole, and as it is in on its face (degrees). */
    static final double WIDE=56,CLOSE=27;
    /** (2.161.1) Its fist into the lens: how far back the eye is (blocks) and the lens (degrees). */
    static final double FIST_BACK=.3,FIST_LENS=48;
    /** The lens a framed shot may come to (degrees: its vertical field of view). */
    static final double LENS_MIN=24,LENS_MAX=96;
    /**
     * A shot laid out as the video's frame has it: the eye at {@code eye}, point {@code a} where the frame has it at
     * ({@code ax},{@code ay}) and point {@code b} at ({@code bx},{@code by}), each in half the frame's height from its
     * middle (x to the right, y up: the video's frame measured so, whatever its width). The way it looks, its roll and its
     * lens come of it (the lens kept within LENS_MIN to LENS_MAX: past them {@code b} is only on its way there).
     */
    static Shot framed(Vec3d eye,Vec3d a,double ax,double ay,Vec3d b,double bx,double by,boolean inside,float shake){
        Vec3d da=a.subtract(eye),db=b.subtract(eye);
        if(da.lengthSquared()<1e-6)da=new Vec3d(0,0,1);if(db.lengthSquared()<1e-6)db=da.add(0,1,0);
        da=da.normalize();db=db.normalize();
        double want=Math.acos(MathHelper.clamp(da.dotProduct(db),-1,1));
        double lo=Math.tan(Math.toRadians(LENS_MIN/2)),hi=Math.tan(Math.toRadians(LENS_MAX/2)),k;
        if(apart(ax,ay,bx,by,hi)<=want)k=hi;
        else if(apart(ax,ay,bx,by,lo)>=want)k=lo;
        else{for(int i=0;i<48;i++){double m=(lo+hi)/2;if(apart(ax,ay,bx,by,m)<want)lo=m;else hi=m;}k=(lo+hi)/2;}
        // the rays to the two points as the eye sees them (x right, y up, z back), and as they are in the world
        Vec3d ra=new Vec3d(ax*k,ay*k,-1).normalize(),rb=new Vec3d(bx*k,by*k,-1).normalize();
        Vec3d e1=ra,e2=rb.subtract(ra.multiply(rb.dotProduct(ra))),w1=da,w2=db.subtract(da.multiply(db.dotProduct(da)));
        if(e2.lengthSquared()<1e-10||w2.lengthSquared()<1e-10)return new Shot(eye,a,2*Math.toDegrees(Math.atan(k)),0,inside,shake);
        e2=e2.normalize();w2=w2.normalize();Vec3d e3=e1.crossProduct(e2),w3=w1.crossProduct(w2);
        // the eye's own axes in the world: what the eye's (0,0,-1) and (0,1,0) are
        Vec3d fwd=w1.multiply(-e1.z).add(w2.multiply(-e2.z)).add(w3.multiply(-e3.z)).normalize();
        Vec3d up=w1.multiply(e1.y).add(w2.multiply(e2.y)).add(w3.multiply(e3.y));
        // its roll from the upright eye looking the same way (as the view matrix turns it: GameRendererMixin)
        Vec3d u0=new Vec3d(0,1,0).subtract(fwd.multiply(fwd.y));
        u0=u0.lengthSquared()<1e-8?new Vec3d(0,0,1):u0.normalize();
        Vec3d r0=u0.crossProduct(fwd.multiply(-1));
        float roll=(float)Math.toDegrees(Math.atan2(up.dotProduct(r0),up.dotProduct(u0)));
        return new Shot(eye,eye.add(fwd),2*Math.toDegrees(Math.atan(k)),roll,inside,shake);
    }
    /** The angle between the eye's rays to frame points (ax,ay) and (bx,by) with a lens whose half-height is {@code k} (its tangent). */
    static double apart(double ax,double ay,double bx,double by,double k){
        Vec3d ra=new Vec3d(ax*k,ay*k,-1).normalize(),rb=new Vec3d(bx*k,by*k,-1).normalize();
        return Math.acos(MathHelper.clamp(ra.dotProduct(rb),-1,1));
    }
    /** Where {@code p} is in shot {@code s}'s frame, in half its height from its middle (x right, y up), or null if it is behind the eye: as the game draws it. */
    static double[] project(Shot s,Vec3d p){
        Vec3d fwd=s.look().subtract(s.eye()).normalize(),d=p.subtract(s.eye());
        Vec3d u0=new Vec3d(0,1,0).subtract(fwd.multiply(fwd.y));u0=u0.lengthSquared()<1e-8?new Vec3d(0,0,1):u0.normalize();
        Vec3d r0=u0.crossProduct(fwd.multiply(-1));
        double z=d.dotProduct(fwd);if(z<=1e-6)return null;
        double x=d.dotProduct(r0),y=d.dotProduct(u0),c=Math.cos(Math.toRadians(s.roll())),sn=Math.sin(Math.toRadians(s.roll()));
        double k=Math.tan(Math.toRadians(s.fov()/2));
        return new double[]{(c*x-sn*y)/z/k,(sn*x+c*y)/z/k};
    }
    /** The shot at {@code t} on the beatdown's clock (before any blow's jolt). */
    public static Shot at(Beat b,float t){
        Vec3d o=b.from,f=b.f,r=b.r;
        Body v=victim(b,Math.min(t,FINAL-1e-4f),false);
        Vec3d vh=head(b,v),vc=chest(b,v);
        // (their head as they stand upright: the shots of the first of the rush are laid out by it, so the fists' snap of
        // their head does not throw the camera with it)
        Vec3d vu=v.feet().add(0,EYES,0);
        // the stand where it floats: its face and its chest (each skin's own, GoldSkin)
        double FACE=b.skin.face,CHEST=b.skin.chest;
        Vec3d face=standPoint(b,t,.42,FACE),sc=standPoint(b,t,.25,CHEST);
        if(t<C_FACE){
            // its user's eyes, straight in front of their face: the brows, the eyes and the nose across the frame (the
            // lines down its sides and the black after it are drawn over this, GoldBeatdownHud)
            // (the eye two thirds of a block in front of their face, their eyes a little under the middle of the frame;
            // the one struck, behind the eye and maybe about it, not drawn)
            Vec3d eye=o.add(0,USER_EYES,0);float k=u(t,CUT,C_BLACK);
            return new Shot(eye.add(f.multiply(.9-.04*k)),eye.add(0,.02,0),31-1.5*k,0,true,0);
        }
        if(t<C_PINK){
            // their face, startled, close, tipped far over (the stand, where the eye is, not drawn: standHidden)
            float k=u(t,C_FACE,C_PINK);
            return framed(vu.subtract(f.multiply(.8-.04*k)).add(r.multiply(.3)).add(0,-.12,0),vu,-.18,.12,vc,.7,-.48,false,1.2f);
        }
        if(t<C_BEHIND){
            // muda muda (2.161.1, the anime's first shot of it): from their side, level, the one struck on the left and
            // the stand on the right throwing its fists in at them, the eye drifting in
            float k=u(t,C_PINK,C_BEHIND);
            Vec3d mid=vc.lerp(sc,.45).add(0,.08,0);
            return new Shot(mid.add(r.multiply(-(2.4-.35*k))).add(f.multiply(.1)).add(0,.1,0),mid,52-3*k,0,false,1.4f);
        }
        if(t<C_CLOSE){
            // over the one struck's shoulder: the back of their head on the left, the stand throwing its fists at the lens
            // (2.161.1: level, from over their shoulder, out to the side clear of their body: 2.161.0's looked down on it
            // from a block over their head; from right behind them a training dummy's bulk hid the stand)
            float k=u(t,C_BEHIND,C_CLOSE);
            Vec3d eye=vu.add(f.multiply(.9-.1*k)).add(r.multiply(-1.1)).add(0,.3,0);
            return new Shot(eye,face.lerp(sc,.35).lerp(vu,.12),50-3*k,0,false,1.3f);
        }
        if(t<C_EYES){
            // close on them from where the stand is (it is not drawn, standHidden): their chest, the eye rising slowly to
            // their face (2.161.1, the anime's one shot up them: 2.161.0 cut between the two with every fist, tipped over)
            float k=u(t,C_CLOSE,C_EYES),rise=u(t,C_CLOSE+.4f,C_EYES-.5f);
            Vec3d at=vc.lerp(vu.add(0,.05,0),rise);
            return new Shot(at.subtract(f.multiply(1.0-.15*k)).add(r.multiply(-.2)).add(0,-.1,0),at,46-4*k,0,false,1.6f);
        }
        if(t<C_WRY){
            // the stand from their eyes (they are not drawn): its face a little up and left, its fists and their
            // afterimages straight into the lens
            float k=u(t,C_EYES,C_WRY);
            return framed(vh.add(f.multiply(.14)).add(0,-.22,0),face,-.38+.04*k,.36,sc,-.44+.04*k,-.1,true,2f);
        }
        if(t<C_OVER){
            // WRYYY: from under them, looking up at them driven up, its arms rising from the bottom; the eye rising
            // toward them until its face is at the bottom of the frame and they are over it
            float k=u(t,C_WRY,C_OVER),down=u(t,vid(16.9f),vid(18.4f));
            Vec3d eye=vc.add(f.multiply(.1)).add(r.multiply(.02)).add(0,-1.2+.55*down,0);
            return framed(eye,vc,-.05+.05*down,.5+1.1*down,face,-.3-.14*down,-1.25+.8*down,false,1.3f);
        }
        if(t<C_WIND){
            // over them (2.161.1, the anime's: the stand over them pitched down at them, raining its fists down on them;
            // 2.161.0's stayed under them and turned the camera upside down): from beyond their two heads, between them,
            // level, looking back along them: its head at the top of the frame, theirs at the bottom, its fists rained down
            // between; coming in on them and down to them; still while it swings up into its place over them (laid out by
            // where it will be)
            float k=u(t,C_OVER,C_WIND),down=u(t,vid(22.6f),vid(27.6f)),s=Math.max(t,OVER_TO);
            Body lying=victim(b,s,false);
            Vec3d c=chest(b,lying),top=standPoint(b,s,.42,FACE),mid=head(b,lying).lerp(top,.45);
            Vec3d eye=mid.add(f.multiply(2.3-.6*k)).add(r.multiply(-.55)).add(0,-.1*down,0);
            return new Shot(eye,top.lerp(c,.45+.3*down),44-4*k,0,false,1.5f);
        }
        if(t<C_AFTER){
            // the last blow (2.161.1, the anime's one shot of it): from the one struck's eyes (they are not drawn), the
            // stand risen off them winding its fist far back, whole, nearly still; then in at them fast, the lens closing
            // with it, its face filling the frame; on slowly, and its fist into the lens (from a little past their eyes
            // toward the top of their head, so that the eye looks up along its body and never straight up: from their
            // chest it did with the high-quality skin, and the frame turned over in it)
            float drift=u(t,C_WIND,IN_FROM),in=u(t,IN_FROM-.02f,IN_TO+.04f),on=u(t,IN_TO,FINAL),at=Math.min(t,FINAL-.03f);
            Body lying=victim(b,at,false);Vec3d eyes=head(b,lying),c=chest(b,lying);
            Vec3d eye=eyes.lerp(c,-.3),look=standPoint(b,at,.3,CHEST+.15).lerp(standPoint(b,at,.42,FACE),.55*in);
            if(t<C_FIST)return new Shot(eye,look,WIDE-3*drift-(WIDE-3-CLOSE)*in-4*on,0,true,2.4f);
            // its fist into the lens (the anime's cut at 29.48 s: a little wider and back, the fist coming in big, its face
            // beyond)
            return new Shot(eye.subtract(look.subtract(eye).normalize().multiply(FIST_BACK)),look,FIST_LENS,0,true,2.4f);
        }
        if(t<C_FALL){
            // sent flying: from behind the stand on its left, after them (2.161.1: from over it where it is over them,
            // after them sent down)
            Vec3d fly=flight(b,t).feet().add(0,.9,0);float on=over(b,FINAL-1e-4f);
            Vec3d eye=sc.subtract(f.multiply(1.3)).add(r.multiply(-1.5)).add(0,-.05+1.2*on,0);
            return new Shot(eye,sc.lerp(fly,.35+.5*u(t,C_AFTER,C_FALL)),64,6*(1-on),false,1);
        }
        // their flight and fall: off to their left, the eye travelling half as far as they fly and a moment behind them,
        // looking at them no lower than a little over the ground
        Vec3d body=flight(b,Math.min(t,END)).feet().add(0,.6,0),from=launch(b).feet().add(0,.6,0);
        body=new Vec3d(body.x,Math.max(body.y,b.land.y+.45),body.z);
        Vec3d behind=flight(b,Math.max(FINAL,Math.min(t,END)-.15f)).feet().add(0,.6,0);
        Vec3d eye=from.lerp(behind,.75).add(r.multiply(-5)).subtract(f.multiply(.6));
        return new Shot(new Vec3d(eye.x,Math.max(b.land.y+1.6,Math.min(eye.y+1.2,b.land.y+5)),eye.z),body,60,0,false,1);
    }

    /**
     * The blows' jolt on the camera at {@code t}: the last blow and the fall (2.161.1: not the rush's fists any more,
     * nor so much roll: the anime's camera holds still through them, and 2.161.0's shook with every one of them).
     */
    public static Jolt jolt(Beat b,float t){
        float shake=.12f*kick(t,FINAL,.28f)+.06f*kick(t,LAND,.2f);
        double lens=9*kick(t,FINAL,.3f)+3*kick(t,LAND,.15f);
        if(shake<=1e-5&&lens<=1e-5)return Jolt.NONE;
        double s=t*Math.PI*2;
        double x=.6*Math.sin(s*13.1+1.3)+.4*Math.sin(s*7.3+.4),y=.6*Math.sin(s*11.3+2.1)+.4*Math.sin(s*8.9+.9),z=Math.sin(s*9.7+.2);
        return new Jolt(shake*x,shake*y,(float)(shake*z*12),lens);
    }
}
