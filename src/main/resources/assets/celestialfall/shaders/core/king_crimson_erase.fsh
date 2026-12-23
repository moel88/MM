#version 150
// The time erased over the screen of King Crimson's user (2.235.0, its R held; client CrimsonEraseHud): the user of this
// mod's own clip of it, its black cut away (tools/stand/make_crimson_erase.py). Each of its nineteen pictures has its
// painting's colours and how far each place is inside its shape; between two of them the shape is as far between, so its
// torn edges travel, and the painting turns from the one into the other: a frame of its own at any moment, sharp at any size.
uniform sampler2D Sampler0;
uniform vec2 ScreenSize;
// the picture it comes from and the one it goes to (column, row), and how far it is between them
uniform vec4 Cells;
uniform float Between;
// how far in it has come (1: as large as covers the screen), how much its shape has worn away (its pixels) and how much of it shows
uniform float Zoom;
uniform float Worn;
uniform float Alpha;
in vec2 uv;
out vec4 fragColor;
const vec2 CELL=vec2(640.0,386.0),SHEET=vec2(4.0,5.0);
const float STEPS=4.0;
vec4 picture(vec2 cell,vec2 p){vec2 h=0.75/CELL;return texture(Sampler0,(cell+clamp(p,h,1.0-h))/SHEET);}
void main(){
    // it covers the screen whatever its shape, its middle in the middle
    float size=max(ScreenSize.x/CELL.x,ScreenSize.y/CELL.y)*Zoom;
    vec2 p=(uv-0.5)*ScreenSize/(CELL*size)+0.5;p.y=1.0-p.y;
    vec4 a=picture(Cells.xy,p),b=picture(Cells.zw,p);
    float inside=(mix(a.a,b.a,Between)*255.0-128.0)/STEPS-Worn;
    vec3 c=mix(a.rgb,b.rgb,Between);
    // its edge a pixel or two soft on the screen, lit along it, and its light spilling a little past it
    float shape=smoothstep(-1.1,1.1,inside*size);
    float rim=exp(-abs(inside)/1.6),spill=exp(-max(-inside,0.0)/8.0)*smoothstep(-31.0,-20.0,inside);
    c+=vec3(0.95,0.50,0.86)*rim*0.30;
    float alpha=shape+(1.0-shape)*spill*0.44;
    fragColor=vec4(min(c,vec3(1.0)),alpha*Alpha);
}
