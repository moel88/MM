#version 150
// Crazy Diamond's beatdown (2.177.0; 2.178.0 made anew, user request: "그리고 내가 말한거 빼도 전부 다 이상하니까 멋있게
// 바꿔"): the backgrounds painted behind its rush, after the anime's (the user's clip: its Angelo beating), drawn anew
// here, none of the clip's pictures. Screen space (q: the frame's height 2, the centre 0).
//  1 the lunge: deep red and black, speed lines bursting out at the lens, thin white slashes flashing across
//  2 the side: violet to pale mauve, streaks rushing past from the stand's side (the right), haze, the fists' light there
//  3 the front: a green crystal space, bright behind them and deep at the edges, streaming out; speed lines, sharp
//    crystal shards flying out past the lens, pink lightning behind them, the light of the blows gathering round them,
//    golden fire rising round the frame for the last
//  4 the blast: a white-hot core and rays turning and flickering, shock rings racing out, dark shards flung at the lens,
//    burning out to white (over everything)
//  5 the shards: the blast's light broken into big angular crystal shards in hot colours, white-edged, coming out at
//    the lens and greening (over everything)
//  6 the glare: the world under the stand's glare, its edges sunk in a moving mauve shadow (over everything, see-through)
in vec2 uv;
in vec4 tint;
uniform vec2 ScreenSize;
uniform int Mode;
uniform float Age;     // seconds into its shot
uniform float Seed;
uniform vec2 Center;   // what it bursts from (0 to 1 of the screen)
uniform vec3 Ground;   // the colour of the ground's blocks where it happens
uniform float Glow;    // how hard the blows light it this frame (the light gathering, the blast burning out: 0 to 1)
uniform float Alpha;
uniform vec2 Jolt;     // the blows' shake (share of the screen's height)
out vec4 fragColor;

const float TAU=6.2831853,PI=3.14159265;
float h1(float n){return fract(sin(n*12.9898+Seed*.1371)*43758.5453);}
float h2(vec2 p){return fract(sin(dot(p,vec2(127.1,311.7))+Seed*.713)*43758.5453);}
vec2 h22(vec2 p){return fract(sin(vec2(dot(p,vec2(127.1,311.7)),dot(p,vec2(269.5,183.3)))+Seed*.379)*43758.5453);}
float vnoise(vec2 p){vec2 i=floor(p),f=fract(p);f=f*f*(3.-2.*f);
 return mix(mix(h2(i),h2(i+vec2(1,0)),f.x),mix(h2(i+vec2(0,1)),h2(i+vec2(1)),f.x),f.y);}
float fbm(vec2 p){float s=0.,a=.5;for(int i=0;i<4;i++){s+=a*vnoise(p);p=p*2.03+vec2(17.7,9.2);a*=.5;}return s/.9375;}
// fbm round a centre without a seam where the angle wraps: the angle's two ends faded into each other
float afbm(float a,float k,float y){return mix(fbm(vec2(a*k,y)),fbm(vec2((a-TAU)*k,y)),a/TAU+.5);}
float aa(float d,float w){return 1.-smoothstep(-w,w,d);}
float px(){return 2./max(ScreenSize.y,1.);}
float seg(vec2 p,vec2 a,vec2 b){vec2 pa=p-a,ba=b-a;float h=clamp(dot(pa,ba)/max(dot(ba,ba),1e-6),0.,1.);return length(pa-ba*h);}
// signed distance to a triangle (inside negative)
float tri(vec2 p,vec2 p0,vec2 p1,vec2 p2){
 vec2 e0=p1-p0,e1=p2-p1,e2=p0-p2,v0=p-p0,v1=p-p1,v2=p-p2;
 vec2 q0=v0-e0*clamp(dot(v0,e0)/dot(e0,e0),0.,1.),q1=v1-e1*clamp(dot(v1,e1)/dot(e1,e1),0.,1.),q2=v2-e2*clamp(dot(v2,e2)/dot(e2,e2),0.,1.);
 float s=sign(e0.x*e2.y-e0.y*e2.x);
 vec2 d=min(min(vec2(dot(q0,q0),s*(v0.x*e0.y-v0.y*e0.x)),vec2(dot(q1,q1),s*(v1.x*e1.y-v1.y*e1.x))),vec2(dot(q2,q2),s*(v2.x*e2.y-v2.y*e2.x)));
 return -sqrt(d.x)*sign(d.y);
}
// Speed lines through the centre: n of them round it, each its own width (wider further out), dashed and streaming
// out. Returns how much a line covers here and its shade.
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

