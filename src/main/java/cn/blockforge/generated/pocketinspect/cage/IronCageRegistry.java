package cn.blockforge.generated.pocketinspect.cage;

import cn.blockforge.generated.pocketinspect.DimdMod;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.MapColor;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.Identifier;

public final class IronCageRegistry {
    private static final Identifier ID = Identifier.of(DimdMod.MOD_ID, "iron_cage");
    public static final IronCageBlock BLOCK = Registry.register(Registries.BLOCK, ID,
        new IronCageBlock(AbstractBlock.Settings.create().mapColor(MapColor.IRON_GRAY).strength(4.0F, 6.0F)
            .sounds(BlockSoundGroup.METAL).requiresTool().nonOpaque().pistonBehavior(PistonBehavior.BLOCK)));
    public static final Item ITEM = Registry.register(Registries.ITEM, ID, new BlockItem(BLOCK, new Item.Settings()));

    private IronCageRegistry() {}

    public static void register() {}
}
