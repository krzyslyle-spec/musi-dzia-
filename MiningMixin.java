package enchbot.mixin;

import enchbot.Bot;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Bez tego gra przerywa kopanie bota, gdy nie trzymasz lewego przycisku myszy
@Mixin(MinecraftClient.class)
public class MiningMixin {
    @Inject(method = "handleBlockBreaking", at = @At("HEAD"), cancellable = true)
    private void enchbot$keep(boolean breaking, CallbackInfo ci) {
        if (Bot.mining()) ci.cancel();
    }
}
