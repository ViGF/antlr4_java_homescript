package com.uepb.homescript;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.StringJoiner;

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
import com.uepb.homescript.ast.Ast.Print;
import com.uepb.homescript.ast.Ast.Program;
import com.uepb.homescript.ast.Ast.Stmt;
import com.uepb.homescript.ast.Ast.StringLit;
import com.uepb.homescript.ast.Ast.Unary;
import com.uepb.homescript.ast.Ast.VarDecl;
import com.uepb.homescript.ast.Ast.VarRef;
import com.uepb.homescript.ast.Ast.While;

/**
 * Backend: interpretador que executa a AST (já validada pelo SemanticAnalyzer).
 * Valores em tempo de execução: Integer (int), Double (float), String, Boolean.
 * Dispositivos: interruptor guarda Boolean (ligado/desligado), regulável guarda um número.
 */
public class Interpreter {

    private static final int MAX_ITERATIONS = 100_000;

    private final Deque<Map<String, Object>> scopes = new ArrayDeque<>();
    private final Map<String, Object> devices = new HashMap<>();

    public Interpreter() {
        scopes.push(new HashMap<>());
    }

    public void run(Program program) {
        for (var statement : program.statements()) {
            exec(statement);
        }
    }

    // ------------------------------------------------------------------
    // Instruções
    // ------------------------------------------------------------------

    private void exec(Stmt stmt) {
        switch (stmt) {
            case DeviceDecl d ->
                devices.put(d.name(), d.kind() == DeviceKind.INTERRUPTOR ? Boolean.FALSE : (Object) 0);
            case VarDecl v -> scopes.peek().put(v.name(), eval(v.value()));
            case Assign a -> assign(a);
            case Print p -> {
                var joiner = new StringJoiner(" ");
                for (var arg : p.args()) {
                    joiner.add(String.valueOf(eval(arg)));
                }
                System.out.println(joiner);
            }
            case If i -> {
                if ((Boolean) eval(i.condition())) {
                    execBlock(i.thenBlock());
                } else if (i.elseBlock() != null) {
                    execBlock(i.elseBlock());
                }
            }
            case While w -> {
                var iterations = 0;
                while ((Boolean) eval(w.condition())) {
                    if (++iterations > MAX_ITERATIONS) {
                        throw new IllegalStateException(
                            "limite de iterações excedido (" + MAX_ITERATIONS + ") — possível loop infinito."
                        );
                    }
                    execBlock(w.body());
                }
            }
            case DeviceCommand c -> execCommand(c);
        }
    }

    private void execBlock(Block block) {
        scopes.push(new HashMap<>());
        try {
            for (var statement : block.statements()) {
                exec(statement);
            }
        } finally {
            scopes.pop();
        }
    }

    private void assign(Assign a) {
        var value = eval(a.value());
        for (var scope : scopes) {
            if (scope.containsKey(a.name())) {
                scope.put(a.name(), value);
                return;
            }
        }
        throw new IllegalStateException("variável '" + a.name() + "' não declarada.");
    }

    private void execCommand(DeviceCommand c) {
        switch (c.action()) {
            case LIGAR -> devices.put(c.device(), Boolean.TRUE);
            case DESLIGAR -> devices.put(c.device(), Boolean.FALSE);
            case AUMENTAR, DIMINUIR -> {
                var delta = (Number) eval(c.amount());
                var current = (Number) devices.get(c.device());
                devices.put(c.device(), applyLevel(current, delta, c.action() == DeviceAction.DIMINUIR));
            }
        }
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

    // ------------------------------------------------------------------
    // Expressões
    // ------------------------------------------------------------------

    private Object eval(Expr expr) {
        return switch (expr) {
            case IntLit e -> e.value();
            case FloatLit e -> e.value();
            case StringLit e -> e.value();
            case VarRef v -> lookup(v.name());
            case Unary u -> {
                var value = eval(u.operand());
                if (!u.op().equals("-")) {
                    yield value;
                }
                yield (value instanceof Integer i) ? (Object) (-i) : (Object) (-((Double) value));
            }
            case Binary b -> evalBinary(b);
        };
    }

    private Object lookup(String name) {
        for (var scope : scopes) {
            if (scope.containsKey(name)) {
                return scope.get(name);
            }
        }
        throw new IllegalStateException("variável '" + name + "' não declarada.");
    }

    private Object evalBinary(Binary b) {
        var left = eval(b.left());
        var right = eval(b.right());
        return switch (b.op()) {
            case "==" -> left.equals(right);
            case "!=" -> !left.equals(right);
            case ">" -> compare(left, right) > 0;
            case "<" -> compare(left, right) < 0;
            case ">=" -> compare(left, right) >= 0;
            case "<=" -> compare(left, right) <= 0;
            default -> applyNumeric((Number) left, (Number) right, b.op());
        };
    }

    private int compare(Object left, Object right) {
        if (left instanceof Integer li && right instanceof Integer ri) {
            return Integer.compare(li, ri);
        }
        return Double.compare(((Number) left).doubleValue(), ((Number) right).doubleValue());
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
            case "/" -> {
                if (right.intValue() == 0) {
                    throw new IllegalStateException("Erro de Execução: divisão por zero.");
                }
                yield left.intValue() / right.intValue();
            }
            default -> throw new IllegalStateException("operador inválido: " + op);
        };
    }
}
