package cn.blockforge.generated.pocketinspect.client.mixin;

import cn.blockforge.generated.pocketinspect.client.ComputerScreen;
import net.minecraft.client.Keyboard;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Keyboard.class)
abstract class ComputerKeyboardMixin {
    @Shadow @Final private MinecraftClient client;

    // Handle rename before Minecraft's global F2 screenshot binding.
    @Inject(method = "onKey", at = @At("HEAD"), cancellable = true)
    private void pocketInspect$renameFile(long window, int key, int scanCode, int action, int mods, CallbackInfo ci) {
        if (window == client.getWindow().getHandle() && key == GLFW.GLFW_KEY_F2 && action == GLFW.GLFW_PRESS
            && mods == 0 && client.currentScreen instanceof ComputerScreen computer && computer.renameSelection()) {
            ci.cancel();
        }
    }
}
