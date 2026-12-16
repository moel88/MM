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
uniform sampler2D Wide;      // (2.191.0) the stands (red) and their users (green) blurred wide: what the flames rise out of (quarter size)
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
// (2.191.0) The aura of a stand and its user: flames in three flat tones, each inside the last and shorter (deep out at
// the tips, the stand's colour, a bright one close to the body), cut crisp, with a dark line of the same colour round
// them and a soft light of it beyond; never white, never on a body. They rise out of the body: the wide glow is read
// below each point, further below where a tongue of the upward-flowing noise passes. And each stand's own mark drifts
// in it, round the body and never left behind: Star Platinum's rising streaks, Gold Experience's motes of life,
// Crazy Diamond's four-pointed glints, Stone Free's threads.
vec4 flames(vec2 px){
    // whose it is: 0 Star Platinum's violet, 1 Gold Experience's gold, 2 Crazy Diamond's pink, 3 Stone Free's blue
    int kind=0;
    vec3 deep=vec3(0.25,0.07,0.66),main=vec3(0.47,0.21,0.97),lite=vec3(0.64,0.40,1.0),mark=vec3(0.82,0.66,1.0);
    // how high the tongues reach (blocks), how many across a block, how far they sway, how jagged their edge
    float high=0.74,across=0.90,lean=0.07,jag=0.10;
    if(within(GoldBox,px)){kind=1;deep=vec3(0.93,0.45,0.02);main=vec3(1.0,0.69,0.08);lite=vec3(1.0,0.89,0.38);mark=vec3(1.0,0.95,0.62);high=0.64;across=0.60;lean=0.10;jag=0.07;}
    if(within(PinkBox,px)){kind=2;deep=vec3(0.74,0.08,0.52);main=vec3(0.97,0.30,0.75);lite=vec3(1.0,0.62,0.90);mark=vec3(1.0,0.82,0.95);high=0.68;across=0.75;lean=0.07;jag=0.08;}
    if(within(BlueBox,px)){kind=3;deep=vec3(0.05,0.22,0.82);main=vec3(0.15,0.50,1.0);lite=vec3(0.50,0.84,1.0);mark=vec3(0.74,0.94,1.0);high=0.72;across=1.05;lean=0.12;jag=0.09;}
    // (2.172.0) in its restoration mode: the restoring light's yellow
    if(within(YellowBox,px)){deep=mix(deep,vec3(0.90,0.60,0.02),Yellow);main=mix(main,vec3(0.98,0.82,0.10),Yellow);lite=mix(lite,vec3(1.0,0.95,0.45),Yellow);mark=mix(mark,vec3(1.0,0.98,0.72),Yellow);}
    float S=max(Scale,1.0);
    vec2 q=(px-Anchor)/S;
    // the tongues: smooth noise drawn out upwards, flowing up at about a block and a half a second; their tips sharp
    // (the crests of a second one, folded)
    float n1=texture(Noise,q*vec2(across,0.20)+vec2(0.0,-Phase.x)).a;
    float fold=texture(Noise,q*vec2(across*0.85,0.16)+vec2(0.43,-Phase.x)).a;
    float n2=texture(Noise,q*vec2(across*2.3,0.55)+vec2(0.37,-Phase.y)).a;
    float ridge=1.0-abs(2.0*fold-1.0);
    float f=ridge*0.50+n1*0.34+n2*0.16;
    float tongue=smoothstep(0.42,0.92,f);
    float burst=1.0+0.45*Flare;
    float lift=S*high*burst*(0.08+0.92*tongue*tongue);
    float sway=S*lean*(n2-0.5)*(0.4+tongue);
    float edge=jag*(n2-0.5);
    // the bodies' wide glow below this point: the flames' three tones, the inner ones shorter
    vec2 w0=texture(Wide,px*Texel).rg;
    vec2 e1=texture(Wide,(px+vec2(sway,-lift))*Texel).rg;
    vec2 e2=texture(Wide,(px+vec2(sway*0.8,-lift*0.70))*Texel).rg;
    // (the innermost out of the close glow: a thin bright core along the body)
    vec2 e3=texture(Halo,(px+vec2(sway*0.5,-lift*0.30))*Texel).rg;
    // (their edges jagged only where there is glow to cut)
    e1+=edge*smoothstep(vec2(0.0),vec2(0.07),e1);e2+=edge*0.9*smoothstep(vec2(0.0),vec2(0.14),e2);e3+=edge*0.8*smoothstep(vec2(0.0),vec2(0.2),e3);
    vec2 m=vec2(texture(MaskA,texCoord).a,texture(MaskB,texCoord).a);
    vec2 cov=smoothstep(vec2(0.02),vec2(0.18),m);
    // only outside the bodies, a stand's and its user's alike: neither's flames are drawn on the other
    vec2 keep=vec2((1.0-cov.x)*(1.0-cov.y));
    // a stand's and its user's flames are one shape where they meet (the users' a little smaller, and fainter)
    vec2 size=vec2(1.0,0.86);
    float a1=max(e1.x*size.x*keep.x,e1.y*size.y*keep.y),a2=max(e2.x*size.x,e2.y*size.y),a3=max(e3.x*size.x,e3.y*size.y);
    float w1=max(fwidth(a1),0.0015)*0.8,w2=max(fwidth(a2),0.0015)*0.8,w3=max(fwidth(a3),0.0015)*0.8;
    vec2 gain=Gain*(1.0+0.25*Flare);
    float whose=(e1.x+0.0005)/(e1.x+e1.y+0.001),strength=mix(gain.y,gain.x,whose);
    float outer=smoothstep(0.060-w1,0.060+w1,a1)*strength;
    float mid=smoothstep(0.185-w2,0.185+w2,a2)*step(0.001,outer),inner=smoothstep(0.150-w3,0.150+w3,a3)*step(0.001,outer);
    // the dark line round them: just inside the outer tone's edge
    float rim=(1.0-smoothstep(0.074-w1,0.074+w1,a1))*step(0.001,outer);
    vec3 col=mix(mix(deep,main,mid),lite,inner);
    float cover=min(outer,1.0)*mix(mix(0.74,0.84,mid),0.90,inner);
    col=mix(col,deep*0.50,rim*0.85);cover=max(cover,rim*0.80*min(outer,1.0));
    vec3 rgb=col*cover;
    // the soft light beyond them (added light only)
    vec2 soft=smoothstep(vec2(0.0),vec2(0.42),max(w0,e1*0.55))*keep*gain;
    rgb+=main*0.42*max(soft.x,soft.y)*(1.0-0.6*cover);
    // where its mark may drift: the space the flames fill, smoothly
    vec2 room=texture(Wide,(px+vec2(0.0,-S*high*0.5*burst))*Texel).rg;
    vec2 space=smoothstep(vec2(0.02),vec2(0.11),max(room,w0))*keep*gain;
    float there=max(space.x,space.y);
    if(there>0.004){
        float mk=0.0,tone=0.0;
        if(kind==0){
            // Star Platinum: thin streaks shooting up through it, their heads brightest
            float cw=0.11,col0=floor(q.x/cw),u=fract(q.x/cw)-0.5;
            float h1=hash(vec2(col0,3.7)),h2=hash(vec2(col0,9.1)),h3=hash(vec2(col0,17.3));
            float s=fract(q.y*(0.24+0.16*h2)-Phase.y*(1.0+step(0.5,h3))+h1);
            float len=0.16,body=smoothstep(0.0,len,s)*step(s,len);
            float half_=max((0.05+0.08*body)*body,0.7/(S*cw))*step(0.02,body),aa=1.2/(S*cw);
            mk=min(outer,1.0)*step(0.5,h3)*(1.0-smoothstep(half_,half_+aa,abs(u+(h2-0.5)*0.5)));
            tone=body*body;
        }else if(kind==1){
            // Gold Experience: round motes of life drifting up, each with a darker ring
            float g=0.27,col0=floor(q.x/g);
            float h1=hash(vec2(col0,5.3)),h2=hash(vec2(col0,11.9)),h3=hash(vec2(col0,23.1));
            float fy=0.80+0.5*h2,s=fract(q.y*fy-Phase.x*(1.0+step(0.5,h1))+h1);
            vec2 d=vec2((fract(q.x/g)-0.5)*g-0.07*sin(6.2832*(Phase.x+h2)+q.y*2.4),(s-0.5)/fy);
            float r=(0.022+0.026*h3)*smoothstep(0.0,0.2,s)*smoothstep(1.0,0.55,s),aa=1.1/S,dist=length(d);
            mk=step(0.30,h3)*(1.0-smoothstep(r,r+aa,dist))*step(0.004,r);
            tone=1.0-smoothstep(r*0.50,r*0.50+aa,dist);
        }else if(kind==2){
            // Crazy Diamond: four-pointed glints that swell and close as they rise
            float g=0.31,col0=floor(q.x/g);
            float h1=hash(vec2(col0,7.7)),h2=hash(vec2(col0,13.3)),h3=hash(vec2(col0,29.9));
            float fy=1.5+0.8*h2,s=fract(q.y*fy-Phase.y+h1);
            vec2 d=abs(vec2((fract(q.x/g)-0.5)*g-(h3-0.5)*0.12,(s-0.5)/fy*0.72));
            float pulse=sin(3.14159*s);pulse*=pulse;
            float r=(0.05+0.05*h3)*pulse,aa=1.1/S;
            float star=pow(d.x,0.55)+pow(d.y,0.55),lim=pow(max(r,1e-4),0.55);
            mk=step(0.36,h2)*(1.0-smoothstep(lim,lim+pow(aa,0.55)*0.35,star))*step(0.006,r);
            tone=1.0-smoothstep(lim*0.55,lim*0.62,star);
        }else{
            // Stone Free: threads winding up out of it, in lengths
            float g=0.19,col0=floor(q.x/g);
            float h1=hash(vec2(col0,2.9)),h2=hash(vec2(col0,15.7)),h3=hash(vec2(col0,31.3));
            float x=(0.5+0.30*sin(q.y*(4.2+2.0*h2)+6.2832*(Phase.y+h1)))*g;
            float s=fract(q.y*(0.34+0.2*h3)-Phase.x*2.0+h2);
            float run=smoothstep(0.0,0.10,s)*smoothstep(0.62,0.44,s);
            float half_=max(0.011,0.75/S)*run,aa=1.0/S;
            mk=step(0.34,h3)*(1.0-smoothstep(half_,half_+aa,abs(fract(q.x/g)*g-x)))*step(0.02,run);
            tone=run;
        }
        mk*=min(there,1.0);
        vec3 mcol=mix(lite,mark,tone);
        rgb=mix(rgb,mcol,mk*0.92);cover=max(cover,mk*0.92);
    }
    return vec4(rgb*1.12,cover);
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
