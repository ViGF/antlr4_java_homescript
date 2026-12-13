package com.uepb.homescript;

import java.io.File;

import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;

import com.uepb.gui.GuiVizualizerTask;
import com.uepb.homescript.ast.AstBuilder;
import com.uepb.homescript.ast.AstPrinter;
import com.uepb.interfaces.CompilerEngine;

/**
 * Pipeline do compilador/interpretador HomeScript:
 * 1) análise léxica  2) análise sintática  3) construção da AST
 * 4) análise semântica (tabela de símbolos)  5) execução (interpretador sobre a AST).
 * Cada fase só roda se a anterior não encontrou erros.
 */
public class HomeScriptEngine implements CompilerEngine {

    @Override
    public void execute(File input, File output, boolean verbose) throws Exception {
        execute(input, output, verbose, false);
    }

    @Override
    public void execute(File input, File output, boolean verbose, boolean showAst) throws Exception {
        var charStream = CharStreams.fromPath(input.toPath());

        // 1) Análise léxica: tokens.fill() força o lexer a ler o arquivo inteiro,
        //    então todos os caracteres inválidos são reportados de uma vez (com a linha).
        var lexicalErrors = new ErrorCollector("Léxico");
        var lexer = new HomeScriptLexer(charStream);
        lexer.removeErrorListeners();
        lexer.addErrorListener(lexicalErrors);
        var tokens = new CommonTokenStream(lexer);
        tokens.fill();
        lexicalErrors.throwIfAny();

        // 2) Análise sintática
        var syntaxErrors = new ErrorCollector("Sintático");
        var parser = new HomeScriptParser(tokens);
        parser.removeErrorListeners();
        parser.addErrorListener(syntaxErrors);
        var tree = parser.program();
        syntaxErrors.throwIfAny();

        // 3) AST
        var ast = new AstBuilder().build(tree);
        if (showAst) {
            System.out.println("=== AST ===");
            System.out.print(AstPrinter.print(ast));
            System.out.println("===========");
        }

        // 4) Análise semântica
        new SemanticAnalyzer().analyze(ast);

        // 5) Execução
        new Interpreter().run(ast);

        if (verbose) {
            new GuiVizualizerTask(parser, tree).run();
        }
    }
}
