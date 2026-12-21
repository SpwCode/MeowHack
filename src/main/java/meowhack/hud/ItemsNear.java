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

    private final Setting<Boolean> renderItems = sgGeneral.add(new BoolSetting.Builder()
        .name("items")
        .defaultValue(true)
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
        .defaultValue(new SettingColor(255,255,255))
        .build());

    private final Setting<SettingColor> enchantedColor = sgItems.add(new ColorSetting.Builder()
        .name("enchanted-color")
        .defaultValue(new SettingColor(255,0,255))
        .build());

    private final Setting<ItemsSort> sortType = sgItems.add(new EnumSetting.Builder<ItemsSort>()
        .name("sort")
        .defaultValue(ItemsSort.Distance)
        .build());

    private final Setting<Boolean> reverseSort = sgItems.add(new BoolSetting.Builder()
        .name("reverse-sort")
        .defaultValue(false)
        .build());

    public enum ItemsSort {
        Distance,
        Count,
        Age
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
            mc.player.getBoundingBox().expand(64), item -> {

                ItemStack stack = item.getStack();
                if (stack.isEmpty()) return false;
                if (hiddenItems.get().contains(stack.getItem())) return false;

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

                double dist = mc.player.distanceTo(item);
                if (dist < node.distance) node.distance = dist;

                return false;
            });

        items.addAll(map.values());

        // Сортировка
        // Первый ключ: зачарованные идут первыми (true раньше false)
        Comparator<ItemNode> enchantedFirst = Comparator.comparing(n -> !n.enchanted);

        // Второй ключ: выбранный пользователем тип сортировки
        Comparator<ItemNode> bySort = switch(sortType.get()) {
            case Count -> Comparator.comparingInt((ItemNode n) -> n.count).reversed();
            case Age -> Comparator.comparingInt(n -> n.age);
            default -> Comparator.comparingDouble(n -> n.distance);
        };

        if (reverseSort.get()) bySort = bySort.reversed();

        // Сначала группируем по зачарованию, внутри группы — по выбранной сортировке
        items.sort(enchantedFirst.thenComparing(bySort));
    }

    /* ---------------- RENDER ---------------- */

    @Override
    public void render(HudRenderer renderer) {

        if (!renderItems.get()) return;
        if (mc.currentScreen instanceof ChatScreen) return;

        double scale = getScale();
        double x = box.getRenderX();
        double y = box.getRenderY();

        double yOffset = y;
        double maxWidth = 0;

        for (ItemNode node : items) {

            if (icon.get()) {
                renderer.item(node.stack, (int)x, (int)yOffset, (float)(1.2f * scale), true);
            }

            String text = node.count + "x " + node.name + " " + (int)node.distance + "m";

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
}
