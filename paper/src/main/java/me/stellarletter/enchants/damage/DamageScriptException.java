package me.stellarletter.enchants.damage;

/** 脚本编译或运行错误，带有出错位置（行/列从 1 开始，0 表示未知）。 */
public final class DamageScriptException extends Exception {
    private final int line;
    private final int column;

    public DamageScriptException(String message) {
        this(message, 0, 0);
    }

    public DamageScriptException(String message, int line, int column) {
        super(message);
        this.line = line;
        this.column = column;
    }

    public int line() {
        return line;
    }

    public int column() {
        return column;
    }

    public String describe() {
        if (line > 0) {
            return column > 0
                    ? "第 " + line + " 行第 " + column + " 列：" + getMessage()
                    : "第 " + line + " 行：" + getMessage();
        }
        return getMessage();
    }

    public DamageScriptException withPositionIfMissing(int newLine, int newColumn) {
        if (line > 0 || newLine <= 0) {
            return this;
        }
        return new DamageScriptException(getMessage(), newLine, newColumn);
    }
}
