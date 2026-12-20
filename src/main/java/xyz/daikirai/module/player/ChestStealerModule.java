package xyz.daikirai.module.player;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemEgg;
import net.minecraft.item.ItemEnderPearl;
import net.minecraft.item.ItemFishingRod;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemPickaxe;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemSnowball;
import net.minecraft.item.ItemSpade;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.render.WatermarkModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.script.ScriptProtected;
import xyz.daikirai.util.BlockUtils;
import xyz.daikirai.util.ItemUtils;
import xyz.daikirai.util.MathUtils;

public class ChestStealerModule extends Module {
   private static final String[] BLOCKED_CHESTS = new String[]{"ender", "team", "island", "末影", "队伍"};
   public static ChestStealerModule instance;
   private static ButtonSetting instant;
   private static ButtonSetting autoClose;
   private static ButtonSetting ignoreTrash;
   private static ButtonSetting chestIntegrity;
   private static ButtonSetting armor;
   private static ButtonSetting blocks;
   private static ButtonSetting bow;
   private static ButtonSetting food;
   private static ButtonSetting potions;
   private static ButtonSetting projectiles;
   private static ButtonSetting sword;
   private static ButtonSetting tools;
   private static SliderSetting startDelay;
   private static SliderSetting minDelay;
   private static SliderSetting maxDelay;
   private final List<Integer> queue = new ArrayList<>();
   private long nextActionAt;
   private boolean stealing;
   private ChestStealerModule.LootSession lootSession;
   private ContainerChest activeContainer;
   private ContainerChest contentsContainer;
   private ContainerChest instantContainer;
   private ContainerChest predictionContainer;
   private ItemStack[] initialSlots;
   private ItemStack[] predictedSlots;
   private boolean[] predictionChanged;
   private long predictionUntil;

