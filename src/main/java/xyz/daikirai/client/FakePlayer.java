package xyz.daikirai.client;

import com.mojang.authlib.GameProfile;
import java.lang.ref.WeakReference;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.BlockPos;
import net.minecraft.util.DamageSource;
import net.minecraft.util.ResourceLocation;
import xyz.daikirai.module.render.VictoryEffectModule;

public final class FakePlayer extends EntityOtherPlayerMP {
   private static WeakReference<FakePlayer> active = new WeakReference<>(null);
   private final boolean damageable;
   private final ResourceLocation skin;
   private final String skinType;

   private FakePlayer(WorldClient world, EntityPlayerSP player, boolean damageable) {
      super(world, new GameProfile(UUID.randomUUID(), "FakePlayer"));
      this.damageable = damageable;
      this.skin = player.func_110306_p();
      this.skinType = player.func_175154_l();
      this.func_70606_j(20.0F);
   }

   public static int clear() {
      WorldClient world = Minecraft.func_71410_x().field_71441_e;
      if (world == null) {
         return 0;
      }

      int removed = 0;
      Set<EntityPlayer> targets = new HashSet<>(world.field_73010_i);
      FakePlayer previous = active.get();
      if (previous != null && previous.field_70170_p == world) {
         targets.add(previous);
      }

      for (EntityPlayer player : targets) {
         if (player instanceof FakePlayer && world.func_73045_a(player.func_145782_y()) == player) {
            world.func_73028_b(player.func_145782_y());
            removed++;
         }
      }

      active.clear();
      return removed;
   }

   public static boolean spawn(boolean damageable) {
      Minecraft mc = Minecraft.func_71410_x();
      WorldClient world = mc.field_71441_e;
      EntityPlayerSP player = mc.field_71439_g;
      if (world != null && player != null) {
         clear();
         FakePlayer target = new FakePlayer(world, player, damageable);
         float yaw = player.field_70177_z + 180.0F;
         double angle = Math.toRadians(player.field_70177_z);
         target.func_70080_a(player.field_70165_t - 2.0 * Math.sin(angle), player.field_70163_u, player.field_70161_v + 2.0 * Math.cos(angle), yaw, 0.0F);
         if (!world.func_175667_e(new BlockPos(target)) || !world.func_72945_a(target, target.func_174813_aQ()).isEmpty()) {
            target.func_70080_a(player.field_70165_t, player.field_70163_u, player.field_70161_v, yaw, 0.0F);
         }

         target.field_70759_as = target.field_70758_at = yaw;
         target.field_70761_aq = target.field_70760_ar = yaw;
         int id = -target.func_145782_y();

         while (world.func_73045_a(id) != null) {
            id--;
         }

         world.func_73027_a(id, target);
         active = new WeakReference<>(target);
         return true;
      } else {
         return false;
      }
   }

   public ResourceLocation func_110306_p() {
      return this.skin;
   }

   public String func_175154_l() {
      return this.skinType;
   }

   public boolean func_70097_a(DamageSource source, float amount) {
      EntityPlayerSP player = Minecraft.func_71410_x().field_71439_g;
      if (this.func_70089_S() && amount > 0.0F && player != null && source.func_76346_g() == player && this.field_70172_ad <= this.field_70771_an / 2) {
         this.field_70172_ad = this.field_70771_an;
         this.field_70737_aN = this.field_70738_aO = 10;
         VictoryEffectModule debug = VictoryEffectModule.debugInstance();
         if (this.damageable || debug != null) {
            this.func_70606_j(this.func_110143_aJ() - amount);
            if (this.func_110143_aJ() <= 0.0F && debug != null) {
               debug.onPracticeKill(this);
            }
         }

         return true;
      } else {
         return false;
      }
   }

   protected void func_70609_aI() {
      super.func_70609_aI();
      if (this.field_70128_L && this.field_70170_p.func_73045_a(this.func_145782_y()) == this) {
         ((WorldClient)this.field_70170_p).func_73028_b(this.func_145782_y());
      }
   }
}
