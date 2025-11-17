package me.keano.azurite.modules.enderchest;

import lombok.Getter;
import me.keano.azurite.utils.BukkitSerialization;
import org.bson.Document;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.UUID;

@Getter
public class EnderChestProfile {
    private final UUID owner;
    private final int size;
    private final ItemStack[] contents;

    public EnderChestProfile(UUID owner, int size) {
        this.owner = owner;
        this.size = size;
        this.contents = new ItemStack[size];
    }

    public EnderChestProfile(UUID owner, int size, ItemStack[] contents) {
        this.owner = owner;
        this.size = size;
        this.contents = new ItemStack[size];
        System.arraycopy(contents, 0, this.contents, 0, Math.min(contents.length, size));
    }

    public EnderChestProfile resized(int newSize) {
        ItemStack[] newC = new ItemStack[newSize];
        System.arraycopy(this.contents, 0, newC, 0, Math.min(this.contents.length, newSize));
        return new EnderChestProfile(this.owner, newSize, newC);
    }

    public void applyTo(Inventory inventory) {
        for (int i = 0; i < Math.min(inventory.getSize(), contents.length); i++) {
            inventory.setItem(i, contents[i]);
        }
    }

    public static EnderChestProfile fromInventory(UUID owner, Inventory inv) {
        return fromInventory(owner, inv, inv.getSize());
    }

    public static EnderChestProfile fromInventory(UUID owner, Inventory inv, int size) {
        int limit = Math.max(0, Math.min(size, inv.getSize()));
        ItemStack[] stack = new ItemStack[limit];
        for (int i = 0; i < limit; i++) stack[i] = inv.getItem(i);
        return new EnderChestProfile(owner, limit, stack);
    }

    public Document toDocument() {
        return new Document("_id", owner.toString())
                .append("owner", owner.toString())
                .append("size", size)
                .append("contents", BukkitSerialization.itemStackArrayToBase64(contents))
                .append("updatedAt", System.currentTimeMillis());
    }

    public static EnderChestProfile from(Document d) {
        if (d == null) return null;
        UUID owner = UUID.fromString(d.getString("owner"));
        int size = d.getInteger("size", 27);
        ItemStack[] items = BukkitSerialization.itemStackArrayFromBase64(d.getString("contents"));
        return new EnderChestProfile(owner, size, items);
    }
}
