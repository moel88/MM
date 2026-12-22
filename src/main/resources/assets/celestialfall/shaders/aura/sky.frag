#version 150
// The sky-blue glow of a body using a skill with a cutscene (2.65.0, "몸 전체가 하늘색으로 빛이 나야하는 쪽에 가까움 그러니까
// 몸 색깔을 바꾸는건 X"): sky-blue light spreading out round its whole outline, palest and brightest right at it, mostly
// added light, and along the body's edges just inside its outline a little light (as a light behind it would cast); the
// body's own colours are left as they are.
uniform sampler2D MaskC;     // the bodies glowing sky blue (alpha: how solid)
uniform sampler2D Halo;      // the same blurred: blue wide, alpha close (half size)
uniform vec2 Texel;          // one screen pixel
in vec2 texCoord;
out vec4 fragColor;

vec4 sky(vec2 px){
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
    vec4 o=sky(gl_FragCoord.xy);
    if(o.a<=0.002&&o.r+o.g+o.b<=0.006)discard;
    fragColor=o;
}
