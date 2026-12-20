package xyz.daikirai.module.combat;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityFishHook;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.client.Overlay;
import xyz.daikirai.hook.Hooks;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.Render3D;
import xyz.daikirai.util.RotationManager;
import xyz.daikirai.util.RotationSource;
import xyz.daikirai.util.RotationUtils;

public final class AutoRodNewModule extends Module {
   public static AutoRodNewModule instance;
   private static final double HOOK_SPEED = 1.5;
   private static final double HOOK_DRAG = 0.92;
   private static final double HOOK_REACH = 18.75000000000001;
   private static final float AIM_TOLERANCE = 1.5F;
   private static final int YIELD_LIMIT = 20;
   private static final String[] BUSY_MODULES = new String[]{"KillAura", "KillAura2", "AimAssist"};
   private static final int PHASE_IDLE = 0;
   private static final int PHASE_AIM = 1;
   private static final int PHASE_CAST = 2;
   private static final int PHASE_WAIT = 3;
   private static final int PHASE_RESTORE = 4;
   private SliderSetting range;
   private SliderSetting fov;
   private SliderSetting minTurn;
   private SliderSetting maxTurn;
   private SliderSetting pullback;
   private SliderSetting switchDelay;
   private ButtonSetting silentRotation;
   private ButtonSetting keepRotation;
   private ButtonSetting hurtCheck;
   private ButtonSetting ignoreRunner;
   private ButtonSetting render;
   private ColorSetting color;
   private int phase;
   private int phaseStart;
   private int castTick;
   private int cooldownUntil;
   private int switchTick;
   private int yielded;
   private long slotSwitchAt;
   private EntityPlayer target;
   private int rodSlot = -1;
   private int previousSlot = -1;
   private float[] aim;
   private boolean aiming;
   public int casts;
   public String reason = "disabled";

   public AutoRodNewModule(int key) {
      super("AutoRodNew", Category.combat, key);
      instance = this;
   }

   @Override
   public void link() {
      this.range = this.slider("Range");
      this.fov = this.slider("FOV");
      this.minTurn = this.slider("MinTurnSpeed");
      this.maxTurn = this.slider("MaxTurnSpeed");
      this.pullback = this.slider("PullbackTicks");
      this.switchDelay = this.slider("SlotSwitchDelay");
      this.silentRotation = this.button("SilentRotation");
      this.keepRotation = this.button("KeepRotation");
      this.hurtCheck = this.button("TargetHurtTimeCheck");
      this.ignoreRunner = this.button("IgnoreRunner");
      this.render = this.button("Render");
      this.color = (ColorSetting)ModuleManager.setting(this, "Color");
   }

   private SliderSetting slider(String name) {
      return (SliderSetting)ModuleManager.setting(this, name);
   }

   private ButtonSetting button(String name) {
      return (ButtonSetting)ModuleManager.setting(this, name);
   }

   @Override
   public void onEnable() {
      this.casts = 0;
      this.reset();
   }

   @Override
   public void onDisable() {
      this.restoreSlot();
      this.reset();
   }

   private void reset() {
      this.phase = 0;
      this.phaseStart = 0;
      this.castTick = 0;
      this.cooldownUntil = 0;
      this.switchTick = -1;
      this.yielded = 0;
      this.slotSwitchAt = 0L;
      this.target = null;
      this.rodSlot = -1;
      this.previousSlot = -1;
      this.aim = null;
      this.aiming = false;
   }

