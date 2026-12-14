# e-SUS Backup

Programa para Windows que gera o backup do banco de dados do **e-SUS** e envia a cópia para uma **pasta de rede, NAS ou Google Drive**. O backup também pode ser **agendado para rodar todos os dias**.

## ⬇️ Baixar

**[Baixar a versão mais recente](https://github.com/juniorjmenezes/esus-backup/releases/latest)**: na página que abrir, clique em `eSUS-Backup-Setup-<versão>.exe`, em *Assets*.

### Como instalar

1. Execute o instalador baixado e siga o assistente. Não é preciso ter o Java instalado nem senha de administrador.
2. Se aparecer **"O Windows protegeu o computador"** (SmartScreen), clique em **Mais informações › Executar assim mesmo**.

> **Erro 4551 — "Uma política de Controle de Aplicativo bloqueou este arquivo"**
> Aparece em computadores com o *Controle Inteligente de Aplicativos* do Windows 11 ativado, porque o instalador ainda não tem assinatura digital. Nesses computadores não há como contornar o bloqueio, e **não é recomendável desligar essa proteção** (depois de desligada, ela só volta reinstalando o Windows). Estamos providenciando a assinatura digital; acompanhe as próximas versões.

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
- Na desinstalação, o agendamento e as senhas protegidas são removidos; o histórico (`%APPDATA%\eSUSBackupTransfer`) e as cópias locais de backup são mantidos.

## Para desenvolvedores

### Requisitos

- JDK 17 ou superior e Maven 3.8 ou superior
- Para gerar o instalador: também o [Inno Setup 6](https://jrsoftware.org/isinfo.php)

### Compilar e executar

```powershell
mvn package
java -jar target\esus-backup-transfer-1.0.0.jar
```

### Gerar o instalador

```powershell
powershell -ExecutionPolicy Bypass -File .\build-installer.ps1
```

O script compila o JAR, monta o programa com um Java reduzido embutido (`jpackage`) e gera `dist\eSUS-Backup-Setup-<versão>.exe`. A versão vem do `pom.xml`, e o ícone é o `backup-postgres.ico` da raiz. JDK, Maven e Inno Setup são localizados automaticamente (ou pelas variáveis `JAVA_HOME`, `MAVEN_HOME` e `ISCC`).

O instalador fica em português, instala por usuário sem pedir senha de administrador (quem tiver permissão pode instalar para todos), cria atalhos e atualiza a versão anterior mantendo as configurações.

O GitHub Actions ([`.github/workflows/build.yml`](.github/workflows/build.yml)) gera o instalador a cada alteração e, quando uma tag `v*` é enviada, publica a versão em *Releases*.

## Licença

[MIT](LICENSE) © Júnior Menezes

---

Desenvolvido por **Júnior Menezes**. Gostou? Apoie o projeto com um PIX: `juniorjmenezes@gmail.com`
