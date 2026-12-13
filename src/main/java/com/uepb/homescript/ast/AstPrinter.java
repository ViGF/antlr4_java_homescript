package com.uepb.homescript.ast;

import com.uepb.homescript.ast.Ast.Assign;
import com.uepb.homescript.ast.Ast.Binary;
import com.uepb.homescript.ast.Ast.Block;
import com.uepb.homescript.ast.Ast.DeviceCommand;
import com.uepb.homescript.ast.Ast.DeviceDecl;
import com.uepb.homescript.ast.Ast.FloatLit;
import com.uepb.homescript.ast.Ast.If;
import com.uepb.homescript.ast.Ast.IntLit;
import com.uepb.homescript.ast.Ast.Node;
import com.uepb.homescript.ast.Ast.Print;
import com.uepb.homescript.ast.Ast.Program;
import com.uepb.homescript.ast.Ast.StringLit;
import com.uepb.homescript.ast.Ast.Unary;
import com.uepb.homescript.ast.Ast.VarDecl;
import com.uepb.homescript.ast.Ast.VarRef;
import com.uepb.homescript.ast.Ast.While;

/** Imprime a AST em texto, uma linha por nó, com recuo para mostrar a hierarquia. */
public final class AstPrinter {

    private final StringBuilder out = new StringBuilder();

    private AstPrinter() {
    }

    public static String print(Program program) {
        var printer = new AstPrinter();
        printer.node(program, 0);
        return printer.out.toString();
    }

    private void line(int depth, String text) {
        out.append("  ".repeat(depth)).append(text).append(System.lineSeparator());
    }

    private void node(Node node, int depth) {
        switch (node) {
            case Program p -> {
                line(depth, "Program");
                p.statements().forEach(s -> node(s, depth + 1));
            }
            case Block b -> {
                line(depth, "Block");
                b.statements().forEach(s -> node(s, depth + 1));
            }
            case DeviceDecl d -> line(depth,
                "DeviceDecl " + d.kind().name().toLowerCase() + " " + d.name() + at(d));
            case VarDecl v -> {
                line(depth, "VarDecl " + v.type().name().toLowerCase() + " " + v.name() + at(v));
                node(v.value(), depth + 1);
            }
            case Assign a -> {
                line(depth, "Assign " + a.name() + at(a));
                node(a.value(), depth + 1);
            }
            case Print p -> {
                line(depth, "Print" + at(p));
                p.args().forEach(e -> node(e, depth + 1));
            }
            case If i -> {
                line(depth, "If" + at(i));
                line(depth + 1, "condition");
                node(i.condition(), depth + 2);
                line(depth + 1, "then");
                node(i.thenBlock(), depth + 2);
                if (i.elseBlock() != null) {
                    line(depth + 1, "else");
                    node(i.elseBlock(), depth + 2);
                }
            }
            case While w -> {
                line(depth, "While" + at(w));
                line(depth + 1, "condition");
                node(w.condition(), depth + 2);
                line(depth + 1, "body");
                node(w.body(), depth + 2);
            }
            case DeviceCommand c -> {
                line(depth, "DeviceCommand " + c.action() + " " + c.device() + at(c));
                if (c.amount() != null) {
                    node(c.amount(), depth + 1);
                }
            }
            case IntLit e -> line(depth, "IntLit " + e.value());
            case FloatLit e -> line(depth, "FloatLit " + e.value());
            case StringLit e -> line(depth, "StringLit \"" + e.value() + "\"");
            case VarRef e -> line(depth, "VarRef " + e.name());
            case Unary u -> {
                line(depth, "Unary " + u.op());
                node(u.operand(), depth + 1);
            }
            case Binary b -> {
                line(depth, "Binary " + b.op());
                node(b.left(), depth + 1);
                node(b.right(), depth + 1);
            }
        }
    }

    private static String at(Node node) {
        return "  (linha " + node.line() + ")";
    }
}
