package xyz.daikirai.module;

import java.util.ArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.INetHandler;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.common.MinecraftForge;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.Chat;
import xyz.daikirai.client.Profile;
import xyz.daikirai.client.Profiles;
import xyz.daikirai.client.Sounds;
import xyz.daikirai.event.MotionEvent;
import xyz.daikirai.gui.ColorEditor;
import xyz.daikirai.gui.onyx.hud.KeybindsHidden;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.script.Script;
import xyz.daikirai.script.ScriptManager;
import xyz.daikirai.util.FakeRotation;

public class Module {
   protected static final Minecraft mc = Minecraft.func_71410_x();
   public String name;
   public Category category;
   public int keycode;
   public boolean enabled;
   public boolean noToggle;
   public boolean hidden;
   public boolean lite;
   public long enabledAt;
   public long disabledAt;
   public long hudEnabledAt;
   public long hudDisabledAt;
   public boolean queueAfterDisable;
   public ArrayList<Setting> settings = new ArrayList<>();
   public Script script;
   public Profile profile;
   private boolean bindHeld;
   private boolean holdBind;
   private boolean bindOwned;

   public Module(String name, Category category, int keycode) {
      this.name = name;
      this.category = category;
      this.keycode = keycode;
   }

   public Module(Script script, int keycode) {
      this.script = script;
      this.name = script.name;
      this.category = Category.scripts;
      this.keycode = keycode;
      this.lite = true;
   }

   public Module(Profile profile, int keycode) {
      this.profile = profile;
      this.name = profile.name;
      this.category = Category.profiles;
      this.keycode = keycode;
      this.lite = true;
   }

   public boolean isScript() {
      return this.script != null;
   }

   public boolean isProfile() {
      return this.profile != null;
   }

   public String saveName() {
      return this.isScript() ? "sc-" + this.name : this.name;
   }

   public String getName() {
      return this.name;
   }

   public Category moduleCategory() {
      return this.category;
   }

   public ArrayList<Setting> getSettings() {
      return this.settings;
   }

   public ArrayList<Setting> persistedSettings() {
      return this.getSettings();
   }

   public void registerSetting(Setting s) {
      this.settings.add(s);
   }

   public boolean isEnabled() {
      return this.enabled;
   }

   public boolean persistsEnabledState() {
      return true;
   }

   public boolean canBeEnabled() {
      return true;
   }

   public void enable() {
      if (this.canBeEnabled() && !this.noToggle && !this.isEnabled()) {
         if (this.isScript()) {
            if (this.script.failed) {
               return;
            }

            if (ScriptManager.loading) {
               Chat.print("&cScripts are still loading...");
               return;
            }
         }

         if (this.isProfile()) {
            Profiles.enable(this.profile, false);
         } else {
            long now = System.currentTimeMillis();
            this.enabledAt = now;
            float f = HudModule.visibility(this, now);
            long l;
            if (f <= 0.1) {
               l = 0L;
            } else if (f >= 1.0F) {
               l = 135L;
            } else {
               l = (long)((f - 0.1) / 0.9 * 135.0);
               if (l < 0L) {
                  l = 0L;
               } else if (l > 135L) {
                  l = 135L;
               }
            }

            this.hudEnabledAt = now - l;
            this.enabled = true;
            ModuleManager.enabledModules.add(this);
            if (!this.isScript()) {
               MinecraftForge.EVENT_BUS.register(this);
               this.onEnable();
            } else {
               ScriptManager.onEnable(this.script);
            }

            if (!KeybindsHidden.isHidden(this)) {
               Sounds.toggle(true);
            }
         }
      }
   }

   public void disable() {
      if (this.isEnabled()) {
         long now = System.currentTimeMillis();
         this.disabledAt = now;
         float f = HudModule.visibility(this, now);
         long l;
         if (f >= 1.0F) {
            l = 0L;
         } else if (f <= 0.1) {
            l = 135L;
         } else {
            l = (long)((1.0F - f) / 0.9 * 135.0);
            if (l < 0L) {
               l = 0L;
            }

            if (l > 135L) {
               l = 135L;
            }
         }

         this.hudDisabledAt = now - l;
         this.enabled = false;
         ModuleManager.enabledModules.remove(this);
         if (!this.isScript()) {
            MinecraftForge.EVENT_BUS.unregister(this);
            this.onDisable();
            if (this.queueAfterDisable) {
               ModuleManager.afterDisableQueue.add(this);
            }
         } else {
            ScriptManager.onDisable(this.script);
         }

         if (!KeybindsHidden.isHidden(this)) {
            Sounds.toggle(false);
         }
      }
   }

   public void link() {
   }

   public void onUpdate() {
   }

   public void afterDisable() {
   }

   public String getInfo() {
      return InfoSuffix.get(this);
   }

   public String getDisplayName() {
      return this.displayName(this.name);
   }

   public String displayName(String s) {
      String info;
      if (HudModule.showModuleInfo.isToggled() && (info = this.getInfo()) != null) {
         s = s + "§7 " + info;
      }

      return HudModule.lowercase.isToggled() ? s.toLowerCase() : s;
   }

