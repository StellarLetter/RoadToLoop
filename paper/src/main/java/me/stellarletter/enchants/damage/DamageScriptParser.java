package me.stellarletter.enchants.damage;

import java.util.ArrayList;
import java.util.List;

import static me.stellarletter.enchants.damage.DamageScriptLexer.TokenType;

/** Python 风格语法分析器：赋值、if/elif/else、for、while、break/continue/pass 与表达式。 */
final class DamageScriptParser {
    private final List<DamageScriptLexer.Token> tokens;
    private int index;

    private DamageScriptParser(List<DamageScriptLexer.Token> tokens) {
        this.tokens = tokens;
    }

    static Program parse(String source) throws DamageScriptException {
        List<DamageScriptLexer.Token> tokens = DamageScriptLexer.tokenize(source);
        return new DamageScriptParser(tokens).parseProgram();
    }

    private Program parseProgram() throws DamageScriptException {
        List<Stmt> statements = new ArrayList<>();
        skipNewlines();
        while (!check(TokenType.EOF)) {
            statements.add(parseStatement());
            skipNewlines();
        }
        return new Program(List.copyOf(statements));
    }

    private Stmt parseStatement() throws DamageScriptException {
        if (check(TokenType.IF)) {
            return parseIf();
        }
        if (check(TokenType.FOR)) {
            return parseFor();
        }
        if (check(TokenType.WHILE)) {
            return parseWhile();
        }
        Stmt statement = parseSimpleStatement();
        expect(TokenType.NEWLINE, "语句结尾");
        return statement;
    }

    private Stmt parseSimpleStatement() throws DamageScriptException {
        if (match(TokenType.BREAK)) {
            return new BreakStmt(previous().line, previous().column);
        }
        if (match(TokenType.CONTINUE)) {
            return new ContinueStmt(previous().line, previous().column);
        }
        if (match(TokenType.PASS)) {
            return new PassStmt(previous().line, previous().column);
        }

        if (check(TokenType.NAME) && isAssignmentOperator(peek(1).type)) {
            DamageScriptLexer.Token name = advance();
            DamageScriptLexer.Token operator = advance();
            Expr value = parseExpression();
            if (operator.type == TokenType.EQ) {
                return new AssignStmt(name.text, value, name.line, name.column);
            }
            return new AugAssignStmt(name.text, operator.text, value, name.line, name.column);
        }

        DamageScriptLexer.Token start = current();
        Expr expression = parseExpression();
        return new ExprStmt(expression, start.line, start.column);
    }

    private static boolean isAssignmentOperator(TokenType type) {
        return type == TokenType.EQ || type == TokenType.PLUSEQ || type == TokenType.MINUSEQ
                || type == TokenType.STAREQ || type == TokenType.SLASHEQ || type == TokenType.PERCENTEQ;
    }

    private IfStmt parseIf() throws DamageScriptException {
        DamageScriptLexer.Token ifToken = advance();
        List<Branch> branches = new ArrayList<>();
        Expr condition = parseExpression();
        expect(TokenType.COLON, "if 条件后的 ':'");
        expect(TokenType.NEWLINE, "if 行尾");
        List<Stmt> body = parseBlock("if");
        branches.add(new Branch(condition, body, ifToken.line, ifToken.column));

        while (match(TokenType.ELIF)) {
            DamageScriptLexer.Token elifToken = previous();
            Expr elifCondition = parseExpression();
            expect(TokenType.COLON, "elif 条件后的 ':'");
            expect(TokenType.NEWLINE, "elif 行尾");
            branches.add(new Branch(elifCondition, parseBlock("elif"), elifToken.line, elifToken.column));
        }

        List<Stmt> elseBody = List.of();
        if (match(TokenType.ELSE)) {
            expect(TokenType.COLON, "else 后的 ':'");
            expect(TokenType.NEWLINE, "else 行尾");
            elseBody = parseBlock("else");
        }
        return new IfStmt(branches, elseBody, ifToken.line, ifToken.column);
    }

    private ForStmt parseFor() throws DamageScriptException {
        DamageScriptLexer.Token forToken = advance();
        DamageScriptLexer.Token name = expect(TokenType.NAME, "for 后的变量名");
        expect(TokenType.IN, "for 变量名后的 'in'");
        Expr iterable = parseExpression();
        expect(TokenType.COLON, "for 头后的 ':'");
        expect(TokenType.NEWLINE, "for 行尾");
        List<Stmt> body = parseBlock("for");
        return new ForStmt(name.text, iterable, body, forToken.line, forToken.column);
    }

    private WhileStmt parseWhile() throws DamageScriptException {
        DamageScriptLexer.Token whileToken = advance();
        Expr condition = parseExpression();
        expect(TokenType.COLON, "while 条件后的 ':'");
        expect(TokenType.NEWLINE, "while 行尾");
        List<Stmt> body = parseBlock("while");
        return new WhileStmt(condition, body, whileToken.line, whileToken.column);
    }

