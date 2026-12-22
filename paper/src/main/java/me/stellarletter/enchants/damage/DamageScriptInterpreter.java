package me.stellarletter.enchants.damage;

import me.stellarletter.enchants.damage.DamageScriptParser.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 脚本执行器。所有数字统一使用 Double；循环由“每条语句消耗一步”的上限保护，
 * 脚本无法调用 Java 反射、文件或任意游戏对象，只能使用宿主提供的纯数据快照与函数。
 */
final class DamageScriptInterpreter {
    private static final int MAX_LOG_MESSAGES = 20;
    private static final int MAX_CONTAINER_ELEMENTS = 1_000_000;

    private final Program program;
    private final int maxSteps;
    private final Consumer<String> logger;
    private final Map<String, Object> environment;
    private int steps;
    private int loopDepth;
    private int logMessages;

    DamageScriptInterpreter(
            Program program,
            Map<String, Object> variables,
            Map<String, DamageScriptFunction> functions,
            int maxSteps,
            Consumer<String> logger) {
        this.program = program;
        this.maxSteps = Math.max(1, maxSteps);
        this.logger = logger != null ? logger : message -> {
        };
        this.environment = new LinkedHashMap<>();
        registerBuiltins();
        if (variables != null) {
            this.environment.putAll(variables);
        }
        if (functions != null) {
            this.environment.putAll(functions);
        }
    }

    Map<String, Object> run() throws DamageScriptException {
        for (Stmt statement : program.statements()) {
            executeStatement(statement);
        }
        return environment;
    }

    private void registerBuiltins() {
        environment.put("min", (DamageScriptFunction) this::builtinMin);
        environment.put("max", (DamageScriptFunction) this::builtinMax);
        environment.put("abs", (DamageScriptFunction) this::builtinAbs);
        environment.put("floor", (DamageScriptFunction) this::builtinFloor);
        environment.put("ceil", (DamageScriptFunction) this::builtinCeil);
        environment.put("round", (DamageScriptFunction) this::builtinRound);
        environment.put("sqrt", (DamageScriptFunction) this::builtinSqrt);
        environment.put("pow", (DamageScriptFunction) this::builtinPow);
        environment.put("clamp", (DamageScriptFunction) this::builtinClamp);
        environment.put("len", (DamageScriptFunction) this::builtinLen);
        environment.put("range", (DamageScriptFunction) this::builtinRange);
        environment.put("int", (DamageScriptFunction) this::builtinInt);
        environment.put("float", (DamageScriptFunction) this::builtinFloat);
        environment.put("str", (DamageScriptFunction) this::builtinStr);
        environment.put("bool", (DamageScriptFunction) this::builtinBool);
        environment.put("sum", (DamageScriptFunction) this::builtinSum);
        environment.put("log", (DamageScriptFunction) this::builtinLog);
        environment.put("print", (DamageScriptFunction) this::builtinLog);
    }

    private void executeStatement(Stmt statement) throws DamageScriptException {
        if (++steps > maxSteps) {
            throw new DamageScriptException("脚本执行步数超过上限 " + maxSteps + "，可能存在死循环或过大的循环",
                    statement.line(), statement.column());
        }
        try {
            if (statement instanceof AssignStmt assign) {
                environment.put(assign.name(), evaluate(assign.value()));
            } else if (statement instanceof AugAssignStmt assign) {
                executeAugAssign(assign);
            } else if (statement instanceof ExprStmt expr) {
                evaluate(expr.expression());
            } else if (statement instanceof IfStmt ifStmt) {
                executeIf(ifStmt);
            } else if (statement instanceof ForStmt forStmt) {
                executeFor(forStmt);
            } else if (statement instanceof WhileStmt whileStmt) {
                executeWhile(whileStmt);
            } else if (statement instanceof BreakStmt breakStmt) {
                if (loopDepth == 0) {
                    throw new DamageScriptException("break 只能出现在循环内", breakStmt.line(), breakStmt.column());
                }
                throw BreakSignal.INSTANCE;
            } else if (statement instanceof ContinueStmt continueStmt) {
                if (loopDepth == 0) {
                    throw new DamageScriptException("continue 只能出现在循环内",
                            continueStmt.line(), continueStmt.column());
                }
                throw ContinueSignal.INSTANCE;
            } else if (statement instanceof PassStmt) {
                // 单独一条空语句，消耗一步用于限制死循环。
            } else {
                throw new DamageScriptException("未知语句", statement.line(), statement.column());
            }
        } catch (DamageScriptException e) {
            throw e.withPositionIfMissing(statement.line(), statement.column());
        }
    }

