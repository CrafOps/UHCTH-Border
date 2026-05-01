package net.ppekkungz;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

@SuppressWarnings("UnstableApiUsage")
public class BrCommand implements BasicCommand {

    private final BorderManager borderManager;

    private static final List<String> PHASE_FIELDS = Arrays.asList(
            "border-size", "duration-sec", "shrink-speed", "random-radius", "warn-sec"
    );

    public BrCommand(BorderManager borderManager) {
        this.borderManager = borderManager;
    }

    @Override
    public void execute(@NotNull CommandSourceStack stack, @NotNull String[] args) {
        var sender = stack.getSender();

        if (!sender.hasPermission("uhcborder.admin")) {
            sender.sendMessage(Component.text("คุณไม่มีสิทธิ์ใช้คำสั่งนี้!", NamedTextColor.RED));
            return;
        }

        if (args.length == 0) { sendHelp(stack); return; }

        switch (args[0].toLowerCase()) {
            case "start" -> {
                if (borderManager.isRunning()) {
                    sender.sendMessage(Component.text("Border กำลังทำงานอยู่แล้ว!", NamedTextColor.YELLOW));
                } else {
                    borderManager.start();
                }
            }
            case "stop" -> {
                if (!borderManager.isRunning()) {
                    sender.sendMessage(Component.text("Border ไม่ได้ทำงานอยู่!", NamedTextColor.YELLOW));
                } else {
                    borderManager.stop();
                }
            }
            case "status" -> sender.sendMessage(Component.text("[Border] " + borderManager.getStatus()));
            case "reload" -> {
                if (borderManager.isRunning()) {
                    sender.sendMessage(Component.text("ต้อง /br stop ก่อนถึง reload ได้!", NamedTextColor.RED));
                } else {
                    borderManager.loadConfig();
                    sender.sendMessage(Component.text("Reload config สำเร็จ!", NamedTextColor.GREEN));
                }
            }
            case "phase" -> handlePhase(stack, args);
            case "setstart" -> {
                if (borderManager.isRunning()) {
                    sender.sendMessage(Component.text("ต้อง /br stop ก่อน!", NamedTextColor.RED));
                    return;
                }
                if (args.length < 3) {
                    sender.sendMessage(Component.text("Usage: /br setstart <x> <z>", NamedTextColor.YELLOW));
                    return;
                }
                try {
                    double x = Double.parseDouble(args[1]);
                    double z = Double.parseDouble(args[2]);
                    borderManager.setStartCenter(x, z);
                    sender.sendMessage(Component.text("§aตั้งจุดเริ่ม border ที่ X=" + (int)x + " Z=" + (int)z));
                } catch (NumberFormatException e) {
                    sender.sendMessage(Component.text("ต้องเป็นตัวเลข!", NamedTextColor.RED));
                }
            }
            default -> sendHelp(stack);
        }
    }

