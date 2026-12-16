#version 150
// Crazy Diamond's beatdown's painted shots (2.177.0; made anew in 2.178.0; none in 2.179.0 and 2.180.0; 2.181.0, user
// request: "벽 소환하는 건 유지하되 그냥 컷씬 전체를 이거랑 똑같이 만들면 안되나?" with the clip of the anime's beating of
// Angelo again): every shot's backdrop as the clip's, drawn anew here (none of the clip's pictures). Screen space (q: the
// frame's height 2, the centre 0, x out to the aspect). No fire, nothing burning ("화면에 불타는 효과는 빼라").
//  1 the glare: a mauve-grey wall of scalloped clouds outlined in dark brown, a soft mottle over it, rain falling, the
//    corners sunk in shadow
//  2 the lunge: dark brown, speed lines in maroon and brown bursting out of its face at the lens, white shafts of light
//  3 the face: dark olive streaks rushing past slantwise (Dir), lighter ones among them, the fists' yellow light on the
//    side they come from (Glow), purple motes
//  4 the rush from its eyes: a glowing green space (white-yellow behind them, motes streaming out) and green crystal chunks
//    only behind them (Rock), cracking and breaking off (Broken), wrapped in its ability's yellow light toward the last
//    blow (Light)
//  5 the burst of its last blow (over everything): rays of yellow and white turning out of the middle, shards of light
//    flung out, whiter and whiter (Glow) until white
//  6 the shards (over everything): the white broken into shards of yellow, orange, olive and white, flying out and gone
//    (Glow: how far), the shot under them showing through
in vec2 uv;
in vec4 tint;
uniform vec2 ScreenSize;
uniform int Mode;
uniform float Age;     // seconds into its shot
uniform float Seed;
uniform vec2 Center;   // what it bursts from (0 to 1 of the screen)
uniform float Glow;    // the blows' light this frame (1-4), the burst's white (5), the shards gone (6): 0 to 1
uniform float Light;   // (4) how far its ability's yellow light has wrapped round the rock: 0 to 1
uniform vec2 Dir;      // (3) the way the streaks rush (screen, unit)
uniform float Alpha;
uniform vec2 Jolt;     // the blows' shake (share of the screen's height)
uniform vec4 Rock;     // (4) the rock behind them: its middle (the frame's height 2, from Center) and its half width and height
uniform float Broken;  // (4) how far the rush has broken it: 0 to 1
uniform vec4 Hit;      // (4) seconds since the rush's last fist landed and since its last heavy one; their numbers
out vec4 fragColor;

const float TAU=6.2831853,PI=3.14159265;
float h1(float n){return fract(sin(n*12.9898+Seed*.1371)*43758.5453);}
float h2(vec2 p){return fract(sin(dot(p,vec2(127.1,311.7))+Seed*.713)*43758.5453);}
vec2 h22(vec2 p){return fract(sin(vec2(dot(p,vec2(127.1,311.7)),dot(p,vec2(269.5,183.3)))+Seed*.379)*43758.5453);}
float vnoise(vec2 p){vec2 i=floor(p),f=fract(p);f=f*f*(3.-2.*f);
 return mix(mix(h2(i),h2(i+vec2(1,0)),f.x),mix(h2(i+vec2(0,1)),h2(i+vec2(1)),f.x),f.y);}
