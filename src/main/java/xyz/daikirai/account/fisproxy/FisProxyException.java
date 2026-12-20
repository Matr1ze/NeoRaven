package xyz.daikirai.account.fisproxy;

public class FisProxyException extends RuntimeException {
   private final int status;
   private final String code;

   public FisProxyException(int status, String code, String message) {
      super(describe(code, message, status));
      this.status = status;
      this.code = code == null ? "" : code;
   }

   private static String describe(String code, String message, int status) {
      String text = message == null ? "" : message.trim();
      if (!text.isEmpty()) {
         return text;
      } else if (code != null && !code.trim().isEmpty()) {
         return code.trim();
      } else {
         return status > 0 ? "FisProxy HTTP " + status : "FisProxy request failed";
      }
   }

   public int status() {
      return this.status;
   }

   public String code() {
      return this.code;
   }
}
