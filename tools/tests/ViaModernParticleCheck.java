package xyz.daikirai.via.modern;

import java.io.File;
import java.io.InputStream;
import java.security.MessageDigest;
import java.lang.reflect.Field;
import java.security.Permission;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import com.viaversion.viabackwards.protocol.v26_3to26_2.Protocol26_3To26_2;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.data.ParticleMappings;
import com.viaversion.viaversion.api.minecraft.Particle;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPackets26_3;
import net.minecraft.init.Bootstrap;

/** Registry-wide checks for modern particle fallback coverage. */
public final class ViaModernParticleCheck {
    private static int assertions;

    public static void main(String[] args) throws Exception {
        System.setSecurityManager(new SecurityManager() {
            @Override public void checkPermission(Permission permission) { }
            @Override public void checkConnect(String host, int port) { throw new SecurityException("No sockets"); }
        });
        Field bootstrap=Bootstrap.class.getDeclaredField("alreadyRegistered");bootstrap.setAccessible(true);bootstrap.setBoolean(null,true);
        net.minecraft.block.Block.registerBlocks();net.minecraft.item.Item.registerItems();
        ViaClient.load(new File(args[0]),"modern-particle-check");
        require(ViaClient.ready(),"Via protocol mappings are ready: "+ViaClient.problem());

        Protocol26_3To26_2 protocol=Via.getManager().getProtocolManager().getProtocol(Protocol26_3To26_2.class);
        require(protocol!=null,"26.3-to-26.2 protocol is registered");
        ParticleMappings mappings=protocol.getMappingData().getParticleMappings();
        require(mappings!=null,"26.3 particle mappings are loaded");
        verifyExactSprites();
        verify26_3LevelParticleLayout(protocol,mappings);
        int registered=0;
        for(int id=0;id<mappings.size();id++) {
            String source=mappings.identifier(id);if(source==null)continue;
            String fallback=ViaModernParticleFallbacks.fallback(source);
            int fallbackId=mappings.id(fallback);
            require(fallbackId>=0,"Fallback particle is in the 26.3 registry: "+source+" -> "+fallback);
            int mapped=mappings.getNewId(fallbackId);
            require(mapped>=0&&mappings.mappedIdentifier(mapped)!=null,
                    "Fallback is mapped to the previous protocol: "+source+" -> "+fallback);
            registered++;
        }
        require(registered>50,"Modern particle registry is fully covered");

        int sourceId=mappings.id("minecraft:gust");if(sourceId<0)sourceId=mappings.id("minecraft:leaf_litter");
        require(sourceId>=0,"A recently-added particle is available for the unmapped fixture");
        int original=mappings.getNewId(sourceId);
        Particle particle=new Particle(sourceId);particle.add(Types.INT,Integer.valueOf(0x123456));
        try {
            mappings.setNewId(sourceId,-1);
            String fallback=ViaModernParticleFallbacks.rewriteUnmapped(mappings,particle);
            require(fallback!=null&&particle.id()==mappings.id(fallback),"An unmapped particle switches to a supported visual");
            require(particle.getArguments().isEmpty(),"Source-only particle payload is removed with its source type");
        } finally {
            mappings.setNewId(sourceId,original);
        }
        System.out.println("PASS ViaModernParticleCheck ("+assertions+" assertions; "+registered+" modern particle ids; no sockets opened)");
        System.exit(0);
    }

    private static void require(boolean condition,String message) {
        assertions++;if(!condition)throw new AssertionError(message);
    }

