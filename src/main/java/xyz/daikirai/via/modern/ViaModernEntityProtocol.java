package xyz.daikirai.via.modern;

import com.viaversion.viabackwards.protocol.v26_3to26_2.Protocol26_3To26_2;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viarewind.protocol.v1_9to1_8.Protocol1_9To1_8;
import com.viaversion.viaversion.protocols.v1_8to1_9.packet.ClientboundPackets1_9;
import com.viaversion.viaversion.api.connection.StorableObject;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.data.ParticleMappings;
import com.viaversion.viaversion.api.minecraft.Particle;
import com.viaversion.viaversion.api.minecraft.entitydata.EntityData;
import com.viaversion.viaversion.api.protocol.AbstractProtocol;
import com.viaversion.viaversion.api.protocol.Protocol;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.packet.PacketType;
import com.viaversion.viaversion.api.protocol.packet.mapping.PacketMapping;
import com.viaversion.viaversion.api.protocol.packet.mapping.PacketMappings;
import com.viaversion.viaversion.api.protocol.remapper.PacketHandler;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPackets26_3;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityFireworkRocket;

/** Preserve source entity identity and rocket attachment before lossy legacy replacements. */
public final class ViaModernEntityProtocol {
    private static boolean installed;
    private ViaModernEntityProtocol() { }
    static void install() throws ReflectiveOperationException {
        if (installed) return;
        Protocol26_3To26_2 protocol = Via.getManager().getProtocolManager().getProtocol(Protocol26_3To26_2.class);
        if (protocol == null) throw new IllegalStateException("Missing 26.3 entity protocol");
        Field field=AbstractProtocol.class.getDeclaredField("clientboundMappings");field.setAccessible(true);
        PacketMappings mappings=(PacketMappings)field.get(protocol);
        installEntityIdentityObservers(field);
        installNativeWindChargeSpawn(field);
        observe(mappings, ClientboundPackets26_3.SET_ENTITY_DATA, wrapper -> {
            int id=wrapper.passthrough(Types.VAR_INT);
            java.util.List<EntityData> data=wrapper.passthrough(protocol.types().entityDataList());
            Visual visual=storage(wrapper.user()).entities.get(id);
            if(visual!=null && visual.kind.equals("firework_rocket"))for(EntityData entry:data) {
                // Entity has eight base accessors; FireworkRocketEntity's attachment is #9.
                // Via's OptionalVarIntType decodes to nullable Integer, unlike vanilla's
                // OptionalInt. Also consume an empty value so detached rockets stop boosting.
                if(entry.id()==9 && (entry.getValue()==null || entry.getValue() instanceof Integer))
                    visual.attached=entry.getValue()==null ? -1 : (Integer)entry.getValue();
            }
        });
        observe(mappings, ClientboundPackets26_3.LEVEL_PARTICLES, wrapper -> {
            Particle particle=wrapper.passthrough(protocol.types().particle());
            ParticleMappings particleMappings=protocol.getMappingData().getParticleMappings();
            boolean modern;
            try {
                modern=ViaModernParticleBridge.observe(wrapper.user(),protocol,particleMappings,wrapper,particle);
            } catch(Exception failure) {
                ViaClient.LOGGER.debug("Modern particle observer kept the normal mapping: {}",failure.toString());
                modern=false;
            }
            if(!modern) ViaModernParticleFallbacks.rewriteUnmapped(particleMappings,particle);
        });
        // Rewind drops both effects because 1.8 has no matching Potion. Preserve their
        // source identities before downgrade; modern clients retain them until REMOVE.
        observe(mappings, ClientboundPackets26_3.UPDATE_MOB_EFFECT, wrapper -> {
            int entity=wrapper.passthrough(Types.VAR_INT), effect=wrapper.passthrough(Types.VAR_INT);
            Storage state=storage(wrapper.user());publishEffect(wrapper.user(),state,state.effect(entity,effect,true));
        });
        observe(mappings, ClientboundPackets26_3.REMOVE_MOB_EFFECT, wrapper -> {
            int entity=wrapper.passthrough(Types.VAR_INT), effect=wrapper.passthrough(Types.VAR_INT);
            Storage state=storage(wrapper.user());publishEffect(wrapper.user(),state,state.effect(entity,effect,false));
        });
        observe(mappings, ClientboundPackets26_3.LOGIN, wrapper -> resetEffects(wrapper.user()));
        observe(mappings, ClientboundPackets26_3.RESPAWN, wrapper -> resetEffects(wrapper.user()));
        installed=true;
    }
    /**
     * Capture source identity at every server-to-client protocol boundary. A later protocol
     * can only replace an earlier entry when it represents a newer source version, so legacy
     * downgrade aliases cannot replace the original kind.
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void installEntityIdentityObservers(Field mappingField) throws IllegalAccessException {
        for (Protocol protocol : Via.getManager().getProtocolManager().getProtocols()) {
            if (!(protocol instanceof AbstractProtocol) || protocol.getMappingData() == null
                    || protocol.getMappingData().getEntityMappings() == null) continue;
            Map<State, ?> packetTypes=protocol.getPacketTypesProvider().unmappedClientboundPacketTypes();
            Object play=packetTypes==null?null:packetTypes.get(State.PLAY);
            if (!(play instanceof com.viaversion.viaversion.api.protocol.packet.provider.PacketTypeMap)) continue;
            com.viaversion.viaversion.api.protocol.packet.provider.PacketTypeMap<?> types=
                    (com.viaversion.viaversion.api.protocol.packet.provider.PacketTypeMap<?>)play;
            PacketType spawn=types.typeByName("ADD_ENTITY");
            if(spawn==null)spawn=types.typeByName("SPAWN_ENTITY");
            if(spawn==null)continue;
            PacketMappings packetMappings=(PacketMappings)mappingField.get(protocol);
            PacketMapping mapping=packetMappings.mappedPacket(State.PLAY,spawn.getId());
            if(mapping==null)continue;
            PacketHandler original=mapping.handler();
            final Protocol sourceProtocol=protocol;
            mapping.setHandler(wrapper -> {
                if(ViaNativePlayerState.usesModernCollisionShapes(wrapper.user())) {
                    int id=wrapper.passthrough(Types.VAR_INT);
                    wrapper.passthrough(Types.UUID);
                    int type=wrapper.passthrough(Types.VAR_INT);
                    String name=sourceProtocol.getMappingData().getEntityMappings().identifier(type);
                    if(name!=null) {
                        int rank=sourceProtocol.getServerVersion()==null?0:sourceProtocol.getServerVersion().getVersion();
                        final String sourceName=name.replace("minecraft:","");
                        storage(wrapper.user()).entities.compute(id,(entity,old)->sourceVisual(old,sourceName,rank));
                    }
                    wrapper.resetReader();
                }
                if(original!=null)original.handle(wrapper);
            });
            PacketType remove=types.typeByName("REMOVE_ENTITIES");
            if(remove!=null) {
                PacketMapping removeMapping=packetMappings.mappedPacket(State.PLAY,remove.getId());
                if(removeMapping!=null) {
                    PacketHandler removeOriginal=removeMapping.handler();
                    removeMapping.setHandler(wrapper -> {
                        if(ViaNativePlayerState.usesModernCollisionShapes(wrapper.user())) {
                            removeEntities(wrapper);
                            wrapper.resetReader();
                        }
                        if(removeOriginal!=null)removeOriginal.handle(wrapper);
                    });
                }
            }
        }
    }
    /**
     * Wind charges downgrade to shulker-bullet objects (#67), which 1.8's native
     * NetHandlerPlayClient cannot instantiate. Keep Rewind's tracking/position/velocity
     * conversion, but give only source-identified wind charges a supported snowball
     * carrier. RenderManager selects the wind model from the preserved source identity.
     */
    private static void installNativeWindChargeSpawn(Field mappingField) throws IllegalAccessException {
        Protocol1_9To1_8 rewind=Via.getManager().getProtocolManager().getProtocol(Protocol1_9To1_8.class);
        if(rewind==null)throw new IllegalStateException("Missing native wind-charge spawn boundary");
        PacketMappings mappings=(PacketMappings)mappingField.get(rewind);
        PacketMapping mapping=mappings.mappedPacket(State.PLAY,ClientboundPackets1_9.ADD_ENTITY.getId());
        if(mapping==null)throw new IllegalStateException("Missing Rewind ADD_ENTITY mapping");
        PacketHandler original=mapping.handler();
        mapping.setHandler(wrapper -> {
            if(original!=null)original.handle(wrapper);
            if(wrapper.isCancelled() || !ViaNativePlayerState.usesModernCollisionShapes(wrapper.user()))return;
            Storage state=wrapper.user().get(Storage.class);
            Visual visual=state==null?null:state.entities.get(wrapper.get(Types.VAR_INT,0));
            if(visual!=null && (visual.kind.equals("wind_charge") || visual.kind.equals("breeze_wind_charge")))
                wrapper.set(Types.BYTE,0,(byte)61);
        });
    }
    private static void removeEntities(com.viaversion.viaversion.api.protocol.packet.PacketWrapper wrapper) {
        for(int id:wrapper.passthrough(Types.VAR_INT_ARRAY_PRIMITIVE)){
            Storage state=storage(wrapper.user());state.entities.remove(id);publishEffect(wrapper.user(),state,state.removeEffects(id));
        }
    }
    static Visual sourceVisual(Visual previous,String kind,int protocolVersion) {
        return previous==null||protocolVersion>previous.sourceVersion?new Visual(kind,protocolVersion):previous;
    }
    private static void observe(PacketMappings mappings,ClientboundPackets26_3 type,PacketHandler observer) {
        PacketMapping mapping=mappings.mappedPacket(State.PLAY,type.getId());
        if(mapping==null)throw new IllegalStateException("Missing entity mapping "+type);
        PacketHandler original=mapping.handler();
        mapping.setHandler(wrapper -> {
            if(ViaNativePlayerState.usesModernCollisionShapes(wrapper.user())){
                try {
                    observer.handle(wrapper);
                } catch (Exception failure) {
                    // These observers are optional enrichments. If a packet shape changes or
                    // cannot be decoded, leave the packet to Via's own handler instead of
                    // disconnecting the client; resetReader also undoes partial passthroughs.
                    ViaClient.LOGGER.debug("Modern {} observer kept the normal mapping: {}",
                            type, failure.toString());
                } finally {
                    wrapper.resetReader();
                }
            }
            if(original!=null)original.handle(wrapper);
        });
    }
    static Storage storage(UserConnection user){synchronized(user){Storage storage=user.get(Storage.class);if(storage==null){storage=new Storage();user.put(storage);}return storage;}}
    public static Visual visual(Entity entity) {
        if(entity==null)return null;
        ViaSession session=ViaClient.currentSession();
        // Modern entity identity is captured independently from offhand inventory packets.
        // Keep its renderer available even if the optional offhand protocol failed to install.
        if(session==null || !ViaNativePlayerState.usesModernCollisionShapes(session.user))return null;
        Storage storage=session.user.get(Storage.class);
        return storage==null?null:storage.entities.get(entity.getEntityId());
    }
    public static boolean attachedRocket(Entity entity){Visual v=visual(entity);return v!=null&&v.kind.equals("firework_rocket")&&v.attached>=0;}
    public static boolean tickRocket(EntityFireworkRocket rocket) {
        Visual visual=visual(rocket);
        if(visual==null || !visual.kind.equals("firework_rocket") || visual.attached<0)return false;
        Entity target=rocket.worldObj.getEntityByID(visual.attached);
        if(target==null)return false;
        rocket.onEntityUpdate();
        if(target==Minecraft.getMinecraft().thePlayer && target instanceof EntityPlayerSP && ViaElytraState.flying((EntityPlayerSP)target)) {
            ViaElytraPhysics.Vector boosted=rocketBoost(new ViaElytraPhysics.Vector(target.motionX,target.motionY,target.motionZ),ViaElytraPhysics.look(target.rotationPitch,target.rotationYaw));
            target.motionX=boosted.x;target.motionY=boosted.y;target.motionZ=boosted.z;
        }
        rocket.setPosition(target.posX,target.posY,target.posZ);
        rocket.motionX=target.motionX;rocket.motionY=target.motionY;rocket.motionZ=target.motionZ;
        return true;
    }
    static ViaElytraPhysics.Vector rocketBoost(ViaElytraPhysics.Vector movement,ViaElytraPhysics.Vector look) {
        // Vec3.add evaluates the complete acceleration before adding existing movement.
        return movement.add(look.x*.1D+(look.x*1.5D-movement.x)*.5D,
                look.y*.1D+(look.y*1.5D-movement.y)*.5D,
                look.z*.1D+(look.z*1.5D-movement.z)*.5D);
    }
    private static void resetEffects(UserConnection user) {
        Storage state=storage(user);state.entities.clear();publishEffect(user,state,state.resetEffects());
    }
    private static void publishEffect(final UserConnection user,final Storage state,final EffectUpdate update) {
        if(update==null)return;
        final Minecraft minecraft=Minecraft.getMinecraft();
        // Offline protocol replays explicitly publish queued events with their fake world token.
        if(minecraft==null)return;
        minecraft.addScheduledTask(() -> {
            if(ViaOffhandBridge.connection()!=user || minecraft.theWorld==null || user.get(Storage.class)!=state) {
                state.pendingEffects.remove(update);return;
            }
            state.applyEffect(update,minecraft.theWorld);
        });
    }
    static boolean hasFlightEffect(UserConnection user,int entity,int mask,Object world) {
        Storage state=user.get(Storage.class);
        Integer flags=state==null || state.effectWorld!=world?null:state.flightEffects.get(entity);
        return flags!=null && (flags&mask)!=0;
    }
    static final class EffectUpdate {
        final long epoch;final int entity,mask,kind;final boolean add;
        EffectUpdate(long epoch,int entity,int mask,int kind,boolean add){this.epoch=epoch;this.entity=entity;this.mask=mask;this.kind=kind;this.add=add;}
    }
    static final class Storage implements StorableObject {
        final ConcurrentHashMap<Integer,Visual> entities=new ConcurrentHashMap<Integer,Visual>();
        /** Modern-only particle events are queued on the protocol thread and consumed on Minecraft's thread. */
        final ConcurrentLinkedQueue<ViaModernParticleBridge.Event> modernParticles=
                new ConcurrentLinkedQueue<ViaModernParticleBridge.Event>();
        // Published state belongs to the Minecraft thread, not the protocol event loop.
        final java.util.Map<Integer,Integer> flightEffects=new java.util.HashMap<Integer,Integer>();
        final java.util.concurrent.ConcurrentLinkedQueue<EffectUpdate> pendingEffects=new java.util.concurrent.ConcurrentLinkedQueue<EffectUpdate>();
        private volatile long sourceEpoch;
        private long appliedEpoch=-1;
        private Object effectWorld;
        synchronized EffectUpdate effect(int entity,int effect,boolean add) {
            // Exact built-in 26.3 mob_effect registry: levitation=24, slow_falling=27.
            int mask=effect==24?1:effect==27?2:0;
            return mask==0?null:offer(new EffectUpdate(sourceEpoch,entity,mask,0,add));
        }
        synchronized EffectUpdate removeEffects(int entity){return offer(new EffectUpdate(sourceEpoch,entity,0,1,false));}
        synchronized EffectUpdate resetEffects(){modernParticles.clear();return offer(new EffectUpdate(++sourceEpoch,0,0,2,false));}
        private EffectUpdate offer(EffectUpdate update){pendingEffects.offer(update);return update;}
        /** Only the queued Minecraft callback may publish into movement's effect state. */
        void applyEffect(EffectUpdate update,Object world) {
            pendingEffects.remove(update);
            if(update.epoch<appliedEpoch)return; // A dispatched reset already superseded this world generation.
            if(appliedEpoch!=update.epoch || update.kind==2) {
                flightEffects.clear();effectWorld=null;appliedEpoch=update.epoch;
            }
            if(update.kind==2)return; // Bind only after the native respawn has installed its world.
            if(effectWorld==null)effectWorld=world;
            if(effectWorld!=world)return;
            if(update.kind==1){flightEffects.remove(update.entity);return;}
            Integer old=flightEffects.get(update.entity);int value=old==null?0:old;
            value=update.add?value|update.mask:value&~update.mask;
            if(value==0)flightEffects.remove(update.entity);else flightEffects.put(update.entity,value);
        }
    }
    public static final class Visual {
        public final String kind;
        final int sourceVersion;
        public volatile int attached=-1;
        Visual(String kind){this(kind,0);}
        Visual(String kind,int sourceVersion){this.kind=kind;this.sourceVersion=sourceVersion;}
    }
}
