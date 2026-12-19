package cn.blockforge.generated.pocketinspect.client.mixin;

import cn.blockforge.generated.pocketinspect.ModItemGroups;
import cn.blockforge.generated.pocketinspect.ModItemGroups.Category;
import cn.blockforge.generated.pocketinspect.client.CreativeCategoryButtons;
import java.util.Collection;
import net.minecraft.client.gui.screen.ingame.AbstractInventoryScreen;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CreativeInventoryScreen.class)
abstract class CreativeCategoriesMixin extends AbstractInventoryScreen<ScreenHandler> {
    @Shadow private static ItemGroup selectedTab;

    @Unique private static Category pocketInspect$category = Category.EVIDENCE;
    @Unique private CreativeCategoryButtons[] pocketInspect$buttons;

    protected CreativeCategoriesMixin(ScreenHandler handler, PlayerInventory inventory, Text title) {
        super(handler, inventory, title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void pocketInspect$addCategories(CallbackInfo ci) {
        Category[] categories = Category.values();
        pocketInspect$buttons = new CreativeCategoryButtons[categories.length];
        for (Category category : categories) {
            CreativeCategoryButtons tab = new CreativeCategoryButtons(x, y, category,
                () -> pocketInspect$select(category), () -> pocketInspect$category == category);
            pocketInspect$buttons[category.ordinal()] = addDrawableChild(tab);
        }
        pocketInspect$updateVisibility();
    }

    @Inject(method = "setSelectedTab", at = @At("TAIL"))
    private void pocketInspect$onSelectedTab(ItemGroup group, CallbackInfo ci) {
        pocketInspect$updateVisibility();
    }

    @Unique
    private void pocketInspect$updateVisibility() {
        if (pocketInspect$buttons == null) return;
        for (CreativeCategoryButtons tab : pocketInspect$buttons) {
            tab.visible = ModItemGroups.isModGroup(selectedTab);
            if (!tab.visible && getFocused() == tab) setFocused(null);
        }
    }

    @Unique
    private void pocketInspect$select(Category category) {
        if (pocketInspect$category == category || !ModItemGroups.isModGroup(selectedTab)) return;
        pocketInspect$category = category;
        // 重用原版切页逻辑，清理拖动状态并把列表滚回顶部。
        setSelectedTab(selectedTab);
    }

    @Shadow protected abstract void setSelectedTab(ItemGroup group);

    // 只拦截 getDisplayStacks() 后的第一次 addAll，避开快捷栏和还原背包格子的分支。
    @ModifyArg(method = "setSelectedTab(Lnet/minecraft/item/ItemGroup;)V",
        slice = @Slice(from = @At(value = "INVOKE", target = "Lnet/minecraft/item/ItemGroup;getDisplayStacks()Ljava/util/Collection;")),
        at = @At(value = "INVOKE", target = "Lnet/minecraft/util/collection/DefaultedList;addAll(Ljava/util/Collection;)Z", ordinal = 0),
        index = 0, require = 1)
    private Collection<ItemStack> pocketInspect$filterTabItems(Collection<ItemStack> stacks) {
        return pocketInspect$filterItems(stacks);
    }

    @ModifyVariable(method = "refreshSelectedTab(Ljava/util/Collection;)V", at = @At("HEAD"),
        argsOnly = true, ordinal = 0, require = 1)
    private Collection<ItemStack> pocketInspect$filterRefreshedItems(Collection<ItemStack> stacks) {
        return pocketInspect$filterItems(stacks);
    }

    @Unique
    private Collection<ItemStack> pocketInspect$filterItems(Collection<ItemStack> stacks) {
        if (!ModItemGroups.isModGroup(selectedTab)) return stacks;
        // 保留父分类的完整物品表供原版搜索使用，仅过滤当前显示的格子。
        var evidenceItems = Category.EVIDENCE.items();
        return stacks.stream()
            .filter(stack -> evidenceItems.contains(stack.getItem()) == (pocketInspect$category == Category.EVIDENCE))
            .toList();
    }
}
