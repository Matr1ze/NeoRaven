package xyz.daikirai.module.player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.inventory.ContainerPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C0EPacketClickWindow;
import net.minecraft.world.WorldSettings.GameType;
import org.lwjgl.input.Mouse;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.InvItemUtil;
import xyz.daikirai.util.PlayerUtils;

public final class InvManager2Module extends Module {
   private final SliderSetting minDelay = this.range("Min delay", 1, 0, 20);
   private final SliderSetting maxDelay = this.range("Max delay", 2, 0, 20);
   private final SliderSetting openDelay = this.range("Open delay", 1, 0, 20);
   private final ButtonSetting autoArmor = this.toggle("Auto armor", true);
   private final SliderSetting autoArmorInterval = this.childRange(this.autoArmor, "Auto armor interval", 0, 0, 100);
   private final ButtonSetting dropTrash = this.toggle("Drop trash", false);
   private final ButtonSetting silentSwing = this.toggle("Silent swing", false);
   private final ButtonSetting checkDurability = this.toggle("Check durability", true);
   private final SliderSetting swordSlot = this.range("Sword slot", 1, 0, 9);
   private final SliderSetting pickaxeSlot = this.range("Pickaxe slot", 3, 0, 9);
   private final SliderSetting shovelSlot = this.range("Shovel slot", 4, 0, 9);
   private final SliderSetting axeSlot = this.range("Axe slot", 5, 0, 9);
   private final SliderSetting blocksSlot = this.range("Blocks slot", 2, 0, 9);
   private final SliderSetting blockLimit = this.childRange(this.dropTrash, "Block limit", 128, 64, 2304);
   private final SliderSetting projectileSlot = this.range("Projectile slot", 7, 0, 9);
   private final SliderSetting projectileLimit = this.childRange(this.dropTrash, "Projectile limit", 64, 16, 2304);
   private final SliderSetting goldAppleSlot = this.range("Gold apple slot", 9, 0, 9);
   private final SliderSetting bowSlot = this.range("Bow slot", 8, 0, 9);
   private final ButtonSetting silentSort = this.toggle("Silent sort", false);
   private final SliderSetting silentDelay = this.childRange(this.silentSort, "Silent delay", 2, 0, 20);
   private int actionDelay;
   private int openTicks;
   private boolean inventoryOpen;
   private long lastArmorAction;
   private boolean clicked;
   private boolean silentActive;
   private boolean screenWasOpen;
   private int silentSettle;
   private int silentIdle;
   private int silentActions;
   private int lastSilentSignature;
   private static final int SILENT_IDLE_TICKS = 6;
   private static final int SILENT_ACTION_CAP = 40;

   public InvManager2Module(int key) {
      super("InvManager2", Category.player, key);
   }

   private ButtonSetting toggle(String name, boolean initial) {
      ButtonSetting setting = new ButtonSetting(name, initial);
      this.registerSetting(setting);
      return setting;
   }

   private SliderSetting range(String name, int initial, int min, int max) {
      SliderSetting setting = new SliderSetting(name, "", "", initial, min, max, 1.0, null, null);
      this.registerSetting(setting);
      return setting;
   }

   private SliderSetting childRange(ButtonSetting parent, String name, int initial, int min, int max) {
      SliderSetting setting = this.range(name, initial, min, max);
      setting.nestInOnyx(parent, name);
      return setting;
   }

   public static boolean handlesInventory() {
      Module module = ModuleManager.enabled("InvManager2");
      return !(module instanceof InvManager2Module) ? false : ((InvManager2Module)module).hasWork();
   }

   private boolean hasWork() {
      return this.autoArmor.isToggled()
         || this.dropTrash.isToggled()
         || slot(this.swordSlot) > 0
         || slot(this.pickaxeSlot) > 0
         || slot(this.shovelSlot) > 0
         || slot(this.axeSlot) > 0
         || slot(this.blocksSlot) > 0
         || slot(this.projectileSlot) > 0
         || slot(this.goldAppleSlot) > 0
         || slot(this.bowSlot) > 0;
   }

   @Override
   public void onDisable() {
      this.actionDelay = 0;
      this.openTicks = 0;
      this.inventoryOpen = false;
      this.silentActive = false;
      this.screenWasOpen = false;
      this.silentSettle = 0;
      this.silentIdle = 0;
      this.silentActions = 0;
      this.lastSilentSignature = 0;
   }

