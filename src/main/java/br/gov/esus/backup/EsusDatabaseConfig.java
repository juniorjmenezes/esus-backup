package br.gov.esus.backup;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Properties;

/** Reads the same local PostgreSQL credentials file used by the original e-SUS backup service. */
final class EsusDatabaseConfig {
    private static final String USER_PROPERTY = "spring.datasource.username";
    private static final String URL_PROPERTY = "spring.datasource.url";
    private static final String PASSWORD_PROPERTY = "spring.datasource.password";
    private static final String EXPECTED_USER = "postgres";
    private static final String EXPECTED_URL = "jdbc:postgresql://localhost:5433/esus";

    private EsusDatabaseConfig() {}

    static Path configFile() {
        String programFiles = System.getenv("ProgramFiles");
        if (programFiles == null || programFiles.isBlank()) programFiles = "C:\\Program Files";
        return Path.of(programFiles, "e-SUS", "webserver", "config", "application.properties");
    }

    static char[] loadPassword() throws IOException {
        Path config = configFile();
        if (!Files.isRegularFile(config)) return new char[0];

        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(config)) {
            properties.load(input);
        }
        try {
            String username = properties.getProperty(USER_PROPERTY, "postgres").trim();
            String url = properties.getProperty(URL_PROPERTY, "").trim();
            if (!EXPECTED_USER.equals(username) || !EXPECTED_URL.equals(url)) return new char[0];
            String password = properties.getProperty(PASSWORD_PROPERTY, "");
            return password.toCharArray();
        } finally {
            properties.clear();
        }
    }

    static boolean hasConfiguredPassword() {
        try {
            char[] password = loadPassword();
            try {
                return password.length > 0;
            } finally {
                Arrays.fill(password, '\0');
            }
        } catch (IOException ex) {
            return false;
        }
    }
}
