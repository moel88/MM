#version 150
// Stone Free's haze (2.233.0): blue light in fibres, as fine hair of string, waving up off the bodies.
//#include haze.glsl
void main(){
    float keep=outside();if(keep<=0.004)discard;
    vec2 px=gl_FragCoord.xy,q=(px-Anchor)/max(Scale,1.0),s=pattern(q);
    float w=0.05*sin(q.y*4.4-TAU*turn(60.0)+q.x*2.0)+0.03*sin(q.y*9.1-TAU*turn(100.0)+q.x*5.0);
    float c1=texture(Noise,vec2(s.x*0.45,s.y*0.22-turn(12.0))).r;
    float fib=texture(Noise,vec2((s.x+w)*2.6,s.y*0.16-turn(22.0)+0.3)).b;
    float fine=texture(Noise,vec2((s.x+w*0.8)*5.4,s.y*0.20-turn(36.0)+0.7)).b;
    float lift=0.18*smoothstep(0.30,0.80,c1)*(1.0+0.4*Flare);
    vec2 a=at(px),b=at(px-vec2(0.0,lift)*Scale);
    float d=min(a.x,b.x+0.35*lift),strong=max(a.y,b.y);
    float hair=clamp(smoothstep(0.52,0.92,fine)*0.75+smoothstep(0.58,0.94,fib)*0.7,0.0,1.0);
    float reach=mix(0.08,0.34,smoothstep(0.20,0.85,0.4*c1+0.6*fib))*(1.0+0.35*Flare);
    float glow=1.0-smoothstep(0.0,reach,d);
    if(glow<=0.003)discard;
    vec3 navy=vec3(0.02,0.14,0.78),azure=vec3(0.04,0.44,1.0),sky=vec3(0.36,0.82,1.0),pale=vec3(0.82,0.97,1.0);
    vec3 col=mix(navy,azure,smoothstep(0.05,0.60,glow));
    col=mix(col,sky,hair);
    float rim=exp(-a.x/0.018)*(1.0-gap(px));
    col=mix(col,pale,0.62*rim);
    float cover=(0.88*pow(glow,1.25)*mix(0.34,1.0,hair)+0.22*rim)*strong*keep;
    vec3 rgb=col*cover+azure*0.16*glow*glow*strong*keep;
    lay(rgb,cover);
}