// 1: the lunge
vec4 lunge(vec2 q){
 float r=length(q);
 vec3 col=mix(vec3(.50,.08,.06),vec3(.13,.012,.02),smoothstep(.0,1.25,r));
 col=mix(col,vec3(.03,.0,.008),smoothstep(1.1,2.1,r));
 vec2 ink=rays(q,110.,.016,3.6,3.);
 col=mix(col,vec3(.01,0.,.004),ink.x*smoothstep(.15,.55,r)*.85);
 vec2 red=rays(q,140.,.011,4.8,21.);
 col=mix(col,mix(vec3(.88,.17,.10),vec3(1.,.6,.42),red.y),red.x*smoothstep(.2,.6,r)*.8);
 // thin white slashes flashing across: arcs, a new set every 1/12 s
 float fl=floor(Age*12.);
 for(int i=0;i<4;i++){
  float fi=float(i);
  if(h1(fl*7.+fi*13.+101.)<.3)continue;
  vec2 c=(vec2(h1(fl*3.+fi+5.),h1(fl*5.+fi+9.))-.5)*vec2(2.6,1.5);
  float R=.5+1.1*h1(fl+fi*17.);
  float ang=atan(q.y-c.y,q.x-c.x),a0=h1(fl*11.+fi)*TAU,span=.5+.9*h1(fl*13.+fi);
  float da=mod(ang-a0+TAU,TAU);if(da>span)continue;
  float d=abs(length(q-c)-R),w=.014*sin(PI*da/span)+px()*.5;
  col=mix(col,vec3(1.,.97,.95),(1.-smoothstep(w,w+px(),d))*.92);
 }
 col+=vec3(.7,.18,.08)*exp(-r*2.4)*.45;
 return vec4(col,1.);
}

// 2: the side
vec4 side(vec2 q){
 float ar=ScreenSize.x/max(ScreenSize.y,1.);
 vec3 col=mix(vec3(.15,.07,.24),vec3(.56,.44,.68),smoothstep(-1.7,1.5,q.x+.25*q.y));
 float hz=fbm(vec2(q.x*1.1+Age*2.4,q.y*2.6));
 col=mix(col,vec3(.9,.86,.98),smoothstep(.55,.88,hz)*.32);
 // streaks rushing past from the right, a little down the frame as they go
 vec2 d=normalize(vec2(-1.,.16)),n=vec2(-d.y,d.x);
 float x=dot(q,d),y=dot(q,n);
 float id=floor(y*24.),f=fract(y*24.);
 float w=mix(.06,.32,h1(id+3.));
 float on=aa(abs(f-.5)*2.-w,.12);
 float s=x*mix(.5,1.3,h1(id+5.))-Age*mix(3.2,6.5,h1(id+7.))+h1(id+9.)*7.;
 float dash=smoothstep(0.,.08,fract(s))*(1.-smoothstep(.32,.6,fract(s)));
 vec3 sc=h1(id+11.)>.55?vec3(.98,.95,1.):vec3(.1,.04,.15);
 col=mix(col,sc,on*dash*.55);
 // the fists' light from the right (the stand's side), pulsing with each blow
 float rx=ar-q.x;
 col+=vec3(1.,.82,.5)*exp(-rx*1.4)*(.22+.85*Glow);
 col+=vec3(1.,.95,.85)*exp(-rx*3.5)*Glow*.4;
 return vec4(col,1.);
}

