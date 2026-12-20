package xyz.daikirai.module.render;

import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.network.play.client.C02PacketUseEntity.Action;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.world.WorldEvent.Unload;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.render.HandOutlineRenderer;
import xyz.daikirai.render.WeaponWispRenderer;
import xyz.daikirai.render.WispMotion;

public final class WeaponWispsModule extends Module {
   public static final String NAME = "Orbit Particles";
   public static final String LEGACY_NAME = "Weapon Wisps";
   private static final long SWORD_HOME = 1L;
   private static final long PLAYER_HOME = 2L;
   private static final long MAX_HAND_AGE = 250000000L;
   public static WeaponWispsModule instance;
   private final WispMotion motion = new WispMotion();
   private final WeaponWispRenderer renderer = new WeaponWispRenderer();
   private ColorSetting color;
   private SliderSetting size;
   private SliderSetting heldRadius;
   private SliderSetting attackRadius;
   private SliderSetting speed;
   private SliderSetting trail;
   private SliderSetting attackDuration;
   private WorldClient world;
   private Entity owner;
   private EntityLivingBase target;
   private long began;
   private long attackUntil;
   private long handTime;
   private long driftSeed;
   private WispMotion.Point[] handHome;
   private WispMotion.Point previousOwner;
   private boolean handDraw;

   public WeaponWispsModule(int key) {
      super("Orbit Particles", Category.render, key);
      instance = this;
   }

   @Override
   public String saveName() {
      return "Weapon Wisps";
   }

   @Override
   public void link() {
      this.color = (ColorSetting)ModuleManager.setting(this, "Color");
      this.size = (SliderSetting)ModuleManager.setting(this, "Size");
      this.heldRadius = (SliderSetting)ModuleManager.setting(this, "Held radius");
      this.attackRadius = (SliderSetting)ModuleManager.setting(this, "Attack radius");
      this.speed = (SliderSetting)ModuleManager.setting(this, "Speed");
      this.trail = (SliderSetting)ModuleManager.setting(this, "Trail length");
      this.attackDuration = (SliderSetting)ModuleManager.setting(this, "Attack duration");
   }

   @Override
   public void onEnable() {
      this.clear();
   }

   @Override
   public void onDisable() {
      this.clear();
      this.renderer.dispose();
   }

   private void clear() {
      this.motion.clear();
      this.renderer.resetView();
      this.world = mc.field_71441_e;
      this.owner = mc.field_71439_g;
      this.target = null;
      this.handHome = null;
      this.previousOwner = null;
      this.handDraw = false;
      this.began = System.nanoTime();
      this.driftSeed = ThreadLocalRandom.current().nextLong();
      this.attackUntil = this.handTime = 0L;
   }

   private static boolean sword(ItemStack stack) {
      return stack != null && stack.func_77973_b() instanceof ItemSword;
   }

   private boolean ready() {
      return this.isEnabled() && mc.field_71441_e != null && mc.field_71439_g != null && mc.field_71439_g.func_70089_S() && !mc.field_71439_g.func_175149_v();
   }

   private boolean firstPerson() {
      return mc.field_71474_y.field_74320_O == 0 && mc.func_175606_aa() == mc.field_71439_g;
   }

   private void sync() {
      if (this.world != mc.field_71441_e || this.owner != mc.field_71439_g) {
         this.clear();
      }
   }

   public static void attackPacket(C02PacketUseEntity packet) {
      WeaponWispsModule module = instance;
      if (module != null && module.isEnabled() && packet.func_149565_c() == Action.ATTACK) {
         WorldClient sentWorld = mc.field_71441_e;
         if (sentWorld != null) {
            mc.func_152344_a(() -> {
               if (mc.field_71441_e == sentWorld) {
                  module.attacked(packet.func_149564_a(sentWorld));
               }
            });
         }
      }
   }

   private void attacked(Entity entity) {
      this.sync();
      if (this.ready()
         && sword(mc.field_71439_g.func_70694_bm())
         && entity instanceof EntityLivingBase
         && entity != mc.field_71439_g
         && !entity.field_70128_L
         && entity.field_70170_p == this.world) {
         this.target = (EntityLivingBase)entity;
         this.attackUntil = System.nanoTime() + (long)(this.attackDuration.getInput() * 1.0E9);
      }
   }

   @SubscribeEvent
   public void unload(Unload event) {
      if (event.world == this.world) {
         this.clear();
      }
   }

