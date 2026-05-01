package net.ppekkungz;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class BorderManager {

    private final UHCTHBorder plugin;
    private final Random random = new Random();

    private boolean running = false;
    private int currentPhaseIndex = 0;
    private List<BorderPhase> phases = new ArrayList<>();

    private double currentCenterX = 0;
    private double currentCenterZ = 0;
    private double finalX;
    private double finalZ;

    private BukkitTask warnTask;
    private BukkitTask countdownTask;
    private BukkitTask shrinkTask;

    public BorderManager(UHCTHBorder plugin) {
        this.plugin = plugin;
    }

    public List<BorderPhase> getPhases()  { return phases; }
    public int getCurrentPhaseIndex()     { return currentPhaseIndex; }
    public UHCTHBorder getPlugin()        { return plugin; }
    public boolean isRunning()            { return running; }

    // =============================================
    //   START / STOP
    // =============================================

    public void start() {
        if (running) {
            plugin.getLogger().warning("Border is already running!");
            return;
        }

        loadConfig();
        if (phases.isEmpty()) {
            plugin.getLogger().severe("ไม่มี phase ใน config! ยกเลิกการเริ่ม");
            return;
        }

        World world = getWorld();
        if (world == null) return;

        WorldBorder border = world.getWorldBorder();
        border.setCenter(currentCenterX, currentCenterZ);
        border.setSize(phases.get(0).getBorderSize());
        border.setDamageAmount(plugin.getConfig().getDouble("damage-per-second", 0.5));
        border.setDamageBuffer(plugin.getConfig().getDouble("damage-buffer", 5.0));

        running = true;
        currentPhaseIndex = 0;

        showTitle("§a⚔ Battle Royale Border", "§eBorder เริ่มต้นแล้ว! ระวังตัวด้วย!");
        broadcast("§a[Border] §fระบบ Border เริ่มทำงานแล้ว! §7(" + phases.size() + " phases)");
        plugin.getLogger().info("Border started! Total phases: " + phases.size());

        schedulePhaseWarning();
    }

    public void stop() {
        running = false;
        cancelAllTasks();
        broadcast("§c[Border] ระบบ Border ถูกหยุดแล้ว");
        plugin.getLogger().info("Border stopped.");
    }

    // =============================================
    //   PHASE SCHEDULING
    // =============================================

    private void schedulePhaseWarning() {
        if (!running) return;

        BorderPhase phase = phases.get(currentPhaseIndex);
        boolean isLast = (currentPhaseIndex == phases.size() - 1);

        double targetX = isLast ? finalX : randomOffset(currentCenterX, phase.getRandomRadius());
        double targetZ = isLast ? finalZ : randomOffset(currentCenterZ, phase.getRandomRadius());

        int warnSec = phase.getWarnSec();
        long waitTicks = Math.max(0L, (long)(phase.getDurationSec() - warnSec) * 20L);

        cancelTask(warnTask);
        warnTask = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!running) return;

            int phaseNum = currentPhaseIndex + 1;
            broadcast("§e[Border] §fPhase §b" + phaseNum + " §f→ Border จะย้ายใน §c" + warnSec + " §fวินาที!");
            broadcast("§7  จุดใหม่: §fX=" + (int)targetX + "  Z=" + (int)targetZ
                    + "  §7| ขนาด: §e" + (int)phase.getBorderSize() + " §7บล็อก");

            startCountdown(warnSec, () -> executePhase(phase, targetX, targetZ, isLast));

        }, waitTicks);
    }

    private void executePhase(BorderPhase phase, double targetX, double targetZ, boolean isLast) {
        if (!running) return;

        World world = getWorld();
        if (world == null) return;

        WorldBorder border = world.getWorldBorder();

        double startX    = currentCenterX;
        double startZ    = currentCenterZ;
        double startSize = border.getSize();
        double endSize   = phase.getBorderSize();
        int totalTicks = Math.max(1, phase.getShrinkSpeedSec() * 10);

        int phaseNum = currentPhaseIndex + 1;
        showTitle("§c⚠ Border กำลังย้าย!", "§fPhase §b" + phaseNum + " §f| ขนาด §e" + (int)endSize + " §fบล็อก");
        plugin.getLogger().info("Phase " + phaseNum + " → moving to "
                + (int)targetX + ", " + (int)targetZ
                + " | Size: " + (int)startSize + " → " + (int)endSize
                + " over " + phase.getShrinkSpeedSec() + "s");

        cancelTask(shrinkTask);
        final int[] tick = {0};

        shrinkTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!running) {
                cancelTask(shrinkTask);
                return;
            }

            tick[0]++;
            double t = Math.min(1.0, (double) tick[0] / totalTicks);

            // interpolate center และ size พร้อมกันทุก tick
            double cx = startX + (targetX - startX) * t;
            double cz = startZ + (targetZ - startZ) * t;
            double sz = startSize + (endSize - startSize) * t;

            border.setCenter(cx, cz);
            border.setSize(sz);

            if (tick[0] >= totalTicks) {
                cancelTask(shrinkTask);

                // ล็อคค่าสุดท้ายให้แน่นอน
                border.setCenter(targetX, targetZ);
                border.setSize(endSize);
                currentCenterX = targetX;
                currentCenterZ = targetZ;

                if (isLast) {
                    broadcast("§4§l[Border] §c§lPhase สุดท้าย! §fนี่คือจุดสิ้นสุด — สู้ให้ถึงที่สุด!");
                    running = false;
                    return;
                }

                currentPhaseIndex++;
                schedulePhaseWarning();
            }
        }, 0L, 2L);
    }

    // =============================================
    //   JUMP TO PHASE
    // =============================================

    public void jumpToPhase(int index) {
        if (!running) return;
        if (index < 0 || index >= phases.size()) return;

        cancelAllTasks();
        currentPhaseIndex = index;

        BorderPhase phase = phases.get(index);
        boolean isLast = (index == phases.size() - 1);
        double targetX = isLast ? finalX : randomOffset(currentCenterX, phase.getRandomRadius());
        double targetZ = isLast ? finalZ : randomOffset(currentCenterZ, phase.getRandomRadius());

        executePhase(phase, targetX, targetZ, isLast);
    }

    // =============================================
    //   COUNTDOWN
    // =============================================

    private void startCountdown(int seconds, Runnable onComplete) {
        cancelTask(countdownTask);
        final int[] remaining = {seconds};

        countdownTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!running) { cancelTask(countdownTask); return; }

            remaining[0]--;

            if (remaining[0] == 10) {
                broadcast("§e[Border] §fย้ายใน §e10 §fวินาที!");
            } else if (remaining[0] <= 5 && remaining[0] > 0) {
                broadcast("§c[Border] §fย้ายใน §c" + remaining[0] + " §fวินาที...");
                Bukkit.getOnlinePlayers().forEach(p ->
                        p.playSound(p.getLocation(), org.bukkit.Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 1f)
                );
            }

            if (remaining[0] <= 0) {
                cancelTask(countdownTask);
                onComplete.run();
            }
        }, 20L, 20L);
    }

    // =============================================
    //   RANDOM (Gaussian)
    // =============================================

    private double randomOffset(double current, double maxRadius) {
        if (maxRadius <= 0) return current;
        double offset = random.nextGaussian() * (maxRadius * 0.5);
        offset = Math.max(-maxRadius, Math.min(maxRadius, offset));
        return current + offset;
    }

    // =============================================
    //   STATUS
    // =============================================

    public String getStatus() {
        if (!running) return "§cหยุดทำงาน";
        World world = getWorld();
        if (world == null) return "§cหาโลกไม่เจอ";
        WorldBorder b = world.getWorldBorder();
        return "§aทำงานอยู่ §f| Phase §b" + (currentPhaseIndex + 1) + "§f/" + phases.size()
                + " | Center §f" + (int)b.getCenter().getX() + ", " + (int)b.getCenter().getZ()
                + " | ขนาด §e" + (int)b.getSize() + " §fบล็อก";
    }

    // =============================================
    //   CONFIG
    // =============================================

    public void loadConfig() {
        plugin.reloadConfig();

        currentCenterX = plugin.getConfig().getDouble("start-center.x", 0);
        currentCenterZ = plugin.getConfig().getDouble("start-center.z", 0);
        finalX = plugin.getConfig().getDouble("final-center.x", 200);
        finalZ = plugin.getConfig().getDouble("final-center.z", 500);

        phases = new ArrayList<>();
        List<?> rawList = plugin.getConfig().getList("phases");
        if (rawList == null || rawList.isEmpty()) {
            plugin.getLogger().severe("ไม่มี phases ใน config.yml!");
            return;
        }

        for (Object raw : rawList) {
            if (raw instanceof Map<?, ?> map) {
                phases.add(new BorderPhase(
                        toDouble(map.get("border-size"), 1000),
                        toInt(map.get("duration-sec"), 300),
                        toInt(map.get("shrink-speed"), 60),
                        toDouble(map.get("random-radius"), 200),
                        toInt(map.get("warn-sec"), 30)
                ));
            }
        }

        plugin.getLogger().info("โหลด " + phases.size() + " phases | จุดสุดท้าย X=" + (int)finalX + " Z=" + (int)finalZ);
    }

    // =============================================
    //   HELPERS
    // =============================================

    public void setStartCenter(double x, double z) {
        this.currentCenterX = x;
        this.currentCenterZ = z;
    }

    private World getWorld() {
        String name = plugin.getConfig().getString("world", "world");
        World w = Bukkit.getWorld(name);
        if (w == null) plugin.getLogger().severe("หาโลก '" + name + "' ไม่เจอ!");
        return w;
    }

    private void broadcast(String msg) { Bukkit.broadcastMessage(msg); }

    private void showTitle(String title, String sub) {
        Title t = Title.title(
                Component.text(title),
                Component.text(sub),
                Title.Times.times(Duration.ofMillis(300), Duration.ofSeconds(3), Duration.ofMillis(500))
        );
        Bukkit.getOnlinePlayers().forEach(p -> p.showTitle(t));
    }

    private void cancelAllTasks() {
        cancelTask(warnTask);
        cancelTask(countdownTask);
        cancelTask(shrinkTask);
    }

    private void cancelTask(BukkitTask task) {
        if (task != null && !task.isCancelled()) task.cancel();
    }

    private double toDouble(Object v, double def) { return v instanceof Number n ? n.doubleValue() : def; }
    private int toInt(Object v, int def)           { return v instanceof Number n ? n.intValue() : def; }
}