float fbm(vec2 p){float s=0.,a=.5;for(int i=0;i<4;i++){s+=a*vnoise(p);p=p*2.03+vec2(17.7,9.2);a*=.5;}return s/.9375;}
float px(){return 2./max(ScreenSize.y,1.);}
float aspect(){return ScreenSize.x/max(ScreenSize.y,1.);}
float seg(vec2 p,vec2 a,vec2 b){vec2 pa=p-a,ba=b-a;float h=clamp(dot(pa,ba)/max(dot(ba,ba),1e-6),0.,1.);return length(pa-ba*h);}
float line(float d,float w){return 1.-smoothstep(w,w+px(),d);}
// Speed lines out of the centre: n round it, each its own width (wider further out), dashed and streaming out. How much a
// line covers here, and its shade.
vec2 rays(vec2 q,float n,float width,float speed,float seed){
 float r=length(q),a=atan(q.y,q.x);
 float k=(a/TAU+.5)*n,id=floor(k);
 float ac=(id+.5+(h1(id+seed)-.5)*.5)/n*TAU-PI;
 float d=abs(sin(a-ac))*r;
 float w=width*mix(.3,1.,h1(id+seed+1.))*clamp(r*1.3,.15,1.6);
 float on=1.-smoothstep(w-px(),w+px(),d);
 float s=r*mix(.8,2.,h1(id+seed+3.))-Age*speed*mix(.7,1.3,h1(id+seed+5.))+h1(id+seed+7.)*5.;
 float dash=smoothstep(0.,.05,fract(s))*(1.-smoothstep(.45,.75,fract(s)));
 return vec2(on*dash,h1(id+seed+9.));
}
// Wedges of light out of the centre: how bright here (a new set every 1/rate s, each soft-edged, fading out along it).
float shafts(vec2 q,float n,float rate,float seed){
 float r=length(q),a=atan(q.y,q.x),fl=floor(Age*rate),s=0.;
 for(int i=0;i<6;i++){
  float fi=float(i);if(fi>=n)break;
  float c=h1(fl*7.+fi*13.+seed)*TAU-PI,w=.04+.1*h1(fl*3.+fi*5.+seed);
  float d=abs(mod(a-c+PI,TAU)-PI);
  s=max(s,(1.-smoothstep(w*.4,w,d))*(.45+.55*h1(fl+fi*11.+seed))*smoothstep(.05,.3,r));
 }
 return s;
}

// 1: the glare. A flat mauve-grey (the clip's, measured: a little warmer and lighter low, dark at the top), a faint mottle;
// cloud banks one before the other drawn only as thin brown outlines (each a run of round lobes of its own sizes along a
// wavy line, broken here and there, a stroke doubled now and then, as drawn by hand), their lobes hardly lighter than
// the rest; thin rain falling slantwise; the top and the corners sunk in shadow.
vec4 glare(vec2 q){
 vec3 body=vec3(.40,.33,.33),ink=vec3(.19,.12,.12);
 float n=fbm(q*1.1+vec2(3.1,Age*.03));
 vec3 col=body*(.93+.1*n);
 float drift=Age*.02,w=.5*px()+.0011;
 for(int i=0;i<6;i++){
  float fi=float(i);
  float base=1.05-fi*.4+(h1(fi*7.1)-.5)*.14;
  float x=q.x+h1(fi*5.7)*3.+drift*(fi<2.?1.:-1.)*(.5+h1(fi*9.));
  float sp=.21+.08*h1(fi*3.3);
  float cell=floor(x/sp);
  float sd=q.y-(base-.07+.05*sin(q.x*.9+fi*2.3));
  float lineOn=1.,dbl=0.;
  for(int k=-2;k<=2;k++){
   float cc=cell+float(k);
   float cx=(cc+.5+(h1(cc*1.7+fi*11.)-.5)*.6)*sp;
   float R=sp*(.55+.6*h1(cc*2.9+fi*5.));
   float cy=base+.05*sin(cx*.9+fi*2.3)+(h1(cc*4.1+fi*3.)-.5)*.08;
   float d=length(vec2(x-cx,(q.y-cy)*1.08))-R;
   if(d<sd){sd=d;lineOn=step(.22,h1(cc*3.9+fi*1.7));dbl=step(.78,h1(cc*6.1+fi*2.9));}
  }
  float inside=1.-smoothstep(-px(),px(),sd);
  // the lobes hardly lighter than what is behind them
  col=mix(col,col*1.035,inside);
  // the outline: thin, a hair thicker in the middle of a run, doubled now and then
  float o=line(abs(sd),w*(.8+.5*fbm(q*7.+fi)))*lineOn;
  o=max(o,line(abs(sd+.012),w*.6)*dbl*lineOn*.7);
  col=mix(col,ink,o*.78);
 }
 // rain: thin pale streaks falling a little slantwise, faint
 float A=aspect();
 for(int i=0;i<34;i++){
  float fi=float(i);
  float x0=(h1(fi*1.31+50.)-.5)*2.2*A,sp=2.6+2.2*h1(fi*2.17+3.),len=.05+.06*h1(fi*4.13+1.);
  float y=1.25-mod(Age*sp+h1(fi*3.71)*2.5,2.5);
  vec2 a=vec2(x0+.12*(y-1.25),y),b=a+vec2(-.012*len/.1,len);
  col=mix(col,vec3(.72,.68,.70),line(seg(q,a,b),.5*px())*.3);
 }
 // the top sunk dark (the clip's: down to under half), and the corners
 col*=mix(1.,.42,smoothstep(.35,1.,q.y));
 float v=length(q*vec2(1.05/A,1.));
 col*=mix(1.,.55,smoothstep(.85,1.6,v));
 return vec4(col,1.);
}

