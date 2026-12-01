package xyz.daikirai.via.modern;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemBlock;
import net.minecraftforge.fml.common.registry.GameRegistry;

/** Native client objects; Via's item mappings and the server's registry are unchanged. */
public final class ViaModernBlocks {
    private static volatile Block soulSoil;

    private ViaModernBlocks() { }

    static synchronized void register() {
        if (soulSoil != null) return;
        Block block = new SoulSoilBlock();
        // No local item is needed: inventory stacks retain ViaBackwards' reversible identity.
        GameRegistry.registerBlock(block, (Class<? extends ItemBlock>) null, "soul_soil");
        soulSoil = block;
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new ViaModernBlockVisuals());
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new ViaModernTextureResolver());
    }

    public static boolean isSoulSoil(Block block) {
        return block != null && block == soulSoil;
    }

    public static boolean isSoulSpeedBlock(Block block) {
        return block != null && (block == Blocks.soul_sand || isSoulSoil(block));
    }

    /** The native network/chunk state ID, not Block.getStateId's particle-effect encoding. */
    static int soulSoilStateId() {
        Block block = soulSoil;
        return block == null ? -1 : Block.BLOCK_STATE_IDS.get(block.getDefaultState());
    }

    private static final class SoulSoilBlock extends Block {
        private SoulSoilBlock() {
            super(Material.sand);
            setUnlocalizedName("boop.soul_soil");
            setHardness(0.5F);
            setResistance(0.5F);
            setStepSound(soundTypeSand);
            setHarvestLevel("shovel", 0);
        }
    }
}
