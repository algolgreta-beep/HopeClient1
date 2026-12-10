package dev.wtfpolar.autobuy.delta;

import com.google.gson.*;
import java.nio.file.*;
import net.fabricmc.loader.api.FabricLoader;

public final class AutoBuyStore {
    private static boolean loaded;
    public static final Gson GSON=new GsonBuilder().setPrettyPrinting().create();
    public static Path path() { return FabricLoader.getInstance().getConfigDir().resolve("apple/autobuy-delta.json"); }
    private AutoBuyStore() { }
    private static java.util.List<Condition> conditions(AutoBuyEntry entry) {
        java.util.List<Condition> result=new java.util.ArrayList<>();
        if(entry.getEnchantmentProcessor()!=null)result.addAll(entry.getEnchantmentProcessor().b());
        if(entry.getDescriptionProcessor()!=null)result.addAll(entry.getDescriptionProcessor().b());
        return result;
    }
    public static void ensureLoaded() { if(!loaded) { load(); loaded=true; } }
    public static String save() {
        try {
            JsonArray array=new JsonArray();
            for(AutoBuyEntry entry:AutoBuyEntry.values()) {
                JsonObject row=new JsonObject();row.addProperty("id",entry.name());row.addProperty("name",entry.getDisplayName());
                row.addProperty("status",entry.enabled());row.addProperty("price",entry.maxUnitPrice());
                JsonObject filters=new JsonObject();
                for(Condition c:conditions(entry)) {
                    JsonObject value=new JsonObject();value.addProperty("type",c.h().name());value.addProperty("level",c.g());filters.add(c.f(),value);
                }
                row.add("filters",filters);array.add(row);
            }
            Files.createDirectories(path().getParent());Path temp=path().resolveSibling("autobuy-delta.tmp");
            Files.writeString(temp,GSON.toJson(array));Files.move(temp,path(),StandardCopyOption.REPLACE_EXISTING);
            return "Настройки сохранены";
        } catch(Exception e) { return "Ошибка сохранения: "+e.getClass().getSimpleName(); }
    }
    public static String load() {
        if(!Files.exists(path()))return "Новый профиль AutoBuy";
        try {
            JsonArray array=JsonParser.parseString(Files.readString(path())).getAsJsonArray();
            for(var element:array) {
                JsonObject row=element.getAsJsonObject();
                for(AutoBuyEntry entry:AutoBuyEntry.values()) {
                    boolean match=row.has("id")?entry.name().equals(row.get("id").getAsString()):row.has("name")&&entry.getDisplayName().equals(row.get("name").getAsString());
                    if(!match)continue;
                    double price=row.get("price").getAsDouble();
                    if(!Double.isFinite(price)||price<0||price>1e15)continue;
                    entry.setPrice(price);entry.setActive(row.has("status")&&row.get("status").getAsBoolean());
                    if(row.has("filters")) {
                        JsonObject filters=row.getAsJsonObject("filters");
                        for(Condition c:conditions(entry)) {
                            if(!filters.has(c.f()))continue;
                            JsonObject value=filters.getAsJsonObject(c.f());
                            c.a(ItemType.valueOf(value.get("type").getAsString()));
                            c.a(Math.max(0,Math.min(255,value.get("level").getAsInt())));
                        }
                    }
                }
            }
            return "Настройки загружены";
        } catch(Exception e) { return "Ошибка загрузки: "+e.getClass().getSimpleName(); }
    }
}
