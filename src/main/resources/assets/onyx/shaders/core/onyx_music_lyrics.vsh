#version 120

varying vec2 uv;
varying vec4 atlasBounds;
varying vec4 effects;
varying vec4 ink;

void main() {
    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;
    uv = gl_MultiTexCoord0.xy;
    atlasBounds = gl_MultiTexCoord1;
    effects = gl_MultiTexCoord2;
    ink = gl_Color;
}
