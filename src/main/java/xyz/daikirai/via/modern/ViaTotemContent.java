package xyz.daikirai.via.modern;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.EntityFX;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;

/** Native local content used only by the modern totem activation animation. */
public final class ViaTotemContent {
    private static final TextureAtlasSprite[] SPRITES = new TextureAtlasSprite[8];
    private static Item item;
    private static ItemStack stack;

    private ViaTotemContent() { }

    static void register() {
        if (item != null) return;
        Item registered = new Item();
        registered.setUnlocalizedName("totem");
        registered.setCreativeTab(CreativeTabs.tabMisc);
        GameRegistry.registerItem(registered, "totem");
        ModelBakery.addVariantName(registered, "minecraft:totem");
        ModelLoader.setCustomModelResourceLocation(registered, 0, new ModelResourceLocation("minecraft:totem", "inventory"));
        item = registered;
        stack = new ItemStack(item);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new ViaTotemContent());
    }

    static ItemStack activationStack() {
        if (item == null) return null;
        if (stack == null || stack.getItem() != item || stack.stackSize <= 0) stack = new ItemStack(item);
        return stack;
    }

    @SubscribeEvent
    public void stitch(TextureStitchEvent.Pre event) {
        for (int i = 0; i < SPRITES.length; i++) {
            SPRITES[i] = event.map.registerSprite(new ResourceLocation("boop", "modern/particle/totem_" + i));
        }
    }

    static void spawn(World world, double x, double y, double z, double vx, double vy, double vz) {
        if (world != null) Minecraft.getMinecraft().effectRenderer.addEffect(new Particle(world, x, y, z, vx, vy, vz));
    }

    /** The source totem's eight shrinking frames share the native block atlas. */
    private static final class Particle extends EntityFX {
        Particle(World world, double x, double y, double z, double vx, double vy, double vz) {
            super(world, x, y, z, 0, 0, 0);
            motionX = vx;
            motionY = vy;
            motionZ = vz;
            particleScale *= 0.75F;
            particleMaxAge = 60 + rand.nextInt(12);
            particleGravity = 0.6F;
            if (rand.nextInt(4) == 0) setRBGColorF(0.6F + rand.nextFloat() * 0.2F,
                    0.6F + rand.nextFloat() * 0.3F, rand.nextFloat() * 0.2F);
            else setRBGColorF(0.1F + rand.nextFloat() * 0.2F,
                    0.4F + rand.nextFloat() * 0.3F, rand.nextFloat() * 0.2F);
            frame(7);
        }

        @Override public int getFXLayer() { return 1; }

        private void frame(int frame) {
            TextureAtlasSprite sprite = SPRITES[Math.max(0, Math.min(7, frame))];
            if (sprite != null) setParticleIcon(sprite);
        }

        @Override public void onUpdate() {
            prevPosX = posX;
            prevPosY = posY;
            prevPosZ = posZ;
            if (particleAge++ >= particleMaxAge) setDead();
            frame(7 - particleAge * 8 / particleMaxAge);
            moveEntity(motionX, motionY, motionZ);
            motionY -= 0.04D * particleGravity;
            moveEntity(motionX, motionY, motionZ);
            motionX *= 0.6D;
            motionY *= 0.6D;
            motionZ *= 0.6D;
            if (onGround) { motionX *= 0.7D; motionZ *= 0.7D; }
        }
    }
}
