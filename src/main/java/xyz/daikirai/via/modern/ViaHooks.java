package xyz.daikirai.via.modern;

import io.netty.channel.Channel;
import io.netty.channel.ChannelHandler;
import java.io.File;
import java.io.IOException;
import java.net.ConnectException;
import java.net.InetAddress;
import javax.crypto.Cipher;
import net.minecraft.client.ClientBrandRetriever;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EnumPlayerModelParts;
import net.minecraft.init.Items;
import net.minecraft.item.EnumAction;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.NetworkManager;
import net.minecraft.util.MovementInput;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.Loader;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class ViaHooks {
   private static final Logger LOGGER = LogManager.getLogger("NeoRaven/Via");
   private static volatile String disabled;

   private ViaHooks() {
   }

   public static String disabledReason() {
      return disabled;
   }

   private static void failed(String what, Throwable t) {
      if (t instanceof LinkageError) {
         if (disabled == null) {
            disabled = "Via 无法加载（" + t.getClass().getSimpleName() + "）";
            LOGGER.error("Cross-version support disabled for this session: the bundled ViaVersion cannot be linked", t);
            notifyPlayer("跨版本已停用", "Via 无法加载，本次游戏按 1.8 连接");
         }
      } else {
         LOGGER.error("Cross-version: {} failed", new Object[]{what, t});
         notifyPlayer("跨版本出错", what + "失败，这次按 1.8 连接");
      }
   }

   private static void notifyPlayer(String title, String message) {
      try {
         ViaConnect.notifyLater(title, message);
      } catch (Throwable var3) {
      }
   }

   public static void onClientTickEnd() {
      if (disabled == null) {
         try {
            ViaClient.onClientTickEnd();
         } catch (Throwable t) {
            failed("结束客户端 tick", t);
         }
      }
   }

   public static int nativeReminderTicks(int original) {
      if (disabled != null) {
         return original;
      }

      try {
         return ViaClient.nativeReminderTicks(original);
      } catch (Throwable failure) {
         failed("读取移动心跳间隔", failure);
         return original;
      }
   }

   public static double nativePositionThreshold(double original) {
      if (disabled != null) {
         return original;
      }

      try {
         return ViaClient.nativePositionThreshold(original);
      } catch (Throwable failure) {
         failed("读取移动发包阈值", failure);
         return original;
      }
   }

   public static boolean usesModernCollisionShapes() {
      if (disabled != null) {
         return false;
      }

      try {
         return ViaClient.usesModernCollisionShapes();
      } catch (Throwable failure) {
         failed("读取现代碰撞兼容状态", failure);
         return false;
      }
   }

   public static int nativeMovementPhysicsMode(EntityLivingBase entity) {
      if (disabled != null) {
         return 0;
      }

      try {
         return Minecraft.func_71410_x().field_71439_g != entity ? 0 : ViaClient.nativeMovementPhysicsMode();
      } catch (Throwable failure) {
         failed("读取现代移动兼容状态", failure);
         return 0;
      }
   }

   public static boolean nativeBubbleColumnPhysics(EntityLivingBase entity) {
      if (disabled == null && entity instanceof EntityPlayerSP) {
         try {
            Minecraft client = Minecraft.func_71410_x();
            if (client == null) {
               return false;
            }

            EntityPlayerSP player = client.field_71439_g;
            ViaSession session = ViaClient.currentSession();
            return player != null
               && player == entity
               && !player.field_71075_bZ.field_75100_b
               && !player.func_70115_ae()
               && session != null
               && ViaBubbleColumnProtocol.active(session.user);
         } catch (Throwable failure) {
            failed("读取气泡柱兼容状态", failure);
            return false;
         }
      } else {
         return false;
      }
   }

   public static boolean nativeBubbleColumnEffectsAfterTravel(EntityLivingBase entity) {
      if (!nativeBubbleColumnPhysics(entity)) {
         return false;
      }

      ViaSession session = ViaClient.currentSession();
      return session != null && ViaBubbleColumnProtocol.effectsAfterTravel(session.user);
   }

   public static double nativeBubbleColumnInset(EntityLivingBase entity) {
      ViaSession session = ViaClient.currentSession();
      return ViaBubbleColumnProtocol.inset(session == null ? null : session.user);
   }

   public static boolean nativeBubbleColumnOpenSurface(EntityLivingBase entity) {
      ViaSession session = ViaClient.currentSession();
      return session != null && ViaBubbleColumnProtocol.openSurfacePredicate(session.user);
   }

   public static boolean nativeModernTerrainPhysics(EntityLivingBase entity) {
      if (disabled != null) {
         return false;
      }

      try {
         EntityPlayerSP player = Minecraft.func_71410_x().field_71439_g;
         return player != null && player == entity && !player.field_71075_bZ.field_75100_b && !player.func_70115_ae() && ViaClient.usesModernTerrainPhysics();
      } catch (Throwable failure) {
         failed("读取地形与流体兼容状态", failure);
         return false;
      }
   }

   public static boolean nativeSneakSlowdown(MovementInput input, boolean previousSneak, boolean currentSneak) {
      if (disabled != null) {
         return currentSneak;
      }

      try {
         EntityPlayerSP player = Minecraft.func_71410_x().field_71439_g;
         if (player != null && player.field_71158_b == input && !player.field_71075_bZ.field_75100_b && !player.func_70115_ae()) {
            Boolean modernSlow = ViaModernSwimmingState.slowInput(player);
            if (modernSlow != null) {
               return modernSlow;
            } else {
               return ViaClient.usesModernSneakTiming() ? previousSneak : currentSneak;
            }
         } else {
            return currentSneak;
         }
      } catch (Throwable failure) {
         failed("同步现代蹲伏减速时序", failure);
         return currentSneak;
      }
   }

   public static void onNativePlayerTick(EntityPlayerSP player) {
      if (disabled == null) {
         try {
            Minecraft minecraft = Minecraft.func_71410_x();
            if (minecraft.field_71439_g != player) {
               return;
            }

            GameSettings keys = minecraft.field_71474_y;
            int flags = (keys.field_74351_w.func_151470_d() ? 1 : 0)
               | (keys.field_74368_y.func_151470_d() ? 2 : 0)
               | (keys.field_74370_x.func_151470_d() ? 4 : 0)
               | (keys.field_74366_z.func_151470_d() ? 8 : 0)
               | (keys.field_74314_A.func_151470_d() ? 16 : 0)
               | (keys.field_74311_E.func_151470_d() ? 32 : 0)
               | (keys.field_151444_V.func_151470_d() ? 64 : 0);
            ViaClient.captureNativeInput(flags, player, player.field_70123_F);
         } catch (Throwable failure) {
            failed("同步原生玩家输入", failure);
         }
      }
   }

   public static void onNativeUseItem(EntityPlayer player) {
      if (disabled == null) {
         try {
            Minecraft minecraft = Minecraft.func_71410_x();
            if (!minecraft.func_152345_ab() || minecraft.field_71439_g != player) {
               return;
            }

            ViaClient.captureNativeUseRotation(player.field_70177_z, player.field_70125_A);
         } catch (Throwable failure) {
            failed("同步右键交互视角", failure);
         }
      }
   }

   public static Object nativeInteractionSessionIdentity(EntityPlayer player) {
      if (disabled == null && player != null) {
         try {
            Minecraft minecraft = Minecraft.func_71410_x();
            return minecraft.field_71439_g == player && minecraft.func_152345_ab() ? ViaClient.nativeInteractionSessionIdentity() : null;
         } catch (Throwable failure) {
            failed("读取现代交互兼容状态", failure);
            return null;
         }
      } else {
         return null;
      }
   }

   public static boolean nativeModernInteractionPackets(EntityPlayerSP player) {
      return nativeInteractionSessionIdentity(player) != null;
   }

   public static void onNativeAttack(EntityPlayer player) {
      if (nativeInteractionSessionIdentity(player) != null) {
         try {
            ViaClient.finishNativeAttack();
         } catch (Throwable failure) {
            failed("同步普通攻击挥手顺序", failure);
         }
      }
   }

   public static void onNativeSpearAttack(EntityPlayer player) {
      if (nativeInteractionSessionIdentity(player) != null) {
         try {
            ViaClient.sendNativeSpearAttack();
         } catch (Throwable failure) {
            failed("发送现代长矛刺击", failure);
         }
      }
   }

   public static boolean nativeCosmeticSwordBlock(EntityPlayer player, ItemStack stack) {
      if (stack != null && nativeInteractionSessionIdentity(player) != null) {
         Item item = stack.func_77973_b();
         return (
               item == Items.field_151041_m
                  || item == Items.field_151052_q
                  || item == Items.field_151040_l
                  || item == Items.field_151010_B
                  || item == Items.field_151048_u
            )
            && stack.func_77975_n() == EnumAction.BLOCK
            && !ViaModernItemUsePhysics.hasTranslatedIdentity(stack);
      } else {
         return false;
      }
   }

   public static void start(File folder, String clientVersion) {
      try {
         boolean viaForge = Loader.isModLoaded("viaforge");
         ViaClient.helloSource = () -> {
            GameSettings settings = Minecraft.func_71410_x().field_71474_y;
            int parts = 0;

            for (EnumPlayerModelParts part : settings.func_178876_d()) {
               parts |= part.func_179327_a();
            }

            return new ViaClient.Hello(
               settings.field_74363_ab,
               settings.field_151451_c,
               settings.field_74343_n.func_151428_a(),
               settings.field_74344_o,
               parts,
               ClientBrandRetriever.getClientModName()
            );
         };
         ViaClient.start(folder, clientVersion, viaForge);
      } catch (Throwable t) {
         failed("启动跨版本", t);
      }
   }

   public static void noteServerData(ServerData data) {
      if (disabled == null) {
         try {
            ViaConnect.noteServerData(data);
         } catch (Throwable t) {
            failed("记录服务器", t);
         }
      }
   }

   public static void prepare(Object screen, String host, int port) {
      if (disabled == null) {
         try {
            ViaConnect.prepare(screen, host, port);
         } catch (Throwable t) {
            failed("准备连接", t);
         }
      }
   }

   public static NetworkManager connectFromScreen(InetAddress address, int port, boolean nativeTransport) throws IOException {
      Object target = null;
      boolean cancelled = false;
      if (disabled == null) {
         try {
            target = ViaConnect.decideForScreen(address, port);
            cancelled = ViaConnect.screenCancelled();
         } catch (Throwable t) {
            target = null;
            failed("选择版本", t);
         }
      }

      if (cancelled) {
         throw new ConnectException("Connection cancelled");
      } else {
         return target == null ? NetworkManager.func_181124_a(address, port, nativeTransport) : ViaConnect.open(target, address, port, nativeTransport);
      }
   }

   public static void pinging(ServerData server) {
      if (disabled == null) {
         try {
            ViaConnect.pinging(server);
         } catch (Throwable t) {
            failed("服务器列表 ping", t);
         }
      }
   }

   public static NetworkManager connectForPing(InetAddress address, int port, boolean nativeTransport) {
      Object target = null;
      if (disabled == null) {
         try {
            target = ViaConnect.decideForPing();
         } catch (Throwable t) {
            target = null;
            failed("服务器列表 ping", t);
         }
      }

      return target == null ? NetworkManager.func_181124_a(address, port, nativeTransport) : ViaConnect.open(target, address, port, nativeTransport);
   }

   public static String connectingLine(boolean connected) {
      if (disabled != null) {
         return "";
      }

      try {
         if (!connected && ViaConnect.stage != null) {
            return ViaConnect.stage;
         } else {
            return ViaConnect.connecting == null ? "" : "Via " + ViaVersions.name(ViaConnect.connecting);
         }
      } catch (Throwable t) {
         return "";
      }
   }

   public static String connectingStage() {
      if (disabled != null) {
         return null;
      }

      try {
         return ViaConnect.stage;
      } catch (Throwable t) {
         return null;
      }
   }

   public static String loginStage(NetworkManager manager) {
      if (disabled == null && manager != null) {
         try {
            return ViaClient.loginStage(manager.channel());
         } catch (Throwable t) {
            return null;
         }
      } else {
         return null;
      }
   }

   public static NetworkManager bind(NetworkManager manager) {
      if (disabled != null) {
         return manager;
      }

      try {
         return ViaConnect.bind(manager);
      } catch (Throwable t) {
         failed("记录连接版本", t);
         return manager;
      }
   }

   public static void inject(Channel channel, Object networkManager) {
      if (disabled == null) {
         try {
            ViaClient.inject(channel, networkManager);
         } catch (Throwable t) {
            failed("启动转换", t);
         }
      }
   }

   public static void afterCompression(Channel channel) {
      if (disabled == null) {
         try {
            ViaClient.afterCompression(channel);
         } catch (Throwable t) {
            failed("调整压缩顺序", t);
         }
      }
   }

   public static boolean legacyEncryption(Channel channel) {
      if (disabled != null) {
         return false;
      }

      try {
         return ViaClient.legacyEncryption(channel);
      } catch (Throwable t) {
         failed("1.6.4 加密", t);
         return false;
      }
   }

   public static void enableLegacyEncryption(Channel channel, Cipher decrypt, ChannelHandler encoder) {
      ViaClient.enableLegacyEncryption(channel, decrypt, encoder);
   }

   public static boolean skipLegacySessionJoin(Channel channel) {
      if (disabled != null) {
         return false;
      }

      try {
         return ViaClient.skipLegacySessionJoin(channel);
      } catch (Throwable t) {
         failed("旧版本登录", t);
         return false;
      }
   }

   public static boolean clientPlacesSounds() {
      if (disabled != null) {
         return false;
      }

      try {
         return ViaClient.clientPlacesSounds();
      } catch (Throwable t) {
         if (t instanceof LinkageError) {
            failed("放置音效", t);
         }

         return false;
      }
   }

   public static void placeSound(World world, double x, double y, double z, String sound, float volume, float pitch) {
      if (world.field_72995_K && clientPlacesSounds()) {
         world.func_72980_b(x, y, z, sound, volume, pitch, false);
      } else {
         world.func_72908_a(x, y, z, sound, volume, pitch);
      }
   }

   public static int chatLimit(int vanilla) {
      if (disabled != null) {
         return vanilla;
      }

      try {
         return ViaClient.chatLimit(vanilla);
      } catch (Throwable t) {
         if (t instanceof LinkageError) {
            failed("聊天长度", t);
         }

         return vanilla;
      }
   }

   public static String debugLine() {
      if (disabled != null) {
         return null;
      }

      try {
         return ViaClient.debugLine();
      } catch (Throwable t) {
         if (t instanceof LinkageError) {
            failed("F3 信息", t);
         }

         return null;
      }
   }
}
