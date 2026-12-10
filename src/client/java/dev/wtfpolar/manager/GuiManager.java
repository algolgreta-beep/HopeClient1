package dev.wtfpolar.manager;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.Properties;

public class GuiManager {

    public static final File file = new File("C:/AppleDlc/Apple/config", "theme/theme.json");
    private Theme currentTheme = Theme.NIGHT;

    public void init() {
        try {

            File parent = file.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }

            if (!file.exists()) {
                file.createNewFile();
                saveSettings();
            } else {
                readSettings();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        dev.wtfpolar.screen.Menu.selectedTheme = currentTheme;
        dev.wtfpolar.screen.Menu.preSelectedTheme = currentTheme;
    }
    public void setGuiTheme(Theme theme) {
        currentTheme = theme;
        saveSettings();
    }

    public Theme getCurrentTheme() {
        return currentTheme;
    }

    private void saveSettings() {
        try (FileWriter writer = new FileWriter(file)) {
            Properties props = new Properties();
            props.setProperty("theme", currentTheme.name());
            props.store(writer, "GUI Settings");
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void readSettings() {
        try (FileReader reader = new FileReader(file)) {
            Properties props = new Properties();
            props.load(reader);
            currentTheme = Theme.valueOf(props.getProperty("theme", Theme.NIGHT.name()));
        } catch (IOException | IllegalArgumentException e) {
            e.printStackTrace();
        }
    }
}
