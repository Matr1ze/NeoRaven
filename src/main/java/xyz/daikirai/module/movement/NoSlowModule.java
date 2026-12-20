package xyz.daikirai.module.movement;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.monster.EntitySilverfish;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemBucketMilk;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.network.play.client.C07PacketPlayerDigging.Action;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.client.BotCheck;
import xyz.daikirai.client.Chat;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.event.MotionEvent;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.combat.KillAuraModule;
import xyz.daikirai.module.player.NoRotateModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.BlockUtils;
import xyz.daikirai.util.MathUtils;
import xyz.daikirai.util.MoveUtils;
import xyz.daikirai.util.PacketQueue;
import xyz.daikirai.util.PacketUtils;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.via.modern.ViaHooks;

public class NoSlowModule extends Module {
   public static NoSlowModule instance;
   public static SliderSetting mode;
   public static SliderSetting slow;
   public static ButtonSetting disableSprint;
   public static ButtonSetting bow;
   public static ButtonSetting edibles;
   public static ButtonSetting potions;
   public static ButtonSetting sword;
   public static NoSlowModule.Mode current = NoSlowModule.Mode.VANILLA;
   public static int useTicks;
   public static long sinceUse = 10000L;
   public static float tickSlow = -1.0F;
   public static boolean forceVanilla;
   private static boolean blinking;
   private static int blinkTicks;
   private static C08PacketPlayerBlockPlacement heldPlace;
   private static boolean placedOnBlock;
   public static int interactTicks;
   private static float interactYaw;
   private static float interactPitch;
   private static boolean jumped;
   public static boolean sneaking;
   public static int lastSlowTick = -1;

   public NoSlowModule(int key) {
      super("NoSlow", Category.movement, key);
      instance = this;
   }

   private static Minecraft mc() {
      return Minecraft.func_71410_x();
   }

   public static boolean requiresVanillaItemUse() {
      EntityPlayerSP player = mc().field_71439_g;
      return player != null && ViaHooks.nativeInteractionSessionIdentity(player) != null;
   }

   @Override
   public void link() {
      mode = (SliderSetting)ModuleManager.setting(this, "Mode");
      slow = (SliderSetting)ModuleManager.setting(this, "Slow");
      disableSprint = (ButtonSetting)ModuleManager.setting(this, "Disable sprint");
      bow = (ButtonSetting)ModuleManager.setting(this, "Bow");
      edibles = (ButtonSetting)ModuleManager.setting(this, "Edibles");
      potions = (ButtonSetting)ModuleManager.setting(this, "Potions");
      sword = (ButtonSetting)ModuleManager.setting(this, "Sword");
   }

   @Override
   public void onPostMotion() {
      if (current == NoSlowModule.Mode.INTERACT && placedOnBlock) {
         placedOnBlock = false;
      }
   }

   @Override
   public void onPreMotion(MotionEvent e) {
      Minecraft mc = mc();
      boolean using = useTicks > 0;
      switch (current) {
         case FLOAT:
            if (useTicks > 1 && heldPlace != null) {
               PacketUtils.sendThroughLag(heldPlace);
               heldPlace = null;
            }

            if (sinceUse <= 3L) {
               if (!BlockUtils.is(BlockUtils.below(0.0), Blocks.field_150350_a) || BlockUtils.isOpenStair(BlockUtils.below(0.5))) {
                  current.state = 0;
               } else if (current.state == 0 && PlayerUtils.airTicks >= 3L) {
                  current.state = 1;
               }

               if (current.state == 1) {
                  if (mc.field_71439_g.field_70122_E && Hypixel.onHypixel()) {
                     e.y = e.y + (0.001 + Double.parseDouble("0.0000" + PlayerUtils.idOffset()));
                  }
               } else {
                  tickSlow = 0.3F;
               }
            } else {
               current.state = 0;
            }
            break;
         case SNEAK:
            if (using) {
               sneaking = true;
               if (mc.field_71439_g.field_70122_E && !PlayerUtils.inLiquid()) {
                  PlayerUtils.jump();
                  double d = 0.4 + PlayerUtils.perSpeedLevel(0.03);
                  MoveUtils.strafe(d);
               }
            } else {
               sneaking = false;
            }

            if (sneaking) {
               e.sprinting = false;
               e.sneaking = true;
            }
      }
   }

