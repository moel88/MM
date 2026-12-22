package dev.sangwoo.celestialfall.client.stand;

import com.google.gson.JsonObject;
import dev.sangwoo.celestialfall.stand.StarPlatinumLook;
import dev.sangwoo.celestialfall.stand.StarPlatinumStance;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.IntPredicate;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * The files of Star Platinum's own look and how it is drawn: sculpted out of blocks from nothing after the anime's design
 * (2.227.0, user request: "이제 모든 스탠드들을 저렇게 리메이크 해줘", after King Crimson's: KingCrimsonModelTest,
 * SculptedBody), tools/stand/sculpt_star_platinum.py, on the skeleton its stances turn, tools/stand/make_star_platinum.py.
 * What it was until then is its skin "픽셀" (StarPlatinumPixelModelTest).
 */
class StarPlatinumModelTest {
    private static SculptedBody body;
    private static SculptedBody body(){return body!=null?body:(body=new SculptedBody("star_platinum",GoldExperienceMesh.get(StarPlatinumSkin.ORIGINAL)));}
    private static int r(int c){return c>>16&255;}
    private static int g(int c){return c>>8&255;}
    private static int b(int c){return c&255;}
    private static boolean gold(int c){return r(c)>g(c)+15&&g(c)>b(c)+25&&g(c)>.55*r(c);}
    private static boolean red(int c){return r(c)>40&&r(c)>1.6f*g(c)&&r(c)>1.6f*b(c);}
    private static boolean violet(int c){return b(c)>r(c)+15&&b(c)>g(c)+25;}
    private static boolean green(int c){return g(c)>r(c)+20&&g(c)>b(c)+5;}
    private static boolean pale(int c){return Math.min(r(c),Math.min(g(c),b(c)))>150;}
    private static boolean ink(int c){return SculptedBody.sum(c)<75;}
    private static boolean sways(String bone){return bone.startsWith("hair_")||bone.startsWith("scarf_tail")||bone.startsWith("cloth_");}
    private static boolean lid(int q){return body().carrier(q).endsWith("_lid");}

