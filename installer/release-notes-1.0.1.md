## e-SUS Backup 1.0.1

Esta versão troca o instalador por um **pacote ZIP portátil**: não é preciso instalar nada.

### Como usar

1. Baixe o arquivo **eSUS-Backup-1.0.1.zip** (em *Assets*, logo abaixo).
2. Clique com o botão direito no ZIP e escolha **Extrair tudo…**.
3. Mova a pasta **eSUS Backup** para um local definitivo, como `C:\eSUS Backup` ou `Documentos\eSUS Backup`. Não deixe em *Downloads*: o backup agendado usa esse local e para de funcionar se a pasta for movida ou apagada.
4. Abra **eSUS Backup.exe**. O Java já vem incluído.
5. Se aparecer **"O Windows protegeu o computador"**, clique em **Mais informações › Executar assim mesmo**.

O arquivo **LEIA-ME.txt**, dentro da pasta, explica também como criar um atalho, atualizar e remover o programa.

### Quem instalou a versão 1.0.0

Desinstale a 1.0.0 em **Configurações › Aplicativos › Aplicativos instalados › e-SUS Backup** antes de usar a 1.0.1. Depois, abra a 1.0.1 e salve o agendamento de novo, na aba *Agendamento diário*, para que ele passe a usar a nova pasta. As demais configurações são mantidas.

> **Erro 4551 ("Uma política de Controle de Aplicativo bloqueou este arquivo"):** pode aparecer em computadores com o *Controle Inteligente de Aplicativos* do Windows 11 ativado, porque o programa ainda não tem assinatura digital. A assinatura está sendo providenciada. Não desligue essa proteção: depois de desligada, ela só volta reinstalando o Windows.

### Requisitos

- Windows 10 ou 11 (64 bits), no computador onde o e-SUS está instalado.

---

Desenvolvido por Júnior Menezes · [Código-fonte](https://github.com/juniorjmenezes/esus-backup) (licença MIT) · Gostou? Apoie o projeto com um PIX: juniorjmenezes@gmail.com
