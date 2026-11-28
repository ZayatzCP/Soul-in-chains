package com.soulinchains.arcaneartifacts.silver;

import com.mojang.serialization.MapCodec;
import com.soulinchains.arcaneartifacts.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * The Tanning Vat: a cauldron of brine where rotten flesh is cured into Deadskin. Fill it with water, add rotten flesh and
 * bone meal (the bone meal draws the rot out), wait; take the deadskin out with an empty hand. LIQUID: 0 empty, 1 water,
 * 2 brine at work.
 */
public class TanningVatBlock extends BaseEntityBlock {
    public static final MapCodec<TanningVatBlock> CODEC = simpleCodec(p -> new TanningVatBlock());
    public static final IntegerProperty LIQUID = IntegerProperty.create("liquid", 0, 2);
    private static final VoxelShape SHAPE = Shapes.join(Block.box(0, 0, 0, 16, 15, 16), Block.box(2, 4, 2, 14, 15, 14), net.minecraft.world.phys.shapes.BooleanOp.ONLY_FIRST);

    public TanningVatBlock() {
        super(BlockBehaviour.Properties.of().mapColor(MapColor.STONE).requiresCorrectToolForDrops().strength(2F).sound(SoundType.METAL).noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(LIQUID, 0));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIQUID);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TanningVatBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, ModBlocks.TANNING_VAT_ENTITY.get(), (l, p, s, vat) -> vat.tick());
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof TanningVatBlockEntity vat)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide) {
            return vat.accepts(stack) ? ItemInteractionResult.SUCCESS : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        return vat.put(player, hand, stack) ? ItemInteractionResult.CONSUME : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof TanningVatBlockEntity vat && vat.ready() > 0) {
            if (!level.isClientSide) {
                vat.takeOut(player);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (level.getBlockEntity(pos) instanceof TanningVatBlockEntity vat) {
            if (!level.isClientSide) {
                net.minecraft.network.chat.Component water = net.minecraft.network.chat.Component.translatable(
                        vat.water() ? "arcane_artifacts.tanning_vat.yes" : "arcane_artifacts.tanning_vat.no");
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("arcane_artifacts.tanning_vat.status",
                        water, vat.flesh(), vat.meal(), vat.ready()), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!next.is(this) && level.getBlockEntity(pos) instanceof TanningVatBlockEntity vat) {
            vat.spill();
        }
        super.onRemove(state, level, pos, next, moved);
    }
}
