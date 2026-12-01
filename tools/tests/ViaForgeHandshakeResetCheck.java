package xyz.daikirai.via.modern;

import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.AttributeKey;
import java.lang.reflect.Field;
import net.minecraftforge.fml.common.network.handshake.FMLHandshakeMessage;

/** Exercises the 1.8.9 client reset path using Forge's already-created Netty state key. */
public final class ViaForgeHandshakeResetCheck {
    private static int assertions;

    public static void main(String[] args) throws Exception {
        Class<?> handler = Class.forName("net.minecraftforge.fml.common.network.handshake.HandshakeMessageHandler");
        Field field = handler.getDeclaredField("STATE");
        field.setAccessible(true);
        AttributeKey<?> key = (AttributeKey<?>) field.get(null);
        Class<?> clientState = Class.forName("net.minecraftforge.fml.common.network.handshake.FMLHandshakeClientState");
        Class<?> serverState = Class.forName("net.minecraftforge.fml.common.network.handshake.FMLHandshakeServerState");
        EmbeddedChannel channel = new EmbeddedChannel();
        try {
            set(channel, key, clientState, "WAITINGSERVERCOMPLETE");
            require(ViaForgeHandshakeReset.resetClientHandshake(channel.pipeline().firstContext(),
                    new FMLHandshakeMessage.HandshakeReset(), clientState, key), "Client reset is consumed");
            require("HELLO".equals(get(channel, key).name()), "Client state accepts a fresh backend handshake");

            set(channel, key, serverState, "WAITINGCACK");
            require(!ViaForgeHandshakeReset.resetClientHandshake(channel.pipeline().firstContext(),
                    new FMLHandshakeMessage.HandshakeReset(), serverState, key), "Server-side reset stays with Forge");
            require("WAITINGCACK".equals(get(channel, key).name()), "Server state is not rewritten");

            require(!ViaForgeHandshakeReset.resetClientHandshake(channel.pipeline().firstContext(),
                    new FMLHandshakeMessage.ServerHello(), clientState, key), "Ordinary handshake messages stay with Forge");
            require("HELLO".equals(get(channel, key).name()), "Ignored message leaves client state unchanged");
            System.out.println("PASS ViaForgeHandshakeResetCheck (" + assertions + " assertions; reuses Forge state key)");
        } finally {
            channel.finish();
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void set(EmbeddedChannel channel, AttributeKey<?> key, Class<?> state, String name) {
        channel.attr((AttributeKey) key).set(Enum.valueOf((Class) state, name));
    }

    private static Enum<?> get(EmbeddedChannel channel, AttributeKey<?> key) {
        return (Enum<?>) channel.attr(key).get();
    }

    private static void require(boolean condition, String message) {
        assertions++;
        if (!condition) throw new AssertionError(message);
    }
}
