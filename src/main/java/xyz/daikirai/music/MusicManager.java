package xyz.daikirai.music;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import xyz.daikirai.client.ClientConfig;

public final class MusicManager {
   private static final MusicManager INSTANCE = new MusicManager();
   private final AudioEngine engine = new AudioEngine();
   private final ExecutorService io = Executors.newFixedThreadPool(3, new ThreadFactory() {
      @Override
      public Thread newThread(Runnable runnable) {
         Thread thread = new Thread(runnable, "neoraven-music-io");
         thread.setDaemon(true);
         return thread;
      }
   });
   private final ScheduledExecutorService poller = Executors.newSingleThreadScheduledExecutor(new ThreadFactory() {
      @Override
      public Thread newThread(Runnable runnable) {
         Thread thread = new Thread(runnable, "neoraven-music-qr");
         thread.setDaemon(true);
         return thread;
      }
   });
   private final Random random = new Random();
   private final List<Song> queue = Collections.synchronizedList(new ArrayList<>());
   private volatile Song current;
   private volatile int cursor = -1;
   private volatile boolean loading;
   private volatile long pausedSince;
   private volatile float downloadProgress;
   private volatile String playbackError;
   private volatile MusicManager.Repeat repeat = MusicManager.Repeat.ALL;
   private volatile boolean shuffle;
   private volatile boolean coverFlow;
   private volatile boolean autoCleanCache;
   private volatile int cacheLimitMb = 512;
   private final List<String> searchHistory = new ArrayList<>();
   private static final int SEARCH_HISTORY_MAX = 8;
   private volatile long lastSearchHistoryAt;
   private volatile long playSerial;
   private volatile String streamLevel = "exhigh";
   private volatile List<LyricLine> lyrics = Collections.emptyList();
   private volatile boolean lyricsLoading;
   private volatile long lyricsSongId = -1L;
   private volatile List<Playlist> home = Collections.emptyList();
   private volatile boolean homeLoading;
   private volatile List<Playlist> myPlaylists = Collections.emptyList();
   private volatile boolean myPlaylistsLoading;
   private volatile List<Song> playlistTracks = Collections.emptyList();
   private volatile String playlistTitle = "";
   private volatile long playlistId = -1L;
   private volatile boolean playlistLoading;
   private volatile List<Song> searchResults = Collections.emptyList();
   private volatile String searchQuery = "";
   private volatile boolean searching;
   private volatile String searchError;
   private volatile long searchSerial;
   private volatile Profile profile;
   private volatile boolean profileLoading;
   private volatile MusicManager.QrState qrState = MusicManager.QrState.IDLE;
   private volatile boolean[][] qrMatrix;
   private volatile long qrCreatedAt;
   private volatile String qrError;
   private volatile String sessionError;
   private volatile float lyricScale = 1.0F;
   private volatile boolean lyricAnimation = true;
   private volatile boolean coverTint = true;
   public final MusicManager.Lyrics3DSettings lyrics3d = new MusicManager.Lyrics3DSettings();
   private boolean settingsLoaded;

   private MusicManager() {
      this.engine.setListener(new AudioEngine.Listener() {
         @Override
         public void onTrackEnded() {
            MusicManager.this.handleTrackEnded();
         }
      });
   }

   public static MusicManager get() {
      return INSTANCE;
   }

   public AudioEngine engine() {
      return this.engine;
   }

   public Song current() {
      return this.current;
   }

   public boolean isLoadingTrack() {
      return this.loading;
   }

   public float downloadProgress() {
      return this.downloadProgress;
   }

   public String playbackError() {
      return this.playbackError;
   }

   public long positionMs() {
      return this.engine.positionMs();
   }

   public long durationMs() {
      long duration = this.engine.durationMs();
      return duration <= 0L && this.current != null ? this.current.durationMs : duration;
   }

   public boolean isPlaying() {
      return this.engine.isPlaying();
   }

