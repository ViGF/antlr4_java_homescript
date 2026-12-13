grammar HomeScript;

// ==========================================
// REGRAS SINTATICAS
// ==========================================

// Programa principal
program
    : statement* EOF
    ;

// Instrucoes aceitas pela linguagem
statement
    : deviceDeclaration
    | variableDeclaration
    | assignment
    | printStatement
    | conditional
    | whileLoop
    | deviceCommand
    ;

// Comando de saida
printStatement
    : IMPRIMIR expression (COMMA expression)* SEMICOLON
    ;

// Declaracao de dispositivos
deviceDeclaration
    : DISPOSITIVO deviceKind ID SEMICOLON
    ;

deviceKind
    : INTERRUPTOR
    | REGULAVEL
    ;

// Declaracao de variaveis
variableDeclaration
    : primitiveType ID ASSIGN expression SEMICOLON
    ;

// Tipos primitivos
primitiveType
    : INT_TYPE
    | FLOAT_TYPE
    | STRING_TYPE
    ;

// Atribuicao de valores
assignment
    : ID ASSIGN expression SEMICOLON
    ;

// Estrutura SE / SENAO
conditional
    : SE expression block (SENAO block)?
    ;

// Estrutura ENQUANTO
whileLoop
    : ENQUANTO expression block
    ;

// Bloco de instrucoes
block
    : LBRACE statement* RBRACE
    ;

// Comandos exclusivos de automacao residencial
deviceCommand
    : switchAction ID SEMICOLON
    | levelAction ID expression SEMICOLON
    ;

switchAction
    : LIGAR
    | DESLIGAR
    ;

levelAction
    : AUMENTAR
    | DIMINUIR
    ;

// Expressoes e operadores
expression
    : comparison
    ;

comparison
    : additiveExpression (comparisonOperator additiveExpression)?
    ;

comparisonOperator
    : EQUAL
    | NOT_EQUAL
    | GREATER
    | LESS
    | GREATER_EQUAL
    | LESS_EQUAL
    ;

additiveExpression
    : multiplicativeExpression
      ((PLUS | MINUS) multiplicativeExpression)*
    ;

multiplicativeExpression
    : unaryExpression
      ((MULTIPLY | DIVIDE) unaryExpression)*
    ;

unaryExpression
    : (PLUS | MINUS) unaryExpression
    | primaryExpression
    ;

primaryExpression
    : INTEGER
    | FLOAT
    | STRING
    | ID
    | LPAREN expression RPAREN
    ;

// ==========================================
// REGRAS LEXICAS
// ==========================================

// Palavras reservadas
INT_TYPE    : 'int';
FLOAT_TYPE  : 'float';
STRING_TYPE : 'string';

DISPOSITIVO : 'dispositivo';
INTERRUPTOR : 'interruptor';
REGULAVEL   : 'regulavel';

SE          : 'SE';
SENAO       : 'SENAO';
ENQUANTO    : 'ENQUANTO';

LIGAR       : 'LIGAR';
DESLIGAR    : 'DESLIGAR';
AUMENTAR    : 'AUMENTAR';
DIMINUIR    : 'DIMINUIR';

IMPRIMIR    : 'IMPRIMIR';

// Operadores relacionais
EQUAL        : '==';
NOT_EQUAL    : '!=';
GREATER_EQUAL: '>=';
LESS_EQUAL   : '<=';
GREATER      : '>';
LESS         : '<';

// Operadores aritmeticos e atribuicao
ASSIGN   : '=';
PLUS     : '+';
MINUS    : '-';
MULTIPLY : '*';
DIVIDE   : '/';

// Simbolos
LPAREN     : '(';
RPAREN     : ')';
LBRACE     : '{';
RBRACE     : '}';
SEMICOLON  : ';';
COMMA      : ',';

// Valores
FLOAT
    : [0-9]+ '.' [0-9]+
    ;

INTEGER
    : [0-9]+
    ;

STRING
    : '"' ~["\r\n]* '"'
    ;

// Identificadores de variaveis e dispositivos
ID
    : [a-zA-Z_] [a-zA-Z_0-9]*
    ;

// Espacos em branco
WS
    : [ \t\r\n]+ -> skip
    ;

// Comentarios de linha (ignorados)
LINE_COMMENT
    : '//' ~[\r\n]* -> skip
    ;
