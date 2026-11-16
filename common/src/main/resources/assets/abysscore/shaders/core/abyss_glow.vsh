#version 150

// "Glow" material (POSITION_COLOR): soft additive glows, rays, sparks and the sky's extra stars.
// Positions arrive camera-relative, so their length is the fog distance.

in vec3 Position;
in vec4 Color;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform int FogShape;

out vec4 vertexColor;
out float vertexDistance;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    vertexColor = Color;
    vertexDistance = FogShape == 0 ? length(Position) : max(length(Position.xz), abs(Position.y));
}
