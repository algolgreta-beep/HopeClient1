package dev.wtfpolar.overlay.setting;

import java.util.ArrayList;
import java.util.List;

public class SingleChoiceSetting extends Setting<SingleChoiceSetting> {
   private final List<String> options = new ArrayList<>();
   private int selectedIndex;
   public boolean expanded;

   public void cycle() {
      if (!this.options.isEmpty()) {
         this.selectIndex((this.selectedIndex + 1) % this.options.size());
      }
   }

   public SingleChoiceSetting withIndex(int count) {
      this.selectedIndex = this.clampIndex(count);
      return this;
   }

   public String getSelectedOption() {
      return this.options.isEmpty() ? "" : this.options.get(this.selectedIndex);
   }

   public void selectIndex(int count) {
      int currentSelectedIndex = this.clampIndex(count);
      if (currentSelectedIndex != this.selectedIndex) {
         this.selectedIndex = currentSelectedIndex;
         this.notifyChanged();
      }
   }

   public SingleChoiceSetting withSelectedOption(String text) {
      for (int currentSelectedIndex = 0; currentSelectedIndex < this.options.size(); currentSelectedIndex++) {
         if (this.options.get(currentSelectedIndex).equalsIgnoreCase(text)) {
            this.selectedIndex = currentSelectedIndex;
            break;
         }
      }

      return this;
   }

   public List<String> getOptions() {
      return this.options;
   }

   public SingleChoiceSetting(String name, String text) {
      super(name, text);
   }

   public boolean isSelected(String text) {
      return this.getSelectedOption().equalsIgnoreCase(text);
   }

   public void selectOption(String text) {
      for (int index = 0; index < this.options.size(); index++) {
         if (this.options.get(index).equalsIgnoreCase(text)) {
            this.selectIndex(index);
            return;
         }
      }
   }

   public int getSelectedIndex() {
      return this.selectedIndex;
   }

   public boolean matchesOption(String text) {
      return this.isSelected(text);
   }

   public String getValue() {
      return this.getSelectedOption();
   }

   private int clampIndex(int count) {
      return this.options.isEmpty() ? 0 : Math.max(0, Math.min(this.options.size() - 1, count));
   }

   public SingleChoiceSetting withOptions(String... stringArray) {
      this.options.clear();

      for (String text : stringArray) {
         this.options.add(text);
      }

      this.selectedIndex = this.clampIndex(this.selectedIndex);
      return this;
   }

   protected SingleChoiceSetting(String name, String text, String text2, String... stringArray) {
      super(name, text);

      for (String text3 : stringArray) {
         this.options.add(text3);
      }

      this.withSelectedOption(text2);
   }
}
