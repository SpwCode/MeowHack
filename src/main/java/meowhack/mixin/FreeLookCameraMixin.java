package meowhack.mixin;

import meowhack.modules.VanillaFly;
import meowhack.modules.VanillaFlyHighway;
import meteordevelopment.meteorclient.mixininterface.ICamera;
import meteordevelopment.meteorclient.systems.modules.Modules;
import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

    @Mixin(Camera.class)
    abstract class FreeLookCameraMixin implements ICamera {
        @ModifyArgs(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/Camera;setRotation(FF)V"))
        private void onUpdateSetRotationArgs(Args args) {

            VanillaFlyHighway vanillaFlyHighway = Modules.get().get(VanillaFlyHighway.class);
            VanillaFly vanillaFly = Modules.get().get(VanillaFly.class);

            if (vanillaFlyHighway.isActive() && vanillaFlyHighway.freeLook.get()) {
                args.set(1, vanillaFlyHighway.cameraPitch);
            }
            if (vanillaFly.isActive() && vanillaFly.freeLook.get()) {
                args.set(1, vanillaFly.cameraPitch);
            }
        }
    }
