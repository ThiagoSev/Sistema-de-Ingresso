package br.com.ingressos.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseConfigTest {

    @TempDir
    Path directory;

    @Test
    void preservesPasswordAndTrimsUser() {
        Map<String, String> values = validValues();
        values.put("DB_USER", " usuario ");
        values.put("DB_PASSWORD", " senha # com = espaços ");
        Properties properties = DatabaseConfig.connectionProperties(values::get);

        assertEquals("usuario", properties.getProperty("user"));
        assertEquals(" senha # com = espaços ", properties.getProperty("password"));
        assertEquals("10", properties.getProperty("connectTimeout"));
    }

    @Test
    void rejectsMissingAndBlankCredentialsWithoutExposingValues() {
        for (String key : validValues().keySet()) {
            for (String invalid : new String[]{null, "", "   "}) {
                Map<String, String> values = validValues();
                values.put(key, invalid);
                IllegalStateException error = assertThrows(IllegalStateException.class,
                        () -> DatabaseConfig.connectionProperties(values::get));

                assertTrue(error.getMessage().contains(key));
                assertFalse(error.getMessage().contains("segredo-de-teste"));
            }
        }
    }

    @Test
    void rejectsNonPostgresUrl() {
        Map<String, String> values = validValues();
        values.put("DB_URL", "jdbc:mysql://localhost/teste");
        assertThrows(IllegalStateException.class,
                () -> DatabaseConfig.connectionProperties(values::get));
    }

    @Test
    void readsExplicitFileIncludingQuotedValues() throws Exception {
        Path file = directory.resolve("arquivo.env");
        Files.writeString(file, "CONFIG_TEST_VALUE=\" senha # com = espaços \"\n");
        assertEquals(" senha # com = espaços ",
                DatabaseConfig.loadEnvironment(file).get("CONFIG_TEST_VALUE"));
    }

    @Test
    void allowsMissingFileForEnvironmentOnlyDeployments() {
        assertNotNull(DatabaseConfig.loadEnvironment(directory.resolve("ausente.env")));
    }

    @Test
    void hidesMalformedFileContentsFromException() throws Exception {
        Path file = directory.resolve("invalido.env");
        Files.writeString(file, "linha-invalida segredo-de-teste\n");
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> DatabaseConfig.loadEnvironment(file));

        assertFalse(error.getMessage().contains("segredo-de-teste"));
        assertNull(error.getCause());
    }

    @Test
    void rejectsNullPath() {
        assertThrows(NullPointerException.class, () -> DatabaseConfig.getConnection(null));
    }

    private Map<String, String> validValues() {
        return new HashMap<>(Map.of(
                "DB_URL", "jdbc:postgresql://localhost:5432/teste",
                "DB_USER", "usuario",
                "DB_PASSWORD", "segredo-de-teste"));
    }
}
