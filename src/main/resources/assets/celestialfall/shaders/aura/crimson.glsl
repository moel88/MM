// King Crimson's clock (2.234.0), which its haze and what goes round it both go by: the hand goes round the twelve hours
// once in ten seconds, and every time some hours of it are erased. They crumble just before the hand is there, it is past
// them in the same moment, and a while later they are there again. And as its stand erases time itself, all of it goes.
uniform float Cut;                          // the seconds since its stand erased time itself (below zero: before it; far below: it does not)
const float LAPS=24.0,LAP=10.0,SKIPPED=4.0; // rounds of the hand while the clock goes round once, the seconds of one, the hours erased of it
// Which round of the hand it is (or was, so many ago), and the hour that round's erased time begins at (1 to 7: never XII).
float lap(float ago){return mod(round_(24.0,Seed)-ago+LAPS,LAPS);}
float gone(float ago){return 1.0+mod(lap(ago)*5.0,7.0);}
// The seconds since time was erased in this round, or so many rounds ago (below zero: before it).
float since(float ago){return (turn(24.0,Seed)+ago-gone(ago)/(12.0-SKIPPED))*LAP;}
// The hour the hand stands at: 0 to 12.
float hand(){return turn(24.0,Seed)*(12.0-SKIPPED)+(since(0.0)<0.0?0.0:SKIPPED);}
// The hour it stood at so many seconds ago.
float stood(float ago){
    float u=turn(24.0,Seed-ago/LAP)*(12.0-SKIPPED),g=1.0+mod(round_(24.0,Seed-ago/LAP)*5.0,7.0);
    return u+(u<g?0.0:SKIPPED);
}
// Time itself erased: the hand whirls once round the dial before it, faster and faster, and every hour crumbles as it is
// passed. How far round it has whirled (0 to 1), how far ahead of it an hour was as it began (hours), and when it passes one
// so far ahead (seconds from the moment time is gone).
const float WHIRL=0.50;
float whirled(){float x=clamp(Cut/WHIRL+1.0,0.0,1.0);return x*x;}
float ahead(float hour){return mod(hour-stood(Cut+WHIRL),12.0);}
float whirl(float far){return WHIRL*(sqrt(far/12.0)-1.0);}
// How hard the moment shakes everything (0 to 1): at once, and long dying down.
float shock(){
    float a=since(0.0),b=since(1.0);
    return max(max(smoothstep(-0.10,0.05,a)*exp(-1.7*max(a,0.0)),exp(-1.7*max(b,0.0))),smoothstep(-0.10,0.05,Cut)*exp(-1.7*max(Cut,0.0)));
}
