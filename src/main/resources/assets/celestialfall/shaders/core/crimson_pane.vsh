#version 150

// A square pane of what was far off, broken out of the world in the time King Crimson erased (2.237.0,
// client/stand/CrimsonVoid). What is said of each corner beside its place: where it was on the cube round the camera the
// picture was broken along (UV0: -1 to 1 each way on a side of it, UV2.x: which side); how it burns along its edges, how far
// it has gone out of the world's light, how much a light runs over it, how much of it is there (Color); which corner it is
// (Normal.xy: -1 or 1 each way); and its own chance, and whether it is a whole square or a quarter of one (UV2.y).

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;
in vec3 Normal;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec2 on;
out vec4 look;
out vec2 corner;
flat out int side;
flat out int chance;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    on = UV0;
    look = Color;
    corner = Normal.xy;
    side = UV2.x;
    chance = UV2.y;
}
