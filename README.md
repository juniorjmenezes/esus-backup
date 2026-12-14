# e-SUS Backup Transfer

Aplicativo desktop Java para enviar um arquivo/pasta de backup já existente ou gerar um backup PostgreSQL do e-SUS e enviá-lo para uma pasta local, unidade mapeada/UNC, NAS ou Google Drive. A geração usa `pg_dump`; o aplicativo não executa a rotina de backup da interface original do e-SUS.

## Requisitos

- Windows 10/11 (64 bits)
- Pelo instalador: nada além disso (o Java já vem incluído)
- Para compilar: JDK 17 ou superior e Maven 3.8 ou superior
- Para gerar o instalador: também o [Inno Setup 6](https://jrsoftware.org/isinfo.php)

## Gerar o instalador

No PowerShell, dentro desta pasta:

```powershell
powershell -ExecutionPolicy Bypass -File .\build-installer.ps1
```

O script compila o JAR, monta o programa com um Java reduzido embutido (`jpackage`) e gera `dist\eSUS-Backup-Setup-<versão>.exe` (cerca de 45 MB). A versão vem do `pom.xml`; o ícone é o `backup-postgres.ico` da raiz. JDK, Maven e Inno Setup são localizados automaticamente (ou pelas variáveis `JAVA_HOME`, `MAVEN_HOME` e `ISCC`).

O instalador, em português:

- instala por usuário, sem pedir senha de administrador (quem tiver permissão pode escolher instalar para todos);
- cria atalhos no Menu Iniciar e, opcionalmente, na Área de Trabalho;
- atualiza a versão anterior quando executado de novo (mantém configurações e agendamento);
- na desinstalação, remove o backup automático diário e as senhas protegidas, mas mantém o histórico e as cópias locais de backup.

**Assinatura digital:** o instalador e o programa não são assinados. Em computadores com o *Controle Inteligente de Aplicativos* do Windows 11 ativado, ou com políticas corporativas de controle de aplicativos, o Windows pode bloquear a instalação. Para distribuição ampla, assine `dist\*.exe` (e, idealmente, o `eSUS Backup.exe` antes de empacotar) com um certificado de assinatura de código usando `signtool`. Em computadores comuns, o SmartScreen pode exibir "O Windows protegeu o computador"; nesse caso, use **Mais informações › Executar assim mesmo**.

## Gerar o aplicativo

No terminal, dentro desta pasta:

```powershell
mvn package
java -jar target\esus-backup-transfer-1.0.0.jar
```

O JAR com dependências será criado em `target/esus-backup-transfer-1.0.0.jar`.
Na instalação de desenvolvimento deste projeto, também é possível iniciar com duplo clique em `executar.bat`; o script usa Java 17 e mantém a janela aberta se ocorrer um erro.

## Enviar para NAS ou unidade de rede

O bloco **Destino compartilhado** permanece visível em todas as abas e configura o local usado pelo envio de backup existente, pela geração do backup e pelo agendamento. Selecione **NAS / Unidade de rede** e indique o destino: uma unidade mapeada (por exemplo `Z:\Backups`) ou um caminho UNC (por exemplo `\\servidor\compartilhamento\Backups`). Para usar outra conta no compartilhamento, abra a aba **Credenciais de rede** e informe usuário e senha SMB. A senha é usada na tentativa manual e removida da memória ao terminar; quando necessária ao agendamento, ela é protegida pelo Windows. Sem credenciais, o aplicativo usa a sessão atual do Windows. Cada envio cria uma pasta exclusiva com data e hora.

## Gerar backup do e-SUS

Na aba **Gerar e enviar backup**, selecione `pg_dump.exe` da instalação do e-SUS (o aplicativo tenta localizar a instalação automaticamente) e confirme banco `esus`, usuário `postgres` e porta `5433` ou ajuste os valores conforme a instalação. O destino é o que aparece no bloco **Destino compartilhado**, sempre visível acima das abas. A senha é lida automaticamente de `C:\Program Files\e-SUS\webserver\config\application.properties` quando a configuração corresponde aos valores padrão; se o arquivo não estiver disponível, informe-a no campo opcional. **Gerar e enviar backup do e-SUS** cria um arquivo PostgreSQL no formato custom, mantém uma cópia local e envia outra ao destino compartilhado. O serviço PostgreSQL do e-SUS precisa estar ativo.

## Agendar backup diário

Na aba **Agendamento diário**, informe o horário no formato `HH:mm` e clique em **Agendar diariamente**. O aplicativo registra uma tarefa no Agendador de Tarefas do Windows para executar como o mesmo usuário do Windows. O computador precisa estar ligado e o usuário conectado. O agendamento usa o destino compartilhado e as configurações de banco das outras abas. Se o destino for Google Drive, faça antes um envio manual e conclua a autorização da conta Google. A senha do banco e, se informada, a senha SMB são protegidas pelo DPAPI do Windows para esse usuário e não são gravadas nas preferências do aplicativo. As execuções e erros ficam em `%APPDATA%\eSUSBackupTransfer\scheduled.log`; as cópias locais ficam na pasta configurada na tela. Use **Remover agendamento** para apagar a tarefa e os segredos protegidos.

Os dados de conexão PostgreSQL padrão foram identificados no serviço original fornecido e podem variar entre instalações/versões. O aplicativo lê a senha do arquivo de configuração local do e-SUS em tempo de execução; não incorpora a senha ao JAR nem tenta obtê-la dos logs.

## Configurar o Google Drive

1. No Google Cloud Console, crie ou selecione um projeto e ative a **Google Drive API**.
2. Configure a tela de consentimento OAuth e crie um ID do cliente do tipo **Aplicativo para computador (Desktop app)**.
3. Baixe o JSON do cliente OAuth e selecione esse arquivo no aplicativo.
4. No primeiro envio, o navegador padrão será aberto para autenticação e autorização da conta Google.
5. Opcionalmente, informe o ID de uma pasta criada anteriormente pelo próprio aplicativo para usá-la como pasta pai. Sem esse ID, a pasta de backup é criada na raiz do Meu Drive.

O token OAuth fica em `%USERPROFILE%\.esus-backup-transfer\tokens`. O aplicativo solicita o escopo `drive.file`, limitado aos arquivos que ele cria ou que o usuário abre com ele.

## Observações

- A estrutura de subpastas da origem é preservada no destino.
- No Google Drive, a pasta de envio pode ser compartilhada usando o link mostrado ao concluir, conforme as permissões da conta Google.
- Não apague a origem até confirmar que o envio terminou e que o backup está acessível no destino.
