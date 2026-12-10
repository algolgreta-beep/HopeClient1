package dev.wtfpolar.module.api.settings.impl;

import dev.wtfpolar.module.api.Module;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

public final class StringListSetting extends StringSetting {
    public StringListSetting(Module parent, String name, String value) {
        super(parent, name, value);
    }

    public List<String> getValues() {
        String value = this.getValue();
        if (value != null && !value.isBlank()) {
            LinkedHashSet<String> set = new LinkedHashSet<>();
            for (String item : value.split(",")) {
                String formatted = formatValue(item);
                if (!formatted.isEmpty()) {
                    set.add(formatted);
                }
            }
            return List.copyOf(set);
        }
        return List.of();
    }

    public boolean addValue(String rawValue) {
        String formatted = formatValue(rawValue);
        if (formatted.isEmpty()) {
            return false;
        }
        ArrayList<String> values = new ArrayList<>(this.getValues());
        if (values.contains(formatted)) {
            return false;
        }
        values.add(formatted);
        this.set(String.join(",", values));
        return true;
    }

    public boolean removeValue(String value) {
        String formatted = formatValue(value);
        ArrayList<String> values = new ArrayList<>(this.getValues());
        boolean removed = values.remove(formatted);
        if (removed) {
            this.set(String.join(",", values));
        }
        return removed;
    }

    private static String formatValue(String value) {
        return value == null ? "" : value.replaceAll("[^0-9]", "");
    }
}