   public void observePlayback() {
      if (this.isPlaying() || this.current == null) {
         this.pausedSince = 0L;
      } else if (this.pausedSince == 0L) {
         this.pausedSince = System.currentTimeMillis();
      }
   }

   public boolean pausedFor(long millis) {
      return this.pausedSince != 0L && System.currentTimeMillis() - this.pausedSince >= millis;
   }

   public MusicManager.Repeat repeat() {
      return this.repeat;
   }

   public void cycleRepeat() {
      this.repeat = this.repeat == MusicManager.Repeat.OFF
         ? MusicManager.Repeat.ALL
         : (this.repeat == MusicManager.Repeat.ALL ? MusicManager.Repeat.ONE : MusicManager.Repeat.OFF);
      this.saveSettings();
   }

   public boolean shuffle() {
      return this.shuffle;
   }

   public void toggleShuffle() {
      this.shuffle = !this.shuffle;
      this.saveSettings();
   }

   public boolean coverFlow() {
      return this.coverFlow;
   }

   public void toggleCoverFlow() {
      this.coverFlow = !this.coverFlow;
      this.saveSettings();
   }

   public boolean autoCleanCache() {
      return this.autoCleanCache;
   }

   public void setAutoCleanCache(boolean value) {
      this.autoCleanCache = value;
      this.saveSettings();
      this.maintainCache();
   }

   public int cacheLimitMb() {
      return this.cacheLimitMb;
   }

   public void setCacheLimitMb(int value) {
      this.cacheLimitMb = Math.max(64, Math.min(8192, value));
      this.saveSettings();
      this.maintainCache();
   }

   public long cacheBytes() {
      File[] files = cacheDir().listFiles();
      long total = 0L;
      if (files != null) {
         for (File file : files) {
            if (file.isFile() && file.getName().endsWith(".mp3")) {
               total += file.length();
            }
         }
      }

      return total;
   }

   public void maintainCache() {
      if (this.autoCleanCache) {
         this.trimCache();
      }
   }

   public void cleanCacheNow() {
      this.trimCache();
   }

   private void trimCache() {
      File[] files = cacheDir().listFiles();
      if (files != null) {
         long limit = this.cacheLimitMb * 1024L * 1024L;
         long total = 0L;
         List<File> tracks = new ArrayList<>();

         for (File file : files) {
            if (file.isFile() && file.getName().endsWith(".mp3")) {
               total += file.length();
               tracks.add(file);
            }
         }

         if (total > limit) {
            Song playing = this.current;
            String keep = playing == null ? null : cachedFile(playing).getAbsolutePath();
            Collections.sort(tracks, new Comparator<File>() {
               public int compare(File a, File b) {
                  return Long.compare(a.lastModified(), b.lastModified());
               }
            });

            for (File file : tracks) {
               if (total <= limit) {
                  break;
               }

               if (keep == null || !file.getAbsolutePath().equals(keep)) {
                  long size = file.length();
                  if (file.delete()) {
                     total -= size;
                  }
               }
            }
         }
      }
   }

   public List<String> searchHistory() {
      synchronized (this.searchHistory) {
         return new ArrayList<>(this.searchHistory);
      }
   }

   public void rememberSearch(String query) {
      String trimmed = query == null ? "" : query.trim();
      if (!trimmed.isEmpty()) {
         long now = System.currentTimeMillis();
         boolean refining = now - this.lastSearchHistoryAt < 4000L;
         synchronized (this.searchHistory) {
            if (!this.searchHistory.isEmpty()) {
               String first = this.searchHistory.get(0);
               if (trimmed.equalsIgnoreCase(first)) {
                  this.lastSearchHistoryAt = now;
                  return;
               }

               if (refining && trimmed.toLowerCase().startsWith(first.toLowerCase())) {
                  this.searchHistory.set(0, trimmed);
                  this.lastSearchHistoryAt = now;
                  this.saveSettings();
                  return;
               }

               if (refining && first.toLowerCase().startsWith(trimmed.toLowerCase())) {
                  this.lastSearchHistoryAt = now;
                  return;
               }
            }

            this.searchHistory.add(0, trimmed);

            while (this.searchHistory.size() > 8) {
               this.searchHistory.remove(this.searchHistory.size() - 1);
            }
         }

         this.lastSearchHistoryAt = now;
         this.saveSettings();
      }
   }

