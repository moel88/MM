package dev.sangwoo.celestialfall.client.stand;

import com.google.gson.JsonObject;
import dev.sangwoo.celestialfall.stand.CrazyDiamondStance;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * The files of Crazy Diamond's own look (DiamondSkin.ORIGINAL): sculpted out of blocks from nothing after the anime's design
 * (2.229.0, user request: "이제 모든 스탠드들을 저렇게 리메이크 해줘", after King Crimson's, Star Platinum's and Gold
 * Experience's: SculptedBody), tools/stand/sculpt_crazy_diamond.py, on the skeleton its stances turn,
 * tools/stand/make_crazy_diamond.py. What it was until then is its skin "픽셀" (CrazyDiamondPixelModelTest).
 */
class CrazyDiamondModelTest {
    private static SculptedBody body;
    private static SculptedBody body(){return body!=null?body:(body=new SculptedBody("crazy_diamond",GoldExperienceMesh.get(DiamondSkin.ORIGINAL)));}
    private static int r(int c){return c>>16&255;}
    private static int g(int c){return c>>8&255;}
    private static int b(int c){return c&255;}
    private static boolean pink(int c){return r(c)>g(c)+25&&r(c)>b(c)+18;}
    /** Its armour's pale blue, from its shades up to where it turns white. */
    private static boolean pale(int c){return b(c)>r(c)+25&&b(c)>=g(c)&&g(c)>r(c)+8&&g(c)>100;}
    private static boolean olive(int c){return r(c)>g(c)&&g(c)>b(c)+6&&r(c)-g(c)<16&&r(c)>30;}
    private static boolean steel(int c){return Math.abs(r(c)-g(c))<16&&g(c)>=r(c)&&b(c)-g(c)>4&&b(c)-r(c)<36&&r(c)>60;}
    private static boolean white(int c){return SculptedBody.sum(c)>660;}
    private static boolean ink(int c){return SculptedBody.sum(c)<130;}
    private static String side(int s){return s==0?"right ":"left ";}

    @Test void everyVertexIsOnTheTextureAndMostOfWhatItDrawsIsPainted(){body().isPaintedAndLightToDraw(36000,10500,50000);}
    /**
     * Its joints are at the heights the body's it was until 2.228.0 has them (its skin "픽셀"), so that its stances, its skills
     * and all they show go on as they were: its arms stand a unit further out and its legs a quarter of one (it is broader),
     * and it has no ankles (its legs end in one piece with their shins). Mirrored side to side; each stance turns only its
     * bones, and standing it is as it is built.
     */
    @Test void itsSkeletonIsItsOldOnesAndItsStancesNameOnlyItsBones(){
        body().goesWithItsSkeleton(Set.of());
        var bones=body().bones;var old=new HashMap<String,JsonObject>();
        for(var b:SculptedBody.json("geo/entity/crazy_diamond_pixel.geo.json").getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones"))old.put(b.getAsJsonObject().get("name").getAsString(),b.getAsJsonObject());
        int same=0;
        for(var e:old.entrySet()){
            String name=e.getKey();
            if(name.endsWith("_foot")){assertFalse(bones.containsKey(name),"no feet: "+name);continue;}
            assertTrue(bones.containsKey(name),name);assertEquals(e.getValue().get("parent"),bones.get(name).get("parent"),name);same++;
            var was=e.getValue().getAsJsonArray("pivot");var is=bones.get(name).getAsJsonArray("pivot");
            for(int i=1;i<3;i++)assertEquals(was.get(i).getAsDouble(),is.get(i).getAsDouble(),1e-6,name+"'s joint");
            double out=Math.abs(is.get(0).getAsDouble())-Math.abs(was.get(0).getAsDouble());
            assertEquals(name.contains("_arm")||name.contains("_forearm")||name.contains("_hand")?1:name.contains("_")?.25:0,out,1e-6,name+"'s joint further out");
        }
        assertEquals(16,same,"root, hips, torso, chest, neck, head, two arms of three, two legs of two");
        assertEquals(16,bones.size());
        for(var e:bones.entrySet())if(e.getKey().startsWith("right")){
            var is=e.getValue().getAsJsonArray("pivot");var left=bones.get(e.getKey().replace("right","left")).getAsJsonArray("pivot");
            assertEquals(-is.get(0).getAsDouble(),left.get(0).getAsDouble(),1e-6,e.getKey());for(int i=1;i<3;i++)assertEquals(is.get(i).getAsDouble(),left.get(i).getAsDouble(),1e-6,e.getKey());
        }
        var poses=body().poses();
        assertEquals(new java.util.TreeSet<>(CrazyDiamondStance.NAMES),new java.util.TreeSet<>(poses.keySet()));
        for(var stance:poses.entrySet())for(var bone:stance.getValue().getAsJsonObject().keySet())assertTrue(bones.containsKey(bone),stance.getKey()+" turns "+bone);
        assertEquals(Set.of("right_arm","left_arm"),poses.getAsJsonObject("stand").keySet(),"standing, it is as it is built, its arms held a little off its hips");
    }
    @Test void everythingIsBlocksOnOneGrid(){body().isBlocksOnOneGrid(q->false);}
    @Test void itsFacesTurnOutwards(){body().facesTurnOutwards();}
    @Test void noDotShowsWhereItsBlocksMeet(){var body=body();body.nothingShowsAtTheFootOfWhatRises(30000,160);body.noEdgeCarriesAnotherLimbsColour(0);}
    @Test void whatLooksDownOnItIsNoDarkLine(){body().undersidesAreNoDarkLines(2000);}
    @Test void itsLeftIsItsRightsMirror(){body().leftIsRightsMirror(9000,q->false);}
    /**
     * Its head is a square block as King Crimson's is (user request, of Star Platinum's: "얼굴도 킹크림슨처럼 네모여야하지
     * 않을까"): its helmet's sides upright and its corners square from its jaw up to its crown, small for its body; its top
     * flat, and nothing standing on it, not even its shoulders' spikes up to it (the user's rule for this stand: "저 대가리
     * 위에 저거 뭐 얹히지 말라고 이상함"). It stands on the flat ends of its legs.
     */
    @Test void itsHeadIsASmallSquareBlockAndNothingStandsOnIt(){
        var b=body();float top=0,low=9;int crown=0;
        for(var t:b.texels()){
            low=Math.min(low,t.y());top=Math.max(top,t.y());String bone=b.carrier(t.quad());
            if(t.y()>27.5f)assertEquals("head",bone,"over its shoulders there is only its head: at "+t.x()+", "+t.y());
            if(t.y()>28.8f)assertTrue(Math.abs(t.x())<3.51f&&Math.abs(t.z())<4.01f,"nothing beside its helmet's top or behind it: at "+t.x()+", "+t.y()+", "+t.z());
            if(t.y()>31.4f){assertEquals(1,t.axis(),"its top is flat");crown++;}
        }
        assertEquals(0,low,1e-3,"on the ends of its legs");assertEquals(31.5,top,1e-3,"the top of its helmet is the top of it all");
        assertTrue(crown>26*26,"its top: "+crown);
        assertEquals(1.97,top/16*CrazyDiamondRenderer.SCALE,.01,"as tall as the others");
        // each row from the jaw to the crown: as broad before as at its sides, its corner square
        for(int row=97;row<126;row++){
            float across=0,front=0,out=0;
            for(var t:b.texels())if(b.carrier(t.quad()).equals("head")&&(int)Math.floor(t.y()*4)==row){
                if(t.axis()==2&&t.sign()<0&&t.z()<-3.4f)across=Math.max(across,Math.abs(t.x()));
                if(t.axis()==0&&Math.abs(t.x())>3.4f&&Math.abs(t.x())<3.6f){front=Math.min(front,t.z());out=Math.max(out,Math.abs(t.x()));}
            }
            assertTrue(across>3.3f&&out>3.4f&&front<-3.6f,"its corner is square at "+row/4f+": its front "+across+" out, its side "+out+", to "+front);
        }
    }
    /**
     * Its face: two small eyes, a blue iris with a dark rim in white, no larger than two units by one, glaring out of the dark
     * band under the helmet's brow; a steel visor over its nose; bare skin framed by the helmet's cheeks, a mouth that is one
     * short dark line and the original's heart on its chin; on the helmet the peak that comes down between its eyes.
     */
    @Test void itsEyesGlareOutOfTheDarkUnderItsHelmet(){
        var b=body();var front=b.front("head");
        int[] eyes=new int[2],blue=new int[2],cheeks=new int[2];int visor=0,skin=0,heart=0,mouth=0,peak=0,outline=0;
        int[][] eye={{99,-99,999,-999},{99,-99,999,-999}};
        for(var t:front.values()){
            int s=t.x()<0?0:1,c=t.rgb(),cx=(int)Math.floor(Math.abs(t.x())*4),cy=(int)Math.floor(t.y()*4);float x=Math.abs(t.x()),y=t.y();
            boolean iris=b(c)>140&&b(c)>r(c)+70&&b(c)>g(c)+60;
            if(y>27.2f&&y<28&&x>.7f&&x<2.6f&&(iris||white(c))){
                eyes[s]++;if(iris)blue[s]++;
                eye[s][0]=Math.min(eye[s][0],cx);eye[s][1]=Math.max(eye[s][1],cx);eye[s][2]=Math.min(eye[s][2],cy);eye[s][3]=Math.max(eye[s][3],cy);
            }
            if(y>26&&y<27.5f&&x<1.8f&&steel(c))visor++;
            if(y>24.2f&&y<26.5f&&x<1.6f&&pink(c))skin++;
            if(y>24.4f&&y<25.6f&&x<1&&(white(c)||pale(c)))heart++;
            if(y>25&&y<26.3f&&x<1&&r(c)<110&&pink(c))mouth++;
            if(y>24.2f&&y<26.5f&&x>1.6f&&(pale(c)||white(c)))cheeks[s]++;
            if(y>29&&y<31.5f&&white(c))peak++;
            if(y>29&&y<31&&r(c)<90&&pale(c))outline++;
        }
        for(int s=0;s<2;s++){
            assertTrue(eyes[s]>=5&&blue[s]>=2,side(s)+"eye: "+eyes[s]+", "+blue[s]+" of it blue");
            assertTrue(eye[s][1]-eye[s][0]+1<=8&&eye[s][3]-eye[s][2]+1<=4,side(s)+"eye no larger than two units by one: "+(eye[s][1]-eye[s][0]+1)/4f+" by "+(eye[s][3]-eye[s][2]+1)/4f);
            // dark right under the brow over it, or at its sides
            for(int cy=eye[s][2];cy<=eye[s][3];cy++){
                int dark=0;for(int cx=eye[s][0]-3;cx<=eye[s][1]+3;cx++)if(ink(front.get(SculptedBody.cell(s==0?-1-cx:cx,cy)).rgb()))dark++;
                assertTrue(dark>0,side(s)+"eye lies in the dark at "+cy/4f);
            }
            assertTrue(cheeks[s]>50,side(s)+"cheek of the helmet: "+cheeks[s]);
        }
        assertTrue(visor>=20,"the visor over its nose: "+visor);assertTrue(skin>=60,"its bare face: "+skin);
        assertTrue(heart>=8,"the heart on its chin: "+heart);assertTrue(mouth>=4&&mouth<=10,"its mouth: "+mouth);
        assertTrue(peak>120,"the peak on its helmet: "+peak);assertTrue(outline>=16,"and the line round it: "+outline);
    }
    /**
     * It wears what the original does: pale blue armour over its breasts, its ribs, its shoulders, its shoulder blades and
     * its hips, in tongues along its arms and its legs over pink muscle; hearts under its breast, of steel at its belt and on
     * its knees (the original's sign); olive cloth wound round its elbows and its knees, a steel disc at the outside of either
     * elbow; two spikes on either shoulder, one out of either ankle; ribbed hoses from the back of its helmet into its back.
     */
    @Test void itWearsWhatTheOriginalDoes(){
        var b=body();int[][] n=new int[14][2];int hoses=0,upper=0;float buckle=0,belly=0,behind=0;
        for(var t:b.texels()){
            int s=t.x()<0?0:1,c=t.rgb();float x=Math.abs(t.x()),y=t.y();String at=b.carrier(t.quad());boolean ahead=t.axis()==2&&t.sign()<0,armour=pale(c)||white(c);
            if(at.equals("chest")&&ahead&&y>19&&y<23&&armour)n[0][s]++;
            if(at.equals("chest")&&t.axis()==2&&t.sign()>0&&y>18.5f&&y<22.7f&&t.z()<4&&armour)n[1][s]++;
            if(at.endsWith("_arm")&&y>21&&armour)n[2][s]++;
            if(at.equals("hips")&&t.axis()==0&&x>4&&armour)n[3][s]++;
            if((at.endsWith("_arm")&&y<21||at.endsWith("_forearm"))&&armour)n[4][s]++;
            if((at.endsWith("_leg")||at.endsWith("_shin"))&&y>3.5f&&armour)n[5][s]++;
            if((at.endsWith("arm")||at.endsWith("_hand"))&&pink(c))n[6][s]++;
            if((at.endsWith("_leg")||at.endsWith("_shin"))&&pink(c))n[7][s]++;
            if(y>16.5f&&y<19.5f&&x>4&&olive(c))n[8][s]++;
            if(y>5&&y<8&&olive(c))n[9][s]++;
            if(y>16.7f&&y<19.3f&&x>8.5f&&steel(c))n[10][s]++;
            if(at.endsWith("_shin")&&ahead&&y>4.8f&&y<8.2f&&t.z()<-2.2f&&(steel(c)||white(c)))n[11][s]++;
            if(at.endsWith("_arm")&&y>24.2f&&steel(c)){n[12][s]++;upper=Math.max(upper,(int)Math.ceil(y));}
            if(at.endsWith("_shin")&&y<4&&steel(c))n[13][s]++;
            if(at.equals("hips")&&ahead&&y>11.5f&&y<14.2f&&x<1.6f&&(steel(c)||white(c)))buckle++;
            if(at.equals("torso")&&ahead&&y>16.2f&&y<19.2f&&x<1.7f&&t.z()<-2.6f&&armour)belly++;
            if(t.z()>3.6f){hoses++;behind=Math.max(behind,t.z());assertTrue(at.equals("chest")||at.equals("head"),"only its hoses behind it: "+at);assertTrue(y<27.5f,"they do not rise over its head: "+y);}
        }
        String[] what={"breast's plate","shoulder blade's plate","shoulder's pad","hip's plate","arm's tongues","leg's tongues","arm's muscles","leg's muscles","elbow's cloth","knee's cloth","elbow's disc","knee's heart","shoulder's spikes","ankle's spike"};
        int[] least={300,250,1200,200,1800,800,3000,1900,500,600,130,130,380,80};
        for(int i=0;i<what.length;i++)for(int s=0;s<2;s++)assertTrue(n[i][s]>least[i],side(s)+what[i]+": "+n[i][s]);
        assertTrue(buckle>60,"the heart at its belt: "+buckle);assertTrue(belly>60,"the heart under its breast: "+belly);
        assertTrue(hoses>1500&&behind<6,"the hoses behind its neck: "+hoses+", out to "+behind);
        assertTrue(upper<=27,"the spikes stand beside its cheeks, no higher than its eyes: "+upper);
    }
    @Test void itsLightIsPaintedAndItsStepsAreNotStriped(){body().lightIsPaintedAndStepsAreNotStriped(60);}
    @Test void itGoesWhereItsBonesTakeIt(){body().goesWhereItsBonesTakeIt();}
    /** No fingers and no shoes: its arms and its legs end in plain blocks. */
    @Test void itsArmsAndLegsEndInPlainBlocks(){
        body().endsInAPlainBlock(false,7,12,14.5f,16,18,4);
        body().endsInAPlainBlock(true,2.25f,0,2.25f,16,16,4);
    }
    /**
     * A fighter's body, broad in the shoulders and not thin, but no heavier than it has to be (user requests of the others:
     * "얘는 너무 말랐어", "어깨가 너무 넓나 좀 뭔가 애가 뚱뚱하냐"): nineteen units across its arms, its chest ten, drawn in
     * to its waist; its arms and its legs four to four and a half across; its shoulders' pads no broader than its arms.
     */
    @Test void itIsBroadAndDrawnInToItsWaist(){
        var b=body();String[] trunk={"hips","torso","chest"};
        float head=2*b.reach(29,31,0,"head"),arms=2*b.reach(17,20.2f,0,"right_arm","left_arm"),pads=2*b.reach(21,24.2f,0,"right_arm","left_arm"),chest=2*b.reach(19.5f,22,0,"chest"),waist=2*b.reach(14.5f,16,0,trunk),hips=2*b.reach(11,13.8f,0,"hips");
        assertEquals(7,head,.03);assertEquals(19,arms,.05);assertTrue(pads<=arms+.01f,"its pads "+pads);
        assertEquals(10,chest,.05);assertTrue(waist<=.72f*chest&&waist>=6.5f,"its waist "+waist+", its chest "+chest);assertTrue(hips<=10.6f,"its hips "+hips);
        for(int s=0;s<2;s++){
            float in=99,out=0,near=99,far=0;
            for(var t:b.texels()){
                if((t.x()<0?0:1)!=s||t.axis()!=0)continue;
                String at=b.carrier(t.quad());float x=Math.abs(t.x());
                if(at.endsWith("_arm")&&t.y()>19.4f&&t.y()<20.2f){in=Math.min(in,x);out=Math.max(out,x);}
                if(at.endsWith("_leg")&&t.y()>9.5f&&t.y()<11.5f){near=Math.min(near,x);far=Math.max(far,x);}
            }
            assertTrue(out-in>=4&&out-in<=4.55f,side(s)+"arm "+(out-in)+" across");assertTrue(far-near>=4&&far-near<=4.55f,side(s)+"thigh "+(far-near)+" across");
        }
    }
    /** A bent elbow or knee bends round: every vertex of the limb keeps its distance from the joint, so nothing folds in at the crook or opens a gap at the point. */
    @Test void itsJointsBendRoundWithoutFoldingIn(){
        // the elbow and the knee where GeckoLib bakes them (blocks, x mirrored)
        bend(new String[]{"left_forearm","left_hand"},-7/16f,18/16f,0,"left_arm","left_forearm","left_hand");
        bend(new String[]{"right_shin"},2.25f/16f,6/16f,0,"right_leg","right_shin");
    }
    private static void bend(String[] turned,float jx,float jy,float jz,String... limb){
        var m=body().m;var poses=body().still();
        var turn=new Matrix4f().translate(jx,jy,jz).rotateX((float)Math.toRadians(-110)).translate(-jx,-jy,-jz);
        for(String b:turned)poses[m.bone(b)].set(turn);
        m.skin(poses,body().normals(),body().seen());
        var parts=Set.of(limb);int checked=0;double moved=0;
        for(int v=0;v<m.vertices();v++){
            boolean in=true;for(int k=0;k<4;k++){int b=m.bone[v*4+k];if(b>=0&&m.weight[v*4+k]>0&&!parts.contains(m.bones[b]))in=false;}
            if(!in)continue;
            double rest=Math.sqrt(sq(m.pos[v*3]-jx)+sq(m.pos[v*3+1]-jy)+sq(m.pos[v*3+2]-jz)),now=Math.sqrt(sq(m.x(v)-jx)+sq(m.y(v)-jy)+sq(m.z(v)-jz));
            assertEquals(rest,now,1e-4,"vertex "+v+" of "+limb[0]+" off its joint");
            moved=Math.max(moved,Math.sqrt(sq(m.x(v)-m.pos[v*3])+sq(m.y(v)-m.pos[v*3+1])+sq(m.z(v)-m.pos[v*3+2])));checked++;
        }
        assertTrue(checked>300,limb[0]+": "+checked);assertTrue(moved>.3,limb[0]+" bent: "+moved);
    }
    private static double sq(double v){return v*v;}
    /** An afterimage of the rush's arms draws its arms alone, with the pads on its shoulders, each as solid as its look shows it. */
    @Test void anAfterimageOfTheArmsDrawsTheArmsAlone(){
        var b=body();var m=b.m;m.skin(b.still(),b.normals(),b.seen());
        var all=new SculptedBody.Drawn();m.draw(all,0,0,1,1,1,1,false,1,1);
        var arms=new SculptedBody.Drawn();m.draw(arms,0,0,1,1,1,1,true,1,1);
        var left=new SculptedBody.Drawn();m.draw(left,0,0,1,1,1,1,true,1,0);
        assertEquals(m.quads()*4,all.vertices(),"every quad");
        assertTrue(arms.vertices()>all.vertices()/10&&arms.vertices()<all.vertices()*.6,"the arms: "+arms.vertices()+" of "+all.vertices());
        assertEquals(arms.vertices(),2*left.vertices(),"the left arm is half of them");
    }
    @Test void itsHandsAreItsArmsAndItsFistsMeetBeforeIt(){body().handsAreItsArmsAndItsFistsMeetBeforeIt(2.4,6);}
    /** Its skins' fists are where each body has them: the poses of the two are fitted to their own arms (its own a unit further out), so one skin's reach never stands for the other's. */
    @Test void eachSkinHasItsOwnFistsAndTheirShouldersAreAUnitApart(){
        float[][][] own=DiamondSkin.ORIGINAL.fists(),was=DiamondSkin.PIXEL.fists(),shoulders=DiamondSkin.ORIGINAL.shoulders(),before=DiamondSkin.PIXEL.shoulders();
        assertEquals(CrazyDiamondStance.NAMES.size(),own.length);assertEquals(own.length,was.length);
        boolean differs=false;
        for(int s=0;s<own.length;s++)for(int side=0;side<2;side++){
            double fist=0,shoulder=0;for(int i=0;i<3;i++){fist+=sq(own[s][side][i]-was[s][side][i]);shoulder+=sq(shoulders[s][side][i]-before[s][side][i]);}
            assertTrue(Math.sqrt(shoulder)<1.3/16,CrazyDiamondStance.NAMES.get(s)+": its shoulder "+Math.sqrt(shoulder)*16+" units from where the other skin has it");
            assertTrue(Math.sqrt(fist)<5.5/16,CrazyDiamondStance.NAMES.get(s)+": its fist "+Math.sqrt(fist)*16+" units from where the other skin has it");
            differs|=Math.sqrt(fist)>1.0/16;
        }
        assertTrue(differs);
    }
    /** Going over from one stance to another every bone turns the short way, never more than 12 degrees in a 60 fps frame, and ends in the stance. */
    @Test void aChangeOfStanceTurnsEveryBoneTheShortWayWithoutAJump(){
        var poses=new CrazyDiamondPoses();
        for(int from=0;from<CrazyDiamondStance.NAMES.size();from++)for(int to=0;to<CrazyDiamondStance.NAMES.size();to++){
            if(from==to)continue;
            for(var name:body().bones.keySet()){
                float[] end=new float[6],last=null;
                poses.stance(name,to,to,1,end);
                for(int frame=0;frame<=36;frame++){
                    float[] p=new float[6];poses.stance(name,from,to,CrazyDiamondStance.crossfade(frame*20f/60),p);
                    if(last!=null)assertTrue(GoldRushTest.turn(last,p)<12,name+" turns "+GoldRushTest.turn(last,p)+" degrees in a frame from "+from+" to "+to);
                    last=p;
                }
                double[] a=StarPlatinumPoses.quat(last[0],last[1],last[2],new double[4]),b=StarPlatinumPoses.quat(end[0],end[1],end[2],new double[4]);
                assertEquals(1,Math.abs(a[0]*b[0]+a[1]*b[1]+a[2]*b[2]+a[3]*b[3]),1e-4,name+" ends in the stance");
            }
        }
    }
    /** Floating at rest it moves on top of its stance smoothly from frame to frame (its breath, its float, its dangling limbs). */
    @Test void itFloatsSmoothlyFrameToFrame(){
        var poses=new CrazyDiamondPoses();
        for(var name:body().bones.keySet()){
            float[] last=null;
            for(int frame=0;frame<=60*12;frame++){
                float[] p=new float[6];poses.pose(name,CrazyDiamondStance.IDLE,CrazyDiamondStance.IDLE,1,frame/60.0,p);
                if(last!=null)for(int i=0;i<6;i++)assertTrue(Math.abs(p[i]-last[i])<(i<3?1f:.1f),name+" jumps "+(p[i]-last[i])+" in a 60 fps frame");
                last=p;
            }
        }
    }
}
