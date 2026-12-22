#version 150
in vec2 at;flat in int what;flat in vec4 form;in vec2 ends;in float shade;
out vec4 fragColor;
const vec3 BROWN=vec3(0.50,0.20,0.0),AMBER=vec3(0.98,0.56,0.05),GOLD=vec3(1.0,0.79,0.17),LEMON=vec3(1.0,0.97,0.66),GREEN=vec3(0.56,0.78,0.10);
void main(){
    if(what==0){
        float x=abs(at.y),aa=0.8/max(form.y,0.7);
        float core=1.0-smoothstep(1.0-aa,1.0+aa,x),edge=1.0-smoothstep(1.55-aa,1.55+aa,x),glow=exp(-x*x*0.50)*(1.0-smoothstep(2.4,3.0,x));
        float lit=ends.y;
        vec3 col=mix(mix(GREEN,GOLD,0.60),LEMON,clamp(0.20+0.45*at.y+lit,0.0,1.0));col=mix(BROWN,col,core);
        float a=max(core,0.7*edge)*form.w;
        vec3 rgb=col*a+(GOLD*0.32+LEMON*0.6*lit)*glow*(1.0-a);
        fragColor=vec4(rgb,max(a,(0.2+0.3*lit)*glow))*ends.x;return;
    }
    if(what==1){
        // a leaf: broad below its middle, pointed, a dark edge, its rib and veins lit
        float u=clamp(at.x,0.0,1.0),y=abs(at.y),px=1.0/max(form.y,2.0);
        float w=pow(max(sin(3.14159*pow(u,0.72)),0.0),0.90)*(1.0-0.25*u);
        float d=(w-y)*0.44,aa=1.1*px;
        float body=smoothstep(-aa*0.2,aa,d);if(body<=0.003)discard;
        float inside=smoothstep(aa*0.8,aa*2.0+0.006,d);
        float rib=(1.0-smoothstep(0.03,max(0.10,2.4*px),y))*(1.0-0.5*u);
        float vein=smoothstep(0.72,0.98,cos((u*5.6-y*1.5)*6.2831853))*step(y,w*0.88)*smoothstep(10.0,22.0,form.y);
        vec3 col=mix(mix(GREEN,GOLD,0.38+0.5*u),LEMON,0.28*shade*shade);
        col*=mix(0.74,1.08,shade);
        col=mix(col,LEMON,max(0.70*rib,0.40*vein));
        col=mix(BROWN,col,inside);
        // come away, it goes over into light
        col=mix(col,LEMON,smoothstep(0.0,0.6,ends.y));
        fragColor=vec4(col+GOLD*0.08,1.0)*body*ends.x;return;
    }
    if(what==3){
        // a flower: five broad petals, white gold, deeper towards its heart
        float l=length(at),t=atan(at.y,at.x),f=t*5.0/6.2831853,q=abs(fract(f)-0.5)*2.0,px=1.0/max(form.y,2.0),aa=1.2*px;
        float open=form.z,r=mix(0.50,0.98,open)*(0.60+0.40*pow(max(1.0-q*q,0.0),0.55));
        float body=1.0-smoothstep(r-aa,r+aa*0.4,l);
        float glow=exp(-l*l*2.2)*(1.0-smoothstep(0.85,1.1,l));
        float inside=1.0-smoothstep(r-aa*2.2-0.05,r-aa*1.0,l);
        vec3 col=mix(GOLD,LEMON,smoothstep(0.15,0.65,l));col=mix(col,vec3(1.0,0.995,0.90),0.7*smoothstep(0.35,0.80,l)*(1.0-0.6*q*q));
        // the line between two petals, and the one down each
        col=mix(col,AMBER,0.75*smoothstep(0.86,0.98,q)*smoothstep(0.2,0.45,l)+0.25*(1.0-smoothstep(0.0,0.14,q))*(1.0-smoothstep(0.2,0.7,l)));
        float heart=1.0-smoothstep(0.24-aa,0.24+aa,l);
        col=mix(col,mix(AMBER,LEMON,1.0-smoothstep(0.0,0.24,l)),heart);
        col=mix(BROWN,col,max(inside,heart));
        vec3 rgb=mix(GOLD*0.6*glow,col,body);
        fragColor=vec4(rgb,max(body,0.35*glow))*ends.x;return;
    }
    // a mote: a small warm light, palest at its heart, with no edge; as it goes out it goes down through gold to amber (a
    // pale one fading was a grey spot before something dark)
    float l=length(at),aa=1.0/max(form.y,1.0),lit=ends.x;
    float core=1.0-smoothstep(min(0.45,1.0-aa),1.0+aa,l),heart=1.0-smoothstep(0.0,0.75,l),glow=exp(-l*l*0.45)*(1.0-smoothstep(2.4,3.2,l));
    vec3 warm=mix(AMBER,GOLD,smoothstep(0.15,0.75,lit)),col=mix(warm,mix(warm,LEMON,smoothstep(0.10,0.85,lit)),heart);
    vec3 rgb=mix(warm*0.7*glow,col,core);
    fragColor=vec4(rgb,max(core,0.45*glow))*lit;
}
