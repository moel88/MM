#version 150
// What goes round King Crimson and its user (2.234.0): the dial of a clock about its waist, a band of dark glass between
// two bright rims with its twelve hours made of blocks; and its hand going round, the band and each hour burning as they are
// passed. Again and again some hours are erased: the band breaks off there and they crumble, the hand is past them in the
// same moment, and a while later they are there again (all of them as its stand erases time itself). And blocks of the
// body's light coming away, rising and burning out.
//#include things.glsl
//#include crimson.glsl
const int HOURS=12,BLOCKS=50,PARTS=6,PIECES=26;
const int EACH=18*PARTS+18*BLOCKS,VERTICES=18*PIECES+HOURS*EACH+6+6+18;
out vec2 at;                 // where on the shape (-1 to 1)
flat out int what;           // 0 a block's face, 1 soft light, 2 the band's glass, 3 the hand, 4 the band's rim, 5 the light where the hand meets it
flat out vec4 form;          // how it shows, how hot it is, how the light falls on it, half its width in pixels
flat out int edge;           // which of its sides end the figure it is a block of (1 right, 2 left, 4 above, 8 below)
// The hours, I to XII, seven blocks high, a line above and below as on a dial: every block's column*128 + row*16 + which of
// the four beside it are there (the three tables are written by tools/stand/aura_lab/hours.py).
const int[366] CELL=int[366](1,139,258,156,172,188,204,220,97,231,354,1,139,259,395,514,156,412,172,428,188,444,204,460,220,476,97,231,355,487,610,1,139,259,395,515,651,770,156,412,668,172,428,684,188,444,700,204,460,716,220,476,732,97,231,355,487,611,743,866,1,139,259,395,515,643,771,907,1026,156,412,924,172,420,932,188,568,824,204,580,836,220,728,97,231,355,483,611,743,867,995,1122,1,139,259,387,515,651,770,156,668,164,676,312,568,324,580,472,97,227,355,487,611,739,866,1,139,259,387,515,651,771,907,1026,156,668,924,164,676,940,312,568,956,324,580,972,472,988,97,227,355,487,611,739,867,999,1122,1,139,259,387,515,651,771,907,1027,1163,1282,156,668,924,1180,164,676,940,1196,312,568,956,1212,324,580,972,1228,472,988,1244,97,227,355,487,611,739,867,999,1123,1255,1378,1,139,259,387,515,651,771,907,1027,1163,1283,1419,1538,156,668,924,1180,1436,164,676,940,1196,1452,312,568,956,1212,1468,324,580,972,1228,1484,472,988,1244,1500,97,227,355,487,611,739,867,999,1123,1255,1379,1511,1634,1,139,259,395,515,643,771,907,1026,156,404,916,172,544,800,188,688,204,576,832,220,472,984,97,231,355,487,611,739,867,999,1122,1,139,259,387,515,651,770,148,660,288,544,432,320,576,216,728,97,231,355,483,611,743,866,1,139,259,387,515,651,771,907,1026,148,660,924,288,544,940,432,956,320,576,972,216,728,988,97,231,355,483,611,743,867,999,1122,1,139,259,387,515,651,771,907,1027,1163,1282,148,660,924,1180,288,544,940,1196,432,956,1212,320,576,972,1228,216,728,988,1244,97,231,355,483,611,743,867,999,1123,1255,1378);
const int[13] FIRST=int[13](0,11,31,60,92,115,147,188,238,270,293,325,366);
const int[12] WIDTH=int[12](3,5,7,9,7,9,11,13,9,7,9,11);
const float R=0.26,BLOCK=0.0262,BAND=0.118;  // how far outside the body the dial is, how big a block of an hour, half how high the band is
float ease(float x){x=clamp(x,0.0,1.0);return x*x*(3.0-2.0*x);}
// The dial's own axes on the body's: low at the body's left hip, high at its right, swaying (level from before and behind:
// seen from either, its near side is never before its far one).
vec3 tilt(vec3 p){return pitch(roll(p,0.25+0.04*sin(TAU*turn(11.0))),0.02+0.05*sin(TAU*turn(17.0,0.3)));}
vec3 out_(vec3 p){vec3 m=vec3(0.0,Size.x*0.44,0.0);return m+p*mix(0.35,1.0,Here)*(1.0+0.10*Flare);}
// A way on the body's axes, on the camera's.
vec3 way(vec3 d){return (View*vec4(-Face.y*d.x+Face.x*d.z,d.y,Face.x*d.x+Face.y*d.z,0.0)).xyz;}
// How far round the dial an hour is (it goes slowly round the body), and where its middle is.
float round_to(float hour){return TAU*(hour/12.0+turn(4.0)+0.25);}
vec3 dial(float hour,float far,float up){float a=round_to(hour);return tilt(vec3(cos(a)*far,up,sin(a)*far));}
// How far an hour has crumbled away (x), and is there again after it (y): 0 to 1.
vec2 erased(float hour){
    vec2 e=vec2(0.0,1.0);
    for(int k=0;k<2;k++){
        float t=since(float(k)),h=hour-gone(float(k));
        if(h>0.4&&h<SKIPPED-0.4)e=t<0.8?vec2(ease((t+0.88-0.09*h)/0.55),1.0):vec2(0.0,min(e.y,ease((t-1.30-0.17*h)/0.50)));
        if(e.x>0.0||e.y<1.0)break;
    }
    if(Cut>-WHIRL&&Cut<3.0){
        // (time itself: every one as the hand whirls by, and there again one after another)
        float far=ahead(hour);
        e=Cut<0.95?vec2(max(e.x,ease((Cut-whirl(far))/0.30)),e.y):vec2(e.x,min(e.y,ease((Cut-1.05-0.07*far)/0.45)));
    }
    return e;
}
// How it still burns from the hand's passing it: 1 as it passes.
float passed(float hour){
    float b=0.0;
    for(int k=0;k<2;k++){
        float h=hour-gone(float(k)),t=(turn(24.0,Seed)+float(k)-(hour-(h>SKIPPED?SKIPPED:0.0))/(12.0-SKIPPED))*LAP;
        if(h>0.0&&h<SKIPPED)t=since(float(k)); // (the ends of what is erased: as the hand leaps over it)
        if(h<0.4||h>SKIPPED-0.4)b=max(b,smoothstep(0.0,0.07,t)*exp(-max(t,0.0)));
    }
    if(Cut>-WHIRL&&Cut<3.0){float t=Cut-whirl(ahead(hour));b=max(b,smoothstep(0.0,0.07,t)*exp(-2.0*max(t,0.0)));}
    return b;
}
// One of the three faces of a block that are seen from here (0 to its right or left, 1 above or below, 2 before or behind):
// its corner k, how the light falls on it, and which way it looks.
vec3 block(vec3 c,vec3 X,vec3 Y,vec3 Z,int f,vec2 k,out float lit,out float side){
    vec3 n=f==0?X:f==1?Y:Z,u=f==0?Z:X,v=f==1?Z:Y;
    side=dot(n,-c)>0.0?1.0:-1.0;
    lit=dot(normalize(n)*side,way(vec3(0.0,1.0,0.0)));
    return c+n*side+u*k.x+v*k.y;
}
// How far a place on the dial (its way from the middle, and where it is) is on the far side of it: 0 to 1.
float away(vec3 r,vec3 C){return smoothstep(-0.1,0.7,-dot(way(r),normalize(-C)));}
float pixels(vec3 v){return Screen.y*0.5*Proj[1][1]/max(-v.z,0.1);}
void main(){
    int n=gl_VertexID;vec2 k=CORNER[n%6];
    gl_Position=NOWHERE;at=k;what=0;form=vec4(0.0);edge=0;
    vec3 v=vec3(0.0);
    float some=Role>0.5?1.0:0.0,reach=Size.y+R-0.06*some,fine=1.0-0.30*some,band=BAND*fine;
    if(n<18*PIECES){
        // a block coming away from the body: rising, turning over, smaller and smaller, burnt out
        int i=n/18,f=n%18/6;if(Role>0.5&&i%2==1)return;
        float o=hash(float(i)+1.0),rate=floor(38.0+34.0*hash(float(i)+51.0)),u=turn(rate,o),g=round_(rate,o);
        float a=hash(float(i)+101.0,g),b=hash(float(i)+151.0,g),c=hash(float(i)+201.0,g);
        float low=mix(0.02,0.78,b),rise=0.24*(0.6+0.8*c),h=low+rise*u;
        vec3 p=beside(aside(a,low+rise),h,0.02+0.24*u*(0.4+c));
        float big=mix(0.016,0.034,c*c)*ease(u/0.10)*(1.0-ease((u-0.25)/0.75))*(1.0+0.5*Flare+0.5*shock());
        float t=TAU*(b+(c>0.5?1.0:-1.0)*0.45*u);
        vec3 X=pitch(yaw(vec3(1,0,0),t),0.8*t),Y=pitch(yaw(vec3(0,1,0),t),0.8*t),Z=pitch(yaw(vec3(0,0,1),t),0.8*t);
        vec3 m=vec3(0.0,Size.x*0.55,0.0);vec3 C=seen(mix(m,p,mix(0.35,1.0,Here)*(1.0+0.12*Flare)));
        float lit,side;v=block(C,way(X)*big,way(Y)*big,way(Z)*big,f,k,lit,side);
        if(big*pixels(C)<0.35)return;
        form=vec4(Here*clear(C),1.0-smoothstep(0.0,0.55,u),lit,big*pixels(C));edge=15;
        gl_Position=Proj*vec4(v,1.0);return;
    }
    n-=18*PIECES;
    if(n<HOURS*EACH){
        // the hours, the furthest first: what is nearer is drawn over it
        int j=n/EACH,c=n%EACH;
        vec3 X0=way(vec3(1.0,0.0,0.0)),Z0=way(vec3(0.0,0.0,1.0));
        float far=atan(-Z0.z,-X0.z)/TAU-turn(4.0)-0.25;
        int first=int(floor(far*12.0+0.5)),step_=(j+1)/2*(j%2==0?1:-1),h=int(mod(float(first+step_),12.0)); // (% of less than nothing is anything at all)
        float hour=float(h);int which=h==0?11:h-1;
        if(c<18*PARTS){
            // its share of the band: the glass, then the two rims
            int l=c/(6*PARTS),i=c/6%PARTS;
            float m=hour+(float(i)+0.5)/float(PARTS)-0.5,w=0.5/float(PARTS);
            vec2 e=erased(mod(m,12.0));float there=(1.0-e.x)*e.y;if(there<=0.01)return;
            float x=k.x*w*(l==0?there:min(1.0,1.04*there)),burn=passed(mod(m,12.0)),y=l==0?k.y*band*there:l==1?-band:band;
            vec3 C=seen(out_(dial(m,reach,0.0)));
            if(l==0){v=seen(out_(dial(m+x,reach,y)));what=2;form=vec4(Here*clear(v)*(1.0-0.45*some)*(1.0-0.35*away(dial(m,1.0,0.0),C)),max(burn,2.0*e.x*(1.0-e.x)),there,1.0);}
            else{
                vec3 A=seen(out_(dial(m+x,reach,y))),B=seen(out_(dial(m+x+0.02,reach,y)));
                float half_=max(0.0095*fine,0.75/pixels(A));v=strip(A,B,k.y,half_);what=4;form=vec4(Here*clear(A)*there,burn,0.0,half_*pixels(A));
            }
            gl_Position=Proj*vec4(v,1.0);return;
        }
        if(Role>0.5&&h%3!=0)return;
        c-=18*PARTS;
        vec2 e=erased(hour);float burn=passed(hour),a=round_to(hour),u=BLOCK*fine;
        vec3 r=tilt(vec3(cos(a),0.0,sin(a))),s=tilt(vec3(-sin(a),0.0,cos(a))),y=tilt(vec3(0.0,1.0,0.0)),M=r*reach;
        // (it reads from behind the body, too: dimmer there)
        vec3 C0=seen(out_(M));float back=dot(way(r),-C0)<0.0?-1.0:1.0,dim=away(r,C0);s*=back;
        // (their sides first, then their faces, which lie before them)
        int b=c<12*BLOCKS?c/12:(c-12*BLOCKS)/6,f=c<12*BLOCKS?c%12/6:2;
        if(b>=FIRST[which+1]-FIRST[which])return;
        int cell=CELL[FIRST[which]+b],col=cell/128,row=cell/16%8,sides=cell%16;
        // its own moment to go and to come
        float o=hash(float(b)+31.0*float(which),lap(0.0)),o2=hash(float(b)+7.0,float(which)+60.0),o3=hash(float(b)+3.0,float(which)+90.0);
        float go=ease((e.x*1.7-0.7*o)),come=ease((e.y*1.6-0.6*o2)),big=(1.0-go)*come;if(big<=0.01)return;
        vec3 p=M+r*back*0.5*u+s*(float(col)-0.5*float(WIDTH[which]-1))*u+y*(3.0-float(row))*u;
        p+=(r*(0.06+0.22*o2)+y*(0.04+0.28*o3)+s*0.22*(o-0.5))*go*go;
        vec3 C=seen(out_(p));float half_=0.5*u*big*(1.0+0.9*go),t=go*2.4*(o2-0.5);
        float lit,side;v=block(C,way(s*cos(t)+y*sin(t))*half_,way(y*cos(t)-s*sin(t))*half_,way(r)*half_,f,k,lit,side);
        // (between two blocks that stand together there is no side)
        if(big>0.98&&(f==0&&(sides&(side>0.0?1:2))!=0||f==1&&(sides&(side>0.0?4:8))!=0))return;
        form=vec4(Here*clear(C),max(burn,max(4.0*go*(1.0-go),1.0-come))*(1.0-0.5*dim),(f==2?0.42:lit-0.55)-0.62*dim,half_*pixels(C));
        gl_Position=Proj*vec4(v,1.0);return;
    }
    n-=HOURS*EACH;
    float now=hand()+12.0*whirled(),t=since(0.0),shown=1.0-smoothstep(-0.10,0.0,t)*(1.0-smoothstep(0.0,0.14,t));
    if(n<6){
        // the hand
        float l0=0.40*reach,l1=reach-0.03,x=k.x*0.5+0.5,l=mix(l0,l1,x*shown);
        vec3 A=seen(out_(dial(now,l,0.0))),B=seen(out_(dial(now,l+0.01,0.0)));
        float half_=max(0.024,1.6/pixels(A));
        v=strip(A,B,k.y,half_);what=3;at=vec2(x,k.y);form=vec4(Here*clear(A)*shown,1.0,0.0,half_*pixels(A));
        gl_Position=Proj*vec4(v,1.0);return;
    }
    n-=6;
    if(n<6){
        // where it meets the band: the moment that is now
        float up=k.y*(band+0.035)*(0.4+0.6*shown);
        vec3 A=seen(out_(dial(now,reach+0.012,up))),B=seen(out_(dial(now,reach+0.012,up+0.01)));
        float half_=max(0.030,2.0/pixels(A));
        v=strip(A,B,k.x,half_);what=5;form=vec4(Here*clear(A)*shown,1.0,0.0,half_*pixels(A));
        gl_Position=Proj*vec4(v,1.0);return;
    }
    n-=6;
    if(n<18){
        // a flash where it leaves the time it was in, and one where it comes back; and a bigger one where it is as time itself is gone
        bool all_=n>=12;if(all_)t=Cut;
        vec3 C=seen(out_(dial(all_?now:gone(0.0)+(n<6?0.0:SKIPPED),reach,0.0)));
        float f=smoothstep(-0.06,0.03,t)*exp(-6.0*max(t,0.0));if(f<0.01)return;
        v=C+vec3(k*(all_?0.34:0.21)*(0.6+0.4*f),0.02);what=1;form=vec4(Here*clear(C)*f,1.0,1.0,1.0);
        gl_Position=Proj*vec4(v,1.0);
    }
}
