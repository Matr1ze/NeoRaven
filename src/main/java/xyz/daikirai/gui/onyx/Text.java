package xyz.daikirai.gui.onyx;

public final class Text {
   private Text() {
   }

   public static String strip(String text) {
      if (text != null && !text.isEmpty()) {
         StringBuilder builder = null;

         for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == 167) {
               if (builder == null) {
                  builder = new StringBuilder(text.length());
                  builder.append(text, 0, i);
               }

               i++;
            } else if (builder != null) {
               builder.append(c);
            }
         }

         return builder == null ? text : builder.toString().trim();
      } else {
         return "";
      }
   }
}
