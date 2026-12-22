// What every stand's haze shares (2.233.0): where a point is from the bodies, and the clock. A haze is light round the
// whole of a stand and its user, on the screen, never on a body; its pattern is measured in blocks round the stand, so it
// keeps its size as the stand comes nearer and goes where it goes. Premultiplied.
uniform sampler2D MaskA;     // the stand (alpha: how solid)
uniform sampler2D MaskB;     // its user
uniform sampler2D MaskF;     // (2.223.0) every stand and user whole and solid, hidden or not (alpha: something of them there)
uniform sampler2D Halo;      // the two blurred close (half size): red the stand, green its user
uniform sampler2D Wide;      // and wide (quarter size)
uniform sampler2D Noise;     // tiling noise: red smooth, green finer, blue ridged, alpha coarse
uniform vec2 Texel;          // one screen pixel
uniform float Scale;         // screen pixels a block, where the stand is
uniform vec2 Anchor;         // the stand on the screen (pixels)
uniform float Clock;         // 0..1, once round in 240 seconds
uniform float Seed;          // 0..1, this stand's and its user's own
uniform float Round;         // how far the camera has gone round the stand (blocks, where the haze lies): its pattern goes by as it does
uniform vec2 Gain;           // the stand's, its user's
uniform float Flare;         // 0..1: bursting into its pose
uniform float Turned;        // 0..1: turned to its other colour (Crazy Diamond's restoration mode)
uniform vec4 Room;           // the box on the screen it is drawn in (pixels: left, low, right, high; far off where it is all of the screen)
in vec2 texCoord;
out vec4 fragColor;

const float TAU=6.2831853;
const float REACH=0.17,WIDE=0.42; // StandAuraLayer.REACH, WIDE
// Where something that goes round a whole number of times (k) while the clock goes round once is in its round, 0 to 1.
float turn(float k){return fract(Clock*k);}
float turn(float k,float o){return fract(Clock*k+o);}
// Which round it is in (0 to k-1).
float round_(float k,float o){return mod(floor(Clock*k+o),k);}
float hash(vec2 p){return fract(sin(dot(p,vec2(127.1,311.7)))*43758.5453);}
vec2 hash2(vec2 p){return vec2(hash(p),hash(p+vec2(37.7,11.3)));}
// Where in the haze's pattern a point is (blocks), from its place beside the stand.
vec2 pattern(vec2 q){return q+vec2(Seed*9.0+Round,0.0);}
// How far from a body (blocks) a blur of it that reaches so far says a point is: half of it at the outline, less and less out.
float away(float v,float reach){
    float l=-log(clamp(2.0*v,1e-5,1.0));
    return reach*0.3333*(sqrt(1.44+2.0*l)-1.2);
}
// The point: how far from the nearer of the two (x), and how strong the aura is there (y).
vec2 at(vec2 px){
    vec2 v=texture(Wide,px*Texel).rg,n=texture(Halo,px*Texel).rg;
    // (the close blur says it best by a body; where that is all but nothing the wide one alone, and from the one to the other
    // bit by bit: at a step a whole facet, or a square, jumped as its middle went over it)
    vec2 d=vec2(away(v.x,WIDE),away(v.y,WIDE));
    d=mix(d,min(d,max(vec2(away(n.x,REACH),away(n.y,REACH)),vec2(0.0))),smoothstep(vec2(0.02),vec2(0.07),n));
    d.y=d.y*1.12+0.004;
    // (one shape where they meet)
    float k=0.06,h=clamp(0.5+0.5*(d.y-d.x)/k,0.0,1.0);
    return vec2(mix(d.y,d.x,h)-k*h*(1.0-h),mix(Gain.y,Gain.x,clamp((v.x+0.002)/(v.x+v.y+0.004),0.0,1.0)));
}
// How far a point lies in a gap of the bodies (0 beside an outline, 1 with a body all but round it, as between two legs):
// the light along an outline would fill one with its palest.
float gap(vec2 px){vec2 v=texture(Wide,px*Texel).rg;return smoothstep(0.50,0.72,max(v.x,v.y));}
// Lays the haze on the screen. The screen knows only 256 steps of a colour: over something as smooth as the sky, each step
// a light goes down by as it fades out drew a thin line all round the bodies. A grain finer than a step breaks them up.
void lay(vec3 rgb,float cover){
    float a=min(cover,1.0),grain=fract(52.9829189*fract(dot(gl_FragCoord.xy,vec2(0.06711056,0.00583715))));
    fragColor=vec4(rgb,a)*max(0.0,1.0+(3.0*grain-1.5)/255.0/max(a,1.0/255.0));
}
// How far within the box it is drawn in a point is: 0 at its edge, 1 a fifth of a block in. What reaches out of the box (a
// finger stretched to its whole length) has its light go out there, not cut off in a line.
float within(){vec2 p=gl_FragCoord.xy,e=min(p-Room.xy,Room.zw-p)/max(Scale,1.0);return smoothstep(0.0,0.20,min(e.x,e.y));}
// 1 outside the bodies, 0 on them: neither on one seen, nor where one is hidden or seen through another (2.223.0).
float outside(){
    float a=smoothstep(0.02,0.18,texture(MaskA,texCoord).a),b=smoothstep(0.02,0.18,texture(MaskB,texCoord).a);
    return (1.0-a)*(1.0-b)*(1.0-smoothstep(0.02,0.08,texture(MaskF,texCoord).a))*within();
}