// 2: the lunge. Dark brown deepening to black at the edges; dark ink lines and maroon, brown and amber speed lines
// bursting out of it at the lens; wide white shafts flickering out of it; a warm glow behind it, swelling with each blow.
vec4 lunge(vec2 q){
 float r=length(q);
 vec3 col=mix(vec3(.24,.12,.06),vec3(.08,.035,.015),smoothstep(.05,1.2,r));
 col=mix(col,vec3(.02,.008,.003),smoothstep(1.,2.,r));
 vec2 ink=rays(q,120.,.016,3.8,3.);
 col=mix(col,vec3(.015,.006,.002),ink.x*smoothstep(.12,.5,r)*.8);
 vec2 m=rays(q,150.,.012,5.2,21.);
 vec3 lc=m.y<.45?vec3(.50,.10,.07):m.y<.8?vec3(.42,.22,.10):vec3(.66,.40,.16);
 col=mix(col,lc,m.x*smoothstep(.18,.55,r)*.85);
 float sh=shafts(q,4.,7.,41.);
 col=mix(col,vec3(1.,.98,.92),sh*.55*(1.-smoothstep(.6,2.,r)));
 col+=vec3(.75,.42,.18)*exp(-r*2.2)*(.35+.6*Glow);
 col+=vec3(1.,.95,.85)*exp(-r*5.)*Glow*.5;
 return vec4(col,1.);
}

// 3: the face. Dark olive streaks rushing past along Dir (some lighter, a few pale), dashed; the fists' yellow light on
// the side they come from (+x), swelling with each; a few purple motes drifting.
vec4 face(vec2 q){
 vec2 d=normalize(Dir),n=vec2(-d.y,d.x);
 float along=dot(q,d),across=dot(q,n);
 vec3 col=mix(vec3(.10,.12,.07),vec3(.045,.055,.03),smoothstep(-.4,1.4,length(q)));
 for(int L=0;L<3;L++){
  float fl=float(L);
  float k=across*(14.+fl*9.)+fl*3.7,id=floor(k),f=fract(k)-.5;
  float w=mix(.12,.42,h1(id*1.3+fl*7.));
  float s=along*mix(.35,.9,h1(id*2.1+fl))+Age*mix(3.,6.,h1(id*3.7+fl*5.))+h1(id+fl*11.)*7.;
  float dash=smoothstep(0.,.08,fract(s))*(1.-smoothstep(.55,.9,fract(s)));
  float on=(1.-smoothstep(w*.5-.04,w*.5,abs(f)))*dash*step(.3,h1(id*5.1+fl*2.));
  float shade=h1(id*7.3+fl*3.1);
  vec3 c=shade<.5?vec3(.21,.24,.14):shade<.85?vec3(.30,.31,.19):vec3(.58,.54,.38);
  col=mix(col,c,on*(L==0?.9:.7));
 }
 // the fists' light from their side
 float side=smoothstep(-.2,1.6,q.x)*(1.-smoothstep(.3,1.2,abs(q.y-.1)));
 col+=vec3(.85,.62,.20)*side*(.18+.55*Glow);
 // purple motes
 for(int i=0;i<14;i++){
  float fi=float(i);
  vec2 p=vec2((h1(fi*2.3+7.)-.5)*2.*aspect(),mod(h1(fi*5.1)*2.+Age*(.15+.2*h1(fi)),2.)-1.)-d*Age*.4*h1(fi*3.);
  col=mix(col,vec3(.85,.55,1.),line(length(q-p),.004+.004*h1(fi*9.))*.7);
 }
 return vec4(col,1.);
}

