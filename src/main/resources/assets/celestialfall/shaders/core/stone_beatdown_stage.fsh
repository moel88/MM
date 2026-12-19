#version 150
// Stone Free's beatdown's painted shots (2.212.0): the clip's two speed-line backdrops (the storyboard's ⑥ and ⑦), drawn
// anew here (none of the clip's pictures). Flat painted colour in hard-edged streaks, as a cel's backdrop. Screen space
// (q: the frame's height 2, the centre 0, x out to the aspect).
//  1 the two from the side, drawing back for the last blow: streaks across (Dir: away from the one struck), wide bands
//    of crimson, maroon, dark violet and rose, thinner bright red and pink ones, a few thin white ones; dark ink lines
//    between some; darker toward the top and the bottom
//  2 the last blow throws them up: stripes down (Dir), violet, deep blue, magenta and dark violet, thinner pink, pale
//    blue and yellow ones, a few thin white and pale yellow ones; lighter, nearly white, in a column behind them
// Each blow lights it a moment (Glow).
in vec2 uv;
in vec4 tint;
uniform vec2 ScreenSize;
uniform int Mode;
uniform float Age;     // seconds into its shot
uniform float Seed;
uniform vec2 Center;   // its middle (0 to 1 of the screen)
uniform float Glow;    // the blows' light this frame: 0 to 1
uniform vec2 Dir;      // the way its streaks rush (screen, unit)
uniform float Alpha;
uniform vec2 Jolt;     // the blows' shake (share of the screen's height)
out vec4 fragColor;

float h1(float n){return fract(sin(n*12.9898+Seed*.1371)*43758.5453);}
float h2(vec2 p){return fract(sin(dot(p,vec2(127.1,311.7))+Seed*.713)*43758.5453);}
float vnoise(vec2 p){vec2 i=floor(p),f=fract(p);f=f*f*(3.-2.*f);
 return mix(mix(h2(i),h2(i+vec2(1,0)),f.x),mix(h2(i+vec2(0,1)),h2(i+vec2(1)),f.x),f.y);}
float px(){return 2./max(ScreenSize.y,1.);}
float aspect(){return ScreenSize.x/max(ScreenSize.y,1.);}

// A field of streaks: n rows to a unit across them, a share fill of the rows with one; each its own width (a share of its
// row between w.x and w.y), speed, dash length and gap, running along the flow (its head hard, its tail drawn out).
// How much one covers here (x), and its two picks (y: its colour, z: its brightness).
vec3 streaks(float across,float along,float n,float fill,vec2 w,float speed,float len,float gap,float seed){
 float k=across*n,id=floor(k),f=fract(k);
 if(h1(id*1.37+seed)>fill)return vec3(0.);
 float wd=mix(w.x,w.y,h1(id*3.11+seed+1.));
 float c=.5+(h1(id*5.27+seed+2.)-.5)*max(0.,1.-wd);
 float aa=px()*n*.6;
 float on=1.-smoothstep(wd*.5-aa,wd*.5+aa,abs(f-c));
 float L=len*mix(.5,1.7,h1(id*7.93+seed+3.)),G=gap*mix(.3,1.6,h1(id*9.71+seed+4.));
 float sp=speed*mix(.7,1.4,h1(id*11.3+seed+5.));
 float z=mod(along-Age*sp+h1(id*13.7+seed+6.)*(L+G)*5.,L+G);
 float e=px()*1.5;
 float dash=smoothstep(0.,L*.45,z)*(1.-smoothstep(L-e,L,z));
 return vec3(on*dash,h1(id*15.1+seed+7.),h1(id*17.3+seed+8.));
}

