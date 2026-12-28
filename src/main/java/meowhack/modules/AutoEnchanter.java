package meowhack.modules;

import meowhack.AddonTemplate;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.player.InvUtils;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.item.*;
import net.minecraft.screen.EnchantmentScreenHandler;
import net.minecraft.screen.GrindstoneScreenHandler;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;

import java.util.Arrays;
import java.util.List;

public class AutoEnchanter extends Module {

    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<List<Item>> items = sgGeneral.add(new ItemListSetting.Builder()
        .name("items")
        .description("Предметы, с которыми работает модуль (только зачаровываемые).")
        .defaultValue(Arrays.asList(Items.CROSSBOW, Items.BOW))
        .filter(this::isEnchantableItem)
        .build()
    );

    private final Setting<EnchantButton> enchantButton = sgGeneral.add(new EnumSetting.Builder<EnchantButton>()
        .name("enchant-button")
        .description("Какую из трёх кнопок в столе зачарований нажимать.")
        .defaultValue(EnchantButton.First)
        .build()
    );

    private final Setting<Integer> actionDelay = sgGeneral.add(new IntSetting.Builder()
        .name("action-delay")
        .description("Задержка между действиями (в тиках).")
        .defaultValue(5)
        .range(1, 40)
        .sliderMax(40)
        .build()
    );

    public AutoEnchanter() {
        super(AddonTemplate.CATEGORY, "auto-enchanter",
            "Автоматически снимает чары в точиле и зачаровывает предметы в столе зачарований.");
    }

    private enum EnchantButton {
        First, Second, Third
    }

    private int delay = 0;

    @Override
    public void onActivate() {
        delay = 0;
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (mc.player == null || mc.currentScreen == null) return;

        if (delay > 0) {
            delay--;
            return;
        }

        ScreenHandler handler = mc.player.currentScreenHandler;

        if (handler instanceof GrindstoneScreenHandler grindstone) {
            handleGrindstone(grindstone);
            return;
        }

        if (handler instanceof EnchantmentScreenHandler enchantTable) {
            handleEnchantTable(enchantTable);
        }
    }

    // ==================== ТОЧИЛО ====================

    private void handleGrindstone(GrindstoneScreenHandler handler) {
        ItemStack output = handler.getSlot(2).getStack();

        // Забираем готовый предмет из выхода
        if (!output.isEmpty() && isTargetItem(output)) {
            InvUtils.shiftClick().slotId(2);
            delay = actionDelay.get();
            return;
        }

        // Если входные слоты пусты — кладём предмет, который есть смысл чистить
        if (handler.getSlot(0).getStack().isEmpty() && handler.getSlot(1).getStack().isEmpty()) {
            int slot = findDisenchantableTargetInInventory(handler);
            if (slot != -1) {
                InvUtils.shiftClick().slotId(slot);
                delay = actionDelay.get();
            }
        }
    }

    // ==================== СТОЛ ЗАЧАРОВАНИЙ ====================

    private void handleEnchantTable(EnchantmentScreenHandler handler) {
        ItemStack enchantSlot = handler.getSlot(0).getStack();
        ItemStack lapisSlot = handler.getSlot(1).getStack();

        // Если в слоте предмет и он уже зачарован — забираем
        if (!enchantSlot.isEmpty() && isTargetItem(enchantSlot) && enchantSlot.hasEnchantments()) {
            InvUtils.shiftClick().slotId(0);
            delay = actionDelay.get();
            return;
        }

        // Кладём чистый предмет
        if (enchantSlot.isEmpty()) {
            int slot = findCleanTargetInInventory(handler);
            if (slot != -1) {
                InvUtils.shiftClick().slotId(slot);
                delay = actionDelay.get();
            }
            return;
        }

        if (enchantSlot.hasEnchantments()) return;

        if (!lapisSlot.isEmpty() && lapisSlot.getCount() >= 1) {
            clickEnchantButton(handler);
            return;
        }

        int lapisInvSlot = findLapisInInventory(handler);
        if (lapisInvSlot != -1) {
            InvUtils.shiftClick().slotId(lapisInvSlot);
            delay = actionDelay.get();
        }
    }

    private void clickEnchantButton(EnchantmentScreenHandler handler) {
        int buttonIndex;
        switch (enchantButton.get()) {
            case First -> buttonIndex = 0;
            case Second -> buttonIndex = 1;
            case Third -> buttonIndex = 2;
            default -> { return; }
        }

        int requiredLevel = handler.enchantmentPower[buttonIndex];
        if (requiredLevel <= 0) return;
        if (mc.player.experienceLevel < requiredLevel) return;

        mc.interactionManager.clickButton(handler.syncId, buttonIndex);
        delay = actionDelay.get() * 2;
    }

    // ==================== ВСПОМОГАТЕЛЬНЫЕ МЕТОДЫ ====================

    private boolean isTargetItem(ItemStack stack) {
        return !stack.isEmpty() && items.get().contains(stack.getItem());
    }

    /**
     * Возвращает true, если ВСЕ зачарования предмета — проклятия.
     * Тогда чистить нечего: точило всё равно ничего не снимет.
     */
    private boolean hasOnlyCurses(ItemStack stack) {
        if (!stack.hasEnchantments()) return false;

        var enchants = stack.getEnchantments();
        boolean hasAny = false;
        for (var entry : enchants.getEnchantments()) {
            hasAny = true;
            boolean isCurse = entry.matchesKey(Enchantments.BINDING_CURSE)
                || entry.matchesKey(Enchantments.VANISHING_CURSE);
            if (!isCurse) return false; // есть обычное зачарование
        }
        return hasAny; // все были проклятиями
    }

    /**
     * Ищет зачарованный предмет, который есть смысл положить в точило:
     * у него есть хотя бы одно обычное (не проклятие) зачарование.
     */
    private int findDisenchantableTargetInInventory(ScreenHandler handler) {
        int startSlot = getPlayerInventoryStart(handler);
        int endSlot = handler.slots.size();

        for (int i = startSlot; i < endSlot; i++) {
            Slot slot = handler.getSlot(i);
            ItemStack stack = slot.getStack();
            if (isTargetItem(stack) && stack.hasEnchantments() && !hasOnlyCurses(stack)) {
                return i;
            }
        }
        return -1;
    }

    private int findCleanTargetInInventory(ScreenHandler handler) {
        int startSlot = getPlayerInventoryStart(handler);
        int endSlot = handler.slots.size();

        for (int i = startSlot; i < endSlot; i++) {
            Slot slot = handler.getSlot(i);
            ItemStack stack = slot.getStack();
            if (isTargetItem(stack) && !stack.hasEnchantments()) {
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
        if (handler instanceof GrindstoneScreenHandler) return 3;
        if (handler instanceof EnchantmentScreenHandler) return 2;
        return 0;
    }

    private boolean isEnchantableItem(Item item) {
        return item.getDefaultStack().isEnchantable();
    }
}
