package dev.sangwoo.celestialfall.client.stand;

import com.google.gson.JsonObject;
import dev.sangwoo.celestialfall.stand.StoneFreeStance;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * The files of Stone Free's own look (StoneSkin.ORIGINAL): sculpted out of blocks from nothing after the anime's design
 * (2.230.0, user requests: "스톤프리도 리메이크 해줘", "본떠서 만들어줘", after King Crimson's, Star Platinum's, Gold
 * Experience's and Crazy Diamond's: SculptedBody), tools/stand/sculpt_stone_free.py, on the joints of the model the user
 * made, which is its skin "픽셀" (StoneFreePixelModelTest), so that its stances and its skills go on as they were. (2.231.0)
 * Made over as the user picked it out of the drafts shown, after 2.230.1's ("스톤프리는 더 이상해졌는데"): silver bars on its
 * head, square goggles, a deep teal beside bare steel ribs.
 */
class StoneFreeModelTest {
    private static SculptedBody body;
    private static SculptedBody body(){return body!=null?body:(body=new SculptedBody("stone_free",GoldExperienceMesh.get(StoneSkin.ORIGINAL)));}
    private static int r(int c){return c>>16&255;}
    private static int g(int c){return c>>8&255;}
    private static int b(int c){return c&255;}
    /** The grey steel of its bars, its ribbed flesh, its shoulders' stones and the ends of its limbs, a little blue. */
    private static boolean grey(int c){return Math.abs(r(c)-g(c))<=4&&b(c)-r(c)>=8&&b(c)-r(c)<=32&&r(c)>15;}
    private static boolean blue(int c){return b(c)>r(c)+15&&b(c)>g(c)&&!grey(c);}
    private static boolean green(int c){return g(c)>r(c)+15&&g(c)>b(c)+10;}
    private static boolean gold(int c){return r(c)>g(c)+20&&g(c)>b(c)+20;}
    /** Its studs' light. */
    private static boolean white(int c){return SculptedBody.sum(c)>670&&!grey(c);}
    private static String side(int s){return s==0?"right ":"left ";}
    /** What closes its arms where they part (GoldExperienceMesh.quadCut), drawn only then. */
    private static boolean cut(int q){return body().m.quadCut[q]!=0;}

