package cn.blockforge.generated.pocketinspect;

import cn.blockforge.generated.pocketinspect.cage.IronCageRegistry;
import cn.blockforge.generated.pocketinspect.computer.ComputerRegistry;
import cn.blockforge.generated.pocketinspect.mannequin.MannequinRegistry;
import cn.blockforge.generated.pocketinspect.rack.ClothesRackRegistry;
import cn.blockforge.generated.pocketinspect.recorder.VoiceRecorder;
import cn.blockforge.generated.pocketinspect.safe.SafeRegistry;
import cn.blockforge.generated.pocketinspect.tray.ServingTray;
import java.util.List;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public final class ModItemGroups {
    private static ItemGroup group;

    private ModItemGroups() {}

    public static void register() {
        group = Registry.register(Registries.ITEM_GROUP, Identifier.of(DimdMod.MOD_ID, "evidence"),
            FabricItemGroup.builder()
                .displayName(Text.translatable("itemGroup.pocket_inspect"))
                .icon(() -> new ItemStack(SafeRegistry.ITEM))
                .entries((context, entries) -> {
                    for (Category category : Category.values()) {
                        for (Item item : category.items()) {
                            entries.add(item);
                        }
                    }
                }).build());
    }

    public static boolean isModGroup(ItemGroup candidate) {
        return group != null && group == candidate;
    }

    public enum Category {
        EVIDENCE("evidence", () -> ComputerRegistry.LAPTOP_ITEM,
            () -> List.of(SafeRegistry.ITEM, ComputerRegistry.LAPTOP_ITEM,
                ComputerRegistry.DESKTOP_ITEM, VoiceRecorder.ITEM)),
        VOTING("voting", () -> ServingTray.GOLD_BAR,
            () -> List.of(MannequinRegistry.ITEM, MannequinRegistry.HANDCUFFS,
                ClothesRackRegistry.ITEM, IronCageRegistry.ITEM, ServingTray.GOLD_BAR, ServingTray.ITEM));

        private final String name;
        private final Supplier<Item> icon;
        private final Supplier<List<Item>> items;

        Category(String name, Supplier<Item> icon, Supplier<List<Item>> items) {
            this.name = name;
            this.icon = icon;
            this.items = items;
        }

        public Text displayName() {
            return Text.translatable("itemGroup.pocket_inspect." + name);
        }

        public ItemStack icon() {
            return new ItemStack(icon.get());
        }

        public List<Item> items() {
            return items.get();
        }
    }
}
