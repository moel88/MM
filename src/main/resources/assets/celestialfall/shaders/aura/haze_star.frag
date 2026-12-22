#version 150
// Star Platinum's haze (2.233.0): a nebula. Violet gas in folds, blue where it thins out and rose where it lies thick,
// brighter along its folds, drifting up off the bodies in wisps, with dust of stars twinkling in it.
//#include haze.glsl
void main(){
    float keep=outside();if(keep<=0.004)discard;
    vec2 px=gl_FragCoord.xy,q=(px-Anchor)/max(Scale,1.0),s=pattern(q);
    // a cloud folded through itself, rising
    float c1=texture(Noise,s*vec2(0.30,0.20)-vec2(0.0,turn(10.0))).r;
    float c2=texture(Noise,s*vec2(0.64,0.44)+vec2(0.30*(c1-0.5),0.20*c1-turn(36.0))).g;
    float c3=texture(Noise,s*vec2(1.50,1.05)+vec2(0.50*(c2-0.5),-turn(100.0))).g;
    float fold=texture(Noise,s*vec2(0.80,0.52)+vec2(0.55*(c2-0.5),0.40*(c1-0.5)-turn(44.0))).b;
    float c=0.40*c1+0.36*c2+0.24*c3;
    // it leans up off the bodies: a point is lit by what is a little below it
    float lift=0.16*smoothstep(0.25,0.75,c)*(1.0+0.4*Flare);
    vec2 a=at(px),b=at(px-vec2(0.06*(c2-0.5),lift)*Scale);
    float d=min(a.x,b.x+0.35*lift),strong=max(a.y,b.y);
    float reach=mix(0.06,0.32,smoothstep(0.28,0.74,c))*(1.0+0.35*Flare);
    float gas=1.0-smoothstep(0.0,reach,d);
    if(gas<=0.003)discard;
    // its colours: blue to rose from place to place, deeper where it thins
    float hue=smoothstep(0.34,0.66,texture(Noise,s*vec2(0.22,0.16)+vec2(0.37,-turn(6.0))).a+0.30*(c2-0.5));
    vec3 deep=mix(vec3(0.10,0.07,0.62),vec3(0.36,0.04,0.58),hue),full=mix(vec3(0.34,0.22,1.0),vec3(0.70,0.18,1.0),hue),
        bright=mix(vec3(0.62,0.62,1.0),vec3(1.0,0.56,1.0),hue),lilac=vec3(0.86,0.78,1.0);
    float line=smoothstep(0.62,0.95,fold)*smoothstep(0.10,0.55,gas);
    vec3 col=mix(deep,full,smoothstep(0.05,0.60,gas));
    col=mix(col,bright,0.65*line);
    float rim=exp(-a.x/0.020)*(1.0-gap(px));
    col=mix(col,lilac,0.70*rim);
    float cover=(0.80*pow(gas,1.25)*mix(0.50,1.0,smoothstep(0.30,0.65,c))+0.22*line*gas+0.22*rim)*strong*keep;
    vec3 rgb=col*cover+full*(0.14*gas*gas+0.20*line*gas)*strong*keep;
    // dust of stars
    vec2 g=s/0.085,i=floor(g);vec2 h=hash2(i);
    vec2 o=(fract(g)-0.5-0.6*(h-0.5))*0.085*Scale;
    float tw=0.5+0.5*sin(TAU*(turn(floor(40.0+60.0*h.x))+h.y));
    float star=step(0.5,hash(i+7.7))*exp(-dot(o,o)/mix(0.5,1.7,h.x*h.x))*tw*smoothstep(0.06,0.35,gas)*strong*keep;
    rgb+=vec3(0.95,0.90,1.0)*star;cover=max(cover,0.7*star);
    lay(rgb,cover);
}
