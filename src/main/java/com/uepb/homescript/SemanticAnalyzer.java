package com.uepb.homescript;

import com.uepb.exceptions.SemanticException;
import com.uepb.homescript.ast.Ast;
import com.uepb.homescript.ast.Ast.Assign;
import com.uepb.homescript.ast.Ast.Binary;
import com.uepb.homescript.ast.Ast.Block;
import com.uepb.homescript.ast.Ast.DeviceCommand;
import com.uepb.homescript.ast.Ast.DeviceDecl;
import com.uepb.homescript.ast.Ast.Expr;
import com.uepb.homescript.ast.Ast.FloatLit;
import com.uepb.homescript.ast.Ast.If;
import com.uepb.homescript.ast.Ast.IntLit;
import com.uepb.homescript.ast.Ast.Print;
import com.uepb.homescript.ast.Ast.Program;
import com.uepb.homescript.ast.Ast.Stmt;
import com.uepb.homescript.ast.Ast.StringLit;
import com.uepb.homescript.ast.Ast.Unary;
import com.uepb.homescript.ast.Ast.VarDecl;
import com.uepb.homescript.ast.Ast.VarRef;
import com.uepb.homescript.ast.Ast.While;

/**
 * Análise semântica sobre a AST: usa a tabela de símbolos para checar escopo,
 * declarações e tipos. Para no primeiro erro, com linha e coluna.
 */
public class SemanticAnalyzer {

    private final SymbolTable symbols = new SymbolTable();

    public void analyze(Program program) {
        for (var statement : program.statements()) {
            check(statement);
        }
    }

    // ------------------------------------------------------------------
    // Instruções
    // ------------------------------------------------------------------

    private void check(Stmt stmt) {
        switch (stmt) {
            case DeviceDecl d ->
                symbols.declare(d.name(), new Symbol.Device(d.kind()), d.line(), d.column());
            case VarDecl v -> {
                var actual = typeOf(v.value());
                if (actual != v.type()) {
                    throw error("tipo incompatível: esperava " + v.type()
                        + ", mas a expressão é " + actual, v.value());
                }
                symbols.declare(v.name(), new Symbol.Variable(v.type()), v.line(), v.column());
            }
            case Assign a -> checkAssign(a);
            case Print p -> p.args().forEach(this::typeOf);
            case If i -> {
                requireBoolean(typeOf(i.condition()), i.condition());
                checkBlock(i.thenBlock());
                if (i.elseBlock() != null) {
                    checkBlock(i.elseBlock());
                }
            }
            case While w -> {
                requireBoolean(typeOf(w.condition()), w.condition());
                checkBlock(w.body());
            }
            case DeviceCommand c -> checkDeviceCommand(c);
        }
    }

    private void checkBlock(Block block) {
        symbols.enterScope();
        try {
            for (var statement : block.statements()) {
                check(statement);
            }
        } finally {
            symbols.exitScope();
        }
    }

    private void checkAssign(Assign a) {
        var symbol = symbols.lookup(a.name());
        if (symbol == null) {
            throw new SemanticException("variável '" + a.name() + "' não declarada.", a.line(), a.column());
        }
        if (symbol instanceof Symbol.Device) {
            throw new SemanticException(
                "'" + a.name() + "' é um dispositivo e não pode ser atribuído.", a.line(), a.column());
        }
        var expected = ((Symbol.Variable) symbol).type();
        var actual = typeOf(a.value());
        if (actual != expected) {
            throw error("tipo incompatível: esperava " + expected + ", mas a expressão é " + actual,
                a.value());
        }
    }

