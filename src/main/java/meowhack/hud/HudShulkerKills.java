package meowhack.hud;

import meowhack.AddonTemplate;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.hud.HudElement;
import meteordevelopment.meteorclient.systems.hud.HudElementInfo;
import meteordevelopment.meteorclient.systems.hud.HudRenderer;
import meteordevelopment.meteorclient.utils.render.color.Color;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.EntityType;
import net.minecraft.network.packet.c2s.play.ClientStatusC2SPacket;
import net.minecraft.stat.Stats;

public class HudShulkerKills extends HudElement {
    public static final HudElementInfo<HudShulkerKills> INFO = new HudElementInfo<>(
        AddonTemplate.HUD_GROUP,
        "Shulker Kills",
        "Shows shulker kills from server statistics.",
        HudShulkerKills::new
    );

    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Double> scale = sgGeneral.add(new DoubleSetting.Builder()
        .name("scale")
        .description("Text scale.")
        .defaultValue(1.0)
        .range(0.5, 3.0)
        .sliderRange(0.5, 3.0)
        .build()
    );

    private final Setting<Integer> updateInterval = sgGeneral.add(new IntSetting.Builder()
        .name("update-interval")
        .description("How often to request stats from the server (in seconds).")
        .defaultValue(5)
        .min(1)
        .sliderRange(1, 60)
        .build()
    );

    private long lastRequestTime = 0;

    public HudShulkerKills() {
        super(INFO);
    }

    @Override
    public void render(HudRenderer renderer) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.getNetworkHandler() == null) return;

        long now = System.currentTimeMillis();
        if (now - lastRequestTime >= updateInterval.get() * 1000L) {
            client.getNetworkHandler().sendPacket(new ClientStatusC2SPacket(ClientStatusC2SPacket.Mode.REQUEST_STATS));
            lastRequestTime = now;
        }

        int kills = client.player.getStatHandler().getStat(Stats.KILLED.getOrCreateStat(EntityType.SHULKER));
        String text = "Shulkers: " + kills;

        double s = scale.get();
        double w = renderer.textWidth(text, true) * s;
        double h = renderer.textHeight(true) * s;

        setSize(w, h);
        renderer.text(text, x, y, Color.WHITE, true, s);
    }
}
