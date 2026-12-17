#version 150
// The aura round a stand and its user (2.53.0): a violet glow wrapping each whole body, licking upwards in tongues that
// flow up out of it and flicker. It is violet all through, brightest along the body's edge, and nothing is drawn on the
// body itself: no white rim ("몸에 흰색 테두리는 없애고"). Premultiplied: it lays its violet over what is behind it and
// adds a little light, never so much that it burns to white.
// And the sky-blue glow of a body using a skill with a cutscene (2.65.0, "몸 전체가 하늘색으로 빛이 나야하는 쪽에
// 가까움 그러니까 몸 색깔을 바꾸는건 X"): sky-blue light spreading out round its whole outline, palest and brightest
// right at it, mostly added light, and along the body's edges just inside its outline a little light (as a light behind
// it would cast); the body's own colours are left as they are.
uniform sampler2D MaskA;     // the stands (alpha: how solid)
uniform sampler2D MaskB;     // their users
uniform sampler2D MaskC;     // the bodies glowing sky blue
uniform sampler2D Halo;      // all three, blurred: red the stands, green the users, the glowing blue (wide) and alpha (close) (half size)
uniform sampler2D Wide;      // (2.191.0) the stands (red) and their users (green) blurred wide (quarter size): which way the bodies lie, how much body feeds a flame from below, and where the marks drift
uniform sampler2D Noise;     // tiling noise: red smooth, green finer
uniform vec2 Texel;          // one screen pixel
uniform float Scale;         // screen pixels a block, where the bearers are
uniform vec2 Anchor;         // the stand on screen (pixels), so the flames move with it
uniform vec3 Phase;          // the flow of the three layers of flame (texture units, wrapped)
uniform vec2 Gain;           // the stands', their users'
uniform float Flare;         // 0..1: bursting into its pose
uniform float Front;         // 1 when the users are nearer the camera than the stands, 0 when the stands are
uniform float Glow;          // 1 when any body glows sky blue
uniform vec4 GlitchBox;      // the screen box (pixels) of those whose aura glitches (2.137.0, X Chara the boss); empty if x1<x0
uniform float GlitchTime;    // seconds
uniform vec4 GoldBox;        // the screen box (pixels) of those whose aura is golden (2.146.0, Gold Experience and its user); empty if x1<x0
uniform vec4 PinkBox;        // the screen box (pixels) of those whose aura is pink (2.170.0, Crazy Diamond and its user); empty if x1<x0
uniform vec4 YellowBox;      // the screen box (pixels) of the pink ones gone yellow (2.172.0, Crazy Diamond's restoration mode); empty if x1<x0
uniform vec4 BlueBox;        // the screen box (pixels) of those whose aura is blue (2.190.0, Stone Free and its user); empty if x1<x0
uniform float Yellow;        // how far they have turned yellow (0 to 1: the most turned of them)
in vec2 texCoord;
out vec4 fragColor;