   @Override
   public void onUpdate() {
      if (mc.field_71439_g != null && mc.field_71441_e != null && mc.field_71442_b != null) {
         int now = mc.field_71439_g.field_70173_aa;
         if (!this.safe()) {
            if (this.phase != 0) {
               this.restoreSlot();
            }

            this.reset();
         } else {
            String yielder = this.yielder();
            if (yielder != null) {
               this.yielded++;
               this.reason = "yielding to " + yielder;
               if (this.yielded > 20) {
                  this.abort("yielded too long to " + yielder);
               }
            } else {
               this.yielded = 0;
               if (this.phase == 0) {
                  this.idle(now);
               } else if (this.target != null && !this.valid(this.target)) {
                  this.abort("target lost");
               } else {
                  switch (this.phase) {
                     case 1:
                        this.aiming = true;
                        this.solveForTarget();
                        if (!this.silentRotation.isToggled()) {
                           this.applyVisibleRotation();
                        }

                        if (now - this.phaseStart > 20) {
                           this.abort("aim timeout");
                           return;
                        }

                        if (now - this.phaseStart >= 1 && this.aligned() && this.selected() == this.rodSlot) {
                           this.phase = 2;
                        }

                        return;
                     case 2:
                        if (!this.silentRotation.isToggled()) {
                           this.applyVisibleRotation();
                        }

                        this.solveForTarget();
                        if (this.selected() != this.rodSlot) {
                           this.abort("slot changed");
                           return;
                        } else {
                           if (mc.field_71439_g.field_71104_cf != null) {
                              this.abort("manual hook appeared");
                              return;
                           }

                           if (now - this.phaseStart > 40) {
                              this.abort("cast timeout");
                           }

                           return;
                        }
                     case 3:
                        if (!this.silentRotation.isToggled()) {
                           this.applyVisibleRotation();
                        }

                        if (this.keepRotation.isToggled()) {
                           this.solveForTarget();
                        }

                        this.waiting(now);
                        return;
                     case 4:
                        if (now - this.phaseStart > 20) {
                           this.abort("restore timeout");
                        }

                        return;
                     default:
                        this.reset();
                  }
               }
            }
         }
      } else {
         this.reset();
      }
   }

   @Override
   public void onPreUpdate() {
      if (this.isEnabled() && mc.field_71439_g != null && mc.field_71441_e != null && mc.field_71442_b != null) {
         if (this.safe()) {
            int now = mc.field_71439_g.field_70173_aa;
            if (Hooks.lastAttackTick == now) {
               this.reason = "waiting for a clean tick (attack)";
            } else {
               String yielder = this.yielder();
               if (yielder != null) {
                  this.reason = "yielding to " + yielder;
               } else {
                  switch (this.phase) {
                     case 1:
                        if (now - this.phaseStart >= 1 && this.aligned()) {
                           if (this.selected() != this.rodSlot) {
                              this.switchToRod();
                              this.switchTick = now;
                              this.phase = 2;
                              this.phaseStart = now;
                              this.reason = "rod selected";
                           }

                           return;
                        }

                        return;
                     case 2:
                        if (this.aligned() && this.selected() == this.rodSlot && mc.field_71439_g.field_71104_cf == null) {
                           if (this.switchTick >= 0 && now - this.switchTick < 2) {
                              this.reason = "waiting for the slot change to settle";
                              return;
                           }

                           if (!this.autoSlotReady()) {
                              return;
                           }

                           this.cast();
                           return;
                        }

                        return;
                     case 3:
                        if (this.reelReady(now)) {
                           this.cast();
                        }

                        return;
                     case 4:
                        this.restoreSlot();
                        this.cooldownUntil = now + 2;
                        this.reset();
                        return;
                  }
               }
            }
         }
      }
   }

   private boolean safe() {
      if (mc.field_71462_r != null || Overlay.screenOpen()) {
         return false;
      } else if (!mc.field_71439_g.func_70089_S() || mc.field_71439_g.func_175149_v()) {
         return false;
      } else if (mc.field_71439_g.func_71039_bw() || mc.field_71439_g.func_70115_ae()) {
         return false;
      } else if (mc.field_71474_y.field_74313_G.func_151470_d()) {
         return false;
      } else {
         return mc.field_71439_g.field_70143_R >= 3.0F
            ? false
            : ModuleManager.enabled("AutoRod") == null && ModuleManager.enabled("Scaffold") == null && ModuleManager.enabled("Scaffold2") == null;
      }
   }

