package com.uepb.interfaces;

import java.io.File;

public interface CompilerEngine {
    void execute(File input, File output, boolean verbose) throws Exception;

    /** Igual ao execute acima, mas também permite pedir que a AST seja impressa no console. */
    default void execute(File input, File output, boolean verbose, boolean showAst) throws Exception {
        execute(input, output, verbose);
    }
}
