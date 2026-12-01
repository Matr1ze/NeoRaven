package xyz.daikirai.via.modern;

import xyz.daikirai.mixin.via.client.MixinLayerArmorBaseVia;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.vecmath.Matrix4f;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.model.IFlexibleBakedModel;
import net.minecraftforge.client.model.IPerspectiveAwareModel;
import org.apache.commons.lang3.tuple.Pair;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Uses actual native stacks, baked model contracts and Forge render instructions; no GL or sockets. */
public final class ViaArmorTrimsCheck {
    private static int assertions;
    private static final String[] PATTERNS = {"bolt","coast","dune","eye","flow","host","raiser","rib","sentry","shaper","silence","snout","spire","tide","vex","ward","wayfinder","wild"};
    private static final String[] MATERIALS = {"amethyst","copper","diamond","emerald","gold","iron","lapis","netherite","quartz","redstone","resin"};

    public static void main(String[] args) throws Exception {
        Path root = Paths.get(args[0]);
        Field registered = Bootstrap.class.getDeclaredField("alreadyRegistered");
        registered.setAccessible(true); registered.setBoolean(null, true);
        net.minecraft.block.Block.registerBlocks(); Item.registerItems();
        Item[] proxies = {Items.diamond_helmet, Items.diamond_chestplate, Items.diamond_leggings, Items.diamond_boots};
        for (int i = 0; i < proxies.length; i++) {
            for (String pattern : PATTERNS) for (String material : MATERIALS) {
                for (boolean netherite : new boolean[]{false, true}) {
                    ItemStack stack = stack(proxies[i], pattern, material, netherite, i);
                    NBTTagCompound before = (NBTTagCompound) stack.getTagCompound().copy();
                    int layer = i == 2 ? 2 : 1;
                    String palette = material + ((netherite ? material.equals("netherite") : material.equals("diamond")) ? "_darker" : "");
                    ResourceLocation texture = ViaArmorTrims.texture(stack, layer);
                    require(texture != null && texture.getResourcePath().endsWith("/" + pattern + "_" + palette + ".png"), "Pattern/material/source palette " + pattern + "/" + material);
                    Path path = root.resolve("src/main/resources/assets/minecraft/" + texture.getResourcePath());
                    require(Files.isRegularFile(path), "Every selectable worn texture is bundled");
                    require(ViaArmorTrims.texture(stack, layer == 1 ? 2 : 1) == null, "Wrong UV layer is rejected");
                    require(ViaArmorTrimItemModels.overlayLocation(stack).getResourcePath().equals("armor_trim/" + ViaArmorTrims.piece(stack) + "_" + palette), "Icon uses same material shade");
                    stack.setItemDamage(27);
                    require(texture.equals(ViaArmorTrims.texture(stack, layer)), "Durability does not remove decoration");
                    require(before.equals(stack.getTagCompound()), "Selectors never mutate source wire NBT");
                }
            }
        }
        ItemStack inline = stack(Items.diamond_chestplate, "sentry", "redstone", false, 1);
        NBTTagCompound trim = inline.getTagCompound().getCompoundTag("Trim");
        NBTTagCompound pattern = new NBTTagCompound(); pattern.setString("assetId", "minecraft:sentry");
        NBTTagCompound material = new NBTTagCompound(); material.setString("asset_name", "redstone");
        trim.setTag("pattern", pattern); trim.setTag("material", material);
        require(ViaArmorTrims.texture(inline,1).getResourcePath().endsWith("sentry_redstone.png"), "Actual Via 26.3 inline registry NBT assetId/asset_name");
        pattern.removeTag("assetId"); pattern.setString("asset_id", "minecraft:flow");
        material.removeTag("asset_name"); material.setString("palette_id", "minecraft:trim/resin");
        require(ViaArmorTrims.texture(inline,1).getResourcePath().endsWith("flow_resin.png"), "Data-pack inline asset_id/palette_id");
        ItemStack nativeIron = stack(Items.iron_helmet,"eye","iron",false,0);
        require(ViaArmorTrims.palette(nativeIron).equals("iron_darker"), "Same-material iron uses official darker palette");
        ItemStack gold = stack(Items.golden_boots,"eye","gold",false,3);
        require(ViaArmorTrims.palette(gold).equals("gold_darker"), "Same-material gold uses official darker palette");
        ItemStack leather = stack(Items.leather_chestplate,"eye","gold",false,1);
        Items.leather_chestplate.setColor(leather,0x3080A0);
        require(ViaArmorTrims.palette(leather).equals("gold"), "Leather dye does not tint decoration");
        require(ViaArmorTrims.texture(new ItemStack(Items.diamond_helmet),1)==null, "Ordinary armor remains ordinary");
        require(ViaArmorTrims.texture(null,1)==null, "Null armor ignored");
        require(ViaArmorTrims.texture(stack(Items.diamond_sword,"eye","gold",false,0),1)==null, "Nonarmor NBT cannot select decoration");
        require(ViaArmorTrims.texture(stack(Items.diamond_helmet,"not_registered","gold",false,0),1)==null, "Unknown patterns ignored");
        require(ViaArmorTrims.texture(stack(Items.diamond_helmet,"eye","custom:gold",false,0),1)==null, "Custom namespace does not borrow vanilla texture");
        require(ViaArmorTrims.texture(stack(Items.diamond_helmet,"../eye","gold",false,0),1)==null, "Invalid resource path rejected");
        ItemStack empty=stack(Items.diamond_helmet,"eye","gold",false,0); empty.stackSize=0;
        require(ViaArmorTrims.texture(empty,1)==null, "Empty stacks ignored");
        require(ViaArmorTrimItemModels.locations().size()==64, "Only piece/material icon combinations need baking");
        for (ResourceLocation location : ViaArmorTrimItemModels.locations())
            require(Files.isRegularFile(root.resolve("src/main/resources/assets/boop/models/item/"+location.getResourcePath()+".json")), "Every preloaded icon model is bundled");
        NBTTagCompound backupTag = new NBTTagCompound(), backupTrim = new NBTTagCompound();
        backupTrim.setString("pattern", "host"); backupTrim.setString("material", "iron");
        backupTag.setTag("VB|Protocol1_20To1_19_4|Trim", backupTrim);
        ItemStack backup = new ItemStack(Items.diamond_chestplate); backup.setTagCompound(backupTag);
        require(ViaArmorTrims.texture(backup,1).getResourcePath().endsWith("host_iron.png"), "Via 1.20 extra pattern backup remains visible");
        compositeModels(); selectors(); hook();
        System.out.println("PASS ViaArmorTrimsCheck ("+assertions+" assertions; actual native stacks/baked quads/Forge model contract; no GL or sockets)");
    }

