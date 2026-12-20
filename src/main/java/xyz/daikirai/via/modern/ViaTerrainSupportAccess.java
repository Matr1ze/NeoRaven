package xyz.daikirai.via.modern;

public interface ViaTerrainSupportAccess {
   ViaTerrainSupportAccess.State boop$terrainSupportState();

   final class State {
      public boolean initialized;
      public boolean hasSupport;
      public boolean onGroundNoBlocks;
      public boolean minorHorizontalCollision;
      public Object world;
      public double trackedX;
      public double trackedY;
      public double trackedZ;
      public int x;
      public int y;
      public int z;
   }
}