    private void executeAugAssign(AugAssignStmt assign) throws DamageScriptException {
        if (!environment.containsKey(assign.name())) {
            throw new DamageScriptException("变量 '" + assign.name() + "' 还没有定义");
        }
        Object left = environment.get(assign.name());
        Object right = evaluate(assign.value());
        String operator = assign.operator().substring(0, assign.operator().length() - 1);
        environment.put(assign.name(), binary(operator, left, right));
    }

    private void executeIf(IfStmt ifStmt) throws DamageScriptException {
        for (Branch branch : ifStmt.branches()) {
            if (truthy(evaluate(branch.condition()))) {
                executeBlock(branch.body());
                return;
            }
        }
        executeBlock(ifStmt.elseBody());
    }

    private void executeFor(ForStmt forStmt) throws DamageScriptException {
        Object iterable = evaluate(forStmt.iterable());
        List<Object> values = iterate(iterable, "for");
        loopDepth++;
        try {
            for (Object value : values) {
                environment.put(forStmt.name(), value);
                try {
                    executeBlock(forStmt.body());
                } catch (ContinueSignal ignored) {
                    // 继续下一次循环
                } catch (BreakSignal ignored) {
                    break;
                }
            }
        } finally {
            loopDepth--;
        }
    }

    private void executeWhile(WhileStmt whileStmt) throws DamageScriptException {
        loopDepth++;
        try {
            while (truthy(evaluate(whileStmt.condition()))) {
                try {
                    executeBlock(whileStmt.body());
                } catch (ContinueSignal ignored) {
                    // 继续下一轮
                } catch (BreakSignal ignored) {
                    break;
                }
            }
        } finally {
            loopDepth--;
        }
    }

    private void executeBlock(List<Stmt> block) throws DamageScriptException {
        for (Stmt statement : block) {
            executeStatement(statement);
        }
    }

