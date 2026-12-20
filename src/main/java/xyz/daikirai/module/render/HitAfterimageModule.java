package xyz.daikirai.module.render;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.entity.living.LivingEvent.LivingJumpEvent;
import net.minecraftforge.event.world.WorldEvent.Unload;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.ClientTickEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.Phase;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.render.HitAfterimageRenderer;
import xyz.daikirai.render.HitAfterimageSnapshot;

public final class HitAfterimageModule extends Module {
   private final List<HitAfterimageSnapshot> images = new ArrayList<>();
   private final Map<EntityLivingBase, HitAfterimageModule.Observation> observed = new IdentityHashMap<>();
   private final HitAfterimageRenderer renderer = new HitAfterimageRenderer();
   private SliderSetting duration;
   private SliderSetting opacity;
   private SliderSetting selfInterval;
   private ButtonSetting players;
   private ButtonSetting mobs;
   private ButtonSetting self;
   private ButtonSetting selfTimed;
   private ButtonSetting selfJump;
   private ButtonSetting selfLand;
   private ColorSetting color;
   private WorldClient world;
   private EntityPlayer selfPlayer;
   private boolean wasGrounded;
   private boolean timerRunning;
   private long nextSelfTime;
   private long timerPeriod;
   private int lastSelfTick = Integer.MIN_VALUE;

   public HitAfterimageModule(int key) {
      super("Hit Afterimage", Category.render, key);
   }

   @Override
   public void link() {
      this.duration = (SliderSetting)ModuleManager.setting(this, "Duration");
      this.opacity = (SliderSetting)ModuleManager.setting(this, "Opacity");
      this.players = (ButtonSetting)ModuleManager.setting(this, "Players");
      this.mobs = (ButtonSetting)ModuleManager.setting(this, "Mobs");
      this.color = (ColorSetting)ModuleManager.setting(this, "Color");
      this.self = (ButtonSetting)ModuleManager.setting(this, "Self");
      this.selfTimed = (ButtonSetting)ModuleManager.setting(this, "Self: Timed");
      this.selfInterval = (SliderSetting)ModuleManager.setting(this, "Self: Interval");
      this.selfJump = (ButtonSetting)ModuleManager.setting(this, "Self: On jump");
      this.selfLand = (ButtonSetting)ModuleManager.setting(this, "Self: On land");
   }

   private void clear() {
      this.images.clear();
      this.observed.clear();
      this.resetSelf();
      this.world = mc.field_71441_e;
   }

   @Override
   public void onEnable() {
      this.clear();
   }

   @Override
   public void onDisable() {
      this.clear();
   }

   @SubscribeEvent
   public void unload(Unload event) {
      if (event.world == this.world) {
         this.clear();
         this.world = null;
      }
   }

   @SubscribeEvent
   public void tick(ClientTickEvent event) {
      if (event.phase == Phase.END && this.isEnabled()) {
         if (this.world != mc.field_71441_e) {
            this.clear();
         }

         if (this.world != null && mc.field_71439_g != null) {
            long now = System.nanoTime();
            this.images.removeIf(image -> image.alpha(now, this.lifetime()) <= 0.0F);

            for (HitAfterimageModule.Observation observation : this.observed.values()) {
               observation.present = false;
            }

            for (Entity entity : this.world.field_72996_f) {
               if (entity instanceof EntityLivingBase && entity != mc.field_71439_g && !entity.field_70128_L) {
                  EntityLivingBase living = (EntityLivingBase)entity;
                  boolean allowed = living instanceof EntityPlayer ? this.players.isToggled() : this.mobs.isToggled();
                  if (allowed) {
                     HitAfterimageModule.Observation old = this.observed.get(living);
                     int hurt = living.field_70737_aN;
                     float health = living.func_110143_aJ();
                     boolean hit = hurt > (old == null ? 0 : old.hurt) || old != null && health < old.health - 0.01F;
                     if (old == null) {
                        old = new HitAfterimageModule.Observation();
                        this.observed.put(living, old);
                     }

                     old.present = true;
                     old.hurt = hurt;
                     old.health = health;
                     if (hit && (old.lastImage == 0L || now - old.lastImage >= 50000000L)) {
                        old.lastImage = now;
                        if (this.images.size() >= 24) {
                           this.images.remove(0);
                        }

                        this.images.add(new HitAfterimageSnapshot(living, now));
                     }
                  }
               }
            }

            Iterator<HitAfterimageModule.Observation> it = this.observed.values().iterator();

            while (it.hasNext()) {
               if (!it.next().present) {
                  it.remove();
               }
            }

            this.sampleSelf(now);
         } else {
            this.clear();
         }
      }
   }

