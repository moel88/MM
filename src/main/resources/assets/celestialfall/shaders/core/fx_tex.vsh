#version 150
// Textured effects (2.167.0, client/vfx/FxTex): a shape from the atlas or a frame of a flipbook, its wearing, palette,
// mode and heat in the two short pairs (UV1: wear and its edge in thousandths; UV2: palette | mode << 5 | flipbook << 8,
// heat in hundredths | the blend to the next frame << 9), and in Normal the corner's place on the shape (-1..1, for noise
// that stays on it; on a flowing mesh: how much its edges fade across it) and the shape's own seed.
in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
out vec4 vertexColor;
out vec2 texCoord;
out vec3 local;
flat out ivec4 params;
void main(){
    gl_Position=ProjMat*ModelViewMat*vec4(Position,1.0);
    vertexColor=Color;texCoord=UV0;local=Normal;params=ivec4(UV1,UV2&0xFFFF);
}
