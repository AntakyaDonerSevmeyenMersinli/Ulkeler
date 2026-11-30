package com.lacking.ulkeler;

import com.lacking.ulkeler.block.TelevisionBlock;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Ulkeler.MODID);

    public static final DeferredBlock<TelevisionBlock> TELEVISION = BLOCKS.registerBlock("televizyon",
            TelevisionBlock::new,
            BlockBehaviour.Properties.of().strength(1.0f).sound(SoundType.METAL).noOcclusion().lightLevel(s -> 6));

    public static final DeferredItem<BlockItem> TELEVISION_ITEM = ModItems.ITEMS.registerSimpleBlockItem(TELEVISION);

    private ModBlocks() {}
}