    private void handlePhase(CommandSourceStack stack, String[] args) {
        var sender = stack.getSender();
        List<BorderPhase> phases = borderManager.getPhases();

        // /br phase list
        if (args.length == 2 && args[1].equalsIgnoreCase("list")) {
            sender.sendMessage(Component.text("=== Phase List ===", NamedTextColor.GOLD));
            for (int i = 0; i < phases.size(); i++) {
                BorderPhase p = phases.get(i);
                boolean isCurrent = borderManager.isRunning() && i == borderManager.getCurrentPhaseIndex();
                String marker = isCurrent ? " §a◄ current" : "";
                sender.sendMessage(Component.text(
                        "§7[" + (i + 1) + "]§f" + marker +
                                "  size=§e" + (int)p.getBorderSize() +
                                " §fduration=§b" + p.getDurationSec() + "s" +
                                " §fshrink=§b" + p.getShrinkSpeedSec() + "s" +
                                " §fradius=§d" + (int)p.getRandomRadius() +
                                " §fwarn=§c" + p.getWarnSec() + "s"
                ));
            }
            return;
        }

        if (args.length < 3) {
            sender.sendMessage(Component.text("Usage: /br phase list", NamedTextColor.YELLOW));
            sender.sendMessage(Component.text("Usage: /br phase <index> <field> <value>", NamedTextColor.YELLOW));
            sender.sendMessage(Component.text("Usage: /br phase <index> goto [delay-sec]", NamedTextColor.YELLOW));
            sender.sendMessage(Component.text("Fields: " + String.join(", ", PHASE_FIELDS), NamedTextColor.GRAY));
            return;
        }

        int index;
        try {
            index = Integer.parseInt(args[1]) - 1;
        } catch (NumberFormatException e) {
            sender.sendMessage(Component.text("index ต้องเป็นตัวเลข!", NamedTextColor.RED));
            return;
        }

        if (index < 0 || index >= phases.size()) {
            sender.sendMessage(Component.text("Phase " + (index + 1) + " ไม่มีอยู่! มีทั้งหมด " + phases.size() + " phases", NamedTextColor.RED));
            return;
        }

        // /br phase <index> goto [sec]
        if (args[2].equalsIgnoreCase("goto")) {
            if (!borderManager.isRunning()) {
                sender.sendMessage(Component.text("Border ยังไม่ได้ start!", NamedTextColor.RED));
                return;
            }

            int delaySec = 0;
            if (args.length >= 4) {
                try {
                    delaySec = Integer.parseInt(args[3]);
                } catch (NumberFormatException e) {
                    sender.sendMessage(Component.text("delay ต้องเป็นตัวเลข!", NamedTextColor.RED));
                    return;
                }
            }

            int finalIndex = index;
            if (delaySec > 0) {
                sender.sendMessage(Component.text("§e[Border] §fจะข้ามไป Phase " + (index + 1) + " ใน §c" + delaySec + " §fวินาที..."));
                Bukkit.getScheduler().runTaskLater(borderManager.getPlugin(), () -> {
                    borderManager.jumpToPhase(finalIndex);
                    Bukkit.broadcastMessage("§a[Border] ข้ามไป Phase " + (finalIndex + 1) + " แล้ว!");
                }, delaySec * 20L);
            } else {
                borderManager.jumpToPhase(index);
                sender.sendMessage(Component.text("§a[Border] ข้ามไป Phase " + (index + 1) + " แล้ว!"));
            }
            return;
        }

        // /br phase <index> <field> <value>
        if (args.length < 4) {
            sender.sendMessage(Component.text("Usage: /br phase <index> <field> <value>", NamedTextColor.YELLOW));
            return;
        }

        String field = args[2].toLowerCase();
        double value;
        try {
            value = Double.parseDouble(args[3]);
        } catch (NumberFormatException e) {
            sender.sendMessage(Component.text("value ต้องเป็นตัวเลข!", NamedTextColor.RED));
            return;
        }

        BorderPhase old = phases.get(index);
        BorderPhase updated = switch (field) {
            case "border-size"   -> new BorderPhase(value,               old.getDurationSec(),  old.getShrinkSpeedSec(), old.getRandomRadius(), old.getWarnSec());
            case "duration-sec"  -> new BorderPhase(old.getBorderSize(), (int)value,            old.getShrinkSpeedSec(), old.getRandomRadius(), old.getWarnSec());
            case "shrink-speed"  -> new BorderPhase(old.getBorderSize(), old.getDurationSec(),  (int)value,             old.getRandomRadius(), old.getWarnSec());
            case "random-radius" -> new BorderPhase(old.getBorderSize(), old.getDurationSec(),  old.getShrinkSpeedSec(), value,                old.getWarnSec());
            case "warn-sec"      -> new BorderPhase(old.getBorderSize(), old.getDurationSec(),  old.getShrinkSpeedSec(), old.getRandomRadius(), (int)value);
            default -> null;
        };

        if (updated == null) {
            sender.sendMessage(Component.text("field ไม่ถูกต้อง! ใช้: " + String.join(", ", PHASE_FIELDS), NamedTextColor.RED));
            return;
        }

        phases.set(index, updated);
        sender.sendMessage(Component.text("§a✔ Phase " + (index + 1) + " §f| §7" + field + " §f→ §e" + value));
    }

    @Override
    public @NotNull Collection<String> suggest(@NotNull CommandSourceStack stack, @NotNull String[] args) {
        if (args.length == 1)
            return Arrays.asList("start", "stop", "status", "reload", "phase", "setstart");

        if (args.length == 2 && args[0].equalsIgnoreCase("phase")) {
            List<String> suggestions = new ArrayList<>();
            suggestions.add("list");
            for (int i = 1; i <= borderManager.getPhases().size(); i++) suggestions.add(String.valueOf(i));
            return suggestions;
        }

        if (args.length == 3 && args[0].equalsIgnoreCase("phase")) {
            List<String> suggestions = new ArrayList<>(PHASE_FIELDS);
            suggestions.add("goto");
            return suggestions;
        }

        // ถ้า field เป็น goto แนะนำ delay
        if (args.length == 4 && args[0].equalsIgnoreCase("phase") && args[2].equalsIgnoreCase("goto")) {
            return Arrays.asList("0", "5", "10", "30");
        }

        return List.of();
    }

    private void sendHelp(CommandSourceStack stack) {
        var sender = stack.getSender();
        sender.sendMessage(Component.text("=== UHCTH Border ===", NamedTextColor.GOLD));
        sender.sendMessage(Component.text("/br start                          - เริ่มระบบ", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text("/br stop                           - หยุดระบบ", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text("/br status                         - ดูสถานะ", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text("/br reload                         - โหลด config ใหม่", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text("/br setstart <x> <z>               - ตั้งจุดเริ่ม border", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text("/br phase list                     - ดูทุก phase", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text("/br phase <index> <field> <val>    - แก้ค่า phase", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text("/br phase <index> goto [delay-sec] - ข้ามไป phase นั้นทันที", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text("  fields: border-size, duration-sec, shrink-speed, random-radius, warn-sec", NamedTextColor.GRAY));
    }
}