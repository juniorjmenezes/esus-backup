# e-SUS Backup

Programa para Windows que gera o backup do banco de dados do **e-SUS** e envia a cópia para uma **pasta de rede, NAS ou Google Drive**. O backup também pode ser **agendado para rodar todos os dias**.

## ⬇️ Baixar

**[Baixar a versão mais recente](https://github.com/juniorjmenezes/esus-backup/releases/latest)**: na página que abrir, clique em `eSUS-Backup-<versão>.zip`, em *Assets*.

### Como usar o programa baixado

Não precisa instalar nada: o Java já vem incluído.

1. Clique com o botão direito no ZIP baixado e escolha **Extrair tudo…**.
2. Mova a pasta **eSUS Backup** para um local definitivo, como `C:\eSUS Backup` ou `Documentos\eSUS Backup`. Não deixe em *Downloads*: o backup agendado usa esse local e para de funcionar se a pasta for movida ou apagada.
3. Abra **eSUS Backup.exe**. Para criar um atalho, clique com o botão direito nele e escolha *Mostrar mais opções › Enviar para › Área de trabalho (criar atalho)*.
4. Se aparecer **"O Windows protegeu o computador"** (SmartScreen), clique em **Mais informações › Executar assim mesmo**.

**Atualizar:** feche o programa e substitua o conteúdo da pasta pelo da nova versão, no mesmo local. Configurações e agendamento são mantidos.

**Remover:** se houver agendamento, clique em *Remover agendamento* na aba *Agendamento diário*. Depois feche o programa e apague a pasta.

> **Erro 4551 — "Uma política de Controle de Aplicativo bloqueou este arquivo"**
> Pode aparecer em computadores com o *Controle Inteligente de Aplicativos* do Windows 11 ativado, porque o programa ainda não tem assinatura digital. **Não é recomendável desligar essa proteção**: depois de desligada, ela só volta reinstalando o Windows. A assinatura digital está sendo providenciada; acompanhe as próximas versões.

### Requisitos

- Windows 10 ou 11 (64 bits), no computador onde o e-SUS está instalado.

## Como usar

**1. Escolha o destino**, no quadro *Para onde enviar os backups*, no alto da janela. Ele vale para todas as abas.

- **NAS / Unidade de rede:** uma unidade mapeada (`Z:\Backups`) ou um caminho de rede (`\\servidor\compartilhamento\Backups`). Para entrar com outro usuário, informe usuário e senha em **Definições › Usuário e senha da rede**; sem isso, é usado o login atual do Windows.
- **Google Drive:** veja [Configurar o Google Drive](#configurar-o-google-drive).

**2. Escolha a tarefa** em uma das abas:

- **Gerar backup agora:** gera o backup do banco do e-SUS com `pg_dump`, guarda uma cópia neste computador e envia outra ao destino. O programa localiza a instalação do e-SUS e a senha do banco automaticamente; se não conseguir, marque *Mostrar configurações do banco de dados* e informe os dados (padrão: banco `esus`, porta `5433`, usuário `postgres`). O serviço PostgreSQL do e-SUS precisa estar ativo.
- **Enviar backup existente:** envia um arquivo ou uma pasta de backup que já existe. Você também pode arrastá-lo para a janela.
- **Agendamento diário:** escolha o horário e clique em **Salvar agendamento diário**. O Agendador de Tarefas do Windows executa o backup todos os dias, com este usuário do Windows; o computador precisa estar ligado e o usuário conectado. O botão **Ver histórico** abre o registro das execuções.

**3. Acompanhe** o andamento no quadro inferior. Cada envio cria no destino uma pasta com a data e a hora; os arquivos originais não são alterados.

## Configurar o Google Drive

1. No [Google Cloud Console](https://console.cloud.google.com/), crie ou selecione um projeto e ative a **Google Drive API**.
2. Configure a tela de consentimento OAuth e crie um ID do cliente do tipo **Aplicativo para computador (Desktop app)**.
3. Baixe o JSON do cliente OAuth e selecione esse arquivo no programa.
4. No primeiro envio, o navegador será aberto para você autorizar a conta Google. Faça isso antes de agendar backups para o Drive.
5. Opcionalmente, informe o ID de uma pasta do Drive para usá-la como pasta pai; sem ele, a pasta do backup é criada na raiz do *Meu Drive*.

O programa pede apenas o escopo `drive.file`, limitado aos arquivos que ele mesmo cria.

## Privacidade e segurança

- O programa não envia nenhuma informação a outros sistemas, exceto quando o usuário pede: o backup vai somente para o destino escolhido (pasta de rede, NAS ou a conta do Google Drive autorizada pelo próprio usuário).
- A senha do banco é lida do arquivo de configuração local do e-SUS (`C:\Program Files\e-SUS\webserver\config\application.properties`) na hora do uso e não é incorporada ao programa.
- As senhas usadas pelo agendamento ficam protegidas pelo próprio Windows (DPAPI), para este usuário e este computador, e não são gravadas nas preferências. A senha de rede informada em *Definições* fica apenas na memória enquanto o programa está aberto.
- O token do Google fica em `%USERPROFILE%\.esus-backup-transfer\tokens`.
- *Remover agendamento* apaga a tarefa do Windows e as senhas protegidas. O histórico e as cópias locais de backup ficam em `%APPDATA%\eSUSBackupTransfer` e podem ser apagados manualmente.

## Para desenvolvedores

### Requisitos

- JDK 17 ou superior (com `jpackage`) e Maven 3.8 ou superior

### Compilar e executar

```powershell
mvn package
java -jar target\esus-backup-transfer-<versão>.jar
```

### Gerar o pacote ZIP

```powershell
powershell -ExecutionPolicy Bypass -File .\build.ps1
```

O script compila o JAR, monta o programa com um Java reduzido embutido (`jpackage`) e gera `dist\eSUS-Backup-<versão>.zip`, com a pasta *eSUS Backup*, o [LEIA-ME](installer/LEIA-ME.txt) e a licença. A versão vem do `pom.xml`, e o ícone é o `backup-postgres.ico` da raiz. JDK e Maven são localizados automaticamente (ou pelas variáveis `JAVA_HOME` e `MAVEN_HOME`).

O GitHub Actions ([`.github/workflows/build.yml`](.github/workflows/build.yml)) gera o ZIP a cada alteração e, quando uma tag `v*` é enviada, publica a versão em *Releases*, com as notas de `installer/release-notes-<versão>.md`.

## Licença

[MIT](LICENSE) © Júnior Menezes

---

Desenvolvido por **Júnior Menezes**. Gostou? Apoie o projeto com um PIX: `juniorjmenezes@gmail.com`
