# 📚 ANTLR4 Compiler Shell

Este é um projeto base para a disciplina de Compiladores, desenvolvido em Java utilizando o ecossistema Maven. O projeto integra o ANTLR4 para análise léxica e sintática da linguagem **HomeScript** (automação residencial), com análise semântica própria e interpretador, além de uma interface de linha de comando robusta (Picocli) e visualização da árvore sintática.

Baseado no repositório: https://github.com/tiduswr/antlr4_java_template

## Executar projeto

```bash
./mvnw clean package
```

### Via CLI (Picocli)

```bash
java -jar target/compiler.jar -i tests/jardim.homescript
java -jar target/compiler.jar -v -i tests/casa.homescript   # abre a árvore sintática
```

Opções: `-i/--input` (arquivo `.homescript`), `-v/--verbose` (GUI da parse tree), `-h/--help`.

### Via main direta

```bash
java -cp target/compiler.jar com.uepb.homescript.HomeScriptMain tests/agua.homescript
```

## Linguagem HomeScript

```homescript
dispositivo interruptor ar_sala;      // aceita LIGAR/DESLIGAR
dispositivo regulavel ventilador;     // aceita AUMENTAR/DIMINUIR <expr>

int temperatura = 29;
float umidade = 20.0;
string comodo = "sala";

IMPRIMIR "Temp: ", temperatura;

SE comodo == "sala" {
    LIGAR ar_sala;
} SENAO {
    DESLIGAR ar_sala;
}

ENQUANTO umidade < 40.0 {
    AUMENTAR ventilador 1.0;
    umidade = umidade + 5.0;
}
```

Tipagem estrita: `int`, `float` e `string` não se misturam em operações. Condições de `SE`/`ENQUANTO` devem ser comparações (booleano interno).

## Estrutura

- `src/main/antlr4/com/uepb/homescript/HomeScript.g4` — gramática ANTLR4
- `src/main/java/com/uepb/homescript/` — `SemanticAnalyzer` (tipos/escopo/dispositivos), `Interpreter` (execução), `HomeScriptEngine`/`HomeScriptMain`
- `src/main/java/com/uepb/cli/` — CLI Picocli
- `src/main/java/com/uepb/gui/` — visualizador Swing da parse tree