    private Object evaluate(Expr expression) throws DamageScriptException {
        if (expression instanceof NumberExpr number) {
            return number.value();
        }
        if (expression instanceof StringExpr string) {
            return string.value();
        }
        if (expression instanceof BoolExpr bool) {
            return bool.value();
        }
        if (expression instanceof NoneExpr) {
            return null;
        }
        if (expression instanceof VarExpr variable) {
            if (!environment.containsKey(variable.name())) {
                throw new DamageScriptException("未定义的名称 '" + variable.name() + "'");
            }
            return environment.get(variable.name());
        }
        if (expression instanceof ListExpr list) {
            List<Object> values = new ArrayList<>(list.elements().size());
            for (Expr element : list.elements()) {
                values.add(evaluate(element));
            }
            return values;
        }
        if (expression instanceof DictExpr dict) {
            Map<Object, Object> values = new LinkedHashMap<>();
            for (DictEntry entry : dict.entries()) {
                Object key = evaluate(entry.key());
                if (!(key instanceof String || key instanceof Double || key instanceof Boolean || key == null)) {
                    throw new DamageScriptException("字典的键必须是字符串、数字、布尔值或 None");
                }
                values.put(key, evaluate(entry.value()));
            }
            return values;
        }
        if (expression instanceof UnaryExpr unary) {
            Object value = evaluate(unary.operand());
            if ("not".equals(unary.operator())) {
                return !truthy(value);
            }
            double number = numberValue(value, "一元运算符 '" + unary.operator() + "'");
            return "-".equals(unary.operator()) ? -number : number;
        }
        if (expression instanceof BinaryExpr binary) {
            Object left = evaluate(binary.left());
            Object right = evaluate(binary.right());
            return binary(binary.operator(), left, right);
        }
        if (expression instanceof LogicalExpr logical) {
            Object left = evaluate(logical.left());
            if ("and".equals(logical.operator())) {
                return truthy(left) ? evaluate(logical.right()) : left;
            }
            return truthy(left) ? left : evaluate(logical.right());
        }
        if (expression instanceof CompareExpr compare) {
            Object left = evaluate(compare.first());
            for (int i = 0; i < compare.operators().size(); i++) {
                Object right = evaluate(compare.rights().get(i));
                if (!compareValues(compare.operators().get(i), left, right)) {
                    return false;
                }
                left = right;
            }
            return true;
        }
        if (expression instanceof ConditionalExpr conditional) {
            return truthy(evaluate(conditional.condition()))
                    ? evaluate(conditional.ifTrue())
                    : evaluate(conditional.ifFalse());
        }
        if (expression instanceof AttributeExpr attribute) {
            Object object = evaluate(attribute.object());
            if (!(object instanceof Map<?, ?> map)) {
                throw new DamageScriptException("无法读取属性 '" + attribute.name() + "'：对象不是字典");
            }
            if (!map.containsKey(attribute.name())) {
                throw new DamageScriptException("属性 '" + attribute.name() + "' 不存在");
            }
            return map.get(attribute.name());
        }
        if (expression instanceof IndexExpr index) {
            Object object = evaluate(index.object());
            Object key = evaluate(index.index());
            if (object instanceof List<?> list) {
                int position = listIndex(key, list.size());
                return list.get(position);
            }
            if (object instanceof String string) {
                int position = listIndex(key, string.length());
                return String.valueOf(string.charAt(position));
            }
            if (object instanceof Map<?, ?> map) {
                if (!map.containsKey(key)) {
                    throw new DamageScriptException("字典中没有键 " + formatValue(key));
                }
                return map.get(key);
            }
            throw new DamageScriptException("无法索引 " + typeName(object));
        }
        if (expression instanceof CallExpr call) {
            Object callee = evaluate(call.callee());
            if (!(callee instanceof DamageScriptFunction function)) {
                throw new DamageScriptException("被调用的对象不是函数： " + typeName(callee));
            }
            List<Object> arguments = new ArrayList<>(call.arguments().size());
            for (Expr argument : call.arguments()) {
                arguments.add(evaluate(argument));
            }
            try {
                return function.call(arguments);
            } catch (DamageScriptException e) {
                throw e;
            } catch (RuntimeException e) {
                throw new DamageScriptException("函数调用失败：" + e.getMessage());
            }
        }
        throw new DamageScriptException("无法求值的表达式");
    }

    private int listIndex(Object key, int size) throws DamageScriptException {
        long index = requireInteger(key, "索引");
        if (index < 0) {
            index += size;
        }
        if (index < 0 || index >= size) {
            throw new DamageScriptException("索引越界：" + index + "（长度 " + size + "）");
        }
        return (int) index;
    }

    private boolean compareValues(String operator, Object left, Object right) throws DamageScriptException {
        return switch (operator) {
            case "==" -> valuesEqual(left, right);
            case "!=" -> !valuesEqual(left, right);
            case "in" -> contains(right, left);
            case "not in" -> !contains(right, left);
            case "<" -> ordered(left, right) < 0;
            case "<=" -> ordered(left, right) <= 0;
            case ">" -> ordered(left, right) > 0;
            case ">=" -> ordered(left, right) >= 0;
            default -> throw new DamageScriptException("不支持的比较运算符 '" + operator + "'");
        };
    }

    private int ordered(Object left, Object right) throws DamageScriptException {
        if (left instanceof Double a && right instanceof Double b) {
            return Double.compare(a, b);
        }
        if (left instanceof String a && right instanceof String b) {
            return a.compareTo(b);
        }
        throw new DamageScriptException("无法比较 " + typeName(left) + " 和 " + typeName(right));
    }