// 4: the rush from its eyes (the clip's fourth shot; 2.185.0, the user: "원본 영상은 배경이 있고 맞는 적 뒤에만 바위가
// 있는데"). Two things, as the clip has them:
//  the backdrop: a glowing space, a white-yellow light behind them going out into a bright mint green and a deep green at
//    the frame's edges, soft clouds of light drifting in it, motes and four-pointed glints streaming out of it at the
//    lens, thin speed lines; each blow lighting it from behind them (Glow). No gold clouds filling it (2.185.0, the user:
//    "연타꽂을때 마지막 한 방에 가까울수록 금빛 구름이 차오르는건 잘못 만든거야").
//  the rock: green crystal chunks packed only behind them (Rock: its middle and half sizes on the screen, round them),
//    ragged at its rim, light glaring through its gaps, cracking as the rush goes on (Broken), its rim's chunks breaking
//    off and flying out at the lens; and toward the last blow Crazy Diamond's ability on its pieces (the user: "원본은
//    크레이지 다이아몬드의 능력으로 바위조각에 능력을 사용해서 노란빛 이펙트가 바위에 둘러지는거야"): a yellow-orange light
//    wrapped round it, hugging its outline, glowing in its gaps and round each chunk and each piece broken off, glints
//    drifting round it (Light). Broken violently (the user: "러시를 날릴때 바위도 격하게 부숴지면 좋을 거 같아"): each heavy
//    fist (Hit) shoves its chunks out from its middle and tears its gaps open a moment, its cracks flashing white and a ring
//    of force running out through it, grit sprayed out of it; chunks torn out of it all through the rush, from its rim and
//    from within, some flying past the lens; more and more of it gone as the rush goes on (holes to the light behind).
vec3 crystal(float lit,float shade){return lit>.5?vec3(.58,.84,.38):shade<.5?vec3(.33,.62,.23):vec3(.19,.43,.15);}
// its ability's yellow light at p: orange at its depths, yellow, pale yellow where it is brightest, shimmering
vec3 ability(vec2 p){
 float a=fbm(p*4.2+vec2(Age*.9,-Age*.7)+5.),b=fbm(p*9.-vec2(Age*1.6,Age*1.2)+17.);
 vec3 c=mix(vec3(.93,.48,.07),vec3(1.,.80,.22),smoothstep(.35,.62,a));
 return mix(c,vec3(1.,.97,.70),smoothstep(.58,.8,b));
}
// how far out of the rock's outline p is (<0 inside): an ellipse with a ragged, lumpy edge
float rockEdge(vec2 p){
 vec2 d=(p-Rock.xy)/max(Rock.zw,vec2(.05));
 float a=atan(d.y,d.x);
 float lump=.14*sin(a*3.+Seed)+.1*sin(a*5.+Seed*1.7)+.08*sin(a*9.+Seed*2.9);
 return length(d)-1.+lump+.12*(fbm(p*3.1+Seed)-.5);
}
vec4 rush(vec2 q){
 float r=length(q-Rock.xy*.5);
 // the glowing space: white-yellow at its heart, mint, green, deep green at the edges
 float neb=fbm(q*.9+vec2(Age*.06,-Age*.04)),neb2=fbm(q*2.2-vec2(Age*.15,Age*.1)+7.);
 vec3 col=mix(vec3(1.,.99,.86),vec3(.72,.95,.52),smoothstep(.05,.55,r));
 col=mix(col,vec3(.30,.70,.25),smoothstep(.45,1.15,r));
 col=mix(col,vec3(.07,.25,.08),smoothstep(1.05,2.1,r));
 // soft clouds of light drifting in it (brighter and darker greens)
 col*=.82+.36*neb;
 col=mix(col,vec3(.80,1.,.62),smoothstep(.55,.85,neb2)*.35*(1.-smoothstep(.6,1.8,r)));
 // thin speed lines streaming out of it, pale
 vec2 w=rays(q,70.,.007,4.5,57.);
 col=mix(col,vec3(1.,1.,.9),w.x*smoothstep(.3,.8,r)*.35);
 // motes and glints streaming out at the lens (the clip's sparkles)
 for(int i=0;i<46;i++){
  float fi=float(i),life=mod(Age*(.55+.5*h1(fi*3.1))+h1(fi*7.7),1.);
  float ang=h1(fi*1.9)*TAU,dist=.12+life*life*2.3;
  vec2 c=vec2(cos(ang),sin(ang))*dist;
  float sz=(.004+.01*h1(fi*5.3))*(.6+2.2*life);
  float dd=length(q-c);
  float fade=smoothstep(0.,.15,life)*(1.-smoothstep(.75,1.,life));
  vec3 mc=h1(fi*9.1)<.6?vec3(1.,1.,.92):vec3(.88,1.,.55);
  col=mix(col,mc,(1.-smoothstep(sz*.5,sz,dd))*fade*.9);
  if(h1(fi*4.4)<.3){
   vec2 e=abs(q-c);float star=max(1.-smoothstep(0.,sz*.35,e.y)-smoothstep(0.,sz*4.,e.x),1.-smoothstep(0.,sz*.35,e.x)-smoothstep(0.,sz*4.,e.y));
   col=mix(col,vec3(1.),clamp(star,0.,1.)*fade*.8);
  }
 }
 // the rock behind them: the outline, and how far into it (0 at its rim)
 float edge=rockEdge(q);
 float hot=Broken;
 // each heavy fist's shove through it (and a flicker with every fist)
 float kf=exp(-max(Hit.x,0.)/.03),kh=exp(-max(Hit.y,0.)/.08);
 vec2 shove=(h22(vec2(Hit.w,Hit.w*.37))-.5)*.05*kh*Rock.zw;
 vec2 qb=Rock.xy+(q-Rock.xy-shove)/(1.+.09*kh);
 // its ability's light wrapped round it: filling it behind its chunks and reaching out of its outline in shimmering
 // tongues of light, further as it wraps it
 vec3 gold=ability(q);
 float lick=fbm(vec2(atan(q.y-Rock.y,q.x-Rock.x)*2.2+Age*1.3,edge*3.-Age*.8))-.5;
 float halo=Light*(1.-smoothstep(-.04,.05+.3*Light,edge-.35*lick*Light));
 col=mix(col,gold,halo*.95);
 col+=vec3(1.,.9,.5)*Light*.35*(1.-smoothstep(0.,.6,abs(edge-.05)))*step(0.,edge);
 if(edge<.25){
  // its chunks: a far layer of small ones and a near layer of big ones (Voronoi cells, sized by the rock)
  float scale=max(.05,min(Rock.z,Rock.w));
  for(int L=0;L<2;L++){
   float fl=float(L);
   float g=scale*(fl<.5?.2:.34);
   vec2 p=(qb-Rock.xy)/g+vec2(fl*13.7,fl*7.9);
   vec2 cell=floor(p);
   float best=1e3,second=1e3;vec2 bc=vec2(0.),bo=vec2(0.);
   for(int j=-1;j<=1;j++)for(int i=-1;i<=1;i++){
    vec2 cc=cell+vec2(i,j),o=cc+.15+.7*h22(cc+fl*31.);
    float d=length(p-o);
    if(d<best){second=best;best=d;bc=cc;bo=o;}else if(d<second)second=d;
   }
   vec2 cm=(bo-vec2(fl*13.7,fl*7.9))*g+Rock.xy;
   float ce=rockEdge(cm);
   // only within its outline; fewer toward its rim (ragged), and fewer still as the rush breaks pieces off its rim
   float keep=step(ce,-.02-.55*hot*h2(bc*3.3+fl))*step(mix(.05,.55,smoothstep(-.35,0.,ce)),h2(bc*1.7+fl*5.));
   if(keep<.5)continue;
   float gap=second-best;
   float open=.14*kh*(.5+h2(bc+4.4+fl));
   float in_=smoothstep(.06+open,.1+open,gap);
   if(in_<=0.)continue;
   // its facets: lit toward the light in the middle
   vec2 rel=p-bo,toward=-normalize(cm-Rock.xy+1e-4);
   float ang=h2(bc+3.1+fl)*TAU;
   float side=dot(rel,vec2(cos(ang),sin(ang)));
   float facing=dot(vec2(cos(ang),sin(ang)),toward);
   float lit=step(0.,side*sign(facing+1e-3));
   vec3 fc=crystal(lit,h2(bc+9.7+fl))*(fl<.5?.78:1.);
   // its ability's light round each chunk's outline
   fc=mix(fc,mix(gold,vec3(1.,.95,.62),.35),(1.-smoothstep(.07,.17,gap))*Light*.85);
   float rim=(1.-smoothstep(.1,.18,gap))*smoothstep(-.2,.6,dot(normalize(rel+1e-4),toward));
   fc=mix(fc,vec3(.88,1.,.70),rim*.65);
   // cracks across it, glowing, more as it is beaten
   float ck=abs(dot(rel,vec2(-sin(ang*1.7),cos(ang*1.7)))-(h2(bc+5.5)-.5)*.5);
   float crack=(1.-smoothstep(.015,.04+.02*kh,ck))*step(1.-hot*1.5-.4*kh,h2(bc+7.7+fl));
   fc=mix(fc,mix(vec3(1.,.97,.75),vec3(1.),kh),crack*min(1.,.85+.15*kf+.5*kh));
   // flashing in the blow's light
   fc=mix(fc,vec3(.92,1.,.8),kh*.4*h2(bc+2.2+fl));
   vec3 c=mix(mix(vec3(.03,.10,.03),gold*1.1,Light*.9),fc,in_);
   float cover=smoothstep(.04+open,.07+open,gap);
   col=mix(col,c,cover);
   col=mix(col,vec3(.05,.14,.04),line(abs(side),.006)*in_*.7);
  }
  // glints of its ability drifting round its outline
  for(int i=0;i<26;i++){
   float fi=float(i),life=mod(Age*(.7+.6*h1(fi*2.3+50.))+h1(fi*4.1+50.),1.);
   float ang=h1(fi*1.7+50.)*TAU+Age*(h1(fi*3.3+50.)-.5)*1.6;
   vec2 c=Rock.xy+vec2(cos(ang),sin(ang))*Rock.zw*(.8+.45*h1(fi*6.7+50.)+.15*life);
   float sz=(.006+.012*h1(fi*5.9+50.))*max(.4,min(Rock.z,Rock.w));
   vec2 e=abs(q-c);
   float star=max(1.-smoothstep(0.,sz*.3,e.y)-smoothstep(0.,sz*3.5,e.x),1.-smoothstep(0.,sz*.3,e.x)-smoothstep(0.,sz*3.5,e.y));
   star=max(star,1.-smoothstep(sz*.2,sz*.7,length(q-c)));
   col=mix(col,vec3(1.,.98,.8),clamp(star,0.,1.)*Light*sin(life*3.1416));
  }
  // the ring of force running out through it from each heavy fist
  vec2 dr=(q-Rock.xy)/max(Rock.zw,vec2(.05));
  float rr=.1+Hit.y*7.;
  col=mix(col,vec3(1.,.98,.86),(1.-smoothstep(0.,.06,abs(length(dr)-rr)))*kh*(1.-smoothstep(-.1,.15,edge))*.8);
  // light glaring through its gaps and round its rim
  col+=vec3(1.,.96,.7)*(1.-smoothstep(-.05,.2,abs(edge)))*(.2+.5*Glow);
 }
 // pieces of its rim broken off, flying out at the lens: one after another through the rush
 for(int i=0;i<52;i++){
  float fi=float(i),big=step(.8,h1(fi*4.7+30.)),win=mix(.13,.09,big),born=h1(fi*2.7+30.)*.96,t=Broken-born;if(t<0.||t>win)continue;
  float u=t/win;
  float ang=h1(fi*6.1+30.)*TAU;
  vec2 start=Rock.xy+vec2(cos(ang),sin(ang))*Rock.zw*(mod(fi,2.)<.5?.95:.3+.55*h1(fi*5.7+30.));
  vec2 c=start+vec2(cos(ang),sin(ang))*u*u*(1.6+h1(fi*3.9)*1.4+big*1.5);
  float s=Rock.w*(.1+.12*h1(fi*8.3)+big*.12)*(1.+u*mix(2.5,7.,big)),rot=h1(fi*1.3)*TAU+u*(4.+6.*big);
  vec2 pp=q-c;pp=vec2(cos(rot)*pp.x-sin(rot)*pp.y,sin(rot)*pp.x+cos(rot)*pp.y)/s;
  float poly=max(max(abs(pp.x)+.35*pp.y,abs(pp.y)*1.2-.1*pp.x),dot(pp,vec2(.7,.7)))-.5;
  float on=1.-smoothstep(0.,.06,poly);
  float lit=step(0.,pp.x+pp.y);
  vec3 pc=mix(vec3(.04,.12,.04),crystal(lit,h1(fi*5.5)),1.-smoothstep(-.12,-.04,poly));
  pc=mix(pc,mix(ability(pp*.3+fi),vec3(1.,.95,.62),.35),smoothstep(-.14,-.02,poly)*Light*.85);
  float wrap=Light*(1.-smoothstep(0.,.45,poly))*(1.-on)*(1.-smoothstep(.75,1.,u));
  col=mix(col,ability(q+fi),wrap*.9);
  col=mix(col,pc,on*(1.-smoothstep(.75,1.,u)));
 }
 // grit sprayed out of it by each heavy fist
 for(int i=0;i<20;i++){
  float fi=float(i)+Hit.w*23.,u=max(Hit.y,0.)/.2;if(u>=1.)break;
  float ang=h1(fi*2.1+70.)*TAU;vec2 dir=vec2(cos(ang),sin(ang));
  vec2 c=Rock.xy+dir*Rock.zw*(.3+.6*h1(fi*3.7+70.))+dir*u*(.5+1.3*h1(fi*5.1+70.));
  float sz=max(.004,Rock.w*(.018+.03*h1(fi*7.3+70.)))*(1.+u*1.5);
  float ra=h1(fi*1.9+70.)*TAU+u*9.;vec2 e=q-c;e=vec2(cos(ra)*e.x-sin(ra)*e.y,sin(ra)*e.x+cos(ra)*e.y);
  float on=1.-smoothstep(sz*.5,sz*.75,abs(e.x)*.8+abs(e.y)*1.5);
  col=mix(col,h1(fi*9.9+70.)<.5?vec3(.08,.22,.07):mix(vec3(.75,.95,.55),vec3(1.,.85,.4),Light),on*(1.-u*u));
 }
 col*=mix(1.,.6,smoothstep(1.3,2.2,length(q)));
 // each blow lighting it from behind them
 col+=vec3(1.,.97,.8)*exp(-r*2.6)*(.2+.65*Glow);
 return vec4(min(col,vec3(1.)),1.);
}

