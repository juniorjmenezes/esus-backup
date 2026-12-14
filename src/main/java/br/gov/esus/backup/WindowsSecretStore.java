package br.gov.esus.backup;

import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.Structure;
import com.sun.jna.WString;
import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.ptr.PointerByReference;
import com.sun.jna.win32.StdCallLibrary;
import com.sun.jna.win32.W32APIOptions;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;

/** Persiste segredos protegidos pelo DPAPI para o usuário atual do Windows. */
final class WindowsSecretStore {
    private static final int CRYPTPROTECT_UI_FORBIDDEN = 0x1;
    private static final Path SECRET_DIR = Path.of(System.getenv("APPDATA"), "eSUSBackupTransfer", "secrets");

    private WindowsSecretStore() {}

    static void save(String name, char[] secret) throws IOException {
        ByteBuffer encoded = StandardCharsets.UTF_8.encode(CharBuffer.wrap(secret));
        byte[] clearBytes = new byte[encoded.remaining()];
        encoded.get(clearBytes);
        if (encoded.hasArray()) Arrays.fill(encoded.array(), (byte) 0);
        Memory inputMemory = new Memory(clearBytes.length);
        try {
            inputMemory.write(0, clearBytes, 0, clearBytes.length);
            DataBlob input = new DataBlob();
            input.cbData = clearBytes.length;
            input.pbData = inputMemory;
            input.write();
            DataBlob output = new DataBlob();
            if (!Crypt32.INSTANCE.CryptProtectData(input, new WString("eSUS Backup Transfer"), null, null, null,
                    CRYPTPROTECT_UI_FORBIDDEN, output)) {
                throw new IOException("O Windows não conseguiu proteger a credencial (erro " + Native.getLastError() + ").");
            }
            output.read();
            byte[] protectedBytes = output.pbData.getByteArray(0, output.cbData);
            try {
                Files.createDirectories(SECRET_DIR);
                Path target = file(name);
                Path temporary = Files.createTempFile(SECRET_DIR, "secret-", ".tmp");
                try {
                    Files.write(temporary, protectedBytes);
                    Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } finally {
                    Files.deleteIfExists(temporary);
                    Arrays.fill(protectedBytes, (byte) 0);
                }
            } finally {
                Kernel32.INSTANCE.LocalFree(output.pbData);
            }
        } finally {
            Arrays.fill(clearBytes, (byte) 0);
            inputMemory.clear();
            inputMemory.close();
            Arrays.fill(secret, '\0');
        }
    }

    static char[] load(String name) throws IOException {
        byte[] protectedBytes = Files.readAllBytes(file(name));
        Memory inputMemory = new Memory(protectedBytes.length);
        try {
            inputMemory.write(0, protectedBytes, 0, protectedBytes.length);
            DataBlob input = new DataBlob();
            input.cbData = protectedBytes.length;
            input.pbData = inputMemory;
            input.write();
            DataBlob output = new DataBlob();
            if (!Crypt32.INSTANCE.CryptUnprotectData(input, null, null, null, null,
                    CRYPTPROTECT_UI_FORBIDDEN, output)) {
                throw new IOException("O Windows não conseguiu recuperar uma credencial protegida (erro " + Native.getLastError() + ").");
            }
            output.read();
            byte[] clearBytes = output.pbData.getByteArray(0, output.cbData);
            try {
                CharBuffer decoded = StandardCharsets.UTF_8.decode(ByteBuffer.wrap(clearBytes));
                char[] secret = new char[decoded.remaining()];
                decoded.get(secret);
                if (decoded.hasArray()) Arrays.fill(decoded.array(), '\0');
                return secret;
            } finally {
                Arrays.fill(clearBytes, (byte) 0);
                Kernel32.INSTANCE.LocalFree(output.pbData);
            }
        } finally {
            Arrays.fill(protectedBytes, (byte) 0);
            inputMemory.clear();
            inputMemory.close();
        }
    }

    static void delete(String name) throws IOException {
        Files.deleteIfExists(file(name));
    }

    private static Path file(String name) {
        if (!name.matches("[a-zA-Z0-9._-]+")) throw new IllegalArgumentException("Identificador de credencial inválido.");
        return SECRET_DIR.resolve(name + ".dpapi");
    }

    @Structure.FieldOrder({"cbData", "pbData"})
    private static final class DataBlob extends Structure {
        public int cbData;
        public Pointer pbData;
    }

    private interface Crypt32 extends StdCallLibrary {
        Crypt32 INSTANCE = Native.load("Crypt32", Crypt32.class, W32APIOptions.UNICODE_OPTIONS);

        boolean CryptProtectData(DataBlob input, WString description, Pointer entropy, Pointer reserved,
                                 Pointer prompt, int flags, DataBlob output);

        boolean CryptUnprotectData(DataBlob input, PointerByReference description, Pointer entropy,
                                   Pointer reserved, Pointer prompt, int flags, DataBlob output);
    }
}