    @Test void everyVertexIsOnTheTextureAndMostOfWhatItDrawsIsPainted(){body().isPaintedAndLightToDraw(17000,5500,32000);}
    /**
     * Its joints are the user's model's own, name for name and place for place, so one set of stances turns both and they
     * strike from the same places; it has none for fingers and feet (an arm and a leg end in one piece), nor for what the
     * user's model has cubes of its own for that its body carries (pelvis, crown, shades, shoulders). Its own are what
     * shines (its goggles' lenses, on its head's joint) and what closes an arm at its elbow. Mirrored side to side.
     */
    @Test void itsSkeletonIsTheUsersModelsAndItsStancesTurnBoth(){
        body().goesWithItsSkeleton(Set.of());
        var bones=body().bones;var old=new HashMap<String,JsonObject>();
        for(var b:SculptedBody.json("geo/entity/stone_free_pixel.geo.json").getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones"))old.put(b.getAsJsonObject().get("name").getAsString(),b.getAsJsonObject());
        var own=new HashSet<String>();
        for(var e:bones.entrySet()){
            String name=e.getKey();var is=e.getValue().getAsJsonArray("pivot");
            String at=name.equals("eyes")?"head":name.endsWith("_cut")?name.substring(0,name.indexOf('_'))+"_forearm":name;
            if(!at.equals(name)){own.add(name);assertEquals(name.equals("eyes")?"head":name.contains("_upper_")?at.replace("_forearm","_arm"):at,e.getValue().get("parent").getAsString(),name+"'s parent");}
            else assertEquals(old.get(name).get("parent"),e.getValue().get("parent"),name+"'s parent");
            var was=old.get(at).getAsJsonArray("pivot");
            for(int i=0;i<3;i++)assertEquals(was.get(i).getAsDouble(),is.get(i).getAsDouble(),1e-3,name+"'s joint");
            if(name.startsWith("right_")){
                var left=bones.get("left_"+name.substring(6)).getAsJsonArray("pivot");
                assertEquals(-is.get(0).getAsDouble(),left.get(0).getAsDouble(),1e-6,name);for(int i=1;i<3;i++)assertEquals(is.get(i).getAsDouble(),left.get(i).getAsDouble(),1e-6,name);
            }
        }
        assertEquals(Set.of("eyes","right_upper_cut","right_lower_cut","left_upper_cut","left_lower_cut"),own);
        assertEquals(21,bones.size(),"root, body, waist, chest, neck, head, two arms of three, two legs of two, and its own five");
        var poses=body().poses();
        assertEquals(new java.util.TreeSet<>(StoneFreeStance.NAMES),new java.util.TreeSet<>(poses.keySet()));
        for(var stance:poses.entrySet())for(var bone:stance.getValue().getAsJsonObject().keySet()){
            assertTrue(old.containsKey(bone),stance.getKey()+" turns "+bone);assertFalse(own.contains(bone),"nothing turns "+bone+" but what it is on");
        }
        assertNotNull(getClass().getResourceAsStream("/assets/celestialfall/animations/entity/stone_free.animation.json"));
    }
    /** Either skin's fists and shoulders are in the same places in every stance: what its skills reach and show from is one file's (StoneRush.fists). */
    @Test void bothItsSkinsStrikeFromTheSamePlaces(){
        var own=SculptedBody.json("stands/stone_free_points.json");var was=SculptedBody.json("stands/stone_free_pixel_points.json");
        assertEquals(was.keySet(),own.keySet());assertEquals(StoneFreeStance.NAMES.size(),own.size());
        for(String stance:own.keySet())for(String at:new String[]{"left_fist","right_fist","left_shoulder","right_shoulder"}){
            var a=own.getAsJsonObject(stance).getAsJsonArray(at);var c=was.getAsJsonObject(stance).getAsJsonArray(at);double far=0;
            for(int i=0;i<3;i++)far+=sq(a.get(i).getAsDouble()-c.get(i).getAsDouble());
            assertTrue(Math.sqrt(far)<(at.endsWith("fist")?.15:1e-3),stance+": its "+at+" "+Math.sqrt(far)+" units from where the other skin has it");
        }
    }
    @Test void everythingIsBlocksOnOneGrid(){body().isBlocksOnOneGrid(q->false);}
    @Test void itsFacesTurnOutwards(){body().facesTurnOutwards();}
    @Test void noDotShowsWhereItsBlocksMeet(){var body=body();body.nothingShowsAtTheFootOfWhatRises(14000,160);body.noEdgeCarriesAnotherLimbsColour(0);}
    @Test void whatLooksDownOnItIsNoDarkLine(){body().undersidesAreNoDarkLines(400);}
    @Test void itsLeftIsItsRightsMirror(){body().leftIsRightsMirror(5000,StoneFreeModelTest::cut);}
    /**
     * Its head is a square block as King Crimson's is (user request, of Star Platinum's: "얼굴도 킹크림슨처럼 네모여야하지
     * 않을까"), six units across and a quarter more high, small for its body (user requests: "머리가 너무 크다", of its first cut
     * at seven units, and of the model before it: "머리가 너무 큰 거 같은데 조금만 줄이자 자연스럽게"), its ears short beside it:
     * its sides upright and its corners square from its jaw up to its crown; its top flat, nothing standing on it at all (the
     * user's rule, of Crazy Diamond's: "저 대가리 위에 저거 뭐 얹히지 말라고 이상함"): the original's silver bars, two on either
     * side with dark ribs between them, go back over it level with it. Its neck shows under it, blue as it is. It stands on the
     * flat ends of its legs.
     */
    @Test void itsHeadIsASmallSquareBlockAndNothingStandsOnIt(){
        var b=body();float top=0,low=9,ears=0;int cap=0,steel=0,neck=0;
        for(var t:b.texels()){
            if(cut(t.quad()))continue;
            low=Math.min(low,t.y());top=Math.max(top,t.y());String bone=b.carrier(t.quad());
            if(t.y()>25)assertTrue(bone.equals("head")||bone.equals("eyes")||bone.equals("neck"),"over its shoulders there is only its head: "+bone+" at "+t.x()+", "+t.y());
            if(t.y()>31.2f&&t.axis()==1){
                boolean bars=Math.abs(t.x())>1.25f;if(bars)steel++;else cap++;
                assertTrue(bars?grey(t.rgb()):blue(t.rgb()),"steel over either side of it, its blue cap between: "+t.x()+", "+t.z());
            }
            if(bone.equals("head"))ears=Math.max(ears,Math.abs(t.x()));
            if(t.y()>24&&t.y()<25&&(bone.equals("neck")||bone.equals("head"))&&t.axis()==2&&t.sign()<0){assertTrue(blue(t.rgb()),"the skin of its neck");neck++;}
        }
        assertEquals(0,low,1e-3,"on the ends of its legs");assertEquals(31.25,top,1e-3,"its crown, nothing over it");
        assertTrue(cap>=230&&steel>=320,"its top: its cap "+cap+", its steel "+steel);
        assertTrue(ears<3.8f,"its ears stand out to "+ears);assertTrue(neck>=48,"its neck under its chin: "+neck);
        assertEquals(1.95,top/16*StoneFreeRenderer.SCALE,.01,"as tall as the others");
        // each row from the jaw to the crown: as broad before as at its sides, its corner square
        for(int row=100;row<125;row++){
            float across=0,front=0,out=0;
            for(var t:b.texels())if(b.carrier(t.quad()).equals("head")&&(int)Math.floor(t.y()*4)==row){
                if(t.axis()==2&&t.sign()<0&&t.z()<-2.7f)across=Math.max(across,Math.abs(t.x()));
                if(t.axis()==0&&Math.abs(t.x())>2.9f&&Math.abs(t.x())<3.3f){front=Math.min(front,t.z());out=Math.max(out,Math.abs(t.x()));}
            }
            assertTrue(across>2.8f&&out>2.9f&&front<-2.6f,"its corner is square at "+row/4f+": its front "+across+" out, its side "+out+", to "+front);
        }
    }
    /**
     * Its face, as the user picked it (2.231.0, "새 시안대로"): two silver bars a side down its brow, dark ribs lying lower
     * between them, and down its cheeks again under its goggles; between the bars its blue cap, studded. Its goggles are square:
     * two broad green lenses, each in a frame of navy that stands out of its face; they shine by themselves in the dark
     * (GoldExperienceMesh.quadShines), nothing else of it does. The same on either side.
     */
    @Test void itsSquareGogglesShineGreenBetweenItsSilverBars(){
        var b=body();var front=b.front("head","eyes");
        int[] lens=new int[2],frame=new int[2],brow=new int[2],cheek=new int[2],ribs=new int[2],mouth=new int[2];float low=99,high=0,near=99,far=0;
        for(var t:front.values()){
            int s=t.x()<0?0:1;float x=Math.abs(t.x()),y=t.y();boolean eye=b.carrier(t.quad()).equals("eyes");int c=t.rgb();
            assertEquals(eye,b.m.quadShines[t.quad()],"its lenses shine, nothing else of it");
            if(eye){
                lens[s]++;assertTrue(green(c),"a green lens: "+Integer.toHexString(c));
                low=Math.min(low,y);high=Math.max(high,y);near=Math.min(near,x);far=Math.max(far,x);
            }
            else assertFalse(green(c),"no green on its face but its lenses: "+t.x()+", "+y);
            if(!eye&&y>27.4f&&y<29.3f&&SculptedBody.sum(c)<160){frame[s]++;assertTrue(t.z()<-3.2f,"its goggles stand out of its face: "+t.x()+", "+y+" at "+t.z());}
            boolean bar=x>1.25f&&x<1.75f||x>2.5f&&x<3;
            if(y>29.25f&&x<3){
                assertEquals(x>1.25f,grey(c),"steel on either side of its brow, its blue cap between: "+t.x()+", "+y);
                if(bar&&SculptedBody.sum(c)>400){brow[s]++;assertTrue(t.z()<-3.2f,"its bars stand out");}
                if(x>1.75f&&x<2.5f){ribs[s]++;assertTrue(t.z()>-2.8f&&SculptedBody.sum(c)<350,"dark ribs lie lower between them");}
            }
            if(y<27.4f&&x<3&&grey(c)){cheek[s]++;assertTrue(x>1.75f&&x<2.25f||x>2.5f,"a bar down its cheek: "+t.x()+", "+y);}
            if(y>26.1f&&y<26.4f&&x<1.1f&&SculptedBody.sum(c)<110)mouth[s]++;
        }
        for(int s=0;s<2;s++){
            assertEquals(39,lens[s],side(s)+"lens");assertTrue(frame[s]>=30,side(s)+"side of its frame: "+frame[s]);
            assertTrue(brow[s]>=30,side(s)+"bars over its brow: "+brow[s]);assertTrue(ribs[s]>=22,side(s)+"ribs between them: "+ribs[s]);
            assertTrue(cheek[s]>=26,side(s)+"bars down its cheek: "+cheek[s]);assertEquals(4,mouth[s],side(s)+"half of its mouth");
        }
        assertTrue(high-low<1.3f&&low>27.7f&&high<29,"its lenses from "+low+" to "+high);
        assertTrue(near>.7f&&near<1&&far>2.5f&&far<2.8f,"broad and square: from "+near+" out to "+far);
        b.onlyItsEyesShine(c->g(c)>=r(c)&&g(c)>=b(c));
    }
    /**
     * It wears what the original does: teal, set with small studs; silver bars on its head, before and behind; stones for
     * shoulders; ribbed grey flesh bare in its open collar, all round its waist, at its elbows, in ovals on its calves and its
     * shoulder blades; a plate on either knee; ribbed ends to its fists with four gold studs over them on the backs of its
     * hands; the ends of its legs steel grey.
     */
    @Test void itWearsWhatTheOriginalDoes(){
        var b=body();int[][] n=new int[14][2];
        for(var t:b.texels()){
            if(cut(t.quad()))continue;
            int s=t.x()<0?0:1,c=t.rgb();float x=Math.abs(t.x()),y=t.y();String at=b.carrier(t.quad());
            boolean arm=at.endsWith("arm"),leg=at.endsWith("_leg")||at.endsWith("_shin"),trunk=at.equals("waist")||at.equals("chest")||at.equals("body");
            if(at.endsWith("_arm")&&y>20.9f&&grey(c))n[0][s]++;
            if(arm&&y>15&&y<19.9f&&grey(c))n[1][s]++;
            if(leg&&y>2.2f&&y<6.6f&&grey(c)){n[2][s]++;assertTrue(x>2.8f,"on the outside of its calf: "+x);}
            if(at.equals("chest")&&t.axis()==2&&t.sign()>0&&y>18.8f&&y<23&&grey(c))n[3][s]++;
            if((at.equals("chest")||at.equals("neck"))&&t.axis()==2&&t.sign()<0&&y>21.7f&&grey(c))n[4][s]++;
            if(at.endsWith("_hand")&&gold(c)){n[5][s]++;assertTrue(x>6.9f,"on the backs of its hands");}
            if(at.endsWith("_hand")&&y<13.26f&&grey(c))n[6][s]++;
            if(leg&&t.axis()==2&&t.sign()<0&&y>4.9f&&y<8.3f&&t.z()<-2.2f&&blue(c))n[7][s]++;
            if(trunk&&y>13&&y<18.8f&&grey(c)){n[8][s]++;assertTrue(x>1.6f,"at its sides, the plate of its belly between: "+x);}
            if(at.endsWith("_shin")&&y<2.1f&&grey(c))n[9][s]++;
            if(at.equals("head")&&t.axis()==2&&t.sign()>0&&grey(c)){n[10][s]++;assertTrue(x>1.25f&&x<3,"its bars go on down behind: "+x);}
            if(trunk&&white(c))n[11][s]++;
            if((arm||leg)&&white(c))n[12][s]++;
            if(at.equals("head")&&white(c))n[13][s]++;
        }
        String[] what={"shoulder's stones","elbow's ribs","calf's oval","shoulder blade's oval","open collar","hand's gold studs","fist's ribbed end","knee's plate","waist's ribs","leg's end","bars behind","studs and light on its trunk","studs on its limbs","studs on its head"};
        int[] least={1150,340,66,145,46,40,400,80,460,520,84,60,42,20};
        for(int i=0;i<what.length;i++)for(int s=0;s<2;s++)assertTrue(n[i][s]>least[i],side(s)+what[i]+": "+n[i][s]);
    }
    /**
     * Its blue is a deep teal, not plain tights' (the user, of its first cut's: "온통 파란 몸"): seven tenths of it, a fifth of
     * that down to navy, no one tone of it over a quarter of it; beside it a quarter of it grey steel, seen from ahead too.
     */
    @Test void itsTealIsDeepBesideItsBareSteel(){
        var b=body();var tones=new HashMap<Integer,Integer>();int all=0,blue=0,navy=0,grey=0,ahead=0,steel=0;
        for(var t:b.texels()){
            if(cut(t.quad()))continue;
            all++;int c=t.rgb();if(grey(c))grey++;
            if(t.axis()==2&&t.sign()<0){ahead++;if(grey(c))steel++;}
            if(blue(c)){blue++;if(SculptedBody.sum(c)<290)navy++;tones.merge(c,1,Integer::sum);}
        }
        int most=java.util.Collections.max(tones.values());
        assertTrue(blue>.66f*all&&blue<.74f*all,"blue: "+blue+" of "+all);assertTrue(grey>.26f*all,"grey: "+grey+" of "+all);
        assertTrue(steel>.24f*ahead,"grey seen from ahead: "+steel+" of "+ahead);
        assertTrue(navy>.2f*blue,"navy: "+navy+" of its blue's "+blue);assertTrue(most<.25f*all,"one blue over "+most+" of "+all);
    }
    /**
     * Its breastplate is one smooth plate, in one with no parting and no line on it, and ends in one dark edge (user request:
     * "골익하고 스톤프리만 이상하네", of the arches that lay over each other under its first cut's: "가슴 밑의 겹친 줄"): under it,
     * down the middle of its belly, there is that one line and no other.
     */
    @Test void itsBreastplateEndsInOneEdge(){
        var front=body().front("chest","waist","body");
        for(int x=-13;x<13;x++)for(int y=76;y<86;y++){
            var t=front.get(SculptedBody.cell(x,y));assertNotNull(t,"its breast at "+x/4f+", "+y/4f);
            assertTrue(SculptedBody.sum(t.rgb())>290,"one smooth plate: "+x/4f+", "+y/4f+" "+Integer.toHexString(t.rgb()));
        }
        for(int x=-4;x<4;x++){
            int lines=0,seen=0;boolean dark=false;
            for(int y=82;y>=56;y--){
                var t=front.get(SculptedBody.cell(x,y));if(t==null)continue;
                seen++;boolean is=SculptedBody.sum(t.rgb())<150;if(is&&!dark)lines++;dark=is;
            }
            assertEquals(27,seen,"its front at "+x/4f);assertEquals(1,lines,"dark lines under its breastplate at "+x/4f);
        }
    }
    @Test void itsLightIsPaintedAndItsStepsAreNotStriped(){body().lightIsPaintedAndStepsAreNotStriped(60);}
    @Test void itGoesWhereItsBonesTakeIt(){body().goesWhereItsBonesTakeIt();}
    /** No fingers and no shoes: its arms and its legs end in plain blocks. */
    @Test void itsArmsAndLegsEndInPlainBlocks(){
        body().endsInAPlainBlock(false,5.5f,12,13,12,14,0);
        body().endsInAPlainBlock(true,2,0,1,12,14,0);
    }
    /**
     * A slender fighter: its stones the broadest of it, fifteen and a half units across (King Crimson sixteen, the other three
     * over nineteen); drawn in to its waist; its arms three units across, its thighs under four.
     */
    @Test void itIsSlenderAndDrawnInToItsWaist(){
        var b=body();
        float head=2*b.reach(29,31,0,"head"),arms=2*b.reach(13,20,0,"right_arm","left_arm","right_forearm","left_forearm","right_hand","left_hand"),pads=2*b.reach(21,24.3f,0,"right_arm","left_arm"),
            chest=2*b.reach(19.5f,22,0,"chest"),waist=2*b.reach(15,16.5f,0,"waist","body"),hips=2*b.reach(10.5f,12.5f,0,"body","right_leg","left_leg");
        assertEquals(6,head-.5f,.03,"its head, a stud either side of it");assertEquals(15.5,pads,.05);assertTrue(arms<=14.6f,"its arms "+arms);
        assertEquals(8.5,chest,.05);assertTrue(waist<=.78f*chest&&waist>=5.5f,"its waist "+waist+", its chest "+chest);assertTrue(hips<=8.6f,"its hips "+hips);
        for(int s=0;s<2;s++){
            float in=99,out=0,near=99,far=0;
            for(var t:b.texels()){
                if((t.x()<0?0:1)!=s||t.axis()!=0||cut(t.quad()))continue;
                String at=b.carrier(t.quad());float x=Math.abs(t.x());
                if(at.endsWith("_arm")&&t.y()>18.4f&&t.y()<20){in=Math.min(in,x);out=Math.max(out,x);}
                if(at.endsWith("_leg")&&t.y()>8.5f&&t.y()<10){near=Math.min(near,x);far=Math.max(far,x);}
            }
            assertTrue(out-in>=2.5f&&out-in<=3.05f,side(s)+"arm "+(out-in)+" across");assertTrue(far-near>=3.2f&&far-near<=3.8f,side(s)+"thigh "+(far-near)+" across");
        }
    }
    /** A bent elbow or knee bends round: every vertex of the limb keeps its distance from the joint, so nothing folds in at the crook or opens a gap at the point. */
    @Test void itsJointsBendRoundWithoutFoldingIn(){
        // the elbow and the knee where GeckoLib bakes them (blocks, x mirrored)
        bend(new String[]{"left_forearm","left_hand","left_lower_cut"},-5.5f/16,18/16f,0,"left_arm","left_forearm","left_hand");
        bend(new String[]{"right_shin"},1.825f/16f,6.0894f/16f,0,"right_leg","right_shin");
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
     * Its strong punch runs its forearm out on a thread (user request: "스톤프리가 팔 중간이 실로 변하고 늘려서 주먹이 적을
     * 맞추는거야"): its right arm, one skin over its elbow, comes in two there. Wholly parted, what is over the cut goes with
     * its upper arm alone and what is under it with its forearm (its hand by itself, as ever), so that no face is drawn out
     * into the gap however far the forearm has gone; and with the arm whole again every share is what it was.
     */
    @Test void itsArmComesInTwoAtItsElbowAndIsWholeAgain(){
        var b=body();var m=b.m;float[] whole=m.weight.clone();
        int arm=m.bone("right_arm"),forearm=m.bone("right_forearm"),hand=m.bone("right_hand");float cut=18/16f,run=5;
        var poses=b.still();for(int i:new int[]{forearm,hand,m.bone("right_lower_cut")})poses[i].translate(0,-run,0);
        try{
            m.part(GoldExperienceMesh.RIGHT_ARM,1);m.skin(poses,b.normals(),b.seen());
            int over=0,under=0;
            for(int q=0;q<m.quads();q++){
                if(m.quadPart[q]!=GoldExperienceMesh.RIGHT_ARM)continue;
                float mid=0;for(int c=0;c<4;c++)mid+=m.pos[m.quad[q*4+c]*3+1]/4;
                boolean above=m.quadCut[q]==0?mid>cut:m.quadCut[q]==GoldExperienceMesh.UPPER_END;
                for(int c=0;c<4;c++){int v=m.quad[q*4+c];assertEquals(m.pos[v*3+1]-(above?0:run),m.y(v),1e-4,"a corner "+(m.pos[v*3+1]-cut)*16+" units over the cut");}
                if(above)over++;else under++;
            }
            assertTrue(over>220&&under>220,over+" faces over its cut, "+under+" under it");
            // half way, both sides are half way to where they go; its other arm is as it was
            m.part(GoldExperienceMesh.RIGHT_ARM,.5f);int moved=0;
            for(int v=0;v<m.vertices();v++){
                float sum=0;for(int k=0;k<4;k++)sum+=m.bone[v*4+k]<0?0:m.weight[v*4+k];assertEquals(1,sum,1e-4,"vertex "+v);
                for(int k=0;k<4;k++)if(m.weight[v*4+k]!=whole[v*4+k]){assertTrue(m.bone[v*4+k]==arm||m.bone[v*4+k]==forearm);moved++;}
            }
            assertTrue(moved>200,moved+" shares moved");
        }finally{m.part(GoldExperienceMesh.RIGHT_ARM,0);}
        assertArrayEquals(whole,m.weight,1e-7f,"whole again");
    }
    /**
     * Either end of a parted arm is closed, with wound thread as its flesh is: a flat face the arm's own size across the cut,
     * looking out of the gap; drawn only when the arm is parted, never on a whole arm or an afterimage. The forearm run out
     * fades from its aura's mask by itself.
     */
    @Test void itsPartedArmIsClosedAtBothEnds(){
        var b=body();var m=b.m;m.skin(b.still(),b.normals(),b.seen());
        int[] caps=new int[3];float[][] box=new float[3][];
        for(int q=0;q<m.quads();q++){
            int k=m.quadCut[q];if(k==0)continue;
            String by=b.carrier(q);assertEquals(by.contains("_upper_")?GoldExperienceMesh.UPPER_END:GoldExperienceMesh.LOWER_TOP,k,by);
            assertEquals(by.startsWith("right")?GoldExperienceMesh.RIGHT_ARM:GoldExperienceMesh.LEFT_ARM,m.quadPart[q],by);assertEquals(k==GoldExperienceMesh.UPPER_END,m.quadUpper[q],by);
            assertEquals(1,b.axis(q));assertEquals(k==GoldExperienceMesh.LOWER_TOP,b.up(q),"the forearm's looks up, the upper arm's down");
            caps[k]++;if(!by.startsWith("right"))continue;
            if(box[k]==null)box[k]=new float[]{99,-99,99,-99};
            for(int c=0;c<4;c++){int v=m.quad[q*4+c];assertEquals(18,b.gy(v),.03,"at its elbow");box[k][0]=Math.min(box[k][0],-b.gx(v));box[k][1]=Math.max(box[k][1],-b.gx(v));box[k][2]=Math.min(box[k][2],b.gz(v));box[k][3]=Math.max(box[k][3],b.gz(v));}
        }
        for(int k:new int[]{GoldExperienceMesh.UPPER_END,GoldExperienceMesh.LOWER_TOP}){
            assertTrue(caps[k]>=2,"closed on both arms: "+caps[k]);
            assertEquals(5.5,(box[k][0]+box[k][1])/2,.15,"about its arm's middle");assertEquals(0,(box[k][2]+box[k][3])/2,.15);
            assertTrue(box[k][1]-box[k][0]>=2.7f&&box[k][1]-box[k][0]<=3.3f&&box[k][3]-box[k][2]>=2.7f&&box[k][3]-box[k][2]<=3.3f,"as broad as its arm there: "+java.util.Arrays.toString(box[k]));
        }
        int closed=0,right=0,fore=0,hands=0,both=0;
        for(int q=0;q<m.quads();q++){
            boolean cap=m.quadCut[q]!=0,r=m.quadPart[q]==GoldExperienceMesh.RIGHT_ARM;
            if(cap)closed++;if(cap&&r)right++;
            if(!cap&&r&&!m.quadUpper[q])fore++;
            if(!m.quadUpper[q]&&m.quadPart[q]!=GoldExperienceMesh.BODY)hands++;
            if(cap&&r&&!m.quadUpper[q])both++;
        }
        assertEquals((m.quads()-closed)*4,drawn(false,false,false,GoldExperienceMesh.WHOLE),"whole: none of what closes it");
        assertEquals((m.quads()-closed+right)*4,drawn(false,false,false,1),"parted: both ends of its right arm closed");
        assertEquals((m.quads()-closed+right-both-fore)*4,drawn(false,false,false,0),"its forearm out of its aura: its upper arm alone, closed");
        assertEquals(hands*4,drawn(true,true,false,GoldExperienceMesh.WHOLE),"its forearms alone, closed at their elbows");
        var added=new SculptedBody.Drawn();m.drawAdded(added,0,0,1,1,1,true,true,1,1);
        assertTrue(added.vertices()<hands*4,"an afterimage of them is not");
    }
    private static int drawn(boolean armsOnly,boolean forearms,boolean armless,float fore){
        var out=new SculptedBody.Drawn();body().m.draw(out,0,0,1,1,1,1,armsOnly,forearms,armless,fore,1,1,null);return out.vertices();
    }
    /** An afterimage of the rush's arms draws its arms alone, with the stones on its shoulders, each as solid as its look shows it; its beatdown's body without its arms is all the rest. */
    @Test void itsArmsAndTheRestOfItAreDrawnApart(){
        var b=body();var m=b.m;m.skin(b.still(),b.normals(),b.seen());
        int all=drawn(false,false,false,GoldExperienceMesh.WHOLE),arms=drawn(true,false,false,GoldExperienceMesh.WHOLE),rest=drawn(false,false,true,GoldExperienceMesh.WHOLE);
        assertEquals(all,arms+rest,"its arms and the rest of it are all of it");
        assertTrue(arms>all/10&&arms<all*.6,"the arms: "+arms+" of "+all);
        var left=new SculptedBody.Drawn();m.draw(left,0,0,1,1,1,1,true,1,0);
        assertEquals(arms,2*left.vertices(),"the left arm is half of them");
        for(String side:new String[]{"right","left"})for(String bone:new String[]{"_arm","_forearm","_hand","_upper_cut","_lower_cut"})
            assertEquals(side.equals("left")?GoldExperienceMesh.LEFT_ARM:GoldExperienceMesh.RIGHT_ARM,GoldExperienceMesh.arm(side+bone),side+bone);
    }
    /** What parts and closes an arm is Stone Free's: the other stands' bodies have none of it, and are drawn as they were. */
    @Test void theOthersArmsDoNotPart(){
        for(var m:new GoldExperienceMesh[]{GoldExperienceMesh.get(DiamondSkin.ORIGINAL),GoldExperienceMesh.get(GoldSkin.ORIGINAL),GoldExperienceMesh.get(StarPlatinumSkin.ORIGINAL)}){
            for(byte cut:m.quadCut)assertEquals(0,cut);
            float[] was=m.weight.clone();m.part(GoldExperienceMesh.RIGHT_ARM,1);m.part(GoldExperienceMesh.LEFT_ARM,1);
            assertArrayEquals(was,m.weight,0,"nothing to part");m.part(GoldExperienceMesh.RIGHT_ARM,0);m.part(GoldExperienceMesh.LEFT_ARM,0);
        }
    }
}