// 1: across. Crimson in the middle of the frame, sinking to a dark violet at its top and bottom.
vec4 across(vec2 q,float a,float b){
 float edge=abs(b);
 vec3 col=mix(vec3(.36,.05,.10),vec3(.13,.04,.16),smoothstep(.15,1.,edge));
 // wide bands of colour
 vec3 s=streaks(b,a,4.5,.85,vec2(.5,1.),7.,3.2,1.1,11.);
 vec3 band=s.y<.34?vec3(.60,.07,.13):s.y<.58?vec3(.28,.04,.09):s.y<.8?vec3(.17,.09,.30):vec3(.78,.27,.38);
 col=mix(col,band*(.85+.3*s.z),s.x*.92);
 // a second set over them, finer
 s=streaks(b,a,11.,.6,vec2(.25,.7),10.,2.,1.,23.);
 band=s.y<.3?vec3(.82,.13,.20):s.y<.55?vec3(.48,.04,.09):s.y<.75?vec3(.93,.43,.53):vec3(.38,.20,.56);
 col=mix(col,band*(.85+.3*s.z),s.x*.9);
 // dark ink lines between some
 s=streaks(b,a,7.,.35,vec2(.03,.07),8.,4.,.6,37.);
 col=mix(col,vec3(.07,.02,.05),s.x*.85);
 // thin bright red and pink lines
 s=streaks(b,a,26.,.32,vec2(.18,.4),14.,1.4,1.3,41.);
 band=s.y<.5?vec3(1.,.30,.36):vec3(1.,.60,.70);
 col=mix(col,band,s.x*.85);
 // a few thin white ones, fastest
 s=streaks(b,a,40.,.12,vec2(.15,.32),19.,1.1,2.6,53.);
 col=mix(col,s.y<.6?vec3(1.,.95,1.):vec3(1.,.82,.90),s.x*(.8+.2*s.z));
 // darker toward the top and bottom, the blows lighting it
 col*=mix(1.,.55,smoothstep(.55,1.05,edge));
 col*=1.+.35*Glow;col+=vec3(.20,.06,.10)*Glow*(1.-smoothstep(.2,.9,edge));
 return vec4(col,1.);
}

// 2: down. Dark violet at the sides, lighter toward a pale column behind them.
vec4 down(vec2 q,float a,float b){
 float side=abs(b);
 vec3 col=mix(vec3(.30,.16,.58),vec3(.13,.05,.28),smoothstep(.2,1.5,side));
 // wide stripes of colour
 vec3 s=streaks(b,a,3.6,.85,vec2(.45,1.),9.,3.6,1.,61.);
 vec3 band=s.y<.3?vec3(.42,.16,.74):s.y<.55?vec3(.15,.14,.62):s.y<.78?vec3(.76,.15,.55):vec3(.20,.05,.36);
 col=mix(col,band*(.85+.3*s.z),s.x*.92);
 // a second set over them, finer
 s=streaks(b,a,9.,.6,vec2(.25,.7),12.,2.4,1.,73.);
 band=s.y<.3?vec3(.93,.33,.72):s.y<.55?vec3(.52,.62,1.):s.y<.72?vec3(.55,.28,.95):vec3(.98,.72,.26);
 col=mix(col,band*(.85+.3*s.z),s.x*.9);
 // dark ink lines between some
 s=streaks(b,a,6.,.3,vec2(.03,.07),10.,4.,.6,83.);
 col=mix(col,vec3(.05,.02,.10),s.x*.8);
 // thin bright pink, blue and yellow lines
 s=streaks(b,a,24.,.3,vec2(.18,.4),16.,1.6,1.3,89.);
 band=s.y<.35?vec3(1.,.55,.85):s.y<.7?vec3(.70,.85,1.):vec3(1.,.88,.42);
 col=mix(col,band,s.x*.85);
 // a few thin white and pale yellow ones, fastest
 s=streaks(b,a,38.,.14,vec2(.15,.32),22.,1.2,2.4,97.);
 col=mix(col,s.y<.65?vec3(1.):vec3(1.,.96,.70),s.x*(.8+.2*s.z));
 // the pale column behind them, its streaks washed lighter
 float column=exp(-side*side/.09);
 col=mix(col,vec3(.93,.90,1.),.42*column);
 col*=mix(1.,.6,smoothstep(.9,1.8,side));
 col*=1.+.3*Glow;col+=vec3(.16,.12,.24)*Glow*column;
 return vec4(col,1.);
}

void main(){
 float A=aspect();
 vec2 q=(uv-Center+Jolt*vec2(1./A,1.))*vec2(A,1.)*2.;
 vec2 d=length(Dir)>.5?normalize(Dir):vec2(1.,0.);
 // along the flow, and across it
 float a=dot(q,d),b=dot(q,vec2(-d.y,d.x));
 vec4 c=Mode==1?across(q,a,b):down(q,a,b);
 // a faint grain, still (the paint's, not the film's)
 c.rgb*=.97+.06*vnoise(q*vec2(90.,90.));
 fragColor=vec4(c.rgb*tint.rgb,c.a*Alpha*tint.a);
}
