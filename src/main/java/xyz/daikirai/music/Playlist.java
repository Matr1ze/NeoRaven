package xyz.daikirai.music;

public final class Playlist {
   public final long id;
   public final String name;
   public final int trackCount;
   public final String coverUrl;

   public Playlist(long id, String name, int trackCount, String coverUrl) {
      this.id = id;
      this.name = name == null ? "" : name;
      this.trackCount = trackCount;
      this.coverUrl = coverUrl == null ? "" : coverUrl;
   }

   public String cover(int size) {
      return this.coverUrl.isEmpty() ? "" : this.coverUrl + "?param=" + size + "y" + size;
   }
}
