package dev.wtfpolar.utils.aethereal;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.Language;

import java.util.*;

public final class AetherealItemHelper {
   private static final Map<String, String> ID_TO_RU = new HashMap<>(4096);
   private static final Map<String, String> RU_TO_ID = new HashMap<>(4096);
   private static final List<String> ALL_RU_NAMES = new ArrayList<>(4096);
   private static final List<String> ALL_RU_BLOCKS = new ArrayList<>(2048);
   private static final List<String> ALL_RU_ITEMS = new ArrayList<>(2048);
   private static boolean initialized = false;

   private AetherealItemHelper() {
   }

   public static synchronized void ensureInitialized() {
      if (initialized) return;

      ID_TO_RU.clear();
      RU_TO_ID.clear();
      ALL_RU_NAMES.clear();
      ALL_RU_BLOCKS.clear();
      ALL_RU_ITEMS.clear();

      registerStaticDictionary();

      try {
         Language lang = Language.getInstance();
         for (Block block : Registries.BLOCK) {
            if (isAir(block)) continue;
            Identifier id = Registries.BLOCK.getId(block);
            if (id == null) continue;
            String path = id.getPath();
            String fullId = id.toString();

            String name = lang.get(block.getTranslationKey());
            if (name != null && !name.isEmpty() && !name.equals(block.getTranslationKey())) {
               registerMapping(name, path, fullId, true);
            }
         }

         for (Item item : Registries.ITEM) {
            if (item == Items.AIR) continue;
            Identifier id = Registries.ITEM.getId(item);
            if (id == null) continue;
            String path = id.getPath();
            String fullId = id.toString();

            boolean isBlockItem = (item instanceof net.minecraft.item.BlockItem);
            String name = lang.get(item.getTranslationKey());
            if (name != null && !name.isEmpty() && !name.equals(item.getTranslationKey())) {
               registerMapping(name, path, fullId, isBlockItem);
            }
         }
      } catch (Throwable ignored) {
      }

      ALL_RU_NAMES.sort(String.CASE_INSENSITIVE_ORDER);
      ALL_RU_BLOCKS.sort(String.CASE_INSENSITIVE_ORDER);
      ALL_RU_ITEMS.sort(String.CASE_INSENSITIVE_ORDER);
      initialized = true;
   }

   public static void invalidate() {
      initialized = false;
   }

   private static boolean isAir(Block block) {
      return block == Blocks.AIR || block == Blocks.CAVE_AIR || block == Blocks.VOID_AIR;
   }

   private static boolean isAirName(String name) {
      if (name == null) return false;
      String lower = name.trim().toLowerCase(Locale.ROOT);
      return lower.equals("air") || lower.equals("minecraft:air")
            || lower.equals("cave_air") || lower.equals("minecraft:cave_air")
            || lower.equals("void_air") || lower.equals("minecraft:void_air")
            || lower.equals("воздух") || lower.equals("пещерный воздух") || lower.equals("воздух пустоты");
   }

   private static void registerMapping(String ruName, String path, String fullId) {
      registerMapping(ruName, path, fullId, true);
   }

   private static void registerMapping(String ruName, String path, String fullId, boolean isBlock) {
      if (isAirName(ruName) || isAirName(path)) return;

      ID_TO_RU.put(path, ruName);
      ID_TO_RU.put(fullId, ruName);

      String lower = ruName.toLowerCase(Locale.ROOT).trim();
      RU_TO_ID.putIfAbsent(lower, path);
      String normalized = lower.replace('ё', 'е');
      RU_TO_ID.putIfAbsent(normalized, path);

      if (!ALL_RU_NAMES.contains(ruName)) {
         ALL_RU_NAMES.add(ruName);
      }
      if (isBlock && !ALL_RU_BLOCKS.contains(ruName)) {
         ALL_RU_BLOCKS.add(ruName);
      } else if (!isBlock && !ALL_RU_ITEMS.contains(ruName)) {
         ALL_RU_ITEMS.add(ruName);
      }
   }

