package com.uepb.homescript.ast;

import java.util.List;

import com.uepb.homescript.DeviceKind;
import com.uepb.homescript.Type;

/**
 * Árvore Sintática Abstrata (AST) da linguagem HomeScript.
 *
 * Diferente da parse tree do ANTLR (que guarda todos os tokens e regras da gramática,
 * inclusive ponto e vírgula, parênteses e chaves), a AST guarda apenas o que importa
 * para o significado do programa. É a AST que a análise semântica e o interpretador usam.
 *
 * Todo nó guarda a linha e a coluna do token mais relevante dele, para as mensagens de erro.
 */
public final class Ast {

    private Ast() {
    }

    /** Posição (linha, coluna) no código-fonte. */
    public record Pos(int line, int column) {
    }

    public sealed interface Node {
        int line();

        int column();
    }

    // ------------------------------------------------------------------
    // Programa e blocos
    // ------------------------------------------------------------------

    public record Program(List<Stmt> statements, int line, int column) implements Node {
    }

    public record Block(List<Stmt> statements, int line, int column) implements Node {
    }

    // ------------------------------------------------------------------
    // Instruções
    // ------------------------------------------------------------------

    public sealed interface Stmt extends Node {
    }

    /** dispositivo interruptor lampada;  (posição = nome do dispositivo) */
    public record DeviceDecl(DeviceKind kind, String name, int line, int column) implements Stmt {
    }

    /** int x = expr;  (posição = nome da variável) */
    public record VarDecl(Type type, String name, Expr value, int line, int column) implements Stmt {
    }

    /** x = expr;  (posição = nome da variável) */
    public record Assign(String name, Expr value, int line, int column) implements Stmt {
    }

    /** IMPRIMIR a, b, c; */
    public record Print(List<Expr> args, int line, int column) implements Stmt {
    }

    /** SE cond { ... } SENAO { ... }  (elseBlock é null quando não há SENAO) */
    public record If(Expr condition, Block thenBlock, Block elseBlock, int line, int column)
        implements Stmt {
    }

    /** ENQUANTO cond { ... } */
    public record While(Expr condition, Block body, int line, int column) implements Stmt {
    }

    public enum DeviceAction {
        LIGAR, DESLIGAR, AUMENTAR, DIMINUIR;

        public boolean isSwitchAction() {
            return this == LIGAR || this == DESLIGAR;
        }
    }

    /** LIGAR lampada;  ou  AUMENTAR ventilador 2;  (amount é null em LIGAR/DESLIGAR) */
    public record DeviceCommand(DeviceAction action, String device, Expr amount, int line, int column)
        implements Stmt {
    }

    // ------------------------------------------------------------------
    // Expressões
    // ------------------------------------------------------------------

    public sealed interface Expr extends Node {
    }

    public record IntLit(int value, int line, int column) implements Expr {
    }

    public record FloatLit(double value, int line, int column) implements Expr {
    }

    public record StringLit(String value, int line, int column) implements Expr {
    }

    public record VarRef(String name, int line, int column) implements Expr {
    }

    /** -x ou +x  (posição = operador) */
    public record Unary(String op, Expr operand, int line, int column) implements Expr {
    }

    /** a + b, a * b, a == b, a < b ...  (posição = operador) */
    public record Binary(String op, Expr left, Expr right, int line, int column) implements Expr {

        public boolean isComparison() {
            return switch (op) {
                case "==", "!=", ">", "<", ">=", "<=" -> true;
                default -> false;
            };
        }
    }

    /** Posição onde a expressão começa no código (o início do operando mais à esquerda). */
    public static Pos startOf(Expr expr) {
        return switch (expr) {
            case Binary b -> startOf(b.left());
            default -> new Pos(expr.line(), expr.column());
        };
    }
}
