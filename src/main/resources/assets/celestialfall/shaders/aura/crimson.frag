#version 150
in vec2 at;flat in int what;flat in vec4 form;flat in int edge;
out vec4 fragColor;
const vec3 BLOOD=vec3(0.17,0.00,0.06),CRIMSON=vec3(0.56,0.00,0.15),SCARLET=vec3(1.00,0.04,0.11),EMBER=vec3(1.00,0.52,0.46),PALE=vec3(1.00,0.82,0.76);
void main(){
    if(what==1){
        // soft light
        float l=dot(at,at),g=exp(-3.4*l)*(1.0-smoothstep(0.75,1.0,l));
        vec3 col=mix(CRIMSON,mix(SCARLET,PALE,form.z*g),form.y);
        fragColor=vec4(col*g,g*0.55)*form.x;return;
    }
    if(what==2){
        // the band: dark glass, light in it where the hand has just been
        float a=mix(0.40,0.66,form.y);
        fragColor=vec4(mix(BLOOD,CRIMSON,0.25+0.75*form.y)*a+SCARLET*0.22*form.y,a)*form.x;return;
    }
    if(what==3){
        // the hand: a blade, widest a little way out, pale in its middle
        float w=smoothstep(0.0,0.30,at.x)*(1.0-smoothstep(0.72,1.0,at.x)),x=abs(at.y)/max(w,0.02),px=1.2/max(form.w,1.0);
        float body=1.0-smoothstep(0.62-px,0.62+px,x),rim=1.0-smoothstep(1.0-px,1.0+px,x);
        vec3 col=mix(SCARLET,PALE,1.0-smoothstep(0.10,0.55,x));
        fragColor=vec4(mix(BLOOD,col,body)*rim,rim)*form.x;return;
    }
    if(what==4){
        float g=1.0-smoothstep(0.35,1.0,abs(at.y));
        fragColor=vec4(mix(SCARLET,EMBER,form.y)*g,g)*form.x;return;
    }
    if(what==5){
        float g=exp(-5.0*at.x*at.x)*(1.0-smoothstep(0.70,1.0,abs(at.y)))*(1.0-smoothstep(0.6,1.0,abs(at.x)));
        fragColor=vec4(mix(SCARLET,PALE,smoothstep(0.35,0.95,g))*g,0.8*g)*form.x;return;
    }
    // a block's face: lit from above
    float hot=form.y,l=form.z;
    vec3 col=l>0.0?mix(SCARLET,EMBER,l):mix(SCARLET,BLOOD,min(1.0,-1.5*l));
    col=mix(col,l>=0.0?PALE:EMBER,0.85*hot*(l<0.0?0.5:1.0));
    float w=1.0-min(0.40,1.1/max(form.w,1.0)),line=0.0;
    if((edge&1)!=0)line=max(line,step(w,at.x));if((edge&2)!=0)line=max(line,step(w,-at.x));
    if((edge&4)!=0)line=max(line,step(w,at.y));if((edge&8)!=0)line=max(line,step(w,-at.y));
    col=mix(col,mix(BLOOD,CRIMSON,hot),line*0.85*smoothstep(2.6,4.0,form.w));
    fragColor=vec4(col,1.0)*form.x;
}
