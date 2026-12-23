#version 150

// A block of the world broken loose in the time King Crimson erased (2.236.0, client/stand/CrimsonVoid). What is said of
// each point beside its block's own picture, tint (Color) and light (UV2): how far out of the world's light it is (Color.a:
// 1 still in it, 0 out of it), how it glows as it breaks loose (Normal.x), where on its side it is (Normal.yz: -1 to 1
// across it each way, the corners), and that side's own chance (the four bits of UV2's two that the light leaves: 0 to 255).

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;
in vec3 Normal;

uniform sampler2D Sampler2;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec2 skin;
out vec4 tint;
out vec3 lit;
out float heat;
out vec2 side;
flat out int chance;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    skin = UV0;
    tint = Color;
    lit = texelFetch(Sampler2, UV2 / 16, 0).rgb;
    heat = Normal.x;
    side = Normal.yz;
    chance = (UV2.x & 15) + (UV2.y & 15) * 16;
}
