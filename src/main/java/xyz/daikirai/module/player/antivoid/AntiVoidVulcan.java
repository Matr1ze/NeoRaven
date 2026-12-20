package xyz.daikirai.module.player.antivoid;

import java.util.List;
import net.minecraft.block.BlockAir;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.player.AntiVoidModule;
import xyz.daikirai.util.MoveUtils;
import xyz.daikirai.util.PlayerUtils;

public final class AntiVoidVulcan extends AntiVoidMode {
   private static AntiVoidVulcan instance;
   private boolean voidFalling;
   private boolean toggledSpeed;
   private WorldClient lastWorld;

   public AntiVoidVulcan(AntiVoidModule module) {
      super(module, 2.6, 0.0, 10.0, 0.1);
      instance = this;
   }

   @Override
   public void onPreUpdate() {
      if (this.mc.field_71439_g != null && this.mc.field_71441_e != null) {
         if (this.lastWorld != this.mc.field_71441_e) {
            this.lastWorld = this.mc.field_71441_e;
            this.reset();
         }

         if (ModuleManager.enabled("Fly") != null || ModuleManager.enabled("Long Jump") != null) {
            this.voidFalling = false;
         }

         if (this.mc.field_71439_g.field_70143_R > this.dist() && !this.groundBelow()) {
            this.voidFalling = true;
         }

         Module speed = ModuleManager.get("Speed");
         if (speed != null) {
            if (speed.isEnabled() && this.voidFalling) {
               this.toggledSpeed = true;
               speed.disable();
            }

            if (!this.voidFalling && !speed.isEnabled() && this.toggledSpeed) {
               speed.enable();
               this.toggledSpeed = false;
            }
         }
      } else {
         this.reset();
      }
   }

   @Override
   public void onPostPlayerInput() {
      if (this.voidFalling && this.mc.field_71439_g != null) {
         MoveUtils.strafe(0.1);
         if (this.mc.field_71439_g.field_70173_aa % 2 != 1 && PlayerUtils.getForward() == 0.0F) {
            MoveUtils.strafe(0.0);
            PlayerUtils.setForward(-1.0F);
         } else {
            PlayerUtils.setForward(1.0F);
         }

         this.mc.field_71439_g.field_71158_b.field_78901_c = false;
      }
   }

   @Override
   public void onReceive(Packet<?> packet) {
      if (packet instanceof S08PacketPlayerPosLook) {
         this.voidFalling = false;
      }
   }

   @Override
   public void onDisable() {
      this.reset();
   }

   private void reset() {
      this.voidFalling = false;
      if (this.toggledSpeed) {
         this.toggledSpeed = false;
         Module speed = ModuleManager.get("Speed");
         if (speed != null && !speed.isEnabled()) {
            speed.enable();
         }
      }
   }

   public static boolean mixinCollision(IBlockState state, BlockPos pos, AxisAlignedBB mask, List<AxisAlignedBB> list) {
      AntiVoidVulcan mode = instance;
      return mode == null ? false : mode.onBlock(state, pos, mask, list);
   }

   private boolean onBlock(IBlockState state, BlockPos pos, AxisAlignedBB mask, List<AxisAlignedBB> list) {
      if (this.module.isEnabled() && this.module.activeIndex() == 2 && this.mc.field_71439_g != null) {
         boolean air = state.func_177230_c() instanceof BlockAir;
         if (air) {
            if (this.voidFalling && !this.mc.field_71439_g.func_70093_af() && pos.func_177956_o() < this.mc.field_71439_g.field_70163_u) {
               AxisAlignedBB box = new AxisAlignedBB(-15.0, -1.0, -15.0, 15.0, 1.0, 15.0)
                  .func_72317_d(pos.func_177958_n(), pos.func_177956_o(), pos.func_177952_p());
               if (mask.func_72326_a(box)) {
                  list.add(box);
               }

               return true;
            } else {
               return false;
            }
         } else {
            if (this.voidFalling && !this.mc.field_71439_g.field_70123_F) {
               this.voidFalling = false;
            }

            return false;
         }
      } else {
         return false;
      }
   }
}
