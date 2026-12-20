package xyz.daikirai.music;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UnsupportedEncodingException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.Charset;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;

public final class NeteaseHttp {
   private static final Charset UTF8 = Charset.forName("UTF-8");
   private static final String USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36 Edg/120.0.0.0";
   private static final Map<String, String> COOKIES = new ConcurrentHashMap<>();
   private static volatile String anonymousCookie = "";

   private NeteaseHttp() {
   }

   public static NeteaseHttp.Response weapi(String path, String json) throws Exception {
      Map<String, String> form = NeteaseCrypto.weapi(json);
      String suffix = path.startsWith("/") ? path : "/" + path;
      return post("https://music.163.com/weapi" + suffix, encode(form));
   }

   public static NeteaseHttp.Response post(String url, String form) throws Exception {
      return request("POST", url, form);
   }

   public static NeteaseHttp.Response get(String url) throws Exception {
      return request("GET", url, null);
   }

   private static NeteaseHttp.Response request(String method, String url, String form) throws Exception {
      HttpURLConnection connection = (HttpURLConnection)new URL(url).openConnection();
      connection.setConnectTimeout(8000);
      connection.setReadTimeout(12000);
      connection.setInstanceFollowRedirects(true);
      connection.setRequestMethod(method);
      connection.setRequestProperty(
         "User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36 Edg/120.0.0.0"
      );
      connection.setRequestProperty("Referer", "https://music.163.com");
      connection.setRequestProperty("Accept", "*/*");
      connection.setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8");
      connection.setRequestProperty("X-Real-IP", "116.25.146.177");
      connection.setRequestProperty("X-Forwarded-For", "116.25.146.177");
      String cookie = cookieHeader();
      if (!cookie.isEmpty()) {
         connection.setRequestProperty("Cookie", cookie);
      }

      if (form != null) {
         byte[] bytes = form.getBytes(UTF8);
         connection.setDoOutput(true);
         connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
         connection.setRequestProperty("Content-Length", Integer.toString(bytes.length));
         OutputStream out = connection.getOutputStream();

         try {
            out.write(bytes);
         } finally {
            out.close();
         }
      }

      int status = connection.getResponseCode();
      captureCookies(connection.getHeaderFields());

      InputStream in;
      try {
         in = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
      } catch (Exception e) {
         in = connection.getErrorStream();
      }

      String body = read(in);
      connection.disconnect();
      return new NeteaseHttp.Response(status, body);
   }

   private static String read(InputStream in) {
      if (in == null) {
         return "";
      }

      try {
         ByteArrayOutputStream buffer = new ByteArrayOutputStream();
         byte[] chunk = new byte[8192];

         int read;
         while ((read = in.read(chunk)) > 0) {
            buffer.write(chunk, 0, read);
         }

         return new String(buffer.toByteArray(), UTF8);
      } catch (Exception e) {
         return "";
      } finally {
         try {
            in.close();
         } catch (Exception var13) {
         }
      }
   }

   private static void captureCookies(Map<String, List<String>> headers) {
      if (headers != null) {
         for (Entry<String, List<String>> entry : headers.entrySet()) {
            String name = entry.getKey();
            if (name != null && name.equalsIgnoreCase("Set-Cookie") && entry.getValue() != null) {
               for (String header : entry.getValue()) {
                  store(header);
               }
            }
         }
      }
   }

   public static void store(String header) {
      if (header != null) {
         int semicolon = header.indexOf(59);
         String pair = semicolon >= 0 ? header.substring(0, semicolon) : header;
         int equals = pair.indexOf(61);
         if (equals > 0) {
            String name = pair.substring(0, equals).trim();
            String value = pair.substring(equals + 1).trim();
            if (!name.isEmpty()) {
               if (!value.isEmpty() && !value.equals("deleted")) {
                  COOKIES.put(name, value);
               } else {
                  COOKIES.remove(name);
               }
            }
         }
      }
   }

   public static void storeAll(String raw) {
      if (raw != null && !raw.isEmpty()) {
         for (String part : raw.split(";")) {
            String piece = part.trim();
            int equals = piece.indexOf(61);
            if (equals > 0) {
               COOKIES.put(piece.substring(0, equals).trim(), piece.substring(equals + 1).trim());
            }
         }
      }
   }

   public static boolean hasCookie(String name) {
      return COOKIES.containsKey(name);
   }

   public static String cookieHeader() {
      StringBuilder out = new StringBuilder();
      if (!anonymousCookie.isEmpty()) {
         out.append(anonymousCookie);
      }

      for (Entry<String, String> entry : COOKIES.entrySet()) {
         if (out.length() > 0) {
            out.append("; ");
         }

         out.append(entry.getKey()).append('=').append(entry.getValue());
      }

      if (out.length() > 0) {
         out.append("; ");
      }

      out.append("os=pc; appver=8.9.70; channel=netease;");
      return out.toString();
   }

   public static String csrf() {
      String value = COOKIES.get("__csrf");
      return value == null ? "" : value;
   }

   public static String musicU() {
      return COOKIES.get("MUSIC_U");
   }

   public static boolean loggedIn() {
      return musicU() != null && !musicU().isEmpty();
   }

   public static void setAnonymousCookie(String value) {
      anonymousCookie = value == null ? "" : value;
   }

   public static void logout() {
      COOKIES.remove("MUSIC_U");
      COOKIES.remove("__csrf");
      COOKIES.remove("NMTID");
      COOKIES.remove("MUSIC_A_T");
      COOKIES.remove("MUSIC_R_T");
   }

   public static void clear() {
      COOKIES.clear();
      anonymousCookie = "";
   }

   static String encode(Map<String, String> form) {
      StringBuilder out = new StringBuilder();

      for (Entry<String, String> entry : form.entrySet()) {
         if (out.length() > 0) {
            out.append('&');
         }

         out.append(percent(entry.getKey())).append('=').append(percent(entry.getValue()));
      }

      return out.toString();
   }

   private static String percent(String value) {
      try {
         return URLEncoder.encode(value == null ? "" : value, "UTF-8");
      } catch (UnsupportedEncodingException e) {
         return "";
      }
   }

   public static final class Response {
      public final int status;
      public final String body;

      Response(int status, String body) {
         this.status = status;
         this.body = body == null ? "" : body;
      }

      public boolean ok() {
         return this.status >= 200 && this.status < 300;
      }
   }
}
