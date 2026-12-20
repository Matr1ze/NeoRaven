package xyz.daikirai.module.combat;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.ItemUtils;
import xyz.daikirai.util.MathUtils;

public class AutoRodModule extends Module {
   private static final float MS_PER_TICK = 50.0F;
   private static final int PHASE_IDLE = 0;
   private static final int PHASE_SWITCH = 1;
   private static final int PHASE_THROW = 2;
   private static final int PHASE_RETRACT = 3;
   private static final int PHASE_RESTORE_NEXT = 4;
   private static final int PHASE_FINISH = 5;
   private static final int PHASE_DONE = 6;
   private static final float THROW_TICKS = 20.0F;
   public static AutoRodModule instance;
   private static SliderSetting delay;
   private static SliderSetting throwSpeed;
   private static SliderSetting retractSpeed;
   private static ButtonSetting randomizeDelays;
   private static ButtonSetting allowThrowables;
   private static ButtonSetting requireNotMouseOver;
   private static ButtonSetting alwaysSwitchToWeapon;
   private int phase;
   private int previous = -1;
   private int selected;
   private int retract;
   private float timer;
   private boolean rod;
   private InventoryPlayer owner;

   public AutoRodModule(int key) {
      super("AutoRod", Category.combat, key);
      instance = this;
   }

   @Override
   public void link() {
      delay = (SliderSetting)ModuleManager.setting(this, "Delay");
      randomizeDelays = (ButtonSetting)ModuleManager.setting(this, "Randomize delays");
      allowThrowables = (ButtonSetting)ModuleManager.setting(this, "Allow throwables");
      throwSpeed = (SliderSetting)ModuleManager.setting(this, "Throw speed");
      retractSpeed = (SliderSetting)ModuleManager.setting(this, "Retract speed");
      requireNotMouseOver = (ButtonSetting)ModuleManager.setting(this, "Require not mouse over");
      alwaysSwitchToWeapon = (ButtonSetting)ModuleManager.setting(this, "Always switch to weapon");
   }

   @Override
   public void onEnable() {
      this.phase = 0;
      this.previous = -1;
      this.owner = null;
      this.timer = 0.0F;
      this.retract = 0;
      this.rod = false;
   }

   @Override
   public void onDisable() {
      this.restore();
      this.phase = 0;
      this.timer = 0.0F;
      this.retract = 0;
      this.rod = false;
   }

   @Override
   public void onPreUpdate() {
      if (mc.field_71439_g == null || mc.field_71441_e == null || mc.field_71442_b == null) {
         this.restore();
         this.phase = 0;
         this.timer = 0.0F;
         this.retract = 0;
      } else if (mc.field_71462_r == null) {
         this.tick();
      }
   }

   private void tick() {
      InventoryPlayer inventory = mc.field_71439_g.field_71071_by;

      for (int pass = 0; pass < 3; pass++) {
         if (this.blockedByMouseOver()) {
            this.restore();
            this.phase = 6;
            this.finish();
            return;
         }

         if (this.retract != 0) {
            this.retract--;
         }

         if (this.timer > 0.0F) {
            this.timer--;
            if (this.timer > 0.0F) {
               this.finish();
               return;
            }
         }

         int current = inventory.field_70461_c;
         if (this.phase > 1 && current != this.selected) {
            this.previous = -1;
            this.owner = null;
            this.phase = 6;
            this.finish();
            return;
         }

         if (this.phase == 0) {
            int slot = this.scan(inventory);
            if (slot < 0) {
               this.phase = 6;
               this.finish();
               return;
            }

            this.owner = inventory;
            this.previous = current;
            this.selected = slot;
            if (alwaysSwitchToWeapon.isToggled()) {
               int weapon = bestWeaponSlot(inventory, slot);
               if (weapon != -1) {
                  this.previous = weapon;
               }

               current = this.previous;
            }

            this.phase = this.selected == current ? 2 : 1;
            this.finish();
            return;
         }

         if (this.phase == 1) {
            inventory.field_70461_c = this.selected;
            this.phase = 2;
            this.timer = this.timer + this.delayTicks();
            this.finish();
            return;
         }

         if (this.phase != 2) {
            if (this.phase == 3) {
               if (this.retract != 0) {
                  this.timer = this.timer + this.delayTicks();
                  this.finish();
                  return;
               }

               this.phase = this.previous == this.selected ? 4 : 5;
               this.timer = this.timer + this.delayTicks();
               this.finish();
               return;
            }

            if (this.phase == 4) {
               inventory.field_70461_c = (this.previous + 1) % 9;
               this.phase = 5;
               this.finish();
               return;
            }

            if (this.phase == 5) {
               this.phase = 6;
               this.restore();
               this.timer = this.timer + this.delayTicks();
               this.finish();
               return;
            }

            this.finish();
            return;
         }

         int slot = this.scan(inventory);
         if (slot < 0) {
            this.phase = 5;
            return;
         }

         if (slot == current) {
            this.throwItem();
            if (this.rod) {
               this.phase = 3;
               this.retract = retractTicks(this.eyePosition(), this.targetPosition(), this.retractSpeed());
               this.timer = this.timer + this.delayTicks();
               return;
            }

            if (!this.isHoldBind()) {
               this.phase = 5;
               this.timer = this.timer + this.delayTicks();
            } else {
               this.timer = this.timer + this.throwingDelayTicks();
            }

            return;
         }

         this.phase = 1;
         this.selected = slot;
         this.timer = this.timer + this.delayTicks();
      }

      this.finish();
   }

