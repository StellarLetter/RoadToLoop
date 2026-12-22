package me.stellarletter.enchants.damage;

import me.stellarletter.enchants.damage.DamageScriptParser.Program;

import java.util.Map;
import java.util.function.Consumer;

/** 伤害脚本的编译与执行入口。 */
public final class DamageScriptEngine {
    /** 单次结算允许执行的语句步数上限，用来阻止死循环。 */
    public static final int DEFAULT_MAX_STEPS = 100_000;

    private final int maxSteps;

    public DamageScriptEngine() {
        this(DEFAULT_MAX_STEPS);
    }

    public DamageScriptEngine(int maxSteps) {
        this.maxSteps = maxSteps;
    }

    public CompiledScript compile(String source) throws DamageScriptException {
        return new CompiledScript(DamageScriptParser.parse(source), source == null ? 0 : source.length());
    }

    /** 伤害结算脚本的输出：final_damage（必填）与 absorbed_damage（可选）。 */
    public DamageScriptResult execute(
            CompiledScript script,
            Map<String, Object> variables,
            Map<String, DamageScriptFunction> functions,
            Consumer<String> logger) throws DamageScriptException {
        Map<String, Object> environment = run(script, variables, functions, logger);

        double finalDamage = requireOutput(environment, "final_damage", true);
        double absorbedDamage = requireOutput(environment, "absorbed_damage", false);
        return new DamageScriptResult(finalDamage, absorbedDamage);
    }

    /** 伤害产生脚本的输出：produced_damage（必填）。 */
    public double executeProduction(
            CompiledScript script,
            Map<String, Object> variables,
            Map<String, DamageScriptFunction> functions,
            Consumer<String> logger) throws DamageScriptException {
        Map<String, Object> environment = run(script, variables, functions, logger);
        return requireOutput(environment, "produced_damage", true);
    }

    private Map<String, Object> run(
            CompiledScript script,
            Map<String, Object> variables,
            Map<String, DamageScriptFunction> functions,
            Consumer<String> logger) throws DamageScriptException {
        if (script == null) {
            throw new DamageScriptException("伤害脚本尚未加载");
        }
        DamageScriptInterpreter interpreter = new DamageScriptInterpreter(
                script.program(), variables, functions, maxSteps, logger);
        return interpreter.run();
    }

    private double requireOutput(Map<String, Object> environment, String name, boolean required)
            throws DamageScriptException {
        if (!environment.containsKey(name)) {
            if (!required) {
                return 0.0D;
            }
            throw new DamageScriptException("脚本没有设置必需的输出变量 '" + name + "'");
        }
        Object value = environment.get(name);
        if (!(value instanceof Double number)) {
            throw new DamageScriptException("输出变量 '" + name + "' 必须是数字，但得到 " + typeName(value));
        }
        if (!Double.isFinite(number) || number < 0.0D) {
            throw new DamageScriptException("输出变量 '" + name + "' 必须是非负有限数字");
        }
        if (number > Float.MAX_VALUE) {
            throw new DamageScriptException("输出变量 '" + name + "' 超过单次伤害可表示的范围");
        }
        return number;
    }

    private static String typeName(Object value) {
        if (value == null) {
            return "None";
        }
        if (value instanceof Double) {
            return "数字";
        }
        if (value instanceof Boolean) {
            return "布尔值";
        }
        if (value instanceof String) {
            return "字符串";
        }
        if (value instanceof java.util.List<?>) {
            return "列表";
        }
        if (value instanceof Map<?, ?>) {
            return "字典";
        }
        if (value instanceof DamageScriptFunction) {
            return "函数";
        }
        return value.getClass().getSimpleName();
    }

    /** 编译后的不可变脚本。 */
    public static final class CompiledScript {
        private final Program program;
        private final int sourceLength;

        private CompiledScript(Program program, int sourceLength) {
            this.program = program;
            this.sourceLength = sourceLength;
        }

        Program program() {
            return program;
        }

        public int sourceLength() {
            return sourceLength;
        }

        public int statementCount() {
            return program.statements().size();
        }
    }
}
