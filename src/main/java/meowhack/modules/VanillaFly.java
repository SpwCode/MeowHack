package meowhack.modules;

import meowhack.AddonTemplate;
import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.renderer.ShapeMode;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.DoubleSetting;
import meteordevelopment.meteorclient.settings.IntSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.player.FindItemResult;
import meteordevelopment.meteorclient.utils.player.InvUtils;
import meteordevelopment.meteorclient.utils.render.color.Color;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

public class VanillaFly extends Module {
    private boolean gliding = true;
    private double pitch;
    private double ticksLeft;
    private int climbTicks; // Защита от мгновенного сброса подъёма
    public float cameraPitch;

    private Vec3d lastRayStart;
    private Vec3d lastRayEnd;
    private boolean lastRayHit;

    public VanillaFly() {
        super(AddonTemplate.CATEGORY, "vanilla-fly", "Vanilla Elytra Fly.");
    }

    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgRaycast = settings.createGroup("Raycast Bounce");

    // --- General ---
    public final Setting<Boolean> replace = sgGeneral.add(new BoolSetting.Builder()
        .name("elytra-replace")
        .description("Replaces broken elytra with a new elytra.")
        .defaultValue(false)
        .build()
    );

    public final Setting<Integer> replaceDurability = sgGeneral.add(new IntSetting.Builder()
        .name("replace-durability")
        .description("The durability threshold your elytra will be replaced at.")
        .defaultValue(2)
        .range(1, 100)
        .sliderRange(1, 100)
        .visible(replace::get)
        .build()
    );

