package com.tianji.agentdemo.tool;

import lombok.extern.slf4j.Slf4j;

import java.util.Map;

/**
 * 计算器工具。
 * 内置递归下降表达式求值器，支持四则运算和括号，无需外部依赖。
 */
@Slf4j
public class CalculatorTool implements Tool {

    @Override
    public String getName() {
        return "calculator";
    }

    @Override
    public String getDescription() {
        return "执行数学计算，支持加减乘除、幂运算和括号";
    }

    @Override
    public Map<String, Object> getParametersSchema() {
        return Map.of(
            "type", "object",
            "properties", Map.of(
                "expression", Map.of(
                    "type", "string",
                    "description", "数学表达式，例如 2+3*4 或 (10-2)/4"
                )
            ),
            "required", java.util.List.of("expression")
        );
    }

    @Override
    public ToolResult execute(Map<String, Object> parameters) {
        String expression = (String) parameters.get("expression");
        log.info("[calculator] 执行计算 | expression={}", expression);
        if (expression == null || expression.isBlank()) {
            log.warn("[calculator] 参数为空");
            return ToolResult.fail("expression 参数不能为空");
        }
        try {
            double result = evaluate(expression);
            log.info("[calculator] 计算成功 | expression={} | result={}", expression, result);
            return ToolResult.ok(String.valueOf(result));
        } catch (Exception e) {
            log.error("[calculator] 计算失败 | expression={} | error={}", expression, e.getMessage());
            return ToolResult.fail("计算失败: " + e.getMessage());
        }
    }

    private double evaluate(String expression) {
        return new ExpressionEvaluator(expression).parse();
    }

    /**
     * 递归下降表达式求值器。
     * 文法：
     *   expression = term (('+' | '-') term)*
     *   term       = factor (('*' | '/') factor)*
     *   factor     = ('+' | '-') factor | '(' expression ')' | number
     */
    private static class ExpressionEvaluator {
        private final String expr;
        private int pos = -1;
        private int ch;

        ExpressionEvaluator(String expr) {
            // 去除所有空白字符
            this.expr = expr.replaceAll("\\s+", "");
        }

        double parse() {
            nextChar();
            double v = parseExpression();
            if (pos < expr.length()) {
                throw new IllegalArgumentException("表达式在第 " + pos + " 位存在意外字符");
            }
            return v;
        }

        /** 读取下一个字符 */
        private void nextChar() {
            pos++;
            ch = pos < expr.length() ? expr.charAt(pos) : -1;
        }

        /** 当前字符匹配则消费并返回 true，否则返回 false */
        private boolean eat(int charToEat) {
            while (ch == ' ') {
                nextChar();
            }
            if (ch == charToEat) {
                nextChar();
                return true;
            }
            return false;
        }

        /** 加减法 */
        private double parseExpression() {
            double v = parseTerm();
            while (true) {
                if (eat('+')) {
                    v += parseTerm();
                } else if (eat('-')) {
                    v -= parseTerm();
                } else {
                    break;
                }
            }
            return v;
        }

        /** 乘除法 */
        private double parseTerm() {
            double v = parseFactor();
            while (true) {
                if (eat('*')) {
                    v *= parseFactor();
                } else if (eat('/')) {
                    double divisor = parseFactor();
                    if (divisor == 0) {
                        throw new ArithmeticException("除以零");
                    }
                    v /= divisor;
                } else {
                    break;
                }
            }
            return v;
        }

        /** 一元符号、括号、数字 */
        private double parseFactor() {
            if (eat('+')) {
                return parseFactor();           // 正号，直接跳过
            }
            if (eat('-')) {
                return -parseFactor();          // 负号，取反
            }
            if (eat('(')) {
                double v = parseExpression();   // 括号内子表达式
                if (!eat(')')) {
                    throw new IllegalArgumentException("缺少右括号");
                }
                return v;
            }
            return parseNumber();
        }

        /** 解析浮点数 */
        private double parseNumber() {
            int start = pos;
            while (ch >= '0' && ch <= '9' || ch == '.') {
                nextChar();
            }
            if (start == pos) {
                throw new IllegalArgumentException("第 " + pos + " 位期待一个数字");
            }
            return Double.parseDouble(expr.substring(start, pos));
        }
    }
}
