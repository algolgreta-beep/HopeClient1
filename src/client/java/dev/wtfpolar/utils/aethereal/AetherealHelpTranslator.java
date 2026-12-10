package dev.wtfpolar.utils.aethereal;

import net.minecraft.text.HoverEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.PlainTextContent;
import net.minecraft.text.Style;
import net.minecraft.text.Text;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class AetherealHelpTranslator {
   private static final Map<String, String> EXACT_TRANSLATIONS = new LinkedHashMap<>();
   private static final Map<String, String> PHRASE_TRANSLATIONS = new LinkedHashMap<>();

   static {
      EXACT_TRANSLATIONS.put("All Baritone commands (clickable):", "Все команды Baritone (нажмите для справки):");
      EXACT_TRANSLATIONS.put("Click to view full help", "Нажмите для подробной справки");
      EXACT_TRANSLATIONS.put("Click to return to the help menu", "Нажмите, чтобы вернуться в меню помощи");
      EXACT_TRANSLATIONS.put("Click to view next page", "Нажмите для перехода на следующую страницу");
      EXACT_TRANSLATIONS.put("Click to view previous page", "Нажмите для перехода на предыдущую страницу");
      EXACT_TRANSLATIONS.put("Click to set goal to this waypoint", "Нажмите, чтобы установить цель на эту точку");
      EXACT_TRANSLATIONS.put("Click to set goal to this position", "Нажмите, чтобы установить цель на эту позицию");
      EXACT_TRANSLATIONS.put("Click to delete this waypoint", "Нажмите, чтобы удалить эту точку");
      EXACT_TRANSLATIONS.put("Click to select", "Нажмите для выбора");
      EXACT_TRANSLATIONS.put("Click to show a command to recreate this waypoint", "Нажмите, чтобы показать команду создания точки");
      EXACT_TRANSLATIONS.put("Click to set the setting back to this value", "Нажмите, чтобы вернуть значение настройки");
      EXACT_TRANSLATIONS.put("View all commands or help on specific ones", "Просмотр всех команд или справка по конкретной");
      EXACT_TRANSLATIONS.put("Usage:", "Использование:");
      EXACT_TRANSLATIONS.put("Next", "Вперед");
      EXACT_TRANSLATIONS.put("Previous", "Назад");
      EXACT_TRANSLATIONS.put("Mine some blocks", "Копать указанные блоки");
      EXACT_TRANSLATIONS.put("The mine command allows you to tell Baritone to search for and mine individual blocks.", "Команда mine позволяет Baritone искать и копать отдельные блоки.");
      EXACT_TRANSLATIONS.put("The specified blocks can be ores, or any other block.", "Указанные блоки могут быть рудой или любым другим блоком.");
      EXACT_TRANSLATIONS.put("Also see the legitMine settings (see #set l legitMine).", "Также смотрите настройки legitMine (#set l legitMine).");
      EXACT_TRANSLATIONS.put("> mine diamond_ore - Mines all diamonds it can find.", "> mine diamond_ore - Копает все найденные алмазы.");
      EXACT_TRANSLATIONS.put("Harvest and replant crops", "Собирать и засевать урожай");
      EXACT_TRANSLATIONS.put("Farm nearby crops", "Собирать урожай поблизости");
      EXACT_TRANSLATIONS.put("Travel to a block or coordinate", "Идти к указанному блоку или координатам");
      EXACT_TRANSLATIONS.put("Tell Baritone to come to you", "Сказать Baritone подойти к вам");
      EXACT_TRANSLATIONS.put("Start heading towards your camera", "Идти к позиции вашей камеры");
      EXACT_TRANSLATIONS.put("Follow the specified entity", "Следовать за указанной сущностью");
      EXACT_TRANSLATIONS.put("Follow entity things", "Следовать за сущностями");
      EXACT_TRANSLATIONS.put("Build a schematic", "Построить схематику");
      EXACT_TRANSLATIONS.put("Builds the loaded schematic", "Построить загруженную схематику");
      EXACT_TRANSLATIONS.put("Cancel what Baritone is currently doing", "Отменить текущее действие Baritone");
      EXACT_TRANSLATIONS.put("Stop all Baritone actions", "Остановить работу Baritone");
      EXACT_TRANSLATIONS.put("Pause all Baritone processes", "Приостановить процессы Baritone");
      EXACT_TRANSLATIONS.put("Pauses Baritone until you use resume", "Приостановить Baritone до команды resume");
      EXACT_TRANSLATIONS.put("Resume all Baritone processes", "Возобновить процессы Baritone");
      EXACT_TRANSLATIONS.put("Resumes Baritone after a pause", "Возобновить Baritone после паузы");
      EXACT_TRANSLATIONS.put("Tells you if Baritone is paused", "Показать статус паузы Baritone");
      EXACT_TRANSLATIONS.put("Clear the current goal", "Очистить текущую цель");
      EXACT_TRANSLATIONS.put("Explore the world", "Исследовать мир и чанки");
      EXACT_TRANSLATIONS.put("Explore things", "Исследовать территорию");
      EXACT_TRANSLATIONS.put("Explore chunks from a json", "Исследовать чанки из JSON-файла");
      EXACT_TRANSLATIONS.put("Walk straight ahead in a 1x2 tunnel", "Копать прямой туннель 1x2");
      EXACT_TRANSLATIONS.put("Set a goal to tunnel in your current direction", "Копать туннель в текущем направлении");
      EXACT_TRANSLATIONS.put("Travel in a straight line along a given axis", "Идти по прямой линии вдоль оси");
      EXACT_TRANSLATIONS.put("Travel in your current direction", "Идти в текущем направлении взгляда");
      EXACT_TRANSLATIONS.put("Travel to the highest solid block above you", "Выбраться на поверхность");
      EXACT_TRANSLATIONS.put("Used to get out of caves, mines, ...", "Выбраться из пещер и шахт на поверхность");
      EXACT_TRANSLATIONS.put("Manage waypoints", "Управление путевыми точками");
      EXACT_TRANSLATIONS.put("Sets your home waypoint", "Установить точку дома (home)");
      EXACT_TRANSLATIONS.put("Path to your home waypoint", "Идти к точке дома (home)");
      EXACT_TRANSLATIONS.put("View and set Baritone settings", "Просмотр и изменение настроек Baritone");
      EXACT_TRANSLATIONS.put("View or change settings", "Просмотр или изменение настроек");
      EXACT_TRANSLATIONS.put("View modified settings", "Список измененных настроек");
      EXACT_TRANSLATIONS.put("List modified settings", "Список измененных настроек");
      EXACT_TRANSLATIONS.put("Reset all settings to their default values", "Сброс всех настроек на умолчания");
      EXACT_TRANSLATIONS.put("Reset all settings or just one", "Сброс всех настроек или одной");
      EXACT_TRANSLATIONS.put("Set or clear the goal", "Установить или очистить цель");
      EXACT_TRANSLATIONS.put("Go to a coordinate or block", "Идти к координатам или блоку");
      EXACT_TRANSLATIONS.put("Start heading towards the goal", "Начать движение к цели");
      EXACT_TRANSLATIONS.put("View process state information", "Информация о текущем процессе");
      EXACT_TRANSLATIONS.put("View the current process", "Показать активный процесс Baritone");
      EXACT_TRANSLATIONS.put("View the current ETA", "Показать примерное время прибытия (ETA)");
      EXACT_TRANSLATIONS.put("View the Baritone version", "Показать версию Baritone");
      EXACT_TRANSLATIONS.put("View how far along the path you are", "Показать оставшееся расстояние до цели");
      EXACT_TRANSLATIONS.put("Re-cache chunks", "Перепаковать чанки в кэш");
      EXACT_TRANSLATIONS.put("Force the world scanner to repack cached chunks", "Перепаковать чанки мира в кэш");
      EXACT_TRANSLATIONS.put("Search for blocks in the cache", "Найти блоки в кэше мира");
      EXACT_TRANSLATIONS.put("Find positions of a certain block", "Найти координаты определенного блока");
      EXACT_TRANSLATIONS.put("Save the cache of the world to disk", "Сохранить кэш мира на диск");
      EXACT_TRANSLATIONS.put("Saves Baritone's cache for this world", "Сохранить кэш мира Baritone");
      EXACT_TRANSLATIONS.put("Saves Baritone's cache for this world", "Сохранить кэш мира Baritone");
      EXACT_TRANSLATIONS.put("Reloads Baritone's cache for this world", "Перезагрузить кэш мира Baritone");
      EXACT_TRANSLATIONS.put("Reloads Baritone's cache for this world", "Перезагрузить кэш мира Baritone");
      EXACT_TRANSLATIONS.put("Run garbage collection on the world cache", "Очистить память кэша мира");
      EXACT_TRANSLATIONS.put("Call System.gc()", "Очистить память сборщиком мусора");
      EXACT_TRANSLATIONS.put("Calls System.gc().", "Вызывает сборщик мусора System.gc()");
      EXACT_TRANSLATIONS.put("Clear the selection entirely", "Полностью очистить выделение");
      EXACT_TRANSLATIONS.put("Clear all blocks within the selection", "Сломать все блоки внутри выделения");
      EXACT_TRANSLATIONS.put("Fill the selection with blocks", "Заполнить выделение блоками");
      EXACT_TRANSLATIONS.put("Invert the current selection", "Инвертировать текущее выделение");
      EXACT_TRANSLATIONS.put("Run away from the current goal", "Бежать от текущей цели");
      EXACT_TRANSLATIONS.put("Set the custom goal to your current position", "Установить цель на вашу позицию");
      EXACT_TRANSLATIONS.put("Set a goal to the axes", "Установить цель на координатные оси");
      EXACT_TRANSLATIONS.put("Blacklist closest block", "Добавить ближайший блок в черный список");
      EXACT_TRANSLATIONS.put("Tell Baritone to click the mouse", "Кликнуть мышью");
      EXACT_TRANSLATIONS.put("Open click", "Кликнуть мышью");
      EXACT_TRANSLATIONS.put("Pickup items", "Подбирать предметы");
      EXACT_TRANSLATIONS.put("Fix glitched chunks", "Исправить баги отображения чанков");
      EXACT_TRANSLATIONS.put("Force cancel", "Принудительно отменить действие");
      EXACT_TRANSLATIONS.put("WorldEdit-like commands", "Команды редактирования мира (WorldEdit)");
      EXACT_TRANSLATIONS.put("elytra time", "Полет на элитрах (Elytra)");
      EXACT_TRANSLATIONS.put("User-defined shortcuts for commands", "Пользовательские ярлыки для команд");
      EXACT_TRANSLATIONS.put("Find the closest coordinate that meets the conditions", "Найти ближайшие подходящие координаты");
      EXACT_TRANSLATIONS.put("Send your head to an angle", "Повернуть взгляд на заданный угол");
      EXACT_TRANSLATIONS.put("World info and statistics", "Информация о мире и статистика");
      EXACT_TRANSLATIONS.put("Version info", "Информация о версии Baritone");
      PHRASE_TRANSLATIONS.put("Click to view full help", "Нажмите для подробной справки");
      PHRASE_TRANSLATIONS.put("Click to return to the help menu", "Нажмите, чтобы вернуться в меню помощи");
      PHRASE_TRANSLATIONS.put("All Baritone commands (clickable):", "Все команды Baritone (нажмите для справки):");
      PHRASE_TRANSLATIONS.put("Starting to farm", "Начинаю сбор урожая");
      PHRASE_TRANSLATIONS.put("Goal and path cleared", "Цель и путь очищены");
      PHRASE_TRANSLATIONS.put("Successfully cancelled", "Действие успешно отменено");
      PHRASE_TRANSLATIONS.put("Paused", "Приостановлено");
      PHRASE_TRANSLATIONS.put("Resumed", "Возобновлено");
   }

   private AetherealHelpTranslator() {
   }

   public static Text translateText(Text text) {
      return translateText(text, 0);
   }

   private static Text translateText(Text text, int depth) {
      if (text == null) return null;
      if (depth > 20) return text;

      Style style = text.getStyle();
      if (style != null && style.getHoverEvent() != null) {
         HoverEvent hoverEvent = style.getHoverEvent();
         if (hoverEvent instanceof HoverEvent.ShowText showText) {
            Text hoverContent = showText.value();
            if (hoverContent != null) {
               Text translatedHover = translateText(hoverContent, depth + 1);
               style = style.withHoverEvent(new HoverEvent.ShowText(translatedHover));
            }
         }
      }

      String direct = getDirectString(text);
      String translated = translateString(direct);
      MutableText result = Text.literal(translated).setStyle(style);

      List<Text> siblings = text.getSiblings();
      if (siblings != null && !siblings.isEmpty()) {
         for (Text sibling : siblings) {
            result.append(translateText(sibling, depth + 1));
         }
      }

      return result;
   }

   public static String translateString(String input) {
      if (input == null || input.isEmpty()) return input;

      String trimmed = input.trim();
      String exact = EXACT_TRANSLATIONS.get(trimmed);
      if (exact != null) {
         return input.replace(trimmed, exact);
      }

      if (trimmed.startsWith("-") || trimmed.startsWith("—")) {
         int dashIdx = input.indexOf('-');
         if (dashIdx == -1) dashIdx = input.indexOf('—');
         String right = trimmed.substring(trimmed.indexOf('-') != -1 ? trimmed.indexOf('-') + 1 : trimmed.indexOf('—') + 1).trim();
         String translatedRight = EXACT_TRANSLATIONS.get(right);
         if (translatedRight != null) {
            int originalDash = input.indexOf('-');
            if (originalDash == -1) originalDash = input.indexOf('—');
            return input.substring(0, originalDash) + translatedRight;
         }
      }

      if (trimmed.contains(" - ")) {
         int split = trimmed.indexOf(" - ");
         String desc = trimmed.substring(split + 3).trim();
         String translatedDesc = EXACT_TRANSLATIONS.get(desc);
         if (translatedDesc != null) {
            int originalSplit = input.indexOf(" - ");
            return input.substring(0, originalSplit) + " - " + translatedDesc;
         }
      }

      if (trimmed.startsWith(">")) {
         String sub = trimmed.substring(1).trim();
         if (sub.contains(" - ")) {
            int split = sub.indexOf(" - ");
            String cmd = sub.substring(0, split).trim();
            String desc = sub.substring(split + 3).trim();
            String translatedDesc = EXACT_TRANSLATIONS.get(desc);
            if (translatedDesc != null) {
               return input.replace(trimmed, cmd + " - " + translatedDesc);
            }
         }
      }

      if (trimmed.startsWith("Page") && (trimmed.contains(" of ") || trimmed.contains("/"))) {
         return input.replace("Page", "Страница").replace(" of ", " из ");
      }

      if (trimmed.startsWith("Mining ")) {
         return input.replace("Mining ", "Копаю ");
      }

      if (trimmed.startsWith("Error at argument #")) {
         return input.replace("Error at argument #", "Ошибка в аргументе #");
      }

      String res = input;
      for (Map.Entry<String, String> entry : PHRASE_TRANSLATIONS.entrySet()) {
         if (res.contains(entry.getKey())) {
            res = res.replace(entry.getKey(), entry.getValue());
         }
      }
      return res;
   }

   private static String getDirectString(Text text) {
      if (text == null) return "";
      if (text.getContent() instanceof PlainTextContent plain) {
         return plain.string();
      }
      if (text.getSiblings().isEmpty()) {
         return text.getString();
      }
      return "";
   }
}