    private void checkDeviceCommand(DeviceCommand c) {
        var symbol = symbols.lookup(c.device());
        if (!(symbol instanceof Symbol.Device device)) {
            throw new SemanticException(
                "dispositivo '" + c.device() + "' não declarado.", c.line(), c.column());
        }
        if (c.action().isSwitchAction()) {
            if (device.kind() != DeviceKind.INTERRUPTOR) {
                throw new SemanticException(
                    "dispositivo '" + c.device() + "' é regulável e não aceita LIGAR/DESLIGAR.",
                    c.line(), c.column());
            }
            return;
        }
        if (device.kind() != DeviceKind.REGULAVEL) {
            throw new SemanticException(
                "dispositivo '" + c.device() + "' é interruptor e não aceita AUMENTAR/DIMINUIR.",
                c.line(), c.column());
        }
        var operandType = typeOf(c.amount());
        if (operandType != Type.INT && operandType != Type.FLOAT) {
            throw error("o operando de AUMENTAR/DIMINUIR deve ser numérico (INT ou FLOAT), mas é "
                + operandType + ".", c.amount());
        }
    }

    private void requireBoolean(Type type, Expr condition) {
        if (type != Type.BOOLEAN) {
            throw error("a condição deve ser uma expressão booleana (comparação), mas é " + type + ".",
                condition);
        }
    }

    // ------------------------------------------------------------------
    // Expressões: retornam o tipo da expressão
    // ------------------------------------------------------------------

    private Type typeOf(Expr expr) {
        return switch (expr) {
            case IntLit e -> Type.INT;
            case FloatLit e -> Type.FLOAT;
            case StringLit e -> Type.STRING;
            case VarRef v -> typeOfVariable(v);
            case Unary u -> {
                var operand = typeOf(u.operand());
                if (!isNumeric(operand)) {
                    throw new SemanticException(
                        "operador unário exige operando numérico (INT ou FLOAT), mas é " + operand + ".",
                        u.line(), u.column());
                }
                yield operand;
            }
            case Binary b -> b.isComparison() ? typeOfComparison(b) : typeOfArithmetic(b);
        };
    }

    private Type typeOfVariable(VarRef v) {
        var symbol = symbols.lookup(v.name());
        if (symbol == null) {
            throw new SemanticException("variável '" + v.name() + "' não declarada.", v.line(), v.column());
        }
        if (symbol instanceof Symbol.Device) {
            throw new SemanticException(
                "'" + v.name() + "' é um dispositivo e não pode ser usado como valor.",
                v.line(), v.column());
        }
        return ((Symbol.Variable) symbol).type();
    }

    private Type typeOfArithmetic(Binary b) {
        var left = typeOf(b.left());
        var right = typeOf(b.right());
        if (!isNumeric(left)) {
            throw new SemanticException(
                "operador '" + b.op() + "' exige operando numérico à esquerda, mas é " + left + ".",
                b.line(), b.column());
        }
        if (!isNumeric(right)) {
            throw new SemanticException(
                "operador '" + b.op() + "' exige operando numérico à direita, mas é " + right + ".",
                b.line(), b.column());
        }
        if (left != right) {
            throw new SemanticException(
                "operador '" + b.op() + "' não pode misturar " + left + " e " + right
                    + " (tipagem estrita).", b.line(), b.column());
        }
        if (b.op().equals("/") && isZeroLiteral(b.right())) {
            throw error("divisão por zero.", b.right());
        }
        return left;
    }

    private Type typeOfComparison(Binary b) {
        var left = typeOf(b.left());
        var right = typeOf(b.right());
        if (b.op().equals("==") || b.op().equals("!=")) {
            if (left != right) {
                throw new SemanticException(
                    "operador '" + b.op() + "' exige operandos do mesmo tipo, mas são "
                        + left + " e " + right + ".", b.line(), b.column());
            }
        } else if (!isNumeric(left) || left != right) {
            throw new SemanticException(
                "operador '" + b.op() + "' exige operandos numéricos do mesmo tipo.",
                b.line(), b.column());
        }
        return Type.BOOLEAN;
    }

    private static boolean isNumeric(Type type) {
        return type == Type.INT || type == Type.FLOAT;
    }

    private static boolean isZeroLiteral(Expr expr) {
        return (expr instanceof IntLit i && i.value() == 0)
            || (expr instanceof FloatLit f && f.value() == 0.0);
    }

    /** Erro posicionado no início da expressão. */
    private static SemanticException error(String message, Expr expr) {
        var pos = Ast.startOf(expr);
        return new SemanticException(message, pos.line(), pos.column());
    }
}
