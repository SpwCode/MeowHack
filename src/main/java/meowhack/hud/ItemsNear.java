package meowhack.hud;

import meowhack.AddonTemplate;
import meteordevelopment.meteorclient.MeteorClient;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.hud.Hud;
import meteordevelopment.meteorclient.systems.hud.HudElement;
import meteordevelopment.meteorclient.systems.hud.HudElementInfo;
import meteordevelopment.meteorclient.systems.hud.HudRenderer;
import meteordevelopment.meteorclient.utils.Utils;
import meteordevelopment.meteorclient.utils.render.color.Color;
import meteordevelopment.meteorclient.utils.render.color.RainbowColors;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.renderer.ShapeMode;
import meteordevelopment.meteorclient.utils.render.RenderUtils;
import meteordevelopment.meteorclient.utils.render.color.Color;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;


import java.util.*;

public class ItemsNear extends HudElement {

    public static final HudElementInfo<ItemsNear> INFO =
        new HudElementInfo<>(AddonTemplate.HUD_GROUP, "items-near", "Displays nearby items.", ItemsNear::new);

    private final MinecraftClient mc = MinecraftClient.getInstance();

    public ItemsNear() {
        super(INFO);
        MeteorClient.EVENT_BUS.subscribe(this);
    }

    /* ---------------- SETTINGS ---------------- */

    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgItems = settings.createGroup("Items");
    private final SettingGroup sgAlert = settings.createGroup("Alert");

    private final Setting<Boolean> renderItems = sgGeneral.add(new BoolSetting.Builder()
        .name("items")
        .defaultValue(true)
        .build());

    private final Setting<Integer> scanRange = sgGeneral.add(new IntSetting.Builder()
        .name("scan-range")
        .description("Радиус поиска предметов вокруг игрока (в блоках).")
        .defaultValue(128)
        .min(16)
        .max(512)
        .sliderMin(16)
        .sliderMax(512)
        .build());

    private final Setting<Integer> scanDelay = sgGeneral.add(new IntSetting.Builder()
        .name("scan-delay")
        .defaultValue(10)
        .min(0)
        .sliderMax(20)
        .build());

    private final Setting<Boolean> customScale = sgGeneral.add(new BoolSetting.Builder()
        .name("custom-scale")
        .defaultValue(false)
        .build());

    private final Setting<Double> scale = sgGeneral.add(new DoubleSetting.Builder()
        .name("scale")
        .defaultValue(1.0)
        .min(0.5)
        .sliderMin(0.5)
        .sliderMax(3)
        .visible(customScale::get)
        .build());

    private final Setting<List<Item>> hiddenItems = sgItems.add(new ItemListSetting.Builder()
        .name("hidden-items")
        .build());

    private final Setting<Boolean> icon = sgItems.add(new BoolSetting.Builder()
        .name("icon")
        .defaultValue(true)
        .build());

    private final Setting<SettingColor> color = sgItems.add(new ColorSetting.Builder()
        .name("color")
        .defaultValue(new SettingColor(255, 255, 255))
        .build());

    private final Setting<SettingColor> enchantedColor = sgItems.add(new ColorSetting.Builder()
        .name("enchanted-color")
        .defaultValue(new SettingColor(255, 0, 255))
        .build());

    private final Setting<ItemsSort> sortType = sgItems.add(new EnumSetting.Builder<ItemsSort>()
        .name("sort")
        .defaultValue(ItemsSort.Distance)
        .build());

    private final Setting<Boolean> reverseSort = sgItems.add(new BoolSetting.Builder()
        .name("reverse-sort")
        .defaultValue(false)
        .build());

    /* ---------------- ALERT SETTINGS ---------------- */

    private final Setting<Boolean> enableAlert = sgAlert.add(new BoolSetting.Builder()
        .name("enable-alert")
        .description("Показывать крупное уведомление при обнаружении ценных предметов.")
        .defaultValue(true)
        .build());

    private final Setting<List<Item>> alertItems = sgAlert.add(new ItemListSetting.Builder()
        .name("alert-items")
        .description("Список предметов, вызывающих тревогу.")
        .defaultValue(getDefaultAlertItems())
        .visible(enableAlert::get)
        .build());

    private final Setting<Boolean> alertSound = sgAlert.add(new BoolSetting.Builder()
        .name("alert-sound")
        .description("Проигрывать звуковой сигнал тревоги.")
        .defaultValue(true)
        .visible(enableAlert::get)
        .build());

    private final Setting<Integer> alertCooldown = sgAlert.add(new IntSetting.Builder()
        .name("alert-cooldown")
        .description("Задержка (в секундах) перед повторным оповещением о том же предмете.")
        .defaultValue(10)
        .min(1)
        .sliderMax(60)
        .visible(enableAlert::get)
        .build());

    private final SettingGroup sgTracers = settings.createGroup("Tracers");

