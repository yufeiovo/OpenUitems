#version 330

#moj_import <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

void main() {
    vec4 color;
    if (texCoord0.x < 0.0) {
        vec4 behind = texture(Sampler1, gl_FragCoord.xy * ModelOffset.xy);
        color = vec4(behind.rgb, behind.a * vertexColor.a);
    } else {
        color = texture(Sampler0, texCoord0) * vertexColor;
    }
    color *= ColorModulator;
#ifdef MASK
    fragColor = vec4(color.rgb * color.a, color.a);
#else
    if (color.a == 0.0) {
        discard;
    }
    fragColor = color;
#endif
}
