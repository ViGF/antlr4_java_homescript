package com.uepb.homescript;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import org.antlr.v4.runtime.BaseErrorListener;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.Recognizer;

import com.uepb.exceptions.CompilationException;

/**
 * Listener de erros do ANTLR. Substitui o ConsoleErrorListener padrão (que só imprimia
 * no stderr e deixava a compilação continuar) e junta todos os erros de uma fase,
 * no formato "Erro Léxico[linha, coluna]: mensagem".
 */
public class ErrorCollector extends BaseErrorListener {

    private static final Pattern MISMATCHED = Pattern.compile("^mismatched input (.+) expecting (.+)$");
    private static final Pattern EXTRANEOUS = Pattern.compile("^extraneous input (.+) expecting (.+)$");
    private static final Pattern MISSING = Pattern.compile("^missing (.+) at (.+)$");
    private static final Pattern NO_VIABLE = Pattern.compile("^no viable alternative at input (.+)$");
    private static final String LEXER_PREFIX = "token recognition error at: ";

    private final String phase;
    private final List<String> errors = new ArrayList<>();

    /** @param phase nome da fase que aparece na mensagem: "Léxico" ou "Sintático" */
    public ErrorCollector(String phase) {
        this.phase = phase;
    }

    @Override
    public void syntaxError(Recognizer<?, ?> recognizer, Object offendingSymbol, int line,
                            int charPositionInLine, String msg, RecognitionException e) {
        errors.add("Erro %s[%d, %d]: %s".formatted(phase, line, charPositionInLine, translate(msg)));
    }

    public boolean hasErrors() {
        return !errors.isEmpty();
    }

    public void throwIfAny() {
        if (hasErrors()) {
            throw new CompilationException(String.join(System.lineSeparator(), errors));
        }
    }

    private static String unexpected(String found, String expected) {
        if (found.equals("'<EOF>'")) {
            return "fim do arquivo inesperado (algum bloco ficou sem '}'?), esperado " + expected;
        }
        return "token inesperado " + found + ", esperado " + expected;
    }

    private static String translate(String msg) {
        if (msg.startsWith(LEXER_PREFIX)) {
            var text = msg.substring(LEXER_PREFIX.length());
            if (text.length() >= 2 && text.startsWith("'") && text.endsWith("'")) {
                text = text.substring(1, text.length() - 1);
            }
            if (text.startsWith("\"")) {
                return "string não finalizada (faltou fechar as aspas)";
            }
            return "caractere inválido '" + text + "'";
        }
        String result = msg;
        var m = MISMATCHED.matcher(msg);
        if (m.matches()) {
            result = unexpected(m.group(1), m.group(2));
        } else if ((m = EXTRANEOUS.matcher(msg)).matches()) {
            result = unexpected(m.group(1), m.group(2));
        } else if ((m = MISSING.matcher(msg)).matches()) {
            result = "faltando " + m.group(1) + " antes de " + m.group(2);
        } else if ((m = NO_VIABLE.matcher(msg)).matches()) {
            result = "construção inválida perto de " + m.group(1);
        }
        return result.replace("'<EOF>'", "fim do arquivo").replace("<EOF>", "fim do arquivo");
    }
}
