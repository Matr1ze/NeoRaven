package xyz.daikirai.client;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Bounded in-game view of the same Log4j stream as the client's normal log. */
public final class GameLog {
    private static final int CAPACITY = 500;
    private static final int MAX_LINE = 480;
    private static final String APPENDER_NAME = "NeoRavenGameLog";
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss")
            .withZone(ZoneId.systemDefault());
    private static final ArrayDeque<Entry> ENTRIES = new ArrayDeque<>(CAPACITY);
    private static long sequence;
    private static final AbstractAppender APPENDER = new AbstractAppender(APPENDER_NAME, null, null, true) {
        @Override
        public void append(LogEvent event) {
            String message = event.getMessage() == null ? "" : event.getMessage().getFormattedMessage();
            // Log4j beta9 and newer launchers expose different LogEvent timestamp methods.
            String time = CLOCK.format(Instant.now());
            // Bound both the number of lines and the length before they reach the renderer.
            String[] lines = message.split("\\r\\n|[\\r\\n]", 17);
            for (int i = 0; i < Math.min(16, lines.length); i++) {
                if (!lines[i].isEmpty()) add(time, event.getLevel(), lines[i]);
            }
            if (lines.length > 16) add(time, event.getLevel(), "…");
            if (event.getThrown() != null) add(time, event.getLevel(), event.getThrown().toString());
        }
    };

    private GameLog() {}

    public static synchronized void install() {
        org.apache.logging.log4j.Logger root = LogManager.getRootLogger();
        if (root instanceof Logger) {
            Logger logger = (Logger) root;
            if (logger.getAppenders().containsKey(APPENDER_NAME)) return;
            APPENDER.start();
            logger.addAppender(APPENDER);
        }
    }

    private static void add(String time, Level level, String raw) {
        String line = raw.length() > MAX_LINE ? raw.substring(0, MAX_LINE) + "…" : raw;
        line = line.replace('\t', ' ');
        synchronized (ENTRIES) {
            if (ENTRIES.size() == CAPACITY) ENTRIES.removeFirst();
            ENTRIES.addLast(new Entry(++sequence, time, level, line));
        }
    }

    public static List<Entry> since(long revision) {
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
