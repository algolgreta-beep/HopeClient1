package dev.wtfpolar.overlay.setting;

public final class ActionSetting extends Setting<ActionSetting> {
   private String buttonLabel = "";
   private Runnable action;

   public ActionSetting withButtonLabel(String text) {
      this.buttonLabel = text == null ? "" : text;
      return this;
   }

   public void runAction() {
      if (this.action != null) {
         this.action.run();
      }

      this.notifyChanged();
   }

   public String getButtonLabel() {
      return this.buttonLabel.isEmpty() ? this.name : this.buttonLabel;
   }

   public ActionSetting(String initialButtonLabel, String text) {
      super(initialButtonLabel, text);
      this.buttonLabel = initialButtonLabel;
   }

   public ActionSetting onClick(Runnable newAction) {
      this.action = newAction;
      return this;
   }
}
