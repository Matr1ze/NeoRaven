package xyz.daikirai.via.modern;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.EntityFX;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.client.event.TextureStitchEvent.Pre;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;

public final class ViaTotemContent {
   private static final TextureAtlasSprite[] SPRITES = new TextureAtlasSprite[8];
   private static Item item;
   private static ItemStack stack;

   private ViaTotemContent() {
   }

   static void register() {
      if (item == null) {
         Item registered = new Item();
         registered.func_77655_b("totem");
         registered.func_77637_a(CreativeTabs.field_78026_f);
         GameRegistry.registerItem(registered, "totem");
         ModelBakery.addVariantName(registered, new String[]{"minecraft:totem"});
         ModelLoader.setCustomModelResourceLocation(registered, 0, new ModelResourceLocation("minecraft:totem", "inventory"));
         item = registered;
         stack = new ItemStack(item);
         MinecraftForge.EVENT_BUS.register(new ViaTotemContent());
      }
   }

   static ItemStack activationStack() {
      if (item == null) {
         return null;
      }

      if (stack == null || stack.func_77973_b() != item || stack.field_77994_a <= 0) {
         stack = new ItemStack(item);
      }

      return stack;
   }

   @SubscribeEvent
   public void stitch(Pre event) {
      for (int i = 0; i < SPRITES.length; i++) {
         SPRITES[i] = event.map.func_174942_a(new ResourceLocation("boop", "modern/particle/totem_" + i));
      }
   }

   static void spawn(World world, double x, double y, double z, double vx, double vy, double vz) {
      if (world != null) {
         Minecraft.func_71410_x().field_71452_i.func_78873_a(new ViaTotemContent.Particle(world, x, y, z, vx, vy, vz));
      }
   }

   private static final class Particle extends EntityFX {
      Particle(World world, double x, double y, double z, double vx, double vy, double vz) {
         super(world, x, y, z, 0.0, 0.0, 0.0);
         this.field_70159_w = vx;
         this.field_70181_x = vy;
         this.field_70179_y = vz;
         this.field_70544_f *= 0.75F;
         this.field_70547_e = 60 + this.field_70146_Z.nextInt(12);
         this.field_70545_g = 0.6F;
         if (this.field_70146_Z.nextInt(4) == 0) {
            this.func_70538_b(0.6F + this.field_70146_Z.nextFloat() * 0.2F, 0.6F + this.field_70146_Z.nextFloat() * 0.3F, this.field_70146_Z.nextFloat() * 0.2F);
         } else {
            this.func_70538_b(0.1F + this.field_70146_Z.nextFloat() * 0.2F, 0.4F + this.field_70146_Z.nextFloat() * 0.3F, this.field_70146_Z.nextFloat() * 0.2F);
         }

         this.frame(7);
      }

      public int func_70537_b() {
         return 1;
      }

      private void frame(int frame) {
         TextureAtlasSprite sprite = ViaTotemContent.SPRITES[Math.max(0, Math.min(7, frame))];
         if (sprite != null) {
            this.func_180435_a(sprite);
         }
      }

      public void func_70071_h_() {
         this.field_70169_q = this.field_70165_t;
         this.field_70167_r = this.field_70163_u;
         this.field_70166_s = this.field_70161_v;
         if (this.field_70546_d++ >= this.field_70547_e) {
            this.func_70106_y();
         }

         this.frame(7 - this.field_70546_d * 8 / this.field_70547_e);
         this.func_70091_d(this.field_70159_w, this.field_70181_x, this.field_70179_y);
         this.field_70181_x = this.field_70181_x - 0.04 * this.field_70545_g;
         this.func_70091_d(this.field_70159_w, this.field_70181_x, this.field_70179_y);
         this.field_70159_w *= 0.6;
         this.field_70181_x *= 0.6;
         this.field_70179_y *= 0.6;
         if (this.field_70122_E) {
            this.field_70159_w *= 0.7;
            this.field_70179_y *= 0.7;
         }
      }
   }
}