   public void clearSearchHistory() {
      synchronized (this.searchHistory) {
         this.searchHistory.clear();
      }

      this.saveSettings();
   }

   public String streamLevel() {
      return this.streamLevel;
   }

   public void setStreamLevel(String value) {
      this.streamLevel = value;
      this.saveSettings();
   }

   public void play(Song song, List<Song> context) {
      if (song != null) {
         this.queue.clear();
         if (context != null && !context.isEmpty()) {
            this.queue.addAll(context);
         }

         if (this.queue.isEmpty()) {
            this.queue.add(song);
         }

         int position = -1;

         for (int i = 0; i < this.queue.size(); i++) {
            if (this.queue.get(i).id == song.id) {
               position = i;
               break;
            }
         }

         if (position < 0) {
            this.queue.add(0, song);
            position = 0;
         }

         this.cursor = position;
         this.current = song;
         this.startCurrent();
      }
   }

   public void togglePlay() {
      if (this.current != null) {
         if (this.engine.isPlaying()) {
            this.engine.pause();
         } else if (this.engine.hasTrack()) {
            this.engine.resume();
         } else {
            this.startCurrent();
         }
      }
   }

   public void next() {
      this.advance(1);
   }

   public void previous() {
      this.advance(-1);
   }

   private void advance(int step) {
      if (!this.queue.isEmpty()) {
         if (this.shuffle && this.queue.size() > 1) {
            int next = this.random.nextInt(this.queue.size() - 1);
            this.cursor = next >= this.cursor ? next + 1 : next;
         } else {
            this.cursor = (this.cursor + step + this.queue.size()) % this.queue.size();
         }

         this.current = this.queue.get(this.cursor);
         this.startCurrent();
      }
   }

   private void handleTrackEnded() {
      if (this.repeat == MusicManager.Repeat.ONE) {
         this.engine.seek(0L);
         this.engine.resume();
      } else {
         if (this.cursor + 1 < this.queue.size()) {
            this.advance(1);
         } else if (this.repeat == MusicManager.Repeat.ALL) {
            this.cursor = -1;
            this.advance(1);
         }
      }
   }

   public void seek(long ms) {
      this.engine.seek(Math.max(0L, ms));
   }

   public void setVolume(float volume) {
      this.engine.setVolume(volume);
      this.saveSettings();
   }

   public float lyricScale() {
      return this.lyricScale;
   }

   public void setLyricScale(float value) {
      this.lyricScale = Math.max(0.8F, Math.min(1.4F, value));
      this.saveSettings();
   }

   public boolean lyricAnimation() {
      return this.lyricAnimation;
   }

   public void setLyricAnimation(boolean value) {
      this.lyricAnimation = value;
      this.saveSettings();
   }

   public boolean coverTint() {
      return this.coverTint;
   }

   public void setCoverTint(boolean value) {
      this.coverTint = value;
      this.saveSettings();
   }

   public float volume() {
      return this.engine.volume();
   }

