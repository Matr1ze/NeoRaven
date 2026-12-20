package xyz.daikirai.module.render;

import java.awt.Color;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.scoreboard.ScorePlayerTeam;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.client.BotCheck;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.EspShaders;
import xyz.daikirai.util.GlowShader;
import xyz.daikirai.util.Render3D;
import xyz.daikirai.util.RenderUtils;
import xyz.daikirai.util.Theme;

public class PlayerESPModule extends Module {
   public static PlayerESPModule instance;
   public static SliderSetting typeSetting;
   public static SliderSetting red;
   public static SliderSetting green;
   public static SliderSetting blue;
   public static ButtonSetting disableInLobby;
   public static ButtonSetting rainbow;
   public static ButtonSetting healthBar;
   public static ButtonSetting redOnDamage;
   public static ButtonSetting renderSelf;
   public static ButtonSetting teamColor;
   public static ButtonSetting showInvis;
   public static PlayerESPModule.Type type = PlayerESPModule.Type.Outline;
   public static int color;
   public static boolean shaderPass;
   private static Framebuffer framebuffer;
   private int lastR;
   private int lastG;
   private int lastB;

   public PlayerESPModule(int key) {
      super("PlayerESP", Category.render, key);
      instance = this;
   }

   @Override
   public void link() {
      typeSetting = (SliderSetting)ModuleManager.setting(this, "Type");
      red = (SliderSetting)ModuleManager.setting(this, "Red");
      green = (SliderSetting)ModuleManager.setting(this, "Green");
      blue = (SliderSetting)ModuleManager.setting(this, "Blue");
      disableInLobby = (ButtonSetting)ModuleManager.setting(this, "Disable in lobby");
      rainbow = (ButtonSetting)ModuleManager.setting(this, "Rainbow");
      healthBar = (ButtonSetting)ModuleManager.setting(this, "Health bar");
      redOnDamage = (ButtonSetting)ModuleManager.setting(this, "Red on damage");
      renderSelf = (ButtonSetting)ModuleManager.setting(this, "Render self");
      teamColor = (ButtonSetting)ModuleManager.setting(this, "Team color");
      showInvis = (ButtonSetting)ModuleManager.setting(this, "Show invis");
   }

   @Override
   public void guiUpdate() {
      type = PlayerESPModule.Type.values()[(int)typeSetting.getInput()];
      int r = (int)red.getInput();
      int g = (int)green.getInput();
      int b = (int)blue.getInput();
      if (r != this.lastR || g != this.lastG || b != this.lastB) {
         this.lastR = r;
         this.lastG = g;
         this.lastB = b;
         color = new Color(this.lastR, this.lastG, this.lastB).getRGB();
      }
   }

   public static boolean shouldRender(Entity e) {
      return (renderSelf.isToggled() || e != mc.field_71439_g) && !BotCheck.aboveSpawn(e) && !BotCheck.isBot(e, true);
   }

   public static int color(EntityLivingBase e, float pt) {
      int n = teamColor.isToggled() && e instanceof EntityPlayer ? teamColor(e) : (rainbow.isToggled() ? 0 : color);
      if (redOnDamage.isToggled() && e.field_70737_aN > 1) {
         if (n == 0) {
            n = RenderUtils.rainbow(2L, 0L);
         }

         float f2 = e.field_70737_aN - pt;
         double d = Math.max(0.0, Math.min(1.0, (f2 - 1.0F) / 7.0));
         n = RenderUtils.blendInt(Theme.FLARE.first.getRGB(), n, d);
      }

      return n;
   }

   public static int teamColor(EntityLivingBase e) {
      int n = 16777215;
      String s;
      ScorePlayerTeam team;
      if (e instanceof EntityPlayer
         && (team = (ScorePlayerTeam)e.func_96124_cp()) != null
         && (s = FontRenderer.func_78282_e(team.func_96668_e())).length() >= 2) {
         n = mc.field_71466_p.func_175064_b(s.charAt(1));
      }

      return 0xFF000000 | n & 16777215;
   }

   public static boolean isShader() {
      return type.mode < 0;
   }

   public static void render(EntityLivingBase e, float pt) {
      int n = color(e, pt);
      if (healthBar.isToggled()) {
         Render3D.entityBox(e, 4, n, pt);
      }

      if (type != PlayerESPModule.Type.None && !isShader()) {
         Render3D.entityBox(e, type.mode, n, pt);
      }
   }