   public static boolean usingSlowedItem() {
      Minecraft mc = mc();
      if (!mc.field_71439_g.func_71039_bw() || !PacketUtils.noUseOrDig()) {
         return false;
      } else {
         return mc.field_71439_g.field_71071_by.field_70461_c != PacketUtils.serverSlot ? false : affects(mc.field_71439_g.func_70694_bm());
      }
   }

   public static boolean affects(ItemStack itemStack) {
      if (itemStack == null) {
         return false;
      }

      Item item = itemStack.func_77973_b();
      if ((!edibles.enabled || !(item instanceof ItemFood))
         && (!potions.enabled || (!(item instanceof ItemPotion) || ItemPotion.func_77831_g(item.getMetadata(itemStack))) && !(item instanceof ItemBucketMilk))) {
         if (!bow.enabled || !(item instanceof ItemBow)) {
            return false;
         } else {
            return !mc().field_71439_g.field_71071_by.func_146028_b(Items.field_151032_g) && !PlayerUtils.isCreative()
               ? false
               : !itemStack.func_82833_r().startsWith("§aKit Select");
         }
      } else {
         return true;
      }
   }

   @Override
   public float[] getRotations(float yaw, float pitch) {
      return interactTicks > 0 && !requiresVanillaItemUse() ? new float[]{interactYaw, interactPitch} : null;
   }

   public static boolean slowdown() {
      Minecraft mc = mc();
      int n = mc.field_71439_g.field_70173_aa;
      if (KillAuraModule.slowedThisTick && lastSlowTick == n) {
         return false;
      }

      if (lastSlowTick == n) {
         Chat.print(MathUtils.timeDigits() + " &cnoslow e1");
      }

      lastSlowTick = n;
      boolean vanilla = ModuleManager.enabled("NoSlow") == null;
      if (!vanilla) {
         ItemStack itemStack = mc.field_71439_g.func_70694_bm();
         if (itemStack == null) {
            vanilla = true;
         } else if (itemStack.func_77973_b() instanceof ItemSword) {
            vanilla = !sword.enabled;
         } else {
            vanilla = !affects(itemStack);
         }
      }

      if (vanilla) {
         mc.field_71439_g.field_71158_b.field_78902_a *= 0.2F;
         mc.field_71439_g.field_71158_b.field_78900_b *= 0.2F;
      } else {
         float f = (100.0F - (float)slow.getInput()) / 100.0F;
         if (tickSlow == -1.0F) {
            if (forceVanilla) {
               f = 0.2F;
               vanilla = true;
            }
         } else {
            if (useTicks > 0 || forceVanilla) {
               f = tickSlow;
               if (tickSlow == 0.2F) {
                  vanilla = true;
               }
            }

            tickSlow = -1.0F;
         }

         mc.field_71439_g.field_71158_b.field_78902_a *= f;
         mc.field_71439_g.field_71158_b.field_78900_b *= f;
         forceVanilla = false;
      }

      return vanilla;
   }

   @Override
   public boolean onPlayerSlowdown() {
      slowdown();
      return true;
   }

   @SubscribeEvent
   public void onJoin(EntityJoinWorldEvent e) {
      if (e.entity == mc().field_71439_g) {
         lastSlowTick = -1;
         useTicks = 0;
         tickSlow = -1.0F;
      }
   }

   @Override
   public void onDisable() {
      interactTicks = 0;
      blinkTicks = 0;
      useTicks = 0;
      forceVanilla = false;
      jumped = false;
      sneaking = false;
      placedOnBlock = false;
      interactPitch = 0.0F;
      interactYaw = 0.0F;
      heldPlace = null;
      if (blinking) {
         blinking = false;
         PacketQueue.close();
      }

      for (NoSlowModule.Mode m : NoSlowModule.Mode.values()) {
         m.state = 0;
      }
   }

