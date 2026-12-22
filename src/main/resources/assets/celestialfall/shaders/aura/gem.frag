#version 150
in vec3 ray;in vec2 at;flat in int what;flat in vec4 form;flat in vec3 eye;flat in vec3 ax;flat in vec3 ay;flat in vec3 az;flat in vec3 cut;flat in vec3 lamp;
uniform float Turned;
out vec4 fragColor;
// a cut diamond: its table, eight facets down to its girdle, eight to its point (its girdle's half width 1)
vec4 plane(int i){
    if(i==0)return vec4(0.0,1.0,0.0,0.46);
    if(i<9){float a=0.7853982*float(i);return vec4(0.64*cos(a),0.768,0.64*sin(a),0.64+0.768*0.04);}
    if(i<17){float a=0.7853982*(float(i)+0.5);return vec4(0.755*cos(a),-0.656,0.755*sin(a),0.755+0.656*0.04);}
    // a piece's: the two sides of its quarter, and the girdle's plane
    if(i==17)return vec4(-(cut.x-cut.z)*0.7071068,0.0,-(cut.z+cut.x)*0.7071068,0.0);
    if(i==18)return vec4(-(cut.x+cut.z)*0.7071068,0.0,-(cut.z-cut.x)*0.7071068,0.0);
    return vec4(0.0,-cut.y,0.0,0.0);
}
bool meet(vec3 o,vec3 d,int n,out float t0,out float t1,out int f0,out int f1){
    t0=-1e5;t1=1e5;f0=0;f1=0;
    for(int i=0;i<n;i++){
        vec4 p=plane(i);float dn=dot(p.xyz,d),on=p.w-dot(p.xyz,o);
        if(abs(dn)<1e-6){if(on<0.0)return false;continue;}
        float t=on/dn;
        if(dn<0.0){if(t>t0){t0=t;f0=i;}}else if(t<t1){t1=t;f1=i;}
    }
    return t1>t0&&t1>0.0;
}
vec4 gem(vec3 r,vec3 deep,vec3 main_,vec3 pale,vec3 ice){
    vec3 d=ax*r.x+ay*r.y+az*r.z;d=normalize(d);
    int n=what==1?20:17;float t0,t1;int f0,f1;
    if(!meet(eye,d,n,t0,t1,f0,f1))return vec4(0.0);
    vec3 p=eye+d*t0,nn=plane(f0).xyz;
    // the nearest other facet's edge
    float near=9.0;for(int i=0;i<n;i++)if(i!=f0){vec4 q=plane(i);float c=dot(q.xyz,nn);near=min(near,(q.w-dot(q.xyz,p))/sqrt(max(1e-6,1.0-c*c)));}
    float line=1.0-smoothstep(0.02,0.05+1.3*form.z,near);
    // the light on the facet, and what is seen in it: the far facets, bent
    float key=0.5+0.5*dot(nn,lamp);
    vec3 in_=refract(d,nn,0.62);float a0,a1;int g0,g1;
    meet(p+in_*1e-3,in_,n,a0,a1,g0,g1);
    vec3 m=plane(g1).xyz;float far=0.5+0.5*dot(reflect(in_,-m),lamp);
    float glint=pow(max(dot(reflect(d,nn),lamp),0.0),18.0);
    float v=0.42*key+0.58*far*far;
    vec3 col=v<0.30?mix(deep,main_,v/0.30*0.6):v<0.62?mix(main_,pale,(v-0.30)/0.32*0.75):mix(pale,mix(ice,vec3(1.0),0.5),(v-0.62)/0.38);
    // a little of the rainbow in it
    col=mix(col,ice,0.45*smoothstep(0.35,0.75,far)*step(0.5,fract(float(g1)*0.37)));
    col=mix(col,vec3(1.0),max(min(1.2*glint,1.0),0.65*line));
    // its outline, dark
    float thick=(t1-t0);
    col=mix(deep*0.55,col,smoothstep(0.02,0.16+1.6*form.z,thick));
    col=mix(col,vec3(1.0),0.7*clamp(form.w,0.0,1.0));
    return vec4(col,1.0)*mix(0.86,1.0,max(line,glint));
}
void main(){
    vec3 deep=mix(vec3(0.70,0.06,0.42),vec3(0.86,0.52,0.0),Turned),main_=mix(vec3(1.0,0.36,0.70),vec3(1.0,0.87,0.08),Turned),
        pale=mix(vec3(1.0,0.76,0.90),vec3(1.0,0.98,0.60),Turned),ice=mix(vec3(0.70,0.88,1.0),vec3(1.0,0.95,0.72),Turned);
    if(what==2){
        vec2 p=abs(at);float l=length(at),aa=clamp(2.4*form.z,0.02,0.6);
        float star=sqrt(p.x*1.4)+sqrt(p.y),body=1.0-smoothstep(0.86-aa,0.86+aa,star),glow=exp(-l*l*3.4)*(1.0-smoothstep(1.2,1.6,l));
        float cover=max(body,0.40*glow);
        fragColor=vec4(mix(main_*0.75*glow,vec3(1.0),body),cover)*form.x;return;
    }
    vec3 dx=dFdx(ray)*0.25,dy=dFdy(ray)*0.25;
    vec4 c=gem(ray-dx-dy*0.5,deep,main_,pale,ice)+gem(ray+dx*0.5-dy,deep,main_,pale,ice)+gem(ray+dx+dy*0.5,deep,main_,pale,ice)+gem(ray-dx*0.5+dy,deep,main_,pale,ice);
    c*=0.25;
    if(c.a<=0.004)discard;
    fragColor=c*form.x;
}
