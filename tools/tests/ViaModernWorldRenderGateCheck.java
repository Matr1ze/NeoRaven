package xyz.daikirai.via.modern;

import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.block.Block;
import net.minecraft.client.renderer.block.model.*;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

/** Executes compiled chunk redirects; only the server-state lookup is a deterministic fixture. */
public final class ViaModernWorldRenderGateCheck implements Opcodes {
    private static int assertions;
    private static final String VISUAL="xyz.daikirai.via.modern.ViaModernBlockVisuals";
    private static final String WORLD="xyz.daikirai.via.modern.ViaModernWorldProtocol";
    private static final String STAIRS="xyz.daikirai.via.modern.ViaModernStairConnections";
    private static final String MIXIN="xyz.daikirai.mixin.via.client.MixinRenderChunkModernVia";
    public static void main(String[] args)throws Exception {
        Field boot=Bootstrap.class.getDeclaredField("alreadyRegistered");boot.setAccessible(true);boot.setBoolean(null,true);
        Block.registerBlocks();net.minecraft.item.Item.registerItems();
        Loader loader=new Loader(Paths.get(args[0]));Class<?> visual=loader.loadClass(VISUAL);
        require(loader.loadClass(STAIRS).getClassLoader()==visual.getClassLoader(),"Real stair resolver and visual gate share the deterministic source-state fixture");
        Method geometry=visual.getDeclaredMethod("hasGeometry",IBakedModel.class);geometry.setAccessible(true);
        IBakedModel empty=mesh(false),solid=mesh(true);
        require(!((Boolean)geometry.invoke(null,empty)),"Empty source-air models are rejected before publication");
        require((Boolean)geometry.invoke(null,solid),"Actual nonempty quad model is usable");
        Field models=visual.getDeclaredField("baked");models.setAccessible(true);models.set(null,new IBakedModel[]{null,solid});
        Method render=visual.getMethod("renderType",Block.class,BlockPos.class);
        require((Integer)render.invoke(null,Blocks.air,new BlockPos(1,0,0))==3,"Available source geometry crosses native air render gate");
        require((Integer)render.invoke(null,Blocks.air,new BlockPos(0,0,0))==-1,"Source air remains invisible");
        require((Integer)render.invoke(null,Blocks.air,new BlockPos(-1,0,0))==-1,"Untracked/inactive source state stays native");
        require((Integer)render.invoke(null,Blocks.air,null)==-1,"Missing capture position stays native");
        require((Integer)render.invoke(null,Blocks.chest,new BlockPos(1,0,0))==Blocks.chest.getRenderType(),"Native tile-entity renderer type remains unchanged");
        require((Integer)render.invoke(null,Blocks.stone,new BlockPos(1,0,0))==Blocks.stone.getRenderType(),"Native ordinary block type remains unchanged");
        require((Integer)render.invoke(null,Blocks.stone,new BlockPos(0,0,0))==-1,"Source air suppresses stale native stone geometry");
        require((Integer)render.invoke(null,Blocks.stone,new BlockPos(-1,0,0))==3,"Unknown source retains native fallback");
        Class<?> mixin=loader.loadClass(MIXIN),probe=loader.probe();Object instance=probe.newInstance();
        Method capture=mixin.getDeclaredMethod("boop$captureSourceRenderPosition",Iterator.class),gate=mixin.getDeclaredMethod("boop$renderSourceAirProxy",Block.class);
        capture.setAccessible(true);gate.setAccessible(true);
        Iterator<BlockPos> positions=Arrays.asList(new BlockPos(1,0,0),new BlockPos(0,0,0)).iterator();
        require(capture.invoke(instance,positions).equals(new BlockPos(1,0,0)),"Chunk redirect returns the original iterator value");
        require((Integer)gate.invoke(instance,Blocks.air)==3,"Production redirects use the captured source position");
        capture.invoke(instance,positions);
        require((Integer)gate.invoke(instance,Blocks.air)==-1,"Next genuine-air position cannot reuse previous source geometry");
        capture.invoke(instance,Collections.singletonList("unrelated").iterator());
        require((Integer)gate.invoke(instance,Blocks.air)==-1,"Unexpected iterator value clears source capture");
        System.out.println("PASS ViaModernWorldRenderGateCheck ("+assertions+" assertions; compiled production capture/render gates, native air/chest/stone and baked quads; only source-state fixture substituted)");
    }
    private static IBakedModel mesh(final boolean geometry){
        return new IBakedModel(){
            public List<BakedQuad> getGeneralQuads(){return geometry?Collections.singletonList(new BakedQuad(new int[28],-1,EnumFacing.UP)):Collections.<BakedQuad>emptyList();}
            public List<BakedQuad> getFaceQuads(EnumFacing face){return Collections.emptyList();}
            public boolean isAmbientOcclusion(){return false;}public boolean isGui3d(){return true;}public boolean isBuiltInRenderer(){return false;}
            public TextureAtlasSprite getParticleTexture(){return null;}public ItemCameraTransforms getItemCameraTransforms(){return ItemCameraTransforms.DEFAULT;}
        };
    }
    private static final class Loader extends ClassLoader {
        private final Path classes;
        Loader(Path classes){super(ViaModernWorldRenderGateCheck.class.getClassLoader());this.classes=classes;}
        @Override protected Class<?> loadClass(String name,boolean resolve)throws ClassNotFoundException {
            // Geometry now resolves stair connections before looking up the source model.
            // Keep that real resolver in the same loader as the substituted state source.
            if(!name.equals(WORLD)&&!name.startsWith(STAIRS)&&!name.startsWith(VISUAL)&&!name.equals(MIXIN))return super.loadClass(name,resolve);
            Class<?> type=findLoadedClass(name);
            if(type==null)try{
                byte[] bytes=Files.readAllBytes(classes.resolve(name.replace('.','/')+".class"));
                if(name.equals(WORLD)){
                    ClassNode node=new ClassNode();new ClassReader(bytes).accept(node,0);
                    for(Object value:node.methods){MethodNode method=(MethodNode)value;if(method.name.equals("state")){
                        method.instructions.clear();method.tryCatchBlocks.clear();if(method.localVariables!=null)method.localVariables.clear();
                        LabelNode present=new LabelNode();method.instructions.add(new VarInsnNode(ALOAD,0));method.instructions.add(new JumpInsnNode(IFNONNULL,present));
                        method.instructions.add(new InsnNode(ICONST_M1));method.instructions.add(new InsnNode(IRETURN));method.instructions.add(present);
                        method.instructions.add(new VarInsnNode(ALOAD,0));method.instructions.add(new MethodInsnNode(INVOKEVIRTUAL,"net/minecraft/util/BlockPos","getX","()I",false));method.instructions.add(new InsnNode(IRETURN));
                    }}
                    ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_FRAMES|ClassWriter.COMPUTE_MAXS);node.accept(writer);bytes=writer.toByteArray();
                }
                type=defineClass(name,bytes,0,bytes.length);
            }catch(Exception failure){throw new ClassNotFoundException(name,failure);}
            if(resolve)resolveClass(type);return type;
        }
        Class<?> probe(){
            ClassWriter writer=new ClassWriter(0);String name="xyz/daikirai/via/modern/RenderChunkGateProbe";
            writer.visit(V1_8,ACC_PUBLIC,name,null,MIXIN.replace('.','/'),null);
            MethodVisitor ctor=writer.visitMethod(ACC_PUBLIC,"<init>","()V",null,null);ctor.visitCode();ctor.visitVarInsn(ALOAD,0);ctor.visitMethodInsn(INVOKESPECIAL,MIXIN.replace('.','/'),"<init>","()V",false);ctor.visitInsn(RETURN);ctor.visitMaxs(1,1);ctor.visitEnd();writer.visitEnd();
            byte[] bytes=writer.toByteArray();return defineClass(name.replace('/','.'),bytes,0,bytes.length);
        }
    }
    private static void require(boolean value,String message){assertions++;if(!value)throw new AssertionError(message);}
}
