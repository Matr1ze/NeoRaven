package xyz.daikirai.via.modern;

import java.io.*;
import java.lang.reflect.*;
import java.util.*;
import java.util.zip.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

/** Replays the exact official wing animation bytecode without OpenGL or a running game. */
public final class ViaElytraAnimationCheck implements Opcodes {
    private static int assertions;
    public static void main(String[] args) throws Exception {
        String original="net/minecraft/world/entity/ElytraAnimationState";
        String renamed="xyz/daikirai/via/modern/ElytraAnimationOracle";
        ClassNode node=new ClassNode();
        try(ZipFile zip=new ZipFile(args[0]);InputStream in=zip.getInputStream(zip.getEntry(original+".class"))) {
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();byte[] buffer=new byte[8192];int count;
            while((count=in.read(buffer))!=-1)bytes.write(buffer,0,count);
            byte[] data=bytes.toByteArray();data[6]=0;data[7]=52;
            new ClassReader(data).accept(node,ClassReader.SKIP_DEBUG|ClassReader.SKIP_FRAMES);
        }
        node.name=renamed;
        for(Object item:node.fields) { FieldNode field=(FieldNode)item;field.desc=remap(field.desc); }
        for(Object item:node.methods) {
            MethodNode method=(MethodNode)item;method.desc=remap(method.desc);method.signature=null;
            for(AbstractInsnNode instruction:method.instructions.toArray()) {
                if(instruction instanceof FieldInsnNode) {
                    FieldInsnNode field=(FieldInsnNode)instruction;
                    field.owner=field.owner.equals(original)?renamed:remap(field.owner);field.desc=remap(field.desc);
                } else if(instruction instanceof MethodInsnNode) {
                    MethodInsnNode call=(MethodInsnNode)instruction;
                    call.owner=call.owner.equals(original)?renamed:remap(call.owner);call.desc=remap(call.desc);
                }
            }
        }
        ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_FRAMES|ClassWriter.COMPUTE_MAXS);node.accept(writer);
        Class<?> oracle=new Loader().define(writer.toByteArray());
        Entity entity=new Entity();Object expected=oracle.getConstructor(Entity.class).newInstance(entity);
        Method tick=oracle.getMethod("tick"),rotX=oracle.getMethod("getRotX",float.class),rotY=oracle.getMethod("getRotY",float.class),rotZ=oracle.getMethod("getRotZ",float.class);
        ViaElytraAnimation actual=new ViaElytraAnimation();Random random=new Random(2631127L);
        for(int index=0;index<3000;index++) {
            entity.flying=index%120>15;entity.crouching=index%7==0;
            entity.motion=new Vector(random.nextDouble()*4D-2D,random.nextDouble()*4D-2D,random.nextDouble()*4D-2D);
            if(index%101==0)entity.motion=new Vector(0D,-1.0E-7D,0D);
            tick.invoke(expected);actual.tick(entity.flying,entity.crouching,entity.motion.x,entity.motion.y,entity.motion.z);
            for(float partial:new float[]{0F,.25F,.75F,1F}) {
                equal((Float)rotX.invoke(expected,partial),actual.wingX(partial),"Official wing X");
                equal((Float)rotY.invoke(expected,partial),actual.wingY(partial),"Official wing Y");
                equal((Float)rotZ.invoke(expected,partial),actual.wingZ(partial),"Official wing Z");
            }
        }
        ViaElytraAnimation body=new ViaElytraAnimation();
        for(int index=1;index<=20;index++) {
            body.tick(true,false,1D,0D,1D);
            equal(Math.min(1F,(float)(index*index)/100F)*-110F,body.bodyPitch(20F,0F),"Ten-tick flight body transition");
        }
        equal(0F,body.bodyYaw(new ViaElytraPhysics.Vector(1D,0D,1D),1F),"Body aligned with motion");
        float yaw=body.bodyYaw(new ViaElytraPhysics.Vector(0D,0D,1D),1F);
        require(Math.abs(yaw-(float)(Math.PI/4D))<1.0E-6F,"Turn yaw follows movement instead of snapping body to head");
        body.tick(false,true,0D,0D,0D);
        equal(0F,body.bodyYaw(new ViaElytraPhysics.Vector(0D,0D,1D),1F),"Zero speed has finite yaw");
        System.out.println("PASS ViaElytraAnimationCheck ("+assertions+" assertions; exact official 26.3 wing bytecode; no GL or sockets)");
    }
    private static String remap(String value) {
        return value.replace("net/minecraft/world/entity/LivingEntity","xyz/daikirai/via/modern/ViaElytraAnimationCheck$Entity")
                .replace("net/minecraft/world/phys/Vec3","xyz/daikirai/via/modern/ViaElytraAnimationCheck$Vector")
                .replace("net/minecraft/util/Mth","xyz/daikirai/via/modern/ViaElytraAnimation");
    }
    public static final class Entity {
        boolean flying,crouching;Vector motion;
        public boolean isFallFlying(){return flying;}
        public boolean isCrouching(){return crouching;}
        public Vector getDeltaMovement(){return motion;}
    }
    public static final class Vector {
        public final double x,y,z;
        Vector(double x,double y,double z){this.x=x;this.y=y;this.z=z;}
        public Vector normalize(){double length=Math.sqrt(x*x+y*y+z*z);return length<1.0E-5D?new Vector(0D,0D,0D):new Vector(x/length,y/length,z/length);}
    }
    private static void equal(float expected,float actual,String message){require(Float.floatToIntBits(expected)==Float.floatToIntBits(actual),message+": "+expected+" != "+actual);}
    private static void require(boolean success,String message){assertions++;if(!success)throw new AssertionError(message);}
    private static final class Loader extends ClassLoader {Class<?> define(byte[] bytes){return defineClass(null,bytes,0,bytes.length);}}
}
