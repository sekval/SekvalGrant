package me.sekval.gui;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import me.sekval.SekvalGrant;

public class SgGuiHolder implements InventoryHolder {

    private final GuiType type;
    private final int page;
    private final String group; // выбранная группа (только для PLAYERS)

    public SgGuiHolder(GuiType type, int page, String group) {
        this.type = type;
        this.page = page;
        this.group = group;
    }

    public GuiType getType() { return type; }
    public int getPage() { return page; }
    public String getGroup() { return group; }

    @Override
    public Inventory getInventory() {
        return null;
    }
}