   public boolean isCloset() {
      return ModuleManager.closet.contains(this);
   }

   public boolean isHoldBind() {
      return this.holdBind;
   }

   public boolean supportsHoldBind() {
      return !this.isProfile() && !this.noToggle;
   }

   public synchronized void setHoldBind(boolean hold) {
      hold = hold && this.supportsHoldBind();
      if (this.holdBind != hold) {
         this.releaseBind();
         this.holdBind = hold;
         Profiles.markModified();
      }
   }

   public synchronized void releaseBind() {
      if (this.bindOwned) {
         this.bindOwned = false;
         this.disable();
      }

      this.bindHeld = false;
   }

   public boolean pollBind() {
      int key = this.getKeycode();
      boolean down = key != 0 && key != -1 && key >= -100 && key < 256 && (key < 0 ? Mouse.isButtonDown(key + 100) : Keyboard.isKeyDown(key));
      return this.updateBind(down, mc.field_71462_r == null && mc.field_71441_e != null && mc.field_71439_g != null);
   }

   public synchronized boolean updateBind(boolean down, boolean allowed) {
      if (this.holdBind) {
         if (allowed && down && this.canBeBound()) {
            this.bindOwned = true;
            this.enable();
         } else if (this.bindOwned) {
            this.bindOwned = false;
            this.disable();
         }
      } else if (allowed && down && !this.bindHeld && this.canBeBound()) {
         this.toggle();
      }

      this.bindHeld = down;
      return allowed && this.bindHeld;
   }

   public void toggle() {
      if (this.isEnabled()) {
         this.disable();
      } else {
         this.enable();
      }
   }

   public void onEnable() {
   }

   public void onDisable() {
   }

   public void guiButtonToggled(ButtonSetting b) {
      if (b instanceof ColorSetting) {
         mc.func_147108_a(new ColorEditor(mc.field_71462_r, (ColorSetting)b));
      }
   }

   public void guiUpdate() {
   }

   public boolean canBeBound() {
      return !this.noToggle && this != ModuleManager.commandLine;
   }

   public int getKeycode() {
      return this.keycode;
   }

   public void setBind(int n) {
      if (n < 256) {
         if (this.keycode != n) {
            this.releaseBind();
            this.keycode = n;
            if (this.category != Category.profiles) {
               Profiles.markModified();
            }
         }
      }
   }

   public boolean isHidden() {
      return this.hidden;
   }

   public void toggleHidden() {
      if (this != ModuleManager.hud && this != ModuleManager.gui && this != ModuleManager.commandLine && !this.isProfile()) {
         this.hidden = !this.hidden;
         Profiles.markModified();
      }
   }

   public void onPreUpdate() {
   }

   public void onPreUpdateAlways() {
   }

   public void onPreMotion(MotionEvent e) {
   }

   public void onPreMotionAlways(MotionEvent e) {
   }

   public void onPostMotion() {
   }

   public void onPostPlayerInput() {
   }

   public void onPostPlayerInputAlways() {
   }

   public float[] getRotations(float yaw, float pitch) {
      return null;
   }

   public Float getMovementYaw() {
      return null;
   }

   public boolean onPlayerSlowdown() {
      return false;
   }

   public void onUpdateEntityActionState() {
   }

   public boolean allowsSafeWalk() {
      return true;
   }

   public boolean stopsOnEdge() {
      return false;
   }

   public boolean isFakeBlocking() {
      return false;
   }

   public void onAttackSlowdown(Entity target) {
   }

   public boolean overrideMouseOver() {
      return false;
   }

   public boolean isClickingForReach() {
      return false;
   }

   public int spoofedSlot() {
      return -1;
   }

   public boolean onSendPacket(Packet<?> packet) {
      return true;
   }

   public boolean onSendPacketAlways(Packet<?> packet) {
      return true;
   }

   public boolean allowHeldItemPacket() {
      return true;
   }

   public void onPacketReceivedAlways() {
   }

   public boolean onReceivePacket(Packet packet, INetHandler handler) {
      return true;
   }

   public boolean onReceivePacketAlways(Packet packet, INetHandler handler) {
      return true;
   }

   public void onVelocityAlways() {
   }

   public void onKnockback(S12PacketEntityVelocity packet, long sinceLast) {
   }

   public boolean isScaffolding() {
      return false;
   }

   public boolean isTowering() {
      return false;
   }

   public boolean isBlinking() {
      return false;
   }

   public boolean isFreecamActive() {
      return false;
   }

   public FakeRotation fakeRotation() {
      return FakeRotation.None;
   }

   public long fakeRotationStart() {
      return 0L;
   }

   public float fakeRotationStartPitch() {
      return 0.0F;
   }

   public void onPacketQueueTick() {
   }

   public void onPacketHeld(Packet<?> packet) {
   }

   public Entity getTarget() {
      return null;
   }

   public boolean consumeSlotResync() {
      return false;
   }

   public void onChat(ClientChatReceivedEvent e, String s) {
   }

   public void onPearlThrown(ItemStack stack) {
   }
}
