package dev.wtfpolar.autobuy.delta;




import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtElement;

public record NBTCondition(String a) {

    @Override
    public String a() {
        return this.a;
    }

    public boolean a(ItemStack stack) {
        NbtElement nbt = net.minecraft.item.ItemStack.CODEC.encodeStart(net.minecraft.client.MinecraftClient.getInstance().world.getRegistryManager().getOps(net.minecraft.nbt.NbtOps.INSTANCE), stack).result().orElse(null);
        return nbt != null && nbt.toString().replaceAll("§.", "").toLowerCase().replaceAll("\\s+", "").trim().contains(this.a.replaceAll("§.", "").toLowerCase().replaceAll("\\s+", "").trim());
    }
}
