#version 330 core

// Anti-aliased rounded boxes from a signed distance field.
// Params.x is the corner radius. Params.y selects the style:
//   0   filled
//   > 0 soft shadow with that blur radius
//   < 0 outline of that thickness

in vec2 v_Local;
in vec2 v_HalfSize;
in vec2 v_Params;
in vec4 v_Color;

out vec4 color;

float roundedBox(vec2 p, vec2 halfSize, float radius) {
    vec2 q = abs(p) - halfSize + radius;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - radius;
}

void main() {
    float radius = min(v_Params.x, min(v_HalfSize.x, v_HalfSize.y));
    float effect = v_Params.y;
    float distance = roundedBox(v_Local, v_HalfSize, radius);
    float alpha;

    if (effect > 0.0) {
        alpha = 1.0 - smoothstep(-effect, effect, distance);
    } else {
        alpha = clamp(0.5 - distance, 0.0, 1.0);
        if (effect < 0.0) alpha *= clamp(distance - effect + 0.5, 0.0, 1.0);
    }

    if (alpha <= 0.0) discard;
    color = vec4(v_Color.rgb, v_Color.a * alpha);
}
