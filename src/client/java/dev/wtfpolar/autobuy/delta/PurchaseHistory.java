package dev.wtfpolar.autobuy.delta;

import com.google.gson.*;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

public final class PurchaseHistory {
    private static final Map<Purchase,ItemStack> ICONS=new WeakHashMap<>();
    public record Purchase(String itemId,String name,int count,long total,String seller,long time,String stackData) {
        public ItemStack icon() {
            return ICONS.computeIfAbsent(this,PurchaseHistory::restoreIcon);
        }
        public double unitPrice() { return total/(double)Math.max(1,count); }
    }
    public static Purchase capture(ItemStack stack,long total,String seller) {
        String data=null;
        var mc=net.minecraft.client.MinecraftClient.getInstance();
        if(mc.world!=null) {
            data=ItemStack.CODEC.encodeStart(mc.world.getRegistryManager().getOps(com.mojang.serialization.JsonOps.INSTANCE),stack)
                .result().map(JsonElement::toString).orElse(null);
        }
        Purchase record=new Purchase(Registries.ITEM.getId(stack.getItem()).toString(),stack.getName().getString(),stack.getCount(),total,seller,System.currentTimeMillis(),data);
        ICONS.put(record,stack.copy());
        return record;
    }
    private static ItemStack restoreIcon(Purchase record) {
        try {
            var mc=net.minecraft.client.MinecraftClient.getInstance();
            if(record.stackData()!=null&&mc.world!=null) {
                var decoded=ItemStack.CODEC.parse(mc.world.getRegistryManager().getOps(com.mojang.serialization.JsonOps.INSTANCE),JsonParser.parseString(record.stackData())).result();
                if(decoded.isPresent())return decoded.get();
            }
            String name=record.name().replaceAll("§.","").strip();
            for(AutoBuyEntry entry:AutoBuyEntry.values()) {
                if(entry.getDisplayName().replaceAll("§.","").strip().equalsIgnoreCase(name))return entry.icon().copy();
            }
            return new ItemStack(Registries.ITEM.get(Identifier.of(record.itemId())));
        } catch(Exception ignored) {return ItemStack.EMPTY;}
    }
    private static Path path() { return FabricLoader.getInstance().getConfigDir().resolve("apple/autobuy-history.json"); }
    public static List<Purchase> load() {
        try {
            Purchase[] records=AutoBuyStore.GSON.fromJson(Files.readString(path()),Purchase[].class);
            List<Purchase> result=new ArrayList<>();
            if(records!=null)for(Purchase p:records)if(p!=null&&p.name()!=null&&p.itemId()!=null&&p.seller()!=null&&p.count()>0&&p.total()>0&&p.time()>0&&result.size()<100)result.add(p);
            return result;
        } catch (Exception ignored) {return new ArrayList<>();}
    }
    public static void save(List<Purchase> records) {
        try {
            Files.createDirectories(path().getParent());Path temp=path().resolveSibling("autobuy-history.tmp");
            Files.writeString(temp,AutoBuyStore.GSON.toJson(records));Files.move(temp,path(),StandardCopyOption.REPLACE_EXISTING);
        } catch(Exception error) {org.slf4j.LoggerFactory.getLogger("AppleAutoBuy").warn("Cannot save purchase history",error);}
    }
    private PurchaseHistory() { }
}
