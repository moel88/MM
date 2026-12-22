package dev.sangwoo.celestialfall.stand;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Stand skins (2.156.0, user request: "보탠드에 스탠드 스킨 기능을 추가하자 저 고퀄리티 골익을 스킨으로 하고 우리가
 * 만들었던 원본 골익이 원본으로 스킨 기능은 현재까지는 명령어로만 적용가능하게"; asked and answered: an operator applies
 * them, the skin is called "고퀄리티" (hq), and a stand lost takes its skin with it). A stand is drawn in its own look,
 * the original, unless its user has one of its skins. Gold Experience's: the model the user sent (its body from 2.155.0 to
 * 2.155.1) and, since 2.162.0 (user request: "골익 모델을 바꿔야할듯 이걸로 하되 퀄리티를 엄청
 * 올리자"; asked and answered: "교체하고 지금 원본은 스킨으로"), the box-built figure that was its own look until then,
 * "클래식" (classic): its own look became the body built from the skin the user sent. Star Platinum has one: from 2.164.0
 * to 2.165.0 "픽셀" (pixel), the body built from the skin the user sent for it; since 2.166.0 (user request: "스타플래티나
 * 너 잘못 만들었어 지금 만들고 있는게 스킨이야"; asked and answered: "픽셀을 원본으로 교체") that body is its own look and
 * the box-built figure that was is its skin "클래식" (classic), as Gold Experience's. Since 2.227.0 (user request: "이제
 * 모든 스탠드들을 저렇게 리메이크 해줘", after King Crimson's body) its own look is a body sculpted out of blocks, and the
 * one built from the user's skin is its skin "픽셀" once more; since 2.228.0 Gold Experience's the same, since 2.229.0
 * Crazy Diamond's, which has that one skin, and since 2.230.0 Stone Free's (user requests: "스톤프리도 리메이크 해줘",
 * "본떠서 만들어줘"), whose one skin "픽셀" is the model the user made. The server keeps each player's skin by its name (ProgressState: it goes
 * when their stand changes) and every client in sight learns its number with their stand (the stand's tracked byte, StandHolder). A skin is only how
 * the stand is drawn: its rules, reach and timing are the stand's.
 */
public final class StandSkins {
    private StandSkins(){}
    /** Every stand's own look. */
    public static final String ORIGINAL="original";
    /** Each stand's skins after its own look, in the order of their numbers (1 on): the number its users' clients learn. */
    private static final Map<String,List<String>> SKINS=Map.of("gold_experience",List.of("hq","classic","pixel"),"star_platinum",List.of("classic","pixel"),"crazy_diamond",List.of("pixel"),"stone_free",List.of("pixel"));
    /** Gold Experience's skin "고퀄리티": the model the user sent. */
    public static final String GOLD_HQ="hq";
    /** (2.162.0) Gold Experience's skin "클래식": the box-built figure, its own look until 2.161.3. */
    public static final String GOLD_CLASSIC="classic";
    /** (2.228.0) Gold Experience's skin "픽셀": the body built from the skin the user sent, its own look from 2.162.0 to 2.227.1. */
    public static final String GOLD_PIXEL="pixel";
    /** (2.166.0) Star Platinum's skin "클래식": the box-built figure, its own look until 2.165.0. */
    public static final String STAR_CLASSIC="classic";
    /**
     * Star Platinum's skin "픽셀": the body built from the skin the user sent (2.164.0 to 2.165.0, and since 2.227.0; its own
     * look between them).
     */
    public static final String STAR_PIXEL="pixel";
    /** (2.229.0) Crazy Diamond's skin "픽셀": the body built from the skin the user sent, its own look from 2.168.0 to 2.228.0. */
    public static final String DIAMOND_PIXEL="pixel";
    /** (2.230.0) Stone Free's skin "픽셀": the model the user made, its own look from 2.189.0 to 2.229.0. */
    public static final String STONE_PIXEL="pixel";
    /** The most skins a stand can have after its own look (the tracked byte holds the number in three bits). */
    public static final int MOST=7;

    /** The skins a stand can be drawn in: its own look, then its skins. */
    public static List<String> of(String stand){
        var all=new ArrayList<String>();all.add(ORIGINAL);all.addAll(SKINS.getOrDefault(stand,List.of()));return all;
    }
    /** A skin's number for a stand: 0 its own look, a skin's place after it, -1 if the stand has no such skin. */
    public static int number(String stand,String skin){
        if(ORIGINAL.equals(skin))return 0;
        int i=SKINS.getOrDefault(stand,List.of()).indexOf(skin);
        return i<0?-1:i+1;
    }
    /** The skin numbered {@code number} of a stand: its own look for 0, or for a number it has no skin for. */
    public static String skin(String stand,int number){
        var list=SKINS.getOrDefault(stand,List.of());
        return number<1||number>list.size()?ORIGINAL:list.get(number-1);
    }
    /** Every skin of any stand and the original, for the command (in a steady order). */
    public static Set<String> all(){
        var all=new LinkedHashSet<String>();all.add(ORIGINAL);
        SKINS.keySet().stream().sorted().forEach(stand->all.addAll(SKINS.get(stand)));
        return all;
    }
    /** The language key of a skin's name (a stand's skin is named for its stand; the original is every stand's). */
    public static String translation(String stand,String skin){
        return ORIGINAL.equals(skin)?"skin.botand.original":"skin.botand."+stand+"."+skin;
    }
}
