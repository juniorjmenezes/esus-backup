; Instalador do e-SUS Backup (Inno Setup 6).
; Gerado por build-installer.ps1, que passa AppVersion, AppImageDir e OutputDir via /D.

#ifndef AppVersion
  #define AppVersion "1.0.0"
#endif
#ifndef AppImageDir
  #define AppImageDir "..\target\installer\app-image\eSUS Backup"
#endif
#ifndef OutputDir
  #define OutputDir "..\dist"
#endif

#define AppName "e-SUS Backup"
#define AppExe "eSUS Backup.exe"
#define AppPublisher "Júnior Menezes"
#define ScheduledTask "eSUSBackupTransfer-Diario"

[Setup]
; AppId identifica o programa entre versões: não altere, para que atualizações substituam a instalação anterior.
AppId={{6F2B8C1E-4D7A-4E59-9B3C-2A8E5D1F7C40}
AppName={#AppName}
AppVersion={#AppVersion}
AppVerName={#AppName} {#AppVersion}
AppPublisher={#AppPublisher}
AppCopyright=Desenvolvido por {#AppPublisher}
VersionInfoVersion={#AppVersion}
VersionInfoDescription=Instalador do {#AppName}
DefaultDirName={autopf}\eSUS Backup
DefaultGroupName={#AppName}
DisableProgramGroupPage=yes
; Instala sem pedir administrador (pasta do usuário); quem tiver permissão pode escolher instalar para todos.
PrivilegesRequired=lowest
PrivilegesRequiredOverridesAllowed=dialog
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
MinVersion=10.0
SetupIconFile=..\backup-postgres.ico
UninstallDisplayIcon={app}\{#AppExe}
UninstallDisplayName={#AppName}
OutputDir={#OutputDir}
OutputBaseFilename=eSUS-Backup-Setup-{#AppVersion}
Compression=lzma2/ultra64
SolidCompression=yes
WizardStyle=modern
CloseApplications=yes
RestartApplications=no

[Languages]
Name: "ptbr"; MessagesFile: "compiler:Languages\BrazilianPortuguese.isl"

[Tasks]
Name: "desktopicon"; Description: "Criar atalho na Área de Trabalho"; GroupDescription: "Atalhos:"

[Files]
Source: "{#AppImageDir}\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{autoprograms}\{#AppName}"; Filename: "{app}\{#AppExe}"; Comment: "Gerar e enviar backups do e-SUS"
Name: "{autodesktop}\{#AppName}"; Filename: "{app}\{#AppExe}"; Tasks: desktopicon; Comment: "Gerar e enviar backups do e-SUS"

[Run]
Filename: "{app}\{#AppExe}"; Description: "Abrir o {#AppName} agora"; Flags: nowait postinstall skipifsilent

[UninstallRun]
; Remove o backup automático diário, que deixaria de funcionar sem o programa.
Filename: "{sys}\schtasks.exe"; Parameters: "/Delete /TN ""{#ScheduledTask}"" /F"; Flags: runhidden; RunOnceId: "RemoverAgendamento"

[UninstallDelete]
; Senhas protegidas do agendamento. Preferências, histórico e cópias locais de backup são mantidos.
Type: filesandordirs; Name: "{userappdata}\eSUSBackupTransfer\secrets"

[Messages]
ptbr.WelcomeLabel2=Este assistente vai instalar o [name/ver] neste computador.%n%nO programa gera backups do banco de dados do e-SUS e os envia para uma pasta de rede, NAS ou Google Drive. O Java já vem incluído; não é preciso instalar mais nada.%n%nDesenvolvido por {#AppPublisher}.
