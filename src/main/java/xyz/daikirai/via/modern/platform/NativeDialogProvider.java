package xyz.daikirai.via.modern.platform;

import com.viaversion.viabackwards.protocol.v1_21_6to1_21_5.Protocol1_21_6To1_21_5;
import com.viaversion.viabackwards.protocol.v1_21_6to1_21_5.data.Dialog;
import com.viaversion.viabackwards.protocol.v1_21_6to1_21_5.provider.ChestDialogViewProvider;
import com.viaversion.viaversion.api.connection.UserConnection;
import xyz.daikirai.via.modern.ViaDialogs;

final class NativeDialogProvider extends ChestDialogViewProvider {
   NativeDialogProvider(Protocol1_21_6To1_21_5 protocol) {
      super(protocol);
   }

   @Override
   public void openDialog(UserConnection connection, Dialog dialog) {
      if (ViaDialogs.handles(connection)) {
         ViaDialogs.open(connection, dialog);
      } else {
         super.openDialog(connection, dialog);
      }
   }

   @Override
   public void closeDialog(UserConnection connection) {
      if (ViaDialogs.handles(connection)) {
         ViaDialogs.clear(connection);
      } else {
         super.closeDialog(connection);
      }
   }
}