    private static ItemStack stack(Item item, String pattern, String material, boolean netherite, int slot) {
        ItemStack stack=new ItemStack(item); NBTTagCompound tag=new NBTTagCompound(),trim=new NBTTagCompound();
        trim.setString("pattern",pattern.indexOf(':')>=0?pattern:"minecraft:"+pattern);
        trim.setString("material",material.indexOf(':')>=0?material:"minecraft:"+material);
        tag.setTag("Trim",trim); if(netherite)tag.setInteger("VB|Protocol1_16To1_15_2|id",642+slot);
        stack.setTagCompound(tag); return stack;
    }

    private static void compositeModels() {
        TestModel base=new TestModel(),overlay=new TestModel();
        IBakedModel result=ViaArmorTrimItemModels.combine(base,overlay);
        require(result.getGeneralQuads().size()==2,"Icon combines base plus decoration quads");
        require(result.getGeneralQuads().get(0)==base.quad,"Original dyed/resource-pack base quad kept exactly");
        require(result.getGeneralQuads().get(0).getTintIndex()==0,"Leather base tint index retained");
        require(result.getGeneralQuads().get(1).getTintIndex()==-1,"Decoration is not dyed by proxy item");
        require(overlay.quad.getTintIndex()==0,"Original baked overlay model is never mutated");
        require(result.getItemCameraTransforms()==base.getItemCameraTransforms(),"Base camera transforms retained");
        require(result.getFaceQuads(EnumFacing.NORTH).size()==2,"Face quad decorations also joined");
        FlexibleModel flexible=new FlexibleModel();
        IBakedModel f=ViaArmorTrimItemModels.combine(flexible,overlay);
        require(f instanceof IFlexibleBakedModel&&((IFlexibleBakedModel)f).getFormat()==DefaultVertexFormats.ITEM,"Forge vertex-format interface retained");
        PerspectiveModel perspective=new PerspectiveModel();
        IBakedModel p=ViaArmorTrimItemModels.combine(perspective,overlay);
        require(p instanceof IPerspectiveAwareModel,"Forge perspective interface retained");
        Pair<? extends IFlexibleBakedModel,Matrix4f> view=((IPerspectiveAwareModel)p).handlePerspective(ItemCameraTransforms.TransformType.GUI);
        require(view.getLeft()==p&&view.getRight()==perspective.matrix,"Native perspective matrix with same decorated model");
        perspective.alternate=flexible;
        view=((IPerspectiveAwareModel)p).handlePerspective(ItemCameraTransforms.TransformType.FIRST_PERSON);
        require(view.getLeft().getGeneralQuads().size()==2,"Alternate camera model keeps decoration");
        require(((IPerspectiveAwareModel)p).handlePerspective(ItemCameraTransforms.TransformType.FIRST_PERSON).getLeft()==view.getLeft(),"Alternate decorated views are cached");
    }

