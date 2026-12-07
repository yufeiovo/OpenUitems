#version 330

uniform sampler2D InSampler;

layout(std140) uniform PostConfig {
    vec4 Step;
};

out vec4 fragColor;

void main() {
    vec4 glow = texture(InSampler, gl_FragCoord.xy * Step.xy);
    fragColor = vec4(glow.rgb * glow.a, glow.a);
}
