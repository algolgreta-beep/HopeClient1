package dev.wtfpolar.autobuy.items;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class BuyItems {
    private static final List<BuyItem> ITEMS = new ArrayList<>();

    public static void init() {

        register("netherite_ingot", "Незеритовый слиток", Items.NETHERITE_INGOT);
        register("diamond", "Алмаз", Items.DIAMOND);
        register("beacon", "Маяк", Items.BEACON);
        register("dragon_head", "Голова Дракона", Items.DRAGON_HEAD);

        register("villager_egg", "Яйцо крестьянина", Items.VILLAGER_SPAWN_EGG);
        register("zombie_villager_egg", "Яйцо призыва зомби-крестьянина", Items.ZOMBIE_VILLAGER_SPAWN_EGG);

        register("wither_skeleton_skull", "Голова визер-скелета", Items.WITHER_SKELETON_SKULL);
        register("totem_of_undying", "Чарка", Items.TOTEM_OF_UNDYING);
        register("gunpowder", "Порох", Items.GUNPOWDER);
        register("golden_apple", "Золотое яблоко", Items.GOLDEN_APPLE);
        register("enchanted_golden_apple", "Зачарованное золотое яблоко", Items.ENCHANTED_GOLDEN_APPLE);

        register("emerald_ore", "Изумрудная руда", Items.EMERALD_ORE);
        register("diamond_ore", "Алмазная руда", Items.DIAMOND_ORE);

        register("experience_bottle", "Пузырек опыта", Items.EXPERIENCE_BOTTLE);
        register("elytra", "Элитры", Items.ELYTRA);
        register("ender_pearl", "Эндер Жемчуг", Items.ENDER_PEARL);
        register("silver", "Серебро", Items.IRON_INGOT);

        register("crusher_helmet", "Шлем крушителя", Items.NETHERITE_HELMET, AuthCheck.ORIGINAL_MARKER);
        register("crusher_chestplate", "Нагрудник крушителя", Items.NETHERITE_CHESTPLATE, AuthCheck.ORIGINAL_MARKER);
        register("crusher_leggings", "Поножи крушителя", Items.NETHERITE_LEGGINGS, AuthCheck.ORIGINAL_MARKER);
        register("crusher_boots", "Ботинки крушителя", Items.NETHERITE_BOOTS, AuthCheck.ORIGINAL_MARKER);
        register("crusher_mace", "Булава крушителя", Items.MACE, AuthCheck.ORIGINAL_MARKER);
        register("crusher_sword", "Меч крушителя", Items.NETHERITE_SWORD, AuthCheck.ORIGINAL_MARKER);
        register("crusher_trident", "Трезубец Крушителя", Items.TRIDENT, AuthCheck.ORIGINAL_MARKER);
        register("crusher_crossbow", "Арбалет Крушителя", Items.CROSSBOW, AuthCheck.ORIGINAL_MARKER);
        register("crusher_pickaxe", "Кирка Крушителя", Items.NETHERITE_PICKAXE, AuthCheck.ORIGINAL_MARKER);
        register("crusher_spawner", "Спавнер", Items.SPAWNER, AuthCheck.STARRED_HEADER);

        register("god_touch", "Божье касание", Items.BOOK, AuthCheck.STARRED_HEADER);
        register("crusher_scrap", "Трапка", Items.NETHERITE_SCRAP, AuthCheck.STARRED_HEADER);
        register("disorientation", "Дезориентация", Items.POTION, AuthCheck.STARRED_HEADER);
        register("explicit_dust", "Явная пыль", Items.REDSTONE, AuthCheck.STARRED_HEADER);
        register("chunk_loader", "Прогрузчик чанков", Items.HOPPER, AuthCheck.STARRED_HEADER);
        register("ice_arrow", "Стрела обледенения", Items.ARROW, AuthCheck.STARRED_HEADER);
        register("blood_arrow", "Кровавая стрела", Items.ARROW, AuthCheck.STARRED_HEADER);
        register("dragon_skin", "Драконий скин", Items.LEATHER, AuthCheck.STARRED_HEADER);
        register("inevitable_skin", "Неизбежный скин", Items.LEATHER, AuthCheck.STARRED_HEADER);

        register("sphere_chaos", "Сфера Хаоса", Items.PLAYER_HEAD, AuthCheck.STARRED_HEADER);
        register("sphere_satyr", "Сфера Сатира", Items.PLAYER_HEAD, AuthCheck.STARRED_HEADER);
        register("sphere_beast", "Сфера Бестии", Items.PLAYER_HEAD, AuthCheck.STARRED_HEADER);
        register("sphere_ares", "Сфера Ареса", Items.PLAYER_HEAD, AuthCheck.STARRED_HEADER);
        register("sphere_hydra", "Сфера Гидры", Items.PLAYER_HEAD, AuthCheck.STARRED_HEADER);
        register("sphere_icarus", "Сфера Икара", Items.PLAYER_HEAD, AuthCheck.STARRED_HEADER);
        register("sphere_titan", "Сфера Титана", Items.PLAYER_HEAD, AuthCheck.STARRED_HEADER);

        register("airdrop", "Аирдроп", Items.CHEST, AuthCheck.STARRED_HEADER);
        register("undead_altar", "Алтарь Нежити", Items.ENCHANTING_TABLE, AuthCheck.STARRED_HEADER);
        register("sphere_lockpick", "Отмычка к Сферам", Items.TRIPWIRE_HOOK, AuthCheck.STARRED_HEADER);
        register("resource_lockpick", "Отмычка к Ресурсам", Items.TRIPWIRE_HOOK, AuthCheck.STARRED_HEADER);

        register("tier_black", "TIER BLACK", Items.TNT, AuthCheck.STARRED_HEADER, "tier black блэк черный tnt тнт", "блэк");
        register("tier_white", "TIER WHITE", Items.TNT, AuthCheck.STARRED_HEADER, "tier white вайт белый tnt тнт", "вайт");

        register("snotvornoe", "Снотворное", Items.POTION);
        register("svyataya_voda", "Святая Вода", Items.POTION);
        register("potion_assassin", "Зелье Ассасина", Items.POTION);
        register("palladin", "Палладин", Items.POTION);
        register("radiacia", "Радиация", Items.POTION);
        register("hlopushka", "Хлопушка", Items.POTION);

        register("bozhya_aura", "Божья Аура", Items.NETHER_STAR);

        register("talisman_yarosti", "Талисман Ярости", Items.TOTEM_OF_UNDYING, AuthCheck.STARRED_HEADER);
        register("talisman_mraka", "Талисман Мрака", Items.TOTEM_OF_UNDYING, AuthCheck.STARRED_HEADER);
        register("talisman_krushitelya", "Талисман Крушителя", Items.TOTEM_OF_UNDYING, AuthCheck.STARRED_HEADER);
        register("talisman_karatelya", "Талисман Карателя", Items.TOTEM_OF_UNDYING, AuthCheck.STARRED_HEADER);
        register("talisman_tirana", "Талисман Тирана", Items.TOTEM_OF_UNDYING, AuthCheck.STARRED_HEADER);
        register("talisman_razdora", "Талисман Раздора", Items.TOTEM_OF_UNDYING, AuthCheck.STARRED_HEADER);
        register("talisman_vihrya", "Талисман Вихря", Items.TOTEM_OF_UNDYING, AuthCheck.STARRED_HEADER);
        register("talisman_demona", "Талисман Демона", Items.TOTEM_OF_UNDYING, AuthCheck.STARRED_HEADER);
    }

    private static void register(String id, String displayName, Item item) {
        register(id, displayName, item, AuthCheck.NONE, "", displayName);
    }

    private static void register(String id, String displayName, Item item, AuthCheck authCheck) {
        register(id, displayName, item, authCheck, "", displayName);
    }

    private static void register(String id, String displayName, Item item, AuthCheck authCheck, String searchTags) {
        register(id, displayName, item, authCheck, searchTags, displayName);
    }

    private static void register(String id, String displayName, Item item, AuthCheck authCheck, String searchTags, String ahSearchQuery) {
        ITEMS.add(new BuyItem(id, displayName, item, authCheck, searchTags, ahSearchQuery));
    }

    public static List<BuyItem> getItems() {
        return Collections.unmodifiableList(ITEMS);
    }

    public static BuyItem getById(String id) {
        for (BuyItem entry : ITEMS) {
            if (entry.getId().equals(id)) {
                return entry;
            }
        }
        return null;
    }

    public enum AuthCheck {
        NONE,
        STARRED_HEADER,
        ORIGINAL_MARKER
    }

    public static class BuyItem {
        private final String id;
        private final String displayName;
        private final Item item;
        private final AuthCheck authCheck;
        private final String searchTags;
        private final String ahSearchQuery;

        public BuyItem(String id, String displayName, Item item, AuthCheck authCheck, String searchTags, String ahSearchQuery) {
            this.id = id;
            this.displayName = displayName;
            this.item = item;
            this.authCheck = authCheck;
            this.searchTags = searchTags != null ? searchTags.toLowerCase() : "";
            this.ahSearchQuery = ahSearchQuery != null && !ahSearchQuery.isEmpty() ? ahSearchQuery : displayName;
        }

        public String getId() {
            return id;
        }

        public String getDisplayName() {
            return displayName;
        }

        public Item getItem() {
            return item;
        }

        public AuthCheck getAuthCheck() {
            return authCheck;
        }

        public String getSearchTags() {
            return searchTags;
        }

        public String getAhSearchQuery() {
            return ahSearchQuery;
        }

        public boolean matchesSearch(String query) {
            if (query == null || query.isEmpty()) {
                return true;
            }
            String lowerQuery = query.toLowerCase().trim();
            return displayName.toLowerCase().contains(lowerQuery) ||
                   id.toLowerCase().contains(lowerQuery) ||
                   (!searchTags.isEmpty() && searchTags.contains(lowerQuery));
        }

        public ItemStack createIcon() {
            return new ItemStack(item);
        }
    }
}
