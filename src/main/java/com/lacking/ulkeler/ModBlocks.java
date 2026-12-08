package com.lacking.ulkeler;

import com.lacking.ulkeler.block.StationBlock;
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

    private static BlockBehaviour.Properties wood() {
        return BlockBehaviour.Properties.of().strength(1.5f).sound(SoundType.WOOD);
    }

    public static final DeferredBlock<StationBlock.Bureau> BUREAU =
            BLOCKS.registerBlock("kayit_burosu", StationBlock.Bureau::new, wood());
    public static final DeferredBlock<StationBlock.MissionBoard> MISSION_BOARD =
            BLOCKS.registerBlock("gorev_panosu", StationBlock.MissionBoard::new, wood());
    public static final DeferredBlock<StationBlock.BallotBox> BALLOT_BOX =
            BLOCKS.registerBlock("secim_sandigi", StationBlock.BallotBox::new, wood());

    public static final DeferredItem<BlockItem> BUREAU_ITEM = ModItems.ITEMS.registerSimpleBlockItem(BUREAU);
    public static final DeferredItem<BlockItem> MISSION_BOARD_ITEM = ModItems.ITEMS.registerSimpleBlockItem(MISSION_BOARD);
    public static final DeferredItem<BlockItem> BALLOT_BOX_ITEM = ModItems.ITEMS.registerSimpleBlockItem(BALLOT_BOX);

    private ModBlocks() {}
}
