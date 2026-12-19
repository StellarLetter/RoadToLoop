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
import java.util.Map;
import java.util.Objects;

/**
 * 伤害脚本文件的生命周期管理：首次生成默认文件、编译、热重载、保留最后一份有效脚本。
 * 只在服务端线程调用；program 本身用 volatile 发布，供伤害 mixin 读取。
 */
public final class DamageScriptManager {
    private static final DamageScriptManager INSTANCE = new DamageScriptManager();
    private static final String DEFAULT_SCRIPT_RESOURCE = "/roadtoloop/damage-script-default.script";
    private static final String DEFAULT_FILE_NAME = "roadtoloop-damage.script";
    private static final long MAX_FILE_SIZE = 256L * 1024L;
    private static final DamageScriptEngine ENGINE = new DamageScriptEngine();

    private Path file;
    private boolean enabled;
    private boolean hotReload;
    private byte[] lastSeenContent;
    private boolean fileMissing;
    private volatile DamageScriptEngine.CompiledScript program;
    private volatile String lastError;
    private volatile String lastRuntimeError;
    private volatile long loadedAtMillis;
    private volatile long revision;
    private long lastRuntimeLogMillis;

    DamageScriptManager() {
    }

    public static DamageScriptManager get() {
        return INSTANCE;
    }

    /** 启动或 /roadtoloop reload 时调用：按新配置解析路径、必要时释放默认脚本并强制重读。 */
    public synchronized void configure(Path configDir, boolean enabled, String fileSetting, boolean hotReload) {
        this.enabled = enabled;
        this.hotReload = hotReload;

        Path resolved;
        try {
            resolved = resolveScriptPath(configDir, fileSetting);
        } catch (RuntimeException e) {
            this.file = null;
            this.program = null;
            this.lastError = "伤害脚本路径无效：" + e.getMessage();
            ModInfo.LOGGER.error("Invalid damage script path '{}': {}", fileSetting, e.getMessage());
            return;
        }

        if (!Objects.equals(this.file, resolved)) {
            this.file = resolved;
            this.program = null;
            this.lastSeenContent = null;
            this.fileMissing = false;
            this.lastError = null;
            this.lastRuntimeError = null;
            this.loadedAtMillis = 0L;
            this.revision = 0L;
        }
        ensureFileAndReload();
    }

    /** 手动 /roadtoloop damage reload：文件不存在时重新生成默认脚本。 */
    public synchronized void reload() {
        ensureFileAndReload();
    }

    /** 服务端每 20 tick 调一次，自动检测脚本文件内容变化。 */
    public synchronized void tick() {
        if (!hotReload || !enabled || file == null) {
            return;
        }
        if (!Files.isRegularFile(file)) {
            if (!fileMissing) {
                fileMissing = true;
                ModInfo.LOGGER.warn("Damage script file is missing: {} (keeping the last valid script)", file);
            }
            return;
        }
        fileMissing = false;
        try {
            byte[] content = readScriptFile(file);
            if (lastSeenContent != null && Arrays.equals(lastSeenContent, content)) {
                return;
            }
            compileAndSwap(content);
        } catch (IOException e) {
            String message = "无法读取伤害脚本：" + e.getMessage();
            if (!Objects.equals(lastError, message)) {
                lastError = message;
                ModInfo.LOGGER.error("Unable to read damage script {}: {}", file, e.getMessage());
            }
        }
    }

    public boolean isActive() {
        return enabled && program != null;
    }

    public DamageScriptEngine.CompiledScript currentProgram() {
        return enabled ? program : null;
    }

    public DamageScriptResult evaluate(
            Map<String, Object> variables,
            Map<String, DamageScriptFunction> functions) throws DamageScriptException {
        DamageScriptEngine.CompiledScript current = currentProgram();
        if (current == null) {
            throw new DamageScriptException("伤害脚本未启用或尚未成功加载");
        }
        return ENGINE.execute(current, variables, functions, ModInfo.LOGGER::info);
    }

    public synchronized void recordRuntimeFailure(DamageScriptException error) {
        lastRuntimeError = error.describe();
        long now = System.currentTimeMillis();
        if (now - lastRuntimeLogMillis >= 5_000L) {
            lastRuntimeLogMillis = now;
            ModInfo.LOGGER.error("Damage script runtime error: {}", error.describe());
        }
    }

    public DamageScriptStatus status() {
        return new DamageScriptStatus(
                enabled,
                hotReload,
                program != null,
                fileMissing,
                file == null ? "" : file.toString(),
                revision,
                loadedAtMillis,
                lastError,
                lastRuntimeError);
    }

    private void ensureFileAndReload() {
        if (file == null) {
            return;
        }
        try {
            if (!Files.isRegularFile(file)) {
                writeDefaultFile();
                ModInfo.LOGGER.info("Generated default damage script at {}", file);
            }
            byte[] content = readScriptFile(file);
            fileMissing = false;
            compileAndSwap(content);
        } catch (IOException e) {
            lastError = "无法读取或生成伤害脚本：" + e.getMessage();
            ModInfo.LOGGER.error("Unable to load damage script {}: {}", file, e.getMessage());
        }
    }

    private void compileAndSwap(byte[] content) {
        lastSeenContent = content;
        try {
            String source = new String(content, StandardCharsets.UTF_8);
            if (!source.isEmpty() && source.charAt(0) == '\uFEFF') {
                source = source.substring(1);
            }
            DamageScriptEngine.CompiledScript compiled = ENGINE.compile(source);
            this.program = compiled;
            this.revision++;
            this.loadedAtMillis = System.currentTimeMillis();
            this.lastError = null;
            this.lastRuntimeError = null;
            ModInfo.LOGGER.info("Loaded damage script {} (revision {})", file, revision);
        } catch (DamageScriptException e) {
            this.lastError = e.describe();
            ModInfo.LOGGER.error("Failed to load damage script {}: {}", file, e.describe());
        }
    }

    private static byte[] readScriptFile(Path path) throws IOException {
        long size = Files.size(path);
        if (size > MAX_FILE_SIZE) {
            throw new IOException("文件超过 " + MAX_FILE_SIZE + " 字节上限");
        }
        return Files.readAllBytes(path);
    }

    private void writeDefaultFile() throws IOException {
        if (Files.exists(file)) {
            return;
        }
        Path parent = file.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        byte[] defaults;
        try (InputStream in = DamageScriptManager.class.getResourceAsStream(DEFAULT_SCRIPT_RESOURCE)) {
            if (in == null) {
                throw new IOException("缺少内置默认脚本资源 " + DEFAULT_SCRIPT_RESOURCE);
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

    private static Path resolveScriptPath(Path configDir, String fileSetting) {
        String value = fileSetting == null ? "" : fileSetting.trim();
        if (value.isEmpty()) {
            value = DEFAULT_FILE_NAME;
        }
        Path path = Path.of(value);
        if (!path.isAbsolute()) {
            if (configDir != null) {
                path = configDir.resolve(path);
            }
        }
        return path.toAbsolutePath().normalize();
    }
}
