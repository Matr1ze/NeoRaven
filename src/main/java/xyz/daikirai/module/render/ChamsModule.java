package xyz.daikirai.module.render;

import java.util.HashSet;
import net.minecraft.entity.Entity;
import net.minecraftforge.client.event.RenderPlayerEvent.Post;
import net.minecraftforge.client.event.RenderPlayerEvent.Pre;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.client.BotCheck;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;

public class ChamsModule extends Module {
   public static ButtonSetting ignoreBots;
   public static ButtonSetting hidePlayers;
   public static ButtonSetting renderSelf;
   private final HashSet<Entity> rendered = new HashSet<>();

   public ChamsModule(int key) {
      super("Chams", Category.render, key);
   }

   @Override
   public void link() {
      ignoreBots = (ButtonSetting)ModuleManager.setting(this, "Ignore bots");
      hidePlayers = (ButtonSetting)ModuleManager.setting(this, "Hide players");
      renderSelf = (ButtonSetting)ModuleManager.setting(this, "Render self");
   }

   @SubscribeEvent
   public void onPre(Pre e) {
      if (!hidePlayers.isToggled()) {
         if (renderSelf.isToggled() || e.entity != mc.field_71439_g) {
            if (ignoreBots.isToggled()) {
               if (BotCheck.isBot(e.entity)) {
                  return;
               }

               this.rendered.add(e.entity);
            }

            GL11.glEnable(32823);
            GL11.glPolygonOffset(1.0F, -3800000.0F);
         }
      }
   }

   @Override
   public void onDisable() {
      this.rendered.clear();
   }

   @SubscribeEvent
   public void onPost(Post e) {
      if (!hidePlayers.isToggled()) {
         if (renderSelf.isToggled() || e.entity != mc.field_71439_g) {
            if (ignoreBots.isToggled()) {
               if (!this.rendered.contains(e.entity)) {
                  return;
               }

               this.rendered.remove(e.entity);
            }

            GL11.glPolygonOffset(1.0F, 3800000.0F);
            GL11.glDisable(32823);
         }
      }
   }
}
