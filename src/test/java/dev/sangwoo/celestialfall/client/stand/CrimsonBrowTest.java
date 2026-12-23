package dev.sangwoo.celestialfall.client.stand;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** The Epitaph on its user's brow (2.239.0, CrimsonBrow) is the one on King Crimson's own, block for block, and lies between their hair's edge and their eyes. */
class CrimsonBrowTest {
    @Test void itIsKingCrimsonsOwn()throws IOException{
        String tool=Files.readString(Path.of("tools/stand/sculpt_king_crimson.py"));
        String art=tool.substring(tool.indexOf("FACE_ART = \"\"\"")+14);art=art.substring(0,art.indexOf("\"\"\"")).strip();
        var rows=art.split("\n");
        for(int i=0;i<CrimsonBrow.FACE.length;i++){
            var row=rows[i+1].trim().split("\\s+");String drawn="";
            for(int c=0;c<row[0].length()&&row[0].charAt(c)=='P';c++)drawn+=row[2].charAt(c);
            assertEquals(drawn,CrimsonBrow.FACE[i],"row "+(i+1)+" of FACE_ART");
        }
        assertTrue(!rows[CrimsonBrow.FACE.length+1].startsWith("P"),"and there is no more of its face");
    }
    @Test void itCoversNeitherTheirEyesNorStandsOverTheirHead(){
        // a skin's face is 8 pixels high, its eyes in the fifth row down: a quarter of a pixel a block
        assertTrue(CrimsonBrow.ROWS*.25<=4);assertTrue(CrimsonBrow.COLUMNS*.25<4);
        for(int row=0;row<CrimsonBrow.ROWS;row++){
            boolean any=false;for(int col=0;col<CrimsonBrow.COLUMNS;col++)any|=CrimsonBrow.at(row,col)!=0;
            assertTrue(any,"row "+row);
        }
        // its frame goes all the way round it
        for(int row=1;row<=CrimsonBrow.FACE.length;row++)assertEquals('F',CrimsonBrow.at(row,CrimsonBrow.FACE[row-1].length()));
        for(int col=0;col<3;col++){assertEquals('F',CrimsonBrow.at(0,col));}
        assertEquals('F',CrimsonBrow.at(CrimsonBrow.ROWS-1,0));assertEquals(0,CrimsonBrow.at(CrimsonBrow.ROWS,0));
    }
    @Test void itsEyesOpenLast(){assertTrue(CrimsonBrow.EYES+CrimsonBrow.EACH>CrimsonBrow.OUT&&CrimsonBrow.EYES<.6f&&CrimsonBrow.GONE<CrimsonEpitaph.GOES);}
}
