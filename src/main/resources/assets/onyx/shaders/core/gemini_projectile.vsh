#version 120
varying vec4 vertexColor;
varying vec2 uvCoord;

void main() {
    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;
    vertexColor = gl_Color;
    uvCoord = gl_MultiTexCoord0.xy;
}