    private boolean valuesEqual(Object left, Object right) {
        if (left == right) {
            return true;
        }
        if (left == null || right == null) {
            return false;
        }
        if (left instanceof Double a && right instanceof Double b) {
            return a.doubleValue() == b.doubleValue();
        }
        if (left instanceof String a && right instanceof String b) {
            return a.equals(b);
        }
        if (left instanceof Boolean a && right instanceof Boolean b) {
            return a.equals(b);
        }
        if (left instanceof List<?> a && right instanceof List<?> b) {
            if (a.size() != b.size()) {
                return false;
            }
            for (int i = 0; i < a.size(); i++) {
                if (!valuesEqual(a.get(i), b.get(i))) {
                    return false;
                }
            }
            return true;
        }
        if (left instanceof Map<?, ?> a && right instanceof Map<?, ?> b) {
            if (a.size() != b.size()) {
                return false;
            }
            for (Map.Entry<?, ?> entry : a.entrySet()) {
                if (!b.containsKey(entry.getKey()) || !valuesEqual(entry.getValue(), b.get(entry.getKey()))) {
                    return false;
                }
            }
            return true;
        }
        return false;
    }

    private boolean contains(Object container, Object item) throws DamageScriptException {
        if (container instanceof String string) {
            if (!(item instanceof String part)) {
                throw new DamageScriptException("字符串只能检查是否包含子字符串");
            }
            return string.contains(part);
        }
        if (container instanceof List<?> list) {
            for (Object element : list) {
                if (valuesEqual(element, item)) {
                    return true;
                }
            }
            return false;
        }
        if (container instanceof Map<?, ?> map) {
            return map.containsKey(item);
        }
        throw new DamageScriptException("'in' 需要列表、字符串或字典，但得到 " + typeName(container));
    }

    private Object binary(String operator, Object left, Object right) throws DamageScriptException {
        return switch (operator) {
            case "+" -> add(left, right);
            case "-" -> numberValue(left, "减法") - numberValue(right, "减法");
            case "*" -> multiply(left, right);
            case "/" -> {
                double a = numberValue(left, "除法");
                double b = numberValue(right, "除法");
                if (b == 0.0D) {
                    throw new DamageScriptException("除数不能为 0");
                }
                yield a / b;
            }
            case "//" -> {
                double a = numberValue(left, "整除");
                double b = numberValue(right, "整除");
                if (b == 0.0D) {
                    throw new DamageScriptException("除数不能为 0");
                }
                yield Math.floor(a / b);
            }
            case "%" -> {
                double a = numberValue(left, "取模");
                double b = numberValue(right, "取模");
                if (b == 0.0D) {
                    throw new DamageScriptException("除数不能为 0");
                }
                yield a - Math.floor(a / b) * b;
            }
            case "**" -> Math.pow(numberValue(left, "幂运算"), numberValue(right, "幂运算"));
            default -> throw new DamageScriptException("不支持的运算符 '" + operator + "'");
        };
    }

    private Object add(Object left, Object right) throws DamageScriptException {
        if (left instanceof Double a && right instanceof Double b) {
            return a + b;
        }
        if (left instanceof String a && right instanceof String b) {
            return a + b;
        }
        if (left instanceof List<?> a && right instanceof List<?> b) {
            checkContainerSize((long) a.size() + b.size());
            List<Object> result = new ArrayList<>(a.size() + b.size());
            result.addAll(a);
            result.addAll(b);
            return result;
        }
        throw typeMismatch("+", left, right);
    }

    private Object multiply(Object left, Object right) throws DamageScriptException {
        if (left instanceof Double a && right instanceof Double b) {
            return a * b;
        }
        if (left instanceof String string && right instanceof Double number) {
            return repeatString(string, number);
        }
        if (left instanceof Double number && right instanceof String string) {
            return repeatString(string, number);
        }
        if (left instanceof List<?> list && right instanceof Double number) {
            return repeatList(list, number);
        }
        if (left instanceof Double number && right instanceof List<?> list) {
            return repeatList(list, number);
        }
        throw typeMismatch("*", left, right);
    }

    private String repeatString(String value, Double number) throws DamageScriptException {
        long times = requireNonNegativeInteger(number, "字符串重复次数");
        checkContainerSize(value.length() * times);
        return value.repeat((int) times);
    }

