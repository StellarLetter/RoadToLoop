package me.stellarletter.enchants.damage;

/** /roadtoloop damage status 使用的状态快照。 */
public record DamageScriptStatus(
        boolean enabled,
        boolean hotReload,
        boolean loaded,
        boolean fileMissing,
        String file,
        long revision,
        long loadedAtMillis,
        String lastError,
        String lastRuntimeError) {
}
