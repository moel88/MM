package dev.sangwoo.celestialfall.client.stand;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.util.math.MathHelper;
import org.junit.jupiter.api.Test;

/**
 * Stone Free's H, the Möbius strip (2.210.0; its numbers are StoneFreeRulesTest's): the shape of its two figure eights
 * (closed, even along their length, the holes inside their loops), its ribbon across (meeting itself half turned) and
 * the light going round in it; (2.211.0) a blow letting it go at once, and its sounds.
 */
class StoneMobiusTest {
    @Test void eightsAreClosedAndEvenAlong(){
        float[] a=new float[4],b=new float[4];
        for(var e:StoneEight.EIGHTS){
            StoneEight.at(e,0,1,a);StoneEight.at(e,MathHelper.TAU,1,b);
            assertEquals(a[0],b[0],1e-5);assertEquals(a[1],b[1],1e-5);
            float lap=e.lap(),step=1e-3f;
            for(int i=0;i<1000;i++){
                float s=i*step;
                StoneEight.at(e,StoneEight.v(e,s),1,a);StoneEight.at(e,StoneEight.v(e,s+step),1,b);
                float d=(float)Math.hypot(b[0]-a[0],b[1]-a[1]);
                assertEquals(lap*step,d,lap*step*.05,"as far along it as its length at "+s);
                assertEquals(1,Math.hypot(a[2],a[3]),1e-4,"its way, of unit length");
                assertTrue((a[2]*(b[0]-a[0])+a[3]*(b[1]-a[1]))/d>.99,"its way the way it goes at "+s);
            }
        }
    }

    @Test void alongAndBack(){
        for(var e:StoneEight.EIGHTS)for(float v=-7;v<14;v+=.137f)assertEquals(v,StoneEight.v(e,StoneEight.along(e,v)),2e-3,"v "+v);
        float[] a=new float[4],b=new float[4];
        for(var e:StoneEight.EIGHTS){
            // it goes through its crossing twice, the two passes across each other
            StoneEight.at(e,StoneEight.CROSS,1,a);StoneEight.at(e,StoneEight.CROSS2,1,b);
            assertEquals(e.r(),a[0],1e-5);assertEquals(e.h(),a[1],1e-5);
            assertEquals(a[0],b[0],1e-5);assertEquals(a[1],b[1],1e-5);
            assertTrue(Math.abs(a[2]*b[3]-a[3]*b[2])>.8f);
            // half turned once round, standing out over the other pass only at the first crossing
            assertEquals(MathHelper.PI,StoneEight.twist(StoneEight.CROSS+MathHelper.PI)-StoneEight.twist(StoneEight.CROSS-MathHelper.PI),1e-4);
            assertTrue(StoneEight.over(StoneEight.CROSS)>.03f&&StoneEight.over(StoneEight.CROSS2)<1e-3f);
        }
    }

    @Test void holesFillTheirLoops(){
        float[] h=new float[3],p=new float[4];
        for(int n=0;n<StoneEight.HOLES;n++){
            StoneEight.hole(n,1,h);
            var e=n<2?StoneEight.BIG:StoneEight.SMALL;
            float R=n%2==0?e.upper():e.lower();
            // nothing of the eight crosses into its loop's hole: its loop runs round it, the band's inner edge over its edge
            for(int i=0;i<500;i++){
                StoneEight.at(e,StoneEight.v(e,i/500f),1,p);
                assertTrue(Math.hypot(p[0]-h[0],p[1]-h[1])>=R-1e-4,"into hole "+n+" at "+i/500f);
            }
            assertTrue(h[2]>R-e.band()*.5f&&h[2]<R-e.band()*.4f,"its edge under the band: "+h[2]);
        }
    }

    @Test void ribbonMeetsItselfHalfTurned(){
        for(int around:new int[]{StoneMobiusFeature.AROUND,StoneMobiusFeature.AROUND_SMALL}){
            assertEquals(0,around%4,"a point on each edge and each face's middle");
            float[] q=StoneMobiusFeature.section(around),round=new float[around+1];
            for(int i=0;i<4;i++)assertEquals(q[i],q[4*around+i],1e-6,"round to the first again");
            for(int j=0;j<=around;j++){
                // on its squared oval
                assertEquals(1,Math.pow(Math.abs(q[4*j]),StoneMobiusFeature.SQUARE)+Math.pow(Math.abs(q[4*j+1]),StoneMobiusFeature.SQUARE),1e-4);
                // its normal out of it
                assertTrue(q[4*j]*q[4*j+2]+q[4*j+1]*q[4*j+3]>0);
            }
            // half round it is its other edge: what lies at one edge comes to the other once round
            for(int j=0;j<=around/2;j++){
                assertEquals(-q[4*j],q[4*(j+around/2)],1e-5);assertEquals(-q[4*j+1],q[4*(j+around/2)+1],1e-5);
            }
            StoneMobiusFeature.rounds(q,around,.025f,.008f,round);
            assertEquals(0,round[0]);assertEquals(1,round[around]);
            for(int j=1;j<=around;j++)assertTrue(round[j]>round[j-1]);
            for(int j=0;j<=around/2;j++)assertEquals(round[j]+.5f,round[j+around/2],1e-4,"half round at "+j);
        }
        assertEquals(0,StoneMobiusFeature.FIBERS%2,"its threads meet themselves");
        assertEquals(0,StoneMobiusFeature.FIBERS_SMALL%2);
        assertTrue(StoneMobiusFeature.FIBERS<64&&StoneMobiusFeature.FIBERS_SMALL<64,"they fit their bits");
    }