   public static String[] processCompletions(String prefix, String[] completions) {
      if (prefix == null || !prefix.trim().startsWith("#")) {
         return completions;
      }

      ensureInitialized();

      String clean = prefix.trim().substring(1).trim();
      String cmd = clean.contains(" ") ? clean.substring(0, clean.indexOf(' ')).toLowerCase(Locale.ROOT) : clean.toLowerCase(Locale.ROOT);

      boolean isBlockCmd = cmd.equals("mine") || cmd.equals("farm") || cmd.equals("goto") || cmd.equals("click") || cmd.equals("find") || cmd.equals("blacklist");
      boolean isItemCmd = cmd.equals("pickup");

      List<String> pool = isBlockCmd ? ALL_RU_BLOCKS : (isItemCmd ? ALL_RU_ITEMS : ALL_RU_NAMES);

      int lastSpace = prefix != null ? prefix.lastIndexOf(' ') : -1;
      String query = (prefix != null && lastSpace >= 0) ? prefix.substring(lastSpace + 1) : (prefix != null ? prefix : "");
      String queryLower = query.toLowerCase(Locale.ROOT).replace('ё', 'е');

      List<String> result = new ArrayList<>();
      Set<String> seen = new HashSet<>();

      if (completions != null && completions.length > 0) {
         for (String c : completions) {
            if (isAirName(c)) continue;

            String ru = ID_TO_RU.get(c);
            if (ru == null && c.contains(":")) {
               ru = ID_TO_RU.get(c.substring(c.indexOf(':') + 1));
            }
            String finalStr = ru != null ? ru : c;
            if (!isAirName(finalStr) && seen.add(finalStr)) {
               result.add(finalStr);
            }
         }

         result.sort(String.CASE_INSENSITIVE_ORDER);
         return result.toArray(new String[0]);
      }

      if (!queryLower.isEmpty()) {
         for (String ru : pool) {
            if (isAirName(ru)) continue;
            String lower = ru.toLowerCase(Locale.ROOT).replace('ё', 'е');
            if (lower.startsWith(queryLower)) {
               result.add(ru);
            }
         }
         for (String ru : pool) {
            if (isAirName(ru)) continue;
            String lower = ru.toLowerCase(Locale.ROOT).replace('ё', 'е');
            if (!lower.startsWith(queryLower) && lower.contains(queryLower) && !result.contains(ru)) {
               result.add(ru);
            }
         }

         if (!result.isEmpty()) {
            return result.toArray(new String[0]);
         }
      }

      return completions;
   }

   public static String translateCommand(String message) {
      if (message == null || !message.startsWith("#")) {
         return message;
      }

      ensureInitialized();

      String body = message.substring(1).trim();
      if (body.isEmpty()) return message;

      body = body.replace("\"", "").replace("'", "");

      String[] parts = body.split("\\s+");
      if (parts.length < 2) {
         return message;
      }

      String cmd = parts[0];
      boolean isMineCmd = cmd.equalsIgnoreCase("mine") || cmd.equalsIgnoreCase("farm");
      boolean isBlockTargetCmd = isMineCmd || cmd.equalsIgnoreCase("goto") || cmd.equalsIgnoreCase("click") || cmd.equalsIgnoreCase("find");

      Integer trailingCount = null;
      int effectiveLength = parts.length;
      if (isMineCmd && parts.length >= 3) {
         try {
            int countVal = Integer.parseInt(parts[parts.length - 1]);
            try {
               Integer.parseInt(parts[1]);
            } catch (NumberFormatException notFirstNum) {
               if (countVal > 0) {
                  trailingCount = countVal;
                  effectiveLength = parts.length - 1;
               }
            }
         } catch (NumberFormatException ignored) {
         }
      }

      StringBuilder result = new StringBuilder("#").append(cmd);
      if (trailingCount != null) {
         result.append(" ").append(trailingCount);
      }

      int i = 1;
      while (i < effectiveLength) {
         result.append(" ");

         if (isAirName(parts[i])) {
            return null;
         }

         boolean matched = false;
         int maxWindow = Math.min(effectiveLength - i, 6);
         for (int len = maxWindow; len >= 1; len--) {
            StringBuilder phraseBuilder = new StringBuilder();
            for (int k = 0; k < len; k++) {
               if (k > 0) phraseBuilder.append(" ");
               phraseBuilder.append(parts[i + k]);
            }
            String rawPhrase = phraseBuilder.toString().toLowerCase(Locale.ROOT).trim();
            String normPhrase = rawPhrase.replace('ё', 'е');

            String mappedId = RU_TO_ID.get(rawPhrase);
            if (mappedId == null) {
               mappedId = RU_TO_ID.get(normPhrase);
            }

            if (mappedId != null) {
               if (isBlockTargetCmd) {
                  String resolved = resolveBlockForMine(mappedId);
                  Identifier blockId = Identifier.of("minecraft", resolved);
                  if (!Registries.BLOCK.containsId(blockId) || isAir(Registries.BLOCK.get(blockId))) {
                     sendBlockErrorMessage(phraseBuilder.toString(), mappedId);
                     return null;
                  }
                  mappedId = resolved;
               }
               result.append(mappedId);
               i += len;
               matched = true;
               break;
            }
         }

         if (!matched) {
            String token = parts[i];
            if (isBlockTargetCmd && (trailingCount == null || i > 1)) {
               Identifier id = Identifier.of(token.contains(":") ? token.substring(0, token.indexOf(':')) : "minecraft",
                                             token.contains(":") ? token.substring(token.indexOf(':') + 1) : token);
               if (Registries.ITEM.containsId(id) && (!Registries.BLOCK.containsId(id) || isAir(Registries.BLOCK.get(id)))) {
                  sendBlockErrorMessage(token, id.getPath());
                  return null;
               }
            }
            result.append(token);
            i++;
         }
      }

      return result.toString();
   }

