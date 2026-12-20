package xyz.daikirai.module.minigames;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockPos;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.client.Chat;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.gui.BridgeInfoEditor;
import xyz.daikirai.gui.onyx.render.HudBlur;
import xyz.daikirai.gui.onyx.render.HudTransition;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.util.Strings;

public class BridgeInfoModule extends Module {
   public static final int COLOR = -16725816;
   public static int posX = 5;
   public static int posY = 70;
   public static ButtonSetting editPosition;
   private static final String ENEMY = "Enemy: ";
   private static final String DISTANCE = "Distance to goal: ";
   private static final String ENEMY_DISTANCE = "Enemy distance to goal: ";
   private static final String BLOCKS = "Blocks: ";
   private static final String DEFEND = "Defend!";
   private static final String JUMP = "Jump in to score!";
   private static final String START = "First player to score 5 goals wins";
   private static final String BRIDGE = "the brid";
   private static final String MODE = "mode";
   private static final String OPPONENT = "Opponent";
   private String enemy = "";
   private boolean awaitingOpponent;
   private BlockPos defendPos;
   private BlockPos scorePos;
   private double distance;
   private double enemyDistance;
   private int blocks;
   private final HudTransition infoTransition = new HudTransition();

   public BridgeInfoModule(int key) {
      super("Bridge Info", Category.minigames, key);
   }

   @Override
   public void link() {
      editPosition = (ButtonSetting)ModuleManager.setting(this, "Edit position");
   }

   @Override
   public void guiButtonToggled(ButtonSetting b) {
      if (b == editPosition) {
         Minecraft.func_71410_x().func_147108_a(new BridgeInfoEditor());
      }
   }

   private boolean inBridge() {
      if (Hypixel.onHypixel()) {
         for (String s : SumoFencesModule.scoreLines()) {
            String l = s.toLowerCase();
            if (l.contains("mode") && l.contains("the brid")) {
               return true;
            }
         }
      }

      return false;
   }

   public static void renderHud() {
      BridgeInfoModule module = (BridgeInfoModule)ModuleManager.get("Bridge Info");
      if (module != null) {
         module.infoTransition.render(module.isEnabled() && module.inBridge(), module::drawInfo);
      }
   }

   private void drawInfo() {
      String[] lines = new String[]{
         "Enemy: " + this.enemy, "Distance to goal: " + this.distance, "Enemy distance to goal: " + this.enemyDistance, "Blocks: " + this.blocks
      };
      if (HudBlur.texture() > 0) {
         int width = 0;

         for (String line : lines) {
            width = Math.max(width, mc.field_71466_p.func_78256_a(line));
         }

         UI.drawSoftHudBackdrop(posX - 4, posY - 3, width + 8, 33 + mc.field_71466_p.field_78288_b + 6, 5.0F, -15395555);
      }

      for (int i = 0; i < lines.length; i++) {
         mc.field_71466_p.func_175065_a(lines[i], posX, posY + i * 11, -16725816, true);
      }
   }

   @SubscribeEvent
   public void onChat(ClientChatReceivedEvent e) {
      if (e.type != 2 && Chat.inWorld()) {
         String s = Chat.strip(e.message.func_150260_c());
         if (!s.isEmpty()) {
            if (s.charAt(0) == ' ') {
               if (s.contains("First player to score 5 goals wins")) {
                  this.awaitingOpponent = true;
               } else if (this.awaitingOpponent && s.contains("Opponent:")) {
                  String name = s.split(":")[1].trim();
                  if (name.contains("[")) {
                     name = name.split("] ")[1];
                  }

                  this.enemy = name;
                  this.awaitingOpponent = false;
               }
            }
         }
      }
   }

   @SubscribeEvent
   public void onJoin(EntityJoinWorldEvent e) {
      if (e.entity == Minecraft.func_71410_x().field_71439_g) {
         this.reset();
      }
   }

   @Override
   public void onDisable() {
      this.reset();
   }

   @Override
   public void onUpdate() {
      Minecraft mc = Minecraft.func_71410_x();
      if (!this.enemy.isEmpty() && this.inBridge()) {
         EntityPlayer opponent = null;

         for (Entity entity : mc.field_71441_e.field_72996_f) {
            if (entity instanceof EntityPlayer) {
               if (entity.func_70005_c_().equals(this.enemy)) {
                  opponent = (EntityPlayer)entity;
               }
            } else if (entity instanceof EntityArmorStand) {
               if (entity.func_70005_c_().contains("Defend!")) {
                  this.defendPos = entity.func_180425_c();
               } else if (entity.func_70005_c_().contains("Jump in to score!")) {
                  this.scorePos = entity.func_180425_c();
               }
            }
         }

         if (this.defendPos != null && this.scorePos != null) {
            this.distance = Strings.round(
               mc.field_71439_g.func_70011_f(this.scorePos.func_177958_n(), this.scorePos.func_177956_o(), this.scorePos.func_177952_p()) - 1.4, 1
            );
            if (this.distance < 0.0) {
               this.distance = 0.0;
            }

            this.enemyDistance = opponent == null
               ? 0.0
               : Strings.round(opponent.func_70011_f(this.defendPos.func_177958_n(), this.defendPos.func_177956_o(), this.defendPos.func_177952_p()) - 1.4, 1);
            if (this.enemyDistance < 0.0) {
               this.enemyDistance = 0.0;
            }
         }

         int n = 0;

         for (int i = 0; i < 9; i++) {
            ItemStack s = mc.field_71439_g.field_71071_by.func_70301_a(i);
            if (s != null && s.func_77973_b() instanceof ItemBlock && ((ItemBlock)s.func_77973_b()).func_179223_d().equals(Blocks.field_150406_ce)) {
               n += s.field_77994_a;
            }
         }

         this.blocks = n;
      }
   }

   private void reset() {
      this.enemy = "";
      this.awaitingOpponent = false;
      this.defendPos = null;
      this.scorePos = null;
      this.distance = 0.0;
      this.enemyDistance = 0.0;
      this.blocks = 0;
   }
}
