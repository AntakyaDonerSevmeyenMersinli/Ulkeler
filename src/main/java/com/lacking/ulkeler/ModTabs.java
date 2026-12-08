package com.lacking.ulkeler;

import com.lacking.ulkeler.item.NewspaperItem;
import com.lacking.ulkeler.model.WorldModel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BannerBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Modun kendi yaratici envanter sekmesi. Ulke listesi sabit oldugu icin istemcide de dolu gorunur. */
public final class ModTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Ulkeler.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = TABS.register("ulkeler",
            () -> CreativeModeTab.builder()
                    .title(Component.literal("Ülkeler"))
                    .icon(() -> new ItemStack(ModItems.NEWSPAPER.get()))
                    .displayItems((params, output) -> {
                        output.accept(ModItems.SOLDIER_EGG.get());
                        output.accept(ModBlocks.TELEVISION_ITEM.get());
                        output.accept(ModBlocks.BUREAU_ITEM.get());
                        output.accept(ModBlocks.MISSION_BOARD_ITEM.get());
                        output.accept(ModBlocks.BALLOT_BOX_ITEM.get());
                        output.accept(ModItems.NEWSPAPER.get());
                        for (String[] r : WorldModel.ROSTER) {
                            DyeColor dye = DyeColor.byName(r[6], DyeColor.WHITE);
                            output.accept(NewspaperItem.forCountry(ModItems.NEWSPAPER.get(), r[0], r[1]));
                            ItemStack flag = new ItemStack(BannerBlock.byColor(dye).asItem());
                            flag.set(DataComponents.CUSTOM_NAME, Component.literal(r[1] + " Bayrağı")
                                    .withStyle(s -> s.withColor(dye.getTextColor())));
                            output.accept(flag);
                        }
                    })
                    .build());

    private ModTabs() {}
}