   @Override
   public void onUpdate() {
      if (this.actionDelay > 0) {
         this.actionDelay--;
      }

      if (this.openTicks > 0) {
         this.openTicks--;
      }

      if (mc.field_71462_r != null) {
         this.screenWasOpen = true;
      }

      boolean playerInventory = mc.field_71462_r instanceof GuiInventory && ((GuiInventory)mc.field_71462_r).field_147002_h instanceof ContainerPlayer;
      if (!playerInventory) {
         this.inventoryOpen = false;
         this.silentTick();
      } else {
         if (!this.inventoryOpen) {
            this.inventoryOpen = true;
            this.openTicks = slot(this.openDelay) + 1;
            this.lastArmorAction = System.currentTimeMillis();
         }

         if (this.openTicks <= 0 && this.actionDelay <= 0 && this.validGameMode()) {
            this.manageInventory();
         }
      }
   }

   private void silentTick() {
      if (!this.silentSort.isToggled()) {
         this.silentActive = false;
      } else if (mc.field_71462_r == null) {
         if (this.screenWasOpen) {
            this.screenWasOpen = false;
            this.armSilent();
         }

         if (mc.field_71439_g.field_71070_bA == mc.field_71439_g.field_71069_bz) {
            if (!this.silentActive) {
               if (this.inventorySignature() == this.lastSilentSignature) {
                  return;
               }

               this.armSilent();
            }

            if (this.silentSettle > 0) {
               this.silentSettle--;
            } else if (this.actionDelay <= 0) {
               if (!this.validGameMode()) {
                  this.endSilent();
               } else {
                  if (this.manageInventory()) {
                     this.silentIdle = 0;
                     if (++this.silentActions >= 40) {
                        this.endSilent();
                     }
                  } else if (++this.silentIdle >= 6) {
                     this.endSilent();
                  }
               }
            }
         }
      }
   }

   private void armSilent() {
      this.silentActive = true;
      this.silentIdle = 0;
      this.silentActions = 0;
      this.silentSettle = slot(this.silentDelay) + 1;
   }

   private void endSilent() {
      this.silentActive = false;
      this.silentIdle = 0;
      this.silentActions = 0;
      this.lastSilentSignature = this.inventorySignature();
   }

   private int inventorySignature() {
      int hash = 7;

      for (int i = 0; i < 40; i++) {
         ItemStack stack = mc.field_71439_g.field_71071_by.func_70301_a(i);
         hash = hash * 31 + i;
         if (stack != null) {
            hash = hash * 31 + Item.func_150891_b(stack.func_77973_b());
            hash = hash * 31 + stack.field_77994_a;
            hash = hash * 31 + stack.func_77952_i();
            hash = hash * 31 + (stack.func_77942_o() ? stack.func_77978_p().hashCode() : 0);
         }
      }

      return hash;
   }

   @Override
   public boolean onSendPacket(Packet<?> packet) {
      if (packet instanceof C0EPacketClickWindow) {
         this.restartDelay();
      }

      return true;
   }

   private void restartDelay() {
      int min = slot(this.minDelay);
      int max = Math.max(min, slot(this.maxDelay));
      this.actionDelay = ThreadLocalRandom.current().nextInt(min + 1, max + 2);
   }

   private boolean validGameMode() {
      GameType type = mc.field_71442_b.func_178889_l();
      return type == GameType.SURVIVAL || type == GameType.ADVENTURE;
   }

