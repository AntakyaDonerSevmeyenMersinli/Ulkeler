package com.lacking.ulkeler;

import com.lacking.ulkeler.item.NewspaperItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Ulkeler.MODID);

    public static final DeferredHolder<Item, NewspaperItem> NEWSPAPER = ITEMS.register("gazete",
            () -> new NewspaperItem(new Item.Properties().stacksTo(1)));

    private ModItems() {}
}
