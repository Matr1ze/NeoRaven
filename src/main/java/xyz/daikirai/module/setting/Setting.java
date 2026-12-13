package xyz.daikirai.module.setting;

public class Setting {
    public enum OnyxControl { DEFAULT, CHIP, SEGMENTED }

    public String name;
    public boolean saved = true;
    private String onyxGroup;
    private String onyxDescription;
    private OnyxControl onyxControl = OnyxControl.DEFAULT;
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

    /** Optional presentation metadata. The profile still stores the original setting and key. */
    public void describeInOnyx(String group, String description, OnyxControl control) {
        this.onyxGroup = group;
        this.onyxDescription = description;
        this.onyxControl = control;
    }

    public String onyxGroup() { return onyxGroup; }
    public String onyxDescription() { return onyxDescription; }
    public OnyxControl onyxControl() { return onyxControl; }

    /** Shows this control inside its master switch when that switch is enabled. */
    public void nestInOnyx(ButtonSetting parent, String label) {
        this.onyxParent = parent;
        this.onyxGroup = parent.getName();
        this.onyxLabel = label;
    }

    public boolean isVisibleInOnyx() {
        return onyxParent == null || onyxParent.isToggled();
    }

    public void setOnyxLabel(String label) { this.onyxLabel = label; }

    public String onyxLabel() {
        return onyxLabel == null ? getName() : onyxLabel;
    }
}