vec3 tone(float heat){
    // deep violet out in the tongues, a brighter violet close to the body
    return mix(vec3(0.34,0.13,0.78),vec3(0.58,0.32,1.0),heat);
}
float hash(vec2 p){return fract(sin(dot(p,vec2(127.1,311.7)))*43758.5453);}
// Within the glitch's box the aura is a failing screen's: in bands a tenth of a block high, some of them thrown
// sideways 14 times a second (x: how far, pixels), and its light there split pink or cyan (y: -1, 0, 1); z: whether a
// band is out altogether this step.
vec3 glitch(vec2 px){
    if(GlitchBox.z<GlitchBox.x||px.x<GlitchBox.x||px.x>GlitchBox.z||px.y<GlitchBox.y||px.y>GlitchBox.w)return vec3(0.0);
    float band=floor(px.y/max(Scale*0.1,2.0)),stp=floor(GlitchTime*14.0);
    float fit=step(0.66,hash(vec2(floor(GlitchTime/0.6),7.3)));
    float r=hash(vec2(band,stp)),r2=hash(vec2(band*1.7+3.1,stp+11.0));
    float on=step(0.8-0.3*fit,r);
    return vec3(on*(r2-0.5)*Scale*(0.35+0.5*fit),on*sign(r2-0.5),step(0.94,hash(vec2(band+5.0,stp*1.3))));
}
// The aura as it was before 2.191.0 (one soft glow, licking a little): kept for the glitching one (X Chara the boss), whose
// torn glow was asked for as it is.
vec4 torn(vec2 px){
    vec2 px0=px;
    vec3 gz=glitch(px);
    // (its edges in blocks of pixels there, as a screen's)
    if(GlitchBox.z>=GlitchBox.x&&px.x>=GlitchBox.x&&px.x<=GlitchBox.z&&px.y>=GlitchBox.y&&px.y<=GlitchBox.w){float cell=max(Scale*0.045,1.0);px=(floor(px/cell)+0.5)*cell;}
    px.x+=gz.x;
    // the flames' pattern in blocks round the bearers, flowing upwards
    vec2 q=(px-Anchor)/max(Scale,1.0);
    float n1=texture(Noise,q*vec2(0.55,0.32)+vec2(0.0,-Phase.x)).r;
    float n2=texture(Noise,q*vec2(1.1,0.7)+vec2(0.37,-Phase.y)).g;
    float n3=texture(Noise,q*vec2(2.4,1.6)+vec2(0.71,-Phase.z)).r;
    float f=n1*0.55+n2*0.3+n3*0.15;
    // the glow at a point rises from the body below it: further where the flicker is high (a tongue), swaying
    float lift=Scale*(0.04+0.32*f*f);
    float sway=Scale*0.07*(n2-0.5);
    vec2 h=texture(Halo,(px+vec2(sway,-lift))*Texel).rg;
    vec2 h0=texture(Halo,px*Texel).rg;
    vec2 m=vec2(texture(MaskA,texCoord).a,texture(MaskB,texCoord).a);
    vec2 cov=smoothstep(vec2(0.02),vec2(0.18),m);
    // only outside the bodies, and the one further back keeps its glow off the nearer one's body
    vec2 behind=vec2(Front,1.0-Front);
    vec2 overNear=behind*vec2(cov.y,cov.x);
    vec2 glow=max(h*(0.55+0.9*f),h0*0.8)*(1.0-cov)*(1.0-overNear);
    vec2 amount=smoothstep(vec2(0.05),vec2(0.55),glow)*Gain*(1.0+0.6*Flare);
    float total=amount.x+amount.y;
    if(total<=0.002)return vec4(0.0);
    float heat=clamp(max(h0.x,h0.y)*1.4,0.0,1.0);
    float cover=min(total,1.0)*0.72*(1.0-gz.z);
    vec3 col=tone(heat);
    // Gold Experience's and its user's: deep amber out in the tongues, a bright yellow gold close to the body
    if(GoldBox.z>=GoldBox.x&&px0.x>=GoldBox.x&&px0.x<=GoldBox.z&&px0.y>=GoldBox.y&&px0.y<=GoldBox.w)col=mix(vec3(1.0,0.64,0.07),vec3(1.0,0.87,0.32),heat);
    // Crazy Diamond's and its user's: a deep magenta out in the tongues, a bright pink close to the body (the pink of its body)
    if(PinkBox.z>=PinkBox.x&&px0.x>=PinkBox.x&&px0.x<=PinkBox.z&&px0.y>=PinkBox.y&&px0.y<=PinkBox.w)col=mix(vec3(0.86,0.16,0.62),vec3(1.0,0.52,0.86),heat);
    // (2.190.0) Stone Free's and its user's: a deep blue out in the tongues, a bright sky blue close to the body (the blue of its body)
    if(BlueBox.z>=BlueBox.x&&px0.x>=BlueBox.x&&px0.x<=BlueBox.z&&px0.y>=BlueBox.y&&px0.y<=BlueBox.w)col=mix(vec3(0.10,0.36,0.95),vec3(0.45,0.82,1.0),heat);
    // (2.172.0) in its restoration mode: the restoring light's yellow, a deep lemon out in the tongues, a pale one close to the body
    if(YellowBox.z>=YellowBox.x&&px0.x>=YellowBox.x&&px0.x<=YellowBox.z&&px0.y>=YellowBox.y&&px0.y<=YellowBox.w)col=mix(col,mix(vec3(0.95,0.78,0.06),vec3(1.0,0.95,0.42),heat),Yellow);
    // a thrown band's light is split: pink one way, cyan the other
    if(gz.y>0.5)col=mix(col,vec3(1.0,0.25,0.84),0.7);else if(gz.y<-0.5)col=mix(col,vec3(0.2,0.92,1.0),0.6);
    return vec4(col*cover*1.25,cover);
}
bool within(vec4 box,vec2 p){return box.z>=box.x&&p.x>=box.x&&p.x<=box.z&&p.y>=box.y&&p.y<=box.w;}
// (2.193.0) The aura of a stand and its user: a small flame, not an outline of the body. (2.192.0 laid a flat pale band
// along the silhouette with a line at its edge: "누끼딴거같이 생겼고 색이 칙칙해", the user said.) Its light has no edge
// anywhere: it runs out softly from a bright heart against the body to nothing, in vivid tones (never white, never on a
// body). And it does not follow the silhouette: tongues rise over the head and shoulders, licks peel up and away from
// the body's sides one after another, and a flame is fed by the body below it, so it is slight at the feet and full at
// the top; between the tongues only a faint thin light is left. Still small (the tallest tongue half a block). Each
// stand's own small mark drifts in it, round the body and never left behind: Star Platinum's stars, Gold Experience's
// motes of life, Crazy Diamond's diamonds, Stone Free's fine threads.
// one smooth noise, four cells to a unit and tiling by the unit (so the wrapped flows run through it without a seam)
float wave(vec2 p){
    p*=4.0;
    vec2 i=floor(p),f=fract(p);f=f*f*(3.0-2.0*f);
    vec2 a=mod(i,4.0),b=mod(i+1.0,4.0);
    return mix(mix(hash(vec2(a.x,a.y)),hash(vec2(b.x,a.y)),f.x),mix(hash(vec2(a.x,b.y)),hash(vec2(b.x,b.y)),f.x),f.y);
}
vec4 flames(vec2 px){
    // whose it is: 0 Star Platinum's violet, 1 Gold Experience's gold, 2 Crazy Diamond's pink, 3 Stone Free's blue
    int kind=0;
    vec3 deep=vec3(0.36,0.10,0.92),main=vec3(0.52,0.24,1.0),lite=vec3(0.68,0.46,1.0),mark=vec3(0.88,0.84,1.0);
    // how high the wisps reach (blocks), how many across a block, how far they sway
    float high=0.50,across=0.95,lean=0.50;
    if(within(GoldBox,px)){kind=1;deep=vec3(1.0,0.40,0.02);main=vec3(1.0,0.70,0.06);lite=vec3(1.0,0.88,0.28);mark=vec3(1.0,0.96,0.72);high=0.42;across=0.78;lean=0.60;}
    if(within(PinkBox,px)){kind=2;deep=vec3(0.86,0.08,0.62);main=vec3(1.0,0.28,0.74);lite=vec3(1.0,0.54,0.86);mark=vec3(1.0,0.88,0.95);high=0.46;across=0.86;lean=0.50;}
    if(within(BlueBox,px)){kind=3;deep=vec3(0.05,0.22,0.95);main=vec3(0.08,0.50,1.0);lite=vec3(0.34,0.76,1.0);mark=vec3(0.80,0.96,1.0);high=0.48;across=1.05;lean=0.70;}
    // (2.172.0) in its restoration mode: the restoring light's yellow
    if(within(YellowBox,px)){deep=mix(deep,vec3(1.0,0.58,0.02),Yellow);main=mix(main,vec3(1.0,0.84,0.08),Yellow);lite=mix(lite,vec3(1.0,0.94,0.36),Yellow);mark=mix(mark,vec3(1.0,0.98,0.76),Yellow);}
    float S=max(Scale,1.0);
    vec2 q=(px-Anchor)/S;
    // which way the bodies lie from here (the wide glow rises towards them): tongues at a body's side flare outwards
    float e=S*0.09;
    vec2 wl=texture(Wide,(px-vec2(e,0.0))*Texel).rg,wr=texture(Wide,(px+vec2(e,0.0))*Texel).rg;
    float lft=max(wl.x,wl.y),rgt=max(wr.x,wr.y),w0=0.5*(lft+rgt);
    float toward=clamp((rgt-lft)/(lft+rgt+0.06)*2.5,-1.0,1.0)*smoothstep(0.03,0.12,w0);
    // two layers of flame, the inner one shorter and quicker: one smooth noise each, drawn out upwards and flowing up,
    // folded so its crests are the tongues' fine tips; each tongue leans as it rises
    float n1=wave(q*vec2(across,0.22)+vec2(0.0,-Phase.x)),l1=wave(q*vec2(across*0.5,0.12)+vec2(0.43,-Phase.x));
    float n2=wave(q*vec2(across*1.45,0.34)+vec2(0.61,-Phase.y)),l2=wave(q*vec2(across*0.7,0.20)+vec2(0.17,-Phase.y));
    float t1=clamp((0.72-abs(2.0*n1-1.0))/0.72,0.0,1.0),t2=clamp((0.72-abs(2.0*n2-1.0))/0.72,0.0,1.0);
    float burst=1.0+0.25*Flare;
    // at a body's side the tongues are licks peeling up and away from it, one after another up its height (each
    // swells as it rises and ends in a tip); over its top they rise straight
    float flank=smoothstep(0.25,0.90,abs(toward)),sgn=sign(toward);
    // a flame is fed by the body below it: slight at the feet, fuller up the body, fullest over the shoulders and head
    vec2 fed=texture(Wide,(px+vec2(toward*S*0.10,-S*0.50))*Texel).rg;
    float rise=smoothstep(0.08,0.70,max(fed.x,fed.y));
    float sa=fract(q.y*1.3-Phase.x*2.0+0.37*sgn),sb=fract(q.y*2.1-Phase.y+0.11-0.23*sgn);
    float ka=pow(sa,1.3)*smoothstep(1.0,0.68,sa)*1.25*(0.35+0.65*wave(vec2(0.37+0.21*sgn,q.y*0.40)+vec2(0.0,-Phase.x)));
    float kb=pow(sb,1.3)*smoothstep(1.0,0.68,sb)*1.25*(0.30+0.70*wave(vec2(0.83-0.17*sgn,q.y*0.55)+vec2(0.0,-Phase.y)));
    float lick=max(ka,0.75*kb)*(0.30+0.70*rise);
    float e1=pow(t1,1.25)*(0.45+0.55*l1)*(1.0-0.75*flank)*(0.25+0.75*rise),e2=pow(t2,1.25)*(0.45+0.55*l2)*(1.0-0.75*flank)*(0.25+0.75*rise);
    float lift1=S*high*burst*e1,lift2=S*high*0.55*burst*e2;
    float out1=S*high*burst*0.50*lick*flank,out2=out1*0.5;
    vec2 off1=vec2(lift1*lean*(l1-0.5)+toward*(0.30*lift1+out1),-(lift1+0.45*out1));
    vec2 off2=vec2(lift2*lean*(l2-0.5)+toward*(0.30*lift2+out2),-(lift2+0.45*out2));
    // the bodies' close glow, below this point for each layer, and here
    vec2 hug=texture(Halo,px*Texel).rg;
    vec2 back=texture(Halo,(px+off1)*Texel).rg;
    vec2 fore=texture(Halo,(px+off2)*Texel).rg;
    vec2 m=vec2(texture(MaskA,texCoord).a,texture(MaskB,texCoord).a);
    vec2 cov=smoothstep(vec2(0.02),vec2(0.18),m);
    // only outside the bodies, a stand's and its user's alike: neither's light is drawn on the other
    float keep=(1.0-cov.x)*(1.0-cov.y);
    // a stand's and its user's are one shape where they meet (the users' a little smaller, and fainter)
    vec2 size=vec2(1.0,0.86);
    vec2 gain=Gain*(1.0+0.25*Flare);
    float vb=max(back.x*size.x,back.y*size.y),vf=max(fore.x*size.x,fore.y*size.y),vh=max(hug.x*size.x,hug.y*size.y);
    float whose=(back.x+hug.x+0.0005)/(back.x+hug.x+back.y+hug.y+0.001),strength=mix(gain.y,gain.x,whose)*keep;
    // a flame, not an outline: where a tongue passes, its light runs out softly from a bright heart to nothing (no edge
    // anywhere); between the tongues there is only a thin light against the body
    float open1=smoothstep(0.0,0.22,max(e1,lick*flank));
    float lo=mix(0.24,0.03,open1);
    float body=smoothstep(lo,lo+0.48,vb);
    float heart=smoothstep(0.30,0.62,vf)*smoothstep(0.0,0.20,max(e2,lick*flank));
    heart=max(heart,smoothstep(0.42,0.60,vh)*open1);
    vec3 col=mix(deep,main,smoothstep(0.10,0.85,body));
    col=mix(col,lite,0.85*heart*body);
    // the tongues are the light; what lies between them is faint
    float glow=mix(0.42,1.0,open1);
    float cover=min(0.95*pow(body,1.5)*glow*strength,1.0);
    // it is light: it adds to what is behind it as well as covering it
    vec3 rgb=col*cover*(1.0+0.20*body);
    float v=max(vb,vh);
    // where its mark may drift: in the flames and a little above them
    vec2 room=texture(Wide,(px+vec2(0.0,-S*high*0.6*burst))*Texel).rg;
    float there=smoothstep(0.05,0.20,max(max(room.x*gain.x,room.y*gain.y),v))*keep;
    if(there>0.004){
        float mk=0.0,tone=0.0;
        if(kind==0){
            // Star Platinum: small four-pointed stars that open and close as they rise
            float g=0.24,col0=floor(q.x/g);
            float h1=hash(vec2(col0,3.7)),h2=hash(vec2(col0,9.1)),h3=hash(vec2(col0,17.3));
            float fy=1.3+0.7*h2,s=fract(q.y*fy-Phase.y+h1);
            vec2 d=abs(vec2((fract(q.x/g)-0.5)*g-(h3-0.5)*0.10,(s-0.5)/fy));
            float pulse=sin(3.14159*s);pulse*=pulse;
            float r=(0.030+0.030*h3)*pulse,aa=1.1/S;
            float star=pow(d.x,0.5)+pow(d.y,0.5),lim=pow(max(r,1e-4),0.5);
            mk=step(0.40,h2)*(1.0-smoothstep(lim,lim+pow(aa,0.5)*0.30,star))*step(0.006,r);
            tone=1.0-smoothstep(lim*0.50,lim*0.60,star);
        }else if(kind==1){
            // Gold Experience: round motes of life drifting up
            float g=0.22,col0=floor(q.x/g);
            float h1=hash(vec2(col0,5.3)),h2=hash(vec2(col0,11.9)),h3=hash(vec2(col0,23.1));
            float fy=0.90+0.5*h2,s=fract(q.y*fy-Phase.x*(1.0+step(0.5,h1))+h1);
            vec2 d=vec2((fract(q.x/g)-0.5)*g-0.05*sin(6.2832*(Phase.x+h2)+q.y*2.4),(s-0.5)/fy);
            float r=(0.012+0.014*h3)*smoothstep(0.0,0.2,s)*smoothstep(1.0,0.55,s),aa=1.1/S,dist=length(d);
            mk=step(0.35,h3)*(1.0-smoothstep(r,r+aa,dist))*step(0.003,r);
            tone=1.0-smoothstep(r*0.45,r*0.45+aa,dist);
        }else if(kind==2){
            // Crazy Diamond: small diamonds that catch the light as they rise
            float g=0.25,col0=floor(q.x/g);
            float h1=hash(vec2(col0,7.7)),h2=hash(vec2(col0,13.3)),h3=hash(vec2(col0,29.9));
            float fy=1.4+0.7*h2,s=fract(q.y*fy-Phase.y+h1);
            vec2 d=abs(vec2((fract(q.x/g)-0.5)*g-(h3-0.5)*0.10,(s-0.5)/fy));
            float pulse=sin(3.14159*s);pulse*=pulse;
            float r=(0.020+0.018*h3)*pulse,aa=1.1/S;
            float gem=d.x*1.5+d.y;
            mk=step(0.40,h2)*(1.0-smoothstep(r,r+aa,gem))*step(0.004,r);
            tone=1.0-smoothstep(r*0.40,r*0.40+aa,gem);
        }else{
            // Stone Free: fine threads winding up out of it, in lengths
            float g=0.17,col0=floor(q.x/g);
            float h1=hash(vec2(col0,2.9)),h2=hash(vec2(col0,15.7)),h3=hash(vec2(col0,31.3));
            float x=(0.5+0.28*sin(q.y*(5.0+2.0*h2)+6.2832*(Phase.y+h1)))*g;
            float s=fract(q.y*(0.50+0.3*h3)-Phase.x*2.0+h2);
            float run=smoothstep(0.0,0.10,s)*smoothstep(0.50,0.34,s);
            float half_=max(0.005,0.5/S)*run,aa=1.0/S;
            mk=0.6*step(0.60,h3)*(1.0-smoothstep(half_,half_+aa,abs(fract(q.x/g)*g-x)))*step(0.02,run);
            tone=run*0.5;
        }
        mk*=min(there,1.0)*min(strength,1.0);
        vec3 mcol=mix(lite,mark,tone);
        rgb=mix(rgb,mcol,mk*0.90);cover=max(cover,mk*0.90);
    }
    return vec4(rgb,cover);
}
vec4 aura(vec2 px){
    // the glitching one's aura is the torn glow it was given; every other is flames
    if(within(GlitchBox,px))return torn(px);
    return flames(px);
}
vec4 sky(vec2 px){
    if(Glow<=0.0)return vec4(0.0);
    float cov=smoothstep(0.02,0.18,texture(MaskC,texCoord).a);
    vec4 h=texture(Halo,px*Texel);
    float wide=h.b,close=h.a;
    if(wide<=0.003&&close<=0.003)return vec4(0.0);
    vec3 sky=vec3(0.45,0.84,1.0),pale=vec3(0.84,0.97,1.0);
    // outside the body: a broad soft light all round it, and a brighter, paler one close to its outline
    float out1=smoothstep(0.0,0.32,wide)*(1.0-cov);
    float out2=smoothstep(0.1,0.5,close)*(1.0-cov);
    // on the body, only just inside its outline: light along its edges (as a light behind it would), its own colours
    // left as they are everywhere else
    float rim=cov*(1.0-smoothstep(0.55,0.92,close))*smoothstep(0.02,0.3,close);
    vec3 col=sky*(1.15*out1+0.35*rim)+mix(sky,pale,0.65)*(0.95*out2);
    return vec4(col,0.26*out1+0.2*out2);
}
void main(){
    vec2 px=gl_FragCoord.xy;
    vec4 au=aura(px),gl=sky(px);
    // the glow over the aura
    vec4 o=vec4(gl.rgb+au.rgb*(1.0-gl.a),gl.a+au.a*(1.0-gl.a));
    if(o.a<=0.002&&o.r+o.g+o.b<=0.006)discard;
    fragColor=o;
}
