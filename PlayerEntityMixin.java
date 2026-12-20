package de.superhero.mixin;

import de.superhero.HeroManager;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * PlayerEntity.tick() setzt noClip am Anfang auf "isSpectator()". Direkt vor dem
 * Bewegen (super.tick()) setzen wir es wieder auf true, wenn der Spieler phast.
 */
@Mixin(PlayerEntity.class)
public abstract class PlayerEntityMixin {
    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/LivingEntity;tick()V"))
    private void superhero$phase(CallbackInfo ci) {
        PlayerEntity self = (PlayerEntity) (Object) this;
        if (HeroManager.PHASING.contains(self.getUuid())) {
            self.noClip = true;
        }
    }
}
