#version 120

varying vec2 texCoord;
varying vec3 viewPosition;
varying vec3 viewNormal;
varying vec4 tint;

void main() {
    vec4 view = gl_ModelViewMatrix * gl_Vertex;
    gl_Position = gl_ProjectionMatrix * view;
    viewPosition = view.xyz;
    viewNormal = normalize(gl_NormalMatrix * gl_Normal);
    texCoord = gl_MultiTexCoord0.xy;
    tint = gl_Color;
}