    private static void selectors() throws Exception {
        Class<?> unsafeType=Class.forName("sun.misc.Unsafe");
        Field unsafeField=unsafeType.getDeclaredField("theUnsafe");unsafeField.setAccessible(true);
        Manager manager=(Manager)unsafeType.getMethod("allocateInstance",Class.class).invoke(unsafeField.get(null),Manager.class);
        TestModel base=new TestModel(),overlay=new TestModel(),missing=new TestModel();
        manager.overlay=overlay;manager.missing=missing;
        ItemStack stack=stack(Items.diamond_chestplate,"sentry","redstone",false,1);
        IBakedModel selected=ViaModernItemModels.selectModel(stack,manager,base);
        require(selected!=base&&selected.getGeneralQuads().size()==2,"Actual global item selector appends trim to native diamond model");
        require(selected.getGeneralQuads().get(0)==base.quad,"Global selector preserves resource-pack base quad");
        require(ViaModernItemModels.selectModel(stack,manager,base)==selected,"Decorated baked models reused between frames");
        require(ViaModernItemModels.selectModel(new ItemStack(Items.diamond_chestplate),manager,base)==base,"Untrimmed ordinary armor left exact");
        manager.overlay=missing;
        require(ViaModernItemModels.selectModel(stack,manager,base)==base,"Missing trim model falls back without missing-texture replacement");
        manager.overlay=null;
        require(ViaModernItemModels.selectModel(stack,manager,base)==base,"Null trim model falls back");
        manager.overlay=overlay;manager.missing=new TestModel();
        require(ViaModernItemModels.selectModel(stack,manager,base)!=selected,"Resource reload invalidates composite cache");
        require(ViaModernItemModels.modernLocations().containsAll(ViaArmorTrimItemModels.locations()),"Actual model preload includes every trim overlay");
    }

    private static void hook() throws Exception {
        Method redirect=null;
        for(Method method:MixinLayerArmorBaseVia.class.getDeclaredMethods())if(method.getName().equals("boop$renderArmorTrim"))redirect=method;
        require(redirect!=null,"Armor decoration hook compiled");
        Redirect annotation=redirect.getAnnotation(Redirect.class);
        require(annotation!=null&&annotation.require()==1&&annotation.allow()==1&&annotation.at().ordinal()==1,"Single required final native model render selector");
        ClassNode owner=read("net/minecraft/client/renderer/entity/layers/LayerArmorBase.class");
        MethodNode layer=null;
        for(Object object:owner.methods)if(((MethodNode)object).name.equals("renderLayer"))layer=(MethodNode)object;
        require(layer!=null,"Actual Forge layer loaded");
        int renders=0; boolean sawGlint=false;
        for(AbstractInsnNode insn:layer.instructions.toArray())if(insn instanceof MethodInsnNode){
            MethodInsnNode call=(MethodInsnNode)insn;
            if(call.owner.equals("net/minecraft/client/model/ModelBase")&&call.name.equals("render")){require(!sawGlint,"Base/trim pass occurs before enchantment");renders++;}
            if(call.name.equals("renderGlint")){sawGlint=true; require(renders==2,"Final native render immediately precedes glint region");}
        }
        require(renders==2&&sawGlint,"Actual Forge render contains exactly two native model passes");
    }
    private static ClassNode read(String path)throws Exception{try(InputStream in=ViaArmorTrimsCheck.class.getClassLoader().getResourceAsStream(path)){ClassNode node=new ClassNode();new ClassReader(in).accept(node,0);return node;}}
    private static void require(boolean condition,String text){assertions++;if(!condition)throw new AssertionError(text);}
    private static class TestModel implements IBakedModel {
        final BakedQuad quad=new BakedQuad(new int[28],0,EnumFacing.NORTH);
        public List<BakedQuad>getFaceQuads(EnumFacing face){return face==EnumFacing.NORTH?Collections.singletonList(quad):Collections.<BakedQuad>emptyList();}
        public List<BakedQuad>getGeneralQuads(){return Collections.singletonList(quad);}
        public boolean isAmbientOcclusion(){return true;}public boolean isGui3d(){return false;}public boolean isBuiltInRenderer(){return false;}
        public TextureAtlasSprite getParticleTexture(){return null;}public ItemCameraTransforms getItemCameraTransforms(){return ItemCameraTransforms.DEFAULT;}
    }
    private static class FlexibleModel extends TestModel implements IFlexibleBakedModel {public VertexFormat getFormat(){return DefaultVertexFormats.ITEM;}}
    private static class PerspectiveModel extends FlexibleModel implements IPerspectiveAwareModel {
        final Matrix4f matrix=new Matrix4f();IFlexibleBakedModel alternate;
        public Pair<? extends IFlexibleBakedModel,Matrix4f>handlePerspective(ItemCameraTransforms.TransformType type){return Pair.of(alternate==null?this:alternate,matrix);}
    }
    public static class Manager extends ModelManager {
        IBakedModel overlay,missing;public Manager(){super(null);}
        public IBakedModel getModel(ModelResourceLocation location){return overlay;}
        public IBakedModel getMissingModel(){return missing;}
    }
}
