package dev.wtfpolar.overlay.setting;

public class TextSetting extends Setting<TextSetting> {
   private String value = "";
   private String placeholder = "";
   private int minimumLength;
   private int maximumLength = 256;
   private int caret;
   private int selectionAnchor;
   public boolean flag;

   public String getSelectedText() {
      return this.value.substring(this.getSelectionStart(), this.getSelectionEnd());
   }

   public void backspace() {
      if (this.hasSelection()) {
         this.replaceRange(this.getSelectionStart(), this.getSelectionEnd(), "");
      } else if (this.caret > 0) {
         this.replaceRange(this.caret - 1, this.caret, "");
      }
   }

   public void moveToStart(boolean flag2) {
      this.caret = 0;
      if (!flag2) {
         this.selectionAnchor = 0;
      }
   }

   private void replaceRange(int count, int count2, String text) {
      this.caret = this.selectionAnchor = count + text.length();
      this.setValue(this.value.substring(0, count) + text + this.value.substring(count2));
   }

   public String getPlaceholder() {
      return this.placeholder;
   }

   public TextSetting(String name, String text) {
      super(name, text);
   }

   public int getCaret() {
      return this.caret;
   }

   public TextSetting withPlaceholder(String text) {
      this.placeholder = text == null ? "" : text;
      return this;
   }

   public int getMaximumLength() {
      return this.maximumLength;
   }

   public int getMinimumLength() {
      return this.minimumLength;
   }

   public boolean hasSelection() {
      return this.caret != this.selectionAnchor;
   }

   public void insertText(String text) {
      this.replaceRange(this.getSelectionStart(), this.getSelectionEnd(), text == null ? "" : text.replaceAll("[\\r\\n\\t]", ""));
   }

   public void appendCharacter(char ch) {
      if (this.value.length() < this.maximumLength) {
         this.setValue(this.value + ch);
      }
   }

   public void removeLastCharacter() {
      if (!this.value.isEmpty()) {
         this.setValue(this.value.substring(0, this.value.length() - 1));
      }
   }

   public void deleteForward() {
      if (this.hasSelection()) {
         this.replaceRange(this.getSelectionStart(), this.getSelectionEnd(), "");
      } else if (this.caret < this.value.length()) {
         this.replaceRange(this.caret, this.caret + 1, "");
      }
   }

   public String getValue() {
      return this.value;
   }

   public void selectAll() {
      this.selectionAnchor = 0;
      this.caret = this.value.length();
   }

   public int getSelectionEnd() {
      return Math.max(this.caret, this.selectionAnchor);
   }

   public TextSetting withLengthRange(int count, int count2) {
      this.minimumLength = Math.max(0, count);
      this.maximumLength = Math.max(this.minimumLength, count2);
      if (this.value.length() > this.maximumLength) {
         this.setValue(this.value.substring(0, this.maximumLength));
      }

      return this;
   }

   public int getSelectionStart() {
      return Math.min(this.caret, this.selectionAnchor);
   }

   protected TextSetting(String name, String text, String text2, int count) {
      super(name, text);
      this.maximumLength = Math.max(0, count);
      this.setValue(text2);
   }

   public TextSetting setValue(String text) {
      String text2 = text == null ? "" : text;
      if (text2.length() > this.maximumLength) {
         text2 = text2.substring(0, this.maximumLength);
      }

      if (!text2.equals(this.value)) {
         this.value = text2;
         this.notifyChanged();
      }

      this.caret = Math.min(this.caret, this.value.length());
      this.selectionAnchor = Math.min(this.selectionAnchor, this.value.length());
      return this;
   }

   public String getText() {
      return this.value;
   }

   public void moveToEnd(boolean flag2) {
      this.caret = this.value.length();
      if (!flag2) {
         this.selectionAnchor = this.caret;
      }
   }

   public void moveCaret(int count, boolean flag2) {
      this.caret = Math.max(0, Math.min(this.value.length(), this.caret + count));
      if (!flag2) {
         this.selectionAnchor = this.caret;
      }
   }
}
