#version 150
// Crazy Diamond's haze (2.233.0): light cut as a gem is. It lies in flat facets, three-cornered, no two at the same slant;
// they tilt slowly, and as one comes round to the light it flashes. Rose, with pale pink, lilac and ice blue in what it
// catches; its outer edge is the facets'. Yellow in its restoration mode.
//#include haze.glsl
const vec2 CELL=vec2(0.20,0.175); // a facet's side and height (blocks)
// A corner of the facets: where it lies (in cells), wandering a little, and how high it stands.
vec3 corner(vec2 i){
    vec2 h=hash2(i);float t=turn(floor(9.0+8.0*h.y)),u=turn(floor(12.0+10.0*h.x));
    vec2 p=i+0.30*vec2(sin(TAU*(h.x+t)),cos(TAU*(h.y+t)));
    return vec3((p.x+0.5*p.y)*CELL.x,p.y*CELL.y,0.075*sin(TAU*(hash(i+3.3)+u)));
}
float side(vec2 a,vec2 b,vec2 p){vec2 e=b-a;return (e.x*(p.y-a.y)-e.y*(p.x-a.x))/length(e);}
void main(){
    float keep=outside();if(keep<=0.004)discard;
    vec2 px=gl_FragCoord.xy,q=(px-Anchor)/max(Scale,1.0),s=pattern(q);
    vec2 a=at(px);
    if(a.x>0.62)discard;
    // the facet it lies in
    vec2 cell=vec2(s.x/CELL.x-0.5*s.y/CELL.y,s.y/CELL.y),base=floor(cell);
    vec3 A=vec3(0.0),B=vec3(0.0),C=vec3(0.0);vec2 who=vec2(0.0);float edge=-1.0;
    for(int y=-1;y<=1;y++)for(int x=-1;x<=1;x++){
        vec2 i=base+vec2(float(x),float(y));
        vec3 p0=corner(i),p1=corner(i+vec2(1,0)),p2=corner(i+vec2(0,1)),p3=corner(i+vec2(1,1));
        float e=min(min(side(p0.xy,p1.xy,s),side(p1.xy,p2.xy,s)),side(p2.xy,p0.xy,s));
        if(e>edge){edge=e;A=p0;B=p1;C=p2;who=i;}
        e=min(min(side(p1.xy,p3.xy,s),side(p3.xy,p2.xy,s)),side(p2.xy,p1.xy,s));
        if(e>edge){edge=e;A=p1;B=p3;C=p2;who=i+vec2(0.5,0.0);}
    }
    edge=max(edge,0.0);
    vec3 n=normalize(cross(B-A,C-A));vec2 mid=(A.xy+B.xy+C.xy)/3.0;float own=hash(who+19.7); // (its own for good: not by where it has drifted to)
    // how it catches the light, and the light's flash on it
    vec3 lamp=normalize(vec3(-0.45,0.65,0.62));
    float lit=clamp(0.5+1.15*(dot(n,lamp)-0.60),0.0,1.0),flash=pow(max(dot(reflect(vec3(0,0,-1),n),lamp),0.0),14.0);
    // (not between two legs: a flash there is a white patch on the body)
    float within=gap(px);flash*=1.0-0.9*within;
    // a facet is lit as its middle is: the light's outer edge runs along the facets'
    vec2 m=at(px+(mid-s)*Scale);
    float reach=mix(0.13,0.27,own)*(1.0+0.30*Flare);
    float glow=1.0-smoothstep(0.0,reach,mix(a.x,m.x,0.80));
    // the light they are cut out of: soft, fading to nothing
    float soft=exp(-a.x/(0.075*(1.0+0.30*Flare)))*(1.0-smoothstep(0.22,0.42,a.x));
    if(glow+soft<=0.004)discard;
    vec3 deep=mix(vec3(0.72,0.06,0.48),vec3(0.92,0.56,0.0),Turned),full=mix(vec3(1.0,0.32,0.70),vec3(1.0,0.87,0.08),Turned),
        pale=mix(vec3(1.0,0.78,0.92),vec3(1.0,0.98,0.62),Turned),ice=mix(vec3(0.66,0.82,1.0),vec3(1.0,0.95,0.74),Turned);
    // (the pale and the blue near the body; further out it is all its own colour)
    vec3 col=lit<0.45?mix(deep,full,lit/0.45):mix(full,own>0.62?ice:pale,(lit-0.45)/0.55*smoothstep(0.10,0.70,glow));
    float line=1.0-smoothstep(0.0,max(0.006,1.3/Scale),edge),rim=exp(-a.x/0.018)*(1.0-within);
    // (a little brighter to one side of a facet, as light lies on glass)
    float across=dot(s-mid,normalize(n.xy+1e-4))/0.12;
    col=mix(col,pale,clamp(0.16*across,0.0,0.3));
    // (a flash is the palest of its colour, not white: against a body a white one looks like a hole in it)
    col=mix(col,mix(pale,vec3(1.0),0.35),clamp(0.9*flash*glow,0.0,1.0));
    col=mix(col,vec3(1.0),clamp(0.35*line*glow,0.0,1.0));
    col=mix(col,pale,0.6*rim);
    float strong=a.y;
    float cover=(pow(glow,1.15)*mix(0.36,0.66,lit)+0.40*flash*glow+0.20*line*glow+0.20*rim)*strong*keep;
    vec3 rgb=col*min(cover,1.0)+mix(full,col,0.5)*0.16*glow*strong*keep;
    float under=0.42*soft*strong*keep*(1.0-min(cover,1.0));
    rgb+=full*under;cover+=0.7*under;
    lay(rgb,cover);
}
