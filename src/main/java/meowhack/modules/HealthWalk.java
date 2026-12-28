package meowhack.modules;

import meowhack.AddonTemplate;

import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;

public class HealthWalk extends Module {
    public HealthWalk() {
        super(AddonTemplate.CATEGORY, "health-walk", "Walks forward/backward based on health.");
    }

    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Double> healthThreshold = sgGeneral.add(new DoubleSetting.Builder()
        .name("health-threshold")
        .description("The health level to switch direction at.")
        .defaultValue(10)
        .range(1, 20)
        .sliderRange(1, 20)
        .build()
    );

    @EventHandler
    private void onTick(TickEvent.Pre event) {
        if (mc.player == null) return;

        boolean back = mc.player.getHealth() < healthThreshold.get();
        mc.options.forwardKey.setPressed(!back);
        mc.options.backKey.setPressed(back);
    }

    @Override
    public void onDeactivate() {
        mc.options.forwardKey.setPressed(false);
        mc.options.backKey.setPressed(false);
    }
}
