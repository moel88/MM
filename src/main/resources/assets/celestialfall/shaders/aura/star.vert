#version 150
// What goes round Star Platinum and its user (2.233.0): two comets on rings about the body, the star dust that lights up
// behind them and goes out, and stars that open and close beside it.
//#include things.glsl
const int COMETS=2,BITS=44,DUST=56,STARS=20;
const int VERTICES=6*(COMETS*BITS+COMETS+DUST+STARS);
out vec2 at;                 // on the shape: -1..1 each way (a tail: along 0..1, across -1..1)
flat out int what;           // 0 a comet's tail, 1 its head, 2 star dust, 3 a star
flat out vec4 form;          // how strongly it shows, its own number, how big it is (pixels), its glow's share
float pace(int k){return k==0?64.0:-46.0;}
// A point of a comet's ring, so far round it.
vec3 ring(int k,float a){
    vec3 p=vec3(cos(a*TAU)*(Size.y+0.20),0.0,sin(a*TAU)*(Size.y+0.14));
    // (each leans down before the body and up behind it, and sways: it never passes before the face)
    p=k==0?pitch(roll(p,0.42),0.24):pitch(roll(p,-0.46),0.42);
    p=yaw(p,0.40*sin(TAU*(k==0?turn(5.0):turn(4.0,0.3))));
    return p+vec3(0.0,Size.x*(k==0?0.46:0.54),0.0);
}
float head(int k){return turn(pace(k),hash(float(k)+0.5));}
// (coming out, everything flies out of the body to its place)
vec3 out_(vec3 p){vec3 m=vec3(0.0,Size.x*0.55,0.0);return mix(m,p,mix(0.35,1.0,Here)*(1.0+0.12*Flare));}
void main(){
    int n=gl_VertexID/6,c=gl_VertexID%6;vec2 k=CORNER[c];
    gl_Position=NOWHERE;at=k;what=0;form=vec4(0.0);
    if(n<COMETS*BITS){
        int who=n/BITS,bit=n%BITS;if(Role>0.5&&who>0)return;
        float s=(float(bit)+k.x*0.5+0.5)/float(BITS),way=sign(pace(who));
        float len=who==0?0.46:0.36,e=0.004;
        vec3 a=seen(out_(ring(who,head(who)-way*(s*len+e)))),b=seen(out_(ring(who,head(who)-way*(s*len-e))));
        float wide=(who==0?0.080:0.058)*(1.0-0.25*Role);
        vec3 v=strip(a,b,k.y,wide*(1.0-0.55*s));
        at=vec2(s,k.y);what=0;form=vec4(Here*clear(v)*(1.0-0.3*Role),hash(float(who)+3.3),wide,0.0);
        gl_Position=Proj*vec4(v,1.0);return;
    }
    n-=COMETS*BITS;
    vec3 p;float size,glow=1.0,show;float own;
    if(n<COMETS){
        if(Role>0.5&&n>0)return;
        p=ring(n,head(n));size=(n==0?0.21:0.16)*(1.0-0.2*Role)*(1.0+0.5*Flare);show=1.0;own=hash(float(n)+8.1);what=1;
        size*=0.88+0.12*sin(TAU*turn(300.0,own));
    }else if((n-=COMETS)<DUST){
        int who=n%COMETS;if(Role>0.5&&who>0)return;
        own=hash(float(n)+20.0);
        float a=(float(n/COMETS)+0.9*own)/float(DUST/COMETS),way=sign(pace(who));
        // how long since the comet passed it (rounds)
        float since=fract((head(who)-a)*way);
        show=exp(-since*5.0)*smoothstep(0.0,0.012,since)*(1.0-smoothstep(0.72,0.95,since));
        if(show<0.02)return;
        p=ring(who,a);
        vec3 o=normalize(vec3(p.x,0.0,p.z)+1e-4);
        p+=o*(hash(float(n)+41.0)-0.35)*0.11+vec3(0.0,(hash(float(n)+63.0)-0.5)*0.12,0.0);
        p+=(o*0.06+vec3(0.0,-0.10,0.0))*since;
        show*=0.55+0.45*sin(TAU*turn(floor(240.0+200.0*own),own));
        size=mix(0.022,0.060,own*own)*(0.6+0.4*show);what=2;
    }else if((n-=DUST)<STARS){
        if(Role>0.5&&n%2==1)return;
        float o=hash(float(n)+80.0),rate=floor(52.0+38.0*o),u=turn(rate,o),g=round_(rate,o);
        own=hash(float(n)+90.0,g);
        float h=mix(0.06,1.06,hash(float(n)+100.0,g));
        p=beside(aside(own,h),h,0.09+0.15*hash(float(n)+110.0,g));p.y+=0.12*(u-0.5);
        float open=sin(3.14159*u);show=smoothstep(0.0,0.25,open);
        size=mix(0.060,0.150,sq(hash(float(n)+120.0,g)))*pow(max(open,0.0),0.6)*(0.9+0.1*sin(TAU*turn(420.0,own)))*(1.0-0.2*Role)*(1.0+0.4*Flare);what=3;
    }else return;
    vec3 v=seen(out_(p));show*=Here*clear(v);
    float px=Screen.y*0.5*Proj[1][1]/max(-v.z,0.1);
    // (never thinner than shows)
    float r=max(size,1.6/px);show*=min(1.0,size*px/1.6);
    v.xy+=k*r*1.6;at=k*1.6;form=vec4(show,own,r*px,glow);
    gl_Position=Proj*vec4(v,1.0);
}