   private static Framebuffer framebuffer() {
      if (framebuffer == null || framebuffer.field_147621_c != mc.field_71443_c || framebuffer.field_147618_d != mc.field_71440_d) {
         if (framebuffer != null) {
            framebuffer.func_147608_a();
         }

         framebuffer = new Framebuffer(mc.field_71443_c, mc.field_71440_d, false);
         framebuffer.func_147607_a(9728);
      }

      return framebuffer;
   }

   public static void renderShader(float pt) {
      if (EspShaders.valid(EspShaders.outline())) {
         renderMask(
            pt,
            mc.field_71441_e.field_73010_i,
            player -> player == mc.field_71439_g
               ? Render3D.showSelf(renderSelf)
               : player.field_70725_aQ == 0 && (showInvis.isToggled() || !player.func_82150_aj()) && shouldRender(player),
            player -> {
               int rgb = color(player, pt);
               return rgb == 0 ? RenderUtils.rainbow(2L, 0L) : rgb;
            },
            mask -> {
               if (type != PlayerESPModule.Type.Outline) {
                  GlowShader.get().render(mask, 2, type == PlayerESPModule.Type.Outline_Light_Glow ? 1.5F : 6.5F);
               }

               EspShaders.outline(mask, 2.0F, 0.1F);
            }
         );
      }
   }

   static <E extends Entity> void renderMask(float pt, Iterable<E> entities, Predicate<E> accepts, ToIntFunction<E> color, Consumer<Framebuffer> composite) {
      if (OpenGlHelper.func_148822_b() && EspShaders.valid(EspShaders.fill())) {
         Framebuffer fb = framebuffer();
         RenderManager rm = mc.func_175598_ae();
         boolean shadow = rm.func_178627_a();
         boolean drew = false;
         int mode = GL11.glGetInteger(2976);
         GL11.glMatrixMode(5889);
         GL11.glPushMatrix();
         GL11.glMatrixMode(5888);
         GL11.glPushMatrix();

         try {
            fb.func_147614_f();
            fb.func_147610_a(false);
            Render3D.setupCamera(pt);
            rm.func_178633_a(false);
            GlStateManager.func_179140_f();
            GlStateManager.func_179084_k();
            GlStateManager.func_179141_d();
            GlStateManager.func_179092_a(516, 0.001F);
            GlStateManager.func_179132_a(false);
            GlStateManager.func_179138_g(OpenGlHelper.field_77476_b);
            GlStateManager.func_179090_x();
            GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
            GlStateManager.func_179098_w();
            GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
            shaderPass = true;

            for (E entity : entities) {
               if (accepts.test(entity)) {
                  EspShaders.useFill(color.applyAsInt(entity));
                  rm.func_147936_a(entity, pt, true);
                  EspShaders.fill().stop();
                  drew = true;
               }
            }

            shaderPass = false;
            mc.field_71460_t.func_175072_h();
            mc.func_147110_a().func_147610_a(false);
            Render3D.setupOverlay();
            if (drew) {
               GlStateManager.func_179097_i();
               GlStateManager.func_179132_a(false);
               GlStateManager.func_179140_f();
               GlStateManager.func_179129_p();
               GlStateManager.func_179098_w();
               GlStateManager.func_179147_l();
               GlStateManager.func_179120_a(770, 771, 1, 0);
               GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
               composite.accept(fb);
            }
         } finally {
            EspShaders.fill().stop();
            shaderPass = false;
            rm.func_178633_a(shadow);
            mc.func_147110_a().func_147610_a(false);
            GL11.glMatrixMode(5888);
            GL11.glPopMatrix();
            GL11.glMatrixMode(5889);
            GL11.glPopMatrix();
            GL11.glMatrixMode(mode);
            GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
            GlStateManager.func_179098_w();
            GlStateManager.func_179126_j();
            GlStateManager.func_179132_a(true);
            GlStateManager.func_179089_o();
            GlStateManager.func_179141_d();
            GlStateManager.func_179092_a(516, 0.1F);
            GlStateManager.func_179084_k();
         }
      }
   }

   public enum Type {
      None(0),
      Outline(-1),
      Outline_Light_Glow(-2),
      Outline_Heavy_Glow(-3),
      Box(1),
      Shaded(2),
      _2D(3),
      Ring(6);

      public final int mode;

      Type(int mode) {
         this.mode = mode;
      }
   }
}
