package br.gov.esus.backup;

import com.google.api.client.auth.oauth2.Credential;
import com.google.api.client.extensions.java6.auth.oauth2.AuthorizationCodeInstalledApp;
import com.google.api.client.extensions.jetty.auth.oauth2.LocalServerReceiver;
import com.google.api.client.googleapis.auth.oauth2.GoogleAuthorizationCodeFlow;
import com.google.api.client.googleapis.auth.oauth2.GoogleClientSecrets;
import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.http.FileContent;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.client.util.store.FileDataStoreFactory;
import com.google.api.services.drive.Drive;
import com.google.api.services.drive.DriveScopes;
import com.google.api.services.drive.model.File;
import com.google.api.services.drive.model.FileList;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.stream.Stream;

final class DriveTransfer {
    private static final String APPLICATION_NAME = "e-SUS Backup Transfer";
    private static final GsonFactory JSON = GsonFactory.getDefaultInstance();

    private DriveTransfer() {}

    static TransferResult upload(Path source, Path credentialsFile, String parentFolderId, Consumer<String> log) throws Exception {
        Drive drive = createDrive(credentialsFile);
        String targetFolderName = BackupWindow.backupFolderName(source);
        File folder = new File().setName(targetFolderName).setMimeType("application/vnd.google-apps.folder");
        if (!parentFolderId.isBlank()) folder.setParents(Collections.singletonList(parentFolderId));
        folder = drive.files().create(folder).setFields("id,name,webViewLink").execute();
        log.accept("Pasta criada no Google Drive: " + targetFolderName);

        AtomicLong count = new AtomicLong();
        AtomicLong bytes = new AtomicLong();
        if (Files.isDirectory(source)) {
            try (Stream<Path> paths = Files.walk(source)) {
                for (Path item : paths.filter(Files::isRegularFile).toList()) {
                    Path relative = source.relativize(item);
                    String parentId = ensureDriveFolders(drive, folder.getId(), relative.getParent());
                    uploadFile(drive, item, parentId);
                    count.incrementAndGet();
                    bytes.addAndGet(Files.size(item));
                    log.accept("Enviado: " + relative);
                }
            }
        } else {
            uploadFile(drive, source, folder.getId());
            count.incrementAndGet();
            bytes.addAndGet(Files.size(source));
            log.accept("Enviado: " + source.getFileName());
        }
        if (count.get() == 0) throw new IOException("A origem não contém arquivos para enviar.");
        String location = folder.getWebViewLink() == null ? "Google Drive (" + folder.getId() + ")" : folder.getWebViewLink();
        return new TransferResult(location, count.get(), bytes.get());
    }

    private static Drive createDrive(Path credentialsFile) throws Exception {
        NetHttpTransport transport = GoogleNetHttpTransport.newTrustedTransport();
        GoogleClientSecrets secrets;
        try (Reader reader = Files.newBufferedReader(credentialsFile)) {
            secrets = GoogleClientSecrets.load(JSON, reader);
        }
        Path tokenDirectory = Path.of(System.getProperty("user.home"), ".esus-backup-transfer", "tokens");
        Files.createDirectories(tokenDirectory);
        GoogleAuthorizationCodeFlow flow = new GoogleAuthorizationCodeFlow.Builder(
                transport, JSON, secrets, List.of(DriveScopes.DRIVE_FILE))
                .setDataStoreFactory(new FileDataStoreFactory(tokenDirectory.toFile()))
                .setAccessType("offline")
                .build();
        Credential credential = new AuthorizationCodeInstalledApp(flow, new LocalServerReceiver()).authorize("user");
        return new Drive.Builder(transport, JSON, credential).setApplicationName(APPLICATION_NAME).build();
    }

    private static String ensureDriveFolders(Drive drive, String rootId, Path relativeParent) throws IOException {
        String currentId = rootId;
        if (relativeParent == null) return currentId;
        for (Path part : relativeParent) {
            String name = part.toString().replace("'", "\\'");
            String query = "'" + currentId + "' in parents and name = '" + name + "' and mimeType = 'application/vnd.google-apps.folder' and trashed = false";
            FileList existing = drive.files().list().setQ(query).setPageSize(1).setFields("files(id,name)").execute();
            if (!existing.getFiles().isEmpty()) {
                currentId = existing.getFiles().get(0).getId();
            } else {
                File folder = new File().setName(part.toString()).setMimeType("application/vnd.google-apps.folder")
                        .setParents(Collections.singletonList(currentId));
                currentId = drive.files().create(folder).setFields("id").execute().getId();
            }
        }
        return currentId;
    }

    private static void uploadFile(Drive drive, Path localFile, String parentId) throws IOException {
        String mimeType = Files.probeContentType(localFile);
        File metadata = new File().setName(localFile.getFileName().toString())
                .setParents(Collections.singletonList(parentId));
        drive.files().create(metadata, new FileContent(mimeType == null ? "application/octet-stream" : mimeType,
                localFile.toFile())).setFields("id,name").execute();
    }
}