    private List<Stmt> parseBlock(String owner) throws DamageScriptException {
        expect(TokenType.INDENT, owner + " 后的缩进代码块");
        List<Stmt> statements = new ArrayList<>();
        skipNewlines();
        while (!check(TokenType.DEDENT) && !check(TokenType.EOF)) {
            statements.add(parseStatement());
            skipNewlines();
        }
        if (statements.isEmpty()) {
            throw error("代码块不能为空；至少需要一条语句（可用 pass）");
        }
        expect(TokenType.DEDENT, "代码块结束");
        return List.copyOf(statements);
    }

    private Expr parseExpression() throws DamageScriptException {
        Expr ifTrue = parseOr();
        if (match(TokenType.IF)) {
            Expr condition = parseOr();
            expect(TokenType.ELSE, "条件表达式中的 'else'");
            Expr ifFalse = parseExpression();
            return new ConditionalExpr(ifTrue, condition, ifFalse);
        }
        return ifTrue;
    }

    private Expr parseOr() throws DamageScriptException {
        Expr expression = parseAnd();
        while (match(TokenType.OR)) {
            expression = new LogicalExpr("or", expression, parseAnd());
        }
        return expression;
    }

    private Expr parseAnd() throws DamageScriptException {
        Expr expression = parseNot();
        while (match(TokenType.AND)) {
            expression = new LogicalExpr("and", expression, parseNot());
        }
        return expression;
    }

    private Expr parseNot() throws DamageScriptException {
        if (match(TokenType.NOT)) {
            return new UnaryExpr("not", parseNot());
        }
        return parseComparison();
    }

    private Expr parseComparison() throws DamageScriptException {
        Expr first = parseArithmetic();
        List<String> operators = new ArrayList<>();
        List<Expr> rights = new ArrayList<>();
        while (true) {
            String operator = comparisonOperator();
            if (operator == null) {
                break;
            }
            if ("not in".equals(operator)) {
                advance();
            }
            advance();
            operators.add(operator);
            rights.add(parseArithmetic());
        }
        if (operators.isEmpty()) {
            return first;
        }
        return new CompareExpr(first, List.copyOf(operators), List.copyOf(rights));
    }

    private String comparisonOperator() {
        TokenType type = current().type;
        return switch (type) {
            case EQEQ -> "==";
            case NE -> "!=";
            case LT -> "<";
            case LE -> "<=";
            case GT -> ">";
            case GE -> ">=";
            case IN -> "in";
            case NOT -> peek(1).type == TokenType.IN ? "not in" : null;
            default -> null;
        };
    }

    private Expr parseArithmetic() throws DamageScriptException {
        Expr expression = parseTerm();
        while (check(TokenType.PLUS) || check(TokenType.MINUS)) {
            DamageScriptLexer.Token operator = advance();
            expression = new BinaryExpr(operator.text, expression, parseTerm());
        }
        return expression;
    }

    private Expr parseTerm() throws DamageScriptException {
        Expr expression = parseUnary();
        while (check(TokenType.STAR) || check(TokenType.SLASH) || check(TokenType.SLASHSLASH)
                || check(TokenType.PERCENT)) {
            DamageScriptLexer.Token operator = advance();
            expression = new BinaryExpr(operator.text, expression, parseUnary());
        }
        return expression;
    }

    private Expr parseUnary() throws DamageScriptException {
        if (check(TokenType.PLUS) || check(TokenType.MINUS)) {
            DamageScriptLexer.Token operator = advance();
            return new UnaryExpr(operator.text, parseUnary());
        }
        return parsePower();
    }

    private Expr parsePower() throws DamageScriptException {
        Expr left = parsePostfix();
        if (match(TokenType.STARSTAR)) {
            return new BinaryExpr("**", left, parseUnary());
        }
        return left;
    }

    private Expr parsePostfix() throws DamageScriptException {
        Expr expression = parseAtom();
        while (true) {
            if (match(TokenType.DOT)) {
                DamageScriptLexer.Token name = expect(TokenType.NAME, "'.' 后的属性名");
                expression = new AttributeExpr(expression, name.text);
            } else if (match(TokenType.LBRACKET)) {
                Expr indexExpr = parseExpression();
                expect(TokenType.RBRACKET, "索引后的 ']'");
                expression = new IndexExpr(expression, indexExpr);
            } else if (match(TokenType.LPAREN)) {
                expression = new CallExpr(expression, parseArguments());
            } else {
                break;
            }
        }
        return expression;
    }

    private List<Expr> parseArguments() throws DamageScriptException {
        List<Expr> arguments = new ArrayList<>();
        if (match(TokenType.RPAREN)) {
            return List.of();
        }
        while (true) {
            arguments.add(parseExpression());
            if (match(TokenType.COMMA)) {
                if (match(TokenType.RPAREN)) {
                    break;
                }
                continue;
            }
            expect(TokenType.RPAREN, "函数参数后的 ')'");
            break;
        }
        return List.copyOf(arguments);
    }

