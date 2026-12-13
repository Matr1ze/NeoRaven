#version 120

varying vec2 uv;
uniform sampler2D Sampler0;
uniform vec2 uStep;

void main() {
    vec2 diagonal = vec2(uStep.x, -uStep.y);
    vec4 corners = texture2D(Sampler0, uv + uStep) + texture2D(Sampler0, uv - uStep)
                 + texture2D(Sampler0, uv + diagonal) + texture2D(Sampler0, uv - diagonal);
    gl_FragColor = texture2D(Sampler0, uv) * 0.5 + corners * 0.125;
}
