package br.gov.esus.backup;

import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.Structure;
import com.sun.jna.WString;
import com.sun.jna.win32.StdCallLibrary;
import com.sun.jna.win32.W32APITypeMapper;
import com.sun.jna.win32.W32APIOptions;

import java.io.IOException;
import java.util.Arrays;

/** Abre uma conexão SMB temporária no Windows sem passar a senha pela linha de comando. */
final class WindowsNetworkAuth {
    private static final int RESOURCE_DISK = 1;
    private static final int CONNECT_TEMPORARY = 0x00000004;
    private static final int NO_ERROR = 0;
    private static final int ERROR_ACCESS_DENIED = 5;
    private static final int ERROR_INVALID_PASSWORD = 86;
    private static final int ERROR_BAD_NET_NAME = 67;
    private static final int ERROR_LOGON_FAILURE = 1326;
    private static final int ERROR_SESSION_CREDENTIAL_CONFLICT = 1219;

    private WindowsNetworkAuth() {}

    static void connect(String uncPath, String username, char[] password) throws IOException {
        String shareRoot = shareRoot(uncPath);
        Memory passwordMemory = new Memory((long) (password.length + 1) * 2);
        try {
            for (int i = 0; i < password.length; i++) {
                passwordMemory.setShort((long) i * 2, (short) password[i]);
            }
            passwordMemory.setShort((long) password.length * 2, (short) 0);

            NetworkResource resource = new NetworkResource();
            resource.dwType = RESOURCE_DISK;
            resource.lpRemoteName = shareRoot;
            resource.write();

            int result = Mpr.INSTANCE.WNetAddConnection2W(
                    resource,
                    passwordMemory,
                    new WString(username),
                    CONNECT_TEMPORARY);
            if (result != NO_ERROR) {
                throw new IOException(errorMessage(shareRoot, result));
            }
        } finally {
            Arrays.fill(password, '\0');
            passwordMemory.clear();
            passwordMemory.close();
        }
    }

    private static String shareRoot(String uncPath) throws IOException {
        String normalized = uncPath.replace('/', '\\');
        if (!normalized.startsWith("\\\\")) {
            throw new IOException("Para usar credenciais, informe o destino como caminho UNC: \\\\servidor\\compartilhamento\\pasta.");
        }
        String[] parts = normalized.substring(2).split("\\\\");
        if (parts.length < 2 || parts[0].isBlank() || parts[1].isBlank()) {
            throw new IOException("O caminho UNC precisa informar servidor e compartilhamento, por exemplo \\\\servidor\\Backups.");
        }
        return "\\\\" + parts[0] + "\\" + parts[1];
    }

    private static String errorMessage(String shareRoot, int code) {
        String reason = switch (code) {
            case ERROR_ACCESS_DENIED -> "O usuário foi reconhecido, mas não tem permissão para acessar esse compartilhamento.";
            case ERROR_INVALID_PASSWORD, ERROR_LOGON_FAILURE -> "O NAS recusou o usuário ou a senha. Confira a conta SMB e tente novamente.";
            case ERROR_BAD_NET_NAME -> "O compartilhamento não foi encontrado. Confira o caminho UNC e o nome da pasta compartilhada.";
            case ERROR_SESSION_CREDENTIAL_CONFLICT -> "O Windows já tem uma conexão com esse NAS usando outro usuário. Feche essa conexão no Windows e tente novamente.";
            default -> "O Windows não conseguiu abrir a conexão SMB (código " + code + ").";
        };
        return "Falha ao autenticar em " + shareRoot + ". " + reason;
    }

    private interface Mpr extends StdCallLibrary {
        Mpr INSTANCE = Native.load("Mpr", Mpr.class, W32APIOptions.UNICODE_OPTIONS);

        int WNetAddConnection2W(NetworkResource resource, Pointer password, WString username, int flags);
    }

    @Structure.FieldOrder({"dwScope", "dwType", "dwDisplayType", "dwUsage", "lpLocalName", "lpRemoteName", "lpComment", "lpProvider"})
    public static final class NetworkResource extends Structure {
        public int dwScope;
        public int dwType;
        public int dwDisplayType;
        public int dwUsage;
        public String lpLocalName;
        public String lpRemoteName;
        public String lpComment;
        public String lpProvider;

        public NetworkResource() {
            super(W32APITypeMapper.UNICODE);
        }
    }
}