   @SubscribeEvent(priority = EventPriority.LOW)
   public void world(RenderWorldLastEvent event) {
      this.handDraw = false;
      this.sync();
      if (!this.ready()) {
         this.motion.clear();
         this.target = null;
         this.handHome = null;
      } else if (!mc.func_147113_T()) {
         long now = System.nanoTime();
         double seconds = (now - this.began) / 1.0E9;
         this.renderer.captureWorld(event.partialTicks);
         WispMotion.Point player = position(mc.field_71439_g, event.partialTicks);
         if (this.previousOwner != null && player.minus(this.previousOwner).length() > 12.0) {
            this.clear();
            this.renderer.captureWorld(event.partialTicks);
            seconds = 0.0;
         }

         this.previousOwner = player;
         boolean holdingSword = sword(mc.field_71439_g.func_70694_bm());
         if (this.target != null
            && (
               !holdingSword
                  || now >= this.attackUntil
                  || this.target.field_70170_p != this.world
                  || !this.target.func_70089_S()
                  || mc.field_71439_g.func_70032_d(this.target) > 24.0F
            )) {
            this.target = null;
            this.driftSeed = ThreadLocalRandom.current().nextLong();
         }

         boolean wantsSwordHome = holdingSword && this.firstPerson();
         if (!wantsSwordHome) {
            this.handHome = null;
            this.handTime = 0L;
         }

         boolean useSwordHome = this.target == null && wantsSwordHome && this.handHome != null && now - this.handTime < 250000000L;
         WispMotion.Point[] destination;
         long key;
         if (this.target != null) {
            key = (long)this.target.func_145782_y() << 2 | 3L;
            destination = new WispMotion.Point[3];
            WispMotion.Point center = position(this.target, event.partialTicks);
            double radius = Math.max(0.4, this.target.field_70130_N * 1.35) * this.attackRadius.getInput() / 0.8;

            for (int i = 0; i < destination.length; i++) {
               destination[i] = center.plus(WispMotion.strike(i, seconds, this.speed.getInput(), radius, this.target.field_70131_O));
            }
         } else if (useSwordHome) {
            key = 1L;
            if (this.motion.at(key) && this.motion.settled(now)) {
               this.handDraw = true;
               return;
            }

            WispMotion.Point[] mapped = this.renderer.mapHand(seconds, this.speed.getInput(), this.heldRadius.getInput() / 0.8, this.driftSeed);
            if (mapped != null) {
               this.handHome = mapped;
            }

            destination = this.handHome;
         } else {
            key = 2L;
            destination = new WispMotion.Point[3];

            for (int i = 0; i < destination.length; i++) {
               destination[i] = player.plus(WispMotion.home(i, seconds, this.speed.getInput(), this.heldRadius.getInput(), mc.field_71439_g.field_70131_O));
            }
         }

         this.motion.update(now, key, destination, this.trail.getInput());
         if (useSwordHome && this.motion.settled(now)) {
            this.handDraw = true;
         } else {
            boolean crossBody = this.target != null && mc.field_71439_g.func_70685_l(this.target);
            float fade = (float)Math.min(1.0, (now - this.began) / 1.8E8);
            double drawSize = this.size.getInput();
            if (useSwordHome) {
               drawSize += (this.renderer.handWorldSize(drawSize) - drawSize) * this.motion.progress(now);
            }

            this.renderer.drawWorld(this.motion, event.partialTicks, now, this.trail.getInput(), drawSize, this.color.color(), fade, crossBody);
         }
      }
   }

   public static void held(ItemStack stack) {
      WeaponWispsModule module = instance;
      if (module != null) {
         module.drawHeld(stack);
      }
   }

   private void drawHeld(ItemStack stack) {
      this.sync();
      if (this.ready()
         && this.firstPerson()
         && sword(mc.field_71439_g.func_70694_bm())
         && sword(stack)
         && !HandOutlineRenderer.capturing()
         && !mc.func_147113_T()) {
         long now = System.nanoTime();
         double seconds = (now - this.began) / 1.0E9;
         WispMotion.Point[] mapped = this.renderer.captureBlade(stack, seconds, this.speed.getInput(), this.heldRadius.getInput() / 0.8, this.driftSeed);
         if (mapped != null) {
            this.handHome = mapped;
            this.handTime = now;
         }

         if (this.target == null && this.handDraw) {
            if (this.handHome != null) {
               this.motion.update(now, 1L, this.handHome, this.trail.getInput());
            }

            this.renderer
               .drawHand(this.motion, now, this.trail.getInput(), this.size.getInput(), this.color.color(), (float)Math.min(1.0, (now - this.began) / 1.8E8));
         }
      }
   }

   private static WispMotion.Point position(Entity entity, float partial) {
      return new WispMotion.Point(
         entity.field_70142_S + (entity.field_70165_t - entity.field_70142_S) * partial,
         entity.field_70137_T + (entity.field_70163_u - entity.field_70137_T) * partial,
         entity.field_70136_U + (entity.field_70161_v - entity.field_70136_U) * partial
      );
   }
}
