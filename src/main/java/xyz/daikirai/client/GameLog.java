package xyz.daikirai.client;

import java.io.Serializable;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.core.Layout;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.appender.AbstractAppender;

public final class GameLog {
   private static final int CAPACITY = 500;
   private static final int MAX_LINE = 480;
   private static final String APPENDER_NAME = "NeoRavenGameLog";
   private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault());
   private static final ArrayDeque<GameLog.Entry> ENTRIES = new ArrayDeque<>(500);
   private static long sequence;
   private static final AbstractAppender APPENDER = new AbstractAppender("NeoRavenGameLog", null, null, true) {
      public void append(LogEvent event) {
         String message = event.getMessage() == null ? "" : event.getMessage().getFormattedMessage();
         String time = GameLog.CLOCK.format(Instant.ofEpochMilli(event.getMillis()));
         String[] lines = message.split("\\r\\n|[\\r\\n]", 17);

         for (int i = 0; i < Math.min(16, lines.length); i++) {
            if (!lines[i].isEmpty()) {
               GameLog.add(time, event.getLevel(), lines[i]);
            }
         }

         if (lines.length > 16) {
            GameLog.add(time, event.getLevel(), "…");
         }

         if (event.getThrown() != null) {
            GameLog.add(time, event.getLevel(), event.getThrown().toString());
         }
      }
   };

   private GameLog() {
   }

   public static synchronized void install() {
      Logger root = LogManager.getRootLogger();
      if (root instanceof org.apache.logging.log4j.core.Logger) {
         org.apache.logging.log4j.core.Logger logger = (org.apache.logging.log4j.core.Logger)root;
         if (logger.getAppenders().containsKey("NeoRavenGameLog")) {
            return;
         }

         APPENDER.start();
         logger.addAppender(APPENDER);
      }
   }

   private static void add(String time, Level level, String raw) {
      String line = raw.length() > 480 ? raw.substring(0, 480) + "…" : raw;
      line = line.replace('\t', ' ');
      synchronized (ENTRIES) {
         if (ENTRIES.size() == 500) {
            ENTRIES.removeFirst();
         }

         ENTRIES.addLast(new GameLog.Entry(++sequence, time, level, line));
      }
   }

   public static List<GameLog.Entry> since(long revision) {
      synchronized (ENTRIES) {
         return revision == sequence ? null : new ArrayList<>(ENTRIES);
      }
   }

   public static final class Entry {
      public final long sequence;
      public final String time;
      public final Level level;
      public final String text;

      private Entry(long sequence, String time, Level level, String text) {
         this.sequence = sequence;
         this.time = time;
         this.level = level;
         this.text = text;
      }
   }
}