   private void startCurrent() {
      final Song song = this.current;
      if (song != null) {
         final long serial = ++this.playSerial;
         this.loading = true;
         this.downloadProgress = 0.0F;
         this.playbackError = null;
         this.engine.setDurationMs(song.durationMs);
         this.lyrics = Collections.emptyList();
         this.lyricsSongId = -1L;
         this.loadLyrics(song);
         this.io.execute(new Runnable() {
            @Override
            public void run() {
               File file = null;

               try {
                  file = MusicManager.cachedFile(song);
                  if (!MusicManager.isUsable(file)) {
                     NeteaseClient.Stream stream = NeteaseClient.streamUrl(song.id, MusicManager.this.streamLevel);
                     if (!stream.valid()) {
                        throw new IllegalStateException("无法获取播放地址（可能无版权或需要会员）");
                     }

                     MusicManager.this.download(stream.url, file, serial);
                     if (stream.durationMs > 0L) {
                        MusicManager.this.engine.setDurationMs(stream.durationMs);
                     }
                  }

                  if (serial == MusicManager.this.playSerial) {
                     MusicManager.this.engine.play(file, 0L);
                     return;
                  }
               } catch (Throwable t) {
                  if (serial == MusicManager.this.playSerial) {
                     MusicManager.this.playbackError = MusicManager.message(t);
                  }

                  return;
               } finally {
                  if (serial == MusicManager.this.playSerial) {
                     MusicManager.this.loading = false;
                     MusicManager.this.downloadProgress = 0.0F;
                  }
               }
            }
         });
      }
   }

   private void loadLyrics(Song song) {
      this.lyricsLoading = true;
      this.io.execute(new Runnable() {
         @Override
         public void run() {
            List<LyricLine> parsed = Collections.emptyList();

            try {
               NeteaseClient.LyricPayload payload = NeteaseClient.lyrics(song.id);
               parsed = LyricsParser.parse(payload.yrc, payload.lrc, payload.translation, payload.romanisation);
            } catch (Throwable var3) {
            }

            if (MusicManager.this.current != null && MusicManager.this.current.id == song.id) {
               MusicManager.this.lyrics = parsed;
               MusicManager.this.lyricsSongId = song.id;
               MusicManager.this.lyricsLoading = false;
            }
         }
      });
   }

   public List<LyricLine> lyrics() {
      return this.lyrics;
   }

   public boolean lyricsLoading() {
      return this.lyricsLoading;
   }

   public List<Playlist> home() {
      return this.home;
   }

   public boolean homeLoading() {
      return this.homeLoading;
   }

   public List<Playlist> myPlaylists() {
      return this.myPlaylists;
   }

   public boolean myPlaylistsLoading() {
      return this.myPlaylistsLoading;
   }

   public List<Song> playlistTracks() {
      return this.playlistTracks;
   }

   public String playlistTitle() {
      return this.playlistTitle;
   }

   public boolean playlistLoading() {
      return this.playlistLoading;
   }

   public List<Song> searchResults() {
      return this.searchResults;
   }

   public String searchQuery() {
      return this.searchQuery;
   }

   public boolean searching() {
      return this.searching;
   }

   public String searchError() {
      return this.searchError;
   }

   public void loadHome() {
      if (!this.homeLoading) {
         this.homeLoading = true;
         this.io.execute(new Runnable() {
            @Override
            public void run() {
               try {
                  MusicManager.this.home = NeteaseClient.personalized(12);
               } catch (Throwable var5) {
               } finally {
                  MusicManager.this.homeLoading = false;
               }
            }
         });
      }
   }

   public void loadMyPlaylists() {
      final Profile account = this.profile;
      if (account != null && !this.myPlaylistsLoading) {
         this.myPlaylistsLoading = true;
         this.io.execute(new Runnable() {
            @Override
            public void run() {
               try {
                  MusicManager.this.myPlaylists = NeteaseClient.userPlaylists(account.userId, 50);
               } catch (Throwable var5) {
               } finally {
                  MusicManager.this.myPlaylistsLoading = false;
               }
            }
         });
      }
   }

   public void openPlaylist(long id, String title) {
      this.playlistId = id;
      this.playlistTitle = title == null ? "" : title;
      this.playlistTracks = Collections.emptyList();
      this.playlistLoading = true;
      this.io.execute(new Runnable() {
         @Override
         public void run() {
            try {
               List<Song> tracks = NeteaseClient.playlistTracks(id, 300);
               if (MusicManager.this.playlistId == id) {
                  MusicManager.this.playlistTracks = tracks;
               }
            } catch (Throwable var5) {
            } finally {
               if (MusicManager.this.playlistId == id) {
                  MusicManager.this.playlistLoading = false;
               }
            }
         }
      });
   }

