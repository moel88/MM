#version 150
// Crazy Diamond's beatdown (2.177.0): the backgrounds painted behind its rush, after the anime's (the user's clip: its
// Angelo beating), drawn anew here, none of the clip's pictures. Screen space, drawn before anyone in the cutscene is.
//  1 the lunge: dark red speed lines bursting out from behind it, a white ring sweeping round on the left, teal on the right
//  2 the side: streaks of brown, olive and dark rushing past on a slant, gold dust glinting, the fists' yellow light from the left
//  3 the front: on the clip's bright green, light green chunks (the ground's blocks' colour in them) flying out from behind
//    them, purple glints, the white-yellow light of the blows round them, gathering for the last
//  4 the blast: yellow-white rays and a core burning out to white (over everything)
//  5 the shards: crystal facets of warm light and the ground's colour, flying apart (over everything)
in vec2 uv;
in vec4 tint;
uniform vec2 ScreenSize;
uniform int Mode;
uniform float Age;     // seconds into its shot
uniform float Seed;
uniform vec2 Center;   // what it bursts from (0 to 1 of the screen)
uniform vec3 Ground;   // the colour of the ground's blocks where it happens
uniform float Glow;    // how hard the blows light it this frame (the yellow gathering, the blast burning out: 0 to 1)
uniform float Alpha;
uniform vec2 Jolt;     // the blows' shake (share of the screen's height)
out vec4 fragColor;

const float TAU=6.2831853;
float h1(float n){return fract(sin(n*12.9898+Seed*.1371)*43758.5453);}
float h2(vec2 p){return fract(sin(dot(p,vec2(127.1,311.7))+Seed*.713)*43758.5453);}
vec2 h22(vec2 p){return fract(sin(vec2(dot(p,vec2(127.1,311.7)),dot(p,vec2(269.5,183.3)))+Seed*.379)*43758.5453);}
float vnoise(vec2 p){vec2 i=floor(p),f=fract(p);f=f*f*(3.-2.*f);
 return mix(mix(h2(i),h2(i+vec2(1,0)),f.x),mix(h2(i+vec2(0,1)),h2(i+vec2(1)),f.x),f.y);}
float fbm(vec2 p){float s=0.,a=.5;for(int i=0;i<4;i++){s+=a*vnoise(p);p=p*2.03+vec2(17.7,9.2);a*=.5;}return s/.9375;}
float aa(float d,float w){return 1.-smoothstep(-w,w,d);}
// fbm round a centre without a seam where the angle wraps: the angle's two ends faded into each other
float afbm(float a,float k,float y){return mix(fbm(vec2(a*k,y)),fbm(vec2((a-TAU)*k,y)),a/TAU+.5);}

// Speed lines round a centre: N wedges, each its own width, shade and dashes streaming outward.
// Returns (how much a line covers here, its shade 0..1, its id).
vec3 spokes(float r,float a,float n,float spin,float speed,float seed){
 float k=(a/TAU+.5+spin)*n,id=floor(k),f=fract(k);
 float w=mix(.10,.62,h1(id+seed));
 float on=aa(abs(f-.5)*2.-w,.08);
 float s=r*mix(1.1,2.4,h1(id+seed+3.))-Age*speed*mix(.7,1.4,h1(id+seed+7.))+h1(id+seed+11.)*9.;
 float dash=smoothstep(0.,.06,fract(s))*(1.-smoothstep(.62,.80,fract(s)));
 return vec3(on*dash,h1(id+seed+5.),id);
}

// 1: the lunge
vec4 lunge(vec2 q){
 float r=length(q),a=atan(q.y,q.x);
 vec3 col=mix(vec3(.075,.020,.018),vec3(.25,.065,.040),smoothstep(.15,1.7,r));
 // dark lines first (ink between the red), then the reds and red-browns, a few bright
 vec3 ink=spokes(r,a,110.,.13,1.6,40.);
 col=mix(col,vec3(.02,.004,.004),ink.x*smoothstep(.1,.5,r)*.75);
 vec3 s=spokes(r,a,150.,0.,3.2,0.);
 vec3 lc=mix(vec3(.50,.06,.045),vec3(.82,.20,.08),s.y);
 if(h1(s.z+21.)>.88)lc=vec3(1.,.52,.22);
 col=mix(col,lc,s.x*smoothstep(.12,.55,r)*.9);
 // teal streaks on the right
 vec3 t=spokes(r,a,70.,.37,4.,80.);
 float right=smoothstep(-.1,.75,cos(a));
 col=mix(col,mix(vec3(.10,.42,.38),vec3(.42,.86,.74),t.y),t.x*right*smoothstep(.35,.9,r)*.72);
 // the white ring sweeping round on the left: thick, its outer edge bright, its inner soft, broken here and there
 float R=mix(.95,1.45,1.-exp(-Age*3.));
 float band=r-R-.05*sin(a*5.+Age*2.);
 float ring=smoothstep(-.32,-.02,band)*(1.-smoothstep(.0,.05,band));
 float left=smoothstep(.15,-.75,cos(a));
 float broken=smoothstep(.15,.4,fbm(vec2(a*3.5,Age*.8)));
 col=mix(col,vec3(1.,.97,.90),ring*left*broken*.95);
 // a pale glow behind the centre (where it comes at the lens from)
 col+=vec3(.55,.18,.10)*exp(-r*2.6)*.6;
 return vec4(col,1.);
}

