package com.lacking.ulkeler.block;

import com.lacking.ulkeler.net.ScreenSender;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Devlet istasyonu: sag tiklayinca ilgili ekran acilir (kayit, gorev, secim).
 * Tum oyuncu islemleri komutlardan buraya tasindi.
 */
public abstract class StationBlock extends HorizontalDirectionalBlock {
    protected StationBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    /** "bureau", "board" ya da "ballot". */
    protected abstract String mode();

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            ScreenSender.open(sp, mode(), null);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static final class Bureau extends StationBlock {
        public static final MapCodec<Bureau> CODEC = simpleCodec(Bureau::new);

        public Bureau(Properties p) {
            super(p);
        }

        @Override
        protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
            return CODEC;
        }

        @Override
        protected String mode() {
            return "bureau";
        }
    }

    public static final class MissionBoard extends StationBlock {
        public static final MapCodec<MissionBoard> CODEC = simpleCodec(MissionBoard::new);

        public MissionBoard(Properties p) {
            super(p);
        }

        @Override
        protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
            return CODEC;
        }

        @Override
        protected String mode() {
            return "board";
        }
    }

    public static final class BallotBox extends StationBlock {
        public static final MapCodec<BallotBox> CODEC = simpleCodec(BallotBox::new);

        public BallotBox(Properties p) {
            super(p);
        }

        @Override
        protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
            return CODEC;
        }

        @Override
        protected String mode() {
            return "ballot";
        }
    }
}
