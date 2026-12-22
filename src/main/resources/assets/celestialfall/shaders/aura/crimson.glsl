// King Crimson's clock (2.234.0), which its haze and what goes round it both go by: the hand goes round the twelve hours
// once in ten seconds, and every time some hours of it are erased. They crumble just before the hand is there, it is past
// them in the same moment, and a while later they are there again.
const float LAPS=24.0,LAP=10.0,SKIPPED=4.0; // rounds of the hand while the clock goes round once, the seconds of one, the hours erased of it
// Which round of the hand it is (or was, so many ago), and the hour that round's erased time begins at (1 to 7: never XII).
float lap(float ago){return mod(round_(24.0,Seed)-ago+LAPS,LAPS);}
float gone(float ago){return 1.0+mod(lap(ago)*5.0,7.0);}
// The seconds since time was erased in this round, or so many rounds ago (below zero: before it).
float since(float ago){return (turn(24.0,Seed)+ago-gone(ago)/(12.0-SKIPPED))*LAP;}
// The hour the hand stands at: 0 to 12.
float hand(){return turn(24.0,Seed)*(12.0-SKIPPED)+(since(0.0)<0.0?0.0:SKIPPED);}
// How hard the moment shakes everything (0 to 1): at once, and long dying down.
float shock(){
    float a=since(0.0),b=since(1.0);
    return max(smoothstep(-0.10,0.05,a)*exp(-1.7*max(a,0.0)),exp(-1.7*max(b,0.0)));
}
