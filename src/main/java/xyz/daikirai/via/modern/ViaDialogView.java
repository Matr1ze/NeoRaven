package xyz.daikirai.via.modern;

import java.util.ArrayList;
import java.util.List;

public final class ViaDialogView {
   public static volatile ViaDialogView.Presenter presenter = new ViaDialogView.Presenter() {
      @Override
      public void show(ViaDialogView view) {
         ViaClient.LOGGER.warn("A server dialog arrived but nothing can show it: {}", new Object[]{view.title});
      }

      @Override
      public void close(ViaDialogView view) {
      }

      @Override
      public void openUrl(String url) {
      }

      @Override
      public void copy(String text) {
      }
   };
   public final String title;
   public final boolean escapeCloses;
   public final List<ViaDialogView.Item> items = new ArrayList<>();
   public final List<ViaDialogView.Button> footer = new ArrayList<>();
   public final ViaDialogView parent;
   public volatile boolean waiting;
   Runnable onEscape;
   Runnable onDisconnect;
   ViaDialogView.Check connected;

   ViaDialogView(String title, boolean escapeCloses, ViaDialogView parent) {
      this.title = title;
      this.escapeCloses = escapeCloses;
      this.parent = parent;
   }

   public boolean connected() {
      return this.connected == null || this.connected.ok();
   }

   public void escape() {
      if (this.escapeCloses && this.onEscape != null) {
         this.onEscape.run();
      }
   }

   public void disconnect() {
      if (this.onDisconnect != null) {
         this.onDisconnect.run();
      }
   }

   public static final class Button extends ViaDialogView.Item {
      public final String tooltip;
      private final Runnable action;

      Button(String label, String tooltip, Runnable action) {
         super(label);
         this.tooltip = tooltip;
         this.action = action;
      }

      public void click() {
         this.action.run();
      }
   }

   interface Check {
      boolean ok();
   }

   public static final class Choice extends ViaDialogView.Item {
      public final String[] options;
      private final ViaDialogView.IndexSetter setter;
      private int index;

      Choice(String label, String[] options, int index, ViaDialogView.IndexSetter setter) {
         super(label);
         this.options = options;
         this.index = Math.max(0, Math.min(options.length - 1, index));
         this.setter = setter;
      }

      public int index() {
         return this.index;
      }

      public String option() {
         return this.options.length == 0 ? "" : this.options[this.index];
      }

      public void next() {
         if (this.options.length != 0) {
            this.index = (this.index + 1) % this.options.length;
            this.setter.set(this.index);
         }
      }
   }

   public static final class Field extends ViaDialogView.Item {
      public final int maxLength;
      private final ViaDialogView.TextSetter setter;
      private String value;

      Field(String label, String value, int maxLength, ViaDialogView.TextSetter setter) {
         super(label);
         this.value = value == null ? "" : value;
         this.maxLength = Math.max(1, maxLength);
         this.setter = setter;
      }

      public String value() {
         return this.value;
      }

      public void set(String text) {
         if (text == null) {
            text = "";
         }

         if (text.length() > this.maxLength) {
            text = text.substring(0, this.maxLength);
         }

         this.value = text;
         this.setter.set(text);
      }
   }

   interface FlagSetter {
      void set(boolean var1);
   }

   interface IndexSetter {
      void set(int var1);
   }

   public abstract static class Item {
      public final String label;

      Item(String label) {
         this.label = label == null ? "" : label;
      }
   }

   interface NumberSetter {
      String set(float var1);
   }

   public interface Presenter {
      void show(ViaDialogView var1);

      void close(ViaDialogView var1);

      void openUrl(String var1);

      void copy(String var1);
   }

   public static final class Range extends ViaDialogView.Item {
      public final float min;
      public final float max;
      public final float step;
      private final ViaDialogView.NumberSetter setter;
      private float value;
      private String shown;

      Range(String label, float min, float max, float step, float value, String shown, ViaDialogView.NumberSetter setter) {
         super(label);
         this.min = Math.min(min, max);
         this.max = Math.max(min, max);
         this.step = step;
         this.value = value;
         this.shown = shown;
         this.setter = setter;
      }

      public float value() {
         return this.value;
      }

      public String shown() {
         return this.shown;
      }

      public float fraction() {
         return this.max <= this.min ? 0.0F : Math.max(0.0F, Math.min(1.0F, (this.value - this.min) / (this.max - this.min)));
      }

      public void setFraction(float fraction) {
         float target = this.min + (this.max - this.min) * Math.max(0.0F, Math.min(1.0F, fraction));
         if (this.step > 0.0F) {
            target = this.min + Math.round((target - this.min) / this.step) * this.step;
         }

         target = Math.max(this.min, Math.min(this.max, target));
         if (target != this.value) {
            this.value = target;
            this.shown = this.setter.set(target);
         }
      }
   }

   public static final class Text extends ViaDialogView.Item {
      Text(String text) {
         super(text);
      }
   }

   interface TextSetter {
      void set(String var1);
   }

   public static final class Toggle extends ViaDialogView.Item {
      private final ViaDialogView.FlagSetter setter;
      private boolean value;

      Toggle(String label, boolean value, ViaDialogView.FlagSetter setter) {
         super(label);
         this.value = value;
         this.setter = setter;
      }

      public boolean value() {
         return this.value;
      }

      public void set(boolean on) {
         this.value = on;
         this.setter.set(on);
      }
   }
}
