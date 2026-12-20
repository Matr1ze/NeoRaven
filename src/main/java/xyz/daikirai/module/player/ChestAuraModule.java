package xyz.daikirai.module.player;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.block.BlockChest;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import net.minecraft.world.World;
import net.minecraftforge.event.world.WorldEvent.Unload;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.BlockUtils;
import xyz.daikirai.util.PacketQueue;
import xyz.daikirai.util.PacketUtils;
import xyz.daikirai.util.RotationManager;
import xyz.daikirai.util.RotationSource;
import xyz.daikirai.util.RotationUtils;

public final class ChestAuraModule extends Module {
   public static ChestAuraModule instance;
   private static final double SERVER_BLOCK_REACH = 8.0;
   private static final long PENDING_TIMEOUT_MS = 400L;
   private static final long SELECT_DELAY_MS = 50L;
   private SliderSetting range;
   private SliderSetting playerRange;
   private SliderSetting moveFix;
   private ButtonSetting throughWalls;
   private ButtonSetting rotation;
   private final Set<BlockPos> opened = new HashSet<>();
   private World world;
   private EntityPlayerSP owner;
   private BlockPos target;
   private BlockPos pending;
   private EnumFacing face;
   private Vec3 hit;
   private ContainerChest lastContainer;
   private long selectedAt;
   private long pendingAt;
   private long closedAt;

   public ChestAuraModule(int key) {
      super("ChestAura", Category.player, key);
      instance = this;
   }

   @Override
   public void link() {
      this.range = (SliderSetting)ModuleManager.setting(this, "Range");
      this.playerRange = (SliderSetting)ModuleManager.setting(this, "Player check range");
      this.moveFix = (SliderSetting)ModuleManager.setting(this, "Move-fix");
      this.throughWalls = (ButtonSetting)ModuleManager.setting(this, "Through walls");
      this.rotation = (ButtonSetting)ModuleManager.setting(this, "Rotation");
   }

   private void clearTarget() {
      this.target = null;
      this.face = null;
      this.hit = null;
      this.selectedAt = 0L;
   }

   private void clearPending() {
      this.clearTarget();
      this.pending = null;
      this.pendingAt = 0L;
      this.lastContainer = null;
   }

   private void sync() {
      if (this.world != mc.field_71441_e || this.owner != mc.field_71439_g) {
         this.world = mc.field_71441_e;
         this.owner = mc.field_71439_g;
         this.opened.clear();
         this.clearPending();
         this.closedAt = System.currentTimeMillis();
      }
   }

   @Override
   public void onEnable() {
      this.sync();
      this.clearPending();
      this.closedAt = System.currentTimeMillis();
   }

   @Override
   public void onDisable() {
      this.clearPending();
   }

   @Override
   public String getInfo() {
      return this.range.getDisplay(false);
   }

   public int movementMode() {
      return (int)Math.round(this.moveFix.getInput());
   }

   @SubscribeEvent
   public void unload(Unload event) {
      if (event.world == this.world) {
         this.opened.clear();
         this.clearPending();
         this.world = null;
         this.owner = null;
      }
   }

   public static void interacted(BlockPos pos) {
      ChestAuraModule aura = instance;
      if (aura != null && aura.isEnabled() && pos != null && mc.field_71441_e != null) {
         if (!mc.func_152345_ab()) {
            World sentWorld = mc.field_71441_e;
            BlockPos copy = new BlockPos(pos);
            mc.func_152344_a(() -> {
               if (mc.field_71441_e == sentWorld) {
                  interacted(copy);
               }
            });
         } else {
            if (mc.field_71441_e.func_180495_p(pos).func_177230_c() instanceof BlockChest) {
               aura.sync();
               aura.pending = new BlockPos(pos);
               aura.pendingAt = System.currentTimeMillis();
               aura.clearTarget();
            }
         }
      }
   }

