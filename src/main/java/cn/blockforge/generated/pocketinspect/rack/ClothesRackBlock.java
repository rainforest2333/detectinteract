package cn.blockforge.generated.pocketinspect.rack;

import cn.blockforge.generated.pocketinspect.mannequin.MannequinRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.IntProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Hand;
import net.minecraft.util.ItemActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;

public final class ClothesRackBlock extends BlockWithEntity {
    private static final MapCodec<ClothesRackBlock> CODEC = createCodec(ClothesRackBlock::new);
    private static final BooleanProperty START = BooleanProperty.of("start_connected");
    private static final BooleanProperty END = BooleanProperty.of("end_connected");
    private static final BooleanProperty TALL = BooleanProperty.of("tall");
    private static final int ALL_SLOTS = (1 << ClothesRackBlockEntity.CAPACITY) - 1;
    private static final IntProperty CUFF_SLOTS = IntProperty.of("cuff_slots", 0, ALL_SLOTS);
    private static final VoxelShape[] RAIL_SHAPES = new VoxelShape[8];
    private static final VoxelShape[] BASE_SHAPES = new VoxelShape[8];
    private static final VoxelShape[][] CUFF_SHAPES = new VoxelShape[2][ALL_SLOTS + 1];
    private static final double FIRST_SLOT = 4.3;
    private static final double SLOT_SPACING = 3.7;

    static {
        for (int orientation = 0; orientation < 2; orientation++) {
            boolean turn = orientation == 1;
            for (int endpoints = 0; endpoints < 4; endpoints++) {
                boolean start = (endpoints & 1) != 0;
                boolean end = (endpoints & 2) != 0;
                VoxelShape rail = box(turn, start ? 0 : 1.5, 14.35, 7.44,
                    end ? 16 : 14.5, 15.47, 8.56);
                VoxelShape base = VoxelShapes.empty();
                if (!start) {
                    rail = VoxelShapes.union(rail, post(turn, 1.5, 0, 15.65));
                    base = VoxelShapes.union(base, foot(turn, 1.5), post(turn, 1.5, .8, 16));
                }
                if (!end) {
                    rail = VoxelShapes.union(rail, post(turn, 14.5, 0, 15.65));
                    base = VoxelShapes.union(base, foot(turn, 14.5), post(turn, 14.5, .8, 16));
                }
                RAIL_SHAPES[orientation * 4 + endpoints] = rail;
                BASE_SHAPES[orientation * 4 + endpoints] = base;
            }
            for (int mask = 0; mask <= ALL_SLOTS; mask++) {
                VoxelShape shape = VoxelShapes.empty();
                for (int slot = 0; slot < ClothesRackBlockEntity.CAPACITY; slot++) {
                    if ((mask & (1 << slot)) == 0) continue;
                    double x = FIRST_SLOT + slot * SLOT_SPACING;
                    shape = VoxelShapes.union(shape, box(turn, x - .44, 5.5, 6.08, x + .44, 15.99, 9.92));
                }
                CUFF_SHAPES[orientation][mask] = shape;
            }
        }
    }

    ClothesRackBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(Properties.HORIZONTAL_AXIS, Direction.Axis.X)
            .with(Properties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER).with(TALL, false)
            .with(START, false).with(END, false).with(CUFF_SLOTS, 0));
    }

    @Override protected MapCodec<ClothesRackBlock> getCodec() { return CODEC; }
    @Override protected BlockRenderType getRenderType(BlockState state) { return BlockRenderType.MODEL; }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(Properties.HORIZONTAL_AXIS, Properties.DOUBLE_BLOCK_HALF, TALL, START, END, CUFF_SLOTS);
    }

    @Override
    public BlockState getPlacementState(ItemPlacementContext context) {
        World world = context.getWorld();
        BlockPos pos = context.getBlockPos();
        BlockPos top = pos.up();
        PlayerEntity player = context.getPlayer();
        if (!canExtend(world, top) || (player != null && !world.canPlayerModifyAt(player, top))) return null;

        Direction.Axis axis = context.getHorizontalPlayerFacing().rotateYClockwise().getAxis();
        Direction side = context.getSide();
        BlockState clicked = world.getBlockState(pos.offset(side.getOpposite()));
        if (side.getAxis().isHorizontal() && clicked.isOf(this) && !isUpper(clicked)
                && clicked.get(Properties.HORIZONTAL_AXIS) == side.getAxis()) {
            axis = side.getAxis();
        } else if (!hasAlignedNeighbor(world, pos, axis)) {
            Direction.Axis alternate = axis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
            if (hasAlignedNeighbor(world, pos, alternate)) axis = alternate;
        }
        BlockState base = getDefaultState().with(Properties.HORIZONTAL_AXIS, axis).with(TALL, true);
        BlockState upper = align(base.with(Properties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER), world, top);
        if (!world.canPlace(upper, top, ShapeContext.absent())) return null;
        return align(base, world, pos);
    }

    @Override
    public void onPlaced(World world, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (!world.isClient) extend(world, pos, state);
    }

    private static boolean canExtend(World world, BlockPos upperPos) {
        return world.isInBuildLimit(upperPos) && world.isAir(upperPos);
    }

    private boolean extend(World world, BlockPos pos, BlockState state) {
        BlockPos top = pos.up();
        if (!canExtend(world, top)) return false;
        BlockState upper = align(state.with(TALL, true).with(Properties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER), world, top);
        if (!world.canPlace(upper, top, ShapeContext.absent())) return false;
        return world.setBlockState(top, upper, Block.NOTIFY_ALL);
    }

    private boolean hasAlignedNeighbor(BlockView world, BlockPos pos, Direction.Axis axis) {
        BlockState base = getDefaultState().with(Properties.HORIZONTAL_AXIS, axis).with(TALL, true);
        if (align(base, world, pos) != base) return true;
        BlockState upper = base.with(Properties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER);
        return align(upper, world, pos.up()) != upper;
    }

    private BlockState align(BlockState state, BlockView world, BlockPos pos) {
        Direction start = startDirection(state.get(Properties.HORIZONTAL_AXIS));
        return state.with(START, connects(state, world.getBlockState(pos.offset(start))))
            .with(END, connects(state, world.getBlockState(pos.offset(start.getOpposite()))));
    }

    private boolean connects(BlockState state, BlockState neighbor) {
        return neighbor.isOf(this) && isUpper(neighbor) == isUpper(state) && neighbor.get(TALL) == state.get(TALL)
            && neighbor.get(Properties.HORIZONTAL_AXIS) == state.get(Properties.HORIZONTAL_AXIS);
    }

    private static Direction startDirection(Direction.Axis axis) {
        return axis == Direction.Axis.X ? Direction.WEST : Direction.NORTH;
    }

    private static boolean isUpper(BlockState state) {
        return state.get(Properties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER;
    }

    private static boolean isRail(BlockState state) {
        return isUpper(state) || !state.get(TALL);
    }

    @Override
    protected BlockState getStateForNeighborUpdate(BlockState state, Direction direction, BlockState neighbor,
            WorldAccess world, BlockPos pos, BlockPos neighborPos) {
        Direction.Axis axis = state.get(Properties.HORIZONTAL_AXIS);
        if (direction.getAxis() != axis) return state;
        return state.with(direction == startDirection(axis) ? START : END, connects(state, neighbor));
    }

    @Override
    protected BlockState rotate(BlockState state, BlockRotation rotation) {
        return transform(state, rotation.rotate(startDirection(state.get(Properties.HORIZONTAL_AXIS))));
    }

    @Override
    protected BlockState mirror(BlockState state, BlockMirror mirror) {
        return transform(state, mirror.apply(startDirection(state.get(Properties.HORIZONTAL_AXIS))));
    }

    private static BlockState transform(BlockState state, Direction rotatedStart) {
        Direction.Axis axis = rotatedStart.getAxis();
        BlockState oriented = state.with(Properties.HORIZONTAL_AXIS, axis);
        return rotatedStart == startDirection(axis) ? oriented : oriented.with(START, state.get(END)).with(END, state.get(START));
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        VoxelShape rack = rackShape(state);
        if (!isRail(state)) return rack;
        if (!state.get(TALL)) rack = addFeet(state, rack);
        return VoxelShapes.union(rack, CUFF_SHAPES[orientation(state)][state.get(CUFF_SLOTS)]);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        VoxelShape rack = rackShape(state);
        return state.get(TALL) ? rack : addFeet(state, rack);
    }

    private static int orientation(BlockState state) {
        return state.get(Properties.HORIZONTAL_AXIS) == Direction.Axis.Z ? 1 : 0;
    }

    private static VoxelShape rackShape(BlockState state) {
        int index = orientation(state) * 4;
        if (state.get(START)) index |= 1;
        if (state.get(END)) index |= 2;
        return (isRail(state) ? RAIL_SHAPES : BASE_SHAPES)[index];
    }

    private static VoxelShape addFeet(BlockState state, VoxelShape shape) {
        boolean turn = orientation(state) == 1;
        if (!state.get(START)) shape = VoxelShapes.union(shape, foot(turn, 1.5));
        if (!state.get(END)) shape = VoxelShapes.union(shape, foot(turn, 14.5));
        return shape;
    }

    private static VoxelShape foot(boolean turn, double x) {
        return box(turn, x - .7, 0, .35, x + .7, 1.1, 15.65);
    }

    private static VoxelShape post(boolean turn, double x, double fromY, double toY) {
        return box(turn, x - .65, fromY, 7.35, x + .65, toY, 8.65);
    }

    private static VoxelShape box(boolean turn, double x0, double y0, double z0, double x1, double y1, double z1) {
        return turn ? createCuboidShape(16 - z1, y0, x0, 16 - z0, y1, x1) : createCuboidShape(x0, y0, z0, x1, y1, z1);
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return isUpper(state) ? null : new ClothesRackBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
        return world.isClient || isUpper(state) ? null : validateTicker(type, ClothesRackRegistry.BLOCK_ENTITY, this::tickRack);
    }

    private void tickRack(World world, BlockPos pos, BlockState state, ClothesRackBlockEntity rack) {
        if (!state.get(TALL) && (world.getTime() + pos.asLong()) % 20 == 0 && extend(world, pos, state)) {
            state = align(state.with(TALL, true), world, pos);
            world.setBlockState(pos, state, Block.NOTIFY_ALL);
        }
        syncSlots(world, pos, state, rack.occupiedSlots());
    }

    private void syncSlots(World world, BlockPos basePos, BlockState base, int slots) {
        if (base.get(CUFF_SLOTS) != slots) {
            world.setBlockState(basePos, base.with(CUFF_SLOTS, slots), Block.NOTIFY_LISTENERS);
        }
        if (base.get(TALL)) {
            BlockPos top = basePos.up();
            BlockState upper = world.getBlockState(top);
            if (upper.isOf(this) && isUpper(upper) && upper.get(CUFF_SLOTS) != slots) {
                world.setBlockState(top, upper.with(CUFF_SLOTS, slots), Block.NOTIFY_LISTENERS);
            }
        }
    }

    @Override
    protected ItemActionResult onUseWithItem(ItemStack held, BlockState state, World world, BlockPos pos,
            PlayerEntity player, Hand hand, BlockHitResult hit) {
        boolean adding = held.isOf(MannequinRegistry.HANDCUFFS);
        boolean taking = held.isEmpty() && player.getStackInHand(hand == Hand.MAIN_HAND ? Hand.OFF_HAND : Hand.MAIN_HAND).isEmpty();
        BlockPos basePos = isUpper(state) ? pos.down() : pos;
        if ((!taking && !adding) || player.isSpectator() || !world.canPlayerModifyAt(player, basePos)
                || !world.canPlayerModifyAt(player, pos)) {
            return ItemActionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        BlockState base = world.getBlockState(basePos);
        if (!base.isOf(this) || isUpper(base)) return ItemActionResult.SKIP_DEFAULT_BLOCK_INTERACTION;

        ClothesRackBlockEntity rack = world.getBlockEntity(basePos) instanceof ClothesRackBlockEntity entity ? entity : null;
        int occupied = !world.isClient && rack != null ? rack.occupiedSlots() : state.get(CUFF_SLOTS);
        int available = adding ? ALL_SLOTS ^ occupied : occupied;
        if (available == 0) return adding ? ItemActionResult.CONSUME : ItemActionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if (!world.isClient && rack != null) {
            double along = orientation(state) == 1 ? hit.getPos().z - pos.getZ() : hit.getPos().x - pos.getX();
            int slot = closestSlot(available, along * 16);
            boolean creative = player.isCreative();
            if (adding) {
                rack.hang(slot, creative ? held.copyWithCount(1) : held.split(1));
            } else {
                ItemStack removed = rack.take(slot);
                if (!creative) player.setStackInHand(hand, removed);
            }
            syncSlots(world, basePos, base, rack.occupiedSlots());
            world.playSound(null, pos, SoundEvents.BLOCK_CHAIN_HIT, SoundCategory.BLOCKS, .65F, taking ? 1.05F : .9F);
        }
        return ItemActionResult.success(world.isClient);
    }

    private static int closestSlot(int available, double along) {
        int closest = Integer.numberOfTrailingZeros(available);
        double bestDistance = Math.abs(along - (FIRST_SLOT + closest * SLOT_SPACING));
        for (int slot = closest + 1; slot < ClothesRackBlockEntity.CAPACITY; slot++) {
            if ((available & (1 << slot)) == 0) continue;
            double distance = Math.abs(along - (FIRST_SLOT + slot * SLOT_SPACING));
            if (distance < bestDistance) {
                closest = slot;
                bestDistance = distance;
            }
        }
        return closest;
    }

    @Override
    protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
        if (!newState.isOf(this) && !world.isClient) {
            if (!isUpper(state) && world.getBlockEntity(pos) instanceof ClothesRackBlockEntity rack) {
                for (int slot = 0; slot < ClothesRackBlockEntity.CAPACITY; slot++) {
                    ItemStack stack = rack.take(slot);
                    if (!stack.isEmpty()) Block.dropStack(world, pos, stack);
                }
            }
            if (state.get(TALL)) {
                BlockPos otherPos = isUpper(state) ? pos.down() : pos.up();
                BlockState other = world.getBlockState(otherPos);
                if (other.isOf(this) && other.get(TALL) && isUpper(state) != isUpper(other)) {
                    world.removeBlock(otherPos, false);
                }
            }
        }
        super.onStateReplaced(state, world, pos, newState, moved);
    }
}
