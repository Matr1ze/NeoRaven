package xyz.daikirai.module.render;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityEnderPearl;
import net.minecraft.entity.item.EntityExpBottle;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityEgg;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.entity.projectile.EntityFishHook;
import net.minecraft.entity.projectile.EntityPotion;
import net.minecraft.entity.projectile.EntitySnowball;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.world.WorldEvent.Unload;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.render.ProjectileEffectsRenderer;
import xyz.daikirai.render.WorldRenderState;

public final class ProjectileEffectsModule extends VisualModule {
   private final ColorSetting color = this.color("Color", -8630785);
   private final ButtonSetting ribbon = this.toggle("Energy ribbon", true);
   private final ButtonSetting halo = this.toggle("Projectile halo", true);
   private final ButtonSetting sparks = this.toggle("Trail sparks", true);
   private final ButtonSetting burst = this.toggle("Impact burst", true);
   private final SliderSetting width = this.slider("Ribbon width", 0.105, 0.015, 0.5, 0.005, " m");
   private final SliderSetting lifetime = this.slider("Trail lifetime", 1.35, 0.15, 6.0, 0.05, " s");
   private final SliderSetting detail = this.slider("Trail detail", 48.0, 8.0, 160.0, 1.0, "");
   private final SliderSetting haloSize = this.slider("Halo size", 0.34, 0.08, 1.5, 0.01, " m");
   private final SliderSetting impactSize = this.slider("Impact size", 1.15, 0.25, 4.0, 0.05, " m");
   private final SliderSetting range = this.slider("Render Distance", 72.0, 12.0, 192.0, 1.0, " m");
   private final ButtonSetting arrows = this.toggle("Flight arrows", true);
   private final ButtonSetting pearls = this.toggle("Flight pearls", true);
   private final ButtonSetting thrown = this.toggle("Flight throwables", true);
   private final ButtonSetting potions = this.toggle("Flight potions", true);
   private final ButtonSetting fireballs = this.toggle("Flight fireballs", true);
   private final ButtonSetting hooks = this.toggle("Fishing hooks", false);
   private final ButtonSetting throughWalls = this.toggle("Through walls", false);
   private static final double IMPACT_SECONDS = 0.75;
   private final Map<Entity, ProjectileEffectsModule.Track> tracks = new IdentityHashMap<>();
   private final List<ProjectileEffectsModule.Point> impacts = new ArrayList<>();
   private final ProjectileEffectsRenderer renderer = new ProjectileEffectsRenderer();
   private World world;

   public ProjectileEffectsModule(int key) {
      super("Projectile Effects", key);
   }

   @Override
   public void onDisable() {
      this.clearEffects();
   }

   private void clearEffects() {
      this.tracks.clear();
      this.impacts.clear();
      this.world = null;
   }

   @SubscribeEvent
   public void unload(Unload event) {
      if (event.world == this.world) {
         this.clearEffects();
      }
   }

   private boolean includes(Entity entity) {
      if (entity instanceof EntityArrow) {
         return this.arrows.isToggled();
      } else if (entity instanceof EntityEnderPearl) {
         return this.pearls.isToggled();
      } else if (entity instanceof EntityPotion) {
         return this.potions.isToggled();
      } else if (entity instanceof EntitySnowball || entity instanceof EntityEgg || entity instanceof EntityExpBottle) {
         return this.thrown.isToggled();
      } else {
         return entity instanceof EntityFireball ? this.fireballs.isToggled() : entity instanceof EntityFishHook && this.hooks.isToggled();
      }
   }