   public static void contentsReceived(int id) {
      ChestAuraModule aura = instance;
      if (aura != null
         && aura.isEnabled()
         && mc.field_71439_g != null
         && mc.field_71439_g.field_71070_bA instanceof ContainerChest
         && mc.field_71439_g.field_71070_bA.field_75152_c == id) {
         aura.sync();
         aura.confirmOpen((ContainerChest)mc.field_71439_g.field_71070_bA);
      }
   }

   private void confirmOpen(ContainerChest container) {
      if (this.pending != null) {
         this.mark(this.pending);
      }

      this.pending = null;
      this.pendingAt = 0L;
      this.clearTarget();
      this.lastContainer = container;
   }

   private void mark(BlockPos pos) {
      Block block = this.world.func_180495_p(pos).func_177230_c();
      if (block instanceof BlockChest) {
         this.opened.add(new BlockPos(pos));

         for (EnumFacing side : EnumFacing.field_176754_o) {
            BlockPos adjacent = pos.func_177972_a(side);
            if (this.world.func_180495_p(adjacent).func_177230_c() == block) {
               this.opened.add(adjacent);
            }
         }
      }
   }

   private double reach() {
      return Math.min(this.range.getInput(), 7.99);
   }

   private long pendingTimeout() {
      int ping = 0;
      if (mc.func_147114_u() != null && mc.field_71439_g != null) {
         NetworkPlayerInfo info = mc.func_147114_u().func_175102_a(mc.field_71439_g.func_110124_au());
         if (info != null) {
            ping = info.func_178853_c();
         }
      }

      return Math.max(400L, Math.min(1500L, 2L * ping + 200L));
   }

   private boolean markedEmpty(BlockPos pos) {
      AxisAlignedBB box = new AxisAlignedBB(
         pos.func_177958_n() - 1,
         pos.func_177956_o() + 0.8,
         pos.func_177952_p() - 1,
         pos.func_177958_n() + 2,
         pos.func_177956_o() + 1.5,
         pos.func_177952_p() + 2
      );

      for (EntityArmorStand stand : this.world.func_72872_a(EntityArmorStand.class, box)) {
         if (stand.func_145818_k_()) {
            String name = stand.func_145748_c_().func_150260_c().toLowerCase(Locale.ROOT);
            if (name.contains("empty") || name.contains(":")) {
               return true;
            }
         }
      }

      return false;
   }

   private boolean playersNear() {
      double distance = this.playerRange.getInput();
      if (distance <= 0.0) {
         return false;
      }

      for (EntityPlayer player : this.world.field_73010_i) {
         if (player != mc.field_71439_g
            && !player.field_70128_L
            && player.func_70089_S()
            && !player.func_175149_v()
            && mc.field_71439_g.func_70068_e(player) <= distance * distance) {
            return true;
         }
      }

      return false;
   }

