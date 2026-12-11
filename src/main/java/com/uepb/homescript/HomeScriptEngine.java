package com.uepb.homescript;

import java.io.File;

import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;

import com.uepb.gui.GuiVizualizerTask;
import com.uepb.interfaces.CompilerEngine;

public class HomeScriptEngine implements CompilerEngine {

    @Override
    public void execute(File input, File output, boolean verbose) throws Exception {
        var charStream = CharStreams.fromPath(input.toPath());
        var lexer = new HomeScriptLexer(charStream);
        var tokens = new CommonTokenStream(lexer);
        var parser = new HomeScriptParser(tokens);
        var tree = parser.program();

        if (parser.getNumberOfSyntaxErrors() > 0) {
            throw new IllegalArgumentException("Erro de sintaxe em " + input.getName());
        }

        new SemanticAnalyzer().visit(tree);
        new Interpreter().visit(tree);

        if (verbose) {
            new GuiVizualizerTask(parser, tree).run();
        }
    }
}
