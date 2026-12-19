package cn.blockforge.generated.pocketinspect.tray;

import cn.blockforge.generated.pocketinspect.DimdMod;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

import java.util.List;

public final class ServingTray extends Item {
    public static final int CAPACITY = 6;
    public static final Item GOLD_BAR = Registry.register(Registries.ITEM,
        Identifier.of(DimdMod.MOD_ID, "gold_bar"), new Item(new Settings()));
    public static final ServingTray ITEM = Registry.register(Registries.ITEM,
        Identifier.of(DimdMod.MOD_ID, "serving_tray"), new ServingTray());

    private ServingTray() {
        super(new Settings().maxCount(1));
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(TrayPlacement.Take.ID, TrayPlacement.Take.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(TrayPlacement.Take.ID, (payload, context) -> {
            ServerPlayerEntity taker = context.player();
            Vec3d hit = new Vec3d(payload.x(), payload.y(), payload.z());
            if (!Double.isFinite(hit.x) || !Double.isFinite(hit.y) || !Double.isFinite(hit.z)) return;
            if (taker.getServerWorld().getEntityById(payload.entityId()) instanceof ServerPlayerEntity holder
                && taker.getWorld().getWorldBorder().contains(holder.getBlockPos()) && canTakeAt(taker, holder, hit)) {
                take(taker, holder);
            }
        });
    }

    public static boolean isCarrying(LivingEntity entity) {
        return entity instanceof PlayerEntity && entity.isAlive() && !entity.isSpectator()
            && !entity.isSleeping() && !entity.isInSwimmingPose() && !entity.isFallFlying()
            && !entity.isUsingRiptide() && entity.getMainHandStack().isOf(ITEM);
    }

    public static int count(ItemStack tray) {
        if (!tray.isOf(ITEM)) return 0;
        return (int) tray.getOrDefault(DataComponentTypes.CONTAINER, ContainerComponent.DEFAULT)
            .streamNonEmpty().limit(CAPACITY).filter(stack -> stack.isOf(GOLD_BAR)).count();
    }

    private static DefaultedList<ItemStack> contents(ItemStack tray) {
        DefaultedList<ItemStack> slots = DefaultedList.ofSize(CAPACITY, ItemStack.EMPTY);
        var bars = tray.getOrDefault(DataComponentTypes.CONTAINER, ContainerComponent.DEFAULT)
            .streamNonEmpty().limit(CAPACITY).filter(stack -> stack.isOf(GOLD_BAR)).iterator();
        for (int i = 0; i < CAPACITY && bars.hasNext(); i++) slots.set(i, bars.next().copyWithCount(1));
        return slots;
    }

    private static void save(PlayerEntity holder, ItemStack tray, DefaultedList<ItemStack> slots) {
        if (slots.getFirst().isEmpty()) tray.remove(DataComponentTypes.CONTAINER);
        else tray.set(DataComponentTypes.CONTAINER, ContainerComponent.fromStacks(slots));
        holder.getInventory().markDirty();
    }

    private static ActionResult load(World world, PlayerEntity user, Hand hand) {
        if (hand != Hand.MAIN_HAND || !isCarrying(user)) return ActionResult.PASS;
        ItemStack gold = user.getOffHandStack();
        if (!gold.isOf(GOLD_BAR)) return ActionResult.PASS;
        if (!world.isClient()) {
            ItemStack tray = user.getMainHandStack();
            var slots = contents(tray);
            int slot = slots.indexOf(ItemStack.EMPTY);
            if (slot < 0) {
                user.sendMessage(Text.translatable("message.pocket_inspect.tray_full"), true);
            } else {
                slots.set(slot, gold.copyWithCount(1));
                if (!user.isCreative()) gold.decrement(1);
                save(user, tray, slots);
                world.playSound(null, user.getBlockPos(), SoundEvents.ITEM_ARMOR_EQUIP_GOLD.value(),
                    SoundCategory.PLAYERS, 0.45f, 1.45f);
            }
        }
        return ActionResult.CONSUME;
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        return new TypedActionResult<>(load(world, user, hand), user.getStackInHand(hand));
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext context) {
        PlayerEntity user = context.getPlayer();
        return user == null ? ActionResult.PASS : load(context.getWorld(), user, context.getHand());
    }

    public static void take(ServerPlayerEntity taker, ServerPlayerEntity holder) {
        ItemStack tray = holder.getMainHandStack();
        var slots = contents(tray);
        for (int i = CAPACITY - 1; i >= 0; i--) {
            ItemStack bar = slots.get(i);
            if (bar.isEmpty()) continue;
            var inventory = taker.getInventory();
            int slot = inventory.getOccupiedSlotWithRoomForStack(bar);
            if (slot < 0) slot = inventory.getEmptySlot();
            if (slot < 0 || !inventory.insertStack(slot, bar.copy())) {
                taker.sendMessage(Text.translatable("message.pocket_inspect.tray_inventory_full"), true);
                return;
            }
            slots.set(i, ItemStack.EMPTY);
            save(holder, tray, slots);
            taker.getWorld().playSound(null, holder.getBlockPos(), SoundEvents.ENTITY_ITEM_PICKUP,
                SoundCategory.PLAYERS, 0.4f, 1.2f);
            return;
        }
        taker.sendMessage(Text.translatable("message.pocket_inspect.tray_empty"), true);
    }

    public static boolean canTakeAt(ServerPlayerEntity taker, ServerPlayerEntity holder, Vec3d hit) {
        if (taker == holder || !taker.isAlive() || taker.isSpectator() || taker.isSneaking()
            || !isCarrying(holder)) return false;
        double scale = holder.getScale();
        Vec3d offset = hit.subtract(holder.getPos());
        double height = holder.isInSneakingPose() ? TrayPlacement.SNEAK_HEIGHT : TrayPlacement.STAND_HEIGHT;
        if (Math.abs(offset.y - height * scale) > 0.25 * scale
            || offset.horizontalLengthSquared() > 0.92 * 0.92 * scale * scale) return false;
        Vec3d eye = taker.getEyePos();
        double reach = taker.getEntityInteractionRange() + 0.15;
        if (eye.squaredDistanceTo(hit) > reach * reach) return false;
        return taker.getWorld().raycast(new RaycastContext(eye, hit, RaycastContext.ShapeType.OUTLINE,
            RaycastContext.FluidHandling.NONE, taker)).getType() == HitResult.Type.MISS;
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("item.pocket_inspect.serving_tray.count", count(stack), CAPACITY));
    }
}
