#version 150
// Textured effects (2.167.0). Sampler0: the shapes (R light, G the order it wears away in, B ink). Sampler1: the scene's
// depth (on the effect layer, for soft edges against the world). Sampler2: the palettes (4 rows each). Sampler3: tiling
// noise (R fine, G cells, B warped, A streaks).
// LIGHT: the palette at the shape's light (cel bands), hotter than white in its heart, added. INK: the palette's darkest,
// darker still, where the shape's ink is, blended under the light. MATTE: the palette's tones inside the shape and its
// ink round it, blended (a puff of dust). All of them wear away by G and a little noise: what is left of a wearing
// shape burns brighter at its edge.
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;
uniform sampler2D Sampler3;
uniform mat4 ProjMat;
uniform vec4 ColorModulator;
uniform vec2 ScreenSize;
uniform float Soft;
uniform float Time;
in vec4 vertexColor;
in vec2 texCoord;
in vec3 local;
flat in ivec4 params;
out vec4 fragColor;
float dist(float d){return ProjMat[3][2]/(d*2.0-1.0+ProjMat[2][2]);}
float scene(ivec2 p){return dist(texelFetch(Sampler1,clamp(p,ivec2(0),ivec2(ScreenSize)-1),0).r);}
vec3 ramp(int palette,float x){return texture(Sampler2,vec2(clamp(x,0.0,1.0)*(254.0/256.0)+1.0/256.0,(float(palette)*4.0+2.0)/64.0)).rgb;}
void main(){
    vec4 s=texture(Sampler0,texCoord);
    float wear=float(params.x)/1000.0,edge=max(float(params.y)/1000.0,.004);
    int palette=params.z&255,mode=params.z>>8;
    float heat=float(params.w)/100.0;
    // noise that stays on the shape (its own place on it, shifted by its seed): the order it wears in does not move;
    // a second noise drifts slowly, shimmering in its light
    vec2 nuv=local.xy*.5+vec2(local.z*7.31,local.z*3.17);
    vec4 n=texture(Sampler3,nuv*.9);
    vec4 m=texture(Sampler3,nuv*2.3+vec2(Time*.11,-Time*.07));
    float order=clamp(s.g+(n.r-.5)*.16+(n.g-.5)*.06,0.0,1.0);
    float front=wear*(1.0+edge);
    float keep=smoothstep(front-edge,front,order);
    float rim=wear>.001?keep*(1.0-smoothstep(front,front+edge*2.5,order)):0.0;
    vec3 c;float a;
    vec3 ink=ramp(palette,0.0)*.55;
    if(mode==1){
        a=s.b*keep;c=ink;
    }else if(mode==2){
        // matte: its tones inside, a softer edge than ink's (a darker tone of its own palette); its body whole (the
        // planes of a puff crossed in the world cover each other's edges, as one puff)
        float body=smoothstep(.02,.07,s.r);
        c=mix(ramp(palette,.16)*.85,ramp(palette,s.r*(.94+.12*m.r)),body);
        a=s.b*keep;
    }else{
        float d=clamp(s.r*(.9+.2*m.b)+rim*.45*smoothstep(0.0,.15,s.r),0.0,1.0);
        c=ramp(palette,d)*heat*(1.0+1.6*smoothstep(.82,1.0,d));
        a=s.r*keep;
    }
    c*=vertexColor.rgb;a*=vertexColor.a;
    if(Soft>0.0){
        ivec2 p=ivec2(gl_FragCoord.xy);
        float self=dist(gl_FragCoord.z),behind=scene(p);
        vec2 world=vec2(scene(p+ivec2(1,0))-behind,scene(p+ivec2(0,1))-behind),own=vec2(dFdx(self),dFdy(self));
        float along=1.0-smoothstep(.2,.45,length(own-world)/max(max(length(own),length(world)),1e-5));
        a*=clamp((behind-self)/(Soft*mix(1.0,.1,along)),0.0,1.0);
    }
    if(a<.002)discard;
    fragColor=vec4(c*ColorModulator.rgb,a);
}
