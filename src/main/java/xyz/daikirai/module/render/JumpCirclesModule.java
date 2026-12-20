package xyz.daikirai.module.render;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.Vec3;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.ClientTickEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.Phase;
import xyz.daikirai.client.Profiles;
import xyz.daikirai.gui.ColorEditor;
import xyz.daikirai.gui.IslandTextEditor;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.render.JumpCircleRenderer;
import xyz.daikirai.render.furiah.module.landing.FuriahJumpEffects;
import xyz.daikirai.render.furiah.module.landing.LandingStyle;

public final class JumpCirclesModule extends Module {
   private static final int FIRST_FURIAH_MODE = 4;
   private static final LandingStyle[] FURIAH_STYLES = LandingStyle.values();
   public static JumpCirclesModule instance;
   private final List<JumpCirclesModule.Circle> circles = new ArrayList<>();
   private final Set<Integer> airborne = new HashSet<>();
   private final Map<Integer, Vec3> grounded = new HashMap<>();
   private final Map<Integer, JumpCirclesModule.Flight> flights = new HashMap<>();
   private final JumpCircleRenderer renderer = new JumpCircleRenderer();
   private FuriahJumpEffects furiah;
   private WorldClient world;
   private int activeMode;
   private SliderSetting mode;
   private SliderSetting radius;
   private SliderSetting opacity;
   private SliderSetting duration;
   private SliderSetting spin;
   private SliderSetting textSize;
   private SliderSetting blur;
   private SliderSetting warp;
   private SliderSetting furiahTrigger;
   private ButtonSetting others;
   private ButtonSetting throughWalls;
   private ButtonSetting distortion;
   private ButtonSetting colorButton;
   private ButtonSetting textButton;
   private final ColorSetting color = new ColorSetting("Color", -10178561);
   private String text = "ONYX";

   public JumpCirclesModule(int key) {
      super("JumpCircles", Category.render, key);
      instance = this;
   }

   @Override
   public void link() {
      this.mode = this.slider("Mode");
      this.radius = this.slider("Radius");
      this.opacity = this.slider("Opacity");
      this.duration = this.slider("Duration");
      this.spin = this.slider("Spin speed");
      this.textSize = this.slider("Text size");
      this.blur = this.slider("Distortion: Blur");
      this.warp = this.slider("Distortion: Warp");
      this.others = this.button("Other players");
      this.throughWalls = this.button("Through walls");
      this.distortion = this.button("Distortion");
      this.furiahTrigger = this.slider("Furiah trigger");
      int colorIndex = this.getSettings().indexOf(this.button("Color"));
      this.getSettings().set(colorIndex, this.color);
      this.colorButton = this.color;
      this.textButton = this.button("Text");
   }

   @Override
   public ArrayList<Setting> getSettings() {
      if (this.textButton == null) {
         return super.getSettings();
      }

      ArrayList<Setting> visible = new ArrayList<>(super.getSettings());
      if (this.furiahStyle() == null) {
         visible.remove(this.furiahTrigger);
      } else {
         visible.remove(this.spin);
         visible.remove(this.textButton);
         visible.remove(this.textSize);
         visible.remove(this.distortion);
         visible.remove(this.blur);
         visible.remove(this.warp);
      }

      return visible;
   }

   @Override
   public ArrayList<Setting> persistedSettings() {
      return super.getSettings();
   }

   private SliderSetting slider(String name) {
      return (SliderSetting)ModuleManager.setting(this, name);
   }

   private ButtonSetting button(String name) {
      return (ButtonSetting)ModuleManager.setting(this, name);
   }

   @Override
   public void guiButtonToggled(ButtonSetting setting) {
      if (setting == this.colorButton) {
         mc.func_147108_a(new ColorEditor(mc.field_71462_r, this.color));
      } else if (setting == this.textButton) {
         mc.func_147108_a(new IslandTextEditor(mc.field_71462_r, this.text(), value -> {
            if (!value.equals(this.text())) {
               this.setText(value);
               Profiles.markModified();
            }
         }));
      }
   }

   public int color() {
      return this.color.color();
   }

   public ColorSetting colorSetting() {
      return this.color;
   }

   public String text() {
      return this.text;
   }

   public void appearance(int color, String text) {
      this.color.setColor(color);
      this.setText(text);
   }

   public void setText(String text) {
      this.text = text == null ? "ONYX" : text.substring(0, Math.min(text.length(), 64));
   }

   public float radius() {
      return (float)this.radius.getInput();
   }

   public float opacity() {
      return (float)this.opacity.getInput() / 100.0F;
   }

   public long lifetime() {
      return (long)(this.duration.getInput() * 1000.0);
   }

   public boolean textMode() {
      return this.mode.getInput() == 1.0;
   }

   public boolean shockwave() {
      return this.mode.getInput() == 2.0;
   }

   public boolean tileWave() {
      return this.mode.getInput() == 3.0;
   }

   public boolean landingMode() {
      return this.shockwave() || this.tileWave();
   }

   public float spin() {
      return (float)this.spin.getInput();
   }

   public float textSize() {
      return (float)this.textSize.getInput();
   }

   public boolean throughWalls() {
      return this.throughWalls.isToggled();
   }

   public boolean distortion() {
      return this.distortion.isToggled();
   }