// 3: the front
vec3 shardsOut(vec2 q,vec3 col){
 // sharp crystal shards flying out from behind them past the lens, each growing as it comes, lit on one side, inked round
 for(int i=0;i<16;i++){
  float fi=float(i),speed=.45+.35*h1(fi*7.+300.);
  float ph=fract(Age*speed+h1(fi*3.+301.));
  float ang=h1(fi*5.+302.)*TAU+Age*.05;
  float rr=.32+2.1*ph*ph;
  vec2 c=vec2(cos(ang),sin(ang))*rr;
  float sz=.03+.2*ph*ph;
  float rot=h1(fi*11.+303.)*TAU+Age*(1.5+2.*h1(fi+304.));
  vec2 dir=vec2(cos(rot),sin(rot)),nrm=vec2(-dir.y,dir.x);
  vec2 p=q-c;p=vec2(dot(p,dir),dot(p,nrm));
  vec2 a=vec2(sz*1.6,0.),b=vec2(-sz*.7,sz*.55*(.6+.8*h1(fi+305.))),e=vec2(-sz*.5,-sz*.6*(.6+.8*h1(fi+306.)));
  float d=tri(p,a,b,e);
  if(d>px()*2.)continue;
  float lit=step(0.,p.y);
  vec3 g=mix(vec3(.74,.98,.62),Ground*1.2+vec3(.2),.2);
  vec3 sc=mix(g*.62,g*1.15+vec3(.06),lit);
  float fade=smoothstep(0.,.12,ph)*(1.-smoothstep(.85,1.,ph));
  col=mix(col,sc,(1.-smoothstep(-px(),px(),d))*fade);
  col=mix(col,vec3(.03,.08,.03),(1.-smoothstep(px()*.5,px()*2.,abs(d)))*fade*.9);
 }
 return col;
}
vec3 lightning(vec2 q,vec3 col,float amount){
 // pink lightning behind them: a few jagged bolts out from near the centre, a new shape every 1/15 s
 float fl=floor(Age*15.);
 for(int i=0;i<3;i++){
  float fi=float(i);
  if(h1(fl*7.+fi*31.+400.)<.4)continue;
  float a0=h1(fl*3.+fi*13.+401.)*TAU;
  vec2 p=vec2(cos(a0),sin(a0))*(.12+.12*h1(fl+fi+402.));
  float dmin=9.;
  for(int j=0;j<6;j++){
   float fj=float(j);
   float a1=a0+(h1(fl*5.+fi*11.+fj*3.+403.)-.5)*.9;
   vec2 nx=p+vec2(cos(a1),sin(a1))*(.1+.09*h1(fl+fi*7.+fj+404.));
   dmin=min(dmin,seg(q,p,nx));p=nx;
  }
  col=mix(col,vec3(.95,.35,.95),exp(-dmin*55.)*.55*amount);
  col=mix(col,vec3(1.,.92,1.),(1.-smoothstep(px()*.6,px()*1.8,dmin))*amount);
 }
 return col;
}
vec4 front(vec2 q){
 float r=max(length(q),1e-3),a=atan(q.y,q.x);
 vec3 col=mix(vec3(.72,.96,.46),vec3(.16,.52,.22),smoothstep(.04,.9,r));
 col=mix(col,vec3(.03,.11,.06),smoothstep(.8,2.,r));
 // the crystal of the space: faint facets streaming out (log-polar cells, so each grows as it nears), each a shade of
 // its own, their edges lit a little; none at the centre, all light there
 const float N=17.;
 vec2 g=vec2((a/TAU+.5)*N,log(r)*2.4-Age*1.5);
 vec2 ip=floor(g),fp=fract(g);
 float d1=9.,d2=9.;vec2 best=vec2(0);
 for(int j=-1;j<=1;j++)for(int i=-1;i<=1;i++){
  vec2 c=vec2(i,j),id=ip+c;id.x=mod(id.x,N);
  float l=length(c+h22(id)*.8+.1-fp);
  if(l<d1){d2=d1;d1=l;best=id;}else if(l<d2)d2=l;
 }
 float far=smoothstep(.2,.7,r);
 col*=mix(1.,.8+.32*h2(best),far);
 col=mix(col,vec3(.86,1.,.74),(1.-smoothstep(0.,.05,d2-d1))*far*.28);
 // streaming mottle
 col*=.88+.24*afbm(a,2.4,log(r)*2.6-Age*1.6);
 // speed lines: dark brown ones, then light
 vec2 ink=rays(q,96.,.013,2.8,11.);
 col=mix(col,vec3(.10,.07,.03),ink.x*smoothstep(.28,.65,r)*.72);
 vec2 lit=rays(q,72.,.009,3.6,37.);
 col=mix(col,vec3(.88,1.,.74),lit.x*smoothstep(.3,.75,r)*.55);
 col=shardsOut(q,col);
 // golden fire rising round the frame, more and more for the last blow: tongues licking up from the edges and the
 // bottom, cel-shaded in three tones over a dark rim
 float fire=smoothstep(1.35,2.45,Age);
 if(fire>0.){
  vec2 fq=vec2(q.x*2.4,q.y*1.15-Age*3.1);
  float fl=fbm(fq+vec2(0.,fbm(q*2.7-vec2(0.,Age*4.6))*.9));
  float edge=smoothstep(.5,1.75,length(q*vec2(.62,1.)))*1.05-q.y*.16;
  float v=fl+edge*fire-1.05;
  col=mix(col,vec3(.24,.05,.01),smoothstep(-.03,-.005,v)*.8);
  col=mix(col,vec3(.93,.33,.05),smoothstep(0.,.008,v));
  col=mix(col,vec3(1.,.66,.12),smoothstep(.09,.098,v));
  col=mix(col,vec3(1.,.95,.62),smoothstep(.19,.198,v));
 }
 col=lightning(q,col,.55+.45*Glow);
 // the light of the blows round them, gathering
 col=mix(col,vec3(1.,.97,.75),clamp(Glow*exp(-r*1.7)*.95,0.,.9));
 col=mix(col,vec3(1.),clamp(Glow*exp(-r*3.6)*.7,0.,.8));
 return vec4(col,1.);
}

