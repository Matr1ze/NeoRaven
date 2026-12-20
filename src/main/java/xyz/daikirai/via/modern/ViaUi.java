package xyz.daikirai.via.modern;

import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.multiplayer.ServerData;

public final class ViaUi {
   private static final int NATIVE_PROTOCOL = 47;
   private static volatile int revision;

   private ViaUi() {
   }

   public static int revision() {
      return revision;
   }

   public static void setGlobal(String choice) {
      ViaSettings.setGlobal(choice);
      revision++;
   }

   public static void setOverride(String address, String choice) {
      ViaSettings.setOverride(address, choice);
      ViaDetect.forget(ViaSettings.key(address));
      revision++;
   }

   public static String label(String choice) {
      if (choice == null) {
         return "跟随全局";
      } else if ("auto".equals(choice)) {
         return "自动";
      } else {
         return "native".equals(choice) ? "1.8 原生" : choice;
      }
   }

   public static String globalLabel() {
      return label(ViaSettings.global());
   }

   public static String serverLabel(String address) {
      String own = ViaSettings.override(address);
      return own != null ? label(own) : "跟随全局 · " + globalLabel();
   }

   public static String status() {
      String off = ViaHooks.disabledReason();
      if (off != null) {
         return off;
      }

      try {
         switch (ViaClient.state()) {
            case READY:
               return null;
            case LOADING:
               return "Via 加载中…";
            case OFF:
               return "Via 未启动";
            default:
               return ViaClient.problem() != null ? ViaClient.problem() : "Via 不可用";
         }
      } catch (Throwable t) {
         return "Via 不可用";
      }
   }

   public static boolean compatible(ServerData data) {
      if (data != null && data.field_82821_f != 47) {
         try {
            String mode = ViaConnect.pingMode(data);
            return !"auto".equals(mode) ? false : ViaClient.ready() && ViaVersions.fromServerProtocol(data.field_82821_f) != null;
         } catch (Throwable t) {
            return false;
         }
      } else {
         return true;
      }
   }

   public static String badge(ServerData data) {
      if (data != null && data.field_78844_e >= 0L) {
         try {
            String mode = ViaConnect.pingMode(data);
            if (mode == null || "native".equals(mode)) {
               return null;
            }

            if ("auto".equals(mode)) {
               if (data.field_82821_f != 47 && ViaClient.ready()) {
                  ProtocolVersion version = ViaVersions.fromServerProtocol(data.field_82821_f);
                  return version == null ? null : "Via " + version.getName();
               } else {
                  return null;
               }
            } else {
               return data.field_82821_f == 47 ? "Via " + mode : null;
            }
         } catch (Throwable t) {
            return null;
         }
      } else {
         return null;
      }
   }

   public static Map<String, List<ViaUi.Choice>> versionGroups() {
      Map<String, List<ViaUi.Choice>> groups = new LinkedHashMap<>();
      groups.put("正式版", new ArrayList<>());
      groups.put("远古版本", new ArrayList<>());
      groups.put("特殊版本", new ArrayList<>());

      try {
         for (ProtocolVersion version : ViaVersions.selectable()) {
            boolean own = version.equals(ViaVersions.nativeVersion());
            String detail = own ? "原生 · 不转换" : "协议 " + version.getOriginalVersion();
            groups.get(ViaVersions.group(version)).add(new ViaUi.Choice(own ? "native" : version.getName(), version.getName(), detail));
         }
      } catch (Throwable t) {
         return Collections.emptyMap();
      }

      groups.values().removeIf(List::isEmpty);
      return groups;
   }

   public static String resolve(String typed) {
      if (typed != null && !typed.trim().isEmpty()) {
         String wanted = typed.trim();

         for (List<ViaUi.Choice> group : versionGroups().values()) {
            for (ViaUi.Choice choice : group) {
               if (choice.label.equalsIgnoreCase(wanted)) {
                  return choice.choice;
               }
            }
         }

         try {
            ProtocolVersion version = ViaVersions.parse(wanted);
            if (version == null) {
               return null;
            } else {
               return version.equals(ViaVersions.nativeVersion()) ? "native" : version.getName();
            }
         } catch (Throwable t) {
            return null;
         }
      } else {
         return null;
      }
   }

   public static int versionCount() {
      try {
         return ViaVersions.selectable().size();
      } catch (Throwable t) {
         return 0;
      }
   }

   public static final class Choice {
      public final String choice;
      public final String label;
      public final String detail;

      Choice(String choice, String label, String detail) {
         this.choice = choice;
         this.label = label;
         this.detail = detail;
      }
   }
}