// 2: the side
vec4 side(vec2 q){
 vec2 d=normalize(vec2(1.,-.62)),n=vec2(-d.y,d.x);
 float x=dot(q,d),y=dot(q,n);
 float s=fbm(vec2(x*.55-Age*2.6,y*7.5));
 float s2=vnoise(vec2(x*1.4-Age*4.8,y*24.));
 float s3=vnoise(vec2(x*.9-Age*3.6,y*15.+3.));
 vec3 c0=vec3(.085,.055,.040),c1=vec3(.31,.19,.10),c2=vec3(.20,.23,.10),c3=vec3(.52,.36,.17);
 vec3 col=mix(c0,c1,smoothstep(.38,.78,s));
 col=mix(col,c2,smoothstep(.55,.82,s3)*.65);
 col=mix(col,c3,smoothstep(.78,.96,s2)*.55);
 col=mix(col,vec3(.03,.02,.015),smoothstep(.70,.95,1.-s2)*.45);
 // the fists' yellow light from the left, pulsing with every blow
 float lx=q.x+ScreenSize.x/ScreenSize.y;
 float pull=exp(-lx*1.15)*(.35+.9*Glow);
 col=mix(col,vec3(1.,.86,.36),clamp(pull*.75,0.,.92));
 col+=vec3(1.,.95,.7)*exp(-lx*3.)*Glow*.35;
 // gold dust glinting, more of it on the right
 vec2 g=q*13.+vec2(Age*1.8,-Age*.6);
 vec2 cell=floor(g),fp=fract(g)-.5;
 vec2 o=(h22(cell)-.5)*.6;
 float lit=step(.74,h2(cell+7.));
 float tw=.5+.5*sin(Age*17.+h2(cell)*31.);
 vec2 e=fp-o;
 float star=lit*tw*(aa(length(e)-.05,.03)+.7*aa(abs(e.x)-.008,.006)*aa(abs(e.y)-.22,.05)+.7*aa(abs(e.y)-.008,.006)*aa(abs(e.x)-.22,.05));
 col+=vec3(1.,.82,.38)*star*smoothstep(-.6,1.,q.x)*.9;
 return vec4(col,1.);
}

// 3: the front. Chunks laid out in log-polar cells, so each grows as it flies out (as near things do): each a
// jagged convex stone (a few edges round its own point), lit on one side, shaded on the other, inked in dark green round,
// the clip's green of the space between them showing, mottled light and deep.
float stone(vec2 p,vec2 id,out float lit){
 // its edges: 6 half-planes round its point, each its own way and distance
 float rot=h2(id+31.)*TAU,R=mix(.34,.5,h2(id+33.)),d=-9.;
 for(int j=0;j<6;j++){
  float an=rot+(float(j)+.6*(h2(id+vec2(j,41.))-.5))*TAU/6.;
  vec2 n=vec2(cos(an),sin(an));
  d=max(d,dot(p,n)-R*mix(.72,1.12,h2(id+vec2(j,47.))));
 }
 // lit across a line through it
 float sa=h2(id+53.)*TAU;
 lit=step(0.,dot(p,vec2(cos(sa),sin(sa))));
 return d;
}
vec4 front(vec2 q){
 float r=max(length(q),1e-3),a=atan(q.y,q.x);
 const float N=19.;
 vec2 g=vec2((a/TAU+.5)*N,log(r)*2.8-Age*1.3);
 vec2 ip=floor(g),fp=fract(g);
 float far=smoothstep(.16,.5,r);
 // (2.177.0, as the clip's) bright green, mottled deep and light, streaming out with the chunks
 float m=afbm(a,2.2,log(r)*2.6-Age*1.3);
 vec3 col=mix(vec3(.11,.27,.09),vec3(.47,.72,.30),smoothstep(.28,.78,m));
 col=mix(col,vec3(.62,.84,.42),smoothstep(.72,.95,afbm(a,5.,log(r)*6.-Age*2.1))*.45);
 float best=9.;vec3 rock=vec3(0);float ink=0.;
 for(int j=-1;j<=1;j++)for(int i=-1;i<=1;i++){
  vec2 c=vec2(i,j),id=ip+c;id.x=mod(id.x,N);
  if(h2(id+3.)<.12)continue;
  vec2 o=h22(id)*.6+.2;
  float lit;float d=stone(fp-c-o,id,lit);
  if(d<.02&&d<best){
   best=d;
   float shade=mix(.78,1.12,h2(id+5.));
   // light green, a little of the ground's blocks' colour in it (on grass, the clip's green)
   vec3 g0=mix(vec3(.55,.80,.38),Ground,.3)*shade;
   rock=mix(g0*.6,g0*1.18+vec3(.04),lit);
   // a lighter lip along its lit edges
   rock=mix(rock,g0*1.4+vec3(.08),lit*smoothstep(-.08,-.04,d)*(1.-smoothstep(-.03,-.014,d))*.55);
   ink=smoothstep(-.024,-.007,d);
  }
 }
 float on=(1.-smoothstep(-.004,.004,best))*far;
 col=mix(col,rock,on);
 col=mix(col,vec3(.04,.10,.03),ink*on*.85);
 // purple glints flashing on a few, as the blows land
 vec2 gc=floor(vec2(g.x*1.,g.y*1.));
 float gl=step(.93,h2(gc+vec2(floor(Age*14.),9.)))*far;
 col+=vec3(.78,.32,1.)*gl*smoothstep(.45,.0,length(fp-.5))*(.5+.8*Glow);
 // the white-yellow light of the blows round them, gathering for the last: a core and slow rays
 float rays=pow(max(0.,.5+.5*sin(a*23.+Age*.8)*sin(a*17.-Age*.5)),3.);
 col=mix(col,vec3(1.,.93,.55),clamp(Glow*(exp(-r*1.5)*1.1+rays*exp(-r*.55)*.55),0.,.95));
 col=mix(col,vec3(1.,1.,.92),clamp(Glow*exp(-r*3.2)*.8,0.,.9));
 return vec4(col,1.);
}