   private static void sendBlockErrorMessage(String name, String id) {
      if (net.minecraft.client.MinecraftClient.getInstance() != null && net.minecraft.client.MinecraftClient.getInstance().inGameHud != null) {
         var chat = net.minecraft.client.MinecraftClient.getInstance().inGameHud.getChatHud();
         chat.addMessage(net.minecraft.text.Text.literal("§c[Aethereal] «" + name + "» — это предмет/сущность, а не блок в мире!"));
         chat.addMessage(net.minecraft.text.Text.literal("§e[Aethereal] Команда #mine копает только блоки (например: дубовые доски). Для подбора с земли используйте: #pickup " + id));
      }
   }

   public static String resolveBlockForMine(String id) {
      Identifier blockId = Identifier.of("minecraft", id);
      if (Registries.BLOCK.containsId(blockId) && !isAir(Registries.BLOCK.get(blockId))) {
         return id;
      }
      return switch (id) {
         case "gold_ingot", "raw_gold", "gold_nugget" -> "gold_ore";
         case "iron_ingot", "raw_iron", "iron_nugget" -> "iron_ore";
         case "copper_ingot", "raw_copper" -> "copper_ore";
         case "diamond" -> "diamond_ore";
         case "emerald" -> "emerald_ore";
         case "coal", "charcoal" -> "coal_ore";
         case "lapis_lazuli" -> "lapis_ore";
         case "redstone" -> "redstone_ore";
         case "netherite_ingot", "netherite_scrap" -> "ancient_debris";
         case "quartz" -> "nether_quartz_ore";
         case "wheat" -> "wheat";
         case "carrot" -> "carrots";
         case "potato" -> "potatoes";
         case "beetroot" -> "beetroots";
         case "sugar_cane" -> "sugar_cane";
         case "sweet_berries" -> "sweet_berry_bush";
         case "melon_slice" -> "melon";
         default -> id;
      };
   }