    @Test void packetsGoRound(){
        for(var e:StoneEight.EIGHTS){
            int n=e==StoneEight.BIG?StoneMobius.PACKETS:StoneMobius.PACKETS_SMALL;
            float round=.37f;
            // a bright head evenly round it for each
            for(int k=0;k<n;k++)assertEquals(1,StoneMobius.packet(e,round+k/(float)n,round),.02f);
            // its tail behind it, fading; dark ahead of it
            float tail=StoneMobius.packet(e,round-.04f/n,round),far=StoneMobius.packet(e,round-.3f/n,round);
            assertTrue(tail>.6f&&far<tail&&far>.15f,"its tail: "+tail+", "+far);
            assertTrue(StoneMobius.packet(e,round+.1f/n,round)<.06f,"dark ahead of it");
            // the same once round (it meets itself), and on round as it goes (no jump from frame to frame)
            for(int i=0;i<100;i++){float s=i/100f;assertEquals(StoneMobius.packet(e,s,round),StoneMobius.packet(e,s+1,round),1e-4);}
            float last=StoneMobius.packet(e,.5f,0);
            for(int i=1;i<=10000;i++){
                float now=StoneMobius.packet(e,.5f,i*2e-4f);
                assertTrue(Math.abs(now-last)<.05f,"a jump at "+i*2e-4f);
                assertTrue(now>=0&&now<=1.2f);
                last=now;
            }
        }
    }

    /**
     * (2.211.0, "한 번이라도 맞는 순간 뫼비우스의 띠가 방출되서 ... 즉시 끝나고", "바로 방출") A blow that slides along it lets it
     * go there and then: flung out from as it was (no jump as it goes), giving back 30 and the blow's harm, gone in
     * FLUNG. Its time run out with no blow, it winds back, giving nothing. Never drawn tight before.
     */
    @Test void aBlowLetsItGoAtOnce()throws Exception{
        long was=StandRush.ticks;
        try{
            assertEquals(10,StoneMobius.LENGTH,1e-6,"10 seconds");
            StandRush.ticks=1000;
            var s=new StoneMobius.Strip(500,0,1000,7);
            StandRush.ticks=1000+60;
            float t=s.age(0);
            assertEquals(3,t,1e-6);
            assertTrue(s.on());assertFalse(s.gives(),"worn, no blow yet");
            float size=s.size(t),band=s.band(t),shown=s.shown(t);
            // the blow, and (as the client hears it) the strip let go on the same moment
            s.slides.add(new StoneMobius.Slide(t,90,.6f,6,-1,1,0));s.taken=6;s.ended=t;
            assertFalse(s.on());assertTrue(s.gives());
            assertEquals(36,s.back(),1e-6,"30 and the blow's 6");
            assertEquals(size,s.size(t),1e-5,"flung out from as it was");
            assertEquals(band,s.band(t),1e-5);assertEquals(shown,s.shown(t),1e-5);
            // flung out bigger and bigger, and gone
            float last=s.size(t);
            for(int f=1;f<=12;f++){float u=t+f/60f,k=s.size(u);assertTrue(k>last,"flung out at "+f);last=k;}
            assertEquals(0,s.shown(t+StoneMobius.FLUNG),1e-4);
            assertFalse(s.shows(t+StoneMobius.FLUNG+.1f));
            assertEquals(0,s.wound(t+.2f),0,"not wound back");
            // its time run out with no blow: wound back, nothing given
            var q=new StoneMobius.Strip(600,0,1000,9);
            q.ended=StoneMobius.LENGTH;
            assertFalse(q.gives());
            assertEquals(1,q.wound(StoneMobius.LENGTH+StoneMobius.WIND),1e-4);
            assertEquals(0,q.flung(StoneMobius.LENGTH+.1f),0);
            // never drawn tight as its time runs out (2.210.0's tightening is gone with its waiting)
            String own=Files.readString(Path.of("src/main/java/dev/sangwoo/celestialfall/client/stand/StoneMobius.java"));
            assertFalse(own.contains("TIGHT")||own.contains("tight("),"no drawing tight");
            // as the server's word of the blow comes, the strip ends there and then (its giving back comes that same tick)
            assertTrue(own.contains("if(s.on())s.ended=t;"));
        }finally{StandRush.ticks=was;}
    }

