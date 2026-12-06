package xyz.daikirai.module.render;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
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
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.render.ProjectileEffectsRenderer;
import xyz.daikirai.render.WorldRenderState;

/** Gemini's launched-projectile effects, adapted to the 1.8.9 entity lifecycle. */
public final class ProjectileEffectsModule extends VisualModule {
    private final ColorSetting color = color("Color", 0xFF7C4DFF);
    private final ButtonSetting ribbon = toggle("Energy ribbon", true);
    private final ButtonSetting halo = toggle("Projectile halo", true);
    private final ButtonSetting sparks = toggle("Trail sparks", true);
    private final ButtonSetting burst = toggle("Impact burst", true);
    private final SliderSetting width = slider("Ribbon width", .105, .015, .5, .005, " m");
    private final SliderSetting lifetime = slider("Trail lifetime", 1.35, .15, 6, .05, " s");
    private final SliderSetting detail = slider("Trail detail", 48, 8, 160, 1, "");
    private final SliderSetting haloSize = slider("Halo size", .34, .08, 1.5, .01, " m");
    private final SliderSetting impactSize = slider("Impact size", 1.15, .25, 4, .05, " m");
    private final SliderSetting range = slider("Render Distance", 72, 12, 192, 1, " m");
    private final ButtonSetting arrows = toggle("Flight arrows", true);
    private final ButtonSetting pearls = toggle("Flight pearls", true);
    private final ButtonSetting thrown = toggle("Flight throwables", true);
    private final ButtonSetting potions = toggle("Flight potions", true);
    private final ButtonSetting fireballs = toggle("Flight fireballs", true);
    private final ButtonSetting hooks = toggle("Fishing hooks", false);
    private final ButtonSetting throughWalls = toggle("Through walls", false);

    private static final double IMPACT_SECONDS = .75;
    private final Map<Entity, Track> tracks = new IdentityHashMap<>();
    private final List<Point> impacts = new ArrayList<>();
    private final ProjectileEffectsRenderer renderer = new ProjectileEffectsRenderer();
    private World world;

    public static final class Point {
        public final Vec3 position;
        public final double time;
        Point(Vec3 position, double time) {
            this.position = position;
            this.time = time;
        }
    }

    private static final class Track {
        final ArrayDeque<Point> points = new ArrayDeque<>();
        boolean flying = true;
    }

    public ProjectileEffectsModule(int key) {
        super("Projectile Effects", key);
    }

    @Override public void onDisable() {
        clearEffects();
    }

    private void clearEffects() {
        tracks.clear();
        impacts.clear();
        world = null;
    }

    @SubscribeEvent public void unload(WorldEvent.Unload event) {
        if (event.world == world) clearEffects();
    }

    private boolean includes(Entity entity) {
        if (entity instanceof EntityArrow) return arrows.isToggled();
        if (entity instanceof EntityEnderPearl) return pearls.isToggled();
        if (entity instanceof EntityPotion) return potions.isToggled();
        if (entity instanceof EntitySnowball || entity instanceof EntityEgg || entity instanceof EntityExpBottle)
            return thrown.isToggled();
        if (entity instanceof EntityFireball) return fireballs.isToggled();
        return entity instanceof EntityFishHook && hooks.isToggled();
    }

    @Override public void onUpdate() {
        if (world != mc.theWorld) {
            clearEffects();
            world = mc.theWorld;
        }
        if (world == null || mc.thePlayer == null) return;
        double now = world.getTotalWorldTime() / 20.0;
        double maxDistanceSq = range.getInput() * range.getInput();
        for (Entity entity : world.loadedEntityList) {
            if (!includes(entity) || entity.isDead || entity.getDistanceSqToEntity(mc.thePlayer) > maxDistanceSq) continue;
            Vec3 pos = entity.getPositionVector();
            if (entity.ticksExisted > 1 && entity.getDistanceSq(entity.lastTickPosX, entity.lastTickPosY, entity.lastTickPosZ) < 1.0e-8) continue;
            Track track = tracks.computeIfAbsent(entity, ignored -> new Track());
            Point last = track.points.peekLast();
            if (last == null || last.position.squareDistanceTo(pos) > .0004) {
                track.flying = true;
                track.points.addLast(new Point(pos, now));
            }
        }
        Iterator<Map.Entry<Entity, Track>> entries = tracks.entrySet().iterator();
        while (entries.hasNext()) {
            Map.Entry<Entity, Track> entry = entries.next();
            Entity entity = entry.getKey();
            Track track = entry.getValue();
            if (!includes(entity) || entity.getDistanceSqToEntity(mc.thePlayer) > maxDistanceSq) {
                entries.remove();
                continue;
            }
            Point last = track.points.peekLast();
            boolean removed = entity.isDead || world.getEntityByID(entity.getEntityId()) != entity;
            // Arrows stay in the world after sticking into a block.
            boolean stopped = entity instanceof EntityArrow && last != null && now - last.time >= .09;
            if (track.flying && (removed || stopped)) {
                track.flying = false;
                if (burst.isToggled() && track.points.size() >= 2)
                    impacts.add(new Point(entity.getPositionVector(), now));
            }
            while (!track.points.isEmpty() && (now - track.points.peekFirst().time > lifetime.getInput()
                    || track.points.size() > detail.getInput())) track.points.removeFirst();
            if (track.points.isEmpty()) entries.remove();
        }
        impacts.removeIf(point -> now - point.time > IMPACT_SECONDS || !burst.isToggled());
    }

    @SubscribeEvent public void render(RenderWorldLastEvent event) {
        if (world == null || world != mc.theWorld || (tracks.isEmpty() && impacts.isEmpty())) return;
        double now = (world.getTotalWorldTime() + event.partialTicks) / 20.0;
        int rgb = color.color();
        try (WorldRenderState state = new WorldRenderState(throughWalls.isToggled())) {
            renderer.begin();
            for (Map.Entry<Entity, Track> entry : tracks.entrySet()) {
                Track track = entry.getValue();
                Entity entity = entry.getKey();
                Vec3 head = track.flying ? WorldRenderState.position(entity, event.partialTicks) : null;
                renderer.trail(track.points, head, entity.getEntityId(), rgb, now, lifetime.getInput(),
                        ribbon.isToggled() ? width.getInput() : 0, sparks.isToggled());
                if (head != null && halo.isToggled()) {
                    double speed = Math.sqrt(entity.motionX * entity.motionX + entity.motionY * entity.motionY + entity.motionZ * entity.motionZ);
                    renderer.flare(head, haloSize.getInput() * (1 + Math.min(speed, 2) * .22), rgb, .6875, now);
                }
            }
            for (Point impact : impacts) {
                double progress = Math.min(1, (now - impact.time) / IMPACT_SECONDS);
                double alpha = (1 - progress) * (1 - progress);
                renderer.impact(impact.position, impactSize.getInput() * (1.2 - alpha), rgb, alpha, now);
            }
        }
    }
}
