#version 150
// Textured effects (2.167.0). Sampler0: the shapes (R light, G the order it wears away in, B ink). Sampler1: the scene's
// depth (on the effect layer, for soft edges against the world). Sampler2: the palettes (4 rows each). Sampler3: tiling
// noise (R fine, G cells, B warped, A streaks). Sampler4: the flipbooks (frames coded as the shapes are).
// LIGHT: the palette at the shape's light (cel bands), hotter than white in its heart, added. INK: the palette's darkest,
// darker still, where the shape's ink is, blended under the light. MATTE: the palette's tones inside the shape and its
// ink round it, blended (a puff of dust), brighter by its heat (lit by a flash). FLOW: light running along a mesh (its u
// along the flow, moved on by the caller with its own clock; v across it): streaks of the noise, brightest along the
// middle where its edges fade, added. All of them wear away by their order and a little noise: what is left of a
// wearing shape burns brighter at its edge.
// A flipbook's frame: UV0 is its place on the frame (0..1 each way) plus twice the frame's number (x: this frame, y:
// the next); the flipbook's row (in 256 pixels) and frame size in UV2.x; the two frames are blended, premultiplied.
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;
uniform sampler2D Sampler3;
uniform sampler2D Sampler4;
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
vec3 ramp(int palette,float x){return texture(Sampler2,vec2(clamp(x,0.0,1.0)*(254.0/256.0)+1.0/256.0,(float(palette)*4.0+2.0)/128.0)).rgb;}
// the frame numbered f of a flipbook at row y0 (256 pixels each) whose frames are w pixels square, at l on the frame
vec2 frameUv(float f,int y0,float w,vec2 l){
    float cols=floor(4096.0/w+.5);
    float row=floor((f+.5)/cols),col=f-row*cols;
    return (vec2(col*w,float(y0)*256.0+row*w)+l*w)/4096.0;
}
// a shape's (or a frame's) texel painted: premultiplied colour and its cover
vec4 paint(vec4 s,int palette,int mode,float wear,float edge,float heat,vec4 n,vec4 m){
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
        // planes of a puff crossed in the world cover each other's edges, as one puff); a flash makes it brighter
        float body=smoothstep(.02,.07,s.r);
        c=mix(ramp(palette,.16)*.85,ramp(palette,s.r*(.94+.12*m.r)),body)*heat;
        a=s.b*keep;
    }else{
        float d=clamp(s.r*(.9+.2*m.b)+rim*.45*smoothstep(0.0,.15,s.r),0.0,1.0);
        c=ramp(palette,d)*heat*(1.0+1.6*smoothstep(.82,1.0,d));
        a=s.r*keep;
    }
    return vec4(c*a,a);
}
void main(){
    float wear=float(params.x)/1000.0,edge=max(float(params.y)/1000.0,.004);
    int palette=params.z&31,mode=(params.z>>5)&7;
    bool book=((params.z>>8)&1)==1;
    float heat=float(params.w&511)/100.0,blend=float((params.w>>9)&127)/127.0;
    vec4 o;
    if(mode==3){
        // flowing light along a mesh: long streaks of the noise running along u, brightest along the middle
        float seed=local.z;
        vec2 uv=texCoord;
        float across=abs(uv.y*2.0-1.0);
        float profile=mix(1.0,1.0-smoothstep(.55,1.0,across),clamp(local.x,0.0,1.0));
        vec4 st=texture(Sampler3,vec2(uv.x*.5+seed*3.7,uv.y*.5+seed*1.9));
        vec4 fine=texture(Sampler3,vec2(uv.x*1.5-seed*2.3,uv.y+seed*5.1));
        // crisp streaks (a narrow band of the noise) over a faint body
        float streak=smoothstep(.48,.7,st.a)*(.75+.5*fine.b);
        float d=clamp(profile*(.06+1.1*streak),0.0,.84);
        float order=clamp(st.a*.75+fine.r*.25,0.0,1.0);
        float front=wear*(1.0+edge);
        float keep=smoothstep(front-edge,front,order);
        vec3 c=ramp(palette,d)*heat*(1.0+1.6*smoothstep(.82,1.0,d));
        float a=clamp(d*1.25,0.0,1.0)*keep;
        o=vec4(c*a,a);
    }else{
        vec2 nuv=local.xy*.5+vec2(local.z*7.31,local.z*3.17);
        vec4 n=texture(Sampler3,nuv*.9);
        vec4 m=texture(Sampler3,nuv*2.3+vec2(Time*.11,-Time*.07));
        if(book){
            // two frames of the flipbook, each painted, blended
            int y0=(params.z>>10)&15;float w=((params.z>>9)&1)==1?512.0:256.0;
            float fa=floor(texCoord.x*.5),fb=floor(texCoord.y*.5);
            vec2 l=clamp(texCoord-2.0*vec2(fa,fb),0.0,1.0);
            vec4 a0=paint(texture(Sampler4,frameUv(fa,y0,w,l)),palette,mode,wear,edge,heat,n,m);
            vec4 a1=blend>0.0?paint(texture(Sampler4,frameUv(fb,y0,w,l)),palette,mode,wear,edge,heat,n,m):a0;
            o=mix(a0,a1,blend);
        }else{
            o=paint(texture(Sampler0,texCoord),palette,mode,wear,edge,heat,n,m);
        }
    }
    float a=o.a;
    vec3 c=a>1e-5?o.rgb/a:vec3(0.0);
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
