package xyz.daikirai.via.modern;

import com.viaversion.viarewind.protocol.v1_9to1_8.Protocol1_9To1_8;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.libs.gson.JsonElement;
import com.viaversion.viaversion.protocols.v1_8to1_9.packet.ServerboundPackets1_8;
import com.viaversion.viaversion.protocols.v1_8to1_9.packet.ServerboundPackets1_9;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.IChatComponent.Serializer;

final class ViaSignUpdateProtocol {
   private static boolean installed;

   private ViaSignUpdateProtocol() {
   }

   static void install() {
      if (!installed) {
         Protocol1_9To1_8 protocol = Via.getManager().getProtocolManager().getProtocol(Protocol1_9To1_8.class);
         if (protocol == null) {
            throw new IllegalStateException("Missing 1.8 sign translation protocol");
         }

         protocol.registerServerbound(ServerboundPackets1_8.SIGN_UPDATE, ServerboundPackets1_9.SIGN_UPDATE, wrapper -> {
            wrapper.passthrough(Types.BLOCK_POSITION1_8);

            for (int line = 0; line < 4; line++) {
               JsonElement json = wrapper.read(Types.COMPONENT);
               IChatComponent component = Serializer.func_150699_a(json.toString());
               wrapper.write(Types.STRING, component == null ? "" : component.func_150260_c());
            }
         }, true);
         installed = true;
      }
   }
}
