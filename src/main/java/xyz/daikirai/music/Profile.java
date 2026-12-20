package xyz.daikirai.music;

public final class Profile {
   public final long userId;
   public final String nickname;
   public final String avatarUrl;
   public final int vipType;

   public Profile(long userId, String nickname, String avatarUrl, int vipType) {
      this.userId = userId;
      this.nickname = nickname == null ? "" : nickname;
      this.avatarUrl = avatarUrl == null ? "" : avatarUrl;
      this.vipType = vipType;
   }

   public String avatar(int size) {
      return this.avatarUrl.isEmpty() ? "" : this.avatarUrl + "?param=" + size + "y" + size;
   }
}
