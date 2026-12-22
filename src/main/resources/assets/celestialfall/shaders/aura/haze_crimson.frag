#version 150
// King Crimson's haze (2.234.0): time being erased. Crimson light in tongues, but built of small squares, as its body is:
// close along it they stand side by side, and farther out one after another burns, shrinks and is gone while the light
// rises on through them. Each time its clock skips, and as its stand erases time itself, a front runs up through all of it
// and leaves nothing for a moment.
//#include haze.glsl
//#include crimson.glsl
const float CELL=0.03125; // (two of the squares its body is painted in)
// How much of it is gone (0 to 1) so high beside the body, t seconds after time was erased: nothing there where the front has
// just been, and all that was there coming back after it.
float gone_by(float t,float y){
    float front=y-(-1.5+4.1*smoothstep(0.0,0.90,t));
    return (t>0.0&&t<1.5)?(1.0-smoothstep(0.0,0.06,front))*smoothstep(-0.80,-0.10,front):0.0;
}
void main(){
    float keep=outside();if(keep<=0.004)discard;
    vec2 px=gl_FragCoord.xy,q=(px-Anchor)/max(Scale,1.0),s=pattern(q);
    // the square the point is in (one in four of them two by two), where in it, and its middle on the screen
    float two=step(hash(floor(s/(2.0*CELL))+vec2(5.1,2.7)),0.26),size=CELL*(1.0+two);
    vec2 g=s/size,i=floor(g),f=g-i-0.5,m=(i+0.5)*size,mid=px-f*size*Scale;
    float own=hash(i+two*37.0),shaken=shock();
    // tongues of light, rising, and brighter light running up through them (read once for a whole square: a level of its own
    // choosing would draw a line along the edge of every one, where the place it is read at leaps)
    float c1=textureLod(Noise,m*vec2(0.62,0.24)-vec2(0.0,turn(26.0)),1.0).r;
    float c2=textureLod(Noise,m*vec2(1.45,0.55)+vec2(0.22*(c1-0.5),-turn(86.0)),1.0).g;
    float run=textureLod(Noise,m*vec2(1.7,0.50)+vec2(0.3+0.10*(c1-0.5),-turn(120.0)),1.0).b;
    float tongue=0.55*c1+0.45*c2;
    float lift=0.24*smoothstep(0.30,0.72,tongue)*(1.0+0.4*Flare);
    vec2 a=at(mid),b=at(mid-vec2(0.0,lift)*Scale),here=at(px);
    float d=min(a.x,b.x+0.35*lift),strong=max(here.y,b.y);
    float reach=mix(0.07,0.30,smoothstep(0.30,0.70,tongue))*(1.0+0.35*Flare);
    float lit=1.0-smoothstep(0.0,reach*(1.0+0.20*shaken),d);
    float erased=max(gone_by(since(0.0),q.y),gone_by(Cut,q.y));
    // the square: as big as there is still of it, burning as it goes
    float left=clamp((lit*1.22-1.03*own)/0.40-2.0*erased,0.0,1.0),burn=4.0*left*(1.0-left)*smoothstep(0.02,0.18,lit);
    float aa=1.0/max(size*Scale,1.0),half_=mix(0.0,0.5+aa,left);
    float square=(1.0-smoothstep(half_-0.5*aa,half_+0.5*aa,max(abs(f.x),abs(f.y))))*step(0.001,left);
    // (far away, where a square is a point or two, the light alone)
    square=mix(left*left,square,smoothstep(1.6,3.2,size*Scale));
    vec3 blood=vec3(0.17,0.00,0.06),crimson=vec3(0.56,0.00,0.15),scarlet=vec3(1.00,0.04,0.11),ember=vec3(1.00,0.52,0.46);
    float in_=gap(px),v=0.42*lit+0.95*smoothstep(0.25,0.85,run)*smoothstep(0.0,0.35,lit)+0.16*(own-0.5)-0.10;
    vec3 col=mix(blood,crimson,smoothstep(0.00,0.30,v));col=mix(col,scarlet,smoothstep(0.28,0.66,v));col=mix(col,ember,0.55*smoothstep(0.86,1.20,v));
    col=mix(col,ember,max(0.75*burn,0.45*exp(-a.x/0.022)*(1.0-in_)));
    // soft light under the squares: they are light, not paper
    float glow=1.0-smoothstep(0.0,0.30*(1.0+0.35*Flare),here.x),under=0.50*pow(glow,1.7)*(1.0-0.8*erased);
    float solid=mix(0.48,0.86,smoothstep(0.0,0.5,lit));
    float cover=(solid*square+under*(1.0-square))*strong*keep;
    vec3 rgb=(col*solid*square+scarlet*under*(1.0-square)+scarlet*(0.12*glow*glow+0.22*burn*square))*strong*keep;
    lay(rgb,cover);
}
