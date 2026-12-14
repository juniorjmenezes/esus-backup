package br.gov.esus.backup;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

final class PostgresBackupService {
    private static final DateTimeFormatter FILE_STAMP = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private PostgresBackupService() {}

    static Path findPgDump() {
        List<String> roots = new ArrayList<>();
        String programFiles = System.getenv("ProgramFiles");
        String programFilesX86 = System.getenv("ProgramFiles(x86)");
        if (programFiles != null) roots.add(programFiles);
        if (programFilesX86 != null) roots.add(programFilesX86);
        for (String root : roots) {
            Path candidate = Path.of(root, "e-SUS", "database", "current", "bin", "pg_dump.exe");
            if (Files.isRegularFile(candidate)) return candidate;
        }
        return null;
    }

    static Path createBackup(Path pgDump, String port, String username, String database,
                             char[] password, Path outputDirectory, Consumer<String> log) throws IOException, InterruptedException {
        if (!Files.isRegularFile(pgDump)) throw new IOException("Não encontrei o pg_dump.exe. Selecione o executável da instalação do e-SUS.");
        if (!port.matches("[0-9]{1,5}") || Integer.parseInt(port) < 1 || Integer.parseInt(port) > 65535) {
            throw new IOException("A porta do PostgreSQL deve estar entre 1 e 65535.");
        }
        if (!username.matches("[A-Za-z0-9_.-]+") || !database.matches("[A-Za-z0-9_.-]+")) {
            throw new IOException("Usuário e nome do banco podem conter letras, números, ponto, hífen e sublinhado.");
        }
        Files.createDirectories(outputDirectory);
        Path output = outputDirectory.resolve(LocalDateTime.now().format(FILE_STAMP) + "-esus-postgres.backup");
        List<String> command = List.of(pgDump.toString(), "--host", "localhost", "--port", port,
                "-U", username, "--format", "custom", "--blobs", "--encoding", "UTF8",
                "--no-privileges", "--no-tablespaces", "--no-unlogged-table-data",
                "--file", output.toString(), database);
        ProcessBuilder builder = new ProcessBuilder(command).redirectErrorStream(true).directory(pgDump.getParent().toFile());
        Map<String, String> environment = builder.environment();
        environment.put("PGPASSWORD", new String(password));
        log.accept("Criando backup do PostgreSQL " + database + " em " + output + "...");
        Process process;
        try {
            process = builder.start();
        } catch (IOException ex) {
            throw new IOException("Não foi possível iniciar o pg_dump: " + ex.getMessage(), ex);
        } finally {
            environment.remove("PGPASSWORD");
            Arrays.fill(password, '\0');
        }
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), Charset.defaultCharset()))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (!line.isBlank()) log.accept(line);
            }
        }
        int exitCode = process.waitFor();
        if (exitCode != 0 || !Files.isRegularFile(output) || Files.size(output) == 0) {
            Files.deleteIfExists(output);
            throw new IOException("O pg_dump terminou com erro (código " + exitCode + "). Confira se o serviço PostgreSQL do e-SUS está ativo e os dados de conexão estão corretos.");
        }
        log.accept("Backup criado: " + output.getFileName() + " (" + Files.size(output) + " bytes).");
        return output;
    }
}
