#version 150
in vec2 at;flat in int what;flat in vec4 form;in vec2 ends;
out vec4 fragColor;
const vec3 NAVY=vec3(0.02,0.12,0.62),AZURE=vec3(0.06,0.46,1.0),SKY=vec3(0.42,0.84,1.0),PALE=vec3(0.88,0.98,1.0);
void main(){
    // the thread itself, a dark blue edge to it, its light close round it
    float x=abs(at.y),aa=0.8/max(form.y,0.7);
    float core=1.0-smoothstep(1.0-aa,1.0+aa,x),edge=1.0-smoothstep(1.7-aa,1.7+aa,x),glow=exp(-x*x*0.32)*(1.0-smoothstep(3.2,4.0,x));
    float lit=min(ends.y,1.0);
    vec3 col=mix(mix(AZURE,SKY,0.55+0.45*(1.0-x)),PALE,0.25+0.75*lit);
    col=mix(NAVY,col,core);
    float a=max(core,0.55*edge)*form.w;
    vec3 rgb=col*a+(AZURE*0.30+SKY*0.55*lit)*glow*(1.0-a);
    float cover=max(a,(0.20+0.25*lit)*glow);
    fragColor=vec4(rgb,cover)*ends.x;
}
