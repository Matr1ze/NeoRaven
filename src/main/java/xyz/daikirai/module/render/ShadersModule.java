package xyz.daikirai.module.render;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import xyz.daikirai.client.Chat;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.setting.SliderSetting;

public class ShadersModule extends Module {
   public static ResourceLocation[] shaders;
   public static String[] names;
   public static SliderSetting shader;
   public static int index;
   private final Field shaderIndex = ReflectionHelper.findField(EntityRenderer.class, new String[]{"shaderIndex", "field_147713_ae"});
   private final Method loadShader = ReflectionHelper.findMethod(
      EntityRenderer.class, null, new String[]{"loadShader", "func_175069_a"}, new Class[]{ResourceLocation.class}
   );

   public ShadersModule(int key) {
      super("Shaders", Category.render, key);

      try {
         shaders = (ResourceLocation[])ReflectionHelper.getPrivateValue(
            EntityRenderer.class, mc.field_71460_t, new String[]{"shaderResourceLocations", "field_147712_ad"}
         );
         names = new String[shaders.length];

         for (int i = 0; i < shaders.length; i++) {
            names[i] = shaders[i].func_110623_a().replaceFirst("shaders/post/", "").split("\\.json")[0].toUpperCase();
         }
      } catch (Exception e) {
         return;
      }

      shader = new SliderSetting("Shader", "", "", index, 0.0, names.length - 1, 1.0, names, null);
      this.registerSetting(shader);
   }

   @Override
   public void onDisable() {
      mc.field_71460_t.func_181022_b();
   }

   @Override
   public boolean canBeEnabled() {
      if (!OpenGlHelper.field_148824_g) {
         Chat.print("&b" + this.getName() + "&7: &r&cShaders not supported.");
         return false;
      } else {
         return true;
      }
   }

   @Override
   public void guiUpdate() {
      index = (int)shader.getInput();
   }

   @Override
   public void onUpdate() {
      try {
         boolean active = mc.field_71460_t.func_147702_a();
         if (!active || this.shaderIndex.getInt(mc.field_71460_t) != index) {
            this.shaderIndex.setInt(mc.field_71460_t, index);
            this.loadShader.invoke(mc.field_71460_t, shaders[index]);
         }
      } catch (Exception var2) {
      }
   }
}
