package br.gov.esus.backup;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.prefs.Preferences;

final class ScheduledBackupRunner {
    private static final Preferences preferences = Preferences.userNodeForPackage(BackupWindow.class);
    private static final Path APP_DIR = Path.of(System.getenv("APPDATA"), "eSUSBackupTransfer");
    private static final Path LOG_FILE = APP_DIR.resolve("scheduled.log");

    private ScheduledBackupRunner() {}

    static int run() {
        try {
            Files.createDirectories(APP_DIR);
            log("Iniciando execução agendada.");
            Path pgDump = Path.of(required("pgDump"));
            Path outputDirectory = Path.of(preferences.get("backupOutput", APP_DIR.resolve("backups").toString()));
            char[] dbPassword = WindowsSecretStore.load("postgres");
            Path backup;
            try {
                backup = PostgresBackupService.createBackup(pgDump,
                        preferences.get("pgPort", "5433"),
                        preferences.get("pgUser", "postgres"),
                        preferences.get("pgDatabase", "esus"),
                        dbPassword, outputDirectory, ScheduledBackupRunner::log);
            } finally {
                Arrays.fill(dbPassword, '\0');
            }

            if ("Google Drive".equals(preferences.get("destinationType", ""))) {
                Path credentials = Path.of(required("credentials"));
                DriveTransfer.upload(backup, credentials, preferences.get("driveFolder", ""), ScheduledBackupRunner::log);
            } else {
                Path destination = Path.of(required("destination"));
                String username = preferences.get("networkUsername", "");
                if (!username.isBlank()) {
                    char[] networkPassword = WindowsSecretStore.load("smb");
                    try {
                        WindowsNetworkAuth.connect(destination.toString(), username, networkPassword);
                    } finally {
                        Arrays.fill(networkPassword, '\0');
                    }
                }
                NetworkTransfer.copy(backup, destination, ScheduledBackupRunner::log);
            }
            log("Backup agendado concluído com sucesso: " + backup.getFileName());
            return 0;
        } catch (Exception ex) {
            log("Falha no backup agendado: " + ex.getMessage());
            return 1;
        }
    }

    private static String required(String key) throws IOException {
        String value = preferences.get(key, "").trim();
        if (value.isEmpty()) throw new IOException("Configuração ausente: " + key + ". Abra o aplicativo e configure o agendamento novamente.");
        return value;
    }

    private static synchronized void log(String message) {
        try {
            Files.createDirectories(APP_DIR);
            String line = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) + " " + message + System.lineSeparator();
            Files.writeString(LOG_FILE, line, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ignored) {
            // Não interrompe um backup por falha ao gravar o log.
        }
    }
}