   private boolean usable(BlockPos pos) {
      if (pos != null && !this.opened.contains(pos) && !(mc.field_71439_g.func_174831_c(pos) > this.reach() * this.reach())) {
         Block block = this.world.func_180495_p(pos).func_177230_c();
         if (block instanceof BlockChest && ((BlockChest)block).func_180676_d(this.world, pos) != null && !this.markedEmpty(pos)) {
            TileEntity tile = this.world.func_175625_s(pos);
            if (tile instanceof TileEntityChest && ((TileEntityChest)tile).field_145987_o <= 0) {
               Vec3 eyes = mc.field_71439_g.func_174824_e(1.0F);
               Vec3 center = new Vec3(pos.func_177958_n() + 0.5, pos.func_177956_o() + 0.5, pos.func_177952_p() + 0.5);
               MovingObjectPosition trace = this.world.func_147447_a(eyes, center, false, true, false);
               return trace != null && trace.field_72313_a == MovingObjectType.BLOCK && pos.equals(trace.func_178782_a())
                  ? true
                  : this.throughWalls.isToggled();
            } else {
               return false;
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private void aim(BlockPos pos) {
      Vec3 eyes = mc.field_71439_g.func_174824_e(1.0F);
      Vec3 center = new Vec3(pos.func_177958_n() + 0.5, pos.func_177956_o() + 0.5, pos.func_177952_p() + 0.5);
      MovingObjectPosition trace = this.world.func_147447_a(eyes, center, false, true, false);
      if (trace != null && pos.equals(trace.func_178782_a())) {
         this.face = trace.field_178784_b;
         this.hit = trace.field_72307_f;
      } else {
         this.face = EnumFacing.func_176737_a(
            (float)(eyes.field_72450_a - center.field_72450_a),
            (float)(eyes.field_72448_b - center.field_72448_b),
            (float)(eyes.field_72449_c - center.field_72449_c)
         );
         this.hit = BlockUtils.hitVec(pos, this.face);
      }
   }

   @Override
   public void onPreUpdate() {
      this.sync();
      if (this.world != null && this.owner != null && !this.owner.field_70128_L && this.owner.func_70089_S() && !this.owner.func_175149_v()) {
         long now = System.currentTimeMillis();
         if (this.owner.field_71070_bA instanceof ContainerChest) {
            this.confirmOpen((ContainerChest)this.owner.field_71070_bA);
         } else {
            if (this.lastContainer != null) {
               this.lastContainer = null;
               this.closedAt = now;
            }

            if (this.pending != null) {
               if (now - this.pendingAt > this.pendingTimeout()) {
                  this.pending = null;
                  this.pendingAt = 0L;
               }

               this.clearTarget();
            } else if (mc.field_71462_r == null
               && !PacketQueue.active
               && PacketUtils.noInteraction()
               && !this.owner.func_71039_bw()
               && !this.playersNear()
               && now - this.closedAt > 100L) {
               BlockPos nearest = null;
               double best = Double.MAX_VALUE;

               for (TileEntity tile : this.world.field_147482_g) {
                  if (tile instanceof TileEntityChest) {
                     BlockPos pos = tile.func_174877_v();
                     if (!this.opened.contains(pos)) {
                        if (((TileEntityChest)tile).field_145987_o <= 0 && !this.markedEmpty(pos)) {
                           if (!(this.owner.func_174831_c(pos) > this.reach() * this.reach()) && this.usable(pos)) {
                              double distance = this.owner.func_174831_c(pos);
                              if (distance < best) {
                                 best = distance;
                                 nearest = pos;
                              }
                           }
                        } else {
                           this.mark(pos);
                        }
                     }
                  }
               }

               if (nearest == null) {
                  this.clearTarget();
               } else {
                  if (!nearest.equals(this.target)) {
                     this.target = new BlockPos(nearest);
                     this.selectedAt = now;
                  }

                  this.aim(this.target);
               }
            } else {
               this.clearTarget();
            }
         }
      } else {
         this.clearPending();
      }
   }

   @Override
   public float[] getRotations(float yaw, float pitch) {
      return this.isEnabled() && this.rotation.isToggled() && this.target != null && this.pending == null && mc.field_71462_r == null
         ? RotationUtils.toBlockFixed(this.target, this.face, yaw, pitch)
         : null;
   }

   @Override
   public void onPostMotion() {
      if (this.target != null
         && mc.field_71441_e == this.world
         && this.owner == mc.field_71439_g
         && mc.field_71462_r == null
         && !PacketQueue.active
         && PacketUtils.noInteraction()
         && !this.owner.func_71039_bw()
         && !this.playersNear()
         && System.currentTimeMillis() - this.selectedAt >= 50L
         && this.usable(this.target)) {
         if (!RotationManager.rotating || RotationManager.source == RotationSource.CHESTAURA) {
            if (!this.rotation.isToggled() || RotationManager.rotating && RotationManager.source == RotationSource.CHESTAURA) {
               BlockPos opening = this.target;
               if (mc.field_71442_b.func_178890_a(this.owner, mc.field_71441_e, this.owner.func_70694_bm(), opening, this.face, this.hit)) {
                  this.pending = opening;
                  this.pendingAt = System.currentTimeMillis();
                  this.clearTarget();
                  this.owner.func_71038_i();
               } else {
                  this.clearTarget();
               }
            }
         }
      }
   }
}
