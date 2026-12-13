package com.uepb.homescript.ast;

import java.util.ArrayList;
import java.util.List;

import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.tree.ParseTree;
import org.antlr.v4.runtime.tree.TerminalNode;

import com.uepb.exceptions.SemanticException;
import com.uepb.homescript.DeviceKind;
import com.uepb.homescript.HomeScriptBaseVisitor;
import com.uepb.homescript.HomeScriptParser.AdditiveExpressionContext;
import com.uepb.homescript.HomeScriptParser.AssignmentContext;
import com.uepb.homescript.HomeScriptParser.BlockContext;
import com.uepb.homescript.HomeScriptParser.ComparisonContext;
import com.uepb.homescript.HomeScriptParser.ConditionalContext;
import com.uepb.homescript.HomeScriptParser.DeviceCommandContext;
import com.uepb.homescript.HomeScriptParser.DeviceDeclarationContext;
import com.uepb.homescript.HomeScriptParser.ExpressionContext;
import com.uepb.homescript.HomeScriptParser.MultiplicativeExpressionContext;
import com.uepb.homescript.HomeScriptParser.PrimaryExpressionContext;
import com.uepb.homescript.HomeScriptParser.PrintStatementContext;
import com.uepb.homescript.HomeScriptParser.ProgramContext;
import com.uepb.homescript.HomeScriptParser.StatementContext;
import com.uepb.homescript.HomeScriptParser.UnaryExpressionContext;
import com.uepb.homescript.HomeScriptParser.VariableDeclarationContext;
import com.uepb.homescript.HomeScriptParser.WhileLoopContext;
import com.uepb.homescript.Type;
import com.uepb.homescript.ast.Ast.Assign;
import com.uepb.homescript.ast.Ast.Binary;
import com.uepb.homescript.ast.Ast.Block;
import com.uepb.homescript.ast.Ast.DeviceAction;
import com.uepb.homescript.ast.Ast.DeviceCommand;
import com.uepb.homescript.ast.Ast.DeviceDecl;
import com.uepb.homescript.ast.Ast.Expr;
import com.uepb.homescript.ast.Ast.FloatLit;
import com.uepb.homescript.ast.Ast.If;
import com.uepb.homescript.ast.Ast.IntLit;
import com.uepb.homescript.ast.Ast.Node;
import com.uepb.homescript.ast.Ast.Print;
import com.uepb.homescript.ast.Ast.Program;
import com.uepb.homescript.ast.Ast.Stmt;
import com.uepb.homescript.ast.Ast.StringLit;
import com.uepb.homescript.ast.Ast.Unary;
import com.uepb.homescript.ast.Ast.VarDecl;
import com.uepb.homescript.ast.Ast.VarRef;
import com.uepb.homescript.ast.Ast.While;

/**
 * Converte a parse tree do ANTLR na AST do HomeScript.
 * Roda depois da análise sintática (só chega aqui se não houve erro léxico/sintático).
 */
public class AstBuilder extends HomeScriptBaseVisitor<Node> {

    public Program build(ProgramContext tree) {
        return (Program) visit(tree);
    }

    // ------------------------------------------------------------------
    // Programa, blocos e instruções
    // ------------------------------------------------------------------

    @Override
    public Node visitProgram(ProgramContext ctx) {
        return new Program(statements(ctx.statement()), line(ctx.getStart()), col(ctx.getStart()));
    }

    @Override
    public Node visitBlock(BlockContext ctx) {
        return new Block(statements(ctx.statement()), line(ctx.getStart()), col(ctx.getStart()));
    }

    private List<Stmt> statements(List<StatementContext> contexts) {
        var result = new ArrayList<Stmt>();
        for (var statement : contexts) {
            // statement tem sempre um único filho (deviceDeclaration, assignment, ...)
            result.add((Stmt) visit(statement.getChild(0)));
        }
        return result;
    }

    @Override
    public Node visitDeviceDeclaration(DeviceDeclarationContext ctx) {
        var kind = ctx.deviceKind().REGULAVEL() != null ? DeviceKind.REGULAVEL : DeviceKind.INTERRUPTOR;
        var id = ctx.ID().getSymbol();
        return new DeviceDecl(kind, id.getText(), line(id), col(id));
    }

    @Override
    public Node visitVariableDeclaration(VariableDeclarationContext ctx) {
        var pt = ctx.primitiveType();
        Type type = pt.INT_TYPE() != null ? Type.INT : pt.FLOAT_TYPE() != null ? Type.FLOAT : Type.STRING;
        var id = ctx.ID().getSymbol();
        return new VarDecl(type, id.getText(), expr(ctx.expression()), line(id), col(id));
    }

