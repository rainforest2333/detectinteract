package cn.blockforge.generated.pocketinspect.client.mixin;

import net.minecraft.client.gui.screen.ingame.HandledScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(HandledScreen.class)
public interface HandledScreenLayoutAccessor {
    @Accessor("x") int pocketInspect$getPanelX();
    @Accessor("y") int pocketInspect$getPanelY();
    @Accessor("backgroundWidth") int pocketInspect$getPanelWidth();
    @Accessor("backgroundHeight") int pocketInspect$getPanelHeight();
}
