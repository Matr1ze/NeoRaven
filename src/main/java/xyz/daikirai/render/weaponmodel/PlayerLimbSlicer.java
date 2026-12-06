package xyz.daikirai.render.weaponmodel;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.model.PositionTextureVertex;
import net.minecraft.client.model.TexturedQuad;
import net.minecraft.util.Vec3;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.mixin.ModelBoxWeaponAccessor;

/** Splits a skinned cuboid at the elbow or knee, interpolating the original skin UVs. */
final class PlayerLimbSlicer {
    private static final class Vertex {
        final float x, y, z, u, v;

        Vertex(float x, float y, float z, float u, float v) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.u = u;
            this.v = v;
        }
    }

    private static final class Polygon {
        final List<Vertex> vertices;
        final float nx, ny, nz;

        Polygon(List<Vertex> vertices, float nx, float ny, float nz) {
            this.vertices = vertices;
            this.nx = nx;
            this.ny = ny;
            this.nz = nz;
        }
    }

    static final class SegmentedLimb {
        private final List<Polygon> upper;
        private final List<Polygon> lower;

        SegmentedLimb(List<Polygon> upper, List<Polygon> lower) {
            this.upper = upper;
            this.lower = lower;
        }

        void draw(boolean lowerHalf) {
            GL11.glBegin(GL11.GL_TRIANGLES);
            for (Polygon polygon : lowerHalf ? lower : upper) {
                GL11.glNormal3f(polygon.nx, polygon.ny, polygon.nz);
                for (int i = 1; i + 1 < polygon.vertices.size(); i++) {
                    vertex(polygon.vertices.get(0));
                    vertex(polygon.vertices.get(i));
                    vertex(polygon.vertices.get(i + 1));
                }
            }
            GL11.glEnd();
        }

        private static void vertex(Vertex vertex) {
            GL11.glTexCoord2f(vertex.u, vertex.v);
            GL11.glVertex3f(vertex.x, vertex.y, vertex.z);
        }
    }

    private static final Map<ModelRenderer, Optional<SegmentedLimb>> CACHE = new WeakHashMap<>();

    private PlayerLimbSlicer() {
    }

    public static SegmentedLimb getSegmented(ModelRenderer part, boolean arm) {
        if (part == null) {
            return null;
        }
        return CACHE.computeIfAbsent(part, key -> Optional.ofNullable(slicePart(key, arm))).orElse(null);
    }

    private static SegmentedLimb slicePart(ModelRenderer part, boolean arm) {
        List<Polygon> rawPolys = new ArrayList<>();
        for (ModelBox box : part.cubeList) {
            for (TexturedQuad quad : ((ModelBoxWeaponAccessor) box).weaponModel$quads()) {
                PositionTextureVertex[] vertices = quad.vertexPositions;
                List<Vertex> list = new ArrayList<>(vertices.length);
                for (PositionTextureVertex vertex : vertices) {
                    Vec3 position = vertex.vector3D;
                    list.add(new Vertex((float) position.xCoord / 16F, (float) position.yCoord / 16F,
                            (float) position.zCoord / 16F, vertex.texturePositionX, vertex.texturePositionY));
                }
                Vec3 edge1 = vertices[1].vector3D.subtract(vertices[0].vector3D);
                Vec3 edge2 = vertices[2].vector3D.subtract(vertices[0].vector3D);
                Vec3 normal = edge1.crossProduct(edge2).normalize();
                rawPolys.add(new Polygon(list, (float) normal.xCoord, (float) normal.yCoord, (float) normal.zCoord));
            }
        }
        if (rawPolys.isEmpty()) {
            return null;
        }

        // Center X around 0 (vanilla arm cuboids are offset slightly in X depending on classic/slim).
        float minX = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        for (Polygon poly : rawPolys) {
            for (Vertex v : poly.vertices) {
                if (v.x < minX) minX = v.x;
                if (v.x > maxX) maxX = v.x;
            }
        }
        float centerX = (minX + maxX) * 0.5F;

        float topY = arm ? -0.125F : 0.0F;
        float splitY = arm ? 0.25F : 0.375F;

        List<Polygon> upperPolys = new ArrayList<>();
        List<Polygon> lowerPolys = new ArrayList<>();

        for (Polygon poly : rawPolys) {
            List<Vertex> centered = new ArrayList<>(poly.vertices.size());
            for (Vertex v : poly.vertices) {
                centered.add(new Vertex(v.x - centerX, v.y, v.z, v.u, v.v));
            }
            List<Vertex> upperClipped = clipByY(centered, splitY, true);
            if (upperClipped.size() >= 3) {
                upperPolys.add(new Polygon(shiftY(upperClipped, -topY), poly.nx, poly.ny, poly.nz));
            }
            List<Vertex> lowerClipped = clipByY(centered, splitY, false);
            if (lowerClipped.size() >= 3) {
                lowerPolys.add(new Polygon(shiftY(lowerClipped, -splitY), poly.nx, poly.ny, poly.nz));
            }
        }

        if (upperPolys.isEmpty() || lowerPolys.isEmpty()) {
            return null;
        }
        return new SegmentedLimb(upperPolys, lowerPolys);
    }

    private static List<Vertex> shiftY(List<Vertex> verts, float dy) {
        List<Vertex> out = new ArrayList<>(verts.size());
        for (Vertex v : verts) {
            out.add(new Vertex(v.x, v.y + dy, v.z, v.u, v.v));
        }
        return out;
    }

    /**
     * Clips polygon against {@code y <= splitY} (keepLess == true) or {@code y >= splitY} (keepLess == false).
     */
    private static List<Vertex> clipByY(List<Vertex> input, float splitY, boolean keepLess) {
        List<Vertex> out = new ArrayList<>(input.size() + 2);
        int n = input.size();
        if (n == 0) {
            return out;
        }
        Vertex prev = input.get(n - 1);
        boolean prevIn = keepLess ? (prev.y <= splitY + 1.0E-5F) : (prev.y >= splitY - 1.0E-5F);
        for (int i = 0; i < n; i++) {
            Vertex curr = input.get(i);
            boolean currIn = keepLess ? (curr.y <= splitY + 1.0E-5F) : (curr.y >= splitY - 1.0E-5F);
            if (currIn) {
                if (!prevIn) {
                    out.add(intersectY(prev, curr, splitY));
                }
                out.add(curr);
            } else if (prevIn) {
                out.add(intersectY(prev, curr, splitY));
            }
            prev = curr;
            prevIn = currIn;
        }
        return out;
    }

    private static Vertex intersectY(Vertex a, Vertex b, float splitY) {
        float dy = b.y - a.y;
        float t = Math.abs(dy) < 1.0E-6F ? 0.5F : (splitY - a.y) / dy;
        t = Math.max(0.0F, Math.min(1.0F, t));
        return new Vertex(
                a.x + (b.x - a.x) * t,
                splitY,
                a.z + (b.z - a.z) * t,
                a.u + (b.u - a.u) * t,
                a.v + (b.v - a.v) * t);
    }
}
