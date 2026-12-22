package dev.sangwoo.celestialfall.client.stand;

import com.google.gson.JsonObject;
import dev.sangwoo.celestialfall.stand.GoldExperienceStance;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.IntPredicate;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * The files of Gold Experience's own look (GoldSkin.ORIGINAL) and its motion: sculpted out of blocks from nothing after the
 * anime's design (2.228.0, user request: "이제 모든 스탠드들을 저렇게 리메이크 해줘", after King Crimson's: KingCrimsonModelTest,
 * SculptedBody), tools/stand/sculpt_gold_experience.py, on the skeleton its stances turn,
 * tools/stand/make_gold_experience.py. Gone over in 2.231.0 from that first body, its colours kept, after 2.230.1's in gold
 * (user request: "몸 색깔이 너무 다른데 그냥 너가 처음 리메이크 했던 버전으로 되돌리고 거기서 모델링을 살리자").
 * What it was until 2.227.1 is its skin "픽셀" (GoldExperiencePixelModelTest); the
 * box-built figure its skin "클래식" (GoldExperienceClassicModelTest), the model the user sent its skin "고퀄리티"
 * (GoldExperienceHqModelTest).
 */
class GoldExperienceModelTest {
    private static SculptedBody body;
    private static SculptedBody body(){return body!=null?body:(body=new SculptedBody("gold_experience",GoldExperienceMesh.get(GoldSkin.ORIGINAL)));}
    private static int r(int c){return c>>16&255;}
    private static int g(int c){return c>>8&255;}
    private static int b(int c){return c&255;}
    private static boolean orange(int c){return r(c)>150&&r(c)-g(c)>38&&g(c)-b(c)>35;}
    private static boolean purple(int c){return b(c)>r(c)+15&&b(c)>g(c)+40;}
    private static boolean silver(int c){return Math.min(r(c),Math.min(g(c),b(c)))>130&&b(c)>=r(c);}
    /** Silver in the light and in the shade. */
    private static boolean steel(int c){return b(c)>=r(c)&&b(c)-r(c)<32&&SculptedBody.sum(c)>300&&!purple(c);}
    private static boolean cream(int c){return r(c)>180&&r(c)-g(c)<40&&g(c)-b(c)>25;}
    private static boolean red(int c){return r(c)>80&&r(c)<175&&r(c)>1.8f*g(c)&&r(c)>1.8f*b(c);}
    private static boolean ink(int c){return SculptedBody.sum(c)<130;}
    private static String side(int s){return s==0?"right ":"left ";}