   public float blur() {
      return (float)this.blur.getInput() / 100.0F;
   }

   public float warp() {
      return (float)this.warp.getInput() / 100.0F;
   }

   private LandingStyle furiahStyle() {
      int index = (int)this.mode.getInput() - 4;
      return index >= 0 && index < FURIAH_STYLES.length ? FURIAH_STYLES[index] : null;
   }

   private void syncMode() {
      int selected = (int)this.mode.getInput();
      if (selected != this.activeMode) {
         if (selected >= 4 || this.activeMode >= 4) {
            this.clearEffects();
         }

         this.activeMode = selected;
      }
   }

   private void clear() {
      this.clearEffects();
      this.grounded.clear();
      this.airborne.clear();
      this.world = mc.field_71441_e;
   }

   private void clearEffects() {
      this.circles.clear();
      this.flights.clear();
      if (this.furiah != null) {
         this.furiah.clear();
      }
   }

   @Override
   public void onEnable() {
      this.clear();
      this.renderer.reset();
   }

   @Override
   public void onDisable() {
      this.clear();
      this.renderer.dispose();
   }

   private void prune(long now) {
      this.circles.removeIf(circle -> now - circle.time >= this.lifetime());
   }

   @SubscribeEvent
   public void tick(ClientTickEvent event) {
      if (event.phase == Phase.END) {
         if (this.world != mc.field_71441_e) {
            this.clear();
         }

         if (this.world != null && mc.field_71439_g != null) {
            this.syncMode();
            LandingStyle style = this.furiahStyle();
            long now = System.currentTimeMillis();
            this.prune(now);
            Set<Integer> tracked = new HashSet<>();

            for (EntityPlayer player : this.world.field_73010_i) {
               if (!player.field_70128_L && player.func_70089_S() && (player == mc.field_71439_g || this.others.isToggled())) {
                  int id = player.func_145782_y();
                  tracked.add(id);
                  Vec3 current = new Vec3(player.field_70165_t, player.field_70163_u, player.field_70161_v);
                  if (player.field_70122_E) {
                     if (this.airborne.remove(id)) {
                        if (style == null && this.landingMode()) {
                           this.circles.add(new JumpCirclesModule.Circle(current, now));
                        }

                        JumpCirclesModule.Flight flight = this.flights.remove(id);
                        if (style != null && this.furiahTrigger.getInput() != 0.0 && flight != null && flight.ticks >= 4) {
                           this.spawn(style, player, current, false, (float)Math.max(0.0, flight.highestY - player.field_70163_u));
                        }
                     }

                     this.grounded.put(id, current);
                  } else {
                     this.airborne.add(id);
                     Vec3 position = this.grounded.remove(id);
                     if (style != null && this.furiahTrigger.getInput() != 0.0) {
                        JumpCirclesModule.Flight flight = this.flights.computeIfAbsent(id, ignored -> new JumpCirclesModule.Flight());
                        flight.highestY = Math.max(
                           flight.highestY, position == null ? player.field_70163_u : Math.max(player.field_70163_u, position.field_72448_b)
                        );
                        flight.ticks++;
                     }

                     if (position != null && (!(player.field_70181_x <= 0.0) || !(player.field_70163_u <= position.field_72448_b + 0.01))) {
                        if (style != null && this.furiahTrigger.getInput() != 1.0) {
                           this.spawn(style, player, position, true, 0.0F);
                        } else if (style == null && !this.landingMode()) {
                           this.circles.add(new JumpCirclesModule.Circle(position, now));
                        }
                     }
                  }
               }
            }

            this.grounded.keySet().retainAll(tracked);
            this.airborne.retainAll(tracked);
            this.flights.keySet().retainAll(tracked);
         } else {
            this.clear();
         }
      }
   }

   private void spawn(LandingStyle style, EntityPlayer player, Vec3 position, boolean jump, float fallHeight) {
      if (this.furiah == null) {
         this.furiah = new FuriahJumpEffects();
      }

      this.furiah.spawn(style, player, position, jump, fallHeight, this);
   }

   @SubscribeEvent
   public void render(RenderWorldLastEvent event) {
      if (this.world != mc.field_71441_e) {
         this.clear();
      }

      if (this.world != null && mc.field_71439_g != null) {
         this.syncMode();
         if (this.furiahStyle() != null) {
            if (this.furiah != null) {
               this.furiah.render(this, event.partialTicks);
            }
         } else {
            long now = System.currentTimeMillis();
            this.prune(now);
            this.renderer.render(this.circles, this, event.partialTicks, now);
         }
      }
   }

   public static final class Circle {
      public final Vec3 position;
      public final long time;

      public Circle(Vec3 position, long time) {
         this.position = position;
         this.time = time;
      }

      public float progress(long now, long lifetime) {
         return Math.max(0.0F, Math.min(1.0F, (float)(now - this.time) / (float)lifetime));
      }

      public float radius(float maximum, long now, long lifetime) {
         return maximum * (1.0F - (float)Math.pow(1.0F - this.progress(now, lifetime), 4.0));
      }
   }

   private static final class Flight {
      private double highestY = Double.NEGATIVE_INFINITY;
      private int ticks;

      private Flight() {
      }
   }
}
