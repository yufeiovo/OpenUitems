#version 330

uniform sampler2D InSampler;

layout(std140) uniform PostConfig {
    vec4 Step;
};

out vec4 fragColor;

void main() {
    int taps = int(Step.z);
    vec2 center = gl_FragCoord.xy * Step.w * Step.xy;
    vec4 sum = vec4(0.0);
    for (int y = 0; y < taps; y++) {
        for (int x = 0; x < taps; x++) {
            sum += texture(InSampler, center + vec2(float(2 * x - taps + 1), float(2 * y - taps + 1)) * Step.xy);
        }
    }
    sum /= float(taps * taps);
#ifdef OPAQUE
    fragColor = vec4(sum.rgb, 1.0);
#else
    fragColor = sum;
#endif
}
