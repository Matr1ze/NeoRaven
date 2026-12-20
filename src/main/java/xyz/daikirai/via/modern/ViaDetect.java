package xyz.daikirai.via.modern;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class ViaDetect {
   private static final long KEEP_MS = 300000L;
   private static final Map<String, long[]> CACHE = new ConcurrentHashMap<>();

   private ViaDetect() {
   }

   public static Integer cached(String key) {
      long[] entry = CACHE.get(key);
      return entry != null && System.currentTimeMillis() - entry[1] <= 300000L ? (int)entry[0] : null;
   }

   public static void remember(String key, int protocol) {
      CACHE.put(key, new long[]{protocol, System.currentTimeMillis()});
   }

   public static void forget(String key) {
      CACHE.remove(key);
   }

   public static Integer ping(InetAddress address, int port, String host, int timeoutMs, Integer probe) {
      int announced = probe != null && probe > 0 ? probe : 47;
      ViaClient.debug("ping: {}:{} host={} announcing protocol {}", address.getHostAddress(), port, host, announced);
      long started = System.currentTimeMillis();

      try (Socket socket = new Socket()) {
         socket.connect(new InetSocketAddress(address, port), timeoutMs);
         socket.setSoTimeout(timeoutMs);
         socket.setTcpNoDelay(true);
         OutputStream out = socket.getOutputStream();
         ByteArrayOutputStream handshake = new ByteArrayOutputStream();
         writeVarInt(handshake, 0);
         writeVarInt(handshake, announced);
         writeString(handshake, host == null ? address.getHostAddress() : host);
         handshake.write(port >> 8 & 0xFF);
         handshake.write(port & 0xFF);
         writeVarInt(handshake, 1);
         writeFrame(out, handshake.toByteArray());
         writeFrame(out, new byte[]{0});
         out.flush();
         DataInputStream in = new DataInputStream(socket.getInputStream());
         int length = readVarInt(in);
         ViaClient.debug("ping: reply frame length={} after {} ms", length, System.currentTimeMillis() - started);
         if (length > 0 && length <= 2097152) {
            byte[] frame = new byte[length];
            in.readFully(frame);
            DataInputStream body = new DataInputStream(new ByteArrayInputStream(frame));
            int packetId = readVarInt(body);
            ViaClient.debug("ping: reply packet id=0x{}", Integer.toHexString(packetId));
            if (packetId != 0) {
               return null;
            }

            int jsonLength = readVarInt(body);
            if (jsonLength > 0 && jsonLength <= length) {
               byte[] json = new byte[jsonLength];
               body.readFully(json);
               String text = new String(json, StandardCharsets.UTF_8);
               JsonElement root = new JsonParser().parse(text);
               if (root != null && root.isJsonObject()) {
                  JsonObject object = root.getAsJsonObject();
                  if (object.has("version") && object.get("version").isJsonObject()) {
                     JsonObject version = object.getAsJsonObject("version");
                     if (!version.has("protocol")) {
                        return null;
                     }

                     int protocol = version.get("protocol").getAsInt();
                     String name = version.has("name") ? version.get("name").getAsString() : "?";
                     ViaClient.debug("ping: server says version={} protocol={}", name, protocol);
                     return protocol;
                  } else {
                     return null;
                  }
               } else {
                  return null;
               }
            } else {
               return null;
            }
         } else {
            return null;
         }
      } catch (Exception e) {
         ViaClient.LOGGER.info("Version check of {}:{} failed after {} ms: {}", new Object[]{host, port, System.currentTimeMillis() - started, e.toString()});
         return null;
      }
   }

   private static void writeFrame(OutputStream out, byte[] data) throws IOException {
      ByteArrayOutputStream frame = new ByteArrayOutputStream();
      writeVarInt(frame, data.length);
      frame.write(data);
      out.write(frame.toByteArray());
   }

   private static void writeString(ByteArrayOutputStream out, String value) throws IOException {
      byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
      writeVarInt(out, bytes.length);
      out.write(bytes);
   }

   private static void writeVarInt(ByteArrayOutputStream out, int value) {
      while ((value & -128) != 0) {
         out.write(value & 127 | 128);
         value >>>= 7;
      }

      out.write(value);
   }

   private static int readVarInt(InputStream in) throws IOException {
      int value = 0;

      for (int shift = 0; shift < 35; shift += 7) {
         int b = in.read();
         if (b < 0) {
            throw new IOException("end of stream");
         }

         value |= (b & 127) << shift;
         if ((b & 128) == 0) {
            return value;
         }
      }

      throw new IOException("VarInt too long");
   }
}
