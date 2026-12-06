package xyz.daikirai.render.weaponmodel;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ResourceLocation;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import xyz.daikirai.gui.onyx.render.Shader;

import java.nio.FloatBuffer;

public final class WeaponMeshRenderer {
    private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer(16);
    private static Shader materialShader;

    private WeaponMeshRenderer() {}

    static void multiply(Matrix4f matrix) {
        MATRIX.clear();
        matrix.get(MATRIX);
        GL11.glMultMatrix(MATRIX);
    }

    public static void draw(RbmModel model, BlockDeltaAssetManager.LoadedWeapon weapon, String clip,
                            boolean metallic, float glint, float light) {
        if (model == null || weapon.materialTextures.isEmpty()) return;
        if (materialShader == null) materialShader = Shader.load("weapon_model");
        boolean shaded = materialShader.valid();
        int previousProgram = shaded ? GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM) : 0;
        TextureManager textures = Minecraft.getMinecraft().getTextureManager();
        BlockDeltaAssetManager assets = BlockDeltaAssetManager.getInstance();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_TEXTURE_BIT | GL11.GL_CURRENT_BIT);
        try {
            if (shaded) {
                GL11.glDisable(GL11.GL_ALPHA_TEST);
                materialShader.use();
                materialShader.uniform1i("blade", 0);
                materialShader.uniform1i("mraMap", 2);
                materialShader.uniform1i("normalMap", 3);
                materialShader.uniform1i("maskMap", 4);
                materialShader.uniform1i("patternMap", 5);
                materialShader.uniform1f("worldLight", light);
                materialShader.uniform1f("time", (System.nanoTime() % 100_000_000_000L) / 1_000_000_000.0F);
            }
            GL11.glDisable(GL11.GL_CULL_FACE);
            ResourceLocation fallback = weapon.materialTextures.values().iterator().next();
            for (int pass = 0; pass < 2; pass++) {
                boolean translucent = pass == 1;
                if (translucent) {
                    GL11.glEnable(GL11.GL_BLEND);
                    GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
                } else {
                    GL11.glDisable(GL11.GL_BLEND);
                }
                GL11.glDepthMask(!translucent);
                for (RbmModel.Primitive primitive : model.primitives) {
                    String mat = primitive.material;
                    boolean blur = "motion_blur".equalsIgnoreCase(mat);
                    if (blur && (clip == null || !clip.contains("attack"))) continue;
                    boolean screen = "screen".equalsIgnoreCase(mat) || "logo".equalsIgnoreCase(mat);
                    WeaponAnimationSet.MaterialFlags flags = weapon.metadata.getMaterialFlags(mat);
                    if (translucent != (flags.translucent || blur || screen || "glass".equalsIgnoreCase(mat))) continue;
                    if (shaded) {
                        bind(textures, 2, weapon.materialMraTextures.getOrDefault(mat, assets.getDefaultMraTexture()));
                        bind(textures, 3, weapon.materialNormalTextures.getOrDefault(mat, assets.getDefaultNormalTexture()));
                        ResourceLocation mask = weapon.materialMaskTextures.get(mat);
                        ResourceLocation pattern = weapon.materialPatternTextures.get(mat);
                        boolean energy = metallic && flags.isBloodProfile() && mask != null && pattern != null;
                        if (energy) {
                            bind(textures, 4, mask);
                            bind(textures, 5, pattern);
                        }
                        materialShader.uniform1i("energy", energy ? 1 : 0);
                        materialShader.uniform1i("metallic", metallic && !screen ? 1 : 0);
                        materialShader.uniform1i("emissive", screen ? 1 : 0);
                        materialShader.uniform1f("alphaCutoff", translucent ? .02F : flags.alphaCutoff);
                        materialShader.uniform1f("glint", !translucent && !screen ? glint : 0F);
                    } else {
                        GL11.glEnable(GL11.GL_ALPHA_TEST);
                        GL11.glAlphaFunc(GL11.GL_GREATER, translucent ? .02F : flags.alphaCutoff);
                    }
                    bind(textures, 0, weapon.materialTextures.getOrDefault(mat, fallback));
                    GL11.glEnable(GL11.GL_TEXTURE_2D);
                    int color = weapon.metadata.materialColors.getOrDefault(mat, 0xFFFFFFFF);
                    GL11.glColor4ub((byte) (color >> 16), (byte) (color >> 8), (byte) color, (byte) (color >> 24));
                    triangles(primitive);
                }
            }
        } finally {
            if (shaded) OpenGlHelper.glUseProgram(previousProgram);
            GL11.glPopAttrib();
        }
    }

    private static void bind(TextureManager textures, int unit, ResourceLocation id) {
        GL13.glActiveTexture(GL13.GL_TEXTURE0 + unit);
        ITextureObject texture = textures.getTexture(id);
        if (texture != null) GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture.getGlTextureId());
    }

    private static void triangles(RbmModel.Primitive primitive) {
        GL11.glBegin(GL11.GL_TRIANGLES);
        int count = primitive.indexCount - primitive.indexCount % 3;
        for (int i = 0; i < count; i++) {
            int vertex = primitive.indices[i];
            int p = vertex * 3;
            int uv = vertex * 2;
            GL11.glNormal3f(primitive.skinnedNorm[p], primitive.skinnedNorm[p + 1], primitive.skinnedNorm[p + 2]);
            GL11.glTexCoord2f(primitive.uvs[uv], primitive.uvs[uv + 1]);
            GL11.glVertex3f(primitive.skinnedPos[p], primitive.skinnedPos[p + 1], primitive.skinnedPos[p + 2]);
        }
        GL11.glEnd();
    }
}
