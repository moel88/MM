package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.kageno.Ease;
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
 * 29.48 s its fist on the left of its face, straight into the lens.</li>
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
    /**
     * (2.161.2) Whether the cutscene's camera leaves its user undrawn at {@code t}: from the one struck's startled face
     * until they are sent flying (the video's and the anime's Giorno is in their first shot only, his eyes; the close
     * shots of the two found them small behind the stand, or under it).
     */
    static boolean userHidden(float t){return t>=C_FACE&&t<C_AFTER;}
    /** Whether the frame is all black at {@code t}: the few frames after the eyes. */
    static boolean black(float t){return t>=C_BLACK&&t<C_FACE;}

    /** (2.161.1) The last blow's lens as it begins, whole, and as it is in on its face (degrees). */
    static final double WIDE=56,CLOSE=27;
    /**
     * (2.161.1) Its fist into the lens: how far back the eye is (blocks: 2.161.3, behind their face on the fist's way), the
     * lens (degrees: long, its face and fist big in the frame as the anime's are) and how far from its fist to its face
     * the eye looks (the fist on the left of the middle all the way in, its face on the right).
     */
    static final double FIST_BACK=.45,FIST_LENS=15,FIST_AIM=.62;
    /** The lens a framed shot may come to (degrees: its vertical field of view). */
    static final double LENS_MIN=16,LENS_MAX=96;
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
    /** (2.161.2) A point {@code fw} along the blow's line, {@code up} up and {@code rt} to its right from {@code p}. */
    static Vec3d off(Beat b,Vec3d p,double fw,double up,double rt){return p.add(b.f.multiply(fw)).add(b.r.multiply(rt)).add(0,up,0);}
    /**
     * (2.161.2) Two shots blended, {@code k} of the way from {@code a} to {@code b}: the eye along between them, the way it
     * looks turned between theirs, the lens and the roll between theirs (for a shot whose framing goes over from one
     * layout to another within it).
     */
    static Shot blend(Shot a,Shot b,float k){
        if(k<=0)return a;if(k>=1)return b;
        Vec3d eye=a.eye().lerp(b.eye(),k);
        Vec3d da=a.look().subtract(a.eye()).normalize(),db=b.look().subtract(b.eye()).normalize();
        Vec3d d=da.lerp(db,k);d=d.lengthSquared()<1e-8?db:d.normalize();
        float roll=a.roll()+MathHelper.wrapDegrees(b.roll()-a.roll())*k;
        return new Shot(eye,eye.add(d),a.fov()+(b.fov()-a.fov())*k,roll,k<.5?a.inside():b.inside(),a.shake()+(b.shake()-a.shake())*k);
    }
    /** (2.161.2) Over them from their side: how far to their side the eye is, how far over their chest it looks, its lens (at the shot's start). */
    static final double SIDE_OFF=1.9,SIDE_UP=.8,SIDE_LENS=60;
    /** (2.161.2) The way the user's eyes (and the one struck held up in front of them) are, upright: their head where it would be standing, the fists' snaps left out. */
    static Vec3d upright(Body v){return v.feet().add(0,EYES,0);}

    /**
     * The shot at {@code t} on the beatdown's clock (before any blow's jolt).
     * <p>
     * (2.161.2, "카메라 구도가 다르고 타격감도 적어 타격감을 엄청 강조해주고 카메라 구도고 신경써서 만들어 전체적으로": 2.161.1's
     * shots were wide, level and in the middle of the frame, the video's and the anime's close, tipped and off to a side)
     * Every shot laid out as the user's video's frame has it, measured on it ({@link #framed}: two points where its frame
     * has them; their heads, faces and chests), one eye through each shot as the anime's (no cut with any fist, nor any
     * turning shake: 2.161.0's were what made it dizzy), its roll as the video's, held through the shot.
     */
    public static Shot at(Beat b,float t){
        Vec3d o=b.from,f=b.f,r=b.r;
        Body v=victim(b,Math.min(t,FINAL-1e-4f),false);
        Vec3d vh=head(b,v),vc=chest(b,v);
        // (their head as they stand upright: the shots of the first of the rush are laid out by it, so the fists' snap of
        // their head does not throw the camera with it)
        Vec3d vu=upright(v);
        // the stand where it floats: its face and its chest (each skin's own, GoldSkin)
        double FACE=b.skin.face,CHEST=b.skin.chest,CROWN=b.skin.crown;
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
            // their face, startled, close, tipped over (the stand, where the eye is, not drawn: standHidden): the video's,
            // their face in the middle a little up, their body down to the right
            float k=u(t,C_FACE,C_PINK);
            return framed(off(b,vh,-1.15+.04*k,-.1,-.2),vh,0,.18,vc,.42,-.72,false,1.2f);
        }
        if(t<C_BEHIND){
            // muda muda (the anime's one shot of it, most of the video's many cuts): low on the stand's left, a little in
            // front of it, looking up at the two, tipped: the one struck big up on the left, the stand's shoulders and arms
            // down on the right throwing its fists up at them; the eye drifting in
            // (2.161.2: the video's is tight on their upper body and its arms, from as high as their chest: lower, their
            // legs hanging in front of the eye filled the frame)
            float k=u(t,C_PINK,C_BEHIND);
            Vec3d eye=off(b,vu,-.45,-.22,-(1.35-.12*k));
            return framed(eye,vu,-.5+.04*k,.36,sc,.88,-.72+.04*k,false,1.4f);
        }
        if(t<C_CLOSE){
            // over the one struck's shoulder: the back of their head big low on the left, the stand high on the right
            // throwing its fists at the lens (the video's: its face up near the top, its arms across the frame), from a
            // little over their head on a long lens
            // (2.161.2: the back of their head big as the video's, half the frame high, not more, and the stand a little
            // over half its size: from a block and a half behind them and round to their left, on a lens of some 35 degrees.
            // Straight behind them the two are nearly in line: the lens it takes to lay them out so is so long their back
            // fills the frame)
            float k=u(t,C_BEHIND,C_CLOSE);
            // (from over their head: the stand beyond them is as high as they are, and from over them it is up in the frame
            // without the frame rolled over)
            Vec3d eye=off(b,vu,1.13-.06*k,.85,-1.13);
            return framed(eye,vu,-.75+.05*k,-.45,face,.15-.03*k,.4,false,1.3f);
        }
        if(t<C_EYES){
            // close on them from where the stand is (it is not drawn, standHidden): their chest filling the frame, the
            // eye rising slowly to their face, which ends up on the right, their body tipped down to the left all through
            // (the video's)
            // (2.161.2: the video's fills the frame with them: their chest at first, their face by the end, big in the
            // middle, their chest down out of the frame)
            float k=u(t,C_CLOSE,C_EYES),rise=u(t,C_CLOSE+.5f,C_EYES-.4f);
            Vec3d eye=off(b,vc,-(.8-.15*k),-.05+.35*rise,.1);
            double hx=.25-.1*rise,hy=.95-.85*rise,cx=-.1-.15*rise,cy=-.2-1.05*rise;
            return framed(eye,vu,hx,hy,vc,cx,cy,false,1.6f);
        }
        if(t<C_WRY){
            // the stand from their eyes (they are not drawn): from its knees up, a little left, its face up near the top,
            // its fists and their afterimages coming at the lens on the right (the video's: from a little behind their
            // eyes, the stand whole above its knees)
            float k=u(t,C_EYES,C_WRY);
            Vec3d hips=standPoint(b,t,.15,b.skin.waist-.15);
            return framed(off(b,vh,.65,-.15,0),face,-.3+.03*k,.42,hips,-.38+.03*k,-.62,true,2f);
        }
        if(t<C_OVER){
            // WRYYY: from in front of the stand and under them, looking up at them as it drives them up from under them:
            // they high on the left, its arms rising from the bottom; coming down until its face is low on the left and
            // they are over it at the top (the video's, the anime's)
            // (laid out by where they will be once it is under them: as it goes under them the camera holds still; and by
            // where they are before it swings up over them, as it does at the shot's very end)
            float k=u(t,C_WRY,C_OVER),down=u(t,vid(16.9f),vid(18.6f)),s=Math.min(Math.max(t,WRY+.55f),OVER_FROM);
            Vec3d top=chest(b,victim(b,s,false)),low=standPoint(b,s,.42,FACE);
            // (2.161.3) the eye laid out by where the box-built figure's face is, in every skin (2.162.0: the skin "클래식",
            // the original until 2.161.3): the high-quality skin's face is drawn higher, and with the eye by it the first take
            // had the eye in their legs (a frame all their grey insides)
            Vec3d eye=off(b,standPoint(b,s,.42,GoldSkin.CLASSIC.face),1.35+.15*down,-.75+.15*down,-.45+.6*down);
            return framed(eye,top,-.3+.42*down,.55+.1*down,low,.05-.5*down,-.9+.4*down,false,1.3f);
        }
        if(t<C_WIND){
            // over them (the anime's: the stand over them pitched down at them, raining its fists down on them), from their
            // side (2.161.2: "wryyy 다음 장면에서 원본 카메라는 옆면을 비추면서 때리는데 너가 만든건 정면을 보며주면서 때림":
            // the anime's eye and the video's are level at their side, the two lying across the frame one over the other,
            // its head at the top and theirs at the bottom on the left, its fists rained straight down between; 2.161.2's
            // first, from by their head looking up at it, showed its front): from their left as the muda muda's eye, level,
            // coming in and down to them slowly through the shot; still while it swings up into its place over them (laid
            // out by where it will be), and before it rises off them for its last blow
            float k=u(t,C_OVER,C_WIND),s=Math.min(Math.max(t,OVER_TO),UP_FROM);
            Vec3d c=chest(b,victim(b,s,false));
            // (its head whole at the top of the frame at first, as theirs is: it is drawn higher than its chest's middle)
            Vec3d look=c.add(f.multiply(.05+.1*k)).add(0,SIDE_UP-.45*k,0);
            return new Shot(look.subtract(r.multiply(SIDE_OFF-.35*k)),look,SIDE_LENS-4*k,0,false,1.5f);
        }
        if(t<C_AFTER){
            // the last blow (the anime's one shot of it): from the one struck's eyes (they are not drawn), the stand risen
            // off them winding its fist far back, whole and small and slanting (the anime's: its head up on the left, its
            // feet down on the right), nearly still; then in at them fast, its face filling the frame on the left, its
            // other arm up on the right; on slowly; cut at 29.48 s its face on the right and its fist into the lens from
            // the left (each framing laid out as it is at a moment of its own and held: the stand coming at the lens
            // grows in the frame)
            Body lying=victim(b,Math.min(t,FINAL-.03f),false);Vec3d eyes=head(b,lying),c=chest(b,lying);
            Vec3d eye=eyes.lerp(c,-.3);
            float wideAt=IN_FROM-.05f,closeAt=IN_TO+.06f;
            // (2.161.3) framed as it is when it has come on furthest before it is in at them, bigger in the frame (the anime's
            // and the video's: from half the frame to three quarters of it as it comes on), smaller before as it was further
            Shot wide=framed(eye,standPoint(b,wideAt,.2,CROWN),.02,.6,standPoint(b,wideAt,0,.12),.42,-.56,true,2.4f);
            Shot close=framed(eye,standPoint(b,closeAt,.42,FACE),-.48,.16,standPoint(b,closeAt,.25,CHEST),-.1,-.8,true,2.4f);
            if(t<C_FIST){
                float drift=u(t,C_WIND,IN_FROM),in=u(t,IN_FROM-.02f,IN_TO+.04f),on=u(t,IN_TO,FINAL);
                Shot s=blend(wide,close,in);
                return new Shot(s.eye(),s.look(),s.fov()*(1-.04*drift)*(1-.1*on),s.roll(),true,2.4f);
            }
            // its fist into the lens (the anime's cut at 29.48 s: its face on the right, its fist coming in big on the
            // left): (2.161.3) the eye on the fist's own way, a little behind their face that it lands on, so the fist
            // comes on straight where it is in the frame, growing, on the left of its face (with the eye on the line from
            // its face through theirs, as 2.161.0 to 2.161.2 had it, the fist went in at their face there, across its own
            // face as it came: rubbing its face); upright, a long lens on its fist and its face either side of the middle
            float cutAt=C_FIST;
            Vec3d from=fistOf(b,cutAt),to=fistOf(b,FINAL-1e-3f);
            Vec3d back=to.add(to.subtract(from).normalize().multiply(FIST_BACK));
            return new Shot(back,from.lerp(standPoint(b,cutAt,.42,FACE),FIST_AIM),FIST_LENS,0,true,2.4f);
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

    /** (2.161.2) No tremor: {right, up, lens}. */
    static final double[] STILL={0,0,0};
    /** (2.161.2) How far every fist moves the eye (blocks), a heavy one, the first into a shot, and how much a heavy one closes the lens (degrees). */
    static final double TREMOR=.012,HEAVY_KICK=.05,FIRST_KICK=.085,HEAVY_LENS=2.2,FIRST_LENS=3.6;
    /**
     * (2.161.2, "타격감을 엄청 강조해주고") How the rush's fists shake the camera at {@code t}: {right, up} (blocks, along the
     * frame) and a punch in of the lens (degrees), {@code hard} times as much (the shot's own: more in those whose fists
     * come at the lens). Only moved, never turned nor rolled (2.161.0 turned and rolled it with every fist: that made it
     * dizzy): every fist a little, a heavy one hard and quivering a moment, the lens closing on it, the first fist into a
     * shot hardest. Each comes in over a frame or two.
     */
    public static double[] tremor(Beat b,float t,float hard){
        if(!b.scene||t<BARRAGE_FROM||t>WIND+.45f)return STILL;
        double x=0,y=0,lens=0;
        int n=fists(t+.02f);
        for(int k=Math.max(0,n-3);k<n;k++){
            float j=kick(t,fistAt(k),.045f);if(j<=0)continue;
            double a=Ease.hash(b.seed+k*131+9)*Math.PI*2;
            x+=TREMOR*hard*j*Math.cos(a);y+=TREMOR*hard*j*Math.sin(a);
        }
        int i=lastHeavy(t+.01f);
        if(i>=0){
            float at=fistAt(HEAVY[i]),j=kick(t,at,.1f);
            if(j>0){
                boolean first=WEIGHT[i]==2;double kick=(first?FIRST_KICK:HEAVY_KICK)*hard,u=t-at;
                double a=Ease.hash(b.seed+HEAVY[i]*17+3)*Math.PI*2;
                // a quiver, out to one side and back past it, dying away
                x+=kick*j*Math.cos(a)*Math.cos(2*Math.PI*14*u);y+=kick*j*Math.sin(a)*Math.cos(2*Math.PI*11*u)*.8;
                lens+=(first?FIRST_LENS:HEAVY_LENS)*kick(t,at,.09f);
            }
        }
        return new double[]{x,y,lens};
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