// 4: the blast
vec4 blast(vec2 q){
 float r=length(q),a=atan(q.y,q.x);
 vec3 base=mix(vec3(1.,.95,.70),vec3(.98,.74,.20),smoothstep(.0,1.9,r));
 vec3 s=spokes(r,a,96.,Age*.02,1.5,200.);
 float len=mix(.5,2.2,h1(s.z+201.));
 vec3 ray=mix(vec3(1.,.83,.32),vec3(1.,.99,.88),s.y);
 vec3 col=mix(base,ray,aa(abs(r-len*.5)-len*.5,.3)*s.x*.85);
 // a few darker amber rays between
 vec3 t=spokes(r,a,60.,-Age*.015,1.1,260.);
 col=mix(col,vec3(.93,.55,.10),t.x*smoothstep(.4,1.4,r)*.4);
 // the core, growing, and everything burning out to white
 col=mix(col,vec3(1.,1.,.97),exp(-r*mix(2.6,.55,Glow))*.9);
 col=mix(col,vec3(1.),smoothstep(.55,1.,Glow));
 // (2.177.0) coming out of the middle as Alpha grows (the clip's light: the middle first, the corners last, 2.05 out)
 float reach=Alpha*2.75;
 return vec4(col,1.-smoothstep(reach-.7,reach,r));
}

// 5: the shards: crystal facets filling the screen, flying apart from the middle (log-polar cells again), each a face
// of warm light or the ground's colour shading across, their edges bright on one side and dark on the other; a
// second, larger layer over the first, a little see-through.
vec3 facets(vec2 q,float n,float k,float speed,float seed,out float edge){
 float r=max(length(q),1e-3),a=atan(q.y,q.x);
 vec2 g=vec2((a/TAU+.5)*n,log(r)*k-Age*speed)+vec2(seed,0.);
 vec2 ip=floor(g),fp=fract(g);
 float d1=9.,d2=9.;vec2 best=vec2(0),bo=vec2(0);
 for(int j=-1;j<=1;j++)for(int i=-1;i<=1;i++){
  vec2 c=vec2(i,j),id=ip+c;id.x=mod(id.x,n);
  vec2 o=h22(id+seed)*.84+.08;float dd=length(c+o-fp);
  if(dd<d1){d2=d1;d1=dd;best=id;bo=c+o-fp;}else if(dd<d2)d2=dd;
 }
 edge=d2-d1;
 float h=h2(best+seed);
 vec3 col=h<.24?vec3(.98,.58,.16):h<.48?vec3(1.,.82,.30):h<.64?vec3(1.,.94,.74):h<.78?vec3(.97,1.,.90):mix(Ground*1.3+vec3(.12),vec3(1.,.9,.5),.35);
 if(h2(best+seed+19.)>.94)col=vec3(.52,.17,.07);
 vec2 dir=normalize(h22(best+seed+5.)-.5+1e-4);
 col*=.78+.42*clamp(dot(-bo,dir)*1.5+.5,0.,1.);
 return col;
}
vec4 shards(vec2 q){
 float e1,e2;
 vec3 back=facets(q,13.,2.2,1.6,0.,e1);
 back=mix(back,vec3(1.),(1.-smoothstep(0.,.04,e1))*.7);
 back=mix(back,back*.5,(1.-smoothstep(0.,.012,e1))*.5);
 vec3 front=facets(q*.6,7.,1.5,2.4,17.,e2);
 front=mix(front,vec3(1.),(1.-smoothstep(0.,.05,e2))*.8);
 vec3 col=mix(back,front,.42);
 // the middle burning white as it breaks, and the whole of it white as the rock closes (Glow: the boom)
 col=mix(col,vec3(1.,1.,.95),exp(-length(q)*2.2)*.6);
 col=mix(col,vec3(1.,.99,.93),Glow*.85);
 return vec4(col,Alpha);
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
 fragColor=vec4(c.rgb*tint.rgb,c.a*tint.a);
}