   public ChestStealerModule.LootSession visualSession() {
      if (this.isEnabled() && mc.field_71439_g != null && mc.field_71439_g.field_71070_bA instanceof ContainerChest) {
         ContainerChest container = (ContainerChest)mc.field_71439_g.field_71070_bA;
         if (!chestIntegrity.isToggled() || !inLobby() && !blockedChest(container)) {
            if (this.lootSession == null || this.lootSession.container != container) {
               List<Integer> slots = slotsToSteal(container.func_85151_d(), mc.field_71439_g.field_71071_by);
               if (slots.isEmpty()) {
                  return null;
               }

               this.lootSession = new ChestStealerModule.LootSession(container, slots);
            }

            return this.lootSession.finished ? null : this.lootSession;
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   public ChestStealerModule(int key) {
      super("ChestStealer", Category.player, key);
      instance = this;
   }

   @Override
   public void link() {
      instant = (ButtonSetting)ModuleManager.setting(this, "Instant");
      autoClose = (ButtonSetting)ModuleManager.setting(this, "Auto close");
      ignoreTrash = (ButtonSetting)ModuleManager.setting(this, "Ignore trash");
      chestIntegrity = (ButtonSetting)ModuleManager.setting(this, "Chest integrity");
      armor = (ButtonSetting)ModuleManager.setting(this, "Pick armor");
      blocks = (ButtonSetting)ModuleManager.setting(this, "Pick blocks");
      bow = (ButtonSetting)ModuleManager.setting(this, "Pick bow");
      food = (ButtonSetting)ModuleManager.setting(this, "Pick food");
      potions = (ButtonSetting)ModuleManager.setting(this, "Pick potions");
      projectiles = (ButtonSetting)ModuleManager.setting(this, "Pick projectiles");
      sword = (ButtonSetting)ModuleManager.setting(this, "Pick sword");
      tools = (ButtonSetting)ModuleManager.setting(this, "Pick tools");
      startDelay = (SliderSetting)ModuleManager.setting(this, "Start delay");
      minDelay = (SliderSetting)ModuleManager.setting(this, "Min delay");
      maxDelay = (SliderSetting)ModuleManager.setting(this, "Max delay");
   }

   @Override
   public void onEnable() {
      this.reset();
      this.lootSession = null;
   }

   @Override
   public void onDisable() {
      this.reset();
   }

   private void reset() {
      if (this.lootSession != null && !this.lootSession.finished) {
         this.lootSession.finished = true;
         this.lootSession.endedAt = System.currentTimeMillis();
      }

      this.queue.clear();
      this.stealing = false;
      this.nextActionAt = 0L;
      this.activeContainer = null;
      this.contentsContainer = this.instantContainer = null;
      this.clearPrediction();
   }

   public static void contentsReceived(int windowId) {
      ChestStealerModule module = instance;
      if (module != null
         && module.isEnabled()
         && mc.field_71439_g != null
         && mc.field_71439_g.field_71070_bA instanceof ContainerChest
         && mc.field_71439_g.field_71070_bA.field_75152_c == windowId) {
         module.contentsContainer = (ContainerChest)mc.field_71439_g.field_71070_bA;
         module.clearPrediction();
         if (instant.isToggled()) {
            ContainerChest container = module.contentsContainer;
            ItemStack[] before = copySlots(container);
            module.onPreUpdate();
            if (module.instantContainer == container && mc.field_71439_g.field_71070_bA == container) {
               module.rememberPrediction(container, before);
            }
         }
      }
   }

   private static ItemStack[] copySlots(ContainerChest container) {
      ItemStack[] stacks = new ItemStack[container.field_75151_b.size()];

      for (int i = 0; i < stacks.length; i++) {
         ItemStack stack = container.func_75139_a(i).func_75211_c();
         stacks[i] = stack == null ? null : stack.func_77946_l();
      }

      return stacks;
   }

   private void clearPrediction() {
      this.predictionContainer = null;
      this.initialSlots = this.predictedSlots = null;
      this.predictionChanged = null;
      this.predictionUntil = 0L;
   }

   private void rememberPrediction(ContainerChest container, ItemStack[] before) {
      this.predictionContainer = container;
      this.initialSlots = before;
      this.predictedSlots = copySlots(container);
      this.predictionChanged = new boolean[before.length];
      this.predictionUntil = System.currentTimeMillis() + 5000L;

      for (int i = 0; i < before.length; i++) {
         this.predictionChanged[i] = !ItemStack.func_77989_b(before[i], this.predictedSlots[i]);
      }
   }

   public static void slotReceived(int windowId, int slot, ItemStack incoming) {
      ChestStealerModule module = instance;
      if (module != null && module.predictionContainer != null) {
         if (mc.field_71439_g == null || mc.field_71439_g.field_71070_bA != module.predictionContainer || System.currentTimeMillis() > module.predictionUntil) {
            module.clearPrediction();
         } else if (windowId == module.predictionContainer.field_75152_c && slot >= 0 && slot < module.initialSlots.length && module.predictionChanged[slot]) {
            if (!ItemStack.func_77989_b(incoming, module.initialSlots[slot])) {
               module.predictionChanged[slot] = false;
            } else {
               ItemStack expected = module.predictedSlots[slot];
               module.predictionContainer.func_75141_a(slot, expected == null ? null : expected.func_77946_l());
            }
         }
      }
   }

   public static void confirmationReceived(int windowId) {
      ChestStealerModule module = instance;
      if (module != null && module.predictionContainer != null && module.predictionContainer.field_75152_c == windowId) {
         module.clearPrediction();
      }
   }

   @Override
   public void onPreUpdate() {
      if (mc.field_71439_g == null || mc.field_71442_b == null) {
         this.reset();
      } else if (!(mc.field_71439_g.field_71070_bA instanceof ContainerChest)) {
         this.reset();
      } else {
         ContainerChest container = (ContainerChest)mc.field_71439_g.field_71070_bA;
         if (this.activeContainer != container) {
            this.queue.clear();
            this.stealing = false;
            this.nextActionAt = 0L;
            this.activeContainer = container;
            if (this.lootSession != null && this.lootSession.container != container) {
               this.lootSession.finished = true;
               this.lootSession.endedAt = System.currentTimeMillis();
               this.lootSession = null;
            }
         }

         long now = System.currentTimeMillis();
         if (instant.isToggled()) {
            this.takeInstant(container, now);
         } else {
            this.instantContainer = null;
            if (!this.stealing) {
               if (!chestIntegrity.isToggled() || !inLobby() && !blockedChest(container)) {
                  List<Integer> slots = slotsToSteal(container.func_85151_d(), mc.field_71439_g.field_71071_by);
                  if (slots.isEmpty()) {
                     if (autoClose.isToggled()) {
                        mc.field_71439_g.func_71053_j();
                     }
                  } else {
                     this.queue.clear();
                     this.queue.addAll(slots);
                     if (this.lootSession == null || this.lootSession.finished) {
                        this.lootSession = new ChestStealerModule.LootSession(container, slots);
                     }

                     this.stealing = true;
                     this.nextActionAt = now + (long)startDelay.getInput();
                  }
               }
            } else if (now >= this.nextActionAt) {
               if (!this.queue.isEmpty()) {
                  int slot = this.queue.remove(0);
                  this.takeSlot(container, slot);
                  this.nextActionAt = now + jitter();
               } else {
                  this.lootSession.finished = true;
                  this.lootSession.completed = true;
                  this.lootSession.endedAt = now;
                  if (autoClose.isToggled() || this.lootSession.replacedScreen && WatermarkModule.chestStealerEnabled()) {
                     mc.field_71439_g.func_71053_j();
                  }

                  this.reset();
               }
            }
         }
      }
   }

   private void takeSlot(ContainerChest container, int slot) {
      ItemStack before = container.func_85151_d().func_70301_a(slot);
      before = before == null ? null : before.func_77946_l();
      ScriptProtected.guiClick(slot, 0, 1);
      ItemStack after = container.func_85151_d().func_70301_a(slot);
      int moved = before == null ? 0 : before.field_77994_a - (after == null ? 0 : after.field_77994_a);
      if (moved > 0) {
         before.field_77994_a = moved;
         this.lootSession.transfers.add(new ChestStealerModule.LootTransfer(slot, before));
      }

      this.lootSession.processed++;
      this.lootSession.nextSlot = this.queue.isEmpty() ? slot : this.queue.get(0);
   }

   private void takeInstant(ContainerChest container, long now) {
      if (this.instantContainer != container && (!chestIntegrity.isToggled() || !inLobby() && !blockedChest(container))) {
         List<Integer> slots = slotsToSteal(container.func_85151_d(), mc.field_71439_g.field_71071_by);
         if (!slots.isEmpty() || this.contentsContainer == container) {
            this.instantContainer = container;
            this.queue.clear();
            this.queue.addAll(slots);
            this.stealing = false;
            if (!slots.isEmpty()) {
               this.lootSession = new ChestStealerModule.LootSession(container, slots);

               while (!this.queue.isEmpty() && mc.field_71439_g.field_71070_bA == container) {
                  this.takeSlot(container, this.queue.remove(0));
               }

               this.lootSession.finished = true;
               this.lootSession.completed = this.queue.isEmpty();
               this.lootSession.endedAt = now;
            }

            this.queue.clear();
            if (mc.field_71439_g.field_71070_bA == container
               && (autoClose.isToggled() || this.lootSession != null && this.lootSession.replacedScreen && WatermarkModule.chestStealerEnabled())) {
               mc.field_71439_g.func_71053_j();
            }
         }
      }
   }

   private static long jitter() {
      double min = Math.min(minDelay.getInput(), maxDelay.getInput());
      double max = Math.max(minDelay.getInput(), maxDelay.getInput());
      double value = min >= max ? min : min + (max - min) * MathUtils.RANDOM.nextDouble();
      return Math.max(0L, Math.round(value));
   }

   private static boolean inLobby() {
      return Hypixel.state == Hypixel.State.LOBBY || Hypixel.skywars(1);
   }

   private static boolean blockedChest(ContainerChest container) {
      String name = container.func_85151_d().func_70005_c_();
      if (name != null && !name.isEmpty()) {
         String lower = name.toLowerCase();

         for (String blocked : BLOCKED_CHESTS) {
            if (lower.contains(blocked)) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public static List<Integer> slotsToSteal(IInventory chest, IInventory inventory) {
      List<Integer> slots = new ArrayList<>();
      boolean all = instant != null && instant.isToggled();

      for (int i = 0; i < chest.func_70302_i_(); i++) {
         ItemStack stack = chest.func_70301_a(i);
         if (stack != null
            && stack.func_77973_b() != null
            && (all || !ignoreTrash.isToggled() || !isTrash(stack, chest, inventory))
            && (all || wantedCategory(stack) || !ignoreTrash.isToggled())) {
            slots.add(i);
         }
      }

      return slots;
   }

   private static boolean wantedCategory(ItemStack stack) {
      Item item = stack.func_77973_b();
      if (armor.isToggled() && item instanceof ItemArmor) {
         return true;
      }

      if (blocks.isToggled() && item instanceof ItemBlock && BlockUtils.isPlaceable(((ItemBlock)item).func_179223_d())) {
         return true;
      }

      if (!bow.isToggled() || !(item instanceof ItemBow) && item != Items.field_151032_g) {
         if (food.isToggled() && item instanceof ItemFood) {
            return true;
         } else if (potions.isToggled() && item instanceof ItemPotion) {
            return true;
         } else if (!projectiles.isToggled()
            || !(item instanceof ItemEnderPearl) && !(item instanceof ItemEgg) && !(item instanceof ItemSnowball) && !(item instanceof ItemFishingRod)) {
            return sword.isToggled() && item instanceof ItemSword
               ? true
               : tools.isToggled() && (item instanceof ItemPickaxe || item instanceof ItemAxe || item instanceof ItemSpade);
         } else {
            return true;
         }
      } else {
         return true;
      }
   }

   private static boolean isTrash(ItemStack stack, IInventory chest, IInventory inventory) {
      Item item = stack.func_77973_b();
      if (item instanceof ItemArmor) {
         int type = ((ItemArmor)item).field_77881_a;
         double value = ItemUtils.armorValue(stack);
         return value <= bestArmor(type, inventory) || value < bestArmor(type, chest);
      } else if (item instanceof ItemSword) {
         double value = ItemUtils.attackDamage(stack);
         return value <= bestSword(inventory) || value < bestSword(chest);
      } else if (item instanceof ItemBow) {
         double value = ItemUtils.bowEnchantLevels(stack);
         return value <= bestBow(inventory) || value < bestBow(chest);
      } else if (item instanceof ItemFood) {
         return item != Items.field_151153_ao && count(inventory, Items.field_151153_ao) > 0;
      } else if (item instanceof ItemPickaxe || item instanceof ItemAxe || item instanceof ItemSpade) {
         double value = toolEfficiency(stack);
         return value <= bestTool(stack, inventory) || value < bestTool(stack, chest);
      } else {
         return item instanceof ItemFishingRod ? count(inventory, Items.field_151112_aM) > 0 : false;
      }
   }

   private static double toolEfficiency(ItemStack stack) {
      return stack != null && ItemUtils.hasDurability(stack, 0.3) ? stack.func_77973_b().func_150893_a(stack, Blocks.field_150348_b) : 0.0;
   }

   private static double bestArmor(int armorType, IInventory inventory) {
      double best = -1.0;

      for (int i = 0; i < inventory.func_70302_i_(); i++) {
         best = Math.max(best, armorValue(armorType, inventory.func_70301_a(i)));
      }

      if (inventory instanceof InventoryPlayer) {
         InventoryPlayer player = (InventoryPlayer)inventory;

         for (int i = 0; i < player.field_70460_b.length; i++) {
            best = Math.max(best, armorValue(armorType, player.field_70460_b[i]));
         }
      }

      return best;
   }

   private static double armorValue(int armorType, ItemStack stack) {
      if (stack == null || !(stack.func_77973_b() instanceof ItemArmor)) {
         return -1.0;
      } else {
         return ((ItemArmor)stack.func_77973_b()).field_77881_a != armorType ? -1.0 : ItemUtils.armorValue(stack);
      }
   }

   private static double bestSword(IInventory inventory) {
      double best = -1.0;

      for (int i = 0; i < inventory.func_70302_i_(); i++) {
         ItemStack stack = inventory.func_70301_a(i);
         if (stack != null && stack.func_77973_b() instanceof ItemSword) {
            best = Math.max(best, ItemUtils.attackDamage(stack));
         }
      }

      return best;
   }

   private static double bestBow(IInventory inventory) {
      double best = -1.0;

      for (int i = 0; i < inventory.func_70302_i_(); i++) {
         ItemStack stack = inventory.func_70301_a(i);
         if (stack != null && stack.func_77973_b() instanceof ItemBow) {
            best = Math.max(best, ItemUtils.bowEnchantLevels(stack));
         }
      }

      return best;
   }

   private static double bestTool(ItemStack like, IInventory inventory) {
      double best = -1.0;

      for (int i = 0; i < inventory.func_70302_i_(); i++) {
         ItemStack stack = inventory.func_70301_a(i);
         if (stack != null && stack.func_77973_b().getClass() == like.func_77973_b().getClass()) {
            best = Math.max(best, toolEfficiency(stack));
         }
      }

      return best;
   }

   private static int count(IInventory inventory, Item item) {
      int total = 0;

      for (int i = 0; i < inventory.func_70302_i_(); i++) {
         ItemStack stack = inventory.func_70301_a(i);
         if (stack != null && stack.func_77973_b() == item) {
            total++;
         }
      }

      return total;
   }

   public static final class LootSession {
      public final ContainerChest container;
      public final int total;
      public final List<ChestStealerModule.LootTransfer> transfers = new ArrayList<>();
      public int processed;
      public int nextSlot;
      public boolean finished;
      public boolean completed;
      public boolean replacedScreen;
      public long endedAt;

      private LootSession(ContainerChest container, List<Integer> slots) {
         this.container = container;
         this.total = slots.size();
         this.nextSlot = slots.get(0);
      }
   }

   public static final class LootTransfer {
      public final int slot;
      public final ItemStack stack;
      public final long time = System.currentTimeMillis();

      private LootTransfer(int slot, ItemStack stack) {
         this.slot = slot;
         this.stack = stack;
      }
   }
}
