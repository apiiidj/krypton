#version 330 core

layout (location = 0) in vec2 Position;
layout (location = 1) in vec2 Local;
layout (location = 2) in vec2 HalfSize;
layout (location = 3) in vec2 Params;
layout (location = 4) in vec4 Color;

layout (std140) uniform MeshData {
    mat4 u_Proj;
    mat4 u_ModelView;
};

out vec2 v_Local;
out vec2 v_HalfSize;
out vec2 v_Params;
out vec4 v_Color;

void main() {
    gl_Position = u_Proj * u_ModelView * vec4(Position, 0.0, 1.0);

    v_Local = Local;
    v_HalfSize = HalfSize;
    v_Params = Params;
    v_Color = Color;
}