   private String yielder() {
      if (RotationManager.rotating && RotationManager.source != RotationSource.AUTORODNEW) {
         return sourceName(RotationManager.source);
      }

      for (String name : BUSY_MODULES) {
         Module module = ModuleManager.enabled(name);
         if (module != null && module.getTarget() != null) {
            return name + " (fighting)";
         }
      }

      return mc.field_71439_g != null && Hooks.lastAttackTick >= 0 && mc.field_71439_g.field_70173_aa - Hooks.lastAttackTick <= 2 ? "a recent attack" : null;
   }

   private static String sourceName(RotationSource source) {
      switch (source) {
         case KILLAURA:
            return "KillAura";
         case KILLAURA2:
            return "KillAura2";
         case AIMASSIST:
            return "AimAssist";
         default:
            return source.name();
      }
   }

   private void cast() {
      if (mc.field_71439_g.field_71104_cf == null) {
         this.castTick = mc.field_71439_g.field_70173_aa;
         this.useItem();
         this.casts++;
         this.phase = 3;
         this.phaseStart = this.castTick;
         this.reason = "hook flying";
      }
   }

   private void abort(String why) {
      this.reason = why;
      this.restoreSlot();
      this.reset();
   }

   private void idle(int now) {
      this.aiming = false;
      this.aim = null;
      if (now < this.cooldownUntil) {
         this.reason = "cooldown";
      } else if (mc.field_71439_g.field_71104_cf != null) {
         this.reason = "manual hook out";
      } else {
         int slot = this.rodSlot();
         if (slot < 0) {
            this.reason = "no hotbar fishing rod";
         } else {
            EntityPlayer candidate = this.selectTarget();
            if (candidate == null) {
               this.target = null;
               this.reason = "no visible player in range";
            } else if (this.hurtCheck.isToggled() && candidate.field_70737_aN > 0 && mc.field_71439_g.func_70068_e(candidate) <= 64.0) {
               this.target = candidate;
               this.reason = "waiting for target hurtTime";
            } else {
               float[] solved = this.solveAim(candidate);
               if (solved == null) {
                  this.target = null;
                  this.reason = "target out of bobber reach";
               } else {
                  this.target = candidate;
                  this.rodSlot = slot;
                  this.previousSlot = this.selected();
                  this.aim = solved;
                  this.aiming = true;
                  if (!this.silentRotation.isToggled()) {
                     this.applyVisibleRotation();
                  }

                  this.phase = 1;
                  this.phaseStart = now;
                  this.reason = "aiming";
               }
            }
         }
      }
   }

   private void waiting(int now) {
      if (this.selected() != this.rodSlot) {
         this.abort("slot changed");
      } else {
         int limit = Math.max(3, (int)Math.round(this.pullback.getInput()));
         if (now - this.castTick >= limit) {
            this.phase = 4;
            this.phaseStart = now;
            this.reason = "reeling in";
         } else {
            EntityFishHook hook = mc.field_71439_g.field_71104_cf;
            if (hook == null) {
               if (now - this.castTick >= 5) {
                  this.abort("hook gone");
               }
            } else {
               if (hook.field_146043_c != null) {
                  this.phase = 4;
                  this.phaseStart = now;
                  this.reason = "caught someone, reeling in";
               }
            }
         }
      }
   }

   private boolean reelReady(int now) {
      if (this.phase != 3) {
         return false;
      }

      EntityFishHook hook = mc.field_71439_g.field_71104_cf;
      if (hook == null) {
         return false;
      }

      int limit = Math.max(3, (int)Math.round(this.pullback.getInput()));
      return now - this.castTick >= limit || hook.field_146043_c != null;
   }

   private void switchToRod() {
      PlayerUtils.setSlot(this.rodSlot, true);
      this.slotSwitchAt = System.nanoTime();
   }

