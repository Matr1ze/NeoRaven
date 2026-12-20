package xyz.daikirai.via.modern;

import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.protocol.ProtocolPathEntry;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.protocol.version.VersionType;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class ViaVersions {
   private static volatile List<ProtocolVersion> cache;

   private ViaVersions() {
   }

   public static ProtocolVersion nativeVersion() {
      return ProtocolVersion.v1_8;
   }

   public static List<ProtocolVersion> selectable() {
      if (!ViaClient.ready()) {
         return Collections.emptyList();
      }

      List<ProtocolVersion> list = cache;
      if (list != null) {
         return list;
      }

      List<ProtocolVersion> out = new ArrayList<>();

      for (ProtocolVersion version : ProtocolVersion.getProtocols()) {
         if (version.isKnown() && (version.equals(nativeVersion()) || reachable(version))) {
            out.add(version);
         }
      }

      out.sort(Collections.reverseOrder());
      cache = list = Collections.unmodifiableList(out);
      return list;
   }

   public static boolean reachable(ProtocolVersion version) {
      try {
         return version.equals(nativeVersion()) || Via.getManager().getProtocolManager().getProtocolPath(nativeVersion(), version) != null;
      } catch (RuntimeException e) {
         return false;
      }
   }

   public static String describePath(ProtocolVersion version) {
      if (version == null) {
         return "-";
      }

      if (version.equals(nativeVersion())) {
         return "native";
      }

      try {
         List<ProtocolPathEntry> path = Via.getManager().getProtocolManager().getProtocolPath(nativeVersion(), version);
         if (path == null) {
            return "NO PATH (via state "
               + (Via.getManager().isInitialized() ? "initialized" : "not initialized")
               + ", backends registered: "
               + backendCount()
               + ")";
         }

         StringBuilder out = new StringBuilder(nativeVersion().getName());

         for (ProtocolPathEntry entry : path) {
            out.append(" -> ").append(entry.outputProtocolVersion().getName());
         }

         return out.toString();
      } catch (Throwable t) {
         return "path lookup failed: " + t;
      }
   }

   private static int backendCount() {
      try {
         return Via.getManager().getProtocolManager().getProtocols().size();
      } catch (Throwable t) {
         return -1;
      }
   }

   public static ProtocolVersion parse(String name) {
      if (name != null && !name.isEmpty()) {
         for (ProtocolVersion version : selectable()) {
            if (version.getName().equalsIgnoreCase(name)) {
               return version;
            }
         }

         ProtocolVersion closest = ProtocolVersion.getClosest(name);
         return closest != null && closest.isKnown() && reachable(closest) ? closest : null;
      } else {
         return null;
      }
   }

   public static ProtocolVersion fromServerProtocol(int protocol) {
      if (protocol == nativeVersion().getVersion()) {
         return null;
      }

      if (ProtocolVersion.isRegistered(VersionType.RELEASE, protocol)) {
         ProtocolVersion version = ProtocolVersion.getProtocol(VersionType.RELEASE, protocol);
         if (version.isKnown() && reachable(version)) {
            return version;
         }
      }

      ProtocolVersion newest = newestRelease();
      return newest != null && protocol > newest.getVersion() && protocol < 1073741824 ? newest : null;
   }

   public static ProtocolVersion newestRelease() {
      for (ProtocolVersion version : selectable()) {
         if (version.getVersionType() == VersionType.RELEASE) {
            return version;
         }
      }

      return null;
   }

   public static String name(ProtocolVersion version) {
      return version == null ? nativeVersion().getName() : version.getName();
   }

   public static String group(ProtocolVersion version) {
      VersionType type = version.getVersionType();
      if (type == VersionType.RELEASE) {
         return "正式版";
      } else {
         return type == VersionType.SPECIAL ? "特殊版本" : "远古版本";
      }
   }
}
