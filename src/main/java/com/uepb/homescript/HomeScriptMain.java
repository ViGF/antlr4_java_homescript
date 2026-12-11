package com.uepb.homescript;

import java.io.File;

public class HomeScriptMain {

    public static void main(String[] args) {
        if (args.length < 1) {
            System.err.println("uso: HomeScriptMain <arquivo.homescript>");
            System.exit(1);
        }

        try {
            new HomeScriptEngine().execute(new File(args[0]), null, false);
            System.out.println("Execução concluída.");
        } catch (RuntimeException error) {
            System.err.println(error.getMessage());
            System.exit(1);
        } catch (Exception error) {
            System.err.println("Erro ao ler o arquivo: " + error.getMessage());
            System.exit(1);
        }
    }
}
