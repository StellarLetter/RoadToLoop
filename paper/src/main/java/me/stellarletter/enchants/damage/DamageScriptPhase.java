package me.stellarletter.enchants.damage;

/** 自定义伤害脚本的两个阶段：产生（攻击公式算出伤害）与结算（护甲/保护/吸收/扣血）。 */
public enum DamageScriptPhase {
    SETTLEMENT(
            "伤害结算脚本",
            "roadtoloop-damage.script",
            "/roadtoloop/damage-script-default.script"),
    PRODUCTION(
            "伤害产生脚本",
            "roadtoloop-damage-production.script",
            "/roadtoloop/damage-production-script-default.script");

    private final String displayName;
    private final String defaultFileName;
    private final String defaultResource;

    DamageScriptPhase(String displayName, String defaultFileName, String defaultResource) {
        this.displayName = displayName;
        this.defaultFileName = defaultFileName;
        this.defaultResource = defaultResource;
    }

    public String displayName() {
        return displayName;
    }

    public String defaultFileName() {
        return defaultFileName;
    }

    public String defaultResource() {
        return defaultResource;
    }
}