    private Expr parseAtom() throws DamageScriptException {
        DamageScriptLexer.Token token = current();
        if (match(TokenType.NUMBER)) {
            return new NumberExpr(token.number);
        }
        if (match(TokenType.STRING)) {
            return new StringExpr(token.text);
        }
        if (match(TokenType.TRUE)) {
            return new BoolExpr(true);
        }
        if (match(TokenType.FALSE)) {
            return new BoolExpr(false);
        }
        if (match(TokenType.NONE)) {
            return new NoneExpr();
        }
        if (match(TokenType.NAME)) {
            return new VarExpr(token.text);
        }
        if (match(TokenType.LPAREN)) {
            Expr expression = parseExpression();
            expect(TokenType.RPAREN, "括号后的 ')'");
            return expression;
        }
        if (match(TokenType.LBRACKET)) {
            List<Expr> elements = new ArrayList<>();
            if (!match(TokenType.RBRACKET)) {
                while (true) {
                    elements.add(parseExpression());
                    if (match(TokenType.COMMA)) {
                        if (match(TokenType.RBRACKET)) {
                            break;
                        }
                        continue;
                    }
                    expect(TokenType.RBRACKET, "列表后的 ']'");
                    break;
                }
            }
            return new ListExpr(List.copyOf(elements));
        }
        if (match(TokenType.LBRACE)) {
            List<DictEntry> entries = new ArrayList<>();
            if (!match(TokenType.RBRACE)) {
                while (true) {
                    Expr key = parseExpression();
                    expect(TokenType.COLON, "字典键后的 ':'");
                    Expr value = parseExpression();
                    entries.add(new DictEntry(key, value));
                    if (match(TokenType.COMMA)) {
                        if (match(TokenType.RBRACE)) {
                            break;
                        }
                        continue;
                    }
                    expect(TokenType.RBRACE, "字典后的 '}'");
                    break;
                }
            }
            return new DictExpr(List.copyOf(entries));
        }
        throw error("这里需要一个表达式，但遇到 " + token.describe());
    }

    private void skipNewlines() {
        while (check(TokenType.NEWLINE)) {
            index++;
        }
    }

    private boolean check(TokenType type) {
        return current().type == type;
    }

    private boolean match(TokenType type) {
        if (check(type)) {
            index++;
            return true;
        }
        return false;
    }

    private DamageScriptLexer.Token expect(TokenType type, String what) throws DamageScriptException {
        if (!check(type)) {
            throw error("需要 " + what + "，但遇到 " + current().describe());
        }
        return advance();
    }

    private DamageScriptLexer.Token advance() {
        return tokens.get(index++);
    }

    private DamageScriptLexer.Token current() {
        return tokens.get(Math.min(index, tokens.size() - 1));
    }

    private DamageScriptLexer.Token peek(int offset) {
        return tokens.get(Math.min(index + offset, tokens.size() - 1));
    }

    private DamageScriptLexer.Token previous() {
        return tokens.get(Math.max(index - 1, 0));
    }

    private DamageScriptException error(String message) {
        DamageScriptLexer.Token token = current();
        return new DamageScriptException(message, token.line, token.column);
    }

    record Program(List<Stmt> statements) {
    }

    interface Stmt {
        int line();

        int column();
    }

    interface Expr {
    }

    record AssignStmt(String name, Expr value, int line, int column) implements Stmt {
    }

    record AugAssignStmt(String name, String operator, Expr value, int line, int column) implements Stmt {
    }

    record ExprStmt(Expr expression, int line, int column) implements Stmt {
    }

    record IfStmt(List<Branch> branches, List<Stmt> elseBody, int line, int column) implements Stmt {
    }

    record Branch(Expr condition, List<Stmt> body, int line, int column) {
    }

    record ForStmt(String name, Expr iterable, List<Stmt> body, int line, int column) implements Stmt {
    }

    record WhileStmt(Expr condition, List<Stmt> body, int line, int column) implements Stmt {
    }

    record BreakStmt(int line, int column) implements Stmt {
    }

    record ContinueStmt(int line, int column) implements Stmt {
    }

    record PassStmt(int line, int column) implements Stmt {
    }

    record NumberExpr(double value) implements Expr {
    }

    record StringExpr(String value) implements Expr {
    }

    record BoolExpr(boolean value) implements Expr {
    }

    record NoneExpr() implements Expr {
    }

    record VarExpr(String name) implements Expr {
    }

    record ListExpr(List<Expr> elements) implements Expr {
    }

    record DictExpr(List<DictEntry> entries) implements Expr {
    }

    record DictEntry(Expr key, Expr value) {
    }

    record UnaryExpr(String operator, Expr operand) implements Expr {
    }

    record BinaryExpr(String operator, Expr left, Expr right) implements Expr {
    }

    record LogicalExpr(String operator, Expr left, Expr right) implements Expr {
    }

    record CompareExpr(Expr first, List<String> operators, List<Expr> rights) implements Expr {
    }

    record ConditionalExpr(Expr ifTrue, Expr condition, Expr ifFalse) implements Expr {
    }

    record AttributeExpr(Expr object, String name) implements Expr {
    }

    record IndexExpr(Expr object, Expr index) implements Expr {
    }

    record CallExpr(Expr callee, List<Expr> arguments) implements Expr {
    }
}
