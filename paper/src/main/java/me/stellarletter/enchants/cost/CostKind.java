package me.stellarletter.enchants.cost;

/**
 * 代价（幕布·代价）里会作用在玩家身上的“药水”效果。
 *
 * <p>与 {@link me.stellarletter.enchants.potion.PotionKind} 不同，这些状态是永久性的：
 * 不会因为死亡、喝牛奶、{@code /effect clear} 或重新登入而消失。状态本身保存在
 * {@link me.stellarletter.enchants.cost.CostAttachments#STATUS} 里，效果由
 * {@link CostStatusManager} 每刻结算。</p>
 */
public enum CostKind {
    ETERNAL_WEAKNESS("eternal_weakness", "永恒虚弱", false),
    HEAVINESS("heaviness", "沉重", false),
    SCORCH("scorch", "灼烧", true),
    DECAY("decay", "衰败", false),
    APHASIA("aphasia", "失语", false),
    MIND_DAMAGE("mind_damage", "心灵损伤", false),
    LIFE_DRAIN("life_drain", "生命枯竭", true),
    AMNESIA("amnesia", "失忆", false),
    FORGETTING_CURSE("forgetting_curse", "遗忘诅咒", false),
    LONELINESS_CURSE("loneliness_curse", "孤独诅咒", true);

    private final String id;
    private final String zhName;
    private final boolean usesLevel;

    CostKind(String id, String zhName, boolean usesLevel) {
        this.id = id;
        this.zhName = zhName;
        this.usesLevel = usesLevel;
    }

    public String id() {
        return id;
    }

    /** 中文短名（在管理员命令与回退文本里使用，不依赖客户端语言文件）。 */
    public String zhName() {
        return zhName;
    }

    /** 是否区分等级；不区分等级的效果等级恒为 1。 */
    public boolean usesLevel() {
        return usesLevel;
    }

    public static CostKind byId(String id) {
        for (CostKind kind : values()) {
            if (kind.id.equals(id)) {
                return kind;
            }
        }
        return null;
    }
}
