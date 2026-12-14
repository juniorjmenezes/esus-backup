package br.gov.esus.backup;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.stream.Stream;

final class NetworkTransfer {
    private NetworkTransfer() {}

    static TransferResult copy(Path source, Path destinationRoot, Consumer<String> log) throws IOException {
        Path target = destinationRoot.resolve(BackupWindow.backupFolderName(source));
        Files.createDirectories(target);
        AtomicLong count = new AtomicLong();
        AtomicLong bytes = new AtomicLong();
        if (Files.isDirectory(source)) {
            try (Stream<Path> paths = Files.walk(source)) {
                for (Path item : paths.toList()) {
                    Path relative = source.relativize(item);
                    Path destination = target.resolve(relative);
                    if (Files.isDirectory(item)) {
                        Files.createDirectories(destination);
                    } else {
                        Files.createDirectories(destination.getParent());
                        long size = Files.size(item);
                        Files.copy(item, destination, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
                        count.incrementAndGet();
                        bytes.addAndGet(size);
                        log.accept("Copiado: " + relative);
                    }
                }
            }
        } else {
            Path fileTarget = target.resolve(source.getFileName());
            Files.copy(source, fileTarget, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
            count.incrementAndGet();
            bytes.addAndGet(Files.size(source));
            log.accept("Copiado: " + source.getFileName());
        }
        if (count.get() == 0) throw new IOException("A origem não contém arquivos para enviar.");
        log.accept("Destino: " + target);
        return new TransferResult(target.toString(), count.get(), bytes.get());
    }
}
