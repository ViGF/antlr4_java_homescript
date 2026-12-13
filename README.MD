# HomeScript — Compilador/Interpretador para Automação Residencial

**Projeto 02 — Compilador para DSL Customizada** · Disciplina de Compiladores · UEPB

**Integrantes:** Ingridy Abrantes de Matos, Stephany Bianca Silva Lima e Vitório Gomes de Freitas

**HomeScript** é uma linguagem de domínio específico (DSL) para **automação residencial**: o programa
declara dispositivos (lâmpadas, ventiladores, bombas...), guarda valores em variáveis e usa condicionais e
laços para ligar, desligar e regular esses dispositivos. O compilador foi feito em **Java 21** com
**ANTLR4** (análise léxica e sintática), com **AST**, **tabela de símbolos** e **interpretador** próprios
(análise semântica e execução), além de uma CLI com Picocli.

Baseado no template: https://github.com/tiduswr/antlr4_java_template

## Sumário

1. [Como executar](#1-como-executar)
2. [A linguagem HomeScript](#2-a-linguagem-homescript)
3. [Gramática](#3-gramática)
4. [Fases do compilador](#4-fases-do-compilador)
5. [Mensagens de erro](#5-mensagens-de-erro)
6. [Casos de teste](#6-casos-de-teste)
7. [Estrutura do projeto](#7-estrutura-do-projeto)

---

## 1. Como executar

**Requisitos:** Java 21 (JDK). O Maven não precisa estar instalado: o projeto usa o Maven Wrapper (`mvnw`).

### Compilar

```bash
./mvnw clean package          # Linux/macOS/Git Bash
mvnw.cmd clean package        # Windows (cmd/PowerShell)
```

Isso gera o executável `target/compiler.jar`.

### Executar um programa HomeScript

```bash
java -jar target/compiler.jar -i tests/jardim.homescript
```

| Opção | Efeito |
|---|---|
| `-i`, `--input <arquivo>` | Arquivo `.homescript` (obrigatório) |
| `-a`, `--ast` | Imprime a **AST** no console antes de executar |
| `-v`, `--verbose` | Abre uma janela com a **parse tree** do ANTLR (precisa de ambiente gráfico) |
| `-h`, `--help` | Ajuda |

```bash
java -jar target/compiler.jar -a -i tests/casa.homescript    # mostra a AST
java -jar target/compiler.jar -v -i tests/casa.homescript    # janela com a parse tree
```

Na janela do `-v`: **roda do mouse** dá zoom, **clicar e arrastar** move a árvore e, para encerrar,
volte ao terminal e aperte **ENTER**. Programas grandes geram árvores largas, então a escala inicial é
reduzida para caber na tela; use o zoom para ler os detalhes.

Também é possível usar a classe principal direta:
`java -cp target/compiler.jar com.uepb.homescript.HomeScriptMain tests/agua.homescript`

O programa termina com código de saída `0` quando tudo dá certo e `1` quando há erro (léxico, sintático,
semântico ou de execução); a mensagem de erro vai para o `stderr`.

### Rodar todos os testes

```bash
java -cp target/compiler.jar com.uepb.TestRunner
```

O `TestRunner` roda todos os arquivos de `tests/` e confere se os programas válidos executam sem erro e se
cada programa inválido é rejeitado **na fase certa** (veja a [seção 6](#6-casos-de-teste)).

---

## 2. A linguagem HomeScript

Exemplo completo:

```homescript
// Comentários começam com // e vão até o fim da linha
dispositivo interruptor ar_sala;      // aceita LIGAR / DESLIGAR
dispositivo regulavel ventilador;     // aceita AUMENTAR / DIMINUIR <número>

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

### Requisitos do enunciado × HomeScript

| Requisito | Em HomeScript |
|---|---|
| Tipos primitivos | `int`, `float` e `string` |
| Variáveis | declaração com valor inicial (`int x = 1;`), atribuição (`x = x + 1;`) e armazenamento na tabela de símbolos / memória do interpretador |
| Condicional | `SE condição { ... } SENAO { ... }` (o `SENAO` é opcional) |
| Laço de repetição | `ENQUANTO condição { ... }` |
| Comandos do domínio (mín. 2) | `dispositivo`, `LIGAR`, `DESLIGAR`, `AUMENTAR`, `DIMINUIR` (e `IMPRIMIR` para saída) |

### Dispositivos e comandos do domínio

* `dispositivo interruptor nome;` — dispositivo liga/desliga. Aceita `LIGAR nome;` e `DESLIGAR nome;`.
* `dispositivo regulavel nome;` — dispositivo com nível numérico (começa em 0). Aceita
  `AUMENTAR nome <expressão numérica>;` e `DIMINUIR nome <expressão numérica>;`.
* Usar o comando errado para o tipo do dispositivo (ex.: `LIGAR` em dispositivo `regulavel`) é **erro semântico**.
* Dispositivos não são variáveis: não podem ser atribuídos nem usados em expressões.

### Regras de tipos e escopo

* **Tipagem estrita:** `int` e `float` **não se misturam**, nem em operações aritméticas, nem em comparações,
  nem em atribuições (`float x = 1;` é erro; use `float x = 1.0;`).
* Operadores aritméticos (`+ - * /`) funcionam só com números (`int` com `int`, `float` com `float`).
  **`string` não participa de operações aritméticas** (não existe concatenação com `+`).
* `==` e `!=` exigem operandos do mesmo tipo (inclusive `string`); `< > <= >=` exigem números do mesmo tipo.
* A condição de `SE`/`ENQUANTO` deve ser uma **comparação** (resultado booleano interno). `SE x + 1 {` é erro.
* Divisão por zero literal (`10 / 0`) é erro semântico; divisão de `int` por variável que vale zero em
  tempo de execução gera "Erro de Execução".
* Cada bloco `{ ... }` cria um **escopo**. Uma variável declarada dentro do bloco não existe fora dele, e é
  permitido redeclarar o mesmo nome em um bloco interno (sombreamento). Redeclarar no **mesmo** escopo é erro.
* O interpretador interrompe laços com mais de 100.000 iterações (proteção contra loop infinito).

---

## 3. Gramática

Definida em [`src/main/antlr4/com/uepb/homescript/HomeScript.g4`](src/main/antlr4/com/uepb/homescript/HomeScript.g4).

### 3.1 Tokens (análise léxica)

| Categoria | Tokens |
|---|---|
| Tipos | `int`, `float`, `string` |
| Dispositivos | `dispositivo`, `interruptor`, `regulavel` |
| Controle de fluxo | `SE`, `SENAO`, `ENQUANTO` |
| Comandos do domínio | `LIGAR`, `DESLIGAR`, `AUMENTAR`, `DIMINUIR` |
| Saída | `IMPRIMIR` |
| Relacionais | `==` `!=` `>=` `<=` `>` `<` |
| Aritméticos e atribuição | `+` `-` `*` `/` `=` |
| Símbolos | `(` `)` `{` `}` `;` `,` |
| `INTEGER` | `[0-9]+` |
| `FLOAT` | `[0-9]+ '.' [0-9]+` |
| `STRING` | `"` qualquer coisa exceto `"` e quebra de linha `"` |
| `ID` | `[a-zA-Z_][a-zA-Z_0-9]*` |
| Ignorados | espaços, tabs, quebras de linha e comentários `// ...` |

As palavras reservadas são **sensíveis a maiúsculas/minúsculas** (`SE` ≠ `se`). Qualquer outro caractere
(`@`, `#`, `$`...) é um **caractere inválido** e gera erro léxico.

### 3.2 Regras sintáticas (EBNF)

```ebnf
program              = { statement } EOF ;

statement            = deviceDeclaration | variableDeclaration | assignment
                     | printStatement | conditional | whileLoop | deviceCommand ;

deviceDeclaration    = "dispositivo" ( "interruptor" | "regulavel" ) ID ";" ;
variableDeclaration  = ( "int" | "float" | "string" ) ID "=" expression ";" ;
assignment           = ID "=" expression ";" ;
printStatement       = "IMPRIMIR" expression { "," expression } ";" ;

conditional          = "SE" expression block [ "SENAO" block ] ;
whileLoop            = "ENQUANTO" expression block ;
block                = "{" { statement } "}" ;

deviceCommand        = ( "LIGAR" | "DESLIGAR" ) ID ";"
                     | ( "AUMENTAR" | "DIMINUIR" ) ID expression ";" ;

expression           = comparison ;
comparison           = additiveExpression [ compOp additiveExpression ] ;
compOp               = "==" | "!=" | ">" | "<" | ">=" | "<=" ;
additiveExpression   = multiplicativeExpression { ( "+" | "-" ) multiplicativeExpression } ;
multiplicativeExpression = unaryExpression { ( "*" | "/" ) unaryExpression } ;
unaryExpression      = ( "+" | "-" ) unaryExpression | primaryExpression ;
primaryExpression    = INTEGER | FLOAT | STRING | ID | "(" expression ")" ;
```

**Precedência** (da maior para a menor): unário `+ -` → `* /` → `+ -` → comparações.
Operadores aritméticos são associativos à esquerda; a comparação não é encadeável (`a < b < c` é erro).

---

## 4. Fases do compilador

O pipeline está em [`HomeScriptEngine`](src/main/java/com/uepb/homescript/HomeScriptEngine.java). Cada fase só
roda se a anterior não encontrou erros.

```
código .homescript
   │
   ▼  1. Análise léxica        (HomeScriptLexer, gerado pelo ANTLR)      → tokens
   ▼  2. Análise sintática     (HomeScriptParser, gerado pelo ANTLR)     → parse tree
   ▼  3. Construção da AST     (AstBuilder)                              → AST
   ▼  4. Análise semântica     (SemanticAnalyzer + SymbolTable)          → AST validada
   ▼  5. Execução              (Interpreter)                             → saída do programa
```

1. **Análise léxica** — o ANTLR transforma o texto em tokens. Um `ErrorCollector` próprio coleta **todos** os
   caracteres inválidos do arquivo, cada um com **linha e coluna**, e a compilação é interrompida.
2. **Análise sintática** — valida a estrutura segundo a gramática. Erros sintáticos também são coletados com
   linha/coluna (mensagens traduzidas para português) e interrompem a compilação.
3. **AST** — o `AstBuilder` converte a parse tree do ANTLR em uma **Árvore Sintática Abstrata**
   ([`Ast.java`](src/main/java/com/uepb/homescript/ast/Ast.java)), sem `;`, `{}` nem parênteses, só com o que
   importa: `Program`, `Block`, `VarDecl`, `Assign`, `If`, `While`, `DeviceCommand`, `Binary`, `Unary`,
   literais etc. Cada nó guarda linha/coluna para as mensagens de erro. Use `-a` para ver a AST de um programa.
4. **Análise semântica** — o `SemanticAnalyzer` percorre a **AST** usando a **tabela de símbolos**
   ([`SymbolTable`](src/main/java/com/uepb/homescript/SymbolTable.java), uma pilha de escopos). Verifica:
   variável/dispositivo não declarado, declaração duplicada no mesmo escopo, escopo (variável usada fora do
   bloco), compatibilidade de tipos (declaração, atribuição, operadores, comparações, condições), comandos
   compatíveis com o tipo do dispositivo, dispositivo usado como valor e divisão por zero literal.
5. **Backend (execução)** — o `Interpreter` executa a **AST** diretamente (opção "criar um interpretador que
   execute a AST" do enunciado).

---

## 5. Mensagens de erro

Formato: `Erro <Fase>[linha, coluna]: descrição`. A linha começa em 1 e a coluna em 0.

**Léxico** — caractere inválido (todos os do arquivo são listados):

```
Erro Léxico[2, 18]: caractere inválido '@'
Erro Léxico[4, 18]: caractere inválido '#'
```

**Sintático:**

```
Erro Sintático[2, 0]: faltando ';' antes de 'IMPRIMIR'
Erro Sintático[1, 8]: token inesperado ';', esperado {'+', '-', '(', FLOAT, INTEGER, STRING, ID}
```

**Semântico:**

```
Erro Semântico[4, 9]: variável 'x' não declarada.
Erro Semântico[3, 11]: operador '+' não pode misturar FLOAT e INT (tipagem estrita).
Erro Semântico[3, 11]: operador '+' exige operando numérico à esquerda, mas é STRING.
```

---

## 6. Casos de teste

Pasta [`tests/`](tests). Rode todos com `java -cp target/compiler.jar com.uepb.TestRunner`.

**Programas válidos** (devem executar sem erro):

| Arquivo | O que demonstra |
|---|---|
| `jardim.homescript`, `agua.homescript`, `casa.homescript` | cenários completos de automação (SE/SENAO, ENQUANTO, comandos de dispositivos) |
| `ok_shadow.homescript` | escopo: variável de bloco interno com o mesmo nome de uma externa |
| `ok_comentarios.homescript` | comentários `//` |
| `ok_expressoes.homescript` | precedência, parênteses, unário, comparação de strings, laços aninhados, `AUMENTAR`/`DIMINUIR` |

**Programas inválidos** (`tests/erros/`; devem ser rejeitados). O prefixo do nome indica a fase esperada:

| Arquivo | Fase | Erro testado |
|---|---|---|
| `lexico_caractere_invalido` | Léxico | `@` e `#` no código (duas linhas) |
| `lexico_string_aberta` | Léxico | string sem aspas de fechamento |
| `sintatico_expressao_faltando` | Sintático | `int x = ;` |
| `sintatico_ponto_virgula` | Sintático | falta `;` ao fim da instrução |
| `sintatico_chave_faltando` | Sintático | bloco `SE` sem `}` |
| `nao_declarada` | Semântico | uso de variável não declarada |
| `duplicada` | Semântico | variável declarada duas vezes no mesmo escopo |
| `escopo_vazado` | Semântico | variável de bloco usada fora dele |
| `tipo_errado` | Semântico | `float x = 1;` |
| `mistura_tipos` | Semântico | soma de `float` com `int` |
| `string_mais_int` | Semântico | soma de `string` com `int` |
| `condicao_errada` | Semântico | condição que não é comparação |
| `div_zero` | Semântico | divisão por zero literal |
| `atribuicao_dispositivo` | Semântico | atribuir valor a um dispositivo |
| `dispositivo_como_valor` | Semântico | dispositivo usado como valor |
| `dispositivo_nao_declarado` | Semântico | comando em dispositivo inexistente |
| `comando_errado` | Semântico | `LIGAR` em dispositivo regulável |

---

## 7. Estrutura do projeto

```
├── pom.xml                                   Maven (ANTLR 4.13.2, Picocli, Java 21)
├── src/main/antlr4/com/uepb/homescript/
│   └── HomeScript.g4                         gramática léxica + sintática
├── src/main/java/com/uepb/
│   ├── Main.java                             ponto de entrada (CLI)
│   ├── TestRunner.java                       executa tudo de tests/ e confere os resultados
│   ├── cli/CompilerCLI.java                  opções da linha de comando (Picocli)
│   ├── exceptions/                           SemanticException, CompilationException
│   ├── gui/GuiVizualizerTask.java            janela da parse tree (opção -v)
│   ├── interfaces/CompilerEngine.java
│   └── homescript/
│       ├── HomeScriptEngine.java             pipeline completo das fases
│       ├── ErrorCollector.java               erros léxicos/sintáticos com linha e coluna
│       ├── ast/                              Ast (nós), AstBuilder, AstPrinter
│       ├── SymbolTable.java, Symbol.java     tabela de símbolos (escopos)
│       ├── SemanticAnalyzer.java             análise semântica sobre a AST
│       ├── Interpreter.java                  execução sobre a AST
│       └── Type.java, DeviceKind.java
└── tests/                                    programas de teste (válidos e em erros/)
```
