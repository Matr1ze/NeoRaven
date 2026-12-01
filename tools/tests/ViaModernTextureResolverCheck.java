package xyz.daikirai.via.modern;

import java.awt.image.BufferedImage;
import java.io.*;
import java.lang.reflect.Field;
import java.nio.file.*;
import java.security.Permission;
import java.util.*;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.FileResourcePack;
import net.minecraft.client.resources.IResourcePack;
import net.minecraft.client.resources.data.IMetadataSection;
import net.minecraft.client.resources.data.IMetadataSerializer;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.model.ItemLayerModel;
import com.google.common.collect.ImmutableList;

/** Native active-pack lookup and atlas/item bakes without a game, OpenGL, or sockets. */
public final class ViaModernTextureResolverCheck {
    private static int assertions;
    public static void main(String[] args)throws Exception {
        System.setSecurityManager(new SecurityManager(){public void checkPermission(Permission p){}public void checkConnect(String h,int p){throw new SecurityException("No sockets");}public void checkListen(int p){throw new SecurityException("No sockets");}});
        MemoryPack empty=new MemoryPack("empty");
        List<IResourcePack> packs=Collections.<IResourcePack>singletonList(empty);
        for(String texture:new String[]{"blocks/stone","blocks/wool_colored_white","block/grass_block_top","netherite_pickaxe","crossbow_standby","blocks/cherry_planks","block/copper_grate"}) {
            ResourceLocation supplemental=modern(texture);
            equal(ViaModernTextureResolver.select(supplemental,packs),supplemental,"Missing user texture keeps supplemental art");
        }
        MemoryPack pack=new MemoryPack("legacy");
        for(String[] pair:new String[][]{
                {"blocks/stone","blocks/stone"},{"blocks/wool_colored_white","blocks/wool_colored_white"},
                {"block/white_wool","blocks/wool_colored_white"},{"block/light_gray_wool","blocks/wool_colored_silver"},
                {"blocks/grass_block_top","blocks/grass_top"},{"block/grass_block_side_overlay","blocks/grass_side_overlay"},
                {"block/oak_planks","blocks/planks_oak"},{"block/birch_log_top","blocks/log_birch_top"},
                {"block/red_bed_head_up","blocks/bed_head_top"},{"block/red_bed_foot_south","blocks/bed_feet_end"},
                {"block/stone_bricks","blocks/stonebrick"},{"netherite_pickaxe","items/netherite_pickaxe"},
                {"crossbow_standby","item/crossbow_standby"},
                {"totem_of_undying","items/totem"},
                {"totem_of_undying","item/totem_of_undying"}}) {
            pack.files.clear();pack.files.add("minecraft:textures/"+pair[1]+".png");
            equal(ViaModernTextureResolver.select(modern(pair[0]),Collections.<IResourcePack>singletonList(pack)),nativeTexture(pair[1]),"Equivalent pack texture is selected: "+pair[0]);
        }
        MemoryPack high=new MemoryPack("high"),low=new MemoryPack("low");
        low.files.add("minecraft:textures/blocks/stone.png");high.files.add("minecraft:textures/block/stone.png");
        equal(ViaModernTextureResolver.select(modern("blocks/stone"),Arrays.<IResourcePack>asList(high,low)),nativeTexture("block/stone"),"Higher modern-named pack beats lower legacy alias");
        high.files.clear();high.files.add("boop:textures/modern/blocks/stone.png");
        equal(ViaModernTextureResolver.select(modern("blocks/stone"),Arrays.<IResourcePack>asList(high,low)),modern("blocks/stone"),"Explicit supplemental override wins within the highest pack");
        equal(ViaModernTextureResolver.select(nativeTexture("blocks/stone"),Arrays.<IResourcePack>asList(high,low)),nativeTexture("blocks/stone"),"Native texture references are not rewritten");
        atlasAndItemBake();
        if(args.length==1)actualPack(Paths.get(args[0]));
        System.out.println("PASS ViaModernTextureResolverCheck ("+assertions+" assertions; native resource packs, item-layer bake, current pack samples; no GL or sockets)");
    }
    @SuppressWarnings("unchecked") private static void atlasAndItemBake()throws Exception {
        MemoryPack pack=new MemoryPack("item-override");pack.files.add("minecraft:textures/items/crossbow_standby.png");
        Field active=ViaModernTextureResolver.class.getDeclaredField("activePacks"),cache=ViaModernTextureResolver.class.getDeclaredField("SELECTED");active.setAccessible(true);cache.setAccessible(true);
        active.set(null,Collections.<IResourcePack>singletonList(pack));((Map<?,?>)cache.get(null)).clear();
        Atlas atlas=new Atlas();ResourceLocation supplemental=modern("crossbow_standby"),custom=nativeTexture("items/crossbow_standby");
        ViaModernTextureResolver.register(atlas,supplemental);
        require(atlas.registered.contains(supplemental.toString())&&atlas.registered.contains(custom.toString()),"Stitch registers fallback and chosen user sprite");
        require(ViaModernTextureResolver.sprite(atlas,supplemental)==atlas.sprites.get(custom.toString()),"World sprite lookup uses active user atlas entry");
        ItemLayerModel raw=new ItemLayerModel(ImmutableList.of(supplemental));
        IBakedModel baked=raw.bake(raw.getDefaultState(),DefaultVertexFormats.ITEM,location->ViaModernTextureResolver.sprite(atlas,location));
        require(baked!=null&&!baked.getGeneralQuads().isEmpty(),"Actual native item-layer bake has geometry");
        for(BakedQuad quad:baked.getGeneralQuads())require(quad.getVertexData().length>=28,"GUI and held share native geometry made by the selected texture callback");
        atlas.sprites.remove(custom.toString());
        require(ViaModernTextureResolver.sprite(atlas,supplemental)==atlas.sprites.get(supplemental.toString()),"Absent stitched override falls back to supplemental sprite");
        Set<String> locations=new HashSet<String>();for(ModelResourceLocation model:ViaModernItemModels.modernLocations())locations.add(model.toString());
        require(locations.contains("boop:modern/crossbow#inventory")&&locations.contains("boop:modern/crossbow_firework#inventory"),"Static and drawing crossbow variants share reload texture selection");
        require(locations.size()>300,"All catalog variants participate in the item bake hook");
        active.set(null,Collections.emptyList());((Map<?,?>)cache.get(null)).clear();
    }
    private static void actualPack(Path file)throws Exception {
        FileResourcePack pack=new FileResourcePack(file.toFile());
        String[][] expected={{"blocks/stone","blocks/stone"},{"blocks/wool_colored_purple","blocks/wool_colored_purple"},{"blocks/grass_block_top","blocks/grass_top"},{"block/grass_block_side","blocks/grass_side"},{"block/red_bed_head_up","blocks/bed_head_top"}};
        for(String[] pair:expected) {
            ResourceLocation chosen=ViaModernTextureResolver.select(modern(pair[0]),Collections.<IResourcePack>singletonList(pack));
            equal(chosen,nativeTexture(pair[1]),"Actual selected pack supplies "+pair[1]);
            try(InputStream input=pack.getInputStream(new ResourceLocation("minecraft","textures/"+pair[1]+".png"))) { require(input.read()==137&&input.read()==80,"Actual selected asset is a PNG"); }
        }
        for(String name:new String[]{"netherite_pickaxe","netherite_axe","netherite_shovel","netherite_hoe",
                "netherite_helmet","netherite_chestplate","netherite_leggings","netherite_boots","totem_of_undying",
                "elytra","wooden_spear","wooden_spear_in_hand","stone_spear","stone_spear_in_hand",
                "copper_spear","copper_spear_in_hand","iron_spear","iron_spear_in_hand",
                "golden_spear","golden_spear_in_hand","diamond_spear","diamond_spear_in_hand",
                "netherite_spear","netherite_spear_in_hand"}) {
            ResourceLocation supplemental=modern(name);
            ResourceLocation explicitFile=new ResourceLocation("boop","textures/modern/"+name+".png");
            ResourceLocation expectedTexture=supplemental;
            if(!pack.resourceExists(explicitFile))for(String prefix:new String[]{"items/","item/"}) {
                if(pack.resourceExists(new ResourceLocation("minecraft","textures/"+prefix+name+".png"))) {
                    expectedTexture=nativeTexture(prefix+name);break;
                }
            }
            equal(ViaModernTextureResolver.select(supplemental,Collections.<IResourcePack>singletonList(pack)),expectedTexture,
                    "Actual pack uses only an explicitly supplied modern texture: "+name);
        }
    }
    static ResourceLocation modern(String s){return new ResourceLocation("boop","modern/"+s);}static ResourceLocation nativeTexture(String s){return new ResourceLocation("minecraft",s);}
    static void equal(Object a,Object b,String why){require(a.equals(b),why+": "+a+" != "+b);}static void require(boolean ok,String why){assertions++;if(!ok)throw new AssertionError(why);}
    static final class MemoryPack implements IResourcePack {
        final String name;final Set<String> files=new HashSet<String>();MemoryPack(String n){name=n;}
        public boolean resourceExists(ResourceLocation r){return files.contains(r.toString());}public InputStream getInputStream(ResourceLocation r)throws IOException{throw new FileNotFoundException(r.toString());}
        public Set<String> getResourceDomains(){return Collections.singleton("minecraft");}public<T extends IMetadataSection>T getPackMetadata(IMetadataSerializer s,String n){return null;}public BufferedImage getPackImage(){return null;}public String getPackName(){return name;}
    }
    static final class Atlas extends TextureMap {
        final Map<String,TextureAtlasSprite> sprites=new HashMap<String,TextureAtlasSprite>();final Set<String> registered=new HashSet<String>();final TextureAtlasSprite missing=new Sprite("missingno");Atlas(){super("textures");}
        @Override public TextureAtlasSprite registerSprite(ResourceLocation r){registered.add(r.toString());TextureAtlasSprite sprite=new Sprite(r.toString());sprites.put(r.toString(),sprite);return sprite;}
        @Override public TextureAtlasSprite getAtlasSprite(String name){return sprites.containsKey(name)?sprites.get(name):missing;}@Override public TextureAtlasSprite getMissingSprite(){return missing;}
    }
    static final class Sprite extends TextureAtlasSprite {
        Sprite(String n){super(n);setIconWidth(16);setIconHeight(16);initSprite(16,16,0,0,false);int[] pixels=new int[256];Arrays.fill(pixels,0xFF6633CC);List<int[][]> frames=new ArrayList<int[][]>();frames.add(new int[][]{pixels});setFramesTextureData(frames);}
    }
}
