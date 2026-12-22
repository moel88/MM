#version 150
// Gold Experience's haze (2.233.0): the warm light of life, as sunlight through leaves. Soft shafts of it stand up off the
// bodies, amber where they thin, gold, a pale lemon against the body, and climb slowly.
//#include haze.glsl
void main(){
    float keep=outside();if(keep<=0.004)discard;
    vec2 px=gl_FragCoord.xy,q=(px-Anchor)/max(Scale,1.0),s=pattern(q);
    float sway=0.06*sin(TAU*turn(18.0)+q.y*1.9);
    // the shafts: narrow across, long up, soft-edged
    float c1=texture(Noise,vec2((s.x+sway)*0.60,s.y*0.09-turn(9.0))).r;
    float c2=texture(Noise,vec2((s.x+sway*0.7)*1.50,s.y*0.11-turn(20.0)+0.4)).g;
    float shaft=smoothstep(0.30,0.72,0.55*c1+0.45*c2);
    vec2 a=at(px);float d=a.x,strong=a.y;
    // (what is below it lights it: the shafts reach up)
    for(int k=1;k<=3;k++){
        float up=(0.05+0.11*shaft)*float(k)*(1.0+0.4*Flare);
        vec2 b=at(px-vec2(0.0,up)*Scale);
        d=min(d,b.x+up*0.42);strong=max(strong,b.y);
    }
    float glow=exp(-d/mix(0.050,0.105,shaft)*(1.0-0.25*Flare))*(1.0-smoothstep(0.30,0.55,d));
    if(glow<=0.004)discard;
    vec3 amber=vec3(1.0,0.40,0.0),gold=vec3(1.0,0.69,0.05),lemon=vec3(1.0,0.93,0.50);
    vec3 col=mix(amber,gold,smoothstep(0.11,0.60,glow));
    float rim=exp(-a.x/0.022)*(1.0-gap(px));
    col=mix(col,lemon,clamp(0.60*rim+0.45*shaft*glow,0.0,1.0));
    float cover=(0.88*glow*mix(0.45,1.0,shaft)+0.16*rim)*strong*keep;
    vec3 rgb=col*cover+gold*0.20*glow*shaft*strong*keep;
    lay(rgb,cover);
}
