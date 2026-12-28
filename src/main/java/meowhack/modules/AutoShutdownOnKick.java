package meowhack.modules;

import meowhack.AddonTemplate;
import meteordevelopment.meteorclient.events.packets.PacketEvent;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.network.packet.s2c.common.DisconnectS2CPacket;


import org.apache.commons.lang3.SystemUtils;

import java.awt.*;
import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDateTime;

public class AutoShutdownOnKick extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Boolean> shutdownOnKick = sgGeneral.add(new BoolSetting.Builder()
        .name("shutdown-on-kick")
        .description("Выключает компьютер при получении пакета кика с сервера.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Integer> delaySeconds = sgGeneral.add(new IntSetting.Builder()
        .name("delay-seconds")
        .description("Задержка перед выключением (секунды). Даёт время отменить.")
        .defaultValue(5)
        .min(0)
        .max(60)
        .sliderRange(0, 30)
        .build()
    );

    private final Setting<Boolean> systemNotification = sgGeneral.add(new BoolSetting.Builder()
        .name("system-notification")
        .description("Показать системное уведомление ОС перед выключением.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> logToFile = sgGeneral.add(new BoolSetting.Builder()
        .name("log-to-file")
        .description("Записать событие в файл (shutdown-log.txt в папке игры).")
        .defaultValue(false)
        .build()
    );

    public AutoShutdownOnKick() {
        super(AddonTemplate.CATEGORY,"auto-shutdown-on-kick", "Выключает компьютер после кика с сервера.");
    }

    @EventHandler
    private void onPacketReceive(PacketEvent.Receive event) {
        if (!(event.packet instanceof DisconnectS2CPacket)) return;
        if (!shutdownOnKick.get()) return;

        if (logToFile.get()) {
            logEvent("Kick received, shutdown scheduled in " + delaySeconds.get() + "s");
        }

        if (systemNotification.get()) {
            showSystemNotification();
        }

        int delay = delaySeconds.get();
        if (delay <= 0) {
            executeShutdown();
        } else {
            new Thread(() -> {
                try {
                    Thread.sleep(delay * 1000L);
                } catch (InterruptedException ignored) {}
                executeShutdown();
            }, "AutoShutdownThread").start();
        }
    }

    private void showSystemNotification() {
        try {
            if (SystemTray.isSupported()) {
                SystemTray tray = SystemTray.getSystemTray();
                TrayIcon icon = new TrayIcon(
                    Toolkit.getDefaultToolkit().createImage(new byte[0]),
                    "Minecraft"
                );
                icon.setImageAutoSize(true);
                tray.add(icon);
                icon.displayMessage(
                    "Minecraft",
                    "Получен кик. Компьютер будет выключен через " + delaySeconds.get() + " сек.",
                    TrayIcon.MessageType.WARNING
                );
            }
        } catch (Exception ignored) {
            // SystemTray может быть недоступен — не критично
        }
    }

    private void logEvent(String message) {
        try (FileWriter fw = new FileWriter("shutdown-log.txt", true)) {
            fw.write("[" + LocalDateTime.now() + "] " + message + "\n");
        } catch (IOException ignored) {}
    }

    private void executeShutdown() {
        try {
            String cmd;
            if (SystemUtils.IS_OS_WINDOWS) {
                cmd = "shutdown.exe /s /t 0";
            } else if (SystemUtils.IS_OS_LINUX || SystemUtils.IS_OS_MAC || SystemUtils.IS_OS_UNIX) {
                cmd = "shutdown -h now";
            } else if (SystemUtils.IS_OS_FREE_BSD || SystemUtils.IS_OS_NET_BSD || SystemUtils.IS_OS_OPEN_BSD) {
                cmd = "shutdown -p now";
            } else {
                return;
            }
            Runtime.getRuntime().exec(cmd);
        } catch (Exception ignored) {}
    }
}
