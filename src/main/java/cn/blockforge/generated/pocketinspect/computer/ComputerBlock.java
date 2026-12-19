package cn.blockforge.generated.pocketinspect.computer;

import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.loot.context.LootContextParameterSet;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.Properties;
import net.minecraft.util.ActionResult;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

public final class ComputerBlock extends BlockWithEntity {
    private static final MapCodec<ComputerBlock> PORTABLE_CODEC = createCodec(settings -> new ComputerBlock(settings, true));
    private static final MapCodec<ComputerBlock> DESKTOP_CODEC = createCodec(settings -> new ComputerBlock(settings, false));
    private static final VoxelShape LAPTOP_SHAPE = createCuboidShape(1, 0, 2, 15, 10, 14);
    private static final VoxelShape LAPTOP_SIDE = createCuboidShape(2, 0, 1, 14, 10, 15);
    private static final VoxelShape DESKTOP_SHAPE = createCuboidShape(0, 0, 1, 16, 14, 15);
    private static final VoxelShape DESKTOP_SIDE = createCuboidShape(1, 0, 0, 15, 14, 16);
    private final boolean portable;

    ComputerBlock(Settings settings, boolean portable) {
        super(settings);
        this.portable = portable;
        setDefaultState(getStateManager().getDefaultState().with(Properties.HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override protected MapCodec<ComputerBlock> getCodec() { return portable ? PORTABLE_CODEC : DESKTOP_CODEC; }
    @Override protected BlockRenderType getRenderType(BlockState state) { return BlockRenderType.MODEL; }
    @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(Properties.HORIZONTAL_FACING); }
    @Override public BlockState getPlacementState(ItemPlacementContext context) {
        return getDefaultState().with(Properties.HORIZONTAL_FACING, context.getHorizontalPlayerFacing().getOpposite());
    }
    @Override protected BlockState rotate(BlockState state, BlockRotation rotation) {
        return state.with(Properties.HORIZONTAL_FACING, rotation.rotate(state.get(Properties.HORIZONTAL_FACING)));
    }
    @Override protected BlockState mirror(BlockState state, BlockMirror mirror) {
        return rotate(state, mirror.getRotation(state.get(Properties.HORIZONTAL_FACING)));
    }
    @Override protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        boolean side = state.get(Properties.HORIZONTAL_FACING).getAxis() == Direction.Axis.X;
        return portable ? (side ? LAPTOP_SIDE : LAPTOP_SHAPE) : (side ? DESKTOP_SIDE : DESKTOP_SHAPE);
    }
    @Override public BlockEntity createBlockEntity(BlockPos pos, BlockState state) { return new ComputerBlockEntity(pos, state); }

    @Override protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (player instanceof ServerPlayerEntity serverPlayer && !player.isSpectator()
            && world.getBlockEntity(pos) instanceof ComputerBlockEntity computer) {
            ComputerRegistry.open(serverPlayer, computer);
        }
        return ActionResult.success(world.isClient);
    }

    @Override public void onPlaced(World world, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.onPlaced(world, pos, state, placer, stack);
        if (!world.isClient && portable && world.getBlockEntity(pos) instanceof ComputerBlockEntity computer) {
            NbtComponent data = stack.get(DataComponentTypes.CUSTOM_DATA);
            if (data != null && data.contains(ComputerBlockEntity.DRIVE_DATA)) {
                computer.loadDrive(data.copyNbt().getCompound(ComputerBlockEntity.DRIVE_DATA));
                computer.markDirty();
            }
        }
    }

    @Override public BlockState onBreak(World world, BlockPos pos, BlockState state, PlayerEntity player) {
        if (!world.isClient && portable && player.isCreative() && world.getGameRules().getBoolean(net.minecraft.world.GameRules.DO_TILE_DROPS)
            && world.getBlockEntity(pos) instanceof ComputerBlockEntity computer && (computer.hasPin() || !computer.entries().isEmpty())) {
            Block.dropStack(world, pos, portableStack(computer));
        }
        return super.onBreak(world, pos, state, player);
    }

    private ItemStack portableStack(ComputerBlockEntity computer) {
        ItemStack stack = new ItemStack(asItem());
        NbtCompound itemData = new NbtCompound();
        itemData.put(ComputerBlockEntity.DRIVE_DATA, computer.saveDrive());
        stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(itemData));
        return stack;
    }

    @Override protected List<ItemStack> getDroppedStacks(BlockState state, LootContextParameterSet.Builder builder) {
        if (portable && builder.getOptional(LootContextParameters.BLOCK_ENTITY) instanceof ComputerBlockEntity computer) {
            return List.of(portableStack(computer));
        }
        return super.getDroppedStacks(state, builder);
    }
}