   private void finish() {
      if (this.phase == 6) {
         if (this.isHoldBind()) {
            this.phase = 0;
         } else {
            this.disable();
         }
      }
   }

   private void restore() {
      if (this.owner != null && this.previous != -1) {
         this.owner.field_70461_c = this.previous;
      }

      this.previous = -1;
      this.owner = null;
   }

   private int scan(InventoryPlayer inventory) {
      int candidate = -1;
      this.rod = false;
      boolean throwables = allowThrowables.isToggled();

      for (int i = 0; i < InventoryPlayer.func_70451_h(); i++) {
         ItemStack stack = inventory.func_70301_a(i);
         Item item = stack == null ? null : stack.func_77973_b();
         if (throwables && (item == Items.field_151126_ay || item == Items.field_151110_aK)) {
            return i;
         }

         if (item == Items.field_151112_aM) {
            this.rod = true;
            candidate = i;
            if (!throwables) {
               return i;
            }
         }
      }

      return candidate;
   }

   private static int bestWeaponSlot(InventoryPlayer inventory, int avoid) {
      int best = -1;
      double damage = -1.0;

      for (int i = 0; i < InventoryPlayer.func_70451_h(); i++) {
         if (i != avoid) {
            ItemStack stack = inventory.func_70301_a(i);
            if (ItemUtils.isWeapon(stack)) {
               double candidate = ItemUtils.attackDamage(stack);
               if (candidate > damage) {
                  damage = candidate;
                  best = i;
               }
            }
         }
      }

      return best;
   }

   private void throwItem() {
      ItemStack held = mc.field_71439_g.func_70694_bm();
      if (held != null) {
         mc.field_71442_b.func_78769_a(mc.field_71439_g, mc.field_71441_e, held);
      }
   }

   private float delayTicks() {
      float millis = (float)delay.getInput();
      if (randomizeDelays.isToggled()) {
         millis *= 0.75F + 0.5F * MathUtils.RANDOM.nextFloat();
      }

      return millis / 50.0F;
   }

   private float retractSpeed() {
      float speed = (float)retractSpeed.getInput();
      return speed <= 0.0F ? 1.0F : speed;
   }

   private float throwingDelayTicks() {
      float speed = (float)throwSpeed.getInput();
      if (speed <= 0.0F) {
         speed = 1.0F;
      }

      if (!randomizeDelays.isToggled()) {
         return 20.0F / speed;
      }

      float jitter = 0.5F + 0.5F * MathUtils.RANDOM.nextFloat();
      float result = 20.0F / (speed * jitter);
      if (MathUtils.RANDOM.nextFloat() < 0.01F) {
         result += 1.0F + MathUtils.RANDOM.nextFloat();
      }

      return result;
   }

   private static int retractTicks(Vec3 origin, Vec3 target, float speed) {
      float ticks;
      if (target == null) {
         ticks = 10.0F / speed;
      } else {
         Vec3 closest = new Vec3(
            clamp(target.field_72450_a - 0.3, target.field_72450_a + 0.3, origin.field_72450_a),
            clamp(target.field_72448_b, target.field_72448_b + 1.8, origin.field_72448_b),
            clamp(target.field_72449_c - 0.3, target.field_72449_c + 0.3, origin.field_72449_c)
         );
         double dx = origin.field_72450_a - closest.field_72450_a;
         double dy = origin.field_72448_b - closest.field_72448_b;
         double dz = origin.field_72449_c - closest.field_72449_c;
         ticks = (float)(Math.sqrt(dx * dx + dy * dy + dz * dz) / speed);
      }

      return (int)Math.ceil(ticks);
   }

   private static double clamp(double min, double max, double value) {
      return value < min ? min : (value > max ? max : value);
   }

   private Vec3 eyePosition() {
      return new Vec3(mc.field_71439_g.field_70165_t, mc.field_71439_g.field_70163_u + 1.62, mc.field_71439_g.field_70161_v);
   }

   private Entity target() {
      Module aura = ModuleManager.enabled("KillAura");
      if (aura != null) {
         Entity entity = aura.getTarget();
         if (entity != null) {
            return entity;
         }
      }

      MovingObjectPosition hit = mc.field_71476_x;
      return hit != null && hit.field_72313_a == MovingObjectType.ENTITY ? hit.field_72308_g : null;
   }

   private Vec3 targetPosition() {
      Entity entity = this.target();
      return entity == null ? null : new Vec3(entity.field_70165_t, entity.field_70163_u, entity.field_70161_v);
   }

   private boolean blockedByMouseOver() {
      if (!requireNotMouseOver.isToggled()) {
         return false;
      }

      MovingObjectPosition hit = mc.field_71476_x;
      return hit != null && hit.field_72313_a == MovingObjectType.ENTITY;
   }
}
