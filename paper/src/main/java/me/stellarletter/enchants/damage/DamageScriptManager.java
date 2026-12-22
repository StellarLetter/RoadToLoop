package me.stellarletter.enchants.damage;

import me.stellarletter.enchants.ModInfo;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * 伤害脚本文件的生命周期管理：首次生成默认文件、编译、热重载、保留最后一份有效脚本。
 * 产生与结算两个阶段各自独立（文件、开关、版本、错误），共享热重载开关。
 * 只在服务端线程调用；program 本身用 volatile 发布，供伤害 mixin 读取。
 */
public final class DamageScriptManager {
    private static final DamageScriptManager INSTANCE = new DamageScriptManager();
    private static final long MAX_FILE_SIZE = 256L * 1024L;
    private static final DamageScriptEngine ENGINE = new DamageScriptEngine();

    private final Map<DamageScriptPhase, Slot> slots = new EnumMap<>(DamageScriptPhase.class);
    private boolean hotReload;

    DamageScriptManager() {
        for (DamageScriptPhase phase : DamageScriptPhase.values()) {
            slots.put(phase, new Slot());
        }
    }

    public static DamageScriptManager get() {
        return INSTANCE;
    }

    /** 启动或 /roadtoloop reload 时调用：按新配置解析路径、必要时释放默认脚本并强制重读。 */
    public synchronized void configure(
            Path configDir,
            boolean settlementEnabled,
            String settlementFile,
            boolean productionEnabled,
            String productionFile,
            boolean hotReload) {
        this.hotReload = hotReload;
        configureSlot(DamageScriptPhase.SETTLEMENT, configDir, settlementEnabled, settlementFile);
        configureSlot(DamageScriptPhase.PRODUCTION, configDir, productionEnabled, productionFile);
    }

    private void configureSlot(DamageScriptPhase phase, Path configDir, boolean enabled, String fileSetting) {
        Slot slot = slots.get(phase);
        slot.enabled = enabled;
        Path resolved;
        try {
            resolved = resolveScriptPath(configDir, fileSetting, phase.defaultFileName());
        } catch (RuntimeException e) {
            slot.file = null;
            slot.program = null;
            slot.lastError = phase.displayName() + "路径无效：" + e.getMessage();
            ModInfo.LOGGER.error("Invalid {} path '{}': {}", phase.displayName(), fileSetting, e.getMessage());
            return;
        }
        if (!Objects.equals(slot.file, resolved)) {
            slot.file = resolved;
            slot.program = null;
            slot.lastSeenContent = null;
            slot.fileMissing = false;
            slot.lastError = null;
            slot.lastRuntimeError = null;
            slot.loadedAtMillis = 0L;
            slot.revision = 0L;
        }
        ensureFileAndReload(phase, slot);
    }

    /** 手动 /roadtoloop damage reload：文件不存在时重新生成默认脚本。 */
    public synchronized void reload() {
        for (DamageScriptPhase phase : DamageScriptPhase.values()) {
            ensureFileAndReload(phase, slots.get(phase));
        }
    }

    /** 服务端每 20 tick 调一次，自动检测两个脚本文件的内容变化。 */
    public synchronized void tick() {
        if (!hotReload) {
            return;
        }
        for (DamageScriptPhase phase : DamageScriptPhase.values()) {
            tickSlot(phase, slots.get(phase));
        }
    }

    private void tickSlot(DamageScriptPhase phase, Slot slot) {
        if (!slot.enabled || slot.file == null) {
            return;
        }
        if (!Files.isRegularFile(slot.file)) {
            if (!slot.fileMissing) {
                slot.fileMissing = true;
                ModInfo.LOGGER.warn("{} file is missing: {} (keeping the last valid script)",
                        phase.displayName(), slot.file);
            }
            return;
        }
        slot.fileMissing = false;
        try {
            byte[] content = readScriptFile(slot.file);
            if (slot.lastSeenContent != null && Arrays.equals(slot.lastSeenContent, content)) {
                return;
            }
            compileAndSwap(phase, slot, content);
        } catch (IOException e) {
            String message = "无法读取" + phase.displayName() + "：" + e.getMessage();
            if (!Objects.equals(slot.lastError, message)) {
                slot.lastError = message;
                ModInfo.LOGGER.error("Unable to read {} {}: {}", phase.displayName(), slot.file, e.getMessage());
            }
        }
    }

    public boolean isActive(DamageScriptPhase phase) {
        Slot slot = slots.get(phase);
        return slot.enabled && slot.program != null;
    }

    public DamageScriptEngine.CompiledScript currentProgram(DamageScriptPhase phase) {
        Slot slot = slots.get(phase);
        return slot.enabled ? slot.program : null;
    }

    public DamageScriptResult evaluate(
            Map<String, Object> variables,
            Map<String, DamageScriptFunction> functions) throws DamageScriptException {
        DamageScriptEngine.CompiledScript current = currentProgram(DamageScriptPhase.SETTLEMENT);
        if (current == null) {
            throw new DamageScriptException("伤害结算脚本未启用或尚未成功加载");
        }
        return ENGINE.execute(current, variables, functions, ModInfo.LOGGER::info);
    }