   public void search(String query) {
      final String trimmed = query == null ? "" : query.trim();
      final long serial = ++this.searchSerial;
      this.searchQuery = trimmed;
      if (trimmed.isEmpty()) {
         this.searchResults = Collections.emptyList();
         this.searching = false;
      } else {
         this.searching = true;
         this.searchError = null;
         this.io.execute(new Runnable() {
            @Override
            public void run() {
               try {
                  List<Song> result = NeteaseClient.search(trimmed, 30);
                  if (serial == MusicManager.this.searchSerial) {
                     MusicManager.this.searchResults = result;
                  }
               } catch (Throwable t) {
                  if (serial == MusicManager.this.searchSerial) {
                     MusicManager.this.searchError = MusicManager.message(t);
                  }
               } finally {
                  if (serial == MusicManager.this.searchSerial) {
                     MusicManager.this.searching = false;
                  }
               }
            }
         });
      }
   }

   public Profile profile() {
      return this.profile;
   }

   public boolean profileLoading() {
      return this.profileLoading;
   }

   public MusicManager.QrState qrState() {
      return this.qrState;
   }

   public boolean[][] qrMatrix() {
      return this.qrMatrix;
   }

   public long qrAgeMs() {
      return this.qrCreatedAt == 0L ? 0L : System.currentTimeMillis() - this.qrCreatedAt;
   }

   public String qrError() {
      return this.qrError;
   }

   public String sessionError() {
      return this.sessionError;
   }

   public void boot() {
      if (this.settingsLoaded) {
         this.refreshProfile();
      } else {
         this.settingsLoaded = true;
         this.loadSettings();
         this.maintainCache();
         this.refreshProfile();
         this.loadHome();
      }
   }

   public void refreshProfile() {
      if (!NeteaseHttp.loggedIn()) {
         this.profile = null;
      } else {
         this.profileLoading = true;
         this.io.execute(new Runnable() {
            @Override
            public void run() {
               try {
                  Profile fetched = NeteaseClient.account();
                  MusicManager.this.profile = fetched;
                  if (fetched != null) {
                     MusicManager.this.loadMyPlaylists();
                  }
               } catch (Throwable t) {
                  MusicManager.this.sessionError = MusicManager.message(t);
               } finally {
                  MusicManager.this.profileLoading = false;
               }
            }
         });
      }
   }

   public void startQrLogin() {
      if (this.qrState != MusicManager.QrState.LOADING && this.qrState != MusicManager.QrState.WAITING && this.qrState != MusicManager.QrState.SCANNED) {
         this.qrState = MusicManager.QrState.LOADING;
         this.qrMatrix = (boolean[][])null;
         this.qrError = null;
         this.qrCreatedAt = 0L;
         this.io.execute(new Runnable() {
            @Override
            public void run() {
               try {
                  String key = NeteaseClient.qrKey();
                  if (key == null || key.isEmpty()) {
                     MusicManager.this.qrState = MusicManager.QrState.ERROR;
                     MusicManager.this.qrError = "无法创建二维码";
                     return;
                  }

                  boolean[][] matrix = QrCode.encode(NeteaseClient.qrContent(key), 4);
                  if (matrix == null) {
                     MusicManager.this.qrState = MusicManager.QrState.ERROR;
                     MusicManager.this.qrError = "二维码生成失败";
                     return;
                  }

                  MusicManager.this.qrMatrix = matrix;
                  MusicManager.this.qrCreatedAt = System.currentTimeMillis();
                  MusicManager.this.qrState = MusicManager.QrState.WAITING;
                  MusicManager.this.beginPolling(key, matrix);
               } catch (Throwable t) {
                  MusicManager.this.qrState = MusicManager.QrState.ERROR;
                  MusicManager.this.qrError = MusicManager.message(t);
               }
            }
         });
      }
   }

