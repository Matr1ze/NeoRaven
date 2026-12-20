package xyz.daikirai.module.render;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.network.play.client.C02PacketUseEntity.Action;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.ClientTickEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.Phase;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.render.furiah.module.hit.FuriahHitEffects;
import xyz.daikirai.render.furiah.module.hit.HitContext;
import xyz.daikirai.render.furiah.module.hit.HitStyle;

public final class FuriahHitEffectModule extends VisualModule {
   private static final long CONFIRM_NANOS = 500000000L;
   private static final HitStyle[] STYLES = HitStyle.values();
   private static FuriahHitEffectModule instance;
   private final SliderSetting mode = this.mode("Style", 0, styleNames());
   private final SliderSetting trigger = this.mode("Hit trigger", 0, "Confirmed", "Every attack");
   private final ColorSetting tint = this.color("Color", -10050305);
   private final SliderSetting size = this.slider("Size", 1.0, 0.5, 2.0, 0.05, "x");
   private final SliderSetting speed = this.slider("Speed", 1.0, 0.25, 3.0, 0.05, "x");
   private final SliderSetting opacity = this.slider("Opacity", 85.0, 5.0, 100.0, 1.0, "%");
   private final ButtonSetting follow = this.toggle("Follow target", true);
   private final ButtonSetting throughWalls = this.toggle("Through walls", false);
   private final Map<Integer, FuriahHitEffectModule.Pending> pending = new HashMap<>();
   private FuriahHitEffects effects;
   private WorldClient world;

   public FuriahHitEffectModule(int key) {
      super("Hit Effect", key);
      instance = this;
   }

   private static String[] styleNames() {
      String[] result = new String[STYLES.length];

      for (int i = 0; i < STYLES.length; i++) {
         result[i] = STYLES[i].displayName();
      }

      return result;
   }

   @Override
   public String getInfo() {
      return this.mode.getDisplay(false);
   }

   @Override
   public void onEnable() {
      this.reset();
   }

   @Override
   public void onDisable() {
      this.reset();
   }

   private void reset() {
      this.world = mc.field_71441_e;
      this.pending.clear();
      if (this.effects != null) {
         this.effects.clear();
      }
   }

   public static void attackPacket(C02PacketUseEntity packet) {
      FuriahHitEffectModule module = instance;
      if (module != null && module.isEnabled() && packet.func_149565_c() == Action.ATTACK) {
         if (mc.func_152345_ab()) {
            module.capture(packet);
         } else {
            mc.func_152344_a(() -> module.capture(packet));
         }
      }
   }

   private void capture(C02PacketUseEntity packet) {
      if (this.isEnabled() && mc.field_71441_e != null && mc.field_71439_g != null) {
         if (this.world != mc.field_71441_e) {
            this.reset();
         }

         Entity target = packet.func_149564_a(this.world);
         if (target instanceof EntityLivingBase && target != mc.field_71439_g && !target.field_70128_L) {
            EntityLivingBase living = (EntityLivingBase)target;
            if (this.effects == null) {
               this.effects = new FuriahHitEffects();
            }

            HitContext hit = this.effects.measure(living);
            if (this.trigger.getInput() == 1.0) {
               this.spawn(hit);
            } else {
               this.pending.put(hit.targetId, new FuriahHitEffectModule.Pending(hit, living.field_70737_aN, System.nanoTime()));
            }
         }
      }
   }

   @SubscribeEvent
   public void tick(ClientTickEvent event) {
      if (event.phase == Phase.END) {
         if (this.world != mc.field_71441_e || mc.field_71439_g == null) {
            this.reset();
         }

         if (!this.pending.isEmpty() && this.world != null) {
            long now = System.nanoTime();
            Iterator<FuriahHitEffectModule.Pending> entries = this.pending.values().iterator();

            while (entries.hasNext()) {
               FuriahHitEffectModule.Pending entry = entries.next();
               EntityLivingBase target = (EntityLivingBase)entry.hit.target;
               if (now - entry.time > 500000000L || this.world.func_73045_a(entry.hit.targetId) != target) {
                  entries.remove();
               } else if (target.field_70737_aN > entry.hurt) {
                  this.spawn(entry.hit);
                  entries.remove();
               } else {
                  entry.hurt = target.field_70737_aN;
               }
            }
         }
      }
   }

   private void spawn(HitContext hit) {
      this.effects
         .spawn(
            STYLES[(int)this.mode.getInput()],
            hit,
            this.tint.color(),
            (float)this.size.getInput(),
            (float)this.speed.getInput(),
            (float)this.opacity.getInput() / 100.0F,
            this.follow.isToggled()
         );
   }

   @SubscribeEvent
   public void render(RenderWorldLastEvent event) {
      if (this.world != mc.field_71441_e) {
         this.reset();
      }

      if (this.world != null && this.effects != null && mc.field_71439_g != null && mc.func_175606_aa() != null) {
         this.effects.render(event.partialTicks, this.tint.color(), this.throughWalls.isToggled());
      }
   }

   private static final class Pending {
      private final HitContext hit;
      private final long time;
      private int hurt;

      private Pending(HitContext hit, int hurt, long time) {
         this.hit = hit;
         this.hurt = hurt;
         this.time = time;
      }
   }
}
