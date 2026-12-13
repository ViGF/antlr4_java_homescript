package com.uepb;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Comparator;

import com.uepb.homescript.HomeScriptEngine;

/**
 * Executa todos os casos de teste da pasta tests/ e confere o resultado esperado:
 *
 *  - tests/*.homescript          devem COMPILAR E EXECUTAR sem erro;
 *  - tests/erros/lexico_*        devem falhar com "Erro Léxico";
 *  - tests/erros/sintatico_*     devem falhar com "Erro Sintático";
 *  - tests/erros/(outros)        devem falhar com "Erro Semântico".
 *
 * Uso: java -cp target/compiler.jar com.uepb.TestRunner [pasta-de-testes]
 * Sai com código 1 se algum teste não se comportar como esperado.
 */
public class TestRunner {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) {
        var root = new File(args.length > 0 ? args[0] : "tests");
        if (!root.isDirectory()) {
            System.err.println("Pasta de testes não encontrada: " + root);
            System.exit(2);
        }

        System.out.println("== Programas válidos (devem executar sem erro) ==");
        for (var file : homescriptFiles(root)) {
            run(file, "tests/" + file.getName(), null);
        }

        System.out.println();
        System.out.println("== Programas inválidos (devem ser rejeitados na fase certa) ==");
        for (var file : homescriptFiles(new File(root, "erros"))) {
            run(file, "tests/erros/" + file.getName(), expectedPhase(file.getName()));
        }

        System.out.println();
        System.out.printf("Resultado: %d passaram, %d falharam%n", passed, failed);
        System.exit(failed == 0 ? 0 : 1);
    }

    private static String expectedPhase(String fileName) {
        if (fileName.startsWith("lexico_")) {
            return "Erro Léxico";
        }
        if (fileName.startsWith("sintatico_")) {
            return "Erro Sintático";
        }
        return "Erro Semântico";
    }

    private static File[] homescriptFiles(File dir) {
        var files = dir.listFiles((d, name) -> name.endsWith(".homescript"));
        if (files == null) {
            return new File[0];
        }
        Arrays.sort(files, Comparator.comparing(File::getName));
        return files;
    }

    /** expectedError == null significa "deve executar sem erro". */
    private static void run(File file, String label, String expectedError) {
        var original = System.out;
        String error = null;
        try {
            // esconde o que o programa testado imprime (IMPRIMIR)
            System.setOut(new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8));
            new HomeScriptEngine().execute(file, null, false, false);
        } catch (Exception e) {
            error = String.valueOf(e.getMessage());
        } finally {
            System.setOut(original);
        }

        boolean ok = (expectedError == null)
            ? error == null
            : error != null && error.startsWith(expectedError);

        if (ok) {
            passed++;
        } else {
            failed++;
        }
        var detail = error == null ? "executou sem erros" : error.lines().findFirst().orElse("");
        System.out.printf("[%s] %-48s %s%n", ok ? "OK" : "FALHOU", label, detail);
        if (!ok && expectedError != null) {
            System.out.println("        esperado: " + expectedError);
        }
    }
}
