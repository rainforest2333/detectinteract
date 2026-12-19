package cn.blockforge.generated.pocketinspect.safe;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

public final class PasswordSafeBlock extends BlockWithEntity {
    private static final MapCodec<PasswordSafeBlock> CODEC = createCodec(PasswordSafeBlock::new);
    private static final VoxelShape BODY = createCuboidShape(1, 0, 1, 15, 14, 15);
    private static final VoxelShape NORTH = VoxelShapes.union(BODY, createCuboidShape(2, 2, 0, 14, 12, 1));
    private static final VoxelShape SOUTH = VoxelShapes.union(BODY, createCuboidShape(2, 2, 15, 14, 12, 16));
    private static final VoxelShape WEST = VoxelShapes.union(BODY, createCuboidShape(0, 2, 2, 1, 12, 14));
    private static final VoxelShape EAST = VoxelShapes.union(BODY, createCuboidShape(15, 2, 2, 16, 12, 14));

    public PasswordSafeBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(Properties.HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<PasswordSafeBlock> getCodec() {
        return CODEC;
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(Properties.HORIZONTAL_FACING);
    }

    @Override
    public BlockState getPlacementState(ItemPlacementContext context) {
        return getDefaultState().with(Properties.HORIZONTAL_FACING, context.getHorizontalPlayerFacing().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, BlockRotation rotation) {
        return state.with(Properties.HORIZONTAL_FACING, rotation.rotate(state.get(Properties.HORIZONTAL_FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, BlockMirror mirror) {
        return rotate(state, mirror.getRotation(state.get(Properties.HORIZONTAL_FACING)));
    }

    @Override
    protected BlockRenderType getRenderType(BlockState state) {
        return BlockRenderType.MODEL;
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return switch (state.get(Properties.HORIZONTAL_FACING)) {
            case SOUTH -> SOUTH;
            case EAST -> EAST;
            case WEST -> WEST;
            default -> NORTH;
        };
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new PasswordSafeBlockEntity(pos, state);
    }

    @Override
    public void onPlaced(World world, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.onPlaced(world, pos, state, placer, stack);
        if (placer instanceof ServerPlayerEntity player && world.getBlockEntity(pos) instanceof PasswordSafeBlockEntity safe) {
            safe.claimIfUnowned(player);
            safe.openKeypad(player);
        }
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (player instanceof ServerPlayerEntity serverPlayer && !player.isSpectator()
            && world.getBlockEntity(pos) instanceof PasswordSafeBlockEntity safe) {
            if (!safe.isConfigured()) {
                safe.claimIfUnowned(serverPlayer);
                if (!safe.isOwner(player)) {
                    player.sendMessage(Text.translatable("message.pocket_inspect.safe_unconfigured"), true);
                    return ActionResult.CONSUME;
                }
            }
            safe.openKeypad(serverPlayer);
        }
        return ActionResult.success(world.isClient);
    }

    @Override
    protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
        if (!world.isClient && !state.isOf(newState.getBlock())
            && world.getBlockEntity(pos) instanceof PasswordSafeBlockEntity safe) {
            ItemScatterer.spawn(world, pos, safe.inventory());
        }
        super.onStateReplaced(state, world, pos, newState, moved);
    }
}
