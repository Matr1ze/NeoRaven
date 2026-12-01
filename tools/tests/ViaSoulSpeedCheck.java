package xyz.daikirai.via.modern;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.viaversion.viaversion.protocols.v1_20_5to1_21.Protocol1_20_5To1_21;
import com.viaversion.viabackwards.protocol.v26_3to26_2.Protocol26_3To26_2;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPackets26_3;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.ai.attributes.ServersideAttributeMap;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.server.S20PacketEntityProperties;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import sun.misc.Unsafe;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.security.Permission;
import java.util.UUID;
import java.util.zip.ZipFile;

/** Real vanilla attributes and the installed Via UUID mapping; no game launch or sockets. */
public final class ViaSoulSpeedCheck {
    private static int assertions;

    public static void main(String[] args) throws Exception {
        System.setSecurityManager(new SecurityManager() {
            @Override public void checkPermission(Permission p) { }
            @Override public void checkConnect(String host, int port) { throw new SecurityException("No sockets"); }
            @Override public void checkListen(int port) { throw new SecurityException("No sockets"); }
            @Override public void checkAccept(String host, int port) { throw new SecurityException("No sockets"); }
        });
        int exit = 0;
        try {
            officialDefinition(args[0]);
            require(ViaModernSoulSpeed.SOUL_SPEED_FEET.equals(Protocol1_20_5To1_21.mapAttributeId(
                    "minecraft:enchantment.soul_speed/feet")), "Production UUID equals installed Via's actual conversion");
            actualAttributes();
            noLocalSpeedMutation();
            actualPackets(args[1]);
            System.out.println("PASS ViaSoulSpeedCheck (" + assertions + " assertions; no sockets opened)");
        } catch (Throwable failure) { failure.printStackTrace(); exit = 1; }
        System.exit(exit);
    }

