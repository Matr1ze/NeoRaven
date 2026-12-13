#version 120

varying vec2 uv;
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform float uFraction;
uniform float uOpacity;

void main() {
    gl_FragColor = mix(texture2D(Sampler0, uv), texture2D(Sampler1, uv), uFraction) * uOpacity;
}
