package dev.wtfpolar.overlay.setting;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class MultiChoiceSetting extends Setting<MultiChoiceSetting> {
   private final List<String> options = new ArrayList<>();
   private final Set<String> selectedOptions = new LinkedHashSet<>();
   private int minimumSelection;
   public boolean expanded;

   private String findOption(String text) {
      for (String text2 : this.options) {
         if (text2.equalsIgnoreCase(text)) {
            return text2;
         }
      }

      return null;
   }

   protected MultiChoiceSetting(String name, String text, String[] stringArray, String... stringArray2) {
      super(name, text);

      for (String text2 : stringArray) {
         this.options.add(text2);
      }

      for (String text2 : stringArray2) {
         String findOption2 = this.findOption(text2);
         if (findOption2 != null) {
            this.selectedOptions.add(findOption2);
         }
      }
   }

   public boolean isSelected(String text) {
      String findOption2 = this.findOption(text);
      return findOption2 != null && this.selectedOptions.contains(findOption2);
   }

   public MultiChoiceSetting(String name, String text) {
      super(name, text);
   }

   public MultiChoiceSetting withOptions(String... stringArray) {
      this.options.clear();

      for (String text : stringArray) {
         this.options.add(text);
      }

      return this;
   }

   public int getSelectedCount() {
      return this.selectedOptions.size();
   }

   public List<String> getSelectedOptions() {
      return new ArrayList<>(this.selectedOptions);
   }

   public MultiChoiceSetting withSelection(String... stringArray) {
      this.selectedOptions.clear();

      for (String text : stringArray) {
         String findOption2 = this.findOption(text);
         if (findOption2 != null) {
            this.selectedOptions.add(findOption2);
         }
      }

      return this;
   }

   public void toggleOption(String text) {
      String findOption2 = this.findOption(text);
      if (findOption2 != null) {
         if (this.selectedOptions.contains(findOption2)) {
            if (this.getSelectedCount() > this.minimumSelection) {
               this.selectedOptions.remove(findOption2);
               this.notifyChanged();
            }
         } else {
            this.selectedOptions.add(findOption2);
            this.notifyChanged();
         }
      }
   }

   public Set<String> getSelectedSet() {
      return new LinkedHashSet<>(this.selectedOptions);
   }

   public void toggleIndex(int count) {
      if (count >= 0 && count < this.options.size()) {
         this.toggleOption(this.options.get(count));
      }
   }

   public MultiChoiceSetting withMinimumSelection(int count) {
      this.minimumSelection = Math.max(0, count);
      return this;
   }

   public boolean isIndexSelected(int count) {
      return count >= 0 && count < this.options.size() && this.selectedOptions.contains(this.options.get(count));
   }

   public List<String> getOptions() {
      return this.options;
   }

   public String getSelectionSummary() {
      return this.getSelectedCount() + "/" + this.options.size();
   }

   public boolean matchesOption(String text) {
      return this.isSelected(text);
   }
}