    private List<Object> repeatList(List<?> value, Double number) throws DamageScriptException {
        long times = requireNonNegativeInteger(number, "列表重复次数");
        long total = value.size() * times;
        checkContainerSize(total);
        List<Object> result = new ArrayList<>((int) total);
        for (long i = 0; i < times; i++) {
            result.addAll(value);
        }
        return result;
    }

    private long requireNonNegativeInteger(Double number, String context) throws DamageScriptException {
        if (!Double.isFinite(number) || number != Math.rint(number) || number < 0) {
            throw new DamageScriptException(context + "必须是非负整数");
        }
        if (number > Long.MAX_VALUE / 2.0D) {
            throw new DamageScriptException(context + "过大");
        }
        return number.longValue();
    }

    private void checkContainerSize(long size) throws DamageScriptException {
        if (size > MAX_CONTAINER_ELEMENTS) {
            throw new DamageScriptException("容器过大：超过 " + MAX_CONTAINER_ELEMENTS + " 个元素");
        }
    }

    private double numberValue(Object value, String context) throws DamageScriptException {
        if (value instanceof Double number) {
            return number;
        }
        throw new DamageScriptException(context + " 需要数字，但得到 " + typeName(value));
    }

    private String typeName(Object value) {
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
        if (value instanceof List<?>) {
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

    private DamageScriptException typeMismatch(String operator, Object left, Object right) {
        return new DamageScriptException("运算符 '" + operator + "' 不能用于 " + typeName(left) + " 和 "
                + typeName(right));
    }

    private boolean truthy(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof Boolean bool) {
            return bool;
        }
        if (value instanceof Double number) {
            return number != 0.0D;
        }
        if (value instanceof String string) {
            return !string.isEmpty();
        }
        if (value instanceof List<?> list) {
            return !list.isEmpty();
        }
        if (value instanceof Map<?, ?> map) {
            return !map.isEmpty();
        }
        return true;
    }

    private List<Object> iterate(Object iterable, String context) throws DamageScriptException {
        if (iterable instanceof List<?> list) {
            return new ArrayList<>(list);
        }
        if (iterable instanceof String string) {
            List<Object> chars = new ArrayList<>(string.length());
            for (int i = 0; i < string.length(); i++) {
                chars.add(String.valueOf(string.charAt(i)));
            }
            return chars;
        }
        if (iterable instanceof Map<?, ?> map) {
            return new ArrayList<>(map.keySet());
        }
        throw new DamageScriptException(context + " 需要可迭代对象（列表、字符串或字典）");
    }

    private long requireInteger(Object value, String context) throws DamageScriptException {
        double number = numberValue(value, context);
        if (!Double.isFinite(number) || number != Math.rint(number) || Math.abs(number) > 9.0E15D) {
            throw new DamageScriptException(context + " 必须是整数");
        }
        return (long) number;
    }

    private List<Object> numericArguments(List<Object> arguments, String function, boolean allowList) throws DamageScriptException {
        List<Object> values = new ArrayList<>();
        if (allowList && arguments.size() == 1 && arguments.get(0) instanceof List<?> list) {
            values.addAll(list);
        } else {
            values.addAll(arguments);
        }
        if (values.isEmpty()) {
            throw new DamageScriptException(function + " 至少需要一个数字参数");
        }
        for (Object value : values) {
            if (!(value instanceof Double)) {
                throw new DamageScriptException(function + " 的参数必须是数字，但得到 " + typeName(value));
            }
        }
        return values;
    }

    private Object builtinMin(List<Object> arguments) throws DamageScriptException {
        List<Object> values = numericArguments(arguments, "min", true);
        double result = Double.POSITIVE_INFINITY;
        for (Object value : values) {
            result = Math.min(result, (Double) value);
        }
        return result;
    }

    private Object builtinMax(List<Object> arguments) throws DamageScriptException {
        List<Object> values = numericArguments(arguments, "max", true);
        double result = Double.NEGATIVE_INFINITY;
        for (Object value : values) {
            result = Math.max(result, (Double) value);
        }
        return result;
    }

    private Object builtinAbs(List<Object> arguments) throws DamageScriptException {
        return Math.abs(singleNumber(arguments, "abs"));
    }

    private Object builtinFloor(List<Object> arguments) throws DamageScriptException {
        return Math.floor(singleNumber(arguments, "floor"));
    }

    private Object builtinCeil(List<Object> arguments) throws DamageScriptException {
        return Math.ceil(singleNumber(arguments, "ceil"));
    }

    private Object builtinRound(List<Object> arguments) throws DamageScriptException {
        return Math.rint(singleNumber(arguments, "round"));
    }

    private Object builtinSqrt(List<Object> arguments) throws DamageScriptException {
        return Math.sqrt(singleNumber(arguments, "sqrt"));
    }

    private Object builtinPow(List<Object> arguments) throws DamageScriptException {
        if (arguments.size() != 2) {
            throw new DamageScriptException("pow 需要两个参数");
        }
        return Math.pow(numberValue(arguments.get(0), "pow"), numberValue(arguments.get(1), "pow"));
    }

    private Object builtinClamp(List<Object> arguments) throws DamageScriptException {
        if (arguments.size() != 3) {
            throw new DamageScriptException("clamp 需要三个参数：value, min, max");
        }
        double value = numberValue(arguments.get(0), "clamp");
        double minimum = numberValue(arguments.get(1), "clamp");
        double maximum = numberValue(arguments.get(2), "clamp");
        if (minimum > maximum) {
            throw new DamageScriptException("clamp 的 min 不能大于 max");
        }
        return Math.min(Math.max(value, minimum), maximum);
    }

    private double singleNumber(List<Object> arguments, String function) throws DamageScriptException {
        if (arguments.size() != 1) {
            throw new DamageScriptException(function + " 需要一个数字参数");
        }
        return numberValue(arguments.get(0), function);
    }

    private Object builtinLen(List<Object> arguments) throws DamageScriptException {
        if (arguments.size() != 1) {
            throw new DamageScriptException("len 需要一个参数");
        }
        Object value = arguments.get(0);
        if (value instanceof String string) {
            return (double) string.length();
        }
        if (value instanceof List<?> list) {
            return (double) list.size();
        }
        if (value instanceof Map<?, ?> map) {
            return (double) map.size();
        }
        throw new DamageScriptException("len 不支持 " + typeName(value));
    }

    private Object builtinRange(List<Object> arguments) throws DamageScriptException {
        if (arguments.size() < 1 || arguments.size() > 3) {
            throw new DamageScriptException("range 需要 1 到 3 个整数参数");
        }
        long start = 0;
        long stop;
        long step = 1;
        if (arguments.size() == 1) {
            stop = requireInteger(arguments.get(0), "range");
        } else {
            start = requireInteger(arguments.get(0), "range");
            stop = requireInteger(arguments.get(1), "range");
            if (arguments.size() == 3) {
                step = requireInteger(arguments.get(2), "range");
            }
        }
        if (step == 0) {
            throw new DamageScriptException("range 的步长不能为 0");
        }
        double length = Math.max(0.0D, Math.ceil((stop - start) / (double) step));
        if (length > maxSteps) {
            throw new DamageScriptException("range 生成的元素数量超过执行步数上限 " + maxSteps);
        }
        List<Object> result = new ArrayList<>((int) length);
        for (long i = 0; i < (long) length; i++) {
            result.add((double) (start + i * step));
        }
        return result;
    }

    private Object builtinInt(List<Object> arguments) throws DamageScriptException {
        if (arguments.size() != 1) {
            throw new DamageScriptException("int 需要一个参数");
        }
        Object value = arguments.get(0);
        if (value instanceof Double number) {
            if (!Double.isFinite(number)) {
                throw new DamageScriptException("int 无法转换非有限数字");
            }
            return number >= 0 ? Math.floor(number) : Math.ceil(number);
        }
        if (value instanceof Boolean bool) {
            return bool ? 1.0D : 0.0D;
        }
        if (value instanceof String string) {
            try {
                double parsed = Double.parseDouble(string.trim());
                return parsed >= 0 ? Math.floor(parsed) : Math.ceil(parsed);
            } catch (NumberFormatException e) {
                throw new DamageScriptException("int 无法解析字符串 '" + string + "'");
            }
        }
        throw new DamageScriptException("int 不支持 " + typeName(value));
    }

    private Object builtinFloat(List<Object> arguments) throws DamageScriptException {
        if (arguments.size() != 1) {
            throw new DamageScriptException("float 需要一个参数");
        }
        Object value = arguments.get(0);
        if (value instanceof Double number) {
            return number;
        }
        if (value instanceof Boolean bool) {
            return bool ? 1.0D : 0.0D;
        }
        if (value instanceof String string) {
            try {
                return Double.parseDouble(string.trim());
            } catch (NumberFormatException e) {
                throw new DamageScriptException("float 无法解析字符串 '" + string + "'");
            }
        }
        throw new DamageScriptException("float 不支持 " + typeName(value));
    }

    private Object builtinStr(List<Object> arguments) throws DamageScriptException {
        if (arguments.size() != 1) {
            throw new DamageScriptException("str 需要一个参数");
        }
        return formatValue(arguments.get(0));
    }

    private Object builtinBool(List<Object> arguments) throws DamageScriptException {
        if (arguments.size() != 1) {
            throw new DamageScriptException("bool 需要一个参数");
        }
        return truthy(arguments.get(0));
    }

    private Object builtinSum(List<Object> arguments) throws DamageScriptException {
        if (arguments.size() < 1 || arguments.size() > 2) {
            throw new DamageScriptException("sum 需要 1 到 2 个参数");
        }
        if (!(arguments.get(0) instanceof List<?> list)) {
            throw new DamageScriptException("sum 的第一个参数必须是列表");
        }
        double result = arguments.size() == 2 ? numberValue(arguments.get(1), "sum") : 0.0D;
        for (Object item : list) {
            result += numberValue(item, "sum");
        }
        return result;
    }

    private Object builtinLog(List<Object> arguments) {
        if (logMessages >= MAX_LOG_MESSAGES) {
            if (logMessages == MAX_LOG_MESSAGES) {
                logger.accept("伤害脚本：日志超过 " + MAX_LOG_MESSAGES + " 条，后续日志已忽略");
                logMessages++;
            }
            return null;
        }
        logMessages++;
        StringBuilder builder = new StringBuilder("伤害脚本：");
        for (int i = 0; i < arguments.size(); i++) {
            if (i > 0) {
                builder.append(' ');
            }
            builder.append(formatValue(arguments.get(i)));
        }
        logger.accept(builder.toString());
        return null;
    }

    private String formatValue(Object value) {
        return formatValue(value, false);
    }

    private String formatValue(Object value, boolean nested) {
        if (value == null) {
            return "None";
        }
        if (value instanceof String string) {
            if (!nested) {
                return string;
            }
            return "\"" + string.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\"";
        }
        if (value instanceof Double number) {
            if (Double.isFinite(number) && number == Math.rint(number) && Math.abs(number) < 1.0E16D) {
                return Long.toString(number.longValue());
            }
            return Double.toString(number);
        }
        if (value instanceof Boolean bool) {
            return bool ? "True" : "False";
        }
        if (value instanceof List<?> list) {
            StringBuilder builder = new StringBuilder("[");
            for (int i = 0; i < list.size(); i++) {
                if (i > 0) {
                    builder.append(", ");
                }
                builder.append(formatValue(list.get(i), true));
            }
            return builder.append(']').toString();
        }
        if (value instanceof Map<?, ?> map) {
            StringBuilder builder = new StringBuilder("{");
            boolean first = true;
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (!first) {
                    builder.append(", ");
                }
                first = false;
                builder.append(formatValue(entry.getKey(), true)).append(": ")
                        .append(formatValue(entry.getValue(), true));
            }
            return builder.append('}').toString();
        }
        if (value instanceof DamageScriptFunction) {
            return "<function>";
        }
        return String.valueOf(value);
    }

    private static final class BreakSignal extends RuntimeException {
        static final BreakSignal INSTANCE = new BreakSignal();

        private BreakSignal() {
            super(null, null, false, false);
        }
    }

    private static final class ContinueSignal extends RuntimeException {
        static final ContinueSignal INSTANCE = new ContinueSignal();

        private ContinueSignal() {
            super(null, null, false, false);
        }
    }
}