    @Test void everyVertexIsOnTheTextureAndMostOfWhatItDrawsIsPainted(){body().isPaintedAndLightToDraw(30000,9000,45000);}
    /**
     * Its joints are where the body's it was until 2.227.1 has them (its skin "픽셀"), so that its stances, its skills and all
     * they show go on as they were: but for its ankles (its legs end in one piece with their shins). The motion on top of
     * its stances knows every bone; its wings ride on its arms and the hide on its hips; each stance and act at rest turns
     * only its bones.
     */
    @Test void itsSkeletonIsItsOldOnesAndItsStancesNameOnlyItsBones(){
        body().goesWithItsSkeleton(Set.of());
        var bones=body().bones;var old=new HashMap<String,JsonObject>();
        for(var b:SculptedBody.json("geo/entity/gold_experience_pixel.geo.json").getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones"))old.put(b.getAsJsonObject().get("name").getAsString(),b.getAsJsonObject());
        int same=0;
        for(var e:old.entrySet()){
            String name=e.getKey();
            if(name.endsWith("_foot")){assertFalse(bones.containsKey(name),"no feet: "+name);continue;}
            // (2.231.0) its silver straps lie close to its thighs and go with them, no rings swinging
            if(name.endsWith("_ring")){assertFalse(bones.containsKey(name),"no rings: "+name);continue;}
            assertTrue(bones.containsKey(name),name);assertEquals(e.getValue().get("parent"),bones.get(name).get("parent"),name);same++;
            // (what hangs from it hangs where this body wears it)
            if(name.endsWith("_wing")||name.startsWith("hide_"))continue;
            var was=e.getValue().getAsJsonArray("pivot");var is=bones.get(name).getAsJsonArray("pivot");
            for(int i=0;i<3;i++)assertEquals(was.get(i).getAsDouble(),is.get(i).getAsDouble(),1e-6,name+"'s joint");
        }
        assertEquals(20,same,"root, hips, torso, chest, neck, head, two arms of three, two legs of two, two wings, the hide's two");
        // its eyes, on its head's joint, are a bone of their own only because they shine in the dark: nothing turns it but its head
        assertEquals(21,bones.size(),"and its eyes'");assertFalse(old.containsKey("eyes"));
        assertEquals("head",bones.get("eyes").get("parent").getAsString());assertEquals(bones.get("head").getAsJsonArray("pivot"),bones.get("eyes").getAsJsonArray("pivot"));
        for(String b:body().m.bones)if(!b.equals("eyes"))assertNotEquals(GoldExperienceMotion.STILL,GoldExperienceMotion.of(b).kind(),"a bone with no motion: "+b);
        for(var e:bones.entrySet())if(e.getKey().startsWith("right")){
            var is=e.getValue().getAsJsonArray("pivot");var left=bones.get(e.getKey().replace("right","left")).getAsJsonArray("pivot");
            assertEquals(-is.get(0).getAsDouble(),left.get(0).getAsDouble(),1e-6,e.getKey());for(int i=1;i<3;i++)assertEquals(is.get(i).getAsDouble(),left.get(i).getAsDouble(),1e-6,e.getKey());
        }
        var poses=body().poses();
        assertEquals(new java.util.TreeSet<>(GoldExperienceStance.NAMES),new java.util.TreeSet<>(poses.keySet()));
        for(var stance:poses.entrySet())for(var bone:stance.getValue().getAsJsonObject().keySet())assertTrue(bones.containsKey(bone)&&!bone.equals("eyes"),stance.getKey()+" turns "+bone);
        assertEquals(Set.of("right_arm","left_arm"),poses.getAsJsonObject("stand").keySet(),"standing, it is as it is built, its arms held a little off its hips");
    }
    @Test void everythingIsBlocksOnOneGrid(){body().isBlocksOnOneGrid(q->false);}
    @Test void itsFacesTurnOutwards(){body().facesTurnOutwards();}
    @Test void noDotShowsWhereItsBlocksMeet(){var body=body();body.nothingShowsAtTheFootOfWhatRises(26000,300);body.noEdgeCarriesAnotherLimbsColour(0);}
    @Test void whatLooksDownOnItIsNoDarkLine(){body().undersidesAreNoDarkLines(1100);}
    /** Its left is its right's mirror, but for the cap over its brow, which the light catches on one side, the line over the middle of its helmet, lit on its other side, and the torn hide behind its hips. */
    @Test void itsLeftIsItsRightsMirror(){
        var b=body();IntPredicate head=q->b.carrier(q).equals("head")||b.carrier(q).equals("eyes");
        b.leftIsRightsMirror(5500,q->b.carrier(q).startsWith("hide_")||head.test(q));
        b.bothSidesAreAlike(head,t->{
            float x=Math.abs(t.x());
            return x<.25f&&(t.z()>-2.5f||t.y()>29.4f)||x<2.6f&&t.y()>27.7f&&t.y()<29.3f&&t.z()<-2.4f;
        },5500);
    }
    /**
     * Its head is a square block as King Crimson's is (user request, of Star Platinum's: "얼굴도 킹크림슨처럼 네모여야하지
     * 않을까"): its sides upright and its corners square from its chin up to its crown, small for its body ('대가리가 너무 커 존나
     * 버섯같아'), its top flat and nothing standing on it (the user's rule: "저 대가리 위에 저거 뭐 얹히지 말라고"). It stands on the
     * flat ends of its legs.
     */
    @Test void itsHeadIsASmallSquareBlockAndNothingStandsOnIt(){
        var b=body();float top=0,low=9;int crown=0;
        for(var t:b.texels()){
            low=Math.min(low,t.y());top=Math.max(top,t.y());String bone=b.carrier(t.quad());
            if(t.y()>28.3f)assertEquals("head",bone,"over its wings there is only its head: at "+t.x()+", "+t.y());
            if(t.y()>31.2f){assertEquals(1,t.axis(),"its top is flat");crown++;}
        }
        assertEquals(0,low,1e-3,"on the ends of its legs");
        assertEquals(GoldSkin.ORIGINAL.height,top,.01,"the height the renderer takes it to be");
        assertTrue(crown>26*26,"its top: "+crown);
        // each row from the chin to the crown: as broad before as at its sides, its corner square
        for(int row=96;row<123;row++){
            float across=0,front=0,out=0;
            for(var t:b.texels())if(b.carrier(t.quad()).equals("head")&&(int)Math.floor(t.y()*4)==row){
                if(t.axis()==2&&t.z()<-3.2f&&t.z()>-3.6f)across=Math.max(across,Math.abs(t.x()));
                if(t.axis()==0&&Math.abs(t.x())>3.2f&&Math.abs(t.x())<3.6f){front=Math.min(front,t.z());out=Math.max(out,Math.abs(t.x()));}
            }
            assertTrue(across>3.1f&&out>3.2f&&front<-3.1f,"its corner is square at "+row/4f+": its front "+across+" out, its side "+out+", to "+front);
        }
        assertEquals(1.92,GoldSkin.ORIGINAL.drawnHeight(),.01);
    }
    /**
     * Its face (2.231.0, user request of its first cut's: "얼굴과 눈"): a plain mask, a nose, a mouth, and two purple eyes, open
     * (it has no eyelids to close: "골익은 눈 감지말고"), slanting up outwards, each in a dark hollow of its own with the face
     * between them (one dark band over both read as sunglasses), a spark of light in each; they shine by themselves in the dark, as
     * King Crimson's do (GoldExperienceMesh.quadShines). A silver line down either cheek, a round purple stone on its chin
     * (pointed it read as a beard), round orange plugs over its ears; a smooth cap over its brow that ends right over the eyes
     * (reaching down between them it read as a big nose), and lines coiling away from it over the helmet.
     */
    @Test void itsPurpleEyesGlareEachOutOfItsOwnHollow(){
        var b=body();var front=b.front("head","eyes");
        for(String bone:b.m.bones)assertFalse(bone.endsWith("_lid"),"no eyelids");
        int[] eyes=new int[2],sparks=new int[2],tears=new int[2],plugs=new int[2];int stone=0,cap=0,mouth=0;float foot=99,broad=0;
        int[][] eye={{99,-99,999,-999},{99,-99,999,-999}};float[][] slant={{0,0,0,0},{0,0,0,0}};
        for(var t:front.values()){
            int s=t.x()<0?0:1,cx=(int)Math.floor(Math.abs(t.x())*4),cy=(int)Math.floor(t.y()*4);float x=Math.abs(t.x()),y=t.y();
            boolean shines=b.carrier(t.quad()).equals("eyes");assertEquals(shines,b.m.quadShines[t.quad()],"its eyes shine, nothing else of it");
            if(shines){
                eyes[s]++;eye[s][0]=Math.min(eye[s][0],cx);eye[s][1]=Math.max(eye[s][1],cx);eye[s][2]=Math.min(eye[s][2],cy);eye[s][3]=Math.max(eye[s][3],cy);
                if(SculptedBody.sum(t.rgb())>690)sparks[s]++;else assertTrue(purple(t.rgb()),"a purple eye: "+Integer.toHexString(t.rgb()));
                int half=x<1.6f?0:2;slant[s][half]+=y;slant[s][half+1]++;
            }
            if(y>24.7f&&y<27.3f&&x>1.5f&&x<3.3f&&steel(t.rgb()))tears[s]++;
            if(y>23.7f&&y<24.8f&&x<.6f&&(purple(t.rgb())||SculptedBody.sum(t.rgb())>690))stone++;
            if(y>24.9f&&y<25.5f&&x<1&&ink(t.rgb()))mouth++;
            if(y>26.4f&&y<29.6f&&t.z()<-3.9f&&x<2.6f&&!purple(t.rgb())&&!ink(t.rgb())){cap++;foot=Math.min(foot,y);broad=Math.max(broad,x);}
        }
        for(var t:b.texels())if(b.carrier(t.quad()).equals("head")&&t.axis()==0&&orange(t.rgb()))plugs[t.x()<0?0:1]++;
        for(int s=0;s<2;s++){
            assertEquals(14,eyes[s],side(s)+"eye");assertEquals(1,sparks[s],side(s)+"eye's spark");
            assertTrue(eye[s][1]-eye[s][0]+1<=8&&eye[s][3]-eye[s][2]+1<=3,side(s)+"eye no larger than two units by three quarters: "+(eye[s][1]-eye[s][0]+1)/4f+" by "+(eye[s][3]-eye[s][2]+1)/4f);
            float inner=slant[s][0]/slant[s][1],outer=slant[s][2]/slant[s][3];
            assertTrue(outer>inner+.1f,side(s)+"eye rises outwards: a glare, from "+inner+" to "+outer);
            // dark over it all along, and at either end of each of its rows
            for(int cx=eye[s][0];cx<=eye[s][1];cx++){
                int x=s==0?-1-cx:cx,high=-999;for(int cy=eye[s][2];cy<=eye[s][3];cy++)if(b.carrier(front.get(SculptedBody.cell(x,cy)).quad()).equals("eyes"))high=Math.max(high,cy);
                assertTrue(high>-999&&ink(front.get(SculptedBody.cell(x,high+1)).rgb()),side(s)+"eye lies in the dark at "+cx/4f);
            }
            for(int cy=eye[s][2];cy<=eye[s][3];cy++){
                int in=99,out=-99;for(int cx=eye[s][0];cx<=eye[s][1];cx++)if(b.carrier(front.get(SculptedBody.cell(s==0?-1-cx:cx,cy)).quad()).equals("eyes")){in=Math.min(in,cx);out=Math.max(out,cx);}
                for(int cx:new int[]{in-1,out+1})assertTrue(ink(front.get(SculptedBody.cell(s==0?-1-cx:cx,cy)).rgb()),side(s)+"eye ends in the dark at "+cx/4f+", "+cy/4f);
            }
            assertEquals(18,tears[s],side(s)+"cheek's silver line");assertTrue(plugs[s]>=50,side(s)+"ear's plug: "+plugs[s]);
        }
        // the hollows are two: between them the bridge of its nose
        for(int cy=eye[0][2];cy<=eye[0][3];cy++)for(int cx=-1;cx<1;cx++)assertFalse(ink(front.get(SculptedBody.cell(cx,cy)).rgb()),"its face between its eyes");
        assertEquals(12,stone,"the stone on its chin");assertEquals(6,mouth,"its mouth");assertTrue(cap>=48&&broad>1.8f,"the cap over its brow: "+cap+", "+broad+" to either side");
        assertTrue(foot>27.7f,"it ends right over the eyes: at "+foot);
        int lines=0;for(var t:b.texels())if(b.carrier(t.quad()).equals("head")&&t.y()>28&&ink(t.rgb()))lines++;
        assertTrue(lines>250,"the lines on its helmet: "+lines);
    }
    /** They shine alone, and no line of its face round them does. */
    @Test void onlyItsEyesShineInTheDark(){body().onlyItsEyesShine(c->purple(c)||ink(c)||SculptedBody.sum(c)>690);}
    /**
     * It wears what the original does: an orange vest with short sleeves, guards on its forearms and its shins, slotted;
     * purple ladybirds on its breasts, its hips, the backs of its hands and its ankles; purple stones on its knees and its
     * elbows over red cloth wound round them; a silver wing at the outside of either shoulder (the user's choice: "어깨에 있는
     * 날개만 더 원작처럼 바꿔줘"), thin silver straps from its belt round its thighs; a torn brown hide behind its hips.
     */
    @Test void itWearsWhatTheOriginalDoes(){
        var b=body();int[][] n=new int[13][2];int vest=0,hide=0;float hem=99,tip=0;
        for(var t:b.texels()){
            int s=t.x()<0?0:1,c=t.rgb();float x=Math.abs(t.x()),y=t.y();String at=b.carrier(t.quad());
            if(at.equals("chest")&&orange(c))vest++;
            if(at.endsWith("_arm")&&orange(c))n[0][s]++;
            if(at.endsWith("_forearm")&&orange(c))n[1][s]++;
            if(at.endsWith("_shin")&&orange(c))n[2][s]++;
            if(at.endsWith("_wing")){if(silver(c))n[3][s]++;tip=Math.max(tip,y);}
            if(y>9&&y<13&&t.z()>-3.5f&&t.z()<1.5f&&x>1&&silver(c))n[4][s]++;
            if(y>18&&y<21.5f&&t.z()<-2&&purple(c))n[5][s]++;
            if(at.equals("hips")&&purple(c))n[6][s]++;
            if(at.endsWith("_hand")&&purple(c))n[7][s]++;
            if(at.endsWith("_shin")&&y>1.5f&&y<3.6f&&purple(c))n[8][s]++;
            if(y>5&&y<8.5f&&purple(c))n[9][s]++;
            if(y>16.5f&&y<19&&x>6.9f&&purple(c))n[10][s]++;
            if(y>17.2f&&y<18.6f&&x>4&&red(c))n[11][s]++;
            if(y>5.2f&&y<7.3f&&!at.startsWith("hide_")&&red(c))n[12][s]++;
            if(at.startsWith("hide_")){hide++;hem=Math.min(hem,y);assertTrue(t.z()>2.2f,"behind it");}
        }
        String[] what={"sleeve","forearm's guard","shin's guard","wing","strap","breast's ladybird","hip's ladybird","hand's ladybird and its knuckles' beads","ankle's ladybird","knee's stone","elbow's stone","elbow's cloth","knee's cloth"};
        int[] least={1000,600,850,800,320,160,380,110,30,400,140,230,520};
        for(int i=0;i<what.length;i++)for(int s=0;s<2;s++)assertTrue(n[i][s]>least[i],side(s)+what[i]+": "+n[i][s]);
        assertTrue(vest>1800,"the vest: "+vest);assertTrue(hide>1000&&hem<5.6f,"the hide: "+hide+", down to "+hem);
        assertTrue(tip>27&&tip<28.4f,"its wings rise beside its head, no higher than it: "+tip);
    }
    /**
     * Its body keeps the colours of the first body sculpted (2.231.0, user request, of 2.230.1's in gold: "몸 색깔이 너무 다른데
     * 그냥 너가 처음 리메이크 했던 버전으로 되돌리고"): its trunk, its thighs, its hands and its feet cream, its face too, all it
     * wears orange; and it is a shell of smooth plates with dark seams between them, light along their middles, the shade of its
     * vest across its top, no bare skin (user request of that first one: "맨살 같은 몸").
     */
    @Test void itsBodyIsCreamShellsWithDarkSeams(){
        var b=body();var front=new HashMap<Long,SculptedBody.Texel>();
        for(var t:b.texels())if(t.axis()==2&&t.sign()<0&&!b.carrier(t.quad()).endsWith("_hand"))front.merge(SculptedBody.cell(t.x(),t.y()),t,(p,q)->p.z()<=q.z()?p:q);
        // its trunk between its vest and its belt: row for row a seam on either side, the light between them
        for(int cy=(int)(14.25*4);cy<17*4;cy++){
            int[] seams=new int[2];float light=0,dark=999;
            for(int cx=-11;cx<11;cx++){
                var t=front.get(SculptedBody.cell(cx,cy));if(t==null)continue;int c=t.rgb();
                assertFalse(orange(c)&&!cream(c)&&SculptedBody.sum(c)>400&&r(c)-g(c)>60,"its trunk is cream at "+cx/4f+", "+cy/4f);
                if(r(c)<100&&r(c)>b(c)+20&&Math.abs(t.x())>1&&Math.abs(t.x())<2.6f)seams[t.x()<0?0:1]++;
                if(Math.abs(t.x())<.5f)light=Math.max(light,SculptedBody.sum(c));else if(Math.abs(t.x())<1)dark=Math.min(dark,SculptedBody.sum(c));
            }
            for(int s=0;s<2;s++)assertEquals(1,seams[s],side(s)+"seam of its trunk, one block broad, at "+cy/4f);
            assertTrue(light>dark+40,"lighter down its middle at "+cy/4f+": "+light+", beside it "+dark);
        }
        int[] all=new int[4],pale=new int[4];String[] what={"trunk","thighs","hands","feet"};
        for(var t:b.texels()){
            String at=b.carrier(t.quad());int i=at.equals("torso")?0:at.endsWith("_leg")&&t.y()>7.5f&&t.y()<9.5f?1:at.endsWith("_hand")&&t.y()>12.6f&&t.y()<14?2:at.endsWith("_shin")&&t.y()>.3f&&t.y()<2?3:-1;
            if(i<0||purple(t.rgb())||silver(t.rgb())||red(t.rgb()))continue;
            all[i]++;if(cream(t.rgb()))pale[i]++;
        }
        for(int i=0;i<4;i++)assertTrue(all[i]>300&&pale[i]>(i<2?.45f:.6f)*all[i],"its "+what[i]+", how much of it is cream in the light: "+pale[i]+" of "+all[i]);
    }
    @Test void itsLightIsPaintedAndItsStepsAreNotStriped(){body().lightIsPaintedAndStepsAreNotStriped(60);}
    @Test void itGoesWhereItsBonesTakeIt(){body().goesWhereItsBonesTakeIt();}
    /** No fingers and no shoes: its arms and its legs end in plain blocks (the four beads over its knuckles' edge lie level with the end of its hand: eight blocks more). */
    @Test void itsArmsAndLegsEndInPlainBlocks(){
        body().endsInAPlainBlock(false,6,12,14,14,16,4-8);
        body().endsInAPlainBlock(true,2,0,1.75f,14,14,4);
    }
    /**
     * Slender as the original is, not thin and not broad (user requests: "대가리가 너무 작고 어깨가 너무 넓어", "골반과 다리가
     * 너무 크다", "애가 젓가락이 됐는데", "골익은 왜 이렇게 얇아보이지?"): a player's shoulders, sixteen units across (its sleeves' rolled
     * edges a quarter more a side), a little over two of its heads; its chest drawn in to its waist; its hips no broader than its chest, ladybirds and all; its arms
     * and its legs three and a half to four units across.
     */
    @Test void itIsSlenderAndNotThin(){
        var b=body();String[] trunk={"hips","torso","chest"};
        float head=2*b.reach(29,31,0,"head"),shoulders=2*b.reach(20.1f,24.3f,0,"right_arm","left_arm"),chest=2*b.reach(20.5f,22,0,"chest"),waist=2*b.reach(14.5f,16,0,trunk),hips=2*b.reach(11,13,0,"hips");
        assertEquals(16.5,shoulders,.05);assertEquals(7,head,.02);
        assertTrue(chest>=7.9f&&waist<=.76f*chest&&waist>=5.9f,"its waist "+waist+", its chest "+chest);assertTrue(hips<=9.01f,"its hips "+hips);
        for(var t:b.texels()){
            String at=b.carrier(t.quad());
            if(!at.endsWith("_wing")&&!at.endsWith("_hand"))assertTrue(Math.abs(t.x())<=8.3f,"but for its wings no broader than its shoulders: "+t.x()+" at "+t.y());
        }
        for(int s=0;s<2;s++){
            float in=99,out=0,near=99,far=0;
            for(var t:b.texels()){
                if((t.x()<0?0:1)!=s||t.axis()!=0)continue;
                String at=b.carrier(t.quad());float x=Math.abs(t.x());
                if(at.endsWith("_arm")&&t.y()>19&&t.y()<19.9f){in=Math.min(in,x);out=Math.max(out,x);}
                if(at.endsWith("_leg")&&t.y()>9.5f&&t.y()<11.5f&&!steel(t.rgb())){near=Math.min(near,x);far=Math.max(far,x);}
            }
            assertTrue(out-in>=3.4f&&out-in<=4,side(s)+"arm "+(out-in)+" across");assertTrue(far-near>=3.6f&&far-near<=4.1f,side(s)+"thigh "+(far-near)+" across");
        }
    }
    /**
     * Its joints bend round ("틈 없이 매끈하게 휨"): with the elbow or the knee bent far, every vertex of that limb keeps its
     * distance from the joint (dual quaternions: the blends of turns about one point are turns about it), so nothing folds
     * in at the crook or opens a gap at the point.
     */
    @Test void itsJointsBendRoundWithoutFoldingIn(){
        // the elbow and the knee where GeckoLib bakes them (blocks, x mirrored)
        bend(new String[]{"left_forearm","left_hand"},-6/16f,18/16f,0,"left_arm","left_forearm","left_hand","left_wing");
        bend(new String[]{"right_shin"},2/16f,6/16f,0,"right_leg","right_shin");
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
    /**
     * A hand turns inside its forearm's guard (its palm up under the flower, flat on the ground): the guard's rim at the wrist
     * goes with the forearm alone, never wound into flaps between the two.
     */
    @Test void itsHandTurnsInsideItsForearmsGuard(){
        var b=body();
        for(int s=0;s<2;s++){
            int rim=0;
            for(int v=0;v<b.m.vertices();v++){
                // (round the wrist nothing else of the arm is as far out as the rim)
                float x=Math.abs(b.gx(v)),y=b.gy(v);
                if(b.gx(v)>0!=(s==1)||y<14.2f||y>14.8f||x<4.1f||x<7.9f&&Math.abs(b.gz(v))<2.1f)continue;
                assertEquals(1,b.weight(v,(s==0?"right":"left")+"_forearm"),1e-4,side(s)+"guard's rim at "+b.gx(v)+" "+y+" "+b.gz(v));rim++;
            }
            assertTrue(rim>=40,side(s)+"guard's rim: "+rim);
        }
    }
    /** An afterimage of the rush's arms draws its arms alone, with the wings on its shoulders, each as solid as its look shows it. */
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
    @Test void everyBoneMovesSmoothlyFrameToFrame(){
        for(var name:body().bones.keySet()){
            var m=GoldExperienceMotion.of(name);
            for(float calm:new float[]{0,1}){
                float[] last=null;
                for(int frame=0;frame<=60*20;frame++){
                    float[] p=new float[6];m.add(p,frame/60.0,calm);
                    if(last!=null)for(int i=0;i<6;i++)assertTrue(Math.abs(p[i]-last[i])<(i<3?1f:.1f),name+" jumps "+(p[i]-last[i])+" in a 60 fps frame");
                    last=p;
                }
            }
        }
    }
    /**
     * H's stance: down on its knee it lays its hand on the ground ahead of it (the user's "스탠드가 땅을 만지고"), its arm
     * straight down and the end of its hand flat; its knee and the end of its other leg are on the ground too, and nothing of
     * it sinks into it.
     */
    @Test void downOnItsKneeItsHandItsKneeAndItsLegAreOnTheGround(){
        var g=body().fists("ground");
        for(var part:new String[]{"palm","knee","sole"}){double y=g.getAsJsonArray(part).get(1).getAsDouble();assertTrue(y>-.3&&y<.4,part+" at "+y+" units off the ground");}
        assertTrue(g.getAsJsonArray("lowest").get(1).getAsDouble()>-.3,"nothing of it sinks into the ground");
        assertTrue(g.getAsJsonArray("palm").get(2).getAsDouble()<-5,"its hand ahead of it");
        assertTrue(GoldSkin.ORIGINAL.fists()[GoldExperienceStance.GROUND][1][2]<.1f,"the hand's point "+GoldSkin.ORIGINAL.fists()[GoldExperienceStance.GROUND][1][2]+" blocks up");
        // the hand's bone upright: the bones from the root down to it turned as the stance has them
        var up=new Matrix4f();var turns=body().poses().getAsJsonObject("ground");
        for(String b:new String[]{"root","hips","torso","chest","right_arm","right_forearm","right_hand"}){
            var e=turns.getAsJsonObject(b);if(e==null||!e.has("rot"))continue;var a=e.getAsJsonArray("rot");
            var q=StarPlatinumPoses.quat(a.get(0).getAsFloat(),a.get(1).getAsFloat(),a.get(2).getAsFloat(),new double[4]);
            up.rotate(new org.joml.Quaternionf(q[1],q[2],q[3],q[0]));
        }
        assertTrue(up.m11()>.995f,"the end of its hand is flat on the ground: "+up.m11());
    }
    @Test void aChangeOfStanceTurnsEveryBoneTheShortWayWithoutAJump(){
        var poses=new GoldExperiencePoses(GoldSkin.ORIGINAL);
        // (the overdrive punch's two stances are gone into and out of by GoldPunch alone, from the guard and back: GoldPunchTest)
        for(int from=0;from<GoldExperienceStance.OVER_WIND;from++)for(int to=0;to<GoldExperienceStance.OVER_WIND;to++){
            if(from==to)continue;
            for(var name:body().bones.keySet()){
                float[] end=new float[6],last=null;
                poses.stance(name,to,to,1,end);
                for(int frame=0;frame<=36;frame++){
                    float[] p=new float[6];poses.stance(name,from,to,GoldExperienceStance.crossfade(frame*20f/60),p);
                    // twelve ticks, eased: no joint turns more than 12 degrees in a 60 fps frame
                    if(last!=null)assertTrue(GoldRushTest.turn(last,p)<12,name+" turns "+GoldRushTest.turn(last,p)+" degrees in a frame from "+from+" to "+to);
                    last=p;
                }
                double[] a=StarPlatinumPoses.quat(last[0],last[1],last[2],new double[4]),b=StarPlatinumPoses.quat(end[0],end[1],end[2],new double[4]);
                assertEquals(1,Math.abs(a[0]*b[0]+a[1]*b[1]+a[2]*b[2]+a[3]*b[3]),1e-4,name+" ends in the stance");
            }
        }
    }
    /**
     * Its arms are held in every stance as the box-built figure's are (tools/stand/make_gold_experience.py's HELD): from the
     * guard no arm turns the far way round into any blow.
     */
    @Test void itsArmsBlendFromTheGuardToEveryBlowTheShortWay(){
        var poses=body().poses();
        for(var to:new String[]{"rush_l","rush_l_hi","rush_l_lo","rush_r","rush_r_hi","rush_r_lo","over_wind","mend","jab_wind","jab","cross_wind","cross","hook_wind","hook","finish_wind","finish","beat_wind","beat_load","idle"})
            for(var bone:new String[]{"left_arm","right_arm"}){
                double turn=between(poses,"guard",to,bone);
                assertTurn(turn,bone+" from the guard to "+to);
            }
    }
    private static void assertTurn(double turn,String what){assertTrue(turn<125,what+" turns "+turn+" degrees");}
    private static double between(JsonObject poses,String a,String b,String bone){
        double[] p=quat(poses.getAsJsonObject(a),bone),q=quat(poses.getAsJsonObject(b),bone);
        double dot=Math.min(1,Math.abs(p[0]*q[0]+p[1]*q[1]+p[2]*q[2]+p[3]*q[3]));return Math.toDegrees(2*Math.acos(dot));
    }
    private static double[] quat(JsonObject stance,String bone){
        var e=stance.getAsJsonObject(bone);float x=0,y=0,z=0;
        if(e!=null&&e.has("rot")){var r=e.getAsJsonArray("rot");x=r.get(0).getAsFloat();y=r.get(1).getAsFloat();z=r.get(2).getAsFloat();}
        return StarPlatinumPoses.quat(x,y,z,new double[4]);
    }
}
