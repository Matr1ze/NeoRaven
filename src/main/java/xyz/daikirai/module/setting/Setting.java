package xyz.daikirai.module.setting;

public class Setting {
   public String name;
   public boolean saved = true;
   private String onyxGroup;
   private String onyxDescription;
   private Setting.OnyxControl onyxControl = Setting.OnyxControl.DEFAULT;
   private ButtonSetting onyxParent;
   private String onyxLabel;

   public Setting(String name) {
      this.name = name;
   }

   public Setting notSaved() {
      this.saved = false;
      return this;
   }

   public String getName() {
      return this.name;
   }

   public void describeInOnyx(String group, String description, Setting.OnyxControl control) {
      this.onyxGroup = group;
      this.onyxDescription = description;
      this.onyxControl = control;
   }

   public String onyxGroup() {
      return this.onyxGroup;
   }

   public String onyxDescription() {
      return this.onyxDescription;
   }

   public Setting.OnyxControl onyxControl() {
      return this.onyxControl;
   }

   public void nestInOnyx(ButtonSetting parent, String label) {
      this.onyxParent = parent;
      this.onyxGroup = parent.getName();
      this.onyxLabel = label;
   }

   public boolean isVisibleInOnyx() {
      return this.onyxParent == null || this.onyxParent.isToggled();
   }

   public void setOnyxLabel(String label) {
      this.onyxLabel = label;
   }

   public String onyxLabel() {
      return this.onyxLabel == null ? this.getName() : this.onyxLabel;
   }

   public enum OnyxControl {
      DEFAULT,
      CHIP,
      SEGMENTED;
   }
}