    @Override
    public Node visitAssignment(AssignmentContext ctx) {
        var id = ctx.ID().getSymbol();
        return new Assign(id.getText(), expr(ctx.expression()), line(id), col(id));
    }

    @Override
    public Node visitPrintStatement(PrintStatementContext ctx) {
        var args = new ArrayList<Expr>();
        for (var e : ctx.expression()) {
            args.add(expr(e));
        }
        return new Print(args, line(ctx.getStart()), col(ctx.getStart()));
    }

    @Override
    public Node visitConditional(ConditionalContext ctx) {
        var thenBlock = (Block) visit(ctx.block(0));
        var elseBlock = ctx.block().size() > 1 ? (Block) visit(ctx.block(1)) : null;
        return new If(expr(ctx.expression()), thenBlock, elseBlock,
            line(ctx.getStart()), col(ctx.getStart()));
    }

    @Override
    public Node visitWhileLoop(WhileLoopContext ctx) {
        return new While(expr(ctx.expression()), (Block) visit(ctx.block()),
            line(ctx.getStart()), col(ctx.getStart()));
    }

    @Override
    public Node visitDeviceCommand(DeviceCommandContext ctx) {
        var id = ctx.ID().getSymbol();
        if (ctx.switchAction() != null) {
            var action = ctx.switchAction().LIGAR() != null ? DeviceAction.LIGAR : DeviceAction.DESLIGAR;
            return new DeviceCommand(action, id.getText(), null, line(id), col(id));
        }
        var action = ctx.levelAction().AUMENTAR() != null ? DeviceAction.AUMENTAR : DeviceAction.DIMINUIR;
        return new DeviceCommand(action, id.getText(), expr(ctx.expression()), line(id), col(id));
    }

    // ------------------------------------------------------------------
    // Expressões
    // ------------------------------------------------------------------

    private Expr expr(ParseTree tree) {
        return (Expr) visit(tree);
    }

    @Override
    public Node visitExpression(ExpressionContext ctx) {
        return visit(ctx.comparison());
    }

    @Override
    public Node visitComparison(ComparisonContext ctx) {
        var left = expr(ctx.additiveExpression(0));
        var opCtx = ctx.comparisonOperator();
        if (opCtx == null) {
            return left;
        }
        var right = expr(ctx.additiveExpression(1));
        var op = opCtx.getStart();
        return new Binary(op.getText(), left, right, line(op), col(op));
    }

    @Override
    public Node visitAdditiveExpression(AdditiveExpressionContext ctx) {
        return leftAssociative(ctx);
    }

    @Override
    public Node visitMultiplicativeExpression(MultiplicativeExpressionContext ctx) {
        return leftAssociative(ctx);
    }

    /** a - b - c  vira  Binary(-, Binary(-, a, b), c): associatividade à esquerda. */
    private Expr leftAssociative(ParserRuleContext ctx) {
        Expr result = null;
        Token op = null;
        for (ParseTree child : ctx.children) {
            if (child instanceof TerminalNode terminal) {
                op = terminal.getSymbol();
                continue;
            }
            var operand = expr(child);
            result = (result == null)
                ? operand
                : new Binary(op.getText(), result, operand, line(op), col(op));
        }
        return result;
    }

    @Override
    public Node visitUnaryExpression(UnaryExpressionContext ctx) {
        if (ctx.unaryExpression() == null) {
            return visit(ctx.primaryExpression());
        }
        var op = ctx.getStart();
        return new Unary(op.getText(), expr(ctx.unaryExpression()), line(op), col(op));
    }

    @Override
    public Node visitPrimaryExpression(PrimaryExpressionContext ctx) {
        if (ctx.INTEGER() != null) {
            var token = ctx.INTEGER().getSymbol();
            try {
                return new IntLit(Integer.parseInt(token.getText()), line(token), col(token));
            } catch (NumberFormatException e) {
                throw new SemanticException(
                    "literal inteiro fora do intervalo: " + token.getText(), token);
            }
        }
        if (ctx.FLOAT() != null) {
            var token = ctx.FLOAT().getSymbol();
            return new FloatLit(Double.parseDouble(token.getText()), line(token), col(token));
        }
        if (ctx.STRING() != null) {
            var token = ctx.STRING().getSymbol();
            var text = token.getText();
            return new StringLit(text.substring(1, text.length() - 1), line(token), col(token));
        }
        if (ctx.ID() != null) {
            var token = ctx.ID().getSymbol();
            return new VarRef(token.getText(), line(token), col(token));
        }
        // ( expressão ): os parênteses somem na AST, só a expressão de dentro fica
        return visit(ctx.expression());
    }

    private static int line(Token token) {
        return token.getLine();
    }

    private static int col(Token token) {
        return token.getCharPositionInLine();
    }
}
