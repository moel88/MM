package dev.sangwoo.celestialfall.client.stand;

import com.google.gson.JsonObject;
import dev.sangwoo.celestialfall.stand.GoldExperienceStance;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * The files of Gold Experience's own look (GoldSkin.ORIGINAL) and its motion: sculpted out of blocks from nothing after the
 * anime's design (2.228.0, user request: "이제 모든 스탠드들을 저렇게 리메이크 해줘", after King Crimson's: KingCrimsonModelTest,
 * SculptedBody), tools/stand/sculpt_gold_experience.py, on the skeleton its stances turn,
 * tools/stand/make_gold_experience.py. What it was until then is its skin "픽셀" (GoldExperiencePixelModelTest); the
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
    /** Pale as skin is, not the full gold of metal. */
    private static boolean cream(int c){return r(c)>200&&b(c)>.5f*r(c)&&r(c)>b(c)+20;}
    private static boolean red(int c){return r(c)>80&&r(c)<175&&r(c)>1.8f*g(c)&&r(c)>1.8f*b(c);}
    private static boolean ink(int c){return SculptedBody.sum(c)<130;}
    private static String side(int s){return s==0?"right ":"left ";}

    @Test void everyVertexIsOnTheTextureAndMostOfWhatItDrawsIsPainted(){body().isPaintedAndLightToDraw(30000,9000,45000);}
    /**
     * Its joints are where the body's it was until 2.227.1 has them (its skin "픽셀"), so that its stances, its skills and all
     * they show go on as they were: but for its ankles (its legs end in one piece with their shins). The motion on top of
     * its stances knows every bone; its wings ride on its arms, its silver straps and the hide on its hips; each stance and
     * act at rest turns only its bones.
     */
    @Test void itsSkeletonIsItsOldOnesAndItsStancesNameOnlyItsBones(){
        body().goesWithItsSkeleton(Set.of());
        var bones=body().bones;var old=new HashMap<String,JsonObject>();
        for(var b:SculptedBody.json("geo/entity/gold_experience_pixel.geo.json").getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones"))old.put(b.getAsJsonObject().get("name").getAsString(),b.getAsJsonObject());
        int same=0;
        for(var e:old.entrySet()){
            String name=e.getKey();
            if(name.endsWith("_foot")){assertFalse(bones.containsKey(name),"no feet: "+name);continue;}
            assertTrue(bones.containsKey(name),name);assertEquals(e.getValue().get("parent"),bones.get(name).get("parent"),name);same++;
            // (what hangs from it hangs where this body wears it)
            if(name.endsWith("_wing")||name.endsWith("_ring")||name.startsWith("hide_"))continue;
            var was=e.getValue().getAsJsonArray("pivot");var is=bones.get(name).getAsJsonArray("pivot");
            for(int i=0;i<3;i++)assertEquals(was.get(i).getAsDouble(),is.get(i).getAsDouble(),1e-6,name+"'s joint");
        }
        assertEquals(22,same,"root, hips, torso, chest, neck, head, two arms of three, two legs of two, two wings, two straps, the hide's two");
        // (2.230.1) its eyes, on its head's joint, are a bone of their own only because they shine in the dark: nothing turns it but its head
        assertEquals(23,bones.size(),"and its eyes'");assertFalse(old.containsKey("eyes"));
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
    @Test void noDotShowsWhereItsBlocksMeet(){var body=body();body.nothingShowsAtTheFootOfWhatRises(24000,230);body.noEdgeCarriesAnotherLimbsColour(0);}
    @Test void whatLooksDownOnItIsNoDarkLine(){body().undersidesAreNoDarkLines(1100);}
    /** Its left is its right's mirror, but for the arch on its brow, which the light catches on one side, and the torn hide behind its hips. */
    @Test void itsLeftIsItsRightsMirror(){
        var b=body();
        b.leftIsRightsMirror(6500,q->{
            if(b.carrier(q).startsWith("hide_"))return true;
            if(!b.carrier(q).equals("head"))return false;
            float out=0,low=99,near=-99;for(int c=0;c<4;c++){int v=b.m.quad[q*4+c];out=Math.max(out,Math.abs(b.gx(v)));low=Math.min(low,b.gy(v));near=Math.max(near,b.gz(v));}
            return out<2.3f&&low>27.2f&&near<-2.4f;
        });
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
     * Its face: two purple eyes, open (it has no eyelids to close: "골익은 눈 감지말고"), that glare (2.230.1, user request:
     * "골익하고 스톤프리만 이상하네", of its first cut's eyes, two thin lines: "얼굴과 눈"): cut off slanting by the helmet's brow,
     * their outer ends high and their inner ones low, a dark pupil with a spark of light in each, framed in black all round;
     * they shine by themselves in the dark, as King Crimson's do (GoldExperienceMesh.quadShines). A silver line down either
     * cheek, a purple stone on its chin, round orange plugs over its ears; the brow a broad polished arch that ends over the
     * eyes (reaching down between them it read as a big nose), and lines coiling away from it over the helmet.
     */
    @Test void itsPurpleEyesGlareFromUnderItsHelmet(){
        var b=body();var front=b.front("head","eyes");
        for(String bone:b.m.bones)assertFalse(bone.endsWith("_lid"),"no eyelids");
        int[] eyes=new int[2],pupils=new int[2],sparks=new int[2],tears=new int[2],plugs=new int[2];int stone=0,arch=0;float foot=99,broad=0;
        int[][] eye={{99,-99,999,-999},{99,-99,999,-999}};float[][] slant={{0,0,0,0},{0,0,0,0}};
        for(var t:front.values()){
            int s=t.x()<0?0:1,cx=(int)Math.floor(Math.abs(t.x())*4),cy=(int)Math.floor(t.y()*4);float x=Math.abs(t.x()),y=t.y();
            boolean shines=b.carrier(t.quad()).equals("eyes");assertEquals(shines,b.m.quadShines[t.quad()],"its eyes shine, nothing else of it");
            if(shines){
                eyes[s]++;eye[s][0]=Math.min(eye[s][0],cx);eye[s][1]=Math.max(eye[s][1],cx);eye[s][2]=Math.min(eye[s][2],cy);eye[s][3]=Math.max(eye[s][3],cy);
                if(ink(t.rgb()))pupils[s]++;else if(SculptedBody.sum(t.rgb())>690)sparks[s]++;else assertTrue(purple(t.rgb()),"a purple eye: "+Integer.toHexString(t.rgb()));
                int half=x<1.6f?0:2;slant[s][half]+=y;slant[s][half+1]++;
            }
            if(y>24.7f&&y<27.3f&&x>1.7f&&x<3.3f&&silver(t.rgb()))tears[s]++;
            if(y>23.7f&&y<24.8f&&x<.6f&&purple(t.rgb()))stone++;
            if(y>26.4f&&y<29.6f&&t.z()<-3.9f&&x<2.3f&&!purple(t.rgb())&&!ink(t.rgb())){arch++;foot=Math.min(foot,y);broad=Math.max(broad,x);}
        }
        for(var t:b.texels())if(b.carrier(t.quad()).equals("head")&&t.axis()==0&&orange(t.rgb()))plugs[t.x()<0?0:1]++;
        for(int s=0;s<2;s++){
            assertTrue(eyes[s]>=28&&pupils[s]==4&&sparks[s]==1,side(s)+"eye: "+eyes[s]+", of its pupil "+pupils[s]+", its spark "+sparks[s]);
            assertTrue(eye[s][1]-eye[s][0]+1<=9&&eye[s][3]-eye[s][2]+1<=6,side(s)+"eye no larger than two and a quarter units by one and a half: "+(eye[s][1]-eye[s][0]+1)/4f+" by "+(eye[s][3]-eye[s][2]+1)/4f);
            float inner=slant[s][0]/slant[s][1],outer=slant[s][2]/slant[s][3];
            assertTrue(outer>inner+.3f,side(s)+"eye rises outwards: a glare, from "+inner+" to "+outer);
            // black under it all along
            for(int cx=eye[s][0];cx<=eye[s][1];cx++){
                int x=s==0?-1-cx:cx,foot_=999;for(int cy=eye[s][2];cy<=eye[s][3];cy++)if(b.carrier(front.get(SculptedBody.cell(x,cy)).quad()).equals("eyes"))foot_=Math.min(foot_,cy);
                assertTrue(foot_<999&&ink(front.get(SculptedBody.cell(x,foot_-1)).rgb()),side(s)+"eye is framed in black at "+cx/4f);
            }
            assertTrue(tears[s]>=8,side(s)+"cheek's silver line: "+tears[s]);assertTrue(plugs[s]>=50,side(s)+"ear's plug: "+plugs[s]);
        }
        assertTrue(stone>=8,"the stone on its chin: "+stone);assertTrue(arch>=80&&broad>1.6f,"the arch on its brow: "+arch+", "+broad+" to either side");
        assertTrue(foot>27.25f,"it ends over the eyes: at "+foot);
        int lines=0;for(var t:b.texels())if(b.carrier(t.quad()).equals("head")&&t.y()>28&&ink(t.rgb()))lines++;
        assertTrue(lines>250,"the lines on its helmet: "+lines);
    }
    /**
     * It wears what the original does: an orange vest with short sleeves, guards on its forearms and its shins, slotted;
     * purple ladybirds on its breasts, its hips, the backs of its hands and its ankles; purple stones on its knees and its
     * elbows over red cloth wound round them; a silver wing at the outside of either shoulder (the user's choice: "어깨에 있는
     * 날개만 더 원작처럼 바꿔줘"), silver straps from its belt round its hips; a torn brown hide behind them.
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
            if(at.endsWith("_ring")&&silver(c))n[4][s]++;
            if(y>18&&y<21.5f&&t.z()<-2&&purple(c))n[5][s]++;
            if(at.equals("hips")&&purple(c))n[6][s]++;
            if(at.endsWith("_hand")&&purple(c))n[7][s]++;
            if(at.endsWith("_shin")&&y>1.5f&&y<3.6f&&purple(c))n[8][s]++;
            if(y>5&&y<8.5f&&purple(c))n[9][s]++;
            if(y>16.5f&&y<19&&x>6.9f&&purple(c))n[10][s]++;
            if(y>17.2f&&y<18.6f&&x>4&&red(c))n[11][s]++;
            if(y>5.7f&&y<7.3f&&!at.startsWith("hide_")&&red(c))n[12][s]++;
            if(at.startsWith("hide_")){hide++;hem=Math.min(hem,y);assertTrue(t.z()>2.2f,"behind it");}
        }
        String[] what={"sleeve","forearm's guard","shin's guard","wing","strap","breast's ladybird","hip's ladybird","hand's ladybird and its knuckles' beads","ankle's ladybird","knee's stone","elbow's stone","elbow's cloth","knee's cloth"};
        int[] least={700,400,600,700,350,100,300,90,25,350,120,250,250};
        for(int i=0;i<what.length;i++)for(int s=0;s<2;s++)assertTrue(n[i][s]>least[i],side(s)+what[i]+": "+n[i][s]);
        assertTrue(vest>1600,"the vest: "+vest);assertTrue(hide>1000&&hem<5.6f,"the hide: "+hide+", down to "+hem);
        assertTrue(tip>27&&tip<28.4f,"its wings rise beside its head, no higher than it: "+tip);
    }
    /** They shine alone, and no line of its gold round them does. */
    @Test void onlyItsEyesShineInTheDark(){body().onlyItsEyesShine(c->purple(c)||ink(c)||SculptedBody.sum(c)>690);}
    /**
     * Its body is armour of polished gold, not bare skin (2.230.1, user request: "골익하고 스톤프리만 이상하네", of its first
     * cut's cream: "맨살 같은 몸"): a full gold, nearly black right beside the light where its limbs turn away, and hardly any of
     * it as pale as skin, from before and from behind.
     */
    @Test void itsBodyIsPolishedGoldNotBareSkin(){
        var b=body();String[][] limbs={{"right_arm","right_forearm"},{"left_arm","left_forearm"},{"torso","hips"},{"right_leg"},{"left_leg"},{"right_hand"},{"left_hand"}};
        for(var limb:limbs)for(int looks=-1;looks<2;looks+=2){
            var seen=new HashMap<Long,SculptedBody.Texel>();var of=Set.of(limb);final int way=looks;
            for(var t:b.texels())if(t.axis()==2&&t.sign()==way&&of.contains(b.carrier(t.quad())))seen.merge(SculptedBody.cell(t.x(),t.y()),t,(a,c)->a.z()*way>=c.z()*way?a:c);
            int all=seen.size(),dark=0,pale=0;double full=0;
            for(var t:seen.values()){
                int c=t.rgb(),most=Math.max(r(c),Math.max(g(c),b(c)));full+=(most-Math.min(r(c),Math.min(g(c),b(c))))/(double)most;
                if(ink(c)&&r(c)>=b(c))dark++;if(cream(c))pale++;
            }
            String what=limb[0]+(looks<0?" from before":" from behind");boolean end=limb[0].endsWith("_hand");
            assertTrue(all>150,what+": "+all);assertTrue(pale<(end?.35f:.15f)*all,what+" as pale as skin: "+pale+" of "+all);
            if(!end)assertTrue(dark>.07f*all,what+" in black shade: "+dark+" of "+all);
            assertTrue(full/all>.56,what+", how full its colours are: "+full/all);
        }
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
     * 너무 크다", "애가 젓가락이 됐는데", "골익은 왜 이렇게 얇아보이지?"): a player's shoulders, sixteen units across, a little
     * over two of its heads; its chest drawn in to its waist; its hips no broader than its chest, ladybirds and all; its arms
     * and its legs three and a half to four units across.
     */
    @Test void itIsSlenderAndNotThin(){
        var b=body();String[] trunk={"hips","torso","chest"};
        float head=2*b.reach(29,31,0,"head"),shoulders=2*b.reach(20.1f,24.3f,0,"right_arm","left_arm"),chest=2*b.reach(20.5f,22,0,"chest"),waist=2*b.reach(14.5f,16,0,trunk),hips=2*b.reach(11,13,0,"hips");
        assertEquals(16,shoulders,.05);assertEquals(7,head,.02);
        assertTrue(chest>=8.4f&&waist<=.72f*chest&&waist>=5.9f,"its waist "+waist+", its chest "+chest);assertTrue(hips<=9.01f,"its hips "+hips);
        for(var t:b.texels()){
            String at=b.carrier(t.quad());
            if(!at.endsWith("_wing")&&!at.endsWith("_hand"))assertTrue(Math.abs(t.x())<=8.3f,"but for its wings no broader than its shoulders: "+t.x()+" at "+t.y());
        }
        for(int s=0;s<2;s++){
            float in=99,out=0,near=99,far=0;
            for(var t:b.texels()){
                if((t.x()<0?0:1)!=s||t.axis()!=0)continue;
                String at=b.carrier(t.quad());float x=Math.abs(t.x());
                if(at.endsWith("_arm")&&t.y()>19.4f&&t.y()<20.2f){in=Math.min(in,x);out=Math.max(out,x);}
                if(at.endsWith("_leg")&&t.y()>9.5f&&t.y()<11.5f){near=Math.min(near,x);far=Math.max(far,x);}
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