   private void beginPolling(String key, boolean[][] matrix) {
      this.poller.schedule(new Runnable() {
         @Override
         public void run() {
            if (MusicManager.this.qrMatrix == matrix) {
               if (MusicManager.this.qrAgeMs() > 180000L) {
                  MusicManager.this.qrState = MusicManager.QrState.EXPIRED;
               } else {
                  int code;
                  try {
                     code = NeteaseClient.qrCheck(key);
                  } catch (Throwable t) {
                     MusicManager.this.poller.schedule(this, 2500L, TimeUnit.MILLISECONDS);
                     return;
                  }

                  if (code == 803) {
                     MusicManager.this.qrState = MusicManager.QrState.SUCCESS;
                     MusicManager.this.refreshProfile();
                     MusicManager.this.loadHome();
                  } else if (code == 800) {
                     MusicManager.this.qrState = MusicManager.QrState.EXPIRED;
                  } else {
                     if (code == 802) {
                        MusicManager.this.qrState = MusicManager.QrState.SCANNED;
                     } else if (code == 801 && MusicManager.this.qrState != MusicManager.QrState.SCANNED) {
                        MusicManager.this.qrState = MusicManager.QrState.WAITING;
                     }

                     MusicManager.this.poller.schedule(this, 2000L, TimeUnit.MILLISECONDS);
                  }
               }
            }
         }
      }, 1800L, TimeUnit.MILLISECONDS);
   }

   public void cancelQrLogin() {
      if (this.qrState != MusicManager.QrState.SUCCESS) {
         this.qrState = MusicManager.QrState.IDLE;
         this.qrMatrix = (boolean[][])null;
      }
   }

   public void logout() {
      this.io.execute(new Runnable() {
         @Override
         public void run() {
            NeteaseClient.logout();
            MusicManager.this.profile = null;
            MusicManager.this.myPlaylists = Collections.emptyList();
            MusicManager.this.qrState = MusicManager.QrState.IDLE;
            MusicManager.this.qrMatrix = (boolean[][])null;
            MusicManager.this.saveSettings();
         }
      });
   }

   private static File musicDir() {
      File dir = new File(ClientConfig.DIR, "music");
      if (!dir.isDirectory()) {
         dir.mkdirs();
      }

      return dir;
   }

   private static File cacheDir() {
      File dir = new File(musicDir(), "cache");
      if (!dir.isDirectory()) {
         dir.mkdirs();
      }

      return dir;
   }

   private static File cachedFile(Song song) {
      return new File(cacheDir(), song.id + ".mp3");
   }

   private static boolean isUsable(File file) {
      return file != null && file.isFile() && file.length() > 65536L;
   }

