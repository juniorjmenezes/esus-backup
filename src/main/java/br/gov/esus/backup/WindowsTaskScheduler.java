package br.gov.esus.backup;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class WindowsTaskScheduler {
    static final String TASK_NAME = "eSUSBackupTransfer-Diario";

    private WindowsTaskScheduler() {}

    static void createDailyTask(LocalTime time) throws IOException, InterruptedException {
        if (!System.getProperty("os.name", "").toLowerCase().contains("windows")) {
            throw new IOException("O agendamento está disponível somente no Windows.");
        }
        String command;
        String arguments;
        Path workingDirectory;
        // Pacote do jpackage (ZIP): agenda o próprio executável do programa, cujo caminho não muda entre versões.
        String launcher = System.getProperty("jpackage.app-path", "");
        if (!launcher.isBlank() && Files.isRegularFile(Path.of(launcher))) {
            command = launcher;
            arguments = "--scheduled";
            workingDirectory = Path.of(launcher).getParent();
        } else {
            // Execução direta do JAR (desenvolvimento).
            Path jar = runningJar();
            if (jar == null || !Files.isRegularFile(jar)) {
                throw new IOException("Empacote o aplicativo com Maven antes de criar o agendamento (mvn package).");
            }
            String javaw = Path.of(System.getProperty("java.home"), "bin", "javaw.exe").toString();
            if (!Files.isRegularFile(Path.of(javaw))) javaw = Path.of(System.getProperty("java.home"), "bin", "java.exe").toString();
            command = javaw;
            arguments = "-jar \"" + jar + "\" --scheduled";
            workingDirectory = jar.getParent();
        }
        String user = System.getenv("USERDOMAIN");
        if (user == null || user.isBlank()) user = System.getenv("USERNAME");
        else user += "\\" + System.getenv("USERNAME");

        LocalDate startDate = LocalDate.now();
        if (!time.isAfter(LocalTime.now())) startDate = startDate.plusDays(1);
        String start = startDate.format(DateTimeFormatter.ISO_LOCAL_DATE) + "T" + time.format(DateTimeFormatter.ofPattern("HH:mm")) + ":00";
        String xml = """
                <?xml version="1.0" encoding="UTF-16"?>
                <Task version="1.4" xmlns="http://schemas.microsoft.com/windows/2004/02/mit/task">
                  <RegistrationInfo><Description>Gera e envia o backup do e-SUS diariamente.</Description></RegistrationInfo>
                  <Triggers><CalendarTrigger><StartBoundary>%s</StartBoundary><Enabled>true</Enabled><ScheduleByDay><DaysInterval>1</DaysInterval></ScheduleByDay></CalendarTrigger></Triggers>
                  <Principals><Principal id="Author"><UserId>%s</UserId><LogonType>InteractiveToken</LogonType><RunLevel>LeastPrivilege</RunLevel></Principal></Principals>
                  <Settings><MultipleInstancesPolicy>IgnoreNew</MultipleInstancesPolicy><DisallowStartIfOnBatteries>false</DisallowStartIfOnBatteries><StopIfGoingOnBatteries>false</StopIfGoingOnBatteries><AllowHardTerminate>true</AllowHardTerminate><StartWhenAvailable>true</StartWhenAvailable><RunOnlyIfNetworkAvailable>false</RunOnlyIfNetworkAvailable><Enabled>true</Enabled><Hidden>false</Hidden><ExecutionTimeLimit>PT12H</ExecutionTimeLimit><Priority>7</Priority></Settings>
                  <Actions Context="Author"><Exec><Command>%s</Command><Arguments>%s</Arguments><WorkingDirectory>%s</WorkingDirectory></Exec></Actions>
                </Task>
                """.formatted(xml(start), xml(user), xml(command), xml(arguments), xml(workingDirectory.toString()));

        Path tempDir = Path.of(System.getenv("APPDATA"), "eSUSBackupTransfer");
        Files.createDirectories(tempDir);
        Path taskFile = Files.createTempFile(tempDir, "task-", ".xml");
        try {
            Files.writeString(taskFile, xml, StandardCharsets.UTF_16);
            run(List.of("schtasks.exe", "/Create", "/TN", TASK_NAME, "/XML", taskFile.toString(), "/F"));
        } finally {
            Files.deleteIfExists(taskFile);
        }
    }

    /**
     * Consulta a tarefa diária no Agendador do Windows.
     * Retorna vazio quando não há agendamento; caso contrário, o horário "HH:mm" (ou "" se não puder ser lido).
     */
    static Optional<String> findDailyTaskTime() {
        if (!System.getProperty("os.name", "").toLowerCase().contains("windows")) return Optional.empty();
        try {
            Process process = new ProcessBuilder("schtasks.exe", "/Query", "/TN", TASK_NAME, "/XML")
                    .redirectErrorStream(true).start();
            byte[] bytes = process.getInputStream().readAllBytes();
            if (process.waitFor() != 0) return Optional.empty();
            String output = new String(bytes, StandardCharsets.ISO_8859_1).replace("\0", "");
            Matcher matcher = Pattern.compile("<StartBoundary>[^<T]*T(\\d{2}:\\d{2})").matcher(output);
            return Optional.of(matcher.find() ? matcher.group(1) : "");
        } catch (IOException ex) {
            return Optional.empty();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        }
    }

    static void deleteDailyTask() throws IOException, InterruptedException {
        run(List.of("schtasks.exe", "/Delete", "/TN", TASK_NAME, "/F"));
    }

    private static void run(List<String> command) throws IOException, InterruptedException {
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
        int code = process.waitFor();
        if (code != 0) throw new IOException("O Agendador de Tarefas do Windows retornou erro: " + output);
    }

    private static Path runningJar() {
        try {
            return Path.of(Main.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toAbsolutePath().normalize();
        } catch (Exception ex) {
            return null;
        }
    }

    private static String xml(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&apos;");
    }
}
