package com.uepb.homescript;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.tree.ParseTree;
import org.antlr.v4.runtime.tree.TerminalNode;

import com.uepb.exceptions.SemanticException;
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

public class SemanticAnalyzer extends HomeScriptBaseVisitor<Type> {

    private final Deque<Map<String, Symbol>> scopes = new ArrayDeque<>();

    public SemanticAnalyzer() {
        scopes.push(new HashMap<>());
    }

    @Override
    public Type visitProgram(ProgramContext ctx) {
        for (var statement : ctx.statement()) {
            visit(statement);
        }
        return null;
    }

    @Override
    public Type visitBlock(BlockContext ctx) {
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
    public Type visitDeviceDeclaration(DeviceDeclarationContext ctx) {
        var kind = ctx.deviceKind().REGULAVEL() != null
            ? DeviceKind.REGULAVEL
            : DeviceKind.INTERRUPTOR;
        declare(ctx.ID().getText(), new Symbol.Device(kind), ctx.ID().getSymbol());
        return null;
    }

    @Override
    public Type visitVariableDeclaration(VariableDeclarationContext ctx) {
        var declared = primitiveType(ctx);
        var actual = visit(ctx.expression());
        if (actual != declared) {
            throw new SemanticException(
                "tipo incompatível: esperava " + declared + ", mas a expressão é " + actual,
                ctx.expression().getStart()
            );
        }
        declare(ctx.ID().getText(), new Symbol.Variable(declared), ctx.ID().getSymbol());
        return null;
    }

    private Type primitiveType(VariableDeclarationContext ctx) {
        var pt = ctx.primitiveType();
        if (pt.INT_TYPE() != null) {
            return Type.INT;
        }
        if (pt.FLOAT_TYPE() != null) {
            return Type.FLOAT;
        }
        return Type.STRING;
    }

    @Override
    public Type visitAssignment(AssignmentContext ctx) {
        var symbol = lookup(ctx.ID().getText());
        if (symbol == null) {
            throw new SemanticException(
                "variável '" + ctx.ID().getText() + "' não declarada.",
                ctx.ID().getSymbol()
            );
        }
        if (symbol instanceof Symbol.Device) {
            throw new SemanticException(
                "'" + ctx.ID().getText() + "' é um dispositivo e não pode ser atribuído.",
                ctx.ID().getSymbol()
            );
        }
        var expected = ((Symbol.Variable) symbol).type();
        var actual = visit(ctx.expression());
        if (actual != expected) {
            throw new SemanticException(
                "tipo incompatível: esperava " + expected + ", mas a expressão é " + actual,
                ctx.expression().getStart()
            );
        }
        return null;
    }

    @Override
    public Type visitPrintStatement(PrintStatementContext ctx) {
        for (var expression : ctx.expression()) {
            visit(expression);
        }
        return null;
    }

    @Override
    public Type visitConditional(ConditionalContext ctx) {
        requireBoolean(visit(ctx.expression()), ctx.expression().getStart());
        visit(ctx.block(0));
        if (ctx.block().size() > 1) {
            visit(ctx.block(1));
        }
        return null;
    }

    @Override
    public Type visitWhileLoop(WhileLoopContext ctx) {
        requireBoolean(visit(ctx.expression()), ctx.expression().getStart());
        visit(ctx.block());
        return null;
    }

    private void requireBoolean(Type type, Token token) {
        if (type != Type.BOOLEAN) {
            throw new SemanticException(
                "a condição deve ser uma expressão booleana (comparação), mas é " + type + ".",
                token
            );
        }
    }

    @Override
    public Type visitDeviceCommand(DeviceCommandContext ctx) {
        var name = ctx.ID().getText();
        var symbol = lookup(name);
        if (!(symbol instanceof Symbol.Device device)) {
            throw new SemanticException(
                "dispositivo '" + name + "' não declarado.",
                ctx.ID().getSymbol()
            );
        }
        if (ctx.switchAction() != null) {
            if (device.kind() != DeviceKind.INTERRUPTOR) {
                throw new SemanticException(
                    "dispositivo '" + name + "' é regulável e não aceita LIGAR/DESLIGAR.",
                    ctx.ID().getSymbol()
                );
            }
            return null;
        }
        if (device.kind() != DeviceKind.REGULAVEL) {
            throw new SemanticException(
                "dispositivo '" + name + "' é interruptor e não aceita AUMENTAR/DIMINUIR.",
                ctx.ID().getSymbol()
            );
        }
        var operandType = visit(ctx.expression());
        if (operandType != Type.INT && operandType != Type.FLOAT) {
            throw new SemanticException(
                "o operando de AUMENTAR/DIMINUIR deve ser numérico (INT ou FLOAT), mas é "
                    + operandType + ".",
                ctx.expression().getStart()
            );
        }
        return null;
    }

    @Override
    public Type visitPrimaryExpression(PrimaryExpressionContext ctx) {
        if (ctx.INTEGER() != null) {
            return Type.INT;
        }
        if (ctx.FLOAT() != null) {
            return Type.FLOAT;
        }
        if (ctx.STRING() != null) {
            return Type.STRING;
        }
        if (ctx.ID() != null) {
            var symbol = lookup(ctx.ID().getText());
            if (symbol == null) {
                throw new SemanticException(
                    "variável '" + ctx.ID().getText() + "' não declarada.",
                    ctx.ID().getSymbol()
                );
            }
            if (symbol instanceof Symbol.Device) {
                throw new SemanticException(
                    "'" + ctx.ID().getText() + "' é um dispositivo e não pode ser usado como valor.",
                    ctx.ID().getSymbol()
                );
            }
            return ((Symbol.Variable) symbol).type();
        }
        return visit(ctx.expression());
    }

    @Override
    public Type visitUnaryExpression(UnaryExpressionContext ctx) {
        if (ctx.unaryExpression() == null) {
            return visit(ctx.primaryExpression());
        }
        var operand = visit(ctx.unaryExpression());
        if (operand != Type.INT && operand != Type.FLOAT) {
            throw new SemanticException(
                "operador unário exige operando numérico (INT ou FLOAT), mas é " + operand + ".",
                ctx.getStart()
            );
        }
        return operand;
    }

    @Override
    public Type visitAdditiveExpression(AdditiveExpressionContext ctx) {
        return foldNumeric(ctx);
    }

    @Override
    public Type visitMultiplicativeExpression(MultiplicativeExpressionContext ctx) {
        return foldNumeric(ctx);
    }

    private Type foldNumeric(ParserRuleContext ctx) {
        Type result = null;
        String pendingOp = null;
        TerminalNode pendingOpNode = null;
        for (ParseTree child : ctx.children) {
            if (child instanceof TerminalNode terminal) {
                pendingOp = terminal.getText();
                pendingOpNode = terminal;
                continue;
            }
            var operandType = visit(child);
            if (result == null) {
                result = operandType;
                continue;
            }
            checkNumericOperands(result, operandType, pendingOp, pendingOpNode);
            if ("/".equals(pendingOp) && isZeroLiteral(child)) {
                throw new SemanticException(
                    "divisão por zero.",
                    child instanceof ParserRuleContext prc ? prc.getStart() : null
                );
            }
        }
        return result;
    }

    private void checkNumericOperands(Type left, Type right, String op, TerminalNode opNode) {
        Token token = opNode.getSymbol();
        if (left != Type.INT && left != Type.FLOAT) {
            throw new SemanticException(
                "operador '" + op + "' exige operando numérico à esquerda, mas é " + left + ".",
                token
            );
        }
        if (right != Type.INT && right != Type.FLOAT) {
            throw new SemanticException(
                "operador '" + op + "' exige operando numérico à direita, mas é " + right + ".",
                token
            );
        }
        if (left != right) {
            throw new SemanticException(
                "operador '" + op + "' não pode misturar " + left + " e " + right
                    + " (tipagem estrita).",
                token
            );
        }
    }

    private boolean isZeroLiteral(ParseTree node) {
        return node.getText().matches("0+(\\.0+)?");
    }

    @Override
    public Type visitComparison(ComparisonContext ctx) {
        var left = visit(ctx.additiveExpression(0));
        var opCtx = ctx.comparisonOperator();
        if (opCtx == null) {
            return left;
        }
        var right = visit(ctx.additiveExpression(1));
        var op = opCtx.getText();
        if (op.equals("==") || op.equals("!=")) {
            if (left != right) {
                throw new SemanticException(
                    "operador '" + op + "' exige operandos do mesmo tipo, mas são "
                        + left + " e " + right + ".",
                    opCtx.getStart()
                );
            }
        } else if ((left != Type.INT && left != Type.FLOAT) || left != right) {
            throw new SemanticException(
                "operador '" + op + "' exige operandos numéricos do mesmo tipo.",
                opCtx.getStart()
            );
        }
        return Type.BOOLEAN;
    }

    private void declare(String name, Symbol symbol, Token token) {
        var scope = scopes.peek();
        if (scope.containsKey(name)) {
            throw new SemanticException(
                "'" + name + "' já declarado neste escopo.",
                token
            );
        }
        scope.put(name, symbol);
    }

    private Symbol lookup(String name) {
        for (var scope : scopes) {
            var symbol = scope.get(name);
            if (symbol != null) {
                return symbol;
            }
        }
        return null;
    }
}
