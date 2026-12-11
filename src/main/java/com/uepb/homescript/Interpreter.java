package com.uepb.homescript;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.StringJoiner;

import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.tree.ParseTree;
import org.antlr.v4.runtime.tree.TerminalNode;

import com.uepb.homescript.HomeScriptParser.AdditiveExpressionContext;
import com.uepb.homescript.HomeScriptParser.AssignmentContext;
import com.uepb.homescript.HomeScriptParser.BlockContext;
import com.uepb.homescript.HomeScriptParser.ComparisonContext;
import com.uepb.homescript.HomeScriptParser.ConditionalContext;
import com.uepb.homescript.HomeScriptParser.DeviceCommandContext;
import com.uepb.homescript.HomeScriptParser.DeviceDeclarationContext;
import com.uepb.homescript.HomeScriptParser.MultiplicativeExpressionContext;
import com.uepb.homescript.HomeScriptParser.PrimaryExpressionContext;
import com.uepb.homescript.HomeScriptParser.PrintStatementContext;
import com.uepb.homescript.HomeScriptParser.ProgramContext;
import com.uepb.homescript.HomeScriptParser.UnaryExpressionContext;
import com.uepb.homescript.HomeScriptParser.VariableDeclarationContext;
import com.uepb.homescript.HomeScriptParser.WhileLoopContext;

public class Interpreter extends HomeScriptBaseVisitor<Object> {

    private static final int MAX_ITERATIONS = 100_000;

    private final Deque<Map<String, Object>> scopes = new ArrayDeque<>();
    private final Map<String, Object> devices = new HashMap<>();

    public Interpreter() {
        scopes.push(new HashMap<>());
    }

    @Override
    public Object visitProgram(ProgramContext ctx) {
        for (var statement : ctx.statement()) {
            visit(statement);
        }
        return null;
    }

    @Override
    public Object visitBlock(BlockContext ctx) {
        scopes.push(new HashMap<>());
        try {
            for (var statement : ctx.statement()) {
                visit(statement);
            }
        } finally {
            scopes.pop();
        }
        return null;
    }

    @Override
    public Object visitDeviceDeclaration(DeviceDeclarationContext ctx) {
        var kind = ctx.deviceKind().REGULAVEL() != null
            ? DeviceKind.REGULAVEL
            : DeviceKind.INTERRUPTOR;
        devices.put(ctx.ID().getText(), kind == DeviceKind.INTERRUPTOR ? Boolean.FALSE : 0);
        return null;
    }

    @Override
    public Object visitVariableDeclaration(VariableDeclarationContext ctx) {
        scopes.peek().put(ctx.ID().getText(), visit(ctx.expression()));
        return null;
    }

    @Override
    public Object visitAssignment(AssignmentContext ctx) {
        var name = ctx.ID().getText();
        var value = visit(ctx.expression());
        for (var scope : scopes) {
            if (scope.containsKey(name)) {
                scope.put(name, value);
                return null;
            }
        }
        throw new IllegalStateException("variável '" + name + "' não declarada.");
    }

    @Override
    public Object visitPrintStatement(PrintStatementContext ctx) {
        var joiner = new StringJoiner(" ");
        for (var expression : ctx.expression()) {
            joiner.add(String.valueOf(visit(expression)));
        }
        System.out.println(joiner);
        return null;
    }

    @Override
    public Object visitConditional(ConditionalContext ctx) {
        if ((Boolean) visit(ctx.expression())) {
            visit(ctx.block(0));
        } else if (ctx.block().size() > 1) {
            visit(ctx.block(1));
        }
        return null;
    }

    @Override
    public Object visitWhileLoop(WhileLoopContext ctx) {
        var iterations = 0;
        while ((Boolean) visit(ctx.expression())) {
            if (++iterations > MAX_ITERATIONS) {
                throw new IllegalStateException(
                    "limite de iterações excedido (" + MAX_ITERATIONS + ") — possível loop infinito."
                );
            }
            visit(ctx.block());
        }
        return null;
    }

    @Override
    public Object visitDeviceCommand(DeviceCommandContext ctx) {
        var name = ctx.ID().getText();
        if (ctx.switchAction() != null) {
            devices.put(name, ctx.switchAction().LIGAR() != null);
            return null;
        }
        var delta = (Number) visit(ctx.expression());
        var current = (Number) devices.get(name);
        devices.put(name, applyLevel(current, delta, isDiminuir(ctx)));
        return null;
    }