// 5: the burst (over everything). Rays of yellow and white turning out of the middle, darker olive ones between at first;
// big shards of light flung out; whiter and whiter (Glow) until white.
vec4 burst(vec2 q){
 float r=length(q),a=atan(q.y,q.x);
 float turn=Age*.35;
 float n1=fbm(vec2((a+turn)*3.,r*1.5-Age*3.));
 float n2=fbm(vec2((a-turn*.6)*7.,r*2.-Age*5.));
 vec3 col=mix(vec3(.98,.88,.38),vec3(1.,.97,.74),smoothstep(.3,.75,n1));
 col=mix(col,vec3(.36,.33,.18),smoothstep(.62,.8,n2)*(1.-Glow)*smoothstep(.15,.6,r)*.8);
 vec2 w=rays(q,90.,.03,6.,77.);
 col=mix(col,vec3(1.,.99,.9),w.x*mix(.35,.6,Glow));
 // shards of light flung out: triangles out of the middle
 for(int i=0;i<16;i++){
  float fi=float(i);
  float born=h1(fi*3.7)*1.2,t=Age-born;if(t<0.||t>.7)continue;
  float ang=h1(fi*5.9)*TAU,dist=.2+t*(2.4+2.*h1(fi*2.3));
  vec2 c=vec2(cos(ang),sin(ang))*dist;
  float s=(.12+.2*h1(fi*7.1))*(.6+t),rot=h1(fi*1.9)*TAU+t*3.;
  vec2 p=q-c;p=vec2(cos(rot)*p.x-sin(rot)*p.y,sin(rot)*p.x+cos(rot)*p.y)/s;
  float tri_=max(max(-p.y-.35,p.y*.5+p.x*.87-.35),p.y*.5-p.x*.87-.35);
  float on=1.-smoothstep(0.,.04,tri_);
  vec3 sc=h1(fi*8.3)<.4?vec3(.55,.48,.22):vec3(1.,.95,.62);
  col=mix(col,sc,on*(1.-Glow*.85)*(1.-smoothstep(.45,.7,t)));
 }
 col+=vec3(1.,.98,.9)*exp(-r*1.6)*.6;
 col=mix(col,vec3(1.,1.,.97),Glow);
 return vec4(min(col,vec3(1.)),1.);
}

