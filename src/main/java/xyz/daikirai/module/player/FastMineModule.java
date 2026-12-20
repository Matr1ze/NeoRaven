package xyz.daikirai.module.player;

import java.lang.reflect.Field;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.init.Items;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.lwjgl.input.Mouse;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.BlockUtils;

public class FastMineModule extends Module {
   public static SliderSetting breakDelay;
   public static SliderSetting breakSpeed;
   public static SliderSetting visualMode;
   public static ButtonSetting disableInCreative;
   public static ButtonSetting ignoreShears;
   public static FastMineModule.Visual visual = FastMineModule.Visual.PRE;
   private float lastDamage;
   private Field curBlockDamage;
   private Field blockHitDelay;

   public FastMineModule(int key) {
      super("FastMine", Category.player, key);

      try {
         this.curBlockDamage = ReflectionHelper.findField(PlayerControllerMP.class, new String[]{"curBlockDamageMP", "field_78770_f"});
         this.blockHitDelay = ReflectionHelper.findField(PlayerControllerMP.class, new String[]{"blockHitDelay", "field_78781_i"});
      } catch (Exception var3) {
      }
   }

   @Override
   public void link() {
      breakDelay = (SliderSetting)ModuleManager.setting(this, "Break delay");
      breakSpeed = (SliderSetting)ModuleManager.setting(this, "Break speed");
      visualMode = (SliderSetting)ModuleManager.setting(this, "Visual mode");
      disableInCreative = (ButtonSetting)ModuleManager.setting(this, "Disable in creative");
      ignoreShears = (ButtonSetting)ModuleManager.setting(this, "Ignore shears");
   }

   @Override
   public void onUpdate() {
      Minecraft mc = Minecraft.func_71410_x();
      if (!disableInCreative.enabled || !mc.field_71439_g.field_71075_bZ.field_75098_d) {
         if (!ignoreShears.enabled || mc.field_71439_g.func_70694_bm() == null || mc.field_71439_g.func_70694_bm().func_77973_b() != Items.field_151097_aZ) {
            double d = breakDelay.getInput();
            if (d < 5.0) {
               try {
                  if (d == 0.0) {
                     this.blockHitDelay.set(mc.field_71442_b, 0);
                  } else {
                     int n = this.blockHitDelay.getInt(mc.field_71442_b);
                     if (n > d) {
                        this.blockHitDelay.set(mc.field_71442_b, (int)d);
                     }
                  }
               } catch (IllegalAccessException | IndexOutOfBoundsException var10) {
               }
            }

            double speed = breakSpeed.getInput();
            if (speed > 1.0) {
               if (!mc.field_71439_g.field_71075_bZ.field_75098_d && Mouse.isButtonDown(0)) {
                  try {
                     float f = this.curBlockDamage.getFloat(mc.field_71442_b);
                     switch (visual) {
                        case PRE:
                           double d3 = 1.0 - 1.0 / speed;
                           if (f > 0.0F && f < d3) {
                              this.curBlockDamage.set(mc.field_71442_b, (float)d3);
                           }
                           break;
                        case POST:
                           double d4 = 1.0 / speed;
                           if (f < 1.0F && f >= d4) {
                              this.curBlockDamage.set(mc.field_71442_b, 1.0F);
                           }
                           break;
                        case INCREMENT:
                           float next = -1.0F;
                           if (f < 1.0F) {
                              if (f > this.lastDamage && mc.field_71476_x != null && mc.field_71476_x.field_72313_a == MovingObjectType.BLOCK) {
                                 float per = BlockUtils.breakSpeed(
                                    mc.field_71441_e.func_180495_p(mc.field_71476_x.func_178782_a()).func_177230_c(),
                                    mc.field_71439_g.field_71071_by.func_70301_a(mc.field_71439_g.field_71071_by.field_70461_c),
                                    false
                                 );
                                 next = (float)(this.lastDamage + per * (speed - 0.2152857 * (speed - 1.0)));
                              }

                              if (next != -1.0F && f > 0.0F) {
                                 this.curBlockDamage.set(mc.field_71442_b, next);
                              }
                           }

                           this.lastDamage = f;
                     }
                  } catch (IllegalAccessException | IndexOutOfBoundsException var9) {
                  }
               } else if (visual == FastMineModule.Visual.INCREMENT) {
                  this.lastDamage = 0.0F;
               }
            }
         }
      }
   }

   @Override
   public void guiUpdate() {
      visual = FastMineModule.Visual.values()[(int)visualMode.getInput()];
   }

   @Override
   public void onEnable() {
      this.lastDamage = 0.0F;
   }

   public enum Visual {
      PRE,
      POST,
      INCREMENT;
   }
}
