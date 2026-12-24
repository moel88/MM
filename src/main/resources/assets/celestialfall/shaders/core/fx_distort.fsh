#version 150
// Refraction written by the effects: a screen offset (in texture units) across a band, pushing the world
// behind it out on the band's outer half and in on its inner half, like air bent by a cut or a shock front.
// uv.y runs across the band (0 inner, 1 outer); tint.a is the strength.
// (2.243.0) A band without red is a cut the world slips along (uv.x along it, the cut in its middle): what is on its outer
// half is moved on along it, what is on its inner half back a little, the most right beside the line between the two.
uniform vec2 ScreenSize;
uniform float Amount;
in vec2 uv;
in vec4 tint;
out vec4 fragColor;
void main(){
    if(tint.r<.5){
        vec2 a=vec2(dFdx(uv.x),dFdy(uv.x));float al=length(a);
        if(al<1e-7||tint.a<.002)discard;
        float s=uv.y*2.0-1.0,f=1.0-abs(s);
        vec2 to=a/al*(s>0.0?-1.0:.4)*f*f*(3.0-2.0*f)*2.4*tint.a*Amount;
        fragColor=vec4(to/ScreenSize,0.0,1.0);
        return;
    }
    vec2 g=vec2(dFdx(uv.y),dFdy(uv.y));float gl=length(g);
    if(gl<1e-7||tint.a<.002)discard;
    float v=uv.y*2.0-1.0;
    float prof=sin(v*3.14159265)*(1.0-v*v)*1.6;
    vec2 px=g/gl*prof*tint.a*Amount;
    fragColor=vec4(px/ScreenSize,0.0,1.0);
}