   private boolean manageInventory() {
      this.clicked = false;
      ArrayList<Integer> equippedArmorSlots = new ArrayList<>(Arrays.asList(-1, -1, -1, -1));
      ArrayList<Integer> inventoryArmorSlots = new ArrayList<>(Arrays.asList(-1, -1, -1, -1));

      for (int i = 0; i < 4; i++) {
         equippedArmorSlots.set(i, InvItemUtil.findArmorSlot(i, true));
         inventoryArmorSlots.set(i, InvItemUtil.findArmorSlot(i, false));
      }

      boolean durability = this.checkDurability.isToggled();
      int preferredSwordSlot = slot(this.swordSlot) - 1;
      int inventorySwordSlot = InvItemUtil.findSwordSlot(preferredSwordSlot, durability);
      if (inventorySwordSlot == -1) {
         inventorySwordSlot = InvItemUtil.findSwordSlot(preferredSwordSlot, false);
      }

      int preferredPickaxeSlot = slot(this.pickaxeSlot) - 1;
      int inventoryPickaxeSlot = InvItemUtil.findToolSlot("pickaxe", preferredPickaxeSlot, durability);
      if (inventoryPickaxeSlot == -1) {
         inventoryPickaxeSlot = InvItemUtil.findToolSlot("pickaxe", preferredPickaxeSlot, false);
      }

      int preferredShovelSlot = slot(this.shovelSlot) - 1;
      int inventoryShovelSlot = InvItemUtil.findToolSlot("shovel", preferredShovelSlot, durability);
      if (inventoryShovelSlot == -1) {
         inventoryShovelSlot = InvItemUtil.findToolSlot("shovel", preferredShovelSlot, false);
      }

      int preferredAxeSlot = slot(this.axeSlot) - 1;
      int inventoryAxeSlot = InvItemUtil.findToolSlot("axe", preferredAxeSlot, durability);
      if (inventoryAxeSlot == -1) {
         inventoryAxeSlot = InvItemUtil.findToolSlot("axe", preferredAxeSlot, false);
      }

      int preferredBlocksSlot = slot(this.blocksSlot) - 1;
      int inventoryBlocksSlot = InvItemUtil.findTypeSlot(preferredBlocksSlot, InvItemUtil.ItemType.Block);
      int preferredProjectileSlot = slot(this.projectileSlot) - 1;
      int inventoryProjectileSlot = InvItemUtil.findTypeSlot(preferredProjectileSlot, InvItemUtil.ItemType.Projectile);
      if (inventoryProjectileSlot == -1) {
         inventoryProjectileSlot = InvItemUtil.findTypeSlot(preferredProjectileSlot, InvItemUtil.ItemType.FishRod);
      }

      int preferredGoldAppleSlot = slot(this.goldAppleSlot) - 1;
      int inventoryGoldAppleSlot = InvItemUtil.findTypeSlot(preferredGoldAppleSlot, InvItemUtil.ItemType.GoldApple);
      int preferredBowSlot = slot(this.bowSlot) - 1;
      int inventoryBowSlot = InvItemUtil.findBowSlot(preferredBowSlot, durability);
      if (inventoryBowSlot == -1) {
         inventoryBowSlot = InvItemUtil.findBowSlot(preferredBowSlot, false);
      }

      if (this.autoArmor.isToggled() && System.currentTimeMillis() - this.lastArmorAction >= slot(this.autoArmorInterval) * 50L) {
         for (int i = 0; i < 4; i++) {
            int equippedSlot = equippedArmorSlots.get(i);
            int inventorySlot = inventoryArmorSlots.get(i);
            if (equippedSlot != -1 || inventorySlot != -1) {
               int playerArmorSlot = 39 - i;
               if (equippedSlot != playerArmorSlot && inventorySlot != playerArmorSlot) {
                  if (mc.field_71439_g.field_71071_by.func_70301_a(playerArmorSlot) != null) {
                     if (mc.field_71439_g.field_71071_by.func_70447_i() != -1) {
                        this.click(playerArmorSlot, 0, 1);
                     } else {
                        this.dropStack(playerArmorSlot);
                     }
                  } else {
                     int armorToEquipSlot = equippedSlot != -1 ? equippedSlot : inventorySlot;
                     this.click(armorToEquipSlot, 0, 1);
                     this.lastArmorAction = System.currentTimeMillis();
                  }

                  return true;
               }
            }
         }
      }

      LinkedHashSet<Integer> usedHotbarSlots = new LinkedHashSet<>();
      if (this.swapInto(preferredSwordSlot, inventorySwordSlot, usedHotbarSlots)) {
         return true;
      }

      if (this.swapInto(preferredPickaxeSlot, inventoryPickaxeSlot, usedHotbarSlots)) {
         return true;
      }

      if (this.swapInto(preferredShovelSlot, inventoryShovelSlot, usedHotbarSlots)) {
         return true;
      }

      if (this.swapInto(preferredAxeSlot, inventoryAxeSlot, usedHotbarSlots)) {
         return true;
      }

      if (this.swapInto(preferredBlocksSlot, inventoryBlocksSlot, usedHotbarSlots)) {
         return true;
      }

      if (this.swapInto(preferredProjectileSlot, inventoryProjectileSlot, usedHotbarSlots)) {
         return true;
      }

      if (this.swapInto(preferredGoldAppleSlot, inventoryGoldAppleSlot, usedHotbarSlots)) {
         return true;
      }

      if (this.swapInto(preferredBowSlot, inventoryBowSlot, usedHotbarSlots)) {
         return true;
      }

      if (this.dropTrash.isToggled()) {
         this.dropTrash(
            equippedArmorSlots,
            inventoryArmorSlots,
            inventorySwordSlot,
            inventoryPickaxeSlot,
            inventoryShovelSlot,
            inventoryAxeSlot,
            inventoryBlocksSlot,
            inventoryProjectileSlot,
            inventoryGoldAppleSlot,
            inventoryBowSlot
         );
      }

      return this.clicked;
   }

