package xyz.daikirai.music;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class NeteaseClient {
   private static final Gson GSON = new Gson();

   private NeteaseClient() {
   }

   public static List<Song> search(String keyword, int limit) throws Exception {
      JsonObject body = new JsonObject();
      body.addProperty("s", keyword);
      body.addProperty("type", 1);
      body.addProperty("limit", limit);
      body.addProperty("offset", 0);
      JsonObject root = weapi("search/get", body);
      List<Song> songs = new ArrayList<>();
      JsonObject result = object(root, "result");
      if (result == null) {
         return songs;
      }

      JsonArray array = array(result, "songs");
      if (array == null) {
         return songs;
      }

      for (JsonElement element : array) {
         Song song = parseSong(element);
         if (song != null) {
            songs.add(song);
         }
      }

      fillMissingCovers(songs);
      return songs;
   }

   public static List<Playlist> personalized(int limit) throws Exception {
      JsonObject body = new JsonObject();
      body.addProperty("limit", limit);
      body.addProperty("offset", 0);
      body.addProperty("total", true);
      body.addProperty("n", 1000);
      JsonObject root = weapi("personalized/playlist", body);
      List<Playlist> playlists = new ArrayList<>();
      JsonArray array = array(root, "result");
      if (array == null) {
         return playlists;
      }

      for (JsonElement element : array) {
         if (playlists.size() >= limit) {
            break;
         }

         Playlist playlist = parsePlaylist(element);
         if (playlist != null) {
            playlists.add(playlist);
         }
      }

      return playlists;
   }

   public static List<Playlist> userPlaylists(long uid, int limit) throws Exception {
      JsonObject body = new JsonObject();
      body.addProperty("uid", uid);
      body.addProperty("limit", limit);
      body.addProperty("offset", 0);
      body.addProperty("includeVideo", true);
      JsonObject root = weapi("user/playlist", body);
      List<Playlist> playlists = new ArrayList<>();
      JsonArray array = array(root, "playlist");
      if (array == null) {
         return playlists;
      }

      for (JsonElement element : array) {
         if (playlists.size() >= limit) {
            break;
         }

         Playlist playlist = parsePlaylist(element);
         if (playlist != null) {
            playlists.add(playlist);
         }
      }

      return playlists;
   }

   public static List<Song> playlistTracks(long playlistId, int limit) throws Exception {
      JsonObject body = new JsonObject();
      body.addProperty("id", playlistId);
      body.addProperty("n", 100000);
      body.addProperty("s", 8);
      JsonObject root = weapi("v6/playlist/detail", body);
      JsonObject playlist = object(root, "playlist");
      List<Song> songs = new ArrayList<>();
      if (playlist == null) {
         return songs;
      }

      JsonArray tracks = array(playlist, "tracks");
      if (tracks != null && tracks.size() > 0) {
         for (JsonElement element : tracks) {
            if (songs.size() >= limit) {
               break;
            }

            Song song = parseSong(element);
            if (song != null) {
               songs.add(song);
            }
         }

         return songs;
      } else {
         JsonArray ids = array(playlist, "trackIds");
         if (ids == null) {
            return songs;
         }

         List<Long> list = new ArrayList<>();

         for (JsonElement element : ids) {
            if (list.size() >= limit) {
               break;
            }

            JsonObject entry = element.isJsonObject() ? element.getAsJsonObject() : null;
            if (entry != null && entry.has("id") && !entry.get("id").isJsonNull()) {
               list.add(entry.get("id").getAsLong());
            }
         }

         return songDetails(list);
      }
   }

   public static List<Song> songDetails(List<Long> ids) throws Exception {
      List<Song> songs = new ArrayList<>();
      if (ids != null && !ids.isEmpty()) {
         for (int start = 0; start < ids.size(); start += 500) {
            int end = Math.min(start + 500, ids.size());
            StringBuilder c = new StringBuilder("[");

            for (int i = start; i < end; i++) {
               if (i > start) {
                  c.append(',');
               }

               c.append("{\"id\":").append(ids.get(i).longValue()).append('}');
            }

            c.append(']');
            JsonObject body = new JsonObject();
            body.addProperty("c", c.toString());
            JsonObject root = weapi("v3/song/detail", body);
            JsonArray array = array(root, "songs");
            if (array != null) {
               for (JsonElement element : array) {
                  Song song = parseSong(element);
                  if (song != null) {
                     songs.add(song);
                  }
               }
            }
         }

         return songs;
      } else {
         return songs;
      }
   }

   public static NeteaseClient.Stream streamUrl(long songId, String level) throws Exception {
      NeteaseClient.Stream first = streamOnce(songId, level == null ? "exhigh" : level);
      return !first.valid() && !"standard".equals(level) ? streamOnce(songId, "standard") : first;
   }

   private static NeteaseClient.Stream streamOnce(long songId, String level) throws Exception {
      JsonObject body = new JsonObject();
      body.addProperty("ids", "[" + songId + "]");
      body.addProperty("level", level);
      body.addProperty("encodeType", "mp3");
      JsonObject root = weapi("song/enhance/player/url/v1", body);
      JsonArray data = array(root, "data");
      if (data != null && data.size() != 0) {
         JsonObject first = data.get(0).isJsonObject() ? data.get(0).getAsJsonObject() : null;
         if (first == null) {
            return new NeteaseClient.Stream("", 0L);
         }

         String url = string(first, "url");
         long time = first.has("time") && !first.get("time").isJsonNull() ? first.get("time").getAsLong() : 0L;
         return new NeteaseClient.Stream(url, time);
      } else {
         return new NeteaseClient.Stream("", 0L);
      }
   }

   public static NeteaseClient.LyricPayload lyrics(long songId) throws Exception {
      JsonObject body = new JsonObject();
      body.addProperty("id", songId);
      body.addProperty("lv", 0);
      body.addProperty("kv", 0);
      body.addProperty("tv", 0);
      body.addProperty("rv", 0);
      body.addProperty("yv", 0);
      JsonObject root = weapi("song/lyric/v1", body);
      return new NeteaseClient.LyricPayload(lyricField(root, "yrc"), lyricField(root, "lrc"), lyricField(root, "tlyric"), lyricField(root, "romalrc"));
   }

   public static Profile account() throws Exception {
      if (!NeteaseHttp.loggedIn()) {
         return null;
      }

      JsonObject root = weapi("w/nuser/account/get", new JsonObject());
      JsonObject profile = object(root, "profile");
      if (profile == null) {
         return null;
      }

      long userId = profile.has("userId") && !profile.get("userId").isJsonNull() ? profile.get("userId").getAsLong() : 0L;
      int vip = profile.has("vipType") && !profile.get("vipType").isJsonNull() ? profile.get("vipType").getAsInt() : 0;
      return new Profile(userId, string(profile, "nickname"), string(profile, "avatarUrl"), vip);
   }

   public static String qrKey() throws Exception {
      JsonObject body = new JsonObject();
      body.addProperty("type", 1);
      JsonObject root = weapi("login/qrcode/unikey", body);
      String key = string(root, "unikey");
      return key.isEmpty() ? null : key;
   }

   public static String qrContent(String unikey) {
      return "https://music.163.com/login?codekey=" + unikey;
   }

   public static int qrCheck(String unikey) throws Exception {
      JsonObject body = new JsonObject();
      body.addProperty("key", unikey);
      body.addProperty("type", 1);
      JsonObject root = weapi("login/qrcode/client/login", body);
      int code = root.has("code") && !root.get("code").isJsonNull() ? root.get("code").getAsInt() : -1;
      if (code == 803) {
         String cookie = string(root, "cookie");
         if (!cookie.isEmpty()) {
            NeteaseHttp.storeAll(cookie);
         }
      }

      return code;
   }

   public static void logout() {
      try {
         JsonObject root = weapi("logout", new JsonObject());
         if (root.has("code") && !root.get("code").isJsonNull()) {
            root.get("code").getAsInt();
         }
      } catch (Exception var1) {
      }

      NeteaseHttp.logout();
   }

   private static JsonObject weapi(String path, JsonObject body) throws Exception {
      String json = GSON.toJson(body);
      String csrf = NeteaseHttp.csrf();
      NeteaseHttp.Response response = NeteaseHttp.weapi(path + "?csrf_token=" + percent(csrf), json);
      if (!response.ok()) {
         throw new IllegalStateException("HTTP " + response.status + " from " + path);
      }

      if (response.body.isEmpty()) {
         return new JsonObject();
      }

      JsonElement parsed = new JsonParser().parse(response.body);
      return parsed.isJsonObject() ? parsed.getAsJsonObject() : new JsonObject();
   }

   private static String percent(String value) {
      try {
         return URLEncoder.encode(value == null ? "" : value, "UTF-8");
      } catch (Exception e) {
         return "";
      }
   }

   private static Song parseSong(JsonElement element) {
      if (element != null && element.isJsonObject()) {
         JsonObject song = element.getAsJsonObject();

         try {
            long id = song.get("id").getAsLong();
            String name = string(song, "name");
            String artist = "";
            JsonArray artists = array(song, "ar");
            if (artists == null) {
               artists = array(song, "artists");
            }

            if (artists != null) {
               artist = joinArtists(artists);
            }

            String album = "";
            String cover = "";
            JsonObject al = object(song, "al");
            if (al == null) {
               al = object(song, "album");
            }

            if (al != null) {
               album = string(al, "name");
               cover = string(al, "picUrl");
            }

            long duration = 0L;
            if (song.has("dt") && !song.get("dt").isJsonNull()) {
               duration = song.get("dt").getAsLong();
            } else if (song.has("duration") && !song.get("duration").isJsonNull()) {
               duration = song.get("duration").getAsLong();
            }

            return new Song(id, name, artist, album, cover, duration);
         } catch (Exception e) {
            return null;
         }
      } else {
         return null;
      }
   }

   private static void fillMissingCovers(List<Song> songs) {
      List<Long> missing = new ArrayList<>();

      for (Song song : songs) {
         if (song.coverUrl.isEmpty() && missing.size() < 50) {
            missing.add(song.id);
         }
      }

      if (!missing.isEmpty()) {
         try {
            List<Song> detailed = songDetails(missing);
            Map<Long, String> covers = new HashMap<>();

            for (Song song : detailed) {
               if (!song.coverUrl.isEmpty()) {
                  covers.put(song.id, song.coverUrl);
               }
            }

            for (int i = 0; i < songs.size(); i++) {
               Song song = songs.get(i);
               String cover = covers.get(song.id);
               if (cover != null && song.coverUrl.isEmpty()) {
                  songs.set(i, new Song(song.id, song.name, song.artist, song.album, cover, song.durationMs));
               }
            }
         } catch (Exception var7) {
         }
      }
   }

   private static Playlist parsePlaylist(JsonElement element) {
      if (element != null && element.isJsonObject()) {
         JsonObject playlist = element.getAsJsonObject();

         try {
            long id = playlist.get("id").getAsLong();
            String name = string(playlist, "name");
            int count = 0;
            if (playlist.has("trackCount") && !playlist.get("trackCount").isJsonNull()) {
               count = playlist.get("trackCount").getAsInt();
            }

            String cover = string(playlist, "picUrl");
            if (cover.isEmpty()) {
               cover = string(playlist, "coverImgUrl");
            }

            return new Playlist(id, name, count, cover);
         } catch (Exception e) {
            return null;
         }
      } else {
         return null;
      }
   }

   private static String joinArtists(JsonArray artists) {
      StringBuilder out = new StringBuilder();

      for (JsonElement element : artists) {
         if (element.isJsonObject()) {
            String name = string(element.getAsJsonObject(), "name");
            if (!name.isEmpty()) {
               if (out.length() > 0) {
                  out.append(" / ");
               }

               out.append(name);
            }
         }
      }

      return out.toString();
   }

   private static String lyricField(JsonObject root, String key) {
      JsonObject node = object(root, key);
      return node == null ? null : emptyToNull(string(node, "lyric"));
   }

   private static String emptyToNull(String value) {
      return value != null && !value.isEmpty() ? value : null;
   }

   private static String string(JsonObject object, String key) {
      if (object != null && object.has(key)) {
         JsonElement value = object.get(key);
         if (value != null && !value.isJsonNull()) {
            try {
               return value.getAsString();
            } catch (Exception e) {
               return "";
            }
         } else {
            return "";
         }
      } else {
         return "";
      }
   }

   private static JsonObject object(JsonObject parent, String key) {
      if (parent != null && parent.has(key)) {
         JsonElement value = parent.get(key);
         return value != null && value.isJsonObject() ? value.getAsJsonObject() : null;
      } else {
         return null;
      }
   }

   private static JsonArray array(JsonObject parent, String key) {
      if (parent != null && parent.has(key)) {
         JsonElement value = parent.get(key);
         return value != null && value.isJsonArray() ? value.getAsJsonArray() : null;
      } else {
         return null;
      }
   }

   static List<String> emptyList() {
      return Collections.emptyList();
   }

   public static final class LyricPayload {
      public final String yrc;
      public final String lrc;
      public final String translation;
      public final String romanisation;

      LyricPayload(String yrc, String lrc, String translation, String romanisation) {
         this.yrc = yrc;
         this.lrc = lrc;
         this.translation = translation;
         this.romanisation = romanisation;
      }
   }

   public static final class Stream {
      public final String url;
      public final long durationMs;

      Stream(String url, long durationMs) {
         this.url = url == null ? "" : url;
         this.durationMs = durationMs;
      }

      public boolean valid() {
         return !this.url.isEmpty();
      }
   }
}