    public double evaluateProduction(
            Map<String, Object> variables,
            Map<String, DamageScriptFunction> functions) throws DamageScriptException {
        DamageScriptEngine.CompiledScript current = currentProgram(DamageScriptPhase.PRODUCTION);
        if (current == null) {
            throw new DamageScriptException("伤害产生脚本未启用或尚未成功加载");
        }
        return ENGINE.executeProduction(current, variables, functions, ModInfo.LOGGER::info);
    }

    public synchronized void recordRuntimeFailure(DamageScriptPhase phase, DamageScriptException error) {
        Slot slot = slots.get(phase);
        slot.lastRuntimeError = error.describe();
        long now = System.currentTimeMillis();
        if (now - slot.lastRuntimeLogMillis >= 5_000L) {
            slot.lastRuntimeLogMillis = now;
            ModInfo.LOGGER.error("{} runtime error: {}", phase.displayName(), error.describe());
        }
    }

    public DamageScriptStatus status(DamageScriptPhase phase) {
        Slot slot = slots.get(phase);
        return new DamageScriptStatus(
                slot.enabled,
                hotReload,
                slot.program != null,
                slot.fileMissing,
                slot.file == null ? "" : slot.file.toString(),
                slot.revision,
                slot.loadedAtMillis,
                slot.lastError,
                slot.lastRuntimeError);
    }

    private void ensureFileAndReload(DamageScriptPhase phase, Slot slot) {
        if (slot.file == null) {
            return;
        }
        try {
            if (!Files.isRegularFile(slot.file)) {
                writeDefaultFile(phase, slot.file);
                ModInfo.LOGGER.info("Generated default {} at {}", phase.displayName(), slot.file);
            }
            byte[] content = readScriptFile(slot.file);
            slot.fileMissing = false;
            compileAndSwap(phase, slot, content);
        } catch (IOException e) {
            slot.lastError = "无法读取或生成" + phase.displayName() + "：" + e.getMessage();
            ModInfo.LOGGER.error("Unable to load {} {}: {}", phase.displayName(), slot.file, e.getMessage());
        }
    }

    private void compileAndSwap(DamageScriptPhase phase, Slot slot, byte[] content) {
        slot.lastSeenContent = content;
        try {
            String source = new String(content, StandardCharsets.UTF_8);
            if (!source.isEmpty() && source.charAt(0) == '\uFEFF') {
                source = source.substring(1);
            }
            DamageScriptEngine.CompiledScript compiled = ENGINE.compile(source);
            slot.program = compiled;
            slot.revision++;
            slot.loadedAtMillis = System.currentTimeMillis();
            slot.lastError = null;
            slot.lastRuntimeError = null;
            ModInfo.LOGGER.info("Loaded {} {} (revision {})", phase.displayName(), slot.file, slot.revision);
        } catch (DamageScriptException e) {
            slot.lastError = e.describe();
            ModInfo.LOGGER.error("Failed to load {} {}: {}",
                    phase.displayName(), slot.file, e.describe());
        }
    }

    private static byte[] readScriptFile(Path path) throws IOException {
        long size = Files.size(path);
        if (size > MAX_FILE_SIZE) {
            throw new IOException("文件超过 " + MAX_FILE_SIZE + " 字节上限");
        }
        return Files.readAllBytes(path);
    }

    private static void writeDefaultFile(DamageScriptPhase phase, Path file) throws IOException {
        if (Files.exists(file)) {
            return;
        }
        Path parent = file.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        byte[] defaults;
        try (InputStream in = DamageScriptManager.class.getResourceAsStream(phase.defaultResource())) {
            if (in == null) {
                throw new IOException("缺少内置默认脚本资源 " + phase.defaultResource());
            }
            defaults = in.readAllBytes();
        }
        try (OutputStream out = Files.newOutputStream(file, StandardOpenOption.CREATE_NEW,
                StandardOpenOption.WRITE)) {
            out.write(defaults);
        } catch (java.nio.file.FileAlreadyExistsException ignored) {
            // 另一个线程或启动流程已经生成，直接使用现有文件。
        }
    }

    private static Path resolveScriptPath(Path configDir, String fileSetting, String defaultFileName) {
        String value = fileSetting == null ? "" : fileSetting.trim();
        if (value.isEmpty()) {
            value = defaultFileName;
        }
        Path path = Path.of(value);
        if (!path.isAbsolute()) {
            if (configDir != null) {
                path = configDir.resolve(path);
            }
        }
        return path.toAbsolutePath().normalize();
    }

    private static final class Slot {
        private Path file;
        private boolean enabled;
        private byte[] lastSeenContent;
        private boolean fileMissing;
        private volatile DamageScriptEngine.CompiledScript program;
        private volatile String lastError;
        private volatile String lastRuntimeError;
        private volatile long loadedAtMillis;
        private volatile long revision;
        private long lastRuntimeLogMillis;
    }
}