   private void resetSelf() {
      this.selfPlayer = null;
      this.wasGrounded = false;
      this.timerRunning = false;
      this.nextSelfTime = this.timerPeriod = 0L;
      this.lastSelfTick = Integer.MIN_VALUE;
   }

   private boolean prepareSelf(long now) {
      if (this.self.isToggled()
         && mc.field_71439_g != null
         && !mc.field_71439_g.field_70128_L
         && mc.field_71439_g.func_70089_S()
         && !mc.field_71439_g.func_175149_v()
         && !mc.func_147113_T()) {
         if (this.selfPlayer != mc.field_71439_g) {
            this.resetSelf();
            this.selfPlayer = mc.field_71439_g;
            this.wasGrounded = this.selfPlayer.field_70122_E;
         }

         long period = Math.max(50000000L, (long)(this.selfInterval.getInput() * 1.0E9));
         if (this.selfTimed.isToggled()) {
            if (!this.timerRunning || this.timerPeriod != period) {
               this.nextSelfTime = now + period;
            }

            this.timerRunning = true;
            this.timerPeriod = period;
         } else {
            this.timerRunning = false;
            this.nextSelfTime = 0L;
         }

         return true;
      } else {
         if (this.selfPlayer != null) {
            this.images.removeIf(image -> image.entity == this.selfPlayer);
         }

         this.resetSelf();
         return false;
      }
   }

   private void sampleSelf(long now) {
      if (this.prepareSelf(now)) {
         boolean landed = !this.wasGrounded && this.selfPlayer.field_70122_E;
         this.wasGrounded = this.selfPlayer.field_70122_E;
         boolean due = this.timerRunning && now >= this.nextSelfTime;
         if (due) {
            this.nextSelfTime = now + this.timerPeriod;
         }

         if (due || landed && this.selfLand.isToggled()) {
            this.addSelf(now);
         }
      }
   }

   @SubscribeEvent
   public void jump(LivingJumpEvent event) {
      if (this.isEnabled() && event.entityLiving == mc.field_71439_g && mc.field_71441_e != null) {
         if (this.world != mc.field_71441_e) {
            this.clear();
         }

         long now = System.nanoTime();
         if (this.prepareSelf(now) && this.selfJump.isToggled()) {
            this.addSelf(now);
         }
      }
   }

   private void addSelf(long now) {
      if (this.lastSelfTick != this.selfPlayer.field_70173_aa) {
         this.lastSelfTick = this.selfPlayer.field_70173_aa;
         if (this.images.size() >= 24) {
            this.images.remove(0);
         }

         this.images.add(new HitAfterimageSnapshot(this.selfPlayer, now));
      }
   }

   @SubscribeEvent(priority = EventPriority.LOW)
   public void render(RenderWorldLastEvent event) {
      if (this.isEnabled()) {
         if (this.world != mc.field_71441_e) {
            this.clear();
         }

         if (this.world != null && mc.field_71439_g != null && mc.func_175606_aa() != null) {
            long now = System.nanoTime();
            this.images.removeIf(image -> image.alpha(now, this.lifetime()) <= 0.0F);
            this.renderer.render(this.images, event.partialTicks, now, this.lifetime(), this.color.color(), (float)this.opacity.getInput() / 100.0F);
         }
      }
   }

   private long lifetime() {
      return (long)(this.duration.getInput() * 1.0E9);
   }

   private static final class Observation {
      float health;
      int hurt;
      long lastImage;
      boolean present;

      private Observation() {
      }
   }
}
