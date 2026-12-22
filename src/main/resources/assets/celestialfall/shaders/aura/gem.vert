#version 150
// What goes round Crazy Diamond and its user (2.233.0): cut diamonds turning about the body, catching the light. One after
// another breaks, its pieces hang in the air a moment, and they come back together: whole again, as everything it mends.
//#include things.glsl
const int GEMS=7,SHARDS=8,PARTS=1+SHARDS+1;
const int VERTICES=6*GEMS*PARTS;
out vec3 ray;                // the point of the shape's square, from the camera
out vec2 at;
flat out int what;           // 0 a whole diamond, 1 a piece of one, 2 a glint
flat out vec4 form;          // how it shows, its own number, a pixel (of its half width), how it shines
flat out vec3 eye;           // the camera, in the diamond's own axes and size
flat out vec3 ax;flat out vec3 ay;flat out vec3 az; // the camera's axes there
flat out vec3 cut;           // which piece: the way its middle lies (x, z), above or below the girdle (y)
flat out vec3 lamp;          // where the light is, in its own axes
float ease(float x){x=1.0-x;return 1.0-x*x*x;}
vec3 out_(vec3 p){vec3 m=vec3(0.0,Size.x*0.55,0.0);return mix(m,p,mix(0.35,1.0,Here)*(1.0+0.12*Flare));}
void main(){
    int n=gl_VertexID/6,c=gl_VertexID%6,i=n/PARTS,part=n%PARTS;vec2 k=CORNER[c];
    gl_Position=NOWHERE;ray=vec3(0.0);at=k;what=0;form=vec4(0.0);eye=vec3(0.0);ax=ay=az=vec3(0.0);cut=vec3(0.0);lamp=vec3(0.0);
    if(i>=GEMS||Role>0.5&&i>=3)return;
    float o=hash(float(i)+1.0),o2=hash(float(i)+11.0),o3=hash(float(i)+21.0);
    float many=Role>0.5?3.0:float(GEMS);
    // round the body, half of them one way and half the other, each at its own height
    float dir=(i%2==0)?1.0:-1.0;
    float h=mix(0.08,0.96,(float(i)+0.5+0.5*(o-0.5))/many);
    float r=float(i)*0.382+dir*turn(6.0+floor(4.0*o2))+o3*0.1;
    // (as high as the head, to and fro behind it: never before the face)
    if(h>0.58)r=0.75+0.30*sin(TAU*(turn(9.0+floor(4.0*o2))+o3));
    vec3 p=beside(r,h,0.13+0.10*o2);p.y+=0.045*sin(TAU*(turn(50.0+floor(20.0*o))+o));
    // whole, broken, hanging, mended
    // (one after another round them all, so one is broken at a time, seldom two)
    float u=turn(Role>0.5?28.0:21.0,hash(5.0)+float(i*3%int(many))/many);
    float slot=Role>0.5?0.30:0.22,BREAK=0.05,HANG=BREAK+0.30*slot,CALL=BREAK+0.68*slot,WHOLE=BREAK+slot;
    float apart=u<BREAK?0.0:u<HANG?ease((u-BREAK)/(HANG-BREAK))*0.92:u<CALL?0.92+0.08*(u-HANG)/(CALL-HANG):u<WHOLE?1.0-pow(max((u-CALL)/(WHOLE-CALL),0.0),2.2):0.0;
    // (its light as it breaks and as it is whole again comes within a few frames, not in one)
    float quick=0.06*(Role>0.5?28.0:21.0)/240.0,mended=smoothstep(WHOLE-quick,WHOLE,u),breaking=smoothstep(BREAK-quick,BREAK,u);
    float flash=mended*exp(-max(u-WHOLE,0.0)*9.0/slot),snap=breaking*exp(-max(u-BREAK,0.0)*16.0/slot);
    bool broken=u>=BREAK&&u<WHOLE;
    float size=mix(0.078,0.125,o3*o3)*(1.0-0.15*Role)*(0.4+0.6*Here)*(1.0+0.25*Flare);
    // its own turning
    float spin=TAU*(dir*turn(36.0+floor(30.0*o2))+o),lean=0.30+0.22*sin(TAU*(turn(22.0)+o3)),toward=TAU*o3;
    vec3 X=roll(pitch(yaw(vec3(1,0,0),spin),lean*cos(toward)),lean*sin(toward));
    vec3 Y=roll(pitch(yaw(vec3(0,1,0),spin),lean*cos(toward)),lean*sin(toward));
    vec3 Z=roll(pitch(yaw(vec3(0,0,1),spin),lean*cos(toward)),lean*sin(toward));
    vec3 C=seen(out_(p));float show=Here*clear(C);
    float px=Screen.y*0.5*Proj[1][1]/max(-C.z,0.1);
    // to the camera's axes
    mat3 V=mat3(View);
    vec3 fx=vec3(-Face.y*X.x+Face.x*X.z,X.y,Face.x*X.x+Face.y*X.z),fy=vec3(-Face.y*Y.x+Face.x*Y.z,Y.y,Face.x*Y.x+Face.y*Y.z),fz=vec3(-Face.y*Z.x+Face.x*Z.z,Z.y,Face.x*Z.x+Face.y*Z.z);
    mat3 M=mat3(V*fx,V*fy,V*fz); // its own axes, as the camera sees them
    vec3 light=normalize(V*vec3(0.35,0.80,0.30)+vec3(0.15,0.10,0.55));
    if(part==PARTS-1){
        // a glint as it catches the light, and as it is mended
        float g=pow(max(0.0,cos(spin*4.0+o*9.0)),26.0)*0.8*(1.0-breaking+mended)+1.5*flash+0.8*snap;
        if(g<0.03)return;
        float s=max(size*(1.1+1.4*min(g,1.5)),2.0/px)*1.6;vec3 v=C+vec3(k*s,size*1.2);
        what=2;at=k*1.6;form=vec4(min(g,1.0)*show,o,1.6/(s*px),g);ray=v;gl_Position=Proj*vec4(v,1.0);return;
    }
    if((part==0)==broken)return;
    vec3 middle=vec3(0.0),to=vec3(0.0);mat3 Q=mat3(1.0);
    if(part>0){
        int q=(part-1)%4;float up=part<=4?1.0:-1.0;
        float a=TAU*(float(q)+0.5)/4.0;cut=vec3(cos(a),up,sin(a));
        middle=vec3(cos(a)*0.45,up>0.0?0.18:-0.40,sin(a)*0.45);
        float own=hash(float(part)+7.0*float(i)+40.0);
        to=(vec3(cut.x,0.75*up+0.35,cut.z)*(1.15+0.8*own))*apart;
        // it tumbles as it flies, and back
        float t=apart*(1.6+2.6*own);
        Q=mat3(yaw(pitch(vec3(1,0,0),t),t*0.7),yaw(pitch(vec3(0,1,0),t),t*0.7),yaw(pitch(vec3(0,0,1),t),t*0.7));
        what=1;
    }
    float half_=part==0?1.22:0.86;
    vec3 v=C+M*((middle+to)*size)+vec3(k*size*half_*1.12,0.0);
    // the ray from the camera, in the piece's own axes and size
    mat3 T=transpose(Q)*transpose(M);
    eye=transpose(Q)*(transpose(M)*(-C)/size-to-middle)+middle;
    ax=T*vec3(1,0,0)/size;ay=T*vec3(0,1,0)/size;az=T*vec3(0,0,1)/size;
    lamp=T*light;
    ray=v;form=vec4(show,o,1.0/(size*px),max(flash,snap*0.6)+0.35*Flare);
    gl_Position=Proj*vec4(v,1.0);
}
