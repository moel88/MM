#version 150
// The aura round X Chara the boss (2.137.0): a violet glow round the whole body torn across as a failing screen's picture,
// asked for as it is ("몸에 전체적으로 글리치 아우라가 둘러져 있게 만들어주고"). Premultiplied: it lays its violet over what
// is behind it and adds a little light.
uniform sampler2D MaskA;     // the stand (alpha: how solid)
uniform sampler2D MaskB;     // its user
uniform sampler2D Halo;      // both, blurred (half size): red the stand, green the user
uniform sampler2D Noise;     // tiling noise: red smooth, green finer
uniform vec2 Texel;          // one screen pixel
uniform float Scale;         // screen pixels a block, where the bearer is
uniform vec2 Anchor;         // the bearer on screen (pixels), so the pattern moves with it
uniform vec3 Phase;          // the flow of its three layers (texture units, wrapped)
uniform vec2 Gain;           // the stand's, its user's
uniform float Flare;         // 0..1: bursting into its pose
uniform float GlitchTime;    // seconds
in vec2 texCoord;
out vec4 fragColor;

vec3 tone(float heat){
    // deep violet out in the tongues, a brighter violet close to the body
    return mix(vec3(0.34,0.13,0.78),vec3(0.58,0.32,1.0),heat);
}
float hash(vec2 p){return fract(sin(dot(p,vec2(127.1,311.7)))*43758.5453);}
// The aura is a failing screen's: in bands a tenth of a block high, some of them thrown
// sideways 14 times a second (x: how far, pixels), and its light there split pink or cyan (y: -1, 0, 1); z: whether a
// band is out altogether this step.
vec3 glitch(vec2 px){
    float band=floor(px.y/max(Scale*0.1,2.0)),stp=floor(GlitchTime*14.0);
    float fit=step(0.66,hash(vec2(floor(GlitchTime/0.6),7.3)));
    float r=hash(vec2(band,stp)),r2=hash(vec2(band*1.7+3.1,stp+11.0));
    float on=step(0.8-0.3*fit,r);
    return vec3(on*(r2-0.5)*Scale*(0.35+0.5*fit),on*sign(r2-0.5),step(0.94,hash(vec2(band+5.0,stp*1.3))));
}
// The aura as it was before 2.191.0 (one soft glow, licking a little), torn across.
vec4 torn(vec2 px){
    vec3 gz=glitch(px);
    // (its edges in blocks of pixels there, as a screen's)
    float cell=max(Scale*0.045,1.0);px=(floor(px/cell)+0.5)*cell;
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
    // only outside the bodies
    vec2 glow=max(h*(0.55+0.9*f),h0*0.8)*(1.0-cov)*(1.0-cov.yx);
    vec2 amount=smoothstep(vec2(0.05),vec2(0.55),glow)*Gain*(1.0+0.6*Flare);
    float total=amount.x+amount.y;
    if(total<=0.002)return vec4(0.0);
    float heat=clamp(max(h0.x,h0.y)*1.4,0.0,1.0);
    float cover=min(total,1.0)*0.72*(1.0-gz.z);
    vec3 col=tone(heat);
    // a thrown band's light is split: pink one way, cyan the other
    if(gz.y>0.5)col=mix(col,vec3(1.0,0.25,0.84),0.7);else if(gz.y<-0.5)col=mix(col,vec3(0.2,0.92,1.0),0.6);
    return vec4(col*cover*1.25,cover);
}
void main(){
    vec4 o=torn(gl_FragCoord.xy);
    if(o.a<=0.002)discard;
    fragColor=o;
}
