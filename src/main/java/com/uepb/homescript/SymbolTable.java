package com.uepb.homescript;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

import com.uepb.exceptions.SemanticException;

/**
 * Tabela de símbolos com escopos aninhados.
 * Cada bloco ({ ... }) abre um escopo novo; a busca vai do escopo mais interno
 * para o mais externo, e a declaração só confere duplicidade no escopo atual
 * (por isso uma variável de um bloco pode "sombrear" uma de fora).
 */
public class SymbolTable {

    private final Deque<Map<String, Symbol>> scopes = new ArrayDeque<>();

    public SymbolTable() {
        enterScope(); // escopo global
    }

    public void enterScope() {
        scopes.push(new HashMap<>());
    }

    public void exitScope() {
        scopes.pop();
    }

    public void declare(String name, Symbol symbol, int line, int column) {
        var scope = scopes.peek();
        if (scope.containsKey(name)) {
            throw new SemanticException("'" + name + "' já declarado neste escopo.", line, column);
        }
        scope.put(name, symbol);
    }

    /** Procura do escopo mais interno ao global. Retorna null se não existir. */
    public Symbol lookup(String name) {
        for (var scope : scopes) {
            var symbol = scope.get(name);
            if (symbol != null) {
                return symbol;
            }
        }
        return null;
    }
}
