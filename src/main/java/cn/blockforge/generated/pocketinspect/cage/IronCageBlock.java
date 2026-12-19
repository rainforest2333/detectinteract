package cn.blockforge.generated.pocketinspect.cage;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.Properties;
import net.minecraft.util.ActionResult;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.function.BooleanBiFunction;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

public final class IronCageBlock extends Block {
    public static final MapCodec<IronCageBlock> CODEC = createCodec(IronCageBlock::new);
    private static final VoxelShape[][][] CAGE_SHAPES = new VoxelShape[4][2][2];
    private static final VoxelShape[][][] DOOR_SHAPES = new VoxelShape[4][2][2];

    static {
        for (int turns = 0; turns < 4; turns++) {
            VoxelShape walls = VoxelShapes.union(
                box(turns, .35, 0, 1.95, 1.95, 16, 15.65),
                box(turns, 14.05, 0, 1.95, 15.65, 16, 15.65),
                box(turns, 1.95, 0, 14.05, 14.05, 16, 15.65),
                box(turns, .35, 0, .35, 1.95, 16, 1.95),
                box(turns, 14.05, 0, .35, 15.65, 16, 1.95));
            VoxelShape floor = box(turns, .35, 0, .35, 15.65, 1.3, 15.65);
            VoxelShape roof = box(turns, .35, 15.2, .35, 15.65, 16, 15.65);
            for (int open = 0; open < 2; open++) {
                boolean swung = open != 0;
                VoxelShape lowerDoor = doorBox(turns, swung, 1.95, 1.3, 14.05, 16, 1.95);
                // The 7.5 × 7.5 opening stays clear in both positions of the upper door.
                VoxelShape upperDoor = VoxelShapes.union(
                    doorBox(turns, swung, 1.95, 0, 14.05, 5.1, 1.95),
                    doorBox(turns, swung, 1.95, 12.6, 14.05, 15.2, 1.95),
                    doorBox(turns, swung, 1.95, 5.1, 4.25, 12.6, 1.95),
                    doorBox(turns, swung, 11.75, 5.1, 14.05, 12.6, 1.95));
                DOOR_SHAPES[turns][0][open] = lowerDoor;
                DOOR_SHAPES[turns][1][open] = upperDoor;
                CAGE_SHAPES[turns][0][open] = VoxelShapes.union(walls, floor, lowerDoor);
                CAGE_SHAPES[turns][1][open] = VoxelShapes.union(walls, roof, upperDoor);
            }
        }
    }

    IronCageBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(Properties.HORIZONTAL_FACING, Direction.NORTH)
            .with(Properties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER).with(Properties.OPEN, false));
    }

    @Override
    protected MapCodec<IronCageBlock> getCodec() {
        return CODEC;
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(Properties.HORIZONTAL_FACING, Properties.DOUBLE_BLOCK_HALF, Properties.OPEN);
    }

    @Override
    public BlockState getPlacementState(ItemPlacementContext context) {
        World world = context.getWorld();
        BlockPos top = context.getBlockPos().up();
        PlayerEntity player = context.getPlayer();
        if (!world.isInBuildLimit(top) || !world.getBlockState(top).isAir()
                || (player != null && !world.canPlayerModifyAt(player, top))) {
            return null;
        }
        BlockState lower = getDefaultState().with(Properties.HORIZONTAL_FACING, context.getHorizontalPlayerFacing().getOpposite());
        BlockState upper = lower.with(Properties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER);
        return world.canPlace(upper, top, ShapeContext.absent()) ? lower : null;
    }

    @Override
    public void onPlaced(World world, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (!world.isClient) {
            world.setBlockState(pos.up(), state.with(Properties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER), Block.NOTIFY_ALL);
        }
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        BlockPos bottom = isUpper(state) ? pos.down() : pos;
        BlockPos top = bottom.up();
        if (player.isSpectator() || !world.canPlayerModifyAt(player, bottom) || !world.canPlayerModifyAt(player, top)) {
            return ActionResult.PASS;
        }
        BlockState lower = world.getBlockState(bottom);
        BlockState upper = world.getBlockState(top);
        if (!lower.isOf(this) || isUpper(lower) || !isOtherHalf(lower, upper)) return ActionResult.PASS;
        if (world.isClient) return ActionResult.SUCCESS;

        boolean open = !lower.get(Properties.OPEN);
        int turns = turns(lower);
        VoxelShape[] lowerDoor = DOOR_SHAPES[turns][0];
        VoxelShape[] upperDoor = DOOR_SHAPES[turns][1];
        if (!isDoorClear(world, bottom, lowerDoor[open ? 1 : 0], lowerDoor[open ? 0 : 1])
                || !isDoorClear(world, top, upperDoor[open ? 1 : 0], upperDoor[open ? 0 : 1])) {
            return ActionResult.CONSUME;
        }
        world.setBlockState(bottom, lower.with(Properties.OPEN, open), Block.NOTIFY_ALL);
        world.setBlockState(top, upper.with(Properties.OPEN, open), Block.NOTIFY_ALL);
        world.playSound(null, bottom, open ? SoundEvents.BLOCK_IRON_DOOR_OPEN : SoundEvents.BLOCK_IRON_DOOR_CLOSE,
            SoundCategory.BLOCKS, .75F, 1.0F);
        return ActionResult.CONSUME;
    }

    private static boolean isDoorClear(World world, BlockPos pos, VoxelShape next, VoxelShape previous) {
        VoxelShape added = VoxelShapes.combineAndSimplify(next, previous, BooleanBiFunction.ONLY_FIRST);
        return world.doesNotIntersectEntities(null, added.offset(pos.getX(), pos.getY(), pos.getZ()));
    }

    @Override
    protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
        if (!world.isClient && !newState.isOf(this)) {
            BlockPos otherPos = isUpper(state) ? pos.down() : pos.up();
            if (isOtherHalf(state, world.getBlockState(otherPos))) world.removeBlock(otherPos, false);
        }
        super.onStateReplaced(state, world, pos, newState, moved);
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return CAGE_SHAPES[turns(state)][isUpper(state) ? 1 : 0][state.get(Properties.OPEN) ? 1 : 0];
    }

    @Override
    protected BlockState rotate(BlockState state, BlockRotation rotation) {
        return state.with(Properties.HORIZONTAL_FACING, rotation.rotate(state.get(Properties.HORIZONTAL_FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, BlockMirror mirror) {
        return state.with(Properties.HORIZONTAL_FACING, mirror.apply(state.get(Properties.HORIZONTAL_FACING)));
    }

    private boolean isOtherHalf(BlockState state, BlockState other) {
        return other.isOf(this) && isUpper(state) != isUpper(other)
            && state.get(Properties.HORIZONTAL_FACING) == other.get(Properties.HORIZONTAL_FACING);
    }

    private static boolean isUpper(BlockState state) {
        return state.get(Properties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER;
    }

    private static int turns(BlockState state) {
        return switch (state.get(Properties.HORIZONTAL_FACING)) {
            case EAST -> 1;
            case SOUTH -> 2;
            case WEST -> 3;
            default -> 0;
        };
    }

    private static VoxelShape doorBox(int turns, boolean open, double x0, double y0, double x1, double y1, double depth) {
        // Rotate the north-facing leaf inward by 90 degrees around (2.65, 1.15) on X/Z.
        return open ? box(turns, 3.8 - depth, y0, x0 - 1.5, 3.45, y1, x1 - 1.5)
            : box(turns, x0, y0, .35, x1, y1, depth);
    }

    private static VoxelShape box(int turns, double x0, double y0, double z0, double x1, double y1, double z1) {
        return switch (turns) {
            case 1 -> createCuboidShape(16 - z1, y0, x0, 16 - z0, y1, x1);
            case 2 -> createCuboidShape(16 - x1, y0, 16 - z1, 16 - x0, y1, 16 - z0);
            case 3 -> createCuboidShape(z0, y0, 16 - x1, z1, y1, 16 - x0);
            default -> createCuboidShape(x0, y0, z0, x1, y1, z1);
        };
    }
}
