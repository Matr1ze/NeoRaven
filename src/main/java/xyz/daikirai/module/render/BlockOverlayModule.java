package xyz.daikirai.module.render;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Objects;
import net.minecraft.block.material.Material;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import net.minecraftforge.client.event.DrawBlockHighlightEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.ClientTickEvent;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.module.player.BedAuraModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.render.WorldRenderState;

public final class BlockOverlayModule extends VisualModule {
   private final SliderSetting theme = this.mode("Theme", 1, "Outline", "Outline + fill", "Outline + glint");
   private final ColorSetting color = this.color("Color", -10178561);
   private final ColorSetting second = this.color("Second color", -7055617, 48.0F);
   private final SliderSetting lineWidth = this.slider("Line width", 1.5, 0.5, 5.0, 0.5, " px");
   private final SliderSetting outlineOpacity = this.slider("Outline opacity", 90.0, 5.0, 100.0, 5.0, "%");
   private final SliderSetting fillOpacity = this.slider("Fill opacity", 22.0, 1.0, 80.0, 1.0, "%");
   private final SliderSetting padding = this.slider("Padding", 0.6, 0.0, 5.0, 0.1, "%");
   private final SliderSetting glintSpeed = this.slider("Glint speed", 1.0, 0.1, 4.0, 0.1, "");
   private final SliderSetting glintScale = this.slider("Glint scale", 1.5, 0.5, 4.0, 0.1, "");
   private final SliderSetting glintGlow = this.slider("Glint glow", 60.0, 0.0, 100.0, 5.0, "%");
   private final SliderSetting appear = this.slider("Animation: Appear", 140.0, 0.0, 600.0, 10.0, " ms");
   private final SliderSetting move = this.slider("Animation: Move", 110.0, 0.0, 600.0, 10.0, " ms");
   private final SliderSetting fade = this.slider("Animation: Fade", 180.0, 0.0, 600.0, 10.0, " ms");
   private final SliderSetting appearance = this.mode("Animation: Appearance", 1, "Fade", "Pop", "Grow");
   private final ButtonSetting breakProgress = this.toggle("Break progress", true);
   private final SliderSetting progressMode = this.mode("Break progress: Mode", 0, "Fill", "Grow from centre");
   private final SliderSetting direction = this.mode("Break progress: Direction", 0, "Top to bottom", "Bottom to top");
   private final SliderSetting progressOpacity = this.slider("Progress opacity", 45.0, 1.0, 100.0, 1.0, "%");
   private final ButtonSetting onlyBed = this.toggle("Only on bed break", false);
   private final ButtonSetting throughWalls = this.toggle("Through walls", true);
   private final ButtonSetting hideVanilla = this.toggle("Hide vanilla outline", true);
   private final Anim alpha = new Anim(0.0F);
   private final Anim scale = new Anim(1.0F);
   private final Anim progress = new Anim(0.0F);
   private final Anim[] bounds = new Anim[]{new Anim(0.0F), new Anim(0.0F), new Anim(0.0F), new Anim(0.0F), new Anim(0.0F), new Anim(0.0F)};
   private final Field damage = ReflectionHelper.findField(PlayerControllerMP.class, new String[]{"curBlockDamageMP", "field_78770_f"});
   private BlockPos target;
   private BlockPos candidate;
   private BlockPos anchor;
   private boolean visible;
   private long last;
   private float debounce;
   private WorldClient world;
   private Shader glint;
   private static final Method SHADER_PACK_CHECK = shaderPackCheck();

   public BlockOverlayModule(int key) {
      super("BlockOverlay", key);
   }

   @Override
   public void onEnable() {
      this.clear();
   }

   @Override
   public void onDisable() {
      this.clear();
   }

   private void clear() {
      this.target = this.candidate = this.anchor = null;
      this.visible = false;
      this.last = 0L;
      this.debounce = 0.0F;
      this.alpha.set(0.0F);
      this.scale.set(1.0F);
      this.progress.set(0.0F);
      this.world = mc.field_71441_e;
   }

   @SubscribeEvent
   public void tick(ClientTickEvent event) {
      if (this.world != mc.field_71441_e) {
         this.clear();
      }
   }

   private boolean bedTarget() {
      return BedAuraModule.instance != null && BedAuraModule.instance.isEnabled() && BedAuraModule.target != null;
   }

   private BlockPos selected() {
      if (this.bedTarget()) {
         return BedAuraModule.target;
      }

      MovingObjectPosition hit = mc.field_71476_x;
      return !this.onlyBed.isToggled() && hit != null && hit.field_72313_a == MovingObjectType.BLOCK ? hit.func_178782_a() : null;
   }

   @SubscribeEvent
   public void highlight(DrawBlockHighlightEvent event) {
      if (this.hideVanilla.isToggled() && mc.field_71441_e != null && this.valid(this.selected())) {
         event.setCanceled(true);
      }
   }

