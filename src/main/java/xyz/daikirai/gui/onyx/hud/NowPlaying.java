package xyz.daikirai.gui.onyx.hud;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.TimeUnit;

public final class NowPlaying {
   private static final long POLL_INTERVAL = 2500L;
   private static final char SEPARATOR = '\u001f';
   private static final Path WORK_DIR = Paths.get(System.getProperty("java.io.tmpdir"), "onyx-nowplaying");
   private static final Path SCRIPT_FILE = WORK_DIR.resolve("poll.ps1");
   private static final Path RESULT_FILE = WORK_DIR.resolve("result.txt");
   private static final String SCRIPT = String.join(
      "\r\n",
      "$ErrorActionPreference='Stop';",
      "Add-Type -AssemblyName System.Runtime.WindowsRuntime;",
      "$asTask=([System.WindowsRuntimeSystemExtensions].GetMethods()|?{$_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1'})[0];",
      "function Await($op,$t){$task=$asTask.MakeGenericMethod($t).Invoke($null,@($op));$task.Wait(-1)|Out-Null;$task.Result};",
      "[Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager,Windows.Media.Control,ContentType=WindowsRuntime]|Out-Null;",
      "$mgr=Await ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]);",
      "$s=$mgr.GetCurrentSession();",
      "$out='" + RESULT_FILE + "';",
      "if($s -eq $null){[IO.File]::WriteAllText($out,'NONE',[Text.Encoding]::UTF8);exit};",
      "$p=Await ($s.TryGetMediaPropertiesAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties]);",
      "$info=$s.GetPlaybackInfo();$tl=$s.GetTimelineProperties();",
      "$text=$p.Title+[char]31+$p.Artist+[char]31+$info.PlaybackStatus.ToString()+[char]31+$tl.Position.TotalSeconds+[char]31+$tl.EndTime.TotalSeconds;",
      "[IO.File]::WriteAllText($out,$text,[Text.Encoding]::UTF8)"
   );
   private static volatile String title = "";
   private static volatile String artist = "";
   private static volatile boolean playing;
   private static volatile float progress;
   private static volatile long updatedAt;
   private static volatile boolean running;
   private static volatile boolean enabled;
   private static boolean supported = isWindows();
   private static boolean unavailable;

   private NowPlaying() {
   }

   private static boolean isWindows() {
      String os = System.getProperty("os.name", "").toLowerCase();
      return os.contains("win");
   }

   public static void setEnabled(boolean value) {
      enabled = value;
      if (!value) {
         title = "";
         artist = "";
         playing = false;
      } else {
         start();
      }
   }

   private static void start() {
      if (!running && supported && !unavailable) {
         running = true;
         Thread thread = new Thread(new Runnable() {
            @Override
            public void run() {
               while (true) {
                  try {
                     if (NowPlaying.enabled) {
                        NowPlaying.poll();
                     }

                     Thread.sleep(2500L);
                  } catch (InterruptedException e) {
                     return;
                  } catch (Throwable t) {
                     NowPlaying.unavailable = true;
                     return;
                  }
               }
            }
         }, "onyx-now-playing");
         thread.setDaemon(true);
         thread.start();
      }
   }

   private static void poll() throws Exception {
      Files.createDirectories(WORK_DIR);
      if (!Files.exists(SCRIPT_FILE)) {
         Files.write(SCRIPT_FILE, SCRIPT.getBytes(StandardCharsets.UTF_8));
         SCRIPT_FILE.toFile().deleteOnExit();
      }

      Files.deleteIfExists(RESULT_FILE);
      ProcessBuilder builder = new ProcessBuilder(
         "powershell.exe", "-NoProfile", "-NonInteractive", "-Sta", "-WindowStyle", "Hidden", "-ExecutionPolicy", "Bypass", "-File", SCRIPT_FILE.toString()
      );
      builder.redirectErrorStream(true);
      builder.redirectOutput(new File("NUL"));
      Process process = builder.start();
      if (!process.waitFor(8L, TimeUnit.SECONDS)) {
         process.destroy();
      } else if (Files.exists(RESULT_FILE)) {
         String text = new String(Files.readAllBytes(RESULT_FILE), StandardCharsets.UTF_8).trim();
         if (!text.isEmpty() && text.charAt(0) == '\ufeff') {
            text = text.substring(1).trim();
         }

         if (!text.isEmpty() && !text.startsWith("NONE")) {
            String[] parts = text.split(String.valueOf('\u001f'), -1);
            if (parts.length >= 5) {
               title = parts[0].isEmpty() ? parts[1] : parts[0];
               artist = parts[1];
               playing = "PLAYING".equalsIgnoreCase(parts[2]);
               float position = parseFloat(parts[3]);
               float duration = parseFloat(parts[4]);
               progress = duration > 1.0F ? Math.max(0.0F, Math.min(position / duration, 1.0F)) : 0.0F;
               updatedAt = System.currentTimeMillis();
            }
         } else {
            title = "";
            artist = "";
            playing = false;
         }
      }
   }

   private static float parseFloat(String value) {
      try {
         return Float.parseFloat(value.trim());
      } catch (NumberFormatException e) {
         return 0.0F;
      }
   }

   public static boolean supported() {
      return supported && !unavailable;
   }

   public static String title() {
      return title;
   }

   public static String artist() {
      return artist;
   }

   public static boolean playing() {
      return playing;
   }

   public static float progress() {
      return progress;
   }

   public static boolean hasSession() {
      return supported() && !title.isEmpty();
   }

   public static long updatedAt() {
      return updatedAt;
   }
}
