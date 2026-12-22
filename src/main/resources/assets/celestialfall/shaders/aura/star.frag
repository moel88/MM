#version 150
in vec2 at;flat in int what;flat in vec4 form;
uniform float Clock;
out vec4 fragColor;
const vec3 INDIGO=vec3(0.20,0.08,0.66),VIOLET=vec3(0.52,0.22,1.0),LILAC=vec3(0.80,0.68,1.0),WHITE=vec3(0.98,0.95,1.0);
void main(){
    if(what==0){
        // a comet's tail: a bright thread in the middle, violet light round it, both running out
        float s=at.x,x=abs(at.y),left=max(1.0-s,0.0);
        float core=exp(-x*x/0.0256)*left*left,soft=(1.0-smoothstep(0.0,1.0,x))*pow(left,1.3);
        vec3 col=mix(INDIGO,VIOLET,smoothstep(0.0,0.5,soft));col=mix(col,WHITE,core);
        float cover=min(0.75*soft+core,1.0)*form.x;
        fragColor=vec4(col*cover+VIOLET*0.25*soft*form.x,cover);return;
    }
    // a four-pointed star: long rays up and down, short ones across, a dark violet edge, its light round it
    vec2 p=abs(at);float l=length(at),px=1.0/max(form.z,1.0);
    if(what!=3)p=what==1?p:p.yx;
    vec2 q=p*vec2(1.55,1.0);
    float star=sqrt(q.x)+sqrt(q.y);
    float aa=clamp(2.4*px,0.02,0.6);
    float body=1.0-smoothstep(0.90-aa,0.90+aa,star),heart=1.0-smoothstep(0.62-aa,0.62+aa,star);
    float rim=1.0-smoothstep(1.02-aa,1.02+aa,star);
    float glow=exp(-l*l*3.2)*(1.0-smoothstep(1.2,1.6,l))*(what==1?0.75:0.42);
    vec3 col=mix(INDIGO,mix(LILAC,WHITE,heart),body);
    float a=max(rim*0.85,body);
    float cover=max(a,glow*0.55);
    vec3 rgb=mix(VIOLET*glow*0.75,col,a)+(LILAC*0.35*glow)*(1.0-a);
    fragColor=vec4(rgb,cover)*form.x;
}