    private final Setting<Boolean> tracers = sgTracers.add(new BoolSetting.Builder()
        .name("tracers")
        .description("Рисовать линии (трейсеры) до предметов на земле.")
        .defaultValue(true)
        .build());

    private final Setting<Boolean> tracerBox = sgTracers.add(new BoolSetting.Builder()
        .name("tracer-box")
        .description("Подсвечивать хитбокс самого предмета.")
        .defaultValue(true)
        .visible(tracers::get)
        .build());

    private final Setting<SettingColor> tracerColor = sgTracers.add(new ColorSetting.Builder()
        .name("tracer-color")
        .description("Цвет линии для обычных предметов.")
        .defaultValue(new SettingColor(255, 255, 255, 180))
        .visible(tracers::get)
        .build());

    private final Setting<SettingColor> alertTracerColor = sgTracers.add(new ColorSetting.Builder()
        .name("alert-tracer-color")
        .description("Цвет линии для ценных предметов из списка Alert.")
        .defaultValue(new SettingColor(255, 50, 50, 255))
        .visible(tracers::get)
        .build());

    public enum ItemsSort {
        Distance,
        Count,
        Age
    }

    private static List<Item> getDefaultAlertItems() {
        return Arrays.asList(
            Items.ELYTRA,
            Items.NETHERITE_HELMET,
            Items.NETHERITE_CHESTPLATE,
            Items.NETHERITE_LEGGINGS,
            Items.NETHERITE_BOOTS,
            Items.NETHERITE_SWORD,
            Items.NETHERITE_PICKAXE,
            Items.NETHERITE_AXE,
            Items.NETHERITE_SHOVEL,
            Items.NETHERITE_HOE,
            Items.NETHERITE_INGOT,
            Items.NETHERITE_BLOCK,
            Items.NETHERITE_SCRAP,
            Items.ANCIENT_DEBRIS,
            Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE,
            Items.SHULKER_BOX,
            Items.WHITE_SHULKER_BOX,
            Items.ORANGE_SHULKER_BOX,
            Items.MAGENTA_SHULKER_BOX,
            Items.LIGHT_BLUE_SHULKER_BOX,
            Items.YELLOW_SHULKER_BOX,
            Items.LIME_SHULKER_BOX,
            Items.PINK_SHULKER_BOX,
            Items.GRAY_SHULKER_BOX,
            Items.LIGHT_GRAY_SHULKER_BOX,
            Items.CYAN_SHULKER_BOX,
            Items.PURPLE_SHULKER_BOX,
            Items.BLUE_SHULKER_BOX,
            Items.BROWN_SHULKER_BOX,
            Items.GREEN_SHULKER_BOX,
            Items.RED_SHULKER_BOX,
            Items.BLACK_SHULKER_BOX
        );
    }

    /* ---------------- DATA ---------------- */

    private static class ItemNode {
        String name;
        int count;
        boolean enchanted;
        double distance;
        int age;
        ItemStack stack;
    }

    private final List<ItemNode> items = new ArrayList<>();
    private final Map<Item, Long> lastAlertTimes = new HashMap<>();
    private int wait;

    /* ---------------- SCALE ---------------- */

    private double getScale() {
        return customScale.get() ? scale.get() : Hud.get().getTextScale();
    }

    /* ---------------- SCAN ---------------- */

    @EventHandler
    private void onTick(TickEvent.Pre event) {

        if (!Utils.canUpdate()) return;
        if (wait-- > 0) return;
        wait = scanDelay.get();

        items.clear();
        Map<String, ItemNode> map = new HashMap<>();

        mc.world.getEntitiesByClass(ItemEntity.class,
            mc.player.getBoundingBox().expand(scanRange.get()), item -> {

                ItemStack stack = item.getStack();
                if (stack.isEmpty()) return false;
                if (hiddenItems.get().contains(stack.getItem())) return false;

                double dist = mc.player.distanceTo(item);

                // Проверка на ценный предмет для Alert
                if (enableAlert.get() && alertItems.get().contains(stack.getItem())) {
                    triggerAlert(stack, dist);
                }

                boolean enchanted = !EnchantmentHelper.getEnchantments(stack).isEmpty();
                String key = stack.getItem().toString() + enchanted;

                ItemNode node = map.computeIfAbsent(key, k -> {
                    ItemNode n = new ItemNode();
                    n.name = stack.getName().getString();
                    n.stack = stack.copy();
                    n.stack.setCount(1);
                    n.enchanted = enchanted;
                    n.distance = 999;
                    n.age = 0;
                    return n;
                });

                node.count += stack.getCount();
                node.age = Math.max(node.age, item.age);

                if (dist < node.distance) node.distance = dist;

                return false;
            });

        items.addAll(map.values());

        // Сортировка
        Comparator<ItemNode> enchantedFirst = Comparator.comparing(n -> !n.enchanted);

        Comparator<ItemNode> bySort = switch (sortType.get()) {
            case Count -> Comparator.comparingInt((ItemNode n) -> n.count).reversed();
            case Age -> Comparator.comparingInt(n -> n.age);
            default -> Comparator.comparingDouble(n -> n.distance);
        };

        if (reverseSort.get()) bySort = bySort.reversed();

        items.sort(enchantedFirst.thenComparing(bySort));
    }