    private static void verifyExactSprites() throws Exception {
        com.google.gson.JsonObject root;
        try(InputStream stream=ViaModernParticleCheck.class.getResourceAsStream("/assets/boop/via/modern-particle-catalog.json")) {
            require(stream!=null,"Exact 26.3 particle sprite catalog is packaged");
            root=new com.google.gson.JsonParser().parse(new java.io.InputStreamReader(stream,"UTF-8")).getAsJsonObject();
        }
        require("26.3".equals(root.get("sourceVersion").getAsString()),"Sprite reference version is explicit");
        com.google.gson.JsonObject particles=root.getAsJsonObject("particles");
        com.google.gson.JsonObject textures=root.getAsJsonObject("textures");
        require(particles.entrySet().size()>=30,"Modern particle kinds resolve to source sprite sets");
        require(particles.getAsJsonArray("gust").size()==12,"Gust retains its twelve official animation frames");
        require(particles.getAsJsonArray("sonic_boom").size()==16,"Sonic boom retains its sixteen official animation frames");
        require(particles.getAsJsonArray("trial_spawner_detection_ominous").size()==5,
                "Ominous trial detection retains its five official frames");
        MessageDigest digest=MessageDigest.getInstance("SHA-1");
        for(java.util.Map.Entry<String,com.google.gson.JsonElement> entry:textures.entrySet()) {
            com.google.gson.JsonObject metadata=entry.getValue().getAsJsonObject();
            String path="/assets/boop/textures/modern/particle/"+entry.getKey()+".png";
            try(InputStream stream=ViaModernParticleCheck.class.getResourceAsStream(path)) {
                require(stream!=null,"Exact modern particle sprite exists: "+entry.getKey());
                digest.reset();byte[] chunk=new byte[4096];int read,bytes=0;
                while((read=stream.read(chunk))!=-1){digest.update(chunk,0,read);bytes+=read;}
                StringBuilder hash=new StringBuilder();for(byte value:digest.digest())hash.append(String.format("%02x",value&255));
                require(bytes==metadata.get("bytes").getAsInt()&&hash.toString().equals(metadata.get("sha1").getAsString()),
                        "Sprite bytes match the recorded official 26.3 asset: "+entry.getKey());
            }
        }
    }

    /** Exercises the exact modern packet field order that previously disconnected the client. */
    private static void verify26_3LevelParticleLayout(Protocol26_3To26_2 protocol,ParticleMappings mappings) throws Exception {
        int gust=mappings.id("minecraft:gust");
        require(gust>=0,"26.3 gust particle is registered");
        ByteBuf input=Unpooled.buffer();
        try {
            Types.VAR_INT.writePrimitive(input,gust);
            Types.BOOLEAN.write(input,Boolean.TRUE);  // override limiter
            Types.BOOLEAN.write(input,Boolean.TRUE);  // always show
            Types.DOUBLE.write(input,12.5D);Types.DOUBLE.write(input,64.0D);Types.DOUBLE.write(input,-8.25D);
            Types.FLOAT.write(input,0.5F);Types.FLOAT.write(input,0.75F);Types.FLOAT.write(input,1.0F);
            Types.FLOAT.write(input,0.1F);Types.FLOAT.write(input,0.2F);Types.FLOAT.write(input,0.3F);
            Types.VAR_INT.writePrimitive(input,4);   // count
            Types.VAR_INT.writePrimitive(input,2);   // randomization enum

            PacketWrapper wrapper=PacketWrapper.create(ClientboundPackets26_3.LEVEL_PARTICLES,input,null);
            Particle particle=wrapper.passthrough(protocol.types().particle());
            boolean captured=ViaModernParticleBridge.observe(null,protocol,mappings,wrapper,particle);
            require(captured,"26.3 modern particle is captured without a packet decode failure");
            require(particle.id()==mappings.id(ViaModernParticleBridge.MARKER),"Captured particle is replaced by the safe legacy marker");
            require(((Integer)wrapper.get(Types.VAR_INT,0)).intValue()==ViaModernParticleBridge.MARKER_COUNT,"Marker count distinguishes the private packet from ordinary clouds");
            require(!input.isReadable(),"Every 26.3 particle field, including its randomization enum, is consumed");
        } finally {
            input.release();
        }
    }
}