   private void restoreSlot() {
      if (this.previousSlot >= 0 && mc.field_71439_g != null && this.previousSlot != this.selected()) {
         if (mc.field_71439_g.field_70173_aa == Hooks.lastAttackTick) {
            return;
         }

         PlayerUtils.setSlot(this.previousSlot, true);
         this.slotSwitchAt = System.nanoTime();
      }

      this.previousSlot = -1;
   }

   private boolean autoSlotReady() {
      long elapsed = (System.nanoTime() - this.slotSwitchAt) / 1000000L;
      return this.slotSwitchAt == 0L || elapsed >= Math.max(55L, Math.min(250L, (long)this.switchDelay.getInput()));
   }

   private int selected() {
      return mc.field_71439_g.field_71071_by.field_70461_c;
   }

   private void useItem() {
      ItemStack held = mc.field_71439_g.func_70694_bm();
      if (held != null) {
         mc.field_71442_b.func_78769_a(mc.field_71439_g, mc.field_71441_e, held);
      }
   }

   private int rodSlot() {
      ItemStack held = mc.field_71439_g.func_70694_bm();
      if (held != null && held.func_77973_b() == Items.field_151112_aM) {
         return this.selected();
      }

      for (int i = 0; i < 9; i++) {
         ItemStack stack = mc.field_71439_g.field_71071_by.func_70301_a(i);
         if (stack != null && stack.func_77973_b() == Items.field_151112_aM) {
            return i;
         }
      }

      return -1;
   }

   private EntityPlayer selectTarget() {
      EntityPlayer best = null;
      double bestDistance = this.range.getInput() * this.range.getInput();

      for (Object object : mc.field_71441_e.field_73010_i) {
         if (object instanceof EntityPlayer) {
            EntityPlayer player = (EntityPlayer)object;
            if (this.valid(player)) {
               double distance = mc.field_71439_g.func_70068_e(player);
               if (!(distance > bestDistance) && RotationUtils.canSee(player)) {
                  float fovValue = (float)this.fov.getInput();
                  if ((!(fovValue > 0.0F) || !(fovValue < 360.0F) || PlayerUtils.inFov(fovValue, player))
                     && (!this.ignoreRunner.isToggled() || !this.behindTarget(player))) {
                     best = player;
                     bestDistance = distance;
                  }
               }
            }
         }
      }

      return best;
   }

   private boolean valid(EntityPlayer player) {
      return player != mc.field_71439_g
         && player.func_70089_S()
         && !player.func_175149_v()
         && !player.func_82150_aj()
         && !PlayerUtils.isFriend(player)
         && !Hypixel.sameTeam(player);
   }

   private boolean behindTarget(EntityPlayer player) {
      double facing = Math.toRadians(player.field_70177_z);
      double dx = mc.field_71439_g.field_70165_t - player.field_70165_t;
      double dz = mc.field_71439_g.field_70161_v - player.field_70161_v;
      return dx * -Math.sin(facing) + dz * Math.cos(facing) < -1.0E-6;
   }

   private void solveForTarget() {
      if (this.target != null && this.valid(this.target)) {
         float[] solved = this.solveAim(this.target);
         if (solved != null) {
            this.aim = solved;
         }
      }
   }

