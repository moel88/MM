#version 150
// The time erased over the screen of King Crimson's user (2.235.0): one quad over the whole screen, its corners given in the
// screen's own coordinates (-1 to 1); uv runs 0 to 1 across it, up the screen.
in vec3 Position;
in vec2 UV0;
in vec4 Color;
out vec2 uv;
void main(){gl_Position=vec4(Position.xy,0.0,1.0);uv=UV0;}
