package com.lacking.ulkeler;

import com.lacking.ulkeler.item.NewspaperItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Ulkeler.MODID);

    public static final DeferredHolder<Item, NewspaperItem> NEWSPAPER = ITEMS.register("gazete",
            () -> new NewspaperItem(new Item.Properties().stacksTo(1)));

    /** Yumurtadan dogan asker, bulundugu yere en yakin baskentin ulkesine baglanir. */
    public static final DeferredHolder<Item, DeferredSpawnEggItem> SOLDIER_EGG = ITEMS.register("asker_yumurtasi",
            () -> new DeferredSpawnEggItem(ModEntities.SOLDIER, 0x3B4A2F, 0xC8B560, new Item.Properties()));

    private ModItems() {}
}
