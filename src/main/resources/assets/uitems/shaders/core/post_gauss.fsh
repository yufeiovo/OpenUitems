#version 330

uniform sampler2D InSampler;

layout(std140) uniform PostConfig {
    vec4 Step;
};

in vec2 texCoord;

out vec4 fragColor;

void main() {
    float falloff = -0.5 / (Step.z * Step.z);
    int radius = int(Step.w);
    vec4 sum = texture(InSampler, texCoord);
    float total = 1.0;
    for (int i = 1; i <= radius; i += 2) {
        float near = exp(float(i * i) * falloff);
        float far = i < radius ? exp(float((i + 1) * (i + 1)) * falloff) : 0.0;
        float weight = near + far;
        vec2 offset = Step.xy * ((float(i) * near + float(i + 1) * far) / weight);
        sum += (texture(InSampler, texCoord + offset) + texture(InSampler, texCoord - offset)) * weight;
        total += 2.0 * weight;
    }
    fragColor = sum / total;
}