// 4: the blast
vec4 blast(vec2 q){
 float r=length(q),a=atan(q.y,q.x);
 vec3 col=mix(vec3(1.,.97,.82),vec3(1.,.78,.26),smoothstep(.05,1.5,r));
 col=mix(col,vec3(.96,.5,.08),smoothstep(1.2,2.4,r)*.75);
 // rays turning slowly, each flickering its length
 float n=64.,k=(a/TAU+.5+Age*.04)*n,id=floor(k),f=fract(k),fl=floor(Age*18.);
 float len=mix(.35,2.6,h1(id*1.7+fl*.37+200.)),w=mix(.12,.55,h1(id+211.));
 float ray=aa(abs(f-.5)*2.-w,.2)*(1.-smoothstep(len*.45,len,r));
 col=mix(col,vec3(1.,1.,.93),ray*.75);
 float k2=(a/TAU+.5-Age*.03)*40.,id2=floor(k2),f2=fract(k2);
 col=mix(col,vec3(.97,.58,.12),aa(abs(f2-.5)*2.-mix(.1,.35,h1(id2+260.)),.2)*smoothstep(.5,1.6,r)*.45);
 // shock rings racing out
 for(int i=0;i<3;i++){
  float ra=fract(Age*.85+float(i)/3.)*2.8,dr=abs(r-ra);
  col=mix(col,vec3(1.),(1.-smoothstep(.0,.04+.05*ra,dr))*.55*(1.-ra/2.8));
 }
 // the core, throbbing
 col=mix(col,vec3(1.),clamp(exp(-r*mix(3.2,1.1,Glow))*(.85+.15*sin(Age*45.)),0.,1.));
 // dark shards of the broken ground flung out at the lens (from half a second in), each growing as it comes, a hot rim
 for(int i=0;i<22;i++){
  float fi=float(i),t0=.45+.45*h1(fi*3.+500.),u=(Age-t0)/(.55+.3*h1(fi+501.));
  if(u<0.||u>1.)continue;
  float ang=h1(fi*5.+502.)*TAU,rr=.1+2.6*u*u;
  vec2 c=vec2(cos(ang),sin(ang))*rr;
  float sz=.02+.3*u*u*(.6+.8*h1(fi+503.));
  float rot=h1(fi*11.+504.)*TAU+u*(3.+4.*h1(fi+505.));
  vec2 dir=vec2(cos(rot),sin(rot)),nrm=vec2(-dir.y,dir.x),p=q-c;p=vec2(dot(p,dir),dot(p,nrm));
  float d=tri(p,vec2(sz*1.3,sz*.1),vec2(-sz*.8,sz*.7*(.5+h1(fi+506.))),vec2(-sz*.4,-sz*.8*(.5+h1(fi+507.))));
  float fade=1.-smoothstep(.8,1.,u);
  col=mix(col,vec3(.22,.1,.05),(1.-smoothstep(-px(),px(),d))*fade);
  col=mix(col,vec3(1.,.9,.6),(1.-smoothstep(px()*.4,px()*1.6,abs(d)))*fade*.8);
 }
 col=mix(col,vec3(1.),smoothstep(.55,1.,Glow));
 // coming out of the middle as Alpha grows (the middle first, the corners last)
 float reach=Alpha*2.75;
 return vec4(col,1.-smoothstep(reach-.7,reach,r));
}

