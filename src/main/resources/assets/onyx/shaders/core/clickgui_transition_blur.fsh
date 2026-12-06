#version 120

varying vec2 uv;
uniform sampler2D Sampler0;
uniform vec2 uStep;
uniform float uOpacity;

void main() {
    // The foreground target is premultiplied, so convolve opacity and colour together.
    vec4 color = texture2D(Sampler0, uv) * 0.227027;
    color += (texture2D(Sampler0, uv - uStep * 0.353)
            + texture2D(Sampler0, uv + uStep * 0.353)) * 0.316216;
    color += (texture2D(Sampler0, uv - uStep * 0.824)
            + texture2D(Sampler0, uv + uStep * 0.824)) * 0.070270;
    gl_FragColor = color * uOpacity;
}
