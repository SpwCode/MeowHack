package meowhack.modules;

import meowhack.AddonTemplate;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.player.InvUtils;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.EnchantmentScreenHandler;
import net.minecraft.screen.GrindstoneScreenHandler;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;

import java.util.List;

public class AutoCrossbowEnchanter extends Module {

    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Integer> actionDelay = sgGeneral.add(new IntSetting.Builder()
        .name("action-delay")
        .description("Задержка между действиями (в тиках).")
        .defaultValue(5)
        .range(1, 40)
        .sliderMax(40)
        .build()
    );

    private final Setting<Boolean> onlyCrossbow = sgGeneral.add(new BoolSetting.Builder()
        .name("only-crossbow")
        .description("Работать только с арбалетами.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> disenchantFirst = sgGeneral.add(new BoolSetting.Builder()
        .name("disenchant-first")
        .description("Сначала снимать чары в точиле, если арбалет зачарован.")
        .defaultValue(true)
        .build()
    );

    public AutoCrossbowEnchanter() {
        super(AddonTemplate.CATEGORY, "auto-crossbow-enchanter",
            "Автоматически снимает чары с арбалетов в точиле и зачаровывает их в столе зачарований.");
    }

    private int delay = 0;
    private Stage stage = Stage.IDLE;

    private enum Stage {
        IDLE,
        GRINDSTONE_INSERT,
        GRINDSTONE_TAKE,
        ENCHANT_INSERT_ITEM,
        ENCHANT_INSERT_LAPIS,
        ENCHANT_SELECT,
        ENCHANT_TAKE
    }

    @Override
    public void onActivate() {
        delay = 0;
        stage = Stage.IDLE;
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (mc.player == null || mc.currentScreen == null) {
            stage = Stage.IDLE;
            return;
        }

        if (delay > 0) {
            delay--;
            return;
        }

        ScreenHandler handler = mc.player.currentScreenHandler;

        // Приоритет: точило
        if (handler instanceof GrindstoneScreenHandler grindstone) {
            handleGrindstone(grindstone);
            return;
        }

        // Стол зачарований
        if (handler instanceof EnchantmentScreenHandler enchantTable) {
            handleEnchantTable(enchantTable);
        }
    }

    // ==================== ТОЧИЛО ====================

    private void handleGrindstone(GrindstoneScreenHandler handler) {
        // Слоты точила: 0 = вход1, 1 = вход2, 2 = выход
        // Слоты игрока начинаются с 3

        ItemStack input1 = handler.getSlot(0).getStack();
        ItemStack input2 = handler.getSlot(1).getStack();
        ItemStack output = handler.getSlot(2).getStack();

        // Если в выходе есть предмет — забираем
        if (!output.isEmpty() && isCrossbow(output)) {
            InvUtils.shiftClick().slotId(2);
            delay = actionDelay.get();
            stage = Stage.IDLE;
            return;
        }

        // Ищем зачарованный арбалет в инвентаре игрока и кладём во вход
        if (input1.isEmpty() && input2.isEmpty()) {
            int slot = findEnchantedCrossbowInInventory(handler);
            if (slot != -1) {
                InvUtils.shiftClick().slotId(slot);
                delay = actionDelay.get();
            }
        }
    }

    // ==================== СТОЛ ЗАЧАРОВАНИЙ ====================

    private void handleEnchantTable(EnchantmentScreenHandler handler) {
        // Слоты стола: 0 = предмет для зачарования, 1 = лазурит
        // Слоты игрока начинаются с 2

        ItemStack enchantSlot = handler.getSlot(0).getStack();
        ItemStack lapisSlot = handler.getSlot(1).getStack();

        // Если в слоте зачарования уже есть зачарованный арбалет — забираем
        if (!enchantSlot.isEmpty() && isCrossbow(enchantSlot) && enchantSlot.hasEnchantments()) {
            InvUtils.shiftClick().slotId(0);
            delay = actionDelay.get();
            stage = Stage.IDLE;
            return;
        }

        // Кладём чистый арбалет
        if (enchantSlot.isEmpty()) {
            int slot = findCleanCrossbowInInventory(handler);
            if (slot != -1) {
                InvUtils.shiftClick().slotId(slot);
                delay = actionDelay.get();
                stage = Stage.ENCHANT_INSERT_LAPIS;
            }
            return;
        }

        // Кладём лазурит
        if (enchantSlot.hasEnchantments()) return; // уже зачарован, не трогаем

        if (!lapisSlot.isEmpty() && lapisSlot.getCount() >= 1) {
            // лазурит уже есть, выбираем зачарование
            selectCheapestEnchantment(handler);
            return;
        }

        // Нужен лазурит
        int lapisInvSlot = findLapisInInventory(handler);
        if (lapisInvSlot != -1) {
            InvUtils.shiftClick().slotId(lapisInvSlot);
            delay = actionDelay.get();
        }
    }

    private void selectCheapestEnchantment(EnchantmentScreenHandler handler) {
        // Проверяем доступные варианты зачарования (0, 1, 2 — три кнопки)
        int cheapestButton = -1;
        int cheapestLevel = Integer.MAX_VALUE;

        for (int i = 0; i < 3; i++) {
            int requiredLevel = handler.enchantmentPower[i];
            if (requiredLevel > 0 && requiredLevel < cheapestLevel) {
                // Проверяем, что у игрока достаточно уровней
                if (mc.player.experienceLevel >= requiredLevel) {
                    cheapestLevel = requiredLevel;
                    cheapestButton = i;
                }
            }
        }

        if (cheapestButton != -1) {
            // Нажимаем кнопку зачарования
            mc.interactionManager.clickButton(handler.syncId, cheapestButton);
            delay = actionDelay.get() * 2; // Даём время на применение
        }
    }

    // ==================== ВСПОМОГАТЕЛЬНЫЕ МЕТОДЫ ====================

    private boolean isCrossbow(ItemStack stack) {
        return stack.getItem() == Items.CROSSBOW;
    }

    private int findEnchantedCrossbowInInventory(ScreenHandler handler) {
        // Слоты инвентаря игрока в контейнерах обычно начинаются с определённого индекса
        int startSlot = getPlayerInventoryStart(handler);
        int endSlot = handler.slots.size();

        for (int i = startSlot; i < endSlot; i++) {
            Slot slot = handler.getSlot(i);
            ItemStack stack = slot.getStack();
            if (!stack.isEmpty() && isCrossbow(stack) && stack.hasEnchantments()) {
                return i;
            }
        }
        return -1;
    }

    private int findCleanCrossbowInInventory(ScreenHandler handler) {
        int startSlot = getPlayerInventoryStart(handler);
        int endSlot = handler.slots.size();

        for (int i = startSlot; i < endSlot; i++) {
            Slot slot = handler.getSlot(i);
            ItemStack stack = slot.getStack();
            if (!stack.isEmpty() && isCrossbow(stack) && !stack.hasEnchantments()) {
                return i;
            }
        }
        return -1;
    }

    private int findLapisInInventory(ScreenHandler handler) {
        int startSlot = getPlayerInventoryStart(handler);
        int endSlot = handler.slots.size();

        for (int i = startSlot; i < endSlot; i++) {
            Slot slot = handler.getSlot(i);
            ItemStack stack = slot.getStack();
            if (!stack.isEmpty() && stack.getItem() == Items.LAPIS_LAZULI) {
                return i;
            }
        }
        return -1;
    }

    private int getPlayerInventoryStart(ScreenHandler handler) {
        // Для GrindstoneScreenHandler: 3 слота контейнера + слоты игрока
        // Для EnchantmentScreenHandler: 2 слота контейнера + слоты игрока
        if (handler instanceof GrindstoneScreenHandler) {
            return 3;
        }
        if (handler instanceof EnchantmentScreenHandler) {
            return 2;
        }
        return 0;
    }
}