    @Test void everyVertexIsOnTheTextureAndMostOfWhatItDrawsIsPainted(){body().isPaintedAndLightToDraw(56000,18000,70000);}
    /**
     * Its joints are where the body it was until 2.226.2 has them (its skin "픽셀"), so that its stances, its skills and all
     * they show go on as they were: but for its ankles (its legs end in one piece with their shins) and the parts that
     * sway. The motion on top of its stances knows every bone; each stance and act at rest turns only its bones, and an act
     * floats where it rests.
     */
    @Test void itsSkeletonIsItsOldOnesAndItsStancesNameOnlyItsBones(){
        body().goesWithItsSkeleton(Set.of());
        var bones=body().bones;var old=new HashMap<String,JsonObject>();
        for(var b:SculptedBody.json("geo/entity/star_platinum_pixel.geo.json").getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones"))old.put(b.getAsJsonObject().get("name").getAsString(),b.getAsJsonObject());
        int same=0;
        for(var e:old.entrySet()){
            String name=e.getKey();
            if(sways(name)||name.endsWith("_lid")||name.endsWith("_finger"))continue;
            if(name.endsWith("_foot")){assertFalse(bones.containsKey(name),"no feet: "+name);continue;}
            assertTrue(bones.containsKey(name),name);assertEquals(e.getValue().get("pivot"),bones.get(name).get("pivot"),name+"'s joint");assertEquals(e.getValue().get("parent"),bones.get(name).get("parent"),name);same++;
        }
        assertEquals(16,same,"root, hips, torso, chest, neck, head, two arms of three, two legs of two");
        for(String b:body().m.bones)if(!b.endsWith("_finger")&&!b.endsWith("_lid"))assertNotEquals(StarPlatinumMotion.STILL,StarPlatinumMotion.of(b).kind(),"a bone with no motion: "+b);
        var poses=body().poses();
        for(String stance:StarPlatinumStance.NAMES){
            assertTrue(poses.has(stance),stance);
            for(var b:poses.getAsJsonObject(stance).keySet())assertTrue(bones.containsKey(b),stance+": "+b);
        }
        var resting=poses.getAsJsonObject("idle").getAsJsonObject("root").getAsJsonArray("pos");
        for(String act:StarPlatinumStance.ORIGINAL_ONLY){
            var at=poses.getAsJsonObject(act).getAsJsonObject("root").getAsJsonArray("pos");
            for(int i=0;i<3;i++)assertEquals(resting.get(i).getAsDouble(),at.get(i).getAsDouble(),1e-6,act+" floats where it rests");
        }
    }
    /**
     * Its mane, the scarf's end and the loincloth are carried by chains of bones of their own and sway (user request when it
     * was built from a skin: "셋 다 원작처럼 더하고 흩날리게"): sixteen locks of four links each, all round its head and over it.
     */
    @Test void itsManeItsScarfsEndAndItsLoinclothSway(){
        var m=body().m;float[] carried=new float[m.bones.length];
        for(int v=0;v<m.vertices();v++)for(int k=0;k<4;k++)if(m.bone[v*4+k]>=0)carried[m.bone[v*4+k]]+=m.weight[v*4+k];
        var parts=new HashMap<String,Integer>();
        for(int i=0;i<m.bones.length;i++)if(sways(m.bones[i])&&carried[i]>4)parts.merge(m.bones[i].replaceAll("_\\d$",""),1,Integer::sum);
        assertEquals(4,parts.get("scarf_tail"));assertEquals(3,parts.get("cloth_front"));assertEquals(3,parts.get("cloth_back"));
        int locks=0;for(var e:parts.entrySet())if(e.getKey().startsWith("hair_")){locks++;assertEquals(4,e.getValue(),e.getKey());}
        assertEquals(16,locks);
        // the mane: up, back and to both sides of its head
        float up=0,behind=0,right=0,left=0;
        for(var t:body().texels())if(body().carrier(t.quad()).startsWith("hair_")){up=Math.max(up,t.y());behind=Math.max(behind,t.z());right=Math.min(right,t.x());left=Math.max(left,t.x());}
        assertTrue(up>38&&behind>8&&right<-6.5&&left>6.5,"up to "+up+", back to "+behind+", from "+right+" to "+left);
    }
    @Test void everythingIsBlocksOnOneGrid(){body().isBlocksOnOneGrid(StarPlatinumModelTest::lid);}
    @Test void itsFacesTurnOutwards(){body().facesTurnOutwards();}
    /**
     * Its left is its right's mirror, but for what the wind blows about (the mane and what lies between its locks, the
     * scarf's end and its knot, the loincloth), the Star Finger's fingers and the eyelids.
     */
    @Test void itsLeftIsItsRightsMirror(){
        var tones=new HashMap<Integer,Set<Integer>>();for(var t:body().texels())tones.computeIfAbsent(t.quad(),q->new HashSet<>()).add(t.rgb());
        IntPredicate alone=q->{
            String b=body().carrier(q);if(sways(b)||b.endsWith("_finger")||b.endsWith("_lid"))return true;
            var on=tones.getOrDefault(q,Set.of());float y=body().gy(body().m.quad[q*4]),z=body().gz(body().m.quad[q*4]);
            return b.equals("head")&&y>26&&z>-2.4f&&on.stream().allMatch(StarPlatinumModelTest::ink)||b.equals("chest")&&y>21&&z>2.2f&&on.stream().allMatch(StarPlatinumModelTest::red);
        };
        body().leftIsRightsMirror(6000,alone);
    }
    /**
     * Its head's top is as high as it was (two blocks at its size, a little under the skin's: its hair's thickness), its
     * mane over it; it stands on the flat ends of its legs.
     */
    @Test void itsHeadIsTwoBlocksUpAndItsManeRisesOverIt(){
        float top=0,mane=0,low=9;
        for(var t:body().texels()){
            low=Math.min(low,t.y());String b=body().carrier(t.quad());
            if(b.startsWith("hair_"))mane=Math.max(mane,t.y());else if(b.equals("head")&&t.z()<-2.6f)top=Math.max(top,t.y());
        }
        assertEquals(0,low,1e-3,"on the ends of its legs");
        assertEquals(1.95,top/16*StarPlatinumSkin.ORIGINAL.scale,.03,"its head's top, blocks");
        assertTrue(mane-top>6,"the mane rises over its head: "+mane+" over "+top);
    }
    /**
     * Its face: small eyes (user request: "눈이 너무 커", "A: 가로 2 × 세로 1": no larger than two units by one), white and
     * green with a black pupil, in black paint that reaches from the headband down over its cheeks; its mouth a dark line
     * with a lip of light under it. The gold headband rises to both sides, a pale green stone in its middle.
     */
    @Test void itsSmallGreenEyesLookOutOfBlackPaintUnderItsHeadband(){
        var front=body().front("head");
        for(int side=0;side<2;side++){
            int x0=99,x1=-99,y0=999,y1=-999,whites=0,greens=0,pupils=0;
            for(var e:front.values()){
                if(e.y()<26.4f||e.y()>28.1f||(e.x()<0)!=(side==0)||Math.abs(e.x())>3)continue;
                boolean white=pale(e.rgb()),iris=green(e.rgb());
                if(!white&&!iris)continue;
                if(white)whites++;else greens++;
                int cx=(int)Math.floor(e.x()*4),cy=(int)Math.floor(e.y()*4);x0=Math.min(x0,cx);x1=Math.max(x1,cx);y0=Math.min(y0,cy);y1=Math.max(y1,cy);
            }
            for(int cy=y0;cy<=y1;cy++)for(int cx=x0;cx<=x1;cx++){var t=front.get(SculptedBody.cell(cx,cy));if(t!=null&&ink(t.rgb()))pupils++;}
            assertTrue(whites>=2&&greens>=5&&pupils>=1,"white "+whites+", green "+greens+", dark in it "+pupils);
            assertTrue(x1-x0+1<=8&&y1-y0+1<=4,"its eye "+(x1-x0+1)/4f+" by "+(y1-y0+1)/4f+" units");
            // the black round it: over it, under it and on both its sides
            for(int cx=x0;cx<=x1;cx++){int over=0;for(int k=1;k<=2;k++)if(ink(front.get(SculptedBody.cell(cx,y1+k)).rgb()))over++;assertTrue(over>0,"black over its eye at "+cx/4f);}
            assertTrue(ink(front.get(SculptedBody.cell(x0-1,y0+1)).rgb())&&ink(front.get(SculptedBody.cell(x1+1,y0+1)).rgb()),"and beside it");
        }
        int band=0,stone=0,mouth=0;float middle=0,ends=0;
        for(var e:front.values()){
            if(e.y()>27.9f&&gold(e.rgb())){band++;if(Math.abs(e.x())<1)middle=Math.max(middle,e.z()<-4?e.y():0);if(Math.abs(e.x())>3)ends=Math.max(ends,e.y());}
            if(Math.abs(e.x())<.75f&&e.y()>28.3f&&e.y()<30&&green(e.rgb()))stone++;
            if(Math.abs(e.x())<1.3f&&e.y()>25&&e.y()<25.6f&&ink(e.rgb()))mouth++;
        }
        assertTrue(band>100,"the headband: "+band);assertTrue(stone>=12,"its stone: "+stone);assertEquals(10,mouth,"its mouth's line");
        assertTrue(ends>=29.9f,"its ends rise: "+ends);
        for(var e:front.entrySet()){
            var t=e.getValue();if(t.y()>30.4f)continue;
            var other=front.get(SculptedBody.cell(-1-(int)Math.floor(t.x()*4),(int)Math.floor(t.y()*4)));
            assertNotNull(other);assertEquals(t.rgb(),other.rgb(),"the face each half the other's mirror at "+t.x()+", "+t.y());
        }
    }
    /**
     * It wears what the original does: gold shoulder pads with a squared spiral raised on them before, behind and outside; a
     * thick red scarf hanging to a point on its chest; dark green cloths and gloves with ten gold studs on the back of each
     * hand; a gold belt with two studs, a white loincloth before and behind; round gold discs on its knees and elbows; pale
     * seams that wave down its trunk, arms and legs.
     */
    @Test void itWearsWhatTheOriginalDoes(){
        int[] pads=new int[2],ridge=new int[2],studs=new int[2],knees=new int[2],elbows=new int[2],gloves=new int[2],boots=new int[2],seams=new int[2];int scarf=0,cloth=0,behind=0,belt=0;float point=99;
        for(var t:body().texels()){
            int s=t.x()<0?0:1,c=t.rgb();float x=Math.abs(t.x()),y=t.y();String b=body().carrier(t.quad());
            if(x>4&&y>20.4f&&y<24.6f&&(b.endsWith("_arm")||b.equals("chest"))){if(gold(c))pads[s]++;if(t.axis()==0&&x>7.6f&&r(c)>190&&r(c)<=250&&!violet(c))ridge[s]++;}
            if(b.endsWith("_hand")&&x>7.2f&&t.axis()==0&&gold(c))studs[s]++;
            if(y>5.2f&&y<8&&t.z()<-2.2f&&gold(c))knees[s]++;
            if(x>7.4f&&y>16.8f&&y<19.2f&&t.axis()==0&&gold(c))elbows[s]++;
            if((b.endsWith("_hand")||b.endsWith("_forearm"))&&green(c))gloves[s]++;
            if(b.endsWith("_shin")&&green(c))boots[s]++;
            if((b.endsWith("_leg")||b.endsWith("_arm")||b.equals("chest")||b.equals("torso"))&&t.axis()==2&&r(c)>150&&r(c)>b(c)+20&&!red(c)&&y<21.6f)seams[s]++;
            if(b.equals("chest")&&red(c)&&t.z()<0){scarf++;point=Math.min(point,y);}
            if(b.startsWith("cloth_front")&&pale(c))cloth++;if(b.startsWith("cloth_back")&&pale(c))behind++;
            if(b.equals("hips")&&gold(c)&&y>11.8f&&y<14.2f)belt++;
        }
        assertTrue(scarf>250&&point<21,"the scarf: "+scarf+", down to "+point);assertTrue(cloth>120&&behind>120,"the loincloth: "+cloth+", "+behind);assertTrue(belt>150,"the belt: "+belt);
        for(int s=0;s<2;s++){
            String which=s==0?"right ":"left ";
            assertTrue(pads[s]>700,which+"shoulder pad: "+pads[s]);assertTrue(ridge[s]>70,which+"pad's spiral outside: "+ridge[s]);
            assertTrue(studs[s]>=30&&studs[s]<=40,which+"hand's ten studs, two blocks across and high each: "+studs[s]);
            assertTrue(knees[s]>70,which+"knee's disc: "+knees[s]);assertTrue(elbows[s]>50,which+"elbow's: "+elbows[s]);
            assertTrue(gloves[s]>400,which+"glove: "+gloves[s]);assertTrue(boots[s]>250,which+"boot: "+boots[s]);assertTrue(seams[s]>150,which+"seams: "+seams[s]);
        }
    }
    @Test void itsLightIsPaintedAndItsStepsAreNotStriped(){body().lightIsPaintedAndStepsAreNotStriped(80);}
    @Test void itGoesWhereItsBonesTakeIt(){body().goesWhereItsBonesTakeIt();}
    @Test void itsArmsAndLegsEndInPlainBlocks(){
        body().endsInAPlainBlock(false,5.5f,12,14,12,14,4);
        body().endsInAPlainBlock(true,2,0,1.75f,12,13,4);
    }
    /**
     * Slim, by the proportions of the anime's (user request on King Crimson, the look it is remade after: "뭐지 어깨가 너무
     * 넓나 좀 뭔가 애가 뚱뚱하냐"): its shoulder pads together no wider than twice its head, a player's shoulders, and nothing of
     * its body wider; drawn in to a waist two thirds of its chest, its belly behind its chest; its arms as slim as a slim skin's.
     */
    @Test void itIsSlimAndDrawnInAtTheWaist(){
        String[] trunk={"hips","torso","chest"};var b=body();
        float head=2*b.reach(27,31.9f,0,"head"),pads=2*b.reach(20.8f,24.6f,0,"right_arm","left_arm"),chest=2*b.reach(19.5f,20.4f,0,trunk),waist=2*b.reach(14.5f,16,0,trunk);
        assertTrue(pads>=14.5f&&pads<=2*head+.01f&&pads<=16,"its shoulders "+pads+" across, its head "+head);
        for(var t:b.texels())if(!sways(b.carrier(t.quad()))&&!b.carrier(t.quad()).endsWith("_hand"))assertTrue(Math.abs(t.x())<=pads/2+.26f,"as wide as its shoulders at the widest: "+t.x()+" at "+t.y());
        assertTrue(waist<.71f*chest,"its waist "+waist+", its chest "+chest);
        float belly=b.reach(14,18,2,trunk),breast=b.reach(19.5f,20.4f,2,trunk);
        assertTrue(belly<breast-.4f,"its belly "+belly+" out before it, its chest "+breast);
        for(int side=-1;side<=1;side+=2){
            float in=9,out=0;
            for(var t:b.texels())if(t.x()*side>0&&t.y()>19.2f&&t.y()<20.4f&&t.axis()==0&&violet(t.rgb())&&b.carrier(t.quad()).endsWith("_arm")){in=Math.min(in,Math.abs(t.x()));out=Math.max(out,Math.abs(t.x()));}
            assertTrue(out-in>=2.5f&&out-in<=3.51f,(side<0?"right":"left")+" arm "+(out-in)+" across");
        }
    }
    /**
     * A vertex that goes with one bone alone is moved by that bone's matrix itself: the Star Finger's fingers, stretched
     * along their length to where they strike, keep their width (a dual quaternion's one size would swell them).
     */
    @Test void aFingerStretchedAlongItsLengthKeepsItsWidth(){
        var b=body();var m=b.m;int finger=m.bone("right_finger");assertTrue(finger>=0);
        var poses=b.still();var normals=b.normals();
        var at=b.bones.get("right_finger").getAsJsonArray("pivot");float rx=at.get(0).getAsFloat()/16,ry=at.get(1).getAsFloat()/16,rz=at.get(2).getAsFloat()/16;
        // the finger stretched ten times along y about its root (where it leaves the fist)
        poses[finger]=new Matrix4f().translate(-rx,ry,rz).scale(1,10,1).translate(rx,-ry,-rz);normals[finger]=new Matrix3f().scale(1,.1f,1);
        m.skin(poses,normals,b.seen());
        float[] lo={9,9,9},hi={-9,-9,-9};int n=0;
        for(int v=0;v<m.vertices();v++)if(b.weight(v,"right_finger")>0){
            assertEquals(1,b.weight(v,"right_finger"),1e-6,"its fingers' alone");n++;
            float[] p={m.x(v)*16,m.y(v)*16,m.z(v)*16};for(int i=0;i<3;i++){lo[i]=Math.min(lo[i],p[i]);hi[i]=Math.max(hi[i],p[i]);}
        }
        assertTrue(n>=16,"two fingers: "+n);
        // two of its fingers held together: a unit thick, one and a half across, three long, out of the fist's flat end
        assertEquals(1,hi[0]-lo[0],.03,"their thickness, unchanged");assertEquals(1.5,hi[2]-lo[2],.03,"the two fingers across, unchanged");
        assertEquals(10*StarPlatinumRenderer.FINGER_LEN,hi[1]-lo[1],.3,"their length, ten times three units");assertEquals(12,hi[1],.15,"from the fist's end");
    }
    /** The fingers and each eyelid are drawn only while their own bone shows; an afterimage of the arms skins and draws only the arms. */
    @Test void theFingersShowOnlyWhenTheyAreOutAndTheArmsAloneForAnAfterimage(){
        var b=body();var m=b.m;m.skin(b.still(),b.normals(),b.seen());
        int finger=m.bone("right_finger"),right=m.bone("right_lid"),left=m.bone("left_lid");
        var all=new SculptedBody.Drawn();m.draw(all,0,0,1,1,1,1,false,1,1,b.seen());
        var none=b.seen();none[finger]=none[right]=none[left]=false;
        var hidden=new SculptedBody.Drawn();m.draw(hidden,0,0,1,1,1,1,false,1,1,none);
        var arms=new SculptedBody.Drawn();m.draw(arms,0,0,1,1,1,1,true,1,1,b.seen());
        for(int bone:new int[]{right,left}){
            var one=none.clone();one[bone]=true;var lid=new SculptedBody.Drawn();m.draw(lid,0,0,1,1,1,1,false,1,1,one);
            assertEquals(4,lid.vertices()-hidden.vertices(),"an eyelid by its own bone: one plate");
        }
        var out=none.clone();out[finger]=true;var fingers=new SculptedBody.Drawn();m.draw(fingers,0,0,1,1,1,1,false,1,1,out);
        assertEquals(all.vertices()-hidden.vertices()-8,fingers.vertices()-hidden.vertices(),"the fingers by theirs");assertTrue(fingers.vertices()>hidden.vertices());
        assertTrue(arms.vertices()>0&&arms.vertices()<hidden.vertices()/2,"the arms alone: "+arms.vertices()+" of "+hidden.vertices());
        // the arms' vertices skinned alone are where the whole body's skinning puts them
        var poses=b.still();poses[m.bone("right_arm")]=new Matrix4f().rotateX(.6f);
        m.skin(poses,b.normals(),b.seen());
        float[] whole=new float[m.vertices()*3];for(int v=0;v<m.vertices();v++){whole[v*3]=m.x(v);whole[v*3+1]=m.y(v);whole[v*3+2]=m.z(v);}
        m.skin(b.still(),b.normals(),b.seen());m.skin(poses,b.normals(),b.seen(),true);
        int checked=0;
        for(int t=0;t<m.tri.length/3;t++)if(m.part[t]==GoldExperienceMesh.RIGHT_ARM)for(int c=0;c<3;c++){
            int v=m.tri[t*3+c];checked++;
            assertEquals(whole[v*3],m.x(v),1e-5);assertEquals(whole[v*3+1],m.y(v),1e-5);assertEquals(whole[v*3+2],m.z(v),1e-5);
        }
        assertTrue(checked>0);
    }
    /**
     * Its upper eyelids (user request: "스타플래티나는 표정이나 그런거"): a bone of the head over each eye, its pivot at the
     * plate's top edge, the plate wholly its, just before the eye, over the whole of it and no lower than a little under it.
     */
    @Test void anEyelidLiesJustBeforeEachEyeHangingFromItsTop(){
        var b=body();var m=b.m;var front=b.front("head");
        for(String name:new String[]{"right_lid","left_lid"}){
            var bone=b.bones.get(name);assertNotNull(bone,name);assertEquals("head",bone.get("parent").getAsString());
            float[] lo={99,99,99},hi={-99,-99,-99};int n=0;
            for(int v=0;v<m.vertices();v++){
                float w=b.weight(v,name);if(w==0)continue;
                assertEquals(1,w,1e-6,"wholly its bone's");n++;float[] p={b.gx(v),b.gy(v),b.gz(v)};for(int i=0;i<3;i++){lo[i]=Math.min(lo[i],p[i]);hi[i]=Math.max(hi[i],p[i]);}
            }
            assertEquals(4,n,name+": one plate");
            assertEquals(bone.getAsJsonArray("pivot").get(1).getAsDouble(),hi[1],1e-3,"hanging from its top edge");
            assertTrue(hi[0]-lo[0]<=2.1&&hi[1]-lo[1]<=1.1,name+" no larger than the eye: "+(hi[0]-lo[0])+" by "+(hi[1]-lo[1]));
            // over every white and green block of its eye, no further before it than a block
            int covered=0;
            for(var t:front.values()){
                if((t.x()<0)!=name.startsWith("right")||t.y()<26.4f||t.y()>28.1f||Math.abs(t.x())>3||!(pale(t.rgb())||green(t.rgb())))continue;
                covered++;assertTrue(t.x()>lo[0]&&t.x()<hi[0]&&t.y()>lo[1]&&t.y()<hi[1],name+" leaves its eye bare at "+t.x()+", "+t.y());
                assertTrue(lo[2]<t.z()-.01&&lo[2]>t.z()-.25,name+" just before its eye: "+lo[2]+" before "+t.z());
            }
            assertTrue(covered>=8,name+"'s eye: "+covered);
        }
    }
    @Test void itsHandsAreItsArmsAndItsFistsMeetBeforeIt(){body().handsAreItsArmsAndItsFistsMeetBeforeIt(6);}
    /** Every stance blends from any other without a bone leaping in a frame at 60 frames a second. */
    @Test void itsStancesCrossfadeWithoutALeap(){
        var poses=new StarPlatinumPoses(StarPlatinumSkin.ORIGINAL);var look=new StarPlatinumLook();
        var names=body().m.bones;float[] p=new float[6];
        int[] stances={StarPlatinumStance.IDLE,StarPlatinumStance.HERO,StarPlatinumStance.SUMMON};
        for(int a:stances)for(int b:stances){
            if(a==b)continue;
            float[][] last=null;
            for(int f=0;f<=36;f++){
                float k=StarPlatinumStance.crossfade(f/60f*20);
                look.only(a);look.weights[a]=1-k;look.weights[b]=k;
                float[][] now=new float[names.length][];
                for(int i=0;i<names.length;i++){poses.pose(names[i],look,1.0,p);now[i]=p.clone();}
                if(last!=null)for(int i=0;i<names.length;i++)for(int c=0;c<3;c++)
                    assertTrue(Math.abs(StarPlatinumPoses.wrap(now[i][c]-last[i][c]))<14,a+" to "+b+" frame "+f+": "+names[i]+" turns "+(now[i][c]-last[i][c]));
                last=now;
            }
        }
    }
}
