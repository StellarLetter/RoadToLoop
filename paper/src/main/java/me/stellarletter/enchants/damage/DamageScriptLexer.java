package me.stellarletter.enchants.damage;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;

/**
 * 按行切分的 Python 风格词法分析器：支持 # 注释、缩进（INDENT/DEDENT）、单双引号字符串、
 * 数字、关键字和运算符。每个物理行是一条语句，不支持括号跨行。
 */
final class DamageScriptLexer {
    private static final int TAB_WIDTH = 4;
    private static final Map<String, TokenType> KEYWORDS = Map.ofEntries(
            Map.entry("if", TokenType.IF),
            Map.entry("elif", TokenType.ELIF),
            Map.entry("else", TokenType.ELSE),
            Map.entry("for", TokenType.FOR),
            Map.entry("in", TokenType.IN),
            Map.entry("while", TokenType.WHILE),
            Map.entry("and", TokenType.AND),
            Map.entry("or", TokenType.OR),
            Map.entry("not", TokenType.NOT),
            Map.entry("break", TokenType.BREAK),
            Map.entry("continue", TokenType.CONTINUE),
            Map.entry("pass", TokenType.PASS),
            Map.entry("True", TokenType.TRUE),
            Map.entry("true", TokenType.TRUE),
            Map.entry("False", TokenType.FALSE),
            Map.entry("false", TokenType.FALSE),
            Map.entry("None", TokenType.NONE),
            Map.entry("null", TokenType.NONE)
    );

    private DamageScriptLexer() {
    }

    static List<Token> tokenize(String source) throws DamageScriptException {
        String text = source.replace("\r\n", "\n").replace('\r', '\n');
        String[] lines = text.split("\n", -1);
        List<Token> tokens = new ArrayList<>();
        Deque<Integer> indents = new ArrayDeque<>();
        indents.push(0);

        for (int lineIndex = 0; lineIndex < lines.length; lineIndex++) {
            String line = lines[lineIndex];
            int lineNumber = lineIndex + 1;
            int indent = 0;
            int index = 0;
            while (index < line.length()) {
                char c = line.charAt(index);
                if (c == ' ') {
                    indent++;
                    index++;
                } else if (c == '\t') {
                    indent += TAB_WIDTH - (indent % TAB_WIDTH);
                    index++;
                } else {
                    break;
                }
            }

            List<Token> lineTokens = tokenizeLine(line, index, lineNumber);
            if (lineTokens.isEmpty()) {
                continue;
            }

            int currentIndent = indents.peek();
            if (indent > currentIndent) {
                indents.push(indent);
                tokens.add(new Token(TokenType.INDENT, "<indent>", 0.0D, lineNumber, 1));
            } else if (indent < currentIndent) {
                while (indents.peek() > indent) {
                    indents.pop();
                    tokens.add(new Token(TokenType.DEDENT, "<dedent>", 0.0D, lineNumber, 1));
                }
                if (indents.peek() != indent) {
                    throw new DamageScriptException("缩进不一致：这一行缩进 " + indent + " 格，与之前的缩进层级不匹配",
                            lineNumber, 1);
                }
            }

            tokens.addAll(lineTokens);
            tokens.add(new Token(TokenType.NEWLINE, "<newline>", 0.0D, lineNumber, line.length() + 1));
        }

        while (indents.size() > 1) {
            indents.pop();
            tokens.add(new Token(TokenType.DEDENT, "<dedent>", 0.0D, lines.length, 1));
        }
        tokens.add(new Token(TokenType.EOF, "<eof>", 0.0D, lines.length, 1));
        return tokens;
    }