   @Override
   public void onPreUpdate() {
      Minecraft mc = mc();
      boolean using = usingSlowedItem();
      if (using) {
         useTicks++;
         sinceUse = 0L;
      } else {
         useTicks = 0;
         sinceUse++;
      }

      switch (current) {
         case BLINK:
            if (using) {
               if (useTicks < 14) {
                  tickSlow = 0.2F;
               } else if (useTicks == 14) {
                  blinking = true;
                  PacketQueue.open();
               } else if (useTicks >= 34 && blinking) {
                  blinking = false;
                  blinkTicks = 0;
                  PacketQueue.close();
               }
            } else if (blinking) {
               blinking = false;
               blinkTicks = 0;
               PacketQueue.close();
            }
            break;
         case GROUND:
            if (using && current.state == 1 && mc.field_71439_g.field_70122_E) {
               tickSlow = 0.3F;
            }
            break;
         case JUMP:
            if (useTicks > 1) {
               if (heldPlace != null) {
                  PacketUtils.sendThroughLag(heldPlace);
                  heldPlace = null;
               }

               if (mc.field_71439_g.field_70122_E) {
                  tickSlow = 0.3F;
               }
            }
            break;
         case INTERACT:
            if (interactTicks > 0 && ++interactTicks >= 3) {
               interactTicks = 0;
               MovingObjectPosition hit;
               if (mc.field_71439_g.func_71039_bw()
                  && (hit = PlayerUtils.rayTraceBlocks(mc.field_71442_b.func_78757_d(), mc.field_71439_g.field_70177_z, 90.0F)) != null
                  && hit.field_72313_a == MovingObjectType.BLOCK) {
                  PlayerUtils.sendPlace(hit, mc.field_71439_g.func_70694_bm());
               }
            }
            break;
         case INVALID:
            if (using && PacketUtils.noAttackPlaceOrDig() && mc.field_71439_g.field_70173_aa % 3 == 0) {
               if (Hypixel.onHypixel()) {
                  ItemStack itemStack = null;
                  PacketUtils.sendSkipScripts(new C08PacketPlayerBlockPlacement(new BlockPos(-1, -1, -1), 1, itemStack, 0.0F, 0.0F, 0.0F));
               } else {
                  PacketUtils.sendSkipScripts(new C08PacketPlayerBlockPlacement(mc.field_71439_g.func_70694_bm()));
               }
            }
      }
   }

   @Override
   public boolean onSendPacket(Packet<?> packet) {
      if (!(packet instanceof C07PacketPlayerDigging)) {
         return packet instanceof C08PacketPlayerBlockPlacement ? onPlace((C08PacketPlayerBlockPlacement)packet) : true;
      } else {
         return current != NoSlowModule.Mode.FLOAT || heldPlace == null || ((C07PacketPlayerDigging)packet).func_180762_c() != Action.RELEASE_USE_ITEM;
      }
   }

