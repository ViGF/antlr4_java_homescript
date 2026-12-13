package com.uepb.exceptions;

/**
 * Erro das fases léxica e sintática. A mensagem pode ter várias linhas
 * (uma por erro encontrado), no formato "Erro Léxico[linha, coluna]: ...".
 */
public class CompilationException extends RuntimeException {
    public CompilationException(String message) {
        super(message);
    }
}
