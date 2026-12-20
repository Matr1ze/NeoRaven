package xyz.daikirai.via.modern;

public interface ViaModernSwimmingAccess {
   ViaModernSwimmingAccess.State boop$swimmingState();

   final class State {
      public Object world;
      public boolean managed;
      public boolean swimming;
      public boolean eyeInWater;
      public boolean underwater;
      public boolean slowInput;
      public int pose;
      public float nativeWidth;
      public float nativeHeight;
   }
}
