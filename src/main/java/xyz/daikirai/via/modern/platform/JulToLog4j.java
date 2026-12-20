package xyz.daikirai.via.modern.platform;

import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;
import org.apache.logging.log4j.LogManager;

final class JulToLog4j extends Logger {
   private static final SimpleFormatter FORMAT = new SimpleFormatter();
   private final org.apache.logging.log4j.Logger target;

   JulToLog4j(String name) {
      super("NeoRaven-" + name, null);
      this.target = LogManager.getLogger("NeoRaven/" + name);
      this.setLevel(Level.INFO);
   }

   @Override
   public void log(LogRecord record) {
      if (this.isLoggable(record.getLevel())) {
         String message = FORMAT.formatMessage(record);
         Throwable thrown = record.getThrown();
         int level = record.getLevel().intValue();
         if (level >= Level.SEVERE.intValue()) {
            this.target.error(message, thrown);
         } else if (level >= Level.WARNING.intValue()) {
            this.target.warn(message, thrown);
         } else if (level >= Level.INFO.intValue()) {
            this.target.info(message, thrown);
         } else {
            this.target.debug(message, thrown);
         }
      }
   }
}
