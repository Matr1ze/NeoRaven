package xyz.daikirai.via.modern;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.registry.GameRegistry;

public final class ViaModernBlocks {
   private static volatile Block soulSoil;

   private ViaModernBlocks() {
   }

   static synchronized void register() {
      if (soulSoil == null) {
         Block block = new ViaModernBlocks.SoulSoilBlock();
         GameRegistry.registerBlock(block, (Class)null, "soul_soil");
         soulSoil = block;
         MinecraftForge.EVENT_BUS.register(new ViaModernBlockVisuals());
         MinecraftForge.EVENT_BUS.register(new ViaModernTextureResolver());
      }
   }

   public static boolean isSoulSoil(Block block) {
      return block != null && block == soulSoil;
   }

   public static boolean isSoulSpeedBlock(Block block) {
      return block != null && (block == Blocks.field_150425_aM || isSoulSoil(block));
   }

   static int soulSoilStateId() {
      Block block = soulSoil;
      return block == null ? -1 : Block.field_176229_d.func_148747_b(block.func_176223_P());
   }

   private static final class SoulSoilBlock extends Block {
      private SoulSoilBlock() {
         super(Material.field_151595_p);
         this.func_149663_c("boop.soul_soil");
         this.func_149711_c(0.5F);
         this.func_149752_b(0.5F);
         this.func_149672_a(field_149776_m);
         this.setHarvestLevel("shovel", 0);
      }
   }
}