    public final Setting<Boolean> freeLook = sgGeneral.add(new BoolSetting.Builder()
        .name("free-look")
        .description("Позволяет смотреть вокруг.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> useFireworks = sgGeneral.add(new BoolSetting.Builder()
        .name("use-fireworks")
        .description("Использовать фейерверки при наборе высоты.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> changePerspective = sgGeneral.add(new BoolSetting.Builder()
        .name("change-perspective")
        .description("Меняет перспективу при включении и выключении.")
        .defaultValue(true)
        .build()
    );

    public final Setting<Double> pitch40upperBounds = sgGeneral.add(new DoubleSetting.Builder()
        .name("pitch-upper-bounds")
        .description("Верхняя граница высоты для возврата в глайдинг.")
        .defaultValue(120)
        .min(0)
        .sliderMax(320)
        .build()
    );

    public final Setting<Double> rotationSpeed = sgGeneral.add(new DoubleSetting.Builder()
        .name("pitch-rotate-speed")
        .description("Скорость поворота по вертикали (градусов/тик).")
        .defaultValue(10)
        .min(0)
        .sliderMax(20)
        .build()
    );

    public final Setting<Double> pitchMinus = sgGeneral.add(new DoubleSetting.Builder()
        .name("pitch-minus")
        .description("Угол подъема вверх.")
        .defaultValue(-40)
        .sliderRange(-60, 0)
        .build()
    );

    public final Setting<Double> pitchPlus = sgGeneral.add(new DoubleSetting.Builder()
        .name("pitch-plus")
        .description("Угол планирования вниз.")
        .defaultValue(10)
        .sliderRange(0, 45)
        .build()
    );

    // --- Raycast Bounce ---
    public final Setting<Double> raycastDistance = sgRaycast.add(new DoubleSetting.Builder()
        .name("raycast-distance")
        .description("Дистанция луча до земли/воды/лавы для начала отскока.")
        .defaultValue(40.0)
        .min(5.0)
        .sliderRange(5.0, 120.0)
        .build()
    );

    public final Setting<Double> raycastAngle = sgRaycast.add(new DoubleSetting.Builder()
        .name("raycast-angle")
        .description("Угол наклона луча вниз от горизонта (в градусах).")
        .defaultValue(45.0)
        .min(0.0)
        .max(90.0)
        .sliderRange(0.0, 90.0)
        .build()
    );

    public final Setting<Boolean> renderRay = sgRaycast.add(new BoolSetting.Builder()
        .name("render-ray")
        .description("Отрисовывать луч рейкаста для отладки.")
        .defaultValue(true)
        .build()
    );

    @Override
    public void onActivate() {
        if (mc.player == null || !mc.player.isGliding()) {
            error("Player must be flying with elytra!");
            toggle();
            return;
        }
        if (changePerspective.get()) {
            mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
        }
        gliding = true;
        ticksLeft = 0;
        climbTicks = 0;
        pitch = mc.player.getPitch();
    }

    @Override
    public void onDeactivate() {
        if (changePerspective.get() && mc.options != null) {
            mc.options.setPerspective(Perspective.FIRST_PERSON);
        }
        lastRayStart = null;
        lastRayEnd = null;
    }

    @EventHandler
    private void onPreTick(TickEvent.Pre event) {
        if (mc.player == null || mc.world == null) return;

        // Автозамена элитр
        if (replace.get()) {
            ItemStack chestStack = mc.player.getEquippedStack(EquipmentSlot.CHEST);
            if (chestStack.getItem() == Items.ELYTRA) {
                if (chestStack.getMaxDamage() - chestStack.getDamage() <= replaceDurability.get()) {
                    FindItemResult elytra = InvUtils.find(stack ->
                        stack.getMaxDamage() - stack.getDamage() > replaceDurability.get() && stack.getItem() == Items.ELYTRA
                    );
                    if (elytra.found()) {
                        InvUtils.move().from(elytra.slot()).toArmor(2);
                    }
                }
            }
        }

        // Рейкаст вперед и вниз под заданным углом
        BlockHitResult hitResult = performGroundRaycast();
        boolean obstacleClose = hitResult.getType() == HitResult.Type.BLOCK
            && hitResult.getPos().distanceTo(mc.player.getEyePos()) < raycastDistance.get();

        // 1. Логика переключения состояний
        if (gliding) {
            if (obstacleClose || (mc.player.getY() < 60 && mc.world.getRegistryKey() == World.END)) {
                gliding = false;
                ticksLeft = 0;
                climbTicks = 12; // Минимум 12 тиков (0.6 сек) гарантированного набора высоты
            }
        } else {
            if (climbTicks > 0) {
                climbTicks--;
            } else if (mc.player.getVelocity().getY() <= 0 && mc.player.getY() >= pitch40upperBounds.get()) {
                // Возврат в глайдинг только после истечения climbTicks,
                // когда импульс фейерверка закончился и достигнута нужная высота
                gliding = true;
            }
        }

        // 2. Плавный поворот питча к целевому углу
        double targetPitch = gliding ? pitchPlus.get() : pitchMinus.get();
        double currentPitch = mc.player.getPitch();

        if (currentPitch < targetPitch) {
            pitch = Math.min(currentPitch + rotationSpeed.get(), targetPitch);
        } else if (currentPitch > targetPitch) {
            pitch = Math.max(currentPitch - rotationSpeed.get(), targetPitch);
        } else {
            pitch = targetPitch;
        }

        // 3. Использование фейерверка при наборе высоты
        if (!gliding && useFireworks.get()) {
            if (ticksLeft <= 0) {
                ticksLeft = 120;
                FindItemResult itemResult = InvUtils.findInHotbar(Items.FIREWORK_ROCKET);
                if (itemResult.found()) {
                    if (itemResult.isOffhand()) {
                        mc.interactionManager.interactItem(mc.player, Hand.OFF_HAND);
                        mc.player.swingHand(Hand.OFF_HAND);
                    } else {
                        InvUtils.swap(itemResult.slot(), true);
                        mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
                        mc.player.swingHand(Hand.MAIN_HAND);
                        InvUtils.swapBack();
                    }
                }
            }
            ticksLeft--;
        }

        mc.player.setPitch((float) pitch);
    }

    private BlockHitResult performGroundRaycast() {
        Vec3d start = mc.player.getEyePos();
        Vec3d direction = Vec3d.fromPolar(raycastAngle.get().floatValue(), mc.player.getYaw());
        double maxDist = raycastDistance.get();
        Vec3d end = start.add(direction.multiply(maxDist));

        BlockHitResult result = mc.world.raycast(new RaycastContext(
            start,
            end,
            RaycastContext.ShapeType.COLLIDER,
            RaycastContext.FluidHandling.ANY,
            mc.player
        ));

        lastRayStart = start;
        lastRayEnd = result.getType() == HitResult.Type.BLOCK ? result.getPos() : end;
        lastRayHit = result.getType() == HitResult.Type.BLOCK && result.getPos().distanceTo(start) < maxDist;

        return result;
    }

    @EventHandler
    private void onRender3D(Render3DEvent event) {
        if (!renderRay.get() || lastRayStart == null || lastRayEnd == null) return;

        Color lineColor = lastRayHit ? new Color(255, 50, 50, 255) : new Color(50, 255, 50, 255);
        event.renderer.line(
            lastRayStart.x, lastRayStart.y, lastRayStart.z,
            lastRayEnd.x, lastRayEnd.y, lastRayEnd.z,
            lineColor
        );
        if (lastRayHit) {
            event.renderer.box(
                lastRayEnd.x - 0.25, lastRayEnd.y - 0.25, lastRayEnd.z - 0.25,
                lastRayEnd.x + 0.25, lastRayEnd.y + 0.25, lastRayEnd.z + 0.25,
                new Color(255, 50, 50, 80),
                lineColor,
                ShapeMode.Both,
                0
            );
        }
    }
}
