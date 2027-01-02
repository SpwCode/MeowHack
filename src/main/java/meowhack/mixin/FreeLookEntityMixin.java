package meowhack.mixin;

import meowhack.modules.VanillaFly;
import meowhack.modules.VanillaFlyHighway;
import meteordevelopment.meteorclient.systems.modules.Modules;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static meteordevelopment.meteorclient.MeteorClient.mc;

@Mixin(Entity.class)
public abstract class FreeLookEntityMixin {

    @Inject(method = "changeLookDirection", at = @At("HEAD"), cancellable = true)
    private void updateChangeLookDirection(double cursorDeltaX, double cursorDeltaY, CallbackInfo ci) {
        if ((Object) this != mc.player) return;

        VanillaFlyHighway vanillaFlyHighway = Modules.get().get(VanillaFlyHighway.class);
        VanillaFly vanillaFly = Modules.get().get(VanillaFly.class);

        if (vanillaFlyHighway.isActive() && vanillaFlyHighway.freeLook.get()) {
            //vanillaFly.cameraYaw += (float) (cursorDeltaX / vanillaFly.sensitivity.get().floatValue());
            vanillaFlyHighway.cameraPitch += (float) (cursorDeltaY / 8.0F);

            if (Math.abs(vanillaFlyHighway.cameraPitch) > 90.0F) vanillaFlyHighway.cameraPitch = vanillaFlyHighway.cameraPitch > 0.0F ? 90.0F : -90.0F;
            // ci.cancel();
        }

        if (vanillaFly.isActive() && vanillaFly.freeLook.get()) {
            // 1. 垂直方向：只累加到 cameraPitch，不碰玩家 pitch
            vanillaFly.cameraPitch += (float) (cursorDeltaY / 8.0F);
            if (Math.abs(vanillaFly.cameraPitch) > 90.0F)
                vanillaFly.cameraPitch = vanillaFly.cameraPitch > 0.0F ? 90.0F : -90.0F;

            // 2. 水平方向：手动帮玩家转 yaw（保持水平视角正常）
            mc.player.setYaw(mc.player.getYaw() + (float) (cursorDeltaX * 0.15));

            // 3. 取消原方法，阻止它用 cursorDeltaY 去改玩家 pitch
            ci.cancel();
        }
    }
}
