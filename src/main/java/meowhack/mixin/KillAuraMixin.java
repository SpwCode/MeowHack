package meowhack.mixin;


import meteordevelopment.meteorclient.systems.modules.combat.KillAura;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(KillAura.class)
public class KillAuraMixin {

    @ModifyExpressionValue(
        method = "entityCheck",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/entity/player/PlayerEntity;isCreative()Z"  // Player → PlayerEntity
        )
    )
    private boolean modifyIsCreative(boolean original) {
        return false;
    }
}