    private boolean isDiminuir(DeviceCommandContext ctx) {
        return ctx.levelAction() != null && ctx.levelAction().DIMINUIR() != null;
    }

    private Number applyLevel(Number current, Number delta, boolean diminuir) {
        if (current instanceof Double || delta instanceof Double) {
            double c = current.doubleValue();
            double d = delta.doubleValue();
            return diminuir ? c - d : c + d;
        }
        int c = current.intValue();
        int d = delta.intValue();
        return diminuir ? c - d : c + d;
    }

    @Override
    public Object visitExpression(HomeScriptParser.ExpressionContext ctx) {
        return visit(ctx.comparison());
    }

    @Override
    public Object visitComparison(ComparisonContext ctx) {
        var left = visit(ctx.additiveExpression(0));
        var opCtx = ctx.comparisonOperator();
        if (opCtx == null) {
            return left;
        }
        var right = visit(ctx.additiveExpression(1));
        return switch (opCtx.getText()) {
            case "==" -> left.equals(right);
            case "!=" -> !left.equals(right);
            case ">" -> compare(left, right) > 0;
            case "<" -> compare(left, right) < 0;
            case ">=" -> compare(left, right) >= 0;
            case "<=" -> compare(left, right) <= 0;
            default -> throw new IllegalStateException("operador inválido: " + opCtx.getText());
        };
    }

    private int compare(Object left, Object right) {
        if (left instanceof Integer li && right instanceof Integer ri) {
            return Integer.compare(li, ri);
        }
        return Double.compare(((Number) left).doubleValue(), ((Number) right).doubleValue());
    }

    @Override
    public Object visitAdditiveExpression(AdditiveExpressionContext ctx) {
        return foldNumeric(ctx);
    }

    @Override
    public Object visitMultiplicativeExpression(MultiplicativeExpressionContext ctx) {
        return foldNumeric(ctx);
    }

    private Object foldNumeric(ParserRuleContext ctx) {
        Object result = null;
        String pendingOp = null;
        for (ParseTree child : ctx.children) {
            if (child instanceof TerminalNode terminal) {
                pendingOp = terminal.getText();
                continue;
            }
            var value = visit(child);
            if (result == null) {
                result = value;
                continue;
            }
            result = applyNumeric((Number) result, (Number) value, pendingOp);
        }
        return result;
    }

    private Number applyNumeric(Number left, Number right, String op) {
        if (left instanceof Double || right instanceof Double) {
            return switch (op) {
                case "+" -> left.doubleValue() + right.doubleValue();
                case "-" -> left.doubleValue() - right.doubleValue();
                case "*" -> left.doubleValue() * right.doubleValue();
                case "/" -> left.doubleValue() / right.doubleValue();
                default -> throw new IllegalStateException("operador inválido: " + op);
            };
        }
        return switch (op) {
            case "+" -> left.intValue() + right.intValue();
            case "-" -> left.intValue() - right.intValue();
            case "*" -> left.intValue() * right.intValue();
            case "/" -> left.intValue() / right.intValue();
            default -> throw new IllegalStateException("operador inválido: " + op);
        };
    }

    @Override
    public Object visitUnaryExpression(UnaryExpressionContext ctx) {
        if (ctx.unaryExpression() == null) {
            return visit(ctx.primaryExpression());
        }
        var value = visit(ctx.unaryExpression());
        if (ctx.MINUS() == null) {
            return value;
        }
        if (value instanceof Integer i) {
            return -i;
        }
        return -((Double) value);
    }

    @Override
    public Object visitPrimaryExpression(PrimaryExpressionContext ctx) {
        if (ctx.INTEGER() != null) {
            return Integer.valueOf(ctx.INTEGER().getText());
        }
        if (ctx.FLOAT() != null) {
            return Double.valueOf(ctx.FLOAT().getText());
        }
        if (ctx.STRING() != null) {
            var text = ctx.STRING().getText();
            return text.substring(1, text.length() - 1);
        }
        if (ctx.ID() != null) {
            var name = ctx.ID().getText();
            for (var scope : scopes) {
                if (scope.containsKey(name)) {
                    return scope.get(name);
                }
            }
            throw new IllegalStateException("variável '" + name + "' não declarada.");
        }
        return visit(ctx.expression());
    }
}
