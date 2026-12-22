// What everything that goes round a body in its aura shares (2.233.0): the body (where it stands, which way it faces, how
// big it is), the camera, and the clock. The shapes are made here out of nothing but the number of the corner: placed
// about the body as it stands this frame, in blocks (x to its right, y up from its feet, z the way it faces).
uniform mat4 View;           // the world's axes to the camera's
uniform mat4 Proj;
uniform vec3 Base;           // the body's feet, from the camera
uniform vec2 Face;           // the way it faces (x, z)
uniform vec3 Size;           // how tall it is, and half its width and depth
uniform float Role;          // 0 a stand, 1 its user (who has less of everything)
uniform float Here;          // 0..1: how much of the aura is here
uniform float Flare;         // 0..1: bursting into its pose
uniform float Turned;        // 0..1: turned to its other colour
uniform float Clock;         // 0..1, once round in 240 seconds
uniform float Seed;          // 0..1, this stand's and its user's own
uniform vec2 Screen;
uniform vec4 FaceA;          // the stand's face, from the camera (the camera's axes), and how far it is turned to it (0: from behind, or none there)
uniform vec4 FaceB;          // its user's

const float TAU=6.2831853;
// Where something that goes round a whole number of times (k) while the clock goes round once is in its round, 0 to 1;
// and which of its rounds that is (0 to k-1), begun at its own place (o).
float turn(float k){return fract(Clock*k);}
float turn(float k,float o){return fract(Clock*k+o);}
float round_(float k,float o){return mod(floor(Clock*k+o),k);}
float sq(float x){return x*x;} // (pow(x,2.0) is undefined below zero)
float hash(float n){return fract(sin(n*12.9898+Seed*53.117+4.1414)*43758.5453);}
float hash(float a,float b){return hash(a*17.31+b*3.77+1.9);}
vec3 roll(vec3 p,float a){float c=cos(a),s=sin(a);return vec3(c*p.x-s*p.y,s*p.x+c*p.y,p.z);}
vec3 pitch(vec3 p,float a){float c=cos(a),s=sin(a);return vec3(p.x,c*p.y-s*p.z,s*p.y+c*p.z);}
vec3 yaw(vec3 p,float a){float c=cos(a),s=sin(a);return vec3(c*p.x+s*p.z,p.y,-s*p.x+c*p.z);}
// How far out the body reaches at a height (0 its feet, 1 the top of its head), a share of its shoulders.
float shape(float h){
    return mix(mix(mix(0.52,0.66,smoothstep(0.0,0.38,h)),1.0,smoothstep(0.45,0.70,h)),0.52,smoothstep(0.80,0.96,h));
}
// A point beside the body: so far round it (turns), so high, so far off it (blocks).
vec3 beside(float round,float h,float off){
    float a=round*TAU,r=shape(clamp(h,0.0,1.0));
    return vec3(cos(a)*(Size.y*r+off),h*Size.x,sin(a)*(Size.z*mix(1.0,r,0.5)+off));
}
// The same place round it, but never before its face: as high as the head it is beside or behind it.
float aside(float round,float h){return h<0.60?round:0.42+0.66*fract(round);}
// From the body's own axes to the camera's.
vec3 seen(vec3 p){
    vec3 w=Base+vec3(-Face.y*p.x+Face.x*p.z,p.y,Face.x*p.x+Face.y*p.z);
    return (View*vec4(w,1.0)).xyz;
}
// How far something is before a face on the screen, from wherever the two are looked at.
float before(vec3 v,vec4 face){
    vec2 d=v.xy/max(-v.z,0.05)-face.xy/max(-face.z,0.05);
    return face.w*smoothstep(face.z-0.35,face.z-0.05,v.z)*(1.0-smoothstep(0.34,0.48,length(d)*max(-face.z,0.0)));
}
// Less of what is right at the camera, and nothing before either's face (the stand's passes by its user's, too).
float clear(vec3 v){return smoothstep(0.5,1.3,length(v))*(1.0-before(v,FaceA))*(1.0-before(v,FaceB));}
const vec2 CORNER[6]=vec2[](vec2(-1,-1),vec2(1,-1),vec2(1,1),vec2(-1,-1),vec2(1,1),vec2(-1,1));
const vec4 NOWHERE=vec4(2.0,2.0,2.0,1.0);
// A corner of a strip along a line, {@code a} and {@code b} two points of it close together, {@code side} -1 or 1 across, half as wide as said.
vec3 strip(vec3 a,vec3 b,float side,float half_){
    vec2 t=b.xy/max(-b.z,0.05)-a.xy/max(-a.z,0.05);
    float l=length(t);t=l<1e-6?vec2(1.0,0.0):t/l;
    vec3 m=(a+b)*0.5;return m+vec3(vec2(-t.y,t.x)*side*half_,0.0);
}