    /**
     * (2.211.0, "이 효과음은 방출할때", "이 효과음은 뫼비우스의 띠가 순환하는 소리 가까이 화면을 뫼비우스의 띠 쪽으로 대야 들림", "이
     * 소리는 뫼비우스띠의 공격이 막히는 소리") Its sounds are the three the user sent, cut out of their recordings by its tool and
     * changed in nothing but their loudness, written down in the sources, each on its own moment; the going round heard
     * only with the camera near the strip.
     */
    @Test void itsSoundsAreTheOnesTheUserSentEachOnItsMoment()throws Exception{
        String own=Files.readString(Path.of("src/main/java/dev/sangwoo/celestialfall/client/stand/StoneMobius.java"));
        String json=Files.readString(Path.of("src/main/resources/assets/celestialfall/sounds.json"));
        String tool=Files.readString(Path.of("tools/stand/cut_stone_h_sounds.py")),sources=Files.readString(Path.of("third_party/stone-free-h-sounds/SOURCES.md"));
        var files=java.util.Map.of(StoneMobiusSounds.RELEASE,1.286f,StoneMobiusSounds.CIRCULATE,8.609f,StoneMobiusSounds.BLOCK,2.142f);
        for(var e:files.entrySet()){
            String n=e.getKey();
            assertTrue(n.startsWith("stone_free_mobius_"),n);
            assertTrue(json.contains("\""+n+"\"")&&json.contains("\"celestialfall:"+n+"\""),n+" in sounds.json");
            assertTrue(tool.contains("'"+n+"'"),n+" is cut by the tool");assertTrue(sources.contains("`"+n+"`"),n+"'s recording is written down");
            byte[] b=Files.readAllBytes(Path.of("src/main/resources/assets/celestialfall/sounds/"+n+".ogg"));
            assertEquals(e.getValue(),GoldSoundsTest.seconds(b),.02f,n);
            // both its channels kept (averaged, the going round would lose its bass), 48 kHz
            int id=GoldSoundsTest.header(b);
            assertEquals(2,b[id+11],n+" has two channels");
            assertEquals(48000,(b[id+12]&255)|(b[id+13]&255)<<8|(b[id+14]&255)<<16|(b[id+15]&255)<<24,n);
        }
        try(var all=Files.list(Path.of("src/main/resources/assets/celestialfall/sounds"))){
            assertEquals(java.util.Set.of(StoneMobiusSounds.RELEASE+".ogg",StoneMobiusSounds.CIRCULATE+".ogg",StoneMobiusSounds.BLOCK+".ogg"),
                all.map(f->f.getFileName().toString()).filter(n->n.startsWith("stone_free_mobius_")).collect(java.util.stream.Collectors.toSet()));
        }
        assertEquals(StoneMobiusSounds.CIRCULATE_LENGTH,files.get(StoneMobiusSounds.CIRCULATE),.01f,"begun again as its file runs out");
        // each is a stretch of the user's recording: no tone or noise is made, and none is mixed with another
        assertFalse(tool.contains("np.sin(")||tool.contains("np.random")||tool.contains("chirp("),"no tone or noise is made");
        assertTrue(sources.contains("screen recording"),"how they came");
        // the blow stopped: as the server's word of it comes; the release: as its word that the strip was let go comes
        int slid=own.indexOf("case StoneFreeMobius.SLID->{"),undone=own.indexOf("case StoneFreeMobius.UNDONE->{");
        assertTrue(own.indexOf("StoneMobiusSounds.block(mc,")>slid&&own.indexOf("StoneMobiusSounds.block(mc,")<undone);
        assertTrue(own.indexOf("if(what==StoneFreeMobius.LET_GO&&d>0){")>undone&&own.indexOf("StoneMobiusSounds.release(mc,")>own.indexOf("if(what==StoneFreeMobius.LET_GO&&d>0){"));
        assertEquals(1,own.split("StoneMobiusSounds\\.block\\(",-1).length-1);assertEquals(1,own.split("StoneMobiusSounds\\.release\\(",-1).length-1);
        // the release begins at its burst ("터지는 곳부터"): its loudest within a few hundredths of its start
        assertTrue(tool.contains("FROM = {'stone_free_mobius_release': BURST}"));
        // the going round: heard near the strip only (the game's camera, as it stands, is past it)
        assertEquals(1,StoneMobiusSounds.near(0),1e-9);assertEquals(1,StoneMobiusSounds.near(StoneMobiusSounds.NEAR),1e-9);
        assertEquals(0,StoneMobiusSounds.near(StoneMobiusSounds.FAR),1e-9);
        assertEquals(0,StoneMobiusSounds.near(dev.sangwoo.celestialfall.combat.OrbitCameraState.DEFAULT_DISTANCE),1e-9,"not from where the camera stands");
        double last=1;for(double d=0;d<4;d+=.01){double v=StoneMobiusSounds.near(d);assertTrue(v<=last+1e-12&&v>=0&&v<=1);last=v;}
        assertTrue(StoneMobiusSounds.OVERLAP>0&&StoneMobiusSounds.OVERLAP<1);
        for(float v:new float[]{StoneMobiusSounds.RELEASE_VOLUME,StoneMobiusSounds.BLOCK_VOLUME,StoneMobiusSounds.CIRCULATE_VOLUME})assertTrue(v>.3f&&v<=1,"heard: "+v);
    }
}
