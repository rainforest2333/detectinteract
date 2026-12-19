package cn.blockforge.generated.pocketinspect.rack;

import cn.blockforge.generated.pocketinspect.DimdMod;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.MapColor;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.Identifier;

public final class ClothesRackRegistry {
    private static final Identifier ID = Identifier.of(DimdMod.MOD_ID, "clothes_rack");

    public static final ClothesRackBlock BLOCK = Registry.register(Registries.BLOCK, ID,
        new ClothesRackBlock(AbstractBlock.Settings.create().mapColor(MapColor.IRON_GRAY)
            .strength(2.0F, 4.0F).sounds(BlockSoundGroup.METAL).nonOpaque().pistonBehavior(PistonBehavior.BLOCK)));
    public static final Item ITEM = Registry.register(Registries.ITEM, ID, new BlockItem(BLOCK, new Item.Settings()));
    static final BlockEntityType<ClothesRackBlockEntity> BLOCK_ENTITY = Registry.register(Registries.BLOCK_ENTITY_TYPE, ID,
        FabricBlockEntityTypeBuilder.create(ClothesRackBlockEntity::new, BLOCK).build());

    private ClothesRackRegistry() {}

    public static void register() {}
}