   private boolean swapInto(int preferredHotbarSlot, int inventorySlot, LinkedHashSet<Integer> used) {
      if (preferredHotbarSlot >= 0 && preferredHotbarSlot <= 8 && inventorySlot != -1 && !used.contains(preferredHotbarSlot)) {
         used.add(preferredHotbarSlot);
         if (inventorySlot == preferredHotbarSlot) {
            return false;
         }

         this.click(inventorySlot, preferredHotbarSlot, 2);
         return true;
      } else {
         return false;
      }
   }

   private void dropTrash(
      ArrayList<Integer> equippedArmorSlots,
      ArrayList<Integer> inventoryArmorSlots,
      int sword,
      int pickaxe,
      int shovel,
      int axe,
      int blocksSlot,
      int projectileSlot,
      int goldApple,
      int bow
   ) {
      int currentBlocks = this.stackSize(blocksSlot);
      int currentProjectiles = this.stackSize(projectileSlot);
      int maximumBlocks = slot(this.blockLimit);
      int maximumProjectiles = slot(this.projectileLimit);

      for (int i = 0; i < 36; i++) {
         if (!equippedArmorSlots.contains(i)
            && !inventoryArmorSlots.contains(i)
            && sword != i
            && pickaxe != i
            && shovel != i
            && axe != i
            && blocksSlot != i
            && projectileSlot != i
            && goldApple != i
            && bow != i) {
            ItemStack stack = mc.field_71439_g.field_71071_by.func_70301_a(i);
            if (stack != null) {
               boolean block = InvItemUtil.isBlock(stack);
               boolean projectile = InvItemUtil.isProjectile(stack);
               if (block) {
                  currentBlocks += stack.field_77994_a;
               }

               if (projectile) {
                  currentProjectiles += stack.field_77994_a;
               }

               if (block ? currentBlocks > maximumBlocks : (projectile ? currentProjectiles > maximumProjectiles : InvItemUtil.isNotSpecialItem(stack))) {
                  this.dropStack(i);
                  return;
               }
            }
         }
      }
   }

   private static int convertSlotIndex(int slot) {
      if (slot >= 36) {
         return 8 - (slot - 36);
      } else {
         return slot <= 8 ? slot + 36 : slot;
      }
   }

   private void click(int inventorySlot, int button, int mode) {
      this.clicked = true;
      mc.field_71442_b.func_78753_a(mc.field_71439_g.field_71069_bz.field_75152_c, convertSlotIndex(inventorySlot), button, mode, mc.field_71439_g);
      this.restartDelay();
      this.suppressLocalSwing();
   }

   private void dropStack(int inventorySlot) {
      this.click(inventorySlot, 1, 4);
      PlayerUtils.swing(this.silentSwing.isToggled(), false);
      this.suppressLocalSwing();
   }

   private void suppressLocalSwing() {
      if (this.silentSwing.isToggled() && !PlayerUtils.attacking && !Mouse.isButtonDown(0)) {
         if (mc.field_71439_g != null && mc.field_71439_g.field_82175_bq && mc.field_71439_g.field_110158_av <= 1) {
            mc.field_71439_g.field_82175_bq = false;
            mc.field_71439_g.field_110158_av = 0;
         }
      }
   }

   private int stackSize(int slot) {
      if (slot == -1) {
         return 0;
      }

      ItemStack stack = mc.field_71439_g.field_71071_by.func_70301_a(slot);
      return stack == null ? 0 : stack.field_77994_a;
   }

   private static int slot(SliderSetting setting) {
      return setting == null ? 0 : (int)setting.getInput();
   }
}