    private static void officialDefinition(String jar) throws Exception {
        try (ZipFile zip = new ZipFile(jar)) {
            JsonObject definition;
            try (InputStreamReader reader = new InputStreamReader(zip.getInputStream(zip.getEntry(
                    "data/minecraft/enchantment/soul_speed.json")), "UTF-8")) {
                definition = new JsonParser().parse(reader).getAsJsonObject();
            }
            require(definition.getAsJsonArray("slots").size() == 1
                    && "feet".equals(definition.getAsJsonArray("slots").get(0).getAsString()), "Official effect is feet-only");
            JsonObject changed = definition.getAsJsonObject("effects").getAsJsonArray("minecraft:location_changed")
                    .get(0).getAsJsonObject().getAsJsonObject("effect");
            require("minecraft:all_of".equals(changed.get("type").getAsString()), "Both attributes share one activation");
            JsonObject speed = changed.getAsJsonArray("effects").get(0).getAsJsonObject();
            JsonObject efficiency = changed.getAsJsonArray("effects").get(1).getAsJsonObject();
            require("minecraft:movement_speed".equals(speed.get("attribute").getAsString()), "Existing speed bonus is server-side attribute");
            require("minecraft:movement_efficiency".equals(efficiency.get("attribute").getAsString()), "Other official effect is movement efficiency");
            require("minecraft:enchantment.soul_speed".equals(speed.get("id").getAsString())
                    && speed.get("id").equals(efficiency.get("id")), "Both effects use official Soul Speed identifier");
            require("add_value".equals(speed.get("operation").getAsString())
                    && "add_value".equals(efficiency.get("operation").getAsString()), "Both official effects use add-value operation");
            equal(efficiency.get("amount").getAsFloat(), 1.0F, "Default official efficiency is exactly one");
            JsonObject amount = speed.getAsJsonObject("amount");
            equal(amount.get("base").getAsFloat(), 0.0405F, "Official level-one speed amount");
            equal(amount.get("per_level_above_first").getAsFloat(), 0.0105F, "Official per-level speed increment");
            ClassNode living = officialClass(zip, "net/minecraft/world/entity/LivingEntity");
            MethodNode blockFactor = method(living, "getBlockSpeedFactor");
            boolean readsEfficiency = false, usesLerp = false;
            for (AbstractInsnNode instruction : blockFactor.instructions.toArray()) {
                if (instruction instanceof FieldInsnNode)
                    readsEfficiency |= "MOVEMENT_EFFICIENCY".equals(((FieldInsnNode) instruction).name);
                if (instruction instanceof MethodInsnNode) {
                    MethodInsnNode call = (MethodInsnNode) instruction;
                    usesLerp |= "lerp".equals(call.name) && "(FFF)F".equals(call.desc);
                }
            }
            require(readsEfficiency && usesLerp, "Official LivingEntity interpolates block factor toward one using efficiency");
            ClassNode effect = officialClass(zip, "net/minecraft/world/item/enchantment/effects/EnchantmentAttributeEffect");
            MethodNode id = method(effect, "idForSlot");
            boolean slotName = false, suffix = false;
            for (AbstractInsnNode instruction : id.instructions.toArray()) if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                slotName |= "getSerializedName".equals(call.name);
                suffix |= "withSuffix".equals(call.name);
            }
            require(slotName && suffix, "Official effect identifier includes its equipment slot");
        }
    }

    private static void actualAttributes() throws Exception {
        Field singleton = Unsafe.class.getDeclaredField("theUnsafe"); singleton.setAccessible(true);
        EntityPlayerSP player = (EntityPlayerSP) ((Unsafe) singleton.get(null)).allocateInstance(EntityPlayerSP.class);
        ServersideAttributeMap map = new ServersideAttributeMap();
        IAttributeInstance movement = map.registerAttribute(SharedMonsterAttributes.movementSpeed);
        movement.setBaseValue(0.1D);
        Field attributes = EntityLivingBase.class.getDeclaredField("attributeMap"); attributes.setAccessible(true); attributes.set(player, map);
        float[] factors = {0F, .4F, .6F, 1F};
        for (float factor : factors) equal(ViaModernSoulSpeed.speedFactor(player, factor), factor, "Unenchanted factor remains unchanged");
        for (int level = 1; level <= 3; level++) {
            AttributeModifier confirmed = new AttributeModifier(ViaModernSoulSpeed.SOUL_SPEED_FEET,
                    "Unknown synced attribute modifier", (double) (0.0405F + (float) (level - 1) * 0.0105F), 0);
            movement.applyModifier(confirmed);
            double serverSpeed = movement.getAttributeValue();
            for (int tick = 0; tick < 12; tick++) {
                // Same confirmed attribute across normal, sneak, airborne and landing ticks.
                // Those states are intentionally not evidence of server effect activation.
                for (float factor : factors) {
                    equal(ViaModernSoulSpeed.speedFactor(player, factor), factor + 1.0F * (1.0F - factor), "Confirmed effect restores official efficiency");
                    equal(movement.getAttributeValue(), serverSpeed, "No duplicate local speed bonus");
                }
            }
            movement.removeModifier(confirmed);
            for (float factor : factors) equal(ViaModernSoulSpeed.speedFactor(player, factor), factor, "Removal applies immediately without stale local cache");
        }
        AttributeModifier other = new AttributeModifier(UUID.randomUUID(), "Soul speed", .063D, 0);
        movement.applyModifier(other);
        equal(ViaModernSoulSpeed.speedFactor(player, .4F), .4F, "An arbitrary bonus or display name is not Soul Speed");
        movement.removeModifier(other);
        for (int operation : new int[]{0, 1, 2}) for (double amount : new double[]{0D, -1D, Double.NaN, Double.POSITIVE_INFINITY}) {
            AttributeModifier invalid = new AttributeModifier(ViaModernSoulSpeed.SOUL_SPEED_FEET, "invalid", amount, operation);
            movement.applyModifier(invalid);
            equal(ViaModernSoulSpeed.speedFactor(player, .4F), .4F, "Malformed/non-additive modifiers cannot grant efficiency");
            movement.removeModifier(invalid);
        }
        for (int operation : new int[]{1, 2}) {
            AttributeModifier invalid = new AttributeModifier(ViaModernSoulSpeed.SOUL_SPEED_FEET, "invalid", .063D, operation);
            movement.applyModifier(invalid);
            equal(ViaModernSoulSpeed.speedFactor(player, .4F), .4F, "Only the actual default additive modifier is recognized");
            movement.removeModifier(invalid);
        }
        equal(ViaModernSoulSpeed.speedFactor((IAttributeInstance) null, .4F), .4F, "Missing movement-speed attribute preserves original factor");
        equal(movement.getAttributeValue(), .1D, "No lasting change to actual vanilla attribute map");
    }

    private static void noLocalSpeedMutation() throws Exception {
        try (InputStream input = ViaSoulSpeedCheck.class.getClassLoader().getResourceAsStream("xyz/daikirai/via/modern/ViaModernSoulSpeed.class")) {
            ClassNode node = new ClassNode(); new ClassReader(bytes(input)).accept(node, 0);
            for (Object value : node.methods) for (AbstractInsnNode instruction : ((MethodNode) value).instructions.toArray())
                if (instruction instanceof MethodInsnNode) {
                    String name = ((MethodInsnNode) instruction).name;
                    require(!"applyModifier".equals(name) && !"removeModifier".equals(name) && !"setBaseValue".equals(name),
                            "Production helper never changes server-confirmed attributes");
                }
        }
    }

    private static void actualPackets(String config) throws Exception {
        ViaClient.load(new File(config), "soul-speed-attributes-replay");
        require(ViaClient.ready(), "Actual Via bootstrap succeeds offline");
        Class<?> fixtureClass = Class.forName("xyz.daikirai.via.modern.ViaMovementOrderCheck$Fixture");
        Constructor<?> constructor = fixtureClass.getDeclaredConstructor(); constructor.setAccessible(true);
        Object fixture = constructor.newInstance();
        Field channelField = fixtureClass.getDeclaredField("channel"); channelField.setAccessible(true);
        Field userField = fixtureClass.getDeclaredField("user"); userField.setAccessible(true);
        Method close = fixtureClass.getDeclaredMethod("close"); close.setAccessible(true);
        EmbeddedChannel channel = (EmbeddedChannel) channelField.get(fixture);
        UserConnection user = (UserConnection) userField.get(fixture);
        require(ViaNativePlayerState.usesModernTerrainPhysics(user), "Fixture runs the exact-26.3 compatibility path");
        int speedId = Protocol26_3To26_2.MAPPINGS.getAttributeMappings().id("minecraft:movement_speed");
        int efficiencyId = Protocol26_3To26_2.MAPPINGS.getAttributeMappings().id("minecraft:movement_efficiency");
        require(speedId >= 0 && efficiencyId >= 0 && speedId != efficiencyId, "Source attribute IDs come from actual installed server registry mapping");
        IAttributeInstance movement = new ServersideAttributeMap().registerAttribute(SharedMonsterAttributes.movementSpeed);
        try {
            for (boolean active : new boolean[]{true, true, false, true, false}) {
                ByteBuf input = Unpooled.buffer();
                Types.VAR_INT.writePrimitive(input, ClientboundPackets26_3.UPDATE_ATTRIBUTES.getId());
                Types.VAR_INT.writePrimitive(input, 1);
                Types.VAR_INT.writePrimitive(input, 2);
                for (int id : new int[]{speedId, efficiencyId}) {
                    Types.VAR_INT.writePrimitive(input, id);
                    input.writeDouble(id == speedId ? .1D : 0D);
                    Types.VAR_INT.writePrimitive(input, active ? 1 : 0);
                    if (active) {
                        Types.STRING.write(input, "minecraft:enchantment.soul_speed/feet");
                        input.writeDouble(id == speedId ? (double) .0615F : 1D);
                        input.writeByte(0);
                    }
                }
                channel.writeInbound(input);
                channel.runPendingTasks();
                ByteBuf output = (ByteBuf) channel.readInbound();
                require(output != null, "Real Via decoder emits authoritative native properties");
                try {
                    require(Types.VAR_INT.readPrimitive(output) == 0x20, "Exact final native ENTITY_PROPERTIES packet ID");
                    S20PacketEntityProperties packet = new S20PacketEntityProperties();
                    packet.readPacketData(new PacketBuffer(output));
                    require(packet.getEntityId() == 1 && packet.func_149441_d().size() == 1,
                            "Only unsupported modern efficiency is removed; movement speed survives full 26.3->1.8 chain");
                    S20PacketEntityProperties.Snapshot snapshot = packet.func_149441_d().get(0);
                    require("generic.movementSpeed".equals(snapshot.func_151409_a()), "Native parser receives actual movement-speed attribute");
                    equal(snapshot.func_151410_b(), .1D, "Server base movement speed remains unchanged");
                    movement.setBaseValue(snapshot.func_151410_b());
                    movement.removeAllModifiers();
                    for (AttributeModifier modifier : snapshot.func_151408_c()) movement.applyModifier(modifier);
                    require(snapshot.func_151408_c().size() == (active ? 1 : 0), "Default modifier activation/removal survives full decode");
                    if (active) {
                        AttributeModifier modifier = movement.getModifier(ViaModernSoulSpeed.SOUL_SPEED_FEET);
                        require(modifier != null && modifier.getOperation() == 0, "Real native modifier has the exact production-recognized UUID");
                        equal(modifier.getAmount(), (double) .0615F, "Actual server speed amount is not rewritten");
                    }
                    double confirmedSpeed = movement.getAttributeValue();
                    equal(ViaModernSoulSpeed.speedFactor(movement, .4F), active ? 1F : .4F,
                            "Production helper follows actual decoded activation and removal");
                    equal(movement.getAttributeValue(), confirmedSpeed, "Real decoded speed has no extra local multiplier");
                    require(!output.isReadable(), "Native property parser consumes exact translated payload");
                } finally { output.release(); }
                require(channel.readInbound() == null, "One server properties update produces one native packet");
            }
        } finally { close.invoke(fixture); }
    }

    private static ClassNode officialClass(ZipFile zip, String name) throws Exception {
        byte[] code;
        try (InputStream input = zip.getInputStream(zip.getEntry(name + ".class"))) { code = bytes(input); }
        code[6] = 0; code[7] = 52;
        ClassNode result = new ClassNode(); new ClassReader(code).accept(result, ClassReader.SKIP_FRAMES | ClassReader.SKIP_DEBUG); return result;
    }
    private static byte[] bytes(InputStream input) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream(); byte[] buffer = new byte[8192]; int size;
        while ((size = input.read(buffer)) != -1) output.write(buffer, 0, size); return output.toByteArray();
    }
    private static MethodNode method(ClassNode node, String name) {
        for (Object value : node.methods) if (name.equals(((MethodNode) value).name)) return (MethodNode) value;
        throw new AssertionError("Missing official method: " + name);
    }
    private static void equal(float a, float b, String message) { require(Float.floatToIntBits(a) == Float.floatToIntBits(b), message + ": " + a + " != " + b); }
    private static void equal(double a, double b, String message) { require(Double.doubleToLongBits(a) == Double.doubleToLongBits(b), message + ": " + a + " != " + b); }
    private static void require(boolean condition, String message) { assertions++; if (!condition) throw new AssertionError(message); }
}
