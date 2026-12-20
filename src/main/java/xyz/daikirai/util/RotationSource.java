package xyz.daikirai.util;

public enum RotationSource {
   SCAFFOLD(true),
   SCAFFOLD2(true),
   LONGJUMP(true),
   WATERBUCKET(false),
   NOSLOW(false),
   AIMASSIST(true),
   FREECAM(false),
   SCRIPT(true),
   BEDAURA(true),
   KILLAURA(true),
   KILLAURA2(true),
   AUTOLADDER(true),
   ANTIFIREBALL(true),
   AUTOBLOCKIN(true),
   QUAKECRAFT(true),
   RODAIMBOT(true),
   WOOLWARS(true),
   INVMANAGER(true),
   AUTOROD(true),
   AUTORODNEW(true),
   VELOCITY2(false),
   DISPLACE(true),
   BRIDGEASSIST(true),
   JUMP45(true),
   CHESTAURA(true);

   public final boolean movementFix;

   RotationSource(boolean movementFix) {
      this.movementFix = movementFix;
   }
}
