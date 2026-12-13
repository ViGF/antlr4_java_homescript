package com.uepb.cli;

import java.io.File;
import java.util.concurrent.Callable;

import com.uepb.interfaces.CompilerEngine;

import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

@Command(name = "compilador-antlr", mixinStandardHelpOptions = true, version = "1.0",
    description = "Compila e executa arquivos da linguagem HomeScript usando ANTLR4"
)
public class CompilerCLI implements Callable<Integer>{

    @Option(names = {"-i", "--input"}, required = true, description = "O arquivo fonte .homescript")
    private File input;

    @Option(names = {"-v", "--verbose"}, description = "Mostra árvore sintática (parse tree do ANTLR em janela)")
    private boolean verbose = false;

    @Option(names = {"-a", "--ast"}, description = "Imprime a AST (árvore sintática abstrata) no console")
    private boolean showAst = false;

    private final CompilerEngine engine;

    public CompilerCLI(CompilerEngine engine){
        this.engine = engine;
    }

    @Override
    public Integer call() throws Exception {
        try {
            engine.execute(input, null, verbose, showAst);
            return 0;
        } catch (Exception error) {
            System.err.println(error.getMessage());
            return 1;
        }
    }
}
