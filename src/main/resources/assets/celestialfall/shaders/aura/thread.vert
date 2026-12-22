#version 150
// What goes round Stone Free and its user (2.233.0): threads winding up round the body, two strands twisted into each, light
// running along them; one of them now and then drawing a butterfly beside it.
//#include things.glsl
const int THREADS=5,STRANDS=2,BITS=84,LINE=120;
const int VERTICES=6*(THREADS*STRANDS*BITS+LINE);
out vec2 at;                 // along the thread (blocks), across it (-1..1)
flat out int what;           // 0 a thread, 1 the butterfly's
flat out vec4 form;          // its own number, half its width (pixels), its light's place, how it shows
out vec2 ends;               // how much of it is there, how lit
// A point of thread i's way round the body, s 0 to 1 from its foot to its end.
vec3 way(int i,float s){
    float o=hash(float(i)+1.0),dir=(i%2==0)?1.0:-1.0;
    float rounds=mix(1.2,1.75,hash(float(i)+5.0));
    float h=mix(-0.01,1.07,s)+0.030*sin(TAU*(s*2.0+turn(30.0+4.0*float(i))));
    // (it winds less and less as it climbs, and goes up behind the head: never over the face)
    float r=0.75+0.07*sin(TAU*(turn(5.0+2.0*float(i))+o))-dir*rounds*pow(max(1.0-s,0.0),1.45);
    float off=mix(0.05,0.15,hash(float(i)+9.0))+0.035*sin(TAU*(s*3.0-turn(44.0)+o))+0.10*smoothstep(0.86,1.0,s);
    vec3 p=beside(r,h,off);
    // it slants: lower before it than behind
    p.y-=0.09*sin(TAU*r+0.8*(o-0.5));
    return p;
}
vec3 out_(vec3 p){vec3 m=vec3(0.0,Size.x*0.55,0.0);return mix(m,p,mix(0.4,1.0,Here)*(1.0+0.10*Flare));}
vec3 strand(int i,int j,float s){
    vec3 p=way(i,s),t=normalize(way(i,s+0.004)-way(i,s-0.004)+1e-5),u=normalize(cross(t,vec3(0.0,1.0,0.0))+1e-4),w=cross(u,t);
    float a=TAU*(s*17.0+0.5*float(j));
    return out_(p+(u*cos(a)+w*sin(a))*0.0105);
}
// The butterfly, one line: a wing's loop after another, the great ones above and the small below, and its two feelers.
vec2 wings(float t){
    float w=t*4.0;int i=int(min(w,3.999));float f=w-float(i),a=3.14159*f;
    // left great, left small, right small, right great
    bool left=i<2,great=i==0||i==3;
    float mid=great?0.62:-0.72,len=great?1.0:0.68,open=great?0.62:0.50;
    float th=mid+(left?1.0:-1.0)*(great?1.0:1.0)*open*cos(a),r=len*pow(max(sin(a),0.0),0.72);
    return vec2((left?-1.0:1.0)*cos(th)*r,sin(th)*r);
}
void main(){
    int n=gl_VertexID/6,c=gl_VertexID%6;vec2 k=CORNER[c];
    gl_Position=NOWHERE;at=k;what=0;form=vec4(0.0);ends=vec2(0.0);
    if(n<THREADS*STRANDS*BITS){
        int bit=n%BITS,j=(n/BITS)%STRANDS,i=n/(BITS*STRANDS);if(Role>0.5&&i>=2)return;
        float o=hash(float(i)+1.0);
        // it winds up round the body and off it: the part of its way it lies on now
        float u=turn(28.0+5.0*float(i),o),len=0.62,to=u*(1.0+len),from=to-len;
        float s=mix(max(from,0.0),min(to,1.0),(float(bit)+k.x*0.5+0.5)/float(BITS));
        float here=smoothstep(0.0,0.10,s-from)*smoothstep(0.0,0.05,to-s)*smoothstep(0.0,0.05,s)*(1.0-smoothstep(0.93,1.0,s));
        float e=0.0035;vec3 a=seen(strand(i,j,s-e)),b=seen(strand(i,j,s+e));
        float px=Screen.y*0.5*Proj[1][1]/max(-a.z,0.1),half_=0.0090,wide=max(half_,0.7/px);
        vec3 v=strip(a,b,k.y,wide*4.0);
        float lit=exp(-sq((to-s)/0.10))+0.6*exp(-sq((fract(s*1.4-turn(150.0)+o)-0.5)/0.05));
        at=vec2(s*6.0,k.y*4.0);what=0;form=vec4(o,wide*px,float(j),min(1.0,half_*px/0.7+0.35));ends=vec2(here*Here*clear(v),lit);
        gl_Position=Proj*vec4(v,1.0);return;
    }
    n-=THREADS*STRANDS*BITS;
    if(n<LINE){
        // drawn from end to end, up it flies a while, and it is drawn away again
        float o=hash(300.0+Role),rate=20.0,u=turn(rate,o),g=round_(rate,o),own=hash(301.0,g);
        float drawn=smoothstep(0.02,0.20,u),gone=smoothstep(0.80,0.96,u);
        float s=mix(gone,drawn,(float(n)+k.x*0.5+0.5)/float(LINE));if(drawn-gone<0.004)return;
        float fly=smoothstep(0.16,0.95,u);
        vec3 mid=beside(0.44+0.46*own+0.16*fly+0.02*sin(TAU*turn(80.0)),mix(0.42,0.70,own)+0.26*fly,0.24+0.10*sin(TAU*(fly+own)));
        vec3 o_=normalize(vec3(mid.x/Size.y,0.0,mid.z/Size.z)+1e-4),a_=normalize(cross(vec3(0.0,1.0,0.0),o_));
        vec3 up=normalize(vec3(0.0,1.0,0.0)+0.35*o_+0.30*a_*sin(TAU*turn(46.0)));a_=normalize(cross(up,cross(a_,up)));vec3 f=normalize(cross(a_,up));
        float flap=0.55+0.55*sin(TAU*turn(330.0));flap*=smoothstep(0.14,0.24,u);
        float size=0.170*(1.0-0.15*Role),e=0.003;
        vec2 p0=wings(clamp(s-e,0.0,0.9999)),p1=wings(clamp(s+e,0.0,0.9999));
        vec3 q0=mid+(a_*p0.x*cos(flap)+f*abs(p0.x)*sin(flap)+up*p0.y)*size,q1=mid+(a_*p1.x*cos(flap)+f*abs(p1.x)*sin(flap)+up*p1.y)*size;
        vec3 a=seen(out_(q0)),b=seen(out_(q1));
        float px=Screen.y*0.5*Proj[1][1]/max(-a.z,0.1),half_=0.0085,wide=max(half_,0.7/px);
        vec3 v=strip(a,b,k.y,wide*4.0);
        float lit=exp(-sq((drawn-s)/0.06))*(1.0-smoothstep(0.20,0.30,u))+0.55*exp(-sq((fract(s-turn(120.0))-0.5)/0.10));
        at=vec2(s*3.0,k.y*4.0);what=1;form=vec4(own,wide*px,0.0,min(1.0,half_*px/0.7+0.35));ends=vec2(Here*clear(v),lit);
        gl_Position=Proj*vec4(v,1.0);
    }
}
