package com.uepb.exceptions;

import org.antlr.v4.runtime.Token;

public class SemanticException extends RuntimeException{
    public SemanticException(String message, Token token){
        this(message, token.getLine(), token.getCharPositionInLine());
    }

    public SemanticException(String message, int line, int column){
        super("Erro Semântico[%d, %d]: %s".formatted(line, column, message));
    }
}