   private boolean valid(BlockPos p) {
      return p != null && mc.field_71441_e.func_180495_p(p).func_177230_c().func_149688_o() != Material.field_151579_a;
   }

   private float mining() {
      if (!this.breakProgress.isToggled()) {
         return 0.0F;
      }

      if (this.bedTarget()) {
         return Math.max(0.0F, Math.min(1.0F, BedAuraModule.progress));
      }

      if (mc.field_71442_b != null && mc.field_71442_b.func_181040_m()) {
         try {
            return Math.max(0.0F, Math.min(1.0F, this.damage.getFloat(mc.field_71442_b)));
         } catch (IllegalAccessException ignored) {
            return 0.0F;
         }
      } else {
         return 0.0F;
      }
   }

   @SubscribeEvent
   public void render(RenderWorldLastEvent event) {
      if (this.world != mc.field_71441_e) {
         this.clear();
      }

      if (mc.field_71441_e != null && mc.field_71439_g != null && mc.func_175606_aa() != null) {
         long now = System.nanoTime();
         float dt = this.last == 0L ? 0.0F : Math.min(100.0F, (float)(now - this.last) / 1000000.0F);
         this.last = now;
         BlockPos selected = this.selected();
         if (this.target != null && !Objects.equals(selected, this.target)) {
            if (!Objects.equals(this.candidate, selected)) {
               this.candidate = selected;
               this.debounce = 0.0F;
            }

            this.debounce += dt;
            if (this.debounce < 60.0F) {
               selected = this.target;
            }
         } else {
            this.candidate = null;
            this.debounce = 0.0F;
         }

         boolean active = this.valid(selected);
         float initial = this.appearance.getInput() == 0.0 ? 1.0F : (this.appearance.getInput() == 1.0 ? 0.62F : 0.0F);
         if (active) {
            boolean fresh = this.target == null;
            boolean distant = !fresh && selected.func_177954_c(this.target.func_177958_n(), this.target.func_177956_o(), this.target.func_177952_p()) > 16.0;
            if (!selected.equals(this.target)) {
               this.progress.set(0.0F);
            }

            this.target = selected;
            if (fresh || distant) {
               this.anchor = this.target;
            }

            double[] coordinates = new double[]{
               this.target.func_177958_n(),
               this.target.func_177956_o(),
               this.target.func_177952_p(),
               this.target.func_177958_n() + 1,
               this.target.func_177956_o() + 1,
               this.target.func_177952_p() + 1
            };

            for (int i = 0; i < 6; i++) {
               float local = (float)(
                  coordinates[i] - (i % 3 == 0 ? this.anchor.func_177958_n() : (i % 3 == 1 ? this.anchor.func_177956_o() : this.anchor.func_177952_p()))
               );
               if (!fresh && !distant) {
                  this.bounds[i].to(local, (float)this.move.getInput(), Ease.EMPHASIZED_DECELERATE);
               } else {
                  this.bounds[i].set(local);
               }
            }

            if (fresh) {
               this.alpha.set(0.0F);
               this.scale.set(initial);
            }

            this.alpha.to(1.0F, (float)this.appear.getInput(), Ease.EMPHASIZED);
            this.scale.to(1.0F, (float)this.appear.getInput(), Ease.EMPHASIZED);
            this.progress.to(this.mining(), 70.0F, Ease.LINEAR);
            this.visible = true;
         } else if (this.visible) {
            this.visible = false;
            this.alpha.to(0.0F, (float)this.fade.getInput(), Ease.LINEAR);
            this.scale.to(initial, (float)this.fade.getInput(), Ease.LINEAR);
            this.progress.set(0.0F);
         }

         this.alpha.update(dt);
         this.scale.update(dt);
         this.progress.update(dt);

         for (Anim bound : this.bounds) {
            bound.update(dt);
         }

         if (this.target != null && !(this.alpha.value() <= 0.004)) {
            Vec3 camera = WorldRenderState.camera(event.partialTicks);
            AxisAlignedBB full = new AxisAlignedBB(
               this.anchor.func_177958_n() + this.bounds[0].value(),
               this.anchor.func_177956_o() + this.bounds[1].value(),
               this.anchor.func_177952_p() + this.bounds[2].value(),
               this.anchor.func_177958_n() + this.bounds[3].value(),
               this.anchor.func_177956_o() + this.bounds[4].value(),
               this.anchor.func_177952_p() + this.bounds[5].value()
            );
            full = scaled(full, this.scale.value())
               .func_72314_b(this.padding.getInput() / 100.0, this.padding.getInput() / 100.0, this.padding.getInput() / 100.0)
               .func_72317_d(-camera.field_72450_a, -camera.field_72448_b, -camera.field_72449_c);
            boolean mining = this.breakProgress.isToggled() && this.progress.value() > 0.001;
            AxisAlignedBB fill = mining ? this.progressBox(full, this.progress.value()) : full;

            try (WorldRenderState state = new WorldRenderState(this.throughWalls.isToggled())) {
               boolean shader = this.theme.getInput() == 2.0 && this.glint(full, fill, mining, camera);
               if (!shader && (mining || this.theme.getInput() != 0.0)) {
                  WorldRenderState.color(
                     this.color.color(), this.alpha.value() * (mining ? this.progressOpacity.getInput() : this.fillOpacity.getInput()) / 100.0
                  );
                  WorldRenderState.box(fill, false);
               }

               WorldRenderState.color(this.color.color(), this.alpha.value() * this.outlineOpacity.getInput() / 100.0);
               GL11.glLineWidth((float)this.lineWidth.getInput());
               WorldRenderState.box(full, true);
            }
         } else {
            if (!this.visible) {
               this.target = this.anchor = null;
            }
         }
      }
   }

