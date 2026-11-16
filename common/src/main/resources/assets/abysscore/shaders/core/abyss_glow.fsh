#version 150

// "Glow" material: plain vertex colour, drawn additively (rgb is light added to the scene, alpha the fade).

uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;

in vec4 vertexColor;
in float vertexDistance;

out vec4 fragColor;

float fogFade(float d) {
    if (d <= FogStart) return 1.0;
    if (d >= FogEnd) return 0.0;
    return smoothstep(FogEnd, FogStart, d);
}

void main() {
    vec4 c = vertexColor * ColorModulator;
    fragColor = vec4(c.rgb, c.a * fogFade(vertexDistance));
}