   private static boolean onPlace(C08PacketPlayerBlockPlacement p) {
      Minecraft mc = mc();
      boolean affected = affects(p.func_149574_g());
      switch (current) {
         case FLOAT:
         case JUMP:
            if (affected && !PlayerUtils.isCreative() && !PlayerUtils.inLiquid()) {
               boolean hold = true;
               MovingObjectPosition hit = BotCheck.rayTraceBlocks(mc.field_71442_b.func_78757_d());
               if (hit != null && hit.field_72313_a == MovingObjectType.BLOCK && BlockUtils.isInteractable(BlockUtils.getBlock(hit.func_178782_a()))) {
                  hold = false;
               }

               Entity entity;
               if (hold && Hypixel.bedwars(2) && (entity = BotCheck.lookingAt(3.0)) != null) {
                  if (entity instanceof EntityPlayer) {
                     if (BotCheck.isBot(entity, false)) {
                        hold = false;
                     }
                  } else if (!(entity instanceof EntityIronGolem) && !(entity instanceof EntitySilverfish)) {
                     hold = false;
                  }
               }

               if (!hold) {
                  return true;
               }

               if (p.func_149568_f() == 255) {
                  if (!mc.field_71439_g.field_70122_E) {
                     current.state = 1;
                     return true;
                  }

                  if (sinceUse > 3L) {
                     PlayerUtils.jump();
                     if (PlayerUtils.isMoving() && !mc.field_71439_g.func_70093_af() && !NoRotateModule.sinceSetback(3000L) && PlayerUtils.direction().forward) {
                        MoveUtils.strafe(0.48 + MathUtils.randomTimes(0.001));
                     }

                     jumped = true;
                     current.state = 1;
                  }

                  heldPlace = p;
               }

               return false;
            }
         case SNEAK:
         case BLINK:
         default:
            break;
         case GROUND:
            if (affected && p.func_149568_f() == 255) {
               if (!mc.field_71439_g.field_70122_E && (PlayerUtils.airTicks != 11L || !PlayerUtils.groundWithin(0.2))) {
                  current.state = 1;
               } else {
                  current.state = 0;
               }
            }
            break;
         case INTERACT:
            if (affected) {
               if (p.func_149568_f() >= 255) {
                  if (!placedOnBlock) {
                     MovingObjectPosition hit = mc.field_71476_x;
                     if (isBlockHit(hit)) {
                        PlayerUtils.sendPlace(hit, p.func_149574_g());
                     } else {
                        hit = findBlock();
                        if (hit == null) {
                           return true;
                        }

                        interactTicks = 1;
                     }
                  }

                  return false;
               }

               placedOnBlock = true;
            }
      }

      return true;
   }

   @Override
   public void onPostPlayerInput() {
      Minecraft mc = mc();
      if (useTicks > 0 && current == NoSlowModule.Mode.GROUND) {
         PlayerUtils.setJump(false);
      }

      if (jumped) {
         jumped = false;
         PlayerUtils.setJump(false);
      } else if (current == NoSlowModule.Mode.JUMP && useTicks > 1 && mc.field_71439_g.field_70122_E) {
         PlayerUtils.setJump(false);
      }
   }

   private static MovingObjectPosition findBlock() {
      Minecraft mc = mc();
      MovingObjectPosition hit = null;

      for (float pitch = 90.0F; pitch >= -90.0F; pitch -= 15.0F) {
         float yaw = mc.field_71439_g.field_70177_z;
         if (Math.abs(pitch) >= 80.0F) {
            hit = PlayerUtils.rayTraceBlocks(mc.field_71442_b.func_78757_d(), yaw, pitch);
            if (isBlockHit(hit)) {
               interactYaw = yaw;
               interactPitch = pitch;
               break;
            }
         } else {
            for (float f = yaw; f < yaw + 360.0F; f += 20.0F) {
               hit = PlayerUtils.rayTraceBlocks(mc.field_71442_b.func_78757_d(), f, pitch);
               if (isBlockHit(hit)) {
                  interactYaw = f;
                  interactPitch = pitch;
                  return hit;
               }
            }
         }
      }

      return hit;
   }

   @Override
   public void guiUpdate() {
      if (current.ordinal() != (int)mode.getInput()) {
         if (this.isEnabled()) {
            this.onDisable();
         }

         current = NoSlowModule.Mode.values()[(int)mode.getInput()];
      }
   }

   private static boolean isBlockHit(MovingObjectPosition hit) {
      return hit != null && hit.field_72313_a == MovingObjectType.BLOCK;
   }

   public enum Mode {
      VANILLA,
      BLINK,
      GROUND,
      JUMP,
      FLOAT,
      INTERACT,
      INVALID,
      SNEAK;

      public int state;
   }
}