    private static List<Token> tokenizeLine(String line, int start, int lineNumber) throws DamageScriptException {
        List<Token> tokens = new ArrayList<>();
        int i = start;
        while (i < line.length()) {
            char c = line.charAt(i);
            if (c == ' ' || c == '\t') {
                i++;
                continue;
            }
            if (c == '#') {
                break;
            }
            int column = i + 1;
            if (c == '"' || c == '\'') {
                int quote = c;
                i++;
                StringBuilder value = new StringBuilder();
                boolean closed = false;
                while (i < line.length()) {
                    char ch = line.charAt(i++);
                    if (ch == quote) {
                        closed = true;
                        break;
                    }
                    if (ch == '\\') {
                        if (i >= line.length()) {
                            break;
                        }
                        char escaped = line.charAt(i++);
                        switch (escaped) {
                            case 'n' -> value.append('\n');
                            case 't' -> value.append('\t');
                            case 'r' -> value.append('\r');
                            case '0' -> value.append('\0');
                            case '\\' -> value.append('\\');
                            case '"' -> value.append('"');
                            case '\'' -> value.append('\'');
                            default -> value.append(escaped);
                        }
                    } else {
                        value.append(ch);
                    }
                }
                if (!closed) {
                    throw new DamageScriptException("字符串没有闭合", lineNumber, column);
                }
                tokens.add(new Token(TokenType.STRING, value.toString(), 0.0D, lineNumber, column));
                continue;
            }

            if (Character.isDigit(c) || (c == '.' && i + 1 < line.length() && Character.isDigit(line.charAt(i + 1)))) {
                int begin = i;
                boolean hasDot = false;
                boolean hasExponent = false;
                while (i < line.length()) {
                    char ch = line.charAt(i);
                    if (Character.isDigit(ch) || ch == '_') {
                        i++;
                    } else if (ch == '.' && !hasDot && !hasExponent) {
                        hasDot = true;
                        i++;
                    } else if ((ch == 'e' || ch == 'E') && !hasExponent) {
                        hasExponent = true;
                        i++;
                        if (i < line.length() && (line.charAt(i) == '+' || line.charAt(i) == '-')) {
                            i++;
                        }
                    } else {
                        break;
                    }
                }
                String literal = line.substring(begin, i).replace("_", "");
                try {
                    tokens.add(new Token(TokenType.NUMBER, literal, Double.parseDouble(literal), lineNumber, column));
                } catch (NumberFormatException e) {
                    throw new DamageScriptException("无效的数字：" + literal, lineNumber, column);
                }
                continue;
            }

            if (Character.isLetter(c) || c == '_') {
                int begin = i++;
                while (i < line.length()) {
                    char ch = line.charAt(i);
                    if (Character.isLetterOrDigit(ch) || ch == '_') {
                        i++;
                    } else {
                        break;
                    }
                }
                String name = line.substring(begin, i);
                TokenType type = KEYWORDS.getOrDefault(name, TokenType.NAME);
                tokens.add(new Token(type, name, 0.0D, lineNumber, column));
                continue;
            }

            String two = i + 1 < line.length() ? line.substring(i, i + 2) : "";
            TokenType twoChar = switch (two) {
                case "**" -> TokenType.STARSTAR;
                case "//" -> TokenType.SLASHSLASH;
                case "==" -> TokenType.EQEQ;
                case "!=" -> TokenType.NE;
                case "<=" -> TokenType.LE;
                case ">=" -> TokenType.GE;
                case "+=" -> TokenType.PLUSEQ;
                case "-=" -> TokenType.MINUSEQ;
                case "*=" -> TokenType.STAREQ;
                case "/=" -> TokenType.SLASHEQ;
                case "%=" -> TokenType.PERCENTEQ;
                default -> null;
            };
            if (twoChar != null) {
                tokens.add(new Token(twoChar, two, 0.0D, lineNumber, column));
                i += 2;
                continue;
            }

            TokenType single = switch (c) {
                case '+' -> TokenType.PLUS;
                case '-' -> TokenType.MINUS;
                case '*' -> TokenType.STAR;
                case '/' -> TokenType.SLASH;
                case '%' -> TokenType.PERCENT;
                case '=' -> TokenType.EQ;
                case '<' -> TokenType.LT;
                case '>' -> TokenType.GT;
                case '(' -> TokenType.LPAREN;
                case ')' -> TokenType.RPAREN;
                case '[' -> TokenType.LBRACKET;
                case ']' -> TokenType.RBRACKET;
                case '{' -> TokenType.LBRACE;
                case '}' -> TokenType.RBRACE;
                case ',' -> TokenType.COMMA;
                case ':' -> TokenType.COLON;
                case '.' -> TokenType.DOT;
                default -> null;
            };
            if (single == null) {
                throw new DamageScriptException("无法识别的字符 '" + c + "'", lineNumber, column);
            }
            tokens.add(new Token(single, String.valueOf(c), 0.0D, lineNumber, column));
            i++;
        }
        return tokens;
    }

    enum TokenType {
        NUMBER, STRING, NAME,
        NEWLINE, INDENT, DEDENT, EOF,
        IF, ELIF, ELSE, FOR, IN, WHILE, TRUE, FALSE, NONE, AND, OR, NOT, BREAK, CONTINUE, PASS,
        PLUS, MINUS, STAR, STARSTAR, SLASH, SLASHSLASH, PERCENT,
        EQ, PLUSEQ, MINUSEQ, STAREQ, SLASHEQ, PERCENTEQ,
        EQEQ, NE, LT, LE, GT, GE,
        LPAREN, RPAREN, LBRACKET, RBRACKET, LBRACE, RBRACE,
        COMMA, COLON, DOT
    }

    static final class Token {
        final TokenType type;
        final String text;
        final double number;
        final int line;
        final int column;

        Token(TokenType type, String text, double number, int line, int column) {
            this.type = type;
            this.text = text;
            this.number = number;
            this.line = line;
            this.column = column;
        }

        String describe() {
            return switch (type) {
                case NEWLINE -> "行尾";
                case INDENT -> "缩进";
                case DEDENT -> "取消缩进";
                case EOF -> "文件结尾";
                default -> "'" + text + "'";
            };
        }
    }
}