   private static void registerStaticDictionary() {
      registerMapping("Азалия", "azalea", "minecraft:azalea");
      registerMapping("Цветущая азалия", "flowering_azalea", "minecraft:flowering_azalea");
      registerMapping("Листья азалии", "azalea_leaves", "minecraft:azalea_leaves");
      registerMapping("Цветущие листья азалии", "flowering_azalea_leaves", "minecraft:flowering_azalea_leaves");

      registerMapping("Алмаз", "diamond", "minecraft:diamond");
      registerMapping("Алмазная руда", "diamond_ore", "minecraft:diamond_ore");
      registerMapping("Глубинная алмазная руда", "deepslate_diamond_ore", "minecraft:deepslate_diamond_ore");
      registerMapping("Алмазный блок", "diamond_block", "minecraft:diamond_block");

      registerMapping("Железо", "iron_ingot", "minecraft:iron_ingot");
      registerMapping("Железная руда", "iron_ore", "minecraft:iron_ore");
      registerMapping("Глубинная железная руда", "deepslate_iron_ore", "minecraft:deepslate_iron_ore");
      registerMapping("Железный блок", "iron_block", "minecraft:iron_block");

      registerMapping("Золото", "gold_ingot", "minecraft:gold_ingot");
      registerMapping("Золотая руда", "gold_ore", "minecraft:gold_ore");
      registerMapping("Глубинная золотая руда", "deepslate_gold_ore", "minecraft:deepslate_gold_ore");
      registerMapping("Золотой блок", "gold_block", "minecraft:gold_block");

      registerMapping("Медь", "copper_ingot", "minecraft:copper_ingot");
      registerMapping("Медная руда", "copper_ore", "minecraft:copper_ore");
      registerMapping("Глубинная медная руда", "deepslate_copper_ore", "minecraft:deepslate_copper_ore");
      registerMapping("Медный блок", "copper_block", "minecraft:copper_block");

      registerMapping("Уголь", "coal", "minecraft:coal");
      registerMapping("Угольная руда", "coal_ore", "minecraft:coal_ore");
      registerMapping("Глубинная угольная руда", "deepslate_coal_ore", "minecraft:deepslate_coal_ore");
      registerMapping("Угольный блок", "coal_block", "minecraft:coal_block");

      registerMapping("Изумруд", "emerald", "minecraft:emerald");
      registerMapping("Изумрудная руда", "emerald_ore", "minecraft:emerald_ore");
      registerMapping("Глубинная изумрудная руда", "deepslate_emerald_ore", "minecraft:deepslate_emerald_ore");

      registerMapping("Редстоун", "redstone", "minecraft:redstone");
      registerMapping("Красный камень", "redstone", "minecraft:redstone");
      registerMapping("Редстоун руда", "redstone_ore", "minecraft:redstone_ore");
      registerMapping("Красная руда", "redstone_ore", "minecraft:redstone_ore");
      registerMapping("Глубинная редстоун руда", "deepslate_redstone_ore", "minecraft:deepslate_redstone_ore");

      registerMapping("Лазурит", "lapis_lazuli", "minecraft:lapis_lazuli");
      registerMapping("Лазуритовая руда", "lapis_ore", "minecraft:lapis_ore");
      registerMapping("Глубинная лазуритовая руда", "deepslate_lapis_ore", "minecraft:deepslate_lapis_ore");

      registerMapping("Незерит", "netherite_ingot", "minecraft:netherite_ingot");
      registerMapping("Древние обломки", "ancient_debris", "minecraft:ancient_debris");
      registerMapping("Кварц", "quartz", "minecraft:quartz");
      registerMapping("Незеритовый блок", "netherite_block", "minecraft:netherite_block");

      registerMapping("Пшеница", "wheat", "minecraft:wheat");
      registerMapping("Морковь", "carrots", "minecraft:carrots");
      registerMapping("Картошка", "potatoes", "minecraft:potatoes");
      registerMapping("Картофель", "potatoes", "minecraft:potatoes");
      registerMapping("Свекла", "beetroots", "minecraft:beetroots");
      registerMapping("Свёкла", "beetroots", "minecraft:beetroots");
      registerMapping("Тростник", "sugar_cane", "minecraft:sugar_cane");
      registerMapping("Сахарный тростник", "sugar_cane", "minecraft:sugar_cane");
      registerMapping("Бамбук", "bamboo", "minecraft:bamboo");
      registerMapping("Кактус", "cactus", "minecraft:cactus");
      registerMapping("Тыква", "pumpkin", "minecraft:pumpkin");
      registerMapping("Арбуз", "melon", "minecraft:melon");
      registerMapping("Дыня", "melon", "minecraft:melon");
      registerMapping("Ягоды", "sweet_berries", "minecraft:sweet_berries");
      registerMapping("Сладкие ягоды", "sweet_berries", "minecraft:sweet_berries");
      registerMapping("Светящиеся ягоды", "glow_berries", "minecraft:glow_berries");
      registerMapping("Какао", "cocoa", "minecraft:cocoa");
      registerMapping("Какао-бобы", "cocoa_beans", "minecraft:cocoa_beans");
      registerMapping("Нарост", "nether_wart", "minecraft:nether_wart");
      registerMapping("Адский нарост", "nether_wart", "minecraft:nether_wart");

      registerMapping("Дерево", "oak_log", "minecraft:oak_log");
      registerMapping("Дуб", "oak_log", "minecraft:oak_log");
      registerMapping("Дубовое бревно", "oak_log", "minecraft:oak_log");
      registerMapping("Дубовые доски", "oak_planks", "minecraft:oak_planks");
      registerMapping("Береза", "birch_log", "minecraft:birch_log");
      registerMapping("Берёза", "birch_log", "minecraft:birch_log");
      registerMapping("Березовое бревно", "birch_log", "minecraft:birch_log");
      registerMapping("Березовые доски", "birch_planks", "minecraft:birch_planks");
      registerMapping("Ель", "spruce_log", "minecraft:spruce_log");
      registerMapping("Елка", "spruce_log", "minecraft:spruce_log");
      registerMapping("Еловое бревно", "spruce_log", "minecraft:spruce_log");
      registerMapping("Еловые доски", "spruce_planks", "minecraft:spruce_planks");
      registerMapping("Сосна", "spruce_log", "minecraft:spruce_log");
      registerMapping("Акация", "acacia_log", "minecraft:acacia_log");
      registerMapping("Темный дуб", "dark_oak_log", "minecraft:dark_oak_log");
      registerMapping("Тёмный дуб", "dark_oak_log", "minecraft:dark_oak_log");
      registerMapping("Джунглевое дерево", "jungle_log", "minecraft:jungle_log");
      registerMapping("Мангр", "mangrove_log", "minecraft:mangrove_log");
      registerMapping("Вишня", "cherry_log", "minecraft:cherry_log");

      registerMapping("Камень", "stone", "minecraft:stone");
      registerMapping("Булыжник", "cobblestone", "minecraft:cobblestone");
      registerMapping("Глубинный сланец", "deepslate", "minecraft:deepslate");
      registerMapping("Дробленый сланец", "cobbled_deepslate", "minecraft:cobbled_deepslate");
      registerMapping("Земля", "dirt", "minecraft:dirt");
      registerMapping("Трава", "grass_block", "minecraft:grass_block");
      registerMapping("Блок травы", "grass_block", "minecraft:grass_block");
      registerMapping("Песок", "sand", "minecraft:sand");
      registerMapping("Красный песок", "red_sand", "minecraft:red_sand");
      registerMapping("Гравий", "gravel", "minecraft:gravel");
      registerMapping("Глина", "clay", "minecraft:clay");
      registerMapping("Обсидиан", "obsidian", "minecraft:obsidian");
      registerMapping("Плачущий обсидиан", "crying_obsidian", "minecraft:crying_obsidian");
      registerMapping("Незерак", "netherrack", "minecraft:netherrack");
      registerMapping("Эндерняк", "end_stone", "minecraft:end_stone");
      registerMapping("Базальт", "basalt", "minecraft:basalt");
      registerMapping("Чернит", "blackstone", "minecraft:blackstone");
      registerMapping("Диорит", "diorite", "minecraft:diorite");
      registerMapping("Гранит", "granite", "minecraft:granite");
      registerMapping("Андезит", "andesite", "minecraft:andesite");
      registerMapping("Туф", "tuff", "minecraft:tuff");
      registerMapping("Стекло", "glass", "minecraft:glass");
      registerMapping("Лед", "ice", "minecraft:ice");
      registerMapping("Лёд", "ice", "minecraft:ice");
      registerMapping("Плотный лед", "packed_ice", "minecraft:packed_ice");
      registerMapping("Синий лед", "blue_ice", "minecraft:blue_ice");
      registerMapping("Снег", "snow_block", "minecraft:snow_block");
      registerMapping("Мох", "moss_block", "minecraft:moss_block");

      registerMapping("Сундук", "chest", "minecraft:chest");
      registerMapping("Печь", "furnace", "minecraft:furnace");
      registerMapping("Верстак", "crafting_table", "minecraft:crafting_table");
      registerMapping("Наковальня", "anvil", "minecraft:anvil");
      registerMapping("Бочка", "barrel", "minecraft:barrel");
      registerMapping("Воронка", "hopper", "minecraft:hopper");
      registerMapping("Факел", "torch", "minecraft:torch");
      registerMapping("Кровать", "white_bed", "minecraft:white_bed");
      registerMapping("Книжная полка", "bookshelf", "minecraft:bookshelf");
      registerMapping("Спавнер", "spawner", "minecraft:spawner");
   }
}