// 5: the shards (the clip's: its blast's light broken into big angular crystal shards, hot oranges, golds, creams and
// browns, each cut across into a lit face and a shaded one, white at their edges, coming out at the lens and greening
// as the rock closes over them)
vec2 shardAt(vec2 g){return .15+.7*h22(g);}
vec4 shards(vec2 q){
 float green=smoothstep(.04,.17,Age);
 // coming out at the lens, turning a little
 float z=1./(1.+Age*2.6),turn=Age*.6;
 vec2 p=mat2(cos(turn),-sin(turn),sin(turn),cos(turn))*q*z*2.3;
 vec2 g=floor(p),f=fract(p);
 float d1=8.;vec2 c1=vec2(0.),id=vec2(0.);
 for(int y=-1;y<=1;y++)for(int x=-1;x<=1;x++){
  vec2 o=vec2(x,y),c=o+shardAt(g+o)-f;float d=dot(c,c);
  if(d<d1){d1=d;c1=c;id=g+o;}
 }
 // how far to its edge (straight: the pieces are sharp, each its own)
 float md=8.;
 for(int y=-2;y<=2;y++)for(int x=-2;x<=2;x++){
  vec2 o=vec2(x,y),c=o+shardAt(g+o)-f;
  if(dot(c1-c,c1-c)>1e-5)md=min(md,dot(.5*(c1+c),normalize(c-c1)));
 }
 float h=h2(id*1.31+7.),k=h2(id*2.17+3.);
 vec3 col=h<.2?vec3(1.,.56,.14):h<.38?vec3(1.,.83,.3):h<.52?vec3(1.,.95,.78):h<.66?vec3(.5,.24,.1):h<.78?vec3(.78,.3,.12):h<.9?mix(Ground*1.2+vec3(.06),vec3(.9,.6,.25),.4):vec3(1.,.98,.9);
 // greening as the rock closes: more and more of them its green
 vec3 gr=k<.5?vec3(.18,.62,.3):k<.8?vec3(.4,.86,.45):vec3(.1,.42,.22);
 col=mix(col,gr,step(k,green*1.15)*.9);
 // cut across: a lit face and a shaded one, each its own slant
 float sl=h2(id*3.7+1.)*TAU;vec2 v=-c1;
 float face=dot(v,vec2(cos(sl),sin(sl)));
 col*=face>0.?1.05+.2*clamp(face*2.,0.,1.):.58+.2*clamp(-face*2.,0.,1.);
 // white at their edges, a dark thread down the crack
 float w=px()*z*2.3;
 col=mix(col,vec3(1.,.98,.92),(1.-smoothstep(w*.6,w*3.,md))*.9);
 col=mix(col,vec3(.16,.08,.05),(1.-smoothstep(0.,w*.8,md))*.6);
 // a few glinting: a four-rayed star at their middle
 vec2 sv=-c1;float star=exp(-abs(sv.x)*38.)*exp(-abs(sv.y)*7.)+exp(-abs(sv.y)*38.)*exp(-abs(sv.x)*7.);
 col+=vec3(1.,.96,.85)*step(.86,h2(id*5.1+floor(Age*30.)))*star*.9;
 // the middle burning white, and the whole as it bursts
 float r=length(q);
 col=mix(col,vec3(1.,.99,.94),clamp(exp(-r*2.6)*.7*(1.-green*.6)+Glow*.85,0.,1.));
 return vec4(col,Alpha);
}

// 6: the glare: the world under its glare, its edges sunk in a moving mauve shadow
vec4 glare(vec2 q){
 float ar=ScreenSize.x/max(ScreenSize.y,1.);
 vec2 e=q/vec2(ar,1.);
 float storm=fbm(vec2(e.x*2.1-Age*.35,e.y*3.4+Age*.2));
 float v=smoothstep(.42,1.3,length(e*vec2(1.,1.15))+(storm-.5)*.35);
 vec3 col=mix(vec3(.20,.08,.22),vec3(.06,.015,.08),v);
 return vec4(col,(.1+.72*v)*Alpha);
}

void main(){
 float aspect=ScreenSize.x/max(ScreenSize.y,1.);
 vec2 q=(uv-Center+Jolt*vec2(1./aspect,1.))*vec2(aspect,1.)*2.;
 vec4 c=vec4(0.);
 if(Mode==1)c=lunge(q);
 else if(Mode==2)c=side(q);
 else if(Mode==3)c=front(q);
 else if(Mode==4)c=blast(q);
 else if(Mode==5)c=shards(q);
 else if(Mode==6)c=glare(q);
 fragColor=vec4(c.rgb*tint.rgb,c.a*tint.a);
}