   @Override
   public void onUpdate() {
      if (this.world != mc.field_71441_e) {
         this.clearEffects();
         this.world = mc.field_71441_e;
      }

      if (this.world != null && mc.field_71439_g != null) {
         double now = this.world.func_82737_E() / 20.0;
         double maxDistanceSq = this.range.getInput() * this.range.getInput();

         for (Entity entity : this.world.field_72996_f) {
            if (this.includes(entity) && !entity.field_70128_L && !(entity.func_70068_e(mc.field_71439_g) > maxDistanceSq)) {
               Vec3 pos = entity.func_174791_d();
               if (entity.field_70173_aa <= 1 || !(entity.func_70092_e(entity.field_70142_S, entity.field_70137_T, entity.field_70136_U) < 1.0E-8)) {
                  ProjectileEffectsModule.Track track = this.tracks.computeIfAbsent(entity, ignored -> new ProjectileEffectsModule.Track());
                  ProjectileEffectsModule.Point last = track.points.peekLast();
                  if (last == null || last.position.func_72436_e(pos) > 4.0E-4) {
                     track.flying = true;
                     track.points.addLast(new ProjectileEffectsModule.Point(pos, now));
                  }
               }
            }
         }

         Iterator<Entry<Entity, ProjectileEffectsModule.Track>> entries = this.tracks.entrySet().iterator();

         while (entries.hasNext()) {
            Entry<Entity, ProjectileEffectsModule.Track> entry = entries.next();
            Entity entity = entry.getKey();
            ProjectileEffectsModule.Track track = entry.getValue();
            if (this.includes(entity) && !(entity.func_70068_e(mc.field_71439_g) > maxDistanceSq)) {
               ProjectileEffectsModule.Point last = track.points.peekLast();
               boolean removed = entity.field_70128_L || this.world.func_73045_a(entity.func_145782_y()) != entity;
               boolean stopped = entity instanceof EntityArrow && last != null && now - last.time >= 0.09;
               if (track.flying && (removed || stopped)) {
                  track.flying = false;
                  if (this.burst.isToggled() && track.points.size() >= 2) {
                     this.impacts.add(new ProjectileEffectsModule.Point(entity.func_174791_d(), now));
                  }
               }

               while (
                  !track.points.isEmpty() && (now - track.points.peekFirst().time > this.lifetime.getInput() || track.points.size() > this.detail.getInput())
               ) {
                  track.points.removeFirst();
               }

               if (track.points.isEmpty()) {
                  entries.remove();
               }
            } else {
               entries.remove();
            }
         }

         this.impacts.removeIf(point -> now - point.time > 0.75 || !this.burst.isToggled());
      }
   }

   @SubscribeEvent
   public void render(RenderWorldLastEvent event) {
      if (this.world != null && this.world == mc.field_71441_e && (!this.tracks.isEmpty() || !this.impacts.isEmpty())) {
         double now = ((float)this.world.func_82737_E() + event.partialTicks) / 20.0;
         int rgb = this.color.color();

         try (WorldRenderState state = new WorldRenderState(this.throughWalls.isToggled())) {
            this.renderer.begin();

            for (Entry<Entity, ProjectileEffectsModule.Track> entry : this.tracks.entrySet()) {
               ProjectileEffectsModule.Track track = entry.getValue();
               Entity entity = entry.getKey();
               Vec3 head = track.flying ? WorldRenderState.position(entity, event.partialTicks) : null;
               this.renderer
                  .trail(
                     track.points,
                     head,
                     entity.func_145782_y(),
                     rgb,
                     now,
                     this.lifetime.getInput(),
                     this.ribbon.isToggled() ? this.width.getInput() : 0.0,
                     this.sparks.isToggled()
                  );
               if (head != null && this.halo.isToggled()) {
                  double speed = Math.sqrt(
                     entity.field_70159_w * entity.field_70159_w + entity.field_70181_x * entity.field_70181_x + entity.field_70179_y * entity.field_70179_y
                  );
                  this.renderer.flare(head, this.haloSize.getInput() * (1.0 + Math.min(speed, 2.0) * 0.22), rgb, 0.6875, now);
               }
            }

            for (ProjectileEffectsModule.Point impact : this.impacts) {
               double progress = Math.min(1.0, (now - impact.time) / 0.75);
               double alpha = (1.0 - progress) * (1.0 - progress);
               this.renderer.impact(impact.position, this.impactSize.getInput() * (1.2 - alpha), rgb, alpha, now);
            }
         }
      }
   }

   public static final class Point {
      public final Vec3 position;
      public final double time;

      Point(Vec3 position, double time) {
         this.position = position;
         this.time = time;
      }
   }

   private static final class Track {
      final ArrayDeque<ProjectileEffectsModule.Point> points = new ArrayDeque<>();
      boolean flying = true;

      private Track() {
      }
   }
}
