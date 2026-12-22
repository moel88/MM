#version 150
// What goes round Gold Experience and its user (2.233.0): vines of light growing up round the body, their leaves opening one
// by one as the tip passes, flowers after them; grown, they come away from the foot up, and the leaves go up as light.
// Motes of it rise.
//#include things.glsl
const int VINES=2,BITS=80,LEAVES=15,FLOWERS=4,MOTES=20;
const int VERTICES=6*(VINES*BITS+VINES*LEAVES*2+VINES*FLOWERS+MOTES);
out vec2 at;                 // along the vine (blocks), across it; on a leaf, a flower, a mote: where on it
flat out int what;           // 0 a vine, 1 a leaf's half, 2 a mote, 3 a flower
flat out vec4 form;          // its own number, how many pixels it is, its own, how it shows
out vec2 ends;               // how much of it is there, how lit (or how far come away)
out float shade;             // how the light falls on it
float grown(int i){return turn(30.0,0.5*float(i)+hash(7.0));}
// how far up it has grown (x) and come away (y)
vec2 reach(int i){float u=grown(i);return vec2(smoothstep(0.0,1.0,min(u/0.55,1.0))*1.08,smoothstep(0.66,1.0,u)*1.12);}
vec3 way(int i,float s){
    float dir=((i%2==0)?1.0:-1.0)*(1.0-2.0*Role);
    // (up to its shoulders, one vine to each, a user's to the one away from the stand: nothing grows over a head)
    float r=0.75+dir*(0.17-1.50*(1.0-s));
    vec3 p=beside(r,mix(0.0,0.64,s),0.070+0.030*sin(TAU*(s*2.5+hash(float(i)+2.0)))+0.010*sin(TAU*(turn(56.0)+s*2.0)));
    // (lower before it than behind)
    p.y-=0.075*sin(TAU*r);
    return p;
}
vec3 out_(vec3 p){vec3 m=vec3(0.0,Size.x*0.45,0.0);return mix(m,p,mix(0.5,1.0,Here)*(1.0+0.08*Flare));}
float pixels(vec3 v){return Screen.y*0.5*Proj[1][1]/max(-v.z,0.1);}
void main(){
    int n=gl_VertexID/6,c=gl_VertexID%6;vec2 k=CORNER[c];
    gl_Position=NOWHERE;at=k;what=0;form=vec4(0.0);ends=vec2(0.0);shade=1.0;
    if(n<VINES*BITS){
        int i=n/BITS,bit=n%BITS;if(Role>0.5&&i>0)return;
        vec2 r=reach(i);
        float s=(float(bit)+k.x*0.5+0.5)/float(BITS),e=0.004;
        float here=smoothstep(0.0,0.012,r.x-s)*smoothstep(0.0,0.10,s-r.y+0.04);
        vec3 a=seen(out_(way(i,s-e))),b=seen(out_(way(i,s+e)));
        float px=pixels(a);
        float half_=0.0155*mix(1.0,0.40,s)*smoothstep(0.0,0.12,r.x-s+0.02),wide=max(half_,0.7/px);
        vec3 v=strip(a,b,k.y,wide*3.0);
        at=vec2(s*8.0,k.y*3.0);what=0;form=vec4(hash(float(i)),wide*px,0.0,min(1.0,half_*px/0.7+0.3));
        ends=vec2(here*Here*clear(v),exp(-sq((r.x-s)/0.08)));
        gl_Position=Proj*vec4(v,1.0);return;
    }
    n-=VINES*BITS;
    if(n<VINES*LEAVES*2){
        // a leaf: two halves folded along its rib
        int i=n/(LEAVES*2),m=(n/2)%LEAVES,half_=n%2;if(Role>0.5&&i>0)return;
        vec2 r=reach(i);
        float s=(float(m)+0.6)/(float(LEAVES)+0.2),own=hash(float(m)+10.0*float(i)+30.0),side=(m%2==0)?1.0:-1.0;
        float open=smoothstep(0.0,0.18,r.x-s),gone=smoothstep(0.0,0.30,r.y-s);
        if(open<=0.0||gone>=1.0)return;
        // (it opens a little too far and settles)
        open*=1.0+0.18*sin(3.14159*clamp((r.x-s)/0.30,0.0,1.0));
        vec3 p=way(i,s),t=normalize(way(i,s+0.01)-way(i,s-0.01)),o=normalize(vec3(p.x/Size.y,0.0,p.z/Size.z)+1e-4);
        vec3 f=normalize(cross(t,o));
        vec3 rib=normalize(t*0.40+o*0.45+f*side*0.95+vec3(0.0,0.30,0.0));
        rib=normalize(rib+0.10*f*sin(TAU*(turn(70.0)+own)));
        vec3 across=normalize(cross(rib,o)),up=normalize(cross(across,rib));
        float size=mix(0.125,0.200,own)*mix(1.0,0.66,s)*open*(1.0-0.75*gone)*(1.0-0.18*Role);
        // come away: up and round, turning
        p+=(o*0.10+vec3(0.0,0.36,0.0))*gone+f*0.07*sin(9.0*gone+own*6.0)*gone;
        float fold=mix(1.30,0.42,min(open,1.0))+0.10*sin(TAU*(turn(64.0)+own));
        float side2=half_==0?-1.0:1.0;
        float along=k.x*0.5+0.5,out2=k.y*0.5+0.5;
        vec3 wing=across*side2*cos(fold)+up*sin(fold);
        vec3 q=p+rib*size*along+wing*size*0.44*out2-up*size*0.18*along*along;
        vec3 v=seen(out_(q));
        at=vec2(along,out2*side2);what=1;form=vec4(own,size*pixels(v),gone,1.0);
        ends=vec2(Here*clear(v)*(1.0-gone*gone),gone);
        shade=abs(dot(normalize(cross(rib,wing)),normalize(vec3(0.35,0.80,0.45))));
        gl_Position=Proj*vec4(v,1.0);return;
    }
    n-=VINES*LEAVES*2;
    if(n<VINES*FLOWERS){
        // a flower on the vine, its face outward
        int i=n/FLOWERS,m=n%FLOWERS;if(Role>0.5&&i>0)return;
        vec2 r=reach(i);
        float s=(float(m)+0.95)/(float(FLOWERS)+0.05),own=hash(float(m)+10.0*float(i)+70.0);
        float open=smoothstep(0.04,0.22,r.x-s*0.93),gone=smoothstep(0.0,0.22,r.y-s);
        if(open<=0.0||gone>=1.0)return;
        vec3 p=way(i,min(s,1.0)),o=normalize(vec3(p.x/Size.y,0.35,p.z/Size.z)+1e-4);
        vec3 a=normalize(cross(vec3(0.0,1.0,0.0),o)),b=cross(o,a);
        float turn_=own*TAU+0.25*sin(TAU*(turn(48.0)+own))+1.2*(1.0-open),ca=cos(turn_),sa=sin(turn_);
        float size=mix(0.080,0.115,own)*(0.35+0.65*open)*(1.0-0.5*gone)*(1.0-0.15*Role);
        p+=o*0.035+vec3(0.0,0.30,0.0)*gone;
        vec3 v=seen(out_(p+((a*ca+b*sa)*k.x+(b*ca-a*sa)*k.y)*size*1.1));
        at=k*1.1;what=3;form=vec4(own,size*pixels(v),open,1.0);ends=vec2(Here*clear(v)*(1.0-gone),gone);
        gl_Position=Proj*vec4(v,1.0);return;
    }
    n-=VINES*FLOWERS;
    if(n<MOTES){
        if(Role>0.5&&n%2==1)return;
        float o=hash(float(n)+200.0),rate=floor(40.0+34.0*o),u=turn(rate,o),g=round_(rate,o),own=hash(float(n)+210.0,g);
        float h=mix(0.02,0.75,hash(float(n)+220.0,g))+0.34*u;
        vec3 p=beside(hash(float(n)+220.0,g)>0.44?0.42+0.66*own:own+0.10*sin(TAU*(u+own)),h,0.08+0.17*hash(float(n)+230.0,g));
        float show=smoothstep(0.0,0.2,u)*(1.0-smoothstep(0.6,1.0,u))*(0.7+0.3*sin(TAU*turn(300.0,own)));
        vec3 v=seen(out_(p));
        float px=pixels(v),size=mix(0.014,0.032,own*own),r=max(size,1.2/px);
        v.xy+=k*r*3.2;at=k*3.2;what=2;form=vec4(own,r*px,0.0,1.0);ends=vec2(show*Here*clear(v),0.0);
        gl_Position=Proj*vec4(v,1.0);
    }
}