   private AxisAlignedBB progressBox(AxisAlignedBB b, float value) {
      if (this.progressMode.getInput() == 1.0) {
         return scaled(b, value);
      }

      double y = (b.field_72337_e - b.field_72338_b) * value;
      return this.direction.getInput() == 1.0
         ? new AxisAlignedBB(b.field_72340_a, b.field_72338_b, b.field_72339_c, b.field_72336_d, b.field_72338_b + y, b.field_72334_f)
         : new AxisAlignedBB(b.field_72340_a, b.field_72337_e - y, b.field_72339_c, b.field_72336_d, b.field_72337_e, b.field_72334_f);
   }

   private static AxisAlignedBB scaled(AxisAlignedBB b, double scale) {
      double x = (b.field_72340_a + b.field_72336_d) / 2.0;
      double y = (b.field_72338_b + b.field_72337_e) / 2.0;
      double z = (b.field_72339_c + b.field_72334_f) / 2.0;
      return new AxisAlignedBB(
         x + (b.field_72340_a - x) * scale,
         y + (b.field_72338_b - y) * scale,
         z + (b.field_72339_c - z) * scale,
         x + (b.field_72336_d - x) * scale,
         y + (b.field_72337_e - y) * scale,
         z + (b.field_72334_f - z) * scale
      );
   }

   private boolean glint(AxisAlignedBB full, AxisAlignedBB fill, boolean mining, Vec3 camera) {
      if (mc.field_71441_e.func_180495_p(this.target).func_177230_c().func_149645_b() != 3) {
         return false;
      }

      try {
         if (SHADER_PACK_CHECK != null && Boolean.TRUE.equals(SHADER_PACK_CHECK.invoke(null))) {
            return false;
         }
      } catch (ReflectiveOperationException ignored) {
         return false;
      }

      if (this.glint == null) {
         this.glint = Shader.load("onyx_block_glint");
      }

      if (!this.glint.valid()) {
         return false;
      }

      this.glint.use();

      try {
         int c = this.color.color();
         int s = this.second.color();
         this.glint.uniform4f("uColorPrimary", (c >> 16 & 0xFF) / 255.0F, (c >> 8 & 0xFF) / 255.0F, (c & 0xFF) / 255.0F, this.alpha.value());
         this.glint
            .uniform4f(
               "uColorSecondary",
               (s >> 16 & 0xFF) / 255.0F,
               (s >> 8 & 0xFF) / 255.0F,
               (s & 0xFF) / 255.0F,
               (float)Math.min(1.6, this.fillOpacity.getInput() / 100.0 * 3.0)
            );
         this.glint
            .uniform4f(
               "uMotion",
               (float)(System.nanoTime() % 180000000000L) / 1.0E9F,
               (float)this.glintSpeed.getInput(),
               (float)this.glintScale.getInput(),
               (float)this.glintGlow.getInput() / 100.0F
            );
         this.glint
            .uniform4f(
               "uOrigin",
               (float)(this.target.func_177958_n() - camera.field_72450_a),
               (float)(this.target.func_177956_o() - camera.field_72448_b),
               (float)(this.target.func_177952_p() - camera.field_72449_c),
               0.0F
            );
         this.glint
            .uniform4f(
               "uWorld",
               Math.floorMod(this.target.func_177958_n(), 256),
               Math.floorMod(this.target.func_177956_o(), 256),
               Math.floorMod(this.target.func_177952_p(), 256),
               0.0F
            );
         this.glint.uniform4f("uCrop", 0.0F, 0.0F, 0.0F, 0.0F);
         this.glint.uniform1f("uFogEnabled", 0.0F);
         WorldRenderState.box(mining ? fill : full, false);
      } finally {
         Shader.unbind();
      }

      return true;
   }

   private static Method shaderPackCheck() {
      try {
         return Class.forName("net.minecraft.src.Config").getMethod("isShaders");
      } catch (ReflectiveOperationException ignored) {
         return null;
      }
   }
}