    private void triggerAlert(ItemStack stack, double distance) {
        if (distance < 10.0) return;
        long now = System.currentTimeMillis();
        Item item = stack.getItem();
        long cooldownMs = alertCooldown.get() * 1000L;

        if (now - lastAlertTimes.getOrDefault(item, 0L) < cooldownMs) return;
        lastAlertTimes.put(item, now);

        mc.inGameHud.setTitleTicks(5, 40, 10);
        mc.inGameHud.setTitle(
            Text.literal("!!! ВНИМАНИЕ !!!").formatted(Formatting.RED, Formatting.BOLD)
        );
        mc.inGameHud.setSubtitle(
                Text.literal(stack.getName().getString() + " (" + (int) distance + "m)")
            .formatted(Formatting.GOLD, Formatting.BOLD)
);
        if (alertSound.get() && mc.player != null) {
            mc.player.playSound(SoundEvents.BLOCK_BELL_USE, 2.0f, 1.0f);
            mc.player.playSound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1.5f, 0.5f);
        }
    }
    /* ---------------- RENDER ---------------- */
    @Override
    public void render(HudRenderer renderer) {
        if (!renderItems.get()) return;
        if (mc.currentScreen instanceof ChatScreen) return;
        double scale = getScale();
        double x = box.getRenderX();
        double y = box.getRenderY();

        // показывает заглушку в редакторе HUD, если рядом нет предметов:
        if (isInEditor() && items.isEmpty()) {
            String line = "~ ItemsNear Hud ~";
            renderer.text(line, x, y, RainbowColors.GLOBAL, true, scale);
            box.setSize(renderer.textWidth(line) * scale, renderer.textHeight() * scale);
            return;
        }

        double yOffset = y;
        double maxWidth = 0;
        for (ItemNode node : items) {
            if (icon.get()) {
                renderer.item(node.stack, (int) x, (int) yOffset, (float) (1.2f * scale), true);
            }
            String text = node.count + "x " + node.name + " " + (int) node.distance + "m";
            Color c = node.enchanted ? RainbowColors.GLOBAL : color.get();
            renderer.text(
                text,
                x + (icon.get() ? 20 * scale : 0),
                yOffset,
                c,
                true,
                scale
            );
            double w = renderer.textWidth(text) * scale;
            if (w > maxWidth) maxWidth = w;
            yOffset += renderer.textHeight() * scale;
        }
        box.setSize(
            maxWidth + (icon.get() ? 20 * scale : 0),
            yOffset - y
        );
    }
    @EventHandler
    private void onRender3D(Render3DEvent event) {
        if (!tracers.get() || !Utils.canUpdate() || mc.world == null || mc.player == null) return;

        double rangeSq = scanRange.get() * scanRange.get();

        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof ItemEntity itemEntity)) continue;
            if (mc.player.squaredDistanceTo(itemEntity) > rangeSq) continue;

            ItemStack stack = itemEntity.getStack();
            if (stack.isEmpty()) continue;

            // Игнорируем предметы из списка hidden-items
            if (hiddenItems.get().contains(stack.getItem())) continue;

            // Выбираем цвет (яркий для Alert-предметов, обычный для остальных)
            Color lineColor = (enableAlert.get() && alertItems.get().contains(stack.getItem()))
                ? alertTracerColor.get()
                : tracerColor.get();

            // Плавная интерполяция координат предмета для 60+ FPS без дерганий
            double x = MathHelper.lerp(event.tickDelta, itemEntity.lastRenderX, itemEntity.getX());
            double y = MathHelper.lerp(event.tickDelta, itemEntity.lastRenderY, itemEntity.getY()) + itemEntity.getHeight() / 2.0;
            double z = MathHelper.lerp(event.tickDelta, itemEntity.lastRenderZ, itemEntity.getZ());

            // Рисуем линию от центра прицела до предмета
            event.renderer.line(
                RenderUtils.center.x, RenderUtils.center.y, RenderUtils.center.z,
                x, y, z,
                lineColor
            );

            // Дополнительно обводим сам предмет 3D-боксом, чтобы его было видно в траве
            if (tracerBox.get()) {
                Box box = itemEntity.getBoundingBox();
                double dx = x - itemEntity.getX();
                double dy = (y - itemEntity.getHeight() / 2.0) - itemEntity.getY();
                double dz = z - itemEntity.getZ();

                event.renderer.box(
                    box.offset(dx, dy, dz),
                    new Color(lineColor.r, lineColor.g, lineColor.b, 40),
                    lineColor,
                    ShapeMode.Both,
                    0
                );
            }
        }
    }
}
