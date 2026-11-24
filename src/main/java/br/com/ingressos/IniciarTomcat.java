package br.com.ingressos;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class IniciarTomcat {
    private IniciarTomcat() {
    }

    public static void main(String[] args) throws IOException, InterruptedException {
        Path tomcat = Path.of(System.getProperty("tomcat.home", "C:\\Apps\\apache-tomcat-10.1.61"))
                .toAbsolutePath().normalize();
        Path startup = tomcat.resolve("bin").resolve("startup.bat");
        if (!Files.isRegularFile(startup)) {
            throw new IOException("Não foi encontrado o script de inicialização: " + startup
                    + ". Configure -Dtomcat.home com a pasta do Tomcat.");
        }

        ProcessBuilder comando = new ProcessBuilder("cmd.exe", "/d", "/c", "startup.bat")
                .directory(startup.getParent().toFile())
                .inheritIO();
        comando.environment().put("CATALINA_HOME", tomcat.toString());
        comando.environment().put("CATALINA_BASE", tomcat.toString());

        int codigo = comando.start().waitFor();
        if (codigo != 0) {
            throw new IOException("O script do Tomcat terminou com código " + codigo + ".");
        }
        System.out.println("Comando de inicialização enviado ao Tomcat.");
        System.out.println("Após a inicialização, acesse http://localhost:8080/sistema-ingressos/");
    }
}