   private float[] solveAim(EntityPlayer player) {
      Vec3 eyes = mc.field_71439_g.func_174824_e(1.0F);
      AxisAlignedBB box = player.func_174813_aQ();
      double x = (box.field_72340_a + box.field_72336_d) / 2.0;
      double y = box.field_72338_b + (box.field_72337_e - box.field_72338_b) * 0.65;
      double z = (box.field_72339_c + box.field_72334_f) / 2.0;
      double dx = x - eyes.field_72450_a;
      double dy = y - eyes.field_72448_b;
      double dz = z - eyes.field_72449_c;
      if (Math.sqrt(dx * dx + dy * dy + dz * dz) > 18.75000000000001) {
         return null;
      }

      float yaw = (float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
      float pitch = (float)(-Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))));
      return new float[]{yaw, MathHelper.func_76131_a(pitch, -90.0F, 90.0F)};
   }

   private boolean aligned() {
      if (this.aim == null) {
         return false;
      }

      float yaw;
      float pitch;
      if (this.silentRotation.isToggled()) {
         if (!RotationManager.rotating || RotationManager.source != RotationSource.AUTORODNEW) {
            return false;
         }

         yaw = RotationManager.serverYaw;
         pitch = RotationManager.serverPitch;
      } else {
         yaw = mc.field_71439_g.field_70177_z;
         pitch = mc.field_71439_g.field_70125_A;
      }

      return Math.abs(MathHelper.func_76142_g(this.aim[0] - yaw)) <= 1.5F && Math.abs(this.aim[1] - pitch) <= 1.5F;
   }

   @Override
   public float[] getRotations(float lastYaw, float lastPitch) {
      if (this.isEnabled() && this.aiming && this.aim != null && this.silentRotation.isToggled()) {
         float dYaw = MathHelper.func_76142_g(this.aim[0] - lastYaw);
         float pitch = MathHelper.func_76131_a(this.aim[1], -90.0F, 90.0F);
         float dPitch = pitch - lastPitch;
         double length = Math.sqrt(dYaw * dYaw + dPitch * dPitch);
         double step = this.turnSpeed();
         if (!(length <= step) && !(length < 0.01)) {
            double factor = step / length;
            return new float[]{lastYaw + (float)(dYaw * factor), lastPitch + (float)(dPitch * factor)};
         } else {
            return new float[]{lastYaw + dYaw, pitch};
         }
      } else {
         return null;
      }
   }

   private double turnSpeed() {
      double low = Math.max(1.0, Math.min(180.0, this.minTurn.getInput()));
      double high = Math.max(1.0, Math.min(180.0, this.maxTurn.getInput()));
      double min = Math.min(low, high);
      double max = Math.max(low, high);
      return min + Math.random() * (max - min);
   }

   private void applyVisibleRotation() {
      if (this.aim != null && !this.silentRotation.isToggled()) {
         float yaw = mc.field_71439_g.field_70177_z;
         float pitch = mc.field_71439_g.field_70125_A;
         float dYaw = MathHelper.func_76142_g(this.aim[0] - yaw);
         float dPitch = this.aim[1] - pitch;
         double length = Math.sqrt(dYaw * dYaw + dPitch * dPitch);
         if (!(length <= 1.0E-4)) {
            double factor = Math.min(1.0, this.turnSpeed() / length);
            RotationUtils.setRotation(yaw + (float)(dYaw * factor), MathHelper.func_76131_a(pitch + (float)(dPitch * factor), -90.0F, 90.0F));
         }
      }
   }

   @SubscribeEvent
   public void onRenderWorld(RenderWorldLastEvent event) {
      if (this.isEnabled() && this.render.isToggled() && this.target != null && this.valid(this.target)) {
         AxisAlignedBB box = this.target.func_174813_aQ();
         RenderManager manager = mc.func_175598_ae();
         box = box.func_72317_d(-manager.field_78730_l, -manager.field_78731_m, -manager.field_78728_n);
         int argb = this.color.color();
         float red = (argb >> 16 & 0xFF) / 255.0F;
         float green = (argb >> 8 & 0xFF) / 255.0F;
         float blue = (argb & 0xFF) / 255.0F;
         float alpha = (argb >>> 24 & 0xFF) / 255.0F;
         if (alpha <= 0.0F) {
            alpha = 0.25F;
         }

         GlStateManager.func_179147_l();
         GlStateManager.func_179120_a(770, 771, 1, 0);
         GlStateManager.func_179090_x();
         GlStateManager.func_179097_i();
         GlStateManager.func_179132_a(false);
         Render3D.filledBox(box, red, green, blue, alpha);
         GlStateManager.func_179098_w();
         GlStateManager.func_179126_j();
         GlStateManager.func_179132_a(true);
         GlStateManager.func_179084_k();
      }
   }

   @Override
   public String getInfo() {
      return this.target == null ? null : this.target.func_70005_c_();
   }
}