// 6: the shards (over everything; the clip's sixth shot). The white broken into sharp triangles of stained glass (yellow,
// pale yellow, orange, olive, red-brown, white, each lit across one way, thin amber lines between them and a white glint
// on an edge here and there), flying out at the lens (the whole of it swelling) and going, each in its own time, until
// gone (Glow: 0 just broken, 1 all gone), the shot under them (their hand out of the rock) showing through.
vec2 corner(vec2 c){return c+(h22(c*1.37+11.)-.5)*.72;}
float cross2(vec2 a,vec2 b){return a.x*b.y-a.y*b.x;}
bool inTri(vec2 p,vec2 a,vec2 b,vec2 c){
 float s1=cross2(b-a,p-a),s2=cross2(c-b,p-b),s3=cross2(a-c,p-c);
 return (s1>=0.&&s2>=0.&&s3>=0.)||(s1<=0.&&s2<=0.&&s3<=0.);
}
vec4 shards(vec2 q){
 float zoom=1.+Age*1.7;
 vec2 p=q/(.27*zoom);
 vec2 cell=floor(p);
 float edge=1e3,found=0.;vec2 id=vec2(0.),A0=vec2(0.),B0=vec2(0.),C0=vec2(0.);
 for(int j=-1;j<=1;j++)for(int i=-1;i<=1;i++){
  vec2 c=cell+vec2(i,j);
  vec2 a=corner(c),b=corner(c+vec2(1,0)),d=corner(c+vec2(0,1)),e=corner(c+vec2(1,1));
  bool flip=h2(c+5.3)<.5;
  for(int k=0;k<2;k++){
   vec2 A=a,B=k==0?b:(flip?e:b),C=k==0?(flip?e:d):(flip?d:e);
   if(k==1&&!flip){A=b;B=e;C=d;}
   if(found<.5&&inTri(p,A,B,C)){
    found=1.;id=c+vec2(float(k)*.5,0.);A0=A;B0=B;C0=C;
    edge=min(min(seg(p,A,B),seg(p,B,C)),seg(p,C,A));
   }
  }
 }
 float h=h2(id*1.3+.7);
 vec3 c=h<.2?vec3(.98,.90,.42):h<.36?vec3(1.,.96,.70):h<.54?vec3(.93,.55,.17):h<.68?vec3(.72,.73,.30):h<.8?vec3(.62,.27,.12):h<.9?vec3(.60,.76,.34):vec3(1.,.99,.94);
 // lit across one way: a facet's highlight
 vec2 mid=(A0+B0+C0)/3.;float ang=h2(id+3.7)*TAU;
 float lit=dot(p-mid,vec2(cos(ang),sin(ang)));
 c*=.85+.3*smoothstep(-.35,.35,lit);
 c=mix(c,vec3(1.,.99,.94),.3*(1.-smoothstep(0.,.35,Age)));
 // thin amber lines between them, a white glint on an edge here and there
 float lw=.018*zoom;
 c=mix(c,vec3(.36,.19,.06),(1.-smoothstep(lw,lw+.03,edge))*.85);
 c=mix(c,vec3(1.,.98,.9),(1.-smoothstep(.0,.05,abs(edge-.06)))*step(.72,h2(id+9.1))*.6);
 float gone=clamp(Glow*1.55-h2(id*2.1+4.)*.55,0.,1.);
 float a=(1.-gone)*.96*found;
 // the white it broke out of, going
 float white=1.-smoothstep(0.,.06,Age);
 return vec4(mix(c,vec3(1.,1.,.97),white),max(a,white));
}

void main(){
 float A=aspect();
 vec2 q=(uv-Center+Jolt*vec2(1./A,1.))*vec2(A,1.)*2.;
 vec4 c=Mode==1?glare(q):Mode==2?lunge(q):Mode==3?face(q):Mode==4?rush(q):Mode==5?burst(q):shards(q);
 fragColor=vec4(c.rgb*tint.rgb,c.a*Alpha*tint.a);
}
