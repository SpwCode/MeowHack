package meowhack;

import meowhack.commands.Calculator;
import meowhack.hud.HudExperience;
import com.mojang.logging.LogUtils;
import meowhack.hud.HudShulkerKills;
import meowhack.hud.ItemsNear;
import meowhack.modules.*;
import meteordevelopment.meteorclient.addons.GithubRepo;
import meteordevelopment.meteorclient.addons.MeteorAddon;
import meteordevelopment.meteorclient.commands.Commands;
import meteordevelopment.meteorclient.systems.hud.Hud;
import meteordevelopment.meteorclient.systems.hud.HudGroup;
import meteordevelopment.meteorclient.systems.modules.Category;
import meteordevelopment.meteorclient.systems.modules.Modules;
import org.slf4j.Logger;

public class AddonTemplate extends MeteorAddon {
    public static final Logger LOG = LogUtils.getLogger();
    public static final Category CATEGORY = new Category("MeowHack");
    public static final HudGroup HUD_GROUP = new HudGroup("Example");

    @Override
    public void onInitialize() {
        LOG.info("Initializing Meteor Addon Template");

        // Modules
        Modules.get().add(new AreaScan());
        Modules.get().add(new AreaScanNether());
        Modules.get().add(new AutoCraftHelper());
        Modules.get().add(new AutoEnchanter());
        Modules.get().add(new AutoCraftReject());
        Modules.get().add(new AutoEatExtra());
        Modules.get().add(new AutoEnchBeta());
        Modules.get().add(new AutoPilot());
        Modules.get().add(new AutoSteal());
        Modules.get().add(new AutoTrade());
        Modules.get().add(new BaritoneHelper());
        Modules.get().add(new BannerPlacer());
        Modules.get().add(new ChatResponderModule());
        Modules.get().add(new Disconnect());
        Modules.get().add(new DmSpam());
        Modules.get().add(new ExplosionProtector());
        Modules.get().add(new FlyHelper2());
        Modules.get().add(new ItemESP());
        Modules.get().add(new MoveHelper());
        Modules.get().add(new NoFrames());
        Modules.get().add(new RocketRight());
        Modules.get().add(new ShulkerManager());
        Modules.get().add(new QuickStash());
        Modules.get().add(new VanillaFly());
        Modules.get().add(new VanillaFlyHighway());
        Modules.get().add(new VanillaNuker());
        Modules.get().add(new Xynta());
        Modules.get().add(new HealthWalk());

        // Commands
        Commands.add(new Calculator());

        // HUD
        Hud.get().register(HudExperience.INFO);
        Hud.get().register(ItemsNear.INFO);
        Hud.get().register(HudShulkerKills.INFO);
    }

    @Override
    public void onRegisterCategories() {
        Modules.registerCategory(CATEGORY);
    }

    @Override
    public String getPackage() {
        return "meowhack";
    }

    @Override
    public GithubRepo getRepo() {
        return new GithubRepo("MeteorDevelopment", "meteor-addon-template");
    }
}
