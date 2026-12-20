package xyz.daikirai.gui.onyx.material;

import xyz.daikirai.gui.onyx.menu.MenuTheme;

public final class Theme {
   public static final int DEFAULT_ACCENT = -10006364;
   public static final int[] ACCENTS = new int[]{-10006364, -12623984, -12620958, -11572411, -8758242, -7583182, -7583897, -9741746, -1, -14277082};
   public static final String[] ACCENT_NAMES = new String[]{"Purple", "Blue", "Teal", "Green", "Amber", "Orange", "Pink", "Mocha", "White", "Graphite"};
   private static int accent = -10006364;
   private static float tint = 0.25F;
   private static float scale = 1.0F;
   private static boolean frost = true;
   private static boolean liquidGlass;
   private static boolean followGuiScale = true;
   private static boolean hudTextColor = false;
   private static boolean hudDispersion = false;
   private static boolean translucentHudBlur;
   private static boolean softHudBlur;
   private static boolean hudBlurBloom;
   private static float hudBlurStrength;
   private static float hudBloomStrength;
   private static float hudShadowStrength;
   private static float hudBlurOpacity = 1.0F;
   private static boolean translucent = false;
   private static float panelOpacity = 1.0F;
   private static float blur = 1.0F;
   public static final float TRANSLUCENT_SURFACE = 0.46F;
   public static final float TRANSLUCENT_FROST = 0.34F;
   public static final float TRANSLUCENT_SCRIM = 0.45F;
   private static Scheme scheme;
   private static int builtAccent = 0;
   private static float builtTint = -1.0F;
   private static boolean builtDark;
   private static boolean builtTranslucent;

   private Theme() {
   }

   public static void accent(int argb) {
      accent = argb | 0xFF000000;
   }

   public static int accent() {
      return accent;
   }

   public static void tint(float value) {
      tint = Material.clamp(value, 0.0F, 1.0F);
   }

   public static float tint() {
      return tint;
   }

   public static void scale(float value) {
      scale = Material.clamp(value, 0.3F, 1.5F);
   }

   public static float scale() {
      return scale;
   }

   public static void frost(boolean value) {
      frost = value;
   }

   public static boolean frost() {
      return frost;
   }

   public static void liquidGlass(boolean value) {
      liquidGlass = value;
   }

   public static boolean liquidGlass() {
      return liquidGlass;
   }

   public static void hudTextColor(boolean value) {
      hudTextColor = value;
   }

   public static boolean hudTextColor() {
      return hudTextColor;
   }

   public static void hudDispersion(boolean value) {
      hudDispersion = value;
   }

   public static boolean hudDispersion() {
      return frost && hudDispersion;
   }

   public static void translucentHudBlur(boolean value) {
      translucentHudBlur = value;
   }

   public static boolean translucentHudBlur() {
      return translucentHudBlur;
   }

   public static void softHudBlur(boolean value) {
      softHudBlur = value;
   }

   public static boolean softHudBlur() {
      return softHudBlur;
   }

   public static void hudBlurBloom(boolean enabled, float blur, float bloom, float shadow) {
      hudBlurBloom = enabled;
      hudBlurStrength = Material.clamp(blur, 0.0F, 1.0F);
      hudBloomStrength = Material.clamp(bloom, 0.0F, 1.0F);
      hudShadowStrength = Material.clamp(shadow, 0.0F, 1.0F);
   }

   public static boolean hudBlurBloom() {
      return hudBlurBloom;
   }

   public static float hudBlurStrength() {
      return hudBlurStrength;
   }

   public static float hudBloomStrength() {
      return hudBloomStrength;
   }

   public static float hudShadowStrength() {
      return hudShadowStrength;
   }

   public static void hudBlurOpacity(float value) {
      hudBlurOpacity = Material.clamp(value, 0.0F, 1.0F);
   }

   public static float hudBlurOpacity() {
      return hudBlurOpacity;
   }

   public static int hudHighlight() {
      return Material.mix(scheme().primary, -1, 0.36F);
   }

   public static void translucent(boolean value) {
      translucent = value;
   }

   public static boolean translucent() {
      return translucent;
   }

   public static void panelOpacity(float value) {
      panelOpacity = Material.clamp(value, 0.0F, 1.0F);
   }

   public static float panelOpacity() {
      return panelOpacity;
   }

   public static void blur(float value) {
      blur = Material.clamp(value, 0.0F, 1.0F);
   }

   public static float blur() {
      return blur;
   }

   public static int hudText(int accent, int legacy) {
      return hudTextColor ? accent : legacy;
   }

   public static boolean dark() {
      return MenuTheme.dark();
   }

   public static void followGuiScale(boolean value) {
      followGuiScale = value;
   }

   public static boolean followGuiScale() {
      return followGuiScale;
   }

   public static float screenScale(float fit) {
      return followGuiScale ? Math.min(fit, scale) : fit;
   }

   public static Scheme scheme() {
      boolean dark = dark();
      if (scheme == null || builtAccent != accent || builtTint != tint || builtDark != dark || builtTranslucent != translucent) {
         scheme = translucent ? Scheme.glass(accent, tint) : Scheme.of(accent, tint, dark);
         builtAccent = accent;
         builtTint = tint;
         builtDark = dark;
         builtTranslucent = translucent;
      }

      return scheme;
   }

   public static int alpha(int argb, float alpha) {
      return Material.withAlpha(argb, alpha);
   }

   public static int surfaceLevel(int level) {
      return scheme().surfaceLevel(level);
   }

   public static float shadowForLevel(int level) {
      return Scheme.shadowForLevel(level);
   }

   public static float radius(float radius, float width, float height) {
      return Math.min(radius, Math.min(width, height) / 2.0F);
   }

   public static int scrim(float fade) {
      return translucent ? 0 : Material.withAlpha(scheme().scrim | 0xFF000000, Material.clamp(0.32F * fade, 0.0F, 1.0F));
   }
}
