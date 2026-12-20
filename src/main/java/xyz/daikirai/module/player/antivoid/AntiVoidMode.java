package xyz.daikirai.module.player.antivoid;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.Packet;
import xyz.daikirai.event.MotionEvent;
import xyz.daikirai.module.player.AntiVoidModule;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.PlayerUtils;

public abstract class AntiVoidMode {
   protected final AntiVoidModule module;
   protected final Minecraft mc = Minecraft.func_71410_x();
   protected final SliderSetting distance;

   protected AntiVoidMode(AntiVoidModule module, double value, double min, double max, double step) {
      this.module = module;
      this.distance = value < 0.0 ? null : new SliderSetting("Distance", "", "", value, min, max, step, null, null);
   }

   public List<Setting> rows() {
      if (this.distance == null) {
         return Collections.emptyList();
      }

      List<Setting> list = new ArrayList<>(1);
      list.add(this.distance);
      return list;
   }

   public void onEnable() {
   }

   public void onDisable() {
   }

   public void onPreUpdate() {
   }

   public void onPreMotion(MotionEvent e) {
   }

   public void onPostMotion() {
   }

   public void onPostPlayerInput() {
   }

   public void onReceive(Packet<?> packet) {
   }

   protected final double dist() {
      return this.distance == null ? 0.0 : this.distance.getInput();
   }

   protected final boolean groundBelow() {
      return PlayerUtils.groundWithin(10.0);
   }

   protected final boolean groundWithin(double d) {
      return PlayerUtils.groundWithin(d);
   }
}
