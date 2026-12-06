uniform float uBandDirection;
// Previous width, next width, corner radius. A zero width marks an outside cap.
uniform vec3 uBandShape;

float roundStepJunction(float distance, float x, float y, float width, float height, float adjacent) {
    if (adjacent == 0.0) {
        float r = min(uBandShape.z, min(height, width) * 0.5);
        if (x > width - r && y < r) {
            distance = length(vec2(x - width + r, y - r)) - r;
        }
        return max(distance, -y);
    }

    float stepWidth = abs(width - adjacent);
    float r = min(uBandShape.z, min(height, stepWidth) * 0.5);
    if (width > adjacent) {
        if (x > width - r && y < r) {
            distance = length(vec2(x - width + r, y - r)) - r;
        }

        // Feather the exposed ledge and leave the joined section continuous.
        float stepX = clamp(x, adjacent + r, width - r);
        return max(distance, -length(vec2(x - stepX, y)));
    }
    if (width < adjacent && y < r) {
        float centerX = width + r;
        float concave = max(x - centerX, r - length(vec2(x - centerX, y - r)));
        return min(distance, concave);
    }
    return distance;
}

float stepBandDistance(vec2 position, vec2 halfExtents) {
    float x = halfExtents.x + position.x * uBandDirection;
    float y = halfExtents.y + position.y;
    float width = halfExtents.x * 2.0;
    float height = halfExtents.y * 2.0;
    float distance = x - width;
    if (y <= halfExtents.y) {
        distance = roundStepJunction(distance, x, y, width, height, uBandShape.x);
    } else {
        distance = roundStepJunction(distance, x, height - y, width, height, uBandShape.y);
    }
    return max(distance, -x);
}
