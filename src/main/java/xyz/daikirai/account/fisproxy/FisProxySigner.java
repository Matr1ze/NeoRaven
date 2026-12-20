package xyz.daikirai.account.fisproxy;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Locale;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

public final class FisProxySigner {
   public static final String CANONICAL_PREFIX = "FISPROXY-REQUEST-V2";
   private static final char[] HEX = "0123456789ABCDEF".toCharArray();

   private FisProxySigner() {
   }

   public static String b64url(byte[] data) {
      return Base64.getUrlEncoder().withoutPadding().encodeToString(data);
   }

   public static byte[] b64urlDecode(String value) {
      return Base64.getUrlDecoder().decode(value);
   }

   public static String sha256B64Url(byte[] body) {
      try {
         return b64url(MessageDigest.getInstance("SHA-256").digest(body));
      } catch (Exception e) {
         throw new IllegalStateException("SHA-256 is required", e);
      }
   }

   public static String normalizeContentType(String value) {
      String text = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
      text = text.replaceAll("\\s*;\\s*", ";");
      return text.replaceAll("\\s*=\\s*", "=");
   }

   public static String canonicalRequest(
      String aud,
      String subject,
      String credentialId,
      String admissionId,
      String clientId,
      String sequence,
      String timestamp,
      String method,
      String target,
      String contentType,
      String contentLength,
      String idempotencyKey,
      String bodySha256
   ) {
      return String.join(
         "\n",
         "FISPROXY-REQUEST-V2",
         aud == null ? "" : aud,
         subject == null ? "" : subject,
         credentialId == null ? "" : credentialId,
         admissionId == null ? "" : admissionId,
         clientId == null ? "" : clientId,
         sequence,
         timestamp,
         method,
         target,
         normalizeContentType(contentType),
         contentLength,
         idempotencyKey == null ? "" : idempotencyKey,
         bodySha256
      );
   }

   public static String signRequest(String requestKey, String canonical) {
      try {
         Mac mac = Mac.getInstance("HmacSHA256");
         mac.init(new SecretKeySpec(b64urlDecode(requestKey), "HmacSHA256"));
         return b64url(mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8)));
      } catch (Exception e) {
         throw new IllegalStateException("HMAC-SHA256 is required", e);
      }
   }

   public static String formatSequence(long value) {
      if (value < 0L) {
         throw new ArithmeticException("admission sequence exhausted");
      } else {
         return Long.toString(value);
      }
   }

   public static JsonObject parseAdmissionPayload(String token) {
      if (token == null) {
         throw new IllegalArgumentException("invalid admission token");
      }

      String[] parts = token.split("\\.", -1);
      if (parts.length == 3 && "a2".equals(parts[0]) && !parts[1].isEmpty() && !parts[2].isEmpty()) {
         JsonObject payload;
         try {
            String json = new String(b64urlDecode(parts[1]), StandardCharsets.UTF_8);
            payload = new JsonParser().parse(json).getAsJsonObject();
         } catch (RuntimeException e) {
            throw new IllegalArgumentException("invalid admission payload", e);
         }

         Long version = asLong(payload.get("version"));
         if (version != null && version == 2L) {
            String[] required = new String[]{"version", "aud", "admissionId", "subject", "credentialId", "clientId", "serverEpoch", "expiresAt"};

            for (String key : required) {
               if (!payload.has(key)) {
                  throw new IllegalArgumentException("invalid admission payload");
               }
            }

            return payload;
         } else {
            throw new IllegalArgumentException("unsupported admission version");
         }
      } else {
         throw new IllegalArgumentException("invalid admission token");
      }
   }

   public static String quote(String value) {
      byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
      StringBuilder result = new StringBuilder(bytes.length);

      for (byte raw : bytes) {
         int character = raw & 255;
         if (isUnreserved(character)) {
            result.append((char)character);
         } else {
            result.append('%');
            result.append(HEX[character >>> 4]);
            result.append(HEX[character & 15]);
         }
      }

      return result.toString();
   }

   private static boolean isUnreserved(int character) {
      return character >= 65 && character <= 90
         || character >= 97 && character <= 122
         || character >= 48 && character <= 57
         || character == 45
         || character == 46
         || character == 95
         || character == 126;
   }

   public static Long asLong(JsonElement value) {
      if (value != null && value.isJsonPrimitive()) {
         JsonPrimitive primitive = value.getAsJsonPrimitive();
         if (primitive.isBoolean()) {
            return null;
         }

         if (primitive.isNumber()) {
            try {
               double number = primitive.getAsDouble();
               return number == Math.rint(number) && !Double.isInfinite(number) ? primitive.getAsLong() : null;
            } catch (RuntimeException e) {
               return null;
            }
         } else {
            try {
               return Long.parseLong(primitive.getAsString().trim());
            } catch (RuntimeException e) {
               return null;
            }
         }
      } else {
         return null;
      }
   }
}