   private void download(String url, File target, long serial) throws Exception {
      File part = new File(target.getPath() + ".part");
      HttpURLConnection connection = null;

      try {
         connection = (HttpURLConnection)new URL(url).openConnection();
         connection.setConnectTimeout(10000);
         connection.setReadTimeout(20000);
         connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)");
         connection.setRequestProperty("Referer", "https://music.163.com");
         int expected = connection.getContentLength();
         InputStream in = connection.getInputStream();
         FileOutputStream out = new FileOutputStream(part);

         try {
            byte[] chunk = new byte[16384];
            long total = 0L;

            int read;
            while ((read = in.read(chunk)) > 0) {
               if (serial != this.playSerial) {
                  throw new IllegalStateException("cancelled");
               }

               out.write(chunk, 0, read);
               total += read;
               if (expected > 0) {
                  this.downloadProgress = (float)total / expected;
               }
            }
         } finally {
            out.close();
            in.close();
         }

         if (target.isFile()) {
            target.delete();
         }

         if (!part.renameTo(target)) {
            throw new IllegalStateException("无法写入缓存文件");
         }

         this.maintainCache();
      } finally {
         if (connection != null) {
            connection.disconnect();
         }

         if (part.isFile() && !target.isFile()) {
            part.delete();
         }
      }
   }

   public void saveSettings() {
      try {
         File file = new File(musicDir(), "music.txt");
         Writer writer = new OutputStreamWriter(new FileOutputStream(file), "UTF-8");
         writer.write("volume: " + this.engine.volume() + "\n");
         writer.write("repeat: " + this.repeat.name() + "\n");
         writer.write("shuffle: " + this.shuffle + "\n");
         writer.write("coverFlow: " + this.coverFlow + "\n");
         writer.write("autoCleanCache: " + this.autoCleanCache + "\n");
         writer.write("cacheLimitMb: " + this.cacheLimitMb + "\n");
         List<String> history;
         synchronized (this.searchHistory) {
            history = new ArrayList<>(this.searchHistory);
         }

         writer.write("searchHistory: " + String.join("|", history) + "\n");
         writer.write("level: " + this.streamLevel + "\n");
         writer.write("lyricScale: " + this.lyricScale + "\n");
         writer.write("lyricAnimation: " + this.lyricAnimation + "\n");
         writer.write("coverTint: " + this.coverTint + "\n");
         MusicManager.Lyrics3DSettings l3 = this.lyrics3d;
         writer.write("lyrics3d: " + l3.enabled + "\n");
         writer.write("lyrics3dScale: " + l3.scale + "\n");
         writer.write("lyrics3dDistance: " + l3.distance + "\n");
         writer.write("lyrics3dOffsetX: " + l3.offsetX + "\n");
         writer.write("lyrics3dOffsetY: " + l3.offsetY + "\n");
         writer.write("lyrics3dSpread: " + l3.spread + "\n");
         writer.write("lyrics3dGlow: " + l3.glow + "\n");
         writer.write("lyrics3dWiggle: " + l3.wiggle + "\n");
         writer.write("lyrics3dWordPop: " + l3.wordPop + "\n");
         writer.write("lyrics3dRainbow: " + l3.rainbow + "\n");
         writer.write("lyrics3dTranslation: " + l3.translation + "\n");
         writer.write("lyrics3dFollowView: " + l3.followView + "\n");
         writer.write("cookie: " + NeteaseHttp.cookieHeader() + "\n");
         writer.close();
      } catch (Throwable var7) {
      }
   }

   private void loadSettings() {
      try {
         File file = new File(musicDir(), "music.txt");
         if (!file.isFile()) {
            this.engine.setVolume(0.8F);
            return;
         }

         BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), "UTF-8"));

         String line;
         while ((line = reader.readLine()) != null) {
            int colon = line.indexOf(58);
            if (colon > 0) {
               String key = line.substring(0, colon).trim();
               String value = line.substring(colon + 1).trim();
               if (key.equals("volume")) {
                  try {
                     this.engine.setVolume(Float.parseFloat(value));
                  } catch (NumberFormatException var17) {
                  }
               } else if (key.equals("repeat")) {
                  try {
                     this.repeat = MusicManager.Repeat.valueOf(value);
                  } catch (Exception var16) {
                  }
               } else if (key.equals("shuffle")) {
                  this.shuffle = Boolean.parseBoolean(value);
               } else if (key.equals("coverFlow")) {
                  this.coverFlow = Boolean.parseBoolean(value);
               } else if (key.equals("autoCleanCache")) {
                  this.autoCleanCache = Boolean.parseBoolean(value);
               } else if (key.equals("cacheLimitMb")) {
                  try {
                     this.cacheLimitMb = Math.max(64, Math.min(8192, Integer.parseInt(value)));
                  } catch (NumberFormatException var15) {
                  }
               } else if (key.equals("searchHistory")) {
                  synchronized (this.searchHistory) {
                     this.searchHistory.clear();

                     for (String part : value.split("\\|")) {
                        String entry = part.trim();
                        if (!entry.isEmpty() && this.searchHistory.size() < 8) {
                           this.searchHistory.add(entry);
                        }
                     }
                  }
               } else if (key.equals("level")) {
                  if (!value.isEmpty()) {
                     this.streamLevel = value;
                  }
               } else if (key.equals("lyricScale")) {
                  try {
                     this.lyricScale = Math.max(0.8F, Math.min(1.4F, Float.parseFloat(value)));
                  } catch (NumberFormatException var14) {
                  }
               } else if (key.equals("lyricAnimation")) {
                  this.lyricAnimation = Boolean.parseBoolean(value);
               } else if (key.equals("coverTint")) {
                  this.coverTint = Boolean.parseBoolean(value);
               } else if (key.startsWith("lyrics3d")) {
                  this.applyLyrics3d(key, value);
               } else if (key.equals("cookie")) {
                  NeteaseHttp.storeAll(value);
               }
            }
         }

         reader.close();
      } catch (Throwable var19) {
      }
   }

   private void applyLyrics3d(String key, String value) {
      MusicManager.Lyrics3DSettings l3 = this.lyrics3d;

      try {
         if (key.equals("lyrics3d")) {
            l3.enabled = Boolean.parseBoolean(value);
         } else if (key.equals("lyrics3dScale")) {
            l3.scale = Math.max(0.4F, Math.min(2.5F, Float.parseFloat(value)));
         } else if (key.equals("lyrics3dDistance")) {
            l3.distance = Math.max(2.0F, Math.min(48.0F, Float.parseFloat(value)));
         } else if (key.equals("lyrics3dOffsetX")) {
            l3.offsetX = Math.max(-8.0F, Math.min(8.0F, Float.parseFloat(value)));
         } else if (key.equals("lyrics3dOffsetY")) {
            l3.offsetY = Math.max(-6.0F, Math.min(6.0F, Float.parseFloat(value)));
         } else if (key.equals("lyrics3dSpread")) {
            l3.spread = Math.max(0.0F, Math.min(60.0F, Float.parseFloat(value)));
         } else if (key.equals("lyrics3dGlow")) {
            l3.glow = Boolean.parseBoolean(value);
         } else if (key.equals("lyrics3dWiggle")) {
            l3.wiggle = Boolean.parseBoolean(value);
         } else if (key.equals("lyrics3dWordPop")) {
            l3.wordPop = Boolean.parseBoolean(value);
         } else if (key.equals("lyrics3dRainbow")) {
            l3.rainbow = Boolean.parseBoolean(value);
         } else if (key.equals("lyrics3dTranslation")) {
            l3.translation = Boolean.parseBoolean(value);
         } else if (key.equals("lyrics3dFollowView")) {
            l3.followView = Boolean.parseBoolean(value);
         }
      } catch (NumberFormatException var5) {
      }
   }

   public void shutdown() {
      this.engine.dispose();
      this.io.shutdownNow();
      this.poller.shutdownNow();
   }

   private static String message(Throwable t) {
      String text = t.getMessage();
      return text != null && !text.isEmpty() ? text : t.getClass().getSimpleName();
   }

   public static final class Lyrics3DSettings {
      public volatile boolean enabled;
      public volatile float scale = 1.0F;
      public volatile float distance = 12.0F;
      public volatile float offsetX;
      public volatile float offsetY = 0.4F;
      public volatile float spread = 20.0F;
      public volatile boolean glow = true;
      public volatile boolean wiggle = true;
      public volatile boolean wordPop = true;
      public volatile boolean rainbow;
      public volatile boolean translation;
      public volatile boolean followView = true;
   }

   public enum QrState {
      IDLE,
      LOADING,
      WAITING,
      SCANNED,
      SUCCESS,
      EXPIRED,
      ERROR;
   }

   public enum Repeat {
      OFF,
      ALL,
      ONE;
   }
}
