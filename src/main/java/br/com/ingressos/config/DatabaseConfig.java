package br.com.ingressos.config;

import io.github.cdimascio.dotenv.Dotenv;
import io.github.cdimascio.dotenv.DotenvException;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Objects;
import java.util.Properties;
import java.util.function.Function;

/**
 * Fábrica de conexões JDBC independentes. Quem chama deve fechar a conexão.
 * Credenciais do processo têm prioridade sobre as do arquivo .env.
 */
public final class DatabaseConfig {

    private DatabaseConfig() {
    }

    /**
     * Usa app.env.file (propriedade JVM), APP_ENV_FILE (ambiente) ou .env
     * no diretório de execução, nessa ordem.
     *
     * @throws IllegalStateException se a configuração estiver ausente ou inválida
     * @throws SQLException se o driver não conseguir conectar ao banco
     */
    public static Connection getConnection() throws SQLException {
        String file = System.getProperty("app.env.file");
        if (file == null || file.isBlank()) {
            file = System.getenv("APP_ENV_FILE");
        }
        return getConnection(Path.of(file == null || file.isBlank() ? ".env" : file));
    }

    public static Connection getConnection(Path envFile) throws SQLException {
        Dotenv environment = loadEnvironment(envFile);
        Properties settings = connectionProperties(environment::get);
        String url = environment.get("DB_URL").trim();
        carregarDriver();
        return DriverManager.getConnection(url, settings);
    }

    /**
     * No Tomcat o driver fica em WEB-INF/lib e o DriverManager já foi inicializado pelo
     * servidor, então o registro automático (ServiceLoader) pode não encontrá-lo e causar
     * "No suitable driver found". Carregar a classe a registra explicitamente.
     */
    private static void carregarDriver() {
        try {
            Class.forName("org.postgresql.Driver");
        } catch (ClassNotFoundException exception) {
            throw new IllegalStateException(
                    "Driver JDBC do PostgreSQL não encontrado no classpath da aplicação.");
        }
    }

    static Dotenv loadEnvironment(Path envFile) {
        Objects.requireNonNull(envFile, "Informe o caminho do arquivo .env.");
        Path absoluteFile = envFile.toAbsolutePath().normalize();
        if (absoluteFile.getFileName() == null) {
            throw new IllegalArgumentException("Informe um arquivo .env, não uma raiz de diretório.");
        }
        try {
            return Dotenv.configure()
                    .directory(absoluteFile.getParent().toString())
                    .filename(absoluteFile.getFileName().toString())
                    .ignoreIfMissing()
                    .load();
        } catch (DotenvException exception) {
            throw new IllegalStateException(
                    "Não foi possível ler o arquivo .env. Confira o formato e as permissões.");
        }
    }

    static Properties connectionProperties(Function<String, String> values) {
        String url = requiredValue(values, "DB_URL").trim();
        if (!url.startsWith("jdbc:postgresql:")) {
            throw new IllegalStateException("DB_URL deve ser uma URL JDBC do PostgreSQL.");
        }

        Properties properties = new Properties();
        properties.setProperty("user", requiredValue(values, "DB_USER").trim());
        properties.setProperty("password", requiredValue(values, "DB_PASSWORD"));
        properties.setProperty("connectTimeout", "10");
        return properties;
    }

    private static String requiredValue(Function<String, String> values, String name) {
        String value = values.apply(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(
                    "Configure " + name + " no ambiente ou no arquivo .env antes de conectar.");
        }
        return value;
    }
}
