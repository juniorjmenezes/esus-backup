package br.gov.esus.backup;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFormattedTextField;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ScrollPaneConstants;
import javax.swing.SpinnerDateModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.TransferHandler;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.filechooser.FileSystemView;
import javax.swing.text.DefaultFormatter;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.event.InputEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.prefs.Preferences;

final class BackupWindow extends JFrame {
    // Estes textos também são gravados nas preferências e lidos pelo agendamento: não altere.
    private static final String NETWORK = "NAS / Unidade de rede";
    private static final String DRIVE = "Google Drive";
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter LOG_TIME = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final Path APP_DIR = Path.of(System.getenv("APPDATA"), "eSUSBackupTransfer");
    private static final Path SCHEDULE_LOG = APP_DIR.resolve("scheduled.log");

    private final Preferences preferences = Preferences.userNodeForPackage(BackupWindow.class);

    // Destino
    private final JComboBox<String> destinationType = new JComboBox<>(new String[]{NETWORK, DRIVE});
    private final JPanel destinationCard = new JPanel(new BorderLayout());
    private final JPanel networkCard;
    private final JPanel driveCard;
    private final JTextField destinationField = new JTextField(30);
    private final JLabel networkAccessLabel = new JLabel();
    // Credenciais de rede (menu Definições). A senha fica só na memória durante a sessão.
    private String networkUsername = "";
    private char[] networkPassword = new char[0];
    private final JTextField credentialsField = new JTextField(30);
    private final JTextField driveFolderField = new JTextField(30);

    // Gerar backup
    private final JTextField pgDumpField = new JTextField(30);
    private final JTextField pgDatabaseField = new JTextField(12);
    private final JTextField pgPortField = new JTextField(6);
    private final JTextField pgUserField = new JTextField(12);
    private final JPasswordField databasePasswordField = new JPasswordField(16);
    private final JTextField outputDirectoryField = new JTextField(30);
    private final JLabel readinessLabel = new JLabel();
    private final JCheckBox advancedCheck = new JCheckBox("Mostrar configurações do banco de dados");
    private final JPanel advancedPanel = new JPanel(new GridBagLayout());

    // Enviar existente
    private final JTextField sourceField = new JTextField(30);

    // Agendamento
    private final JSpinner scheduleTimeSpinner = new JSpinner(new SpinnerDateModel());
    private final JLabel scheduleStatusLabel = new JLabel(" ");

    // Ações
    private final JButton createAndSendButton = new JButton("Gerar e enviar backup agora");
    private final JButton transferButton = new JButton("Enviar para o destino");
    private final JButton scheduleButton = new JButton("Salvar agendamento diário");
    private final JButton removeScheduleButton = new JButton("Remover agendamento");
    private final List<JComponent> busyLocked;

    // Andamento
    private final JProgressBar progress = new JProgressBar();
    private final JTextArea log = new JTextArea();
    private boolean busy;

    BackupWindow() {
        super("e-SUS Backup");
        if (!AppIcon.images().isEmpty()) setIconImages(AppIcon.images());
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { exitApplication(); }
        });

        loadPreferences();
        networkCard = createNetworkCard();
        driveCard = createDriveCard();
        busyLocked = List.of(createAndSendButton, transferButton, scheduleButton, removeScheduleButton, destinationType);

        setJMenuBar(createMenuBar());
        JPanel root = new JPanel(new BorderLayout());
        setContentPane(root);

        JPanel work = new JPanel(new BorderLayout(0, 8));
        work.setBorder(BorderFactory.createEmptyBorder(8, 10, 4, 10));
        work.add(createDestinationSection(), BorderLayout.NORTH);
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Gerar backup agora", scrollable(createGenerateTab()));
        tabs.addTab("Enviar backup existente", scrollable(createExistingTab()));
        tabs.addTab("Agendamento diário", scrollable(createScheduleTab()));
        tabs.setToolTipTextAt(0, "Gera uma cópia do banco de dados do e-SUS e envia ao destino");
        tabs.setToolTipTextAt(1, "Envia um arquivo ou pasta de backup que já existe");
        tabs.setToolTipTextAt(2, "Faz o backup automaticamente todos os dias");
        work.add(tabs, BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, work, createActivityPanel());
        split.setBorder(BorderFactory.createEmptyBorder());
        split.setResizeWeight(1.0);
        split.setContinuousLayout(true);
        split.setDividerSize(7);
        root.add(split, BorderLayout.CENTER);
        root.add(createCreditsBar(), BorderLayout.SOUTH);

        wireActions();
        updateDestinationCard();
        updateNetworkAccessLabel();
        updateReadiness();
        setAdvancedVisible(!isPgDumpValid());
        refreshScheduleStatus();

        // Tamanho confortável, limitado à área útil da tela (sem maximizar: campos muito largos dificultam a leitura).
        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setMinimumSize(new Dimension(Math.min(860, screen.width), Math.min(640, screen.height)));
        setSize(Math.min(1040, screen.width), Math.min(860, screen.height));
        setLocationRelativeTo(null);
        appendLog("Pronto. Escolha o destino e a tarefa desejada.");
    }

    // ------------------------------------------------------------------ Montagem da tela

    private void loadPreferences() {
        sourceField.setText(preferences.get("source", ""));
        destinationField.setText(preferences.get("destination", ""));
        driveFolderField.setText(preferences.get("driveFolder", ""));
        credentialsField.setText(preferences.get("credentials", ""));
        Path detectedPgDump = PostgresBackupService.findPgDump();
        pgDumpField.setText(preferences.get("pgDump", detectedPgDump == null ? "" : detectedPgDump.toString()));
        pgPortField.setText(preferences.get("pgPort", "5433"));
        pgUserField.setText(preferences.get("pgUser", "postgres"));
        pgDatabaseField.setText(preferences.get("pgDatabase", "esus"));
        outputDirectoryField.setText(preferences.get("backupOutput", APP_DIR.resolve("backups").toString()));
        destinationType.setSelectedItem(preferences.get("destinationType", NETWORK));
        networkUsername = preferences.get("networkUsername", "").trim();

        scheduleTimeSpinner.setEditor(new JSpinner.DateEditor(scheduleTimeSpinner, "HH:mm"));
        JFormattedTextField timeText = ((JSpinner.DefaultEditor) scheduleTimeSpinner.getEditor()).getTextField();
        ((DefaultFormatter) timeText.getFormatter()).setCommitsOnValidEdit(true);
        timeText.setColumns(5);
        LocalTime savedTime;
        try {
            savedTime = LocalTime.parse(preferences.get("scheduleTime", "02:00"), HH_MM);
        } catch (Exception ex) {
            savedTime = LocalTime.of(2, 0);
        }
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, savedTime.getHour());
        calendar.set(Calendar.MINUTE, savedTime.getMinute());
        calendar.set(Calendar.SECOND, 0);
        scheduleTimeSpinner.setValue(calendar.getTime());
    }

    private JMenuBar createMenuBar() {
        JMenuBar menuBar = new JMenuBar();
        JMenu fileMenu = new JMenu("Arquivo");
        fileMenu.setMnemonic('A');
        JMenuItem openLocal = new JMenuItem("Abrir pasta dos backups locais", MenuIcons.folder());
        openLocal.addActionListener(e -> openFolder(outputDirectoryField.getText().trim()));
        JMenuItem openHistory = new JMenuItem("Ver histórico do backup agendado", MenuIcons.history());
        openHistory.addActionListener(e -> openScheduleLog());
        JMenuItem clearLog = new JMenuItem("Limpar andamento", MenuIcons.clear());
        clearLog.addActionListener(e -> log.setText(""));
        JMenuItem exit = new JMenuItem("Sair", MenuIcons.exit());
        exit.addActionListener(e -> exitApplication());
        fileMenu.add(openLocal);
        fileMenu.add(openHistory);
        fileMenu.add(clearLog);
        fileMenu.addSeparator();
        fileMenu.add(exit);

        JMenu settingsMenu = new JMenu("Definições");
        settingsMenu.setMnemonic('D');
        JMenuItem networkCredentials = new JMenuItem("Usuário e senha da rede…", MenuIcons.networkKey());
        networkCredentials.addActionListener(e -> editNetworkCredentials());
        settingsMenu.add(networkCredentials);

        JMenu helpMenu = new JMenu("Ajuda");
        helpMenu.setMnemonic('j');
        JMenuItem about = new JMenuItem("Sobre", MenuIcons.info());
        about.addActionListener(e -> showAbout());
        helpMenu.add(about);

        menuBar.add(fileMenu);
        menuBar.add(settingsMenu);
        menuBar.add(helpMenu);
        return menuBar;
    }

    private JComponent createDestinationSection() {
        Ui.Form form = new Ui.Form();
        form.row("Enviar para:", Ui.left(destinationType));
        form.full(destinationCard, new Insets(0, 0, 0, 0));
        form.full(Ui.hint("Este destino é usado em todas as abas: backup gerado agora, backup existente e agendamento."),
                new Insets(2, 0, 0, 0));
        destinationCard.setOpaque(false);
        return Ui.section("Para onde enviar os backups", form.panel);
    }

    private JPanel createNetworkCard() {
        Ui.Form form = new Ui.Form();
        JButton browse = new JButton("Procurar…");
        browse.addActionListener(e -> chooseInto(destinationField, "Selecione a pasta de destino (inclui unidades de rede)", true, null));
        form.row("Pasta de destino:", destinationField, browse);
        form.indented(Ui.hint("Exemplos: Z:\\Backups   ou   \\\\servidor\\compartilhamento\\Backups"));
        form.row("Acesso à rede:", networkAccessLabel);
        return form.panel;
    }

    private JPanel createDriveCard() {
        Ui.Form form = new Ui.Form();
        JButton browse = new JButton("Procurar…");
        browse.addActionListener(e -> chooseInto(credentialsField, "Selecione o JSON OAuth (aplicativo Desktop) do Google Cloud",
                false, new FileNameExtensionFilter("Arquivo JSON (*.json)", "json")));
        form.row("Credenciais do Google (JSON):", credentialsField, browse);
        form.row("ID da pasta no Drive (opcional):", driveFolderField);
        form.indented(Ui.hint("No primeiro envio, o navegador será aberto para você autorizar a conta Google."));
        return form.panel;
    }

    private JComponent createGenerateTab() {
        Ui.Form form = new Ui.Form(new Ui.WidthTrackingPanel(new GridBagLayout()));
        form.full(new JLabel(Ui.html("Cria uma cópia de segurança do banco de dados do e-SUS e envia para o destino escolhido acima.\n"
                + "Uma cópia também fica guardada neste computador.")));
        form.gap(6);
        form.full(Ui.left(createAndSendButton));
        form.gap(2);
        form.full(readinessLabel);
        form.gap(8);
        advancedCheck.setOpaque(false);
        form.full(advancedCheck);

        JButton choosePgDump = new JButton("Procurar…");
        choosePgDump.addActionListener(e -> chooseInto(pgDumpField, "Selecione o pg_dump.exe da instalação do e-SUS",
                false, new FileNameExtensionFilter("Executável pg_dump.exe", "exe")));
        JButton chooseOutput = new JButton("Procurar…");
        chooseOutput.addActionListener(e -> chooseInto(outputDirectoryField, "Selecione a pasta dos backups locais", true, null));
        JButton openOutput = new JButton("Abrir");
        openOutput.setToolTipText("Abrir a pasta dos backups locais");
        openOutput.addActionListener(e -> openFolder(outputDirectoryField.getText().trim()));

        Ui.Form advanced = new Ui.Form(advancedPanel);
        advanced.row("Programa pg_dump.exe:", pgDumpField, choosePgDump);
        advanced.row("Nome do banco:", Ui.left(pgDatabaseField));
        advanced.row("Porta:", Ui.left(pgPortField));
        advanced.row("Usuário do PostgreSQL:", Ui.left(pgUserField));
        advanced.row("Senha do PostgreSQL:", Ui.left(databasePasswordField, Ui.hint("opcional")));
        advanced.indented(Ui.hint("Deixe a senha em branco para usar a da instalação do e-SUS (lida automaticamente)."));
        advanced.row("Guardar cópias locais em:", outputDirectoryField, chooseOutput, openOutput);
        advancedPanel.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));
        form.full(advancedPanel);
        form.fillRemaining();
        form.panel.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        return form.panel;
    }

    private JComponent createExistingTab() {
        Ui.Form form = new Ui.Form(new Ui.WidthTrackingPanel(new GridBagLayout()));
        form.full(new JLabel(Ui.html("Envia um arquivo ou uma pasta de backup que já existe neste computador.\n"
                + "Os arquivos originais não são alterados; no destino é criada uma pasta com a data e a hora do envio.")));
        form.gap(6);
        JButton browse = new JButton("Procurar…");
        browse.addActionListener(e -> chooseSource());
        form.row("Arquivo ou pasta:", sourceField, browse);
        form.indented(Ui.hint("Dica: você também pode arrastar o arquivo ou a pasta para esta área."));
        form.gap(6);
        form.full(Ui.left(transferButton));
        form.fillRemaining();
        form.panel.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));

        TransferHandler originalHandler = sourceField.getTransferHandler();
        sourceField.setTransferHandler(new FileDropHandler(originalHandler, this::setSource));
        form.panel.setTransferHandler(new FileDropHandler(null, this::setSource));
        return form.panel;
    }

    private JComponent createScheduleTab() {
        Ui.Form form = new Ui.Form(new Ui.WidthTrackingPanel(new GridBagLayout()));
        form.full(new JLabel(Ui.html("Todos os dias, no horário escolhido, o Windows gera o backup do e-SUS e o envia ao destino acima,\n"
                + "usando as configurações da aba \u201CGerar backup agora\u201D.")));
        form.gap(6);
        scheduleStatusLabel.setFont(scheduleStatusLabel.getFont().deriveFont(Font.BOLD));
        form.row("Situação atual:", scheduleStatusLabel);
        form.row("Horário diário:", Ui.left(scheduleTimeSpinner, Ui.hint("formato 24 horas (ex.: 02:00)")));
        form.gap(6);
        JButton history = new JButton("Ver histórico");
        history.setToolTipText("Abre o registro das execuções automáticas");
        history.addActionListener(e -> openScheduleLog());
        form.full(Ui.left(scheduleButton, removeScheduleButton, history));
        form.gap(8);
        form.full(Ui.hint("Importante:\n"
                + "•  O computador precisa estar ligado e este usuário do Windows conectado no horário agendado.\n"
                + "•  Se o destino for Google Drive, faça antes um envio manual para autorizar a conta Google.\n"
                + "•  As senhas necessárias ficam protegidas pelo próprio Windows neste computador."));
        form.fillRemaining();
        form.panel.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        return form.panel;
    }

    private JComponent createActivityPanel() {
        progress.setStringPainted(true);
        progress.setString("Pronto");
        progress.setPreferredSize(new Dimension(100, 24));
        JButton clear = new JButton("Limpar");
        clear.addActionListener(e -> log.setText(""));

        JPanel top = new JPanel(new BorderLayout(10, 0));
        top.setOpaque(false);
        top.add(Ui.bold("Andamento"), BorderLayout.WEST);
        top.add(progress, BorderLayout.CENTER);
        top.add(clear, BorderLayout.EAST);

        log.setEditable(false);
        log.setLineWrap(true);
        log.setWrapStyleWord(true);
        log.setFont(UIManager.getFont("Label.font"));
        log.setMargin(new Insets(6, 8, 6, 8));
        JScrollPane logPane = new JScrollPane(log);
        logPane.setPreferredSize(new Dimension(100, 110));
        logPane.setMinimumSize(new Dimension(100, 60));

        JPanel panel = new JPanel(new BorderLayout(0, 6));
        panel.setBorder(BorderFactory.createEmptyBorder(6, 14, 12, 14));
        panel.add(top, BorderLayout.NORTH);
        panel.add(logPane, BorderLayout.CENTER);
        return panel;
    }

    private static JScrollPane scrollable(JComponent content) {
        JScrollPane pane = new JScrollPane(content, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        pane.setBorder(BorderFactory.createEmptyBorder());
        pane.getViewport().setOpaque(false);
        pane.setOpaque(false);
        return pane;
    }

    private void wireActions() {
        destinationType.addActionListener(e -> updateDestinationCard());
        advancedCheck.addActionListener(e -> setAdvancedVisible(advancedCheck.isSelected()));
        createAndSendButton.addActionListener(e -> createAndSendBackup());
        transferButton.addActionListener(e -> startTransfer());
        scheduleButton.addActionListener(e -> createSchedule());
        removeScheduleButton.addActionListener(e -> removeSchedule());
        DocumentListener readiness = new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { updateReadiness(); }
            @Override public void removeUpdate(DocumentEvent e) { updateReadiness(); }
            @Override public void changedUpdate(DocumentEvent e) { updateReadiness(); }
        };
        pgDumpField.getDocument().addDocumentListener(readiness);
        pgDatabaseField.getDocument().addDocumentListener(readiness);
        pgPortField.getDocument().addDocumentListener(readiness);
        databasePasswordField.getDocument().addDocumentListener(readiness);
    }

    // ------------------------------------------------------------------ Estado visual

    private void updateDestinationCard() {
        destinationCard.removeAll();
        destinationCard.add(isDrive() ? driveCard : networkCard, BorderLayout.CENTER);
        destinationCard.revalidate();
        destinationCard.repaint();
    }

    private void updateNetworkAccessLabel() {
        String text = networkUsername.isBlank()
                ? "Login atual do Windows (para usar outro usuário: menu Definições › Usuário e senha da rede)"
                : "Usuário “" + networkUsername + "”"
                  + (networkPassword.length == 0 ? " — senha ainda não informada nesta sessão (menu Definições)" : "")
                  + "  (alterar em Definições › Usuário e senha da rede)";
        networkAccessLabel.setText(text);
        networkAccessLabel.setForeground(networkUsername.isBlank() || networkPassword.length > 0 ? Ui.HINT : Ui.WARNING);
    }

    /** Diálogo do menu Definições para informar o usuário e a senha do compartilhamento de rede. */
    private void editNetworkCredentials() {
        JTextField userField = new JTextField(networkUsername, 24);
        JPasswordField passwordField = new JPasswordField(24);
        passwordField.setText(new String(networkPassword));

        Ui.Form form = new Ui.Form();
        form.full(new JLabel(Ui.html("Informe o usuário e a senha para acessar a pasta compartilhada (NAS ou servidor).\n"
                + "Deixe os dois campos vazios para usar o login atual do Windows.")), new Insets(0, 0, 8, 0));
        form.row("Usuário da rede:", userField);
        form.indented(Ui.hint("ex.: DOMINIO\\usuario ou usuario"));
        form.row("Senha da rede:", passwordField);
        form.full(Ui.hint("A pasta de destino precisa ser um caminho de rede completo, como \\\\servidor\\compartilhamento.\n"
                + "A senha fica apenas na memória enquanto o programa estiver aberto; ao salvar um agendamento,\n"
                + "ela é guardada protegida pelo Windows."), new Insets(8, 0, 0, 0));

        // O JOptionPane foca o botão OK; move o foco para o primeiro campo quando o diálogo aparece.
        userField.addAncestorListener(new javax.swing.event.AncestorListener() {
            @Override public void ancestorAdded(javax.swing.event.AncestorEvent e) {
                SwingUtilities.invokeLater(userField::requestFocusInWindow);
            }
            @Override public void ancestorRemoved(javax.swing.event.AncestorEvent e) {}
            @Override public void ancestorMoved(javax.swing.event.AncestorEvent e) {}
        });

        Object[] options = {"OK", "Limpar", "Cancelar"};
        while (true) {
            int choice = JOptionPane.showOptionDialog(this, form.panel, "Usuário e senha da rede",
                    JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, options[0]);
            if (choice == 1) {
                userField.setText("");
                passwordField.setText("");
                continue;
            }
            if (choice != 0) return;
            String user = userField.getText().trim();
            char[] password = passwordField.getPassword();
            if (user.isBlank() != (password.length == 0)) {
                Arrays.fill(password, '\0');
                JOptionPane.showMessageDialog(this, "Preencha o usuário e a senha, ou deixe os dois vazios para usar o login atual do Windows.",
                        "Confira os dados", JOptionPane.WARNING_MESSAGE);
                continue;
            }
            Arrays.fill(networkPassword, '\0');
            networkUsername = user;
            networkPassword = password;
            passwordField.setText("");
            updateNetworkAccessLabel();
            appendLog(user.isBlank() ? "Acesso à rede: login atual do Windows." : "Acesso à rede: usuário " + user + ".");
            return;
        }
    }

    private void setAdvancedVisible(boolean visible) {
        advancedPanel.setVisible(visible);
        advancedCheck.setSelected(visible);
        advancedPanel.revalidate();
    }

    private boolean isPgDumpValid() {
        try {
            String text = pgDumpField.getText().trim();
            return !text.isEmpty() && Files.isRegularFile(Path.of(text));
        } catch (InvalidPathException ex) {
            return false;
        }
    }

    private void updateReadiness() {
        if (!isPgDumpValid()) {
            setStatus(readinessLabel, Ui.WARNING, "Atenção: o programa pg_dump.exe do e-SUS não foi encontrado. Indique-o nas configurações abaixo.");
        } else if (databasePasswordField.getPassword().length == 0 && !EsusDatabaseConfig.hasConfiguredPassword()) {
            setStatus(readinessLabel, Ui.WARNING, "Atenção: a senha do banco não foi encontrada na instalação do e-SUS. Informe-a nas configurações abaixo.");
        } else {
            setStatus(readinessLabel, Ui.SUCCESS, "Tudo pronto: banco \u201C" + pgDatabaseField.getText().trim()
                    + "\u201D na porta " + pgPortField.getText().trim() + ".");
        }
    }

    private static void setStatus(JLabel label, Color color, String text) {
        label.setForeground(color);
        label.setText(Ui.html(text));
    }

    private void setBusy(boolean value, String status) {
        busy = value;
        busyLocked.forEach(c -> c.setEnabled(!value));
        progress.setIndeterminate(value);
        progress.setValue(0);
        progress.setString(status);
    }

    private void refreshScheduleStatus() {
        setStatus(scheduleStatusLabel, Ui.HINT, "Verificando…");
        new SwingWorker<Optional<String>, Void>() {
            @Override protected Optional<String> doInBackground() {
                return WindowsTaskScheduler.findDailyTaskTime();
            }

            @Override protected void done() {
                try {
                    Optional<String> time = get();
                    if (time.isEmpty()) {
                        setStatus(scheduleStatusLabel, Ui.HINT, "Nenhum backup automático agendado.");
                        removeScheduleButton.setToolTipText("Não há agendamento ativo");
                    } else {
                        setStatus(scheduleStatusLabel, Ui.SUCCESS, time.get().isEmpty()
                                ? "Ativo: backup automático diário."
                                : "Ativo: backup automático todos os dias às " + time.get() + ".");
                        removeScheduleButton.setToolTipText(null);
                    }
                } catch (Exception ex) {
                    setStatus(scheduleStatusLabel, Ui.HINT, "Não foi possível verificar o agendamento.");
                }
            }
        }.execute();
    }

    // ------------------------------------------------------------------ Ações

    private record Destination(boolean drive, Path networkPath, String networkUser, Path credentials, String driveFolder) {
        String describe() {
            return drive ? "Google Drive" : networkPath.toString();
        }
    }

    @FunctionalInterface
    private interface BackupTask {
        TransferResult run(Consumer<String> log) throws Exception;
    }

    private void createAndSendBackup() {
        char[] dbPassword = databasePasswordField.getPassword();
        char[] networkPassword = networkPassword();
        Path pgDump;
        Path outputDirectory;
        Destination destination;
        try {
            if (pgDumpField.getText().isBlank()) throw new IllegalArgumentException("Indique o programa pg_dump.exe da instalação do e-SUS nas configurações do banco de dados.");
            pgDump = path(pgDumpField.getText(), "pg_dump.exe");
            if (!Files.isRegularFile(pgDump)) throw new IllegalArgumentException("O programa pg_dump.exe não foi encontrado em:\n" + pgDump);
            if (dbPassword.length == 0) dbPassword = EsusDatabaseConfig.loadPassword();
            if (dbPassword.length == 0) throw new IllegalArgumentException("Não encontrei a senha do banco na instalação do e-SUS.\nInforme-a no campo \u201CSenha do PostgreSQL\u201D, nas configurações do banco de dados.");
            if (outputDirectoryField.getText().isBlank()) throw new IllegalArgumentException("Informe a pasta onde as cópias locais serão guardadas.");
            outputDirectory = path(outputDirectoryField.getText(), "pasta das cópias locais");
            destination = readDestination(networkPassword, null);
            saveBackupPreferences();
        } catch (Exception ex) {
            Arrays.fill(dbPassword, '\0');
            Arrays.fill(networkPassword, '\0');
            showInvalidInput(ex);
            if (!isPgDumpValid() || dbPassword.length == 0) setAdvancedVisible(true);
            return;
        }

        char[] selectedDbPassword = dbPassword;
        String port = pgPortField.getText().trim();
        String user = pgUserField.getText().trim();
        String database = pgDatabaseField.getText().trim();
        databasePasswordField.setText("");
        runTask("Gerando backup…", "Gerando backup do banco \u201C" + database + "\u201D e enviando para " + destination.describe() + "…",
                logger -> {
                    try {
                        Path backup = PostgresBackupService.createBackup(pgDump, port, user, database,
                                selectedDbPassword, outputDirectory, logger);
                        SwingUtilities.invokeLater(() -> progress.setString("Enviando…"));
                        return send(backup, destination, networkPassword, logger);
                    } finally {
                        Arrays.fill(networkPassword, '\0');
                        Arrays.fill(selectedDbPassword, '\0');
                    }
                }, "Backup do e-SUS gerado e enviado com sucesso.");
    }

    private void startTransfer() {
        char[] networkPassword = networkPassword();
        Path source;
        Destination destination;
        try {
            if (sourceField.getText().isBlank()) throw new IllegalArgumentException("Escolha o arquivo ou a pasta de backup que deseja enviar.");
            source = path(sourceField.getText(), "origem");
            if (!Files.exists(source)) throw new IllegalArgumentException("O arquivo ou a pasta escolhida não existe:\n" + source);
            if (!Files.isReadable(source)) throw new IllegalArgumentException("Sem permissão para ler a origem:\n" + source);
            destination = readDestination(networkPassword, source);
        } catch (Exception ex) {
            Arrays.fill(networkPassword, '\0');
            showInvalidInput(ex);
            return;
        }

        preferences.put("source", source.toString());
        preferences.put("destination", destinationField.getText().trim());
        preferences.put("driveFolder", driveFolderField.getText().trim());
        preferences.put("credentials", credentialsField.getText().trim());
        preferences.put("destinationType", (String) destinationType.getSelectedItem());
        runTask("Enviando…", "Enviando " + source.getFileName() + " para " + destination.describe() + "…",
                logger -> {
                    try {
                        return send(source, destination, networkPassword, logger);
                    } finally {
                        Arrays.fill(networkPassword, '\0');
                    }
                }, "Backup enviado com sucesso.");
    }

    private static TransferResult send(Path source, Destination destination, char[] networkPassword, Consumer<String> logger) throws Exception {
        if (destination.drive()) {
            return DriveTransfer.upload(source, destination.credentials(), destination.driveFolder(), logger);
        }
        if (!destination.networkUser().isBlank()) {
            logger.accept("Conectando à rede como " + destination.networkUser() + "…");
            WindowsNetworkAuth.connect(destination.networkPath().toString(), destination.networkUser(), networkPassword);
        }
        return NetworkTransfer.copy(source, destination.networkPath(), logger);
    }

    private void runTask(String busyStatus, String firstMessage, BackupTask task, String successMessage) {
        setBusy(true, busyStatus);
        log.setText("");
        appendLog(firstMessage);
        new SwingWorker<TransferResult, String>() {
            @Override protected TransferResult doInBackground() throws Exception {
                return task.run(this::publish);
            }

            @Override protected void process(List<String> messages) {
                messages.forEach(BackupWindow.this::appendLog);
            }

            @Override protected void done() {
                setBusy(false, "Pronto");
                try {
                    TransferResult result = get();
                    progress.setValue(100);
                    progress.setString("Concluído");
                    appendLog("Concluído: " + result.summary());
                    showSuccess(successMessage, result);
                } catch (Exception ex) {
                    progress.setString("Não concluído — veja os detalhes abaixo");
                    String message = friendlyMessage(ex.getCause() == null ? ex : ex.getCause());
                    appendLog("ERRO: " + message);
                    JOptionPane.showMessageDialog(BackupWindow.this, message
                                    + "\n\nOs detalhes estão no quadro \u201CAndamento\u201D. Corrija o problema e tente novamente.",
                            "Não foi possível concluir", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void createSchedule() {
        char[] dbPassword = databasePasswordField.getPassword();
        char[] networkPassword = networkPassword();
        try {
            LocalTime time = selectedScheduleTime();
            if (!isPgDumpValid()) {
                setAdvancedVisible(true);
                throw new IllegalArgumentException("Indique um pg_dump.exe válido na aba \u201CGerar backup agora\u201D, em configurações do banco de dados.");
            }
            if (dbPassword.length == 0) dbPassword = EsusDatabaseConfig.loadPassword();
            if (dbPassword.length == 0) throw new IllegalArgumentException("Não encontrei a senha do banco na instalação do e-SUS.\nInforme-a na aba \u201CGerar backup agora\u201D, em configurações do banco de dados.");
            Destination destination = readDestination(networkPassword, null);
            if (destination.drive() && !hasDriveAuthorization()) {
                throw new IllegalArgumentException("Antes de agendar para o Google Drive, faça um envio manual e conclua a autorização da conta Google no navegador.");
            }

            saveBackupPreferences();
            preferences.put("scheduleTime", time.format(HH_MM));
            WindowsSecretStore.save("postgres", dbPassword);
            if (!destination.networkUser().isBlank()) {
                WindowsSecretStore.save("smb", networkPassword);
            } else {
                WindowsSecretStore.delete("smb");
            }
            WindowsTaskScheduler.createDailyTask(time);
            preferences.flush();
            databasePasswordField.setText("");
            appendLog("Backup automático agendado para todos os dias às " + time.format(HH_MM) + ".");
            JOptionPane.showMessageDialog(this, "Pronto! O backup será feito automaticamente todos os dias às " + time.format(HH_MM) + ".\n\n"
                            + "Lembre-se: o computador precisa estar ligado e este usuário do Windows conectado.\n"
                            + "Para conferir as execuções, use o botão \u201CVer histórico\u201D.",
                    "Agendamento salvo", JOptionPane.INFORMATION_MESSAGE);
        } catch (IllegalArgumentException ex) {
            showInvalidInput(ex);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, friendlyMessage(ex), "Não foi possível agendar", JOptionPane.ERROR_MESSAGE);
        } finally {
            Arrays.fill(dbPassword, '\0');
            Arrays.fill(networkPassword, '\0');
            refreshScheduleStatus();
        }
    }

    private void removeSchedule() {
        int answer = JOptionPane.showConfirmDialog(this,
                "Deseja remover o backup automático diário?\nAs senhas guardadas para o agendamento também serão apagadas.",
                "Remover agendamento", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (answer != JOptionPane.YES_OPTION) return;
        try {
            boolean existed = WindowsTaskScheduler.findDailyTaskTime().isPresent();
            if (existed) WindowsTaskScheduler.deleteDailyTask();
            WindowsSecretStore.delete("postgres");
            WindowsSecretStore.delete("smb");
            appendLog(existed ? "Agendamento removido." : "Não havia agendamento ativo; senhas guardadas apagadas.");
            JOptionPane.showMessageDialog(this, existed ? "O backup automático foi removido." : "Não havia backup automático agendado.",
                    "Agendamento", JOptionPane.INFORMATION_MESSAGE);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, friendlyMessage(ex), "Não foi possível remover", JOptionPane.ERROR_MESSAGE);
        } finally {
            refreshScheduleStatus();
        }
    }

    // ------------------------------------------------------------------ Validação

    private boolean isDrive() {
        return DRIVE.equals(destinationType.getSelectedItem());
    }

    private String networkUser() {
        return networkUsername;
    }

    /** Cópia da senha de rede: cada operação apaga a sua cópia ao terminar, sem afetar a da sessão. */
    private char[] networkPassword() {
        return networkPassword.clone();
    }

    /** Falta de usuário/senha de rede: o aviso oferece abrir o menu Definições. */
    private static final class NetworkCredentialsMissing extends IllegalArgumentException {
        NetworkCredentialsMissing(String message) {
            super(message);
        }
    }

    /** Valida o destino escolhido; quando {@code source} é informado, impede copiar uma pasta para dentro dela mesma. */
    private Destination readDestination(char[] networkPassword, Path source) {
        if (isDrive()) {
            if (credentialsField.getText().isBlank()) {
                throw new IllegalArgumentException("Escolha o arquivo de credenciais do Google (JSON) no quadro \u201CPara onde enviar os backups\u201D.");
            }
            Path credentials = path(credentialsField.getText(), "credenciais do Google");
            if (!Files.isRegularFile(credentials)) throw new IllegalArgumentException("O arquivo de credenciais do Google não foi encontrado:\n" + credentials);
            return new Destination(true, null, "", credentials, driveFolderField.getText().trim());
        }

        String text = destinationField.getText().trim().replace('/', '\\');
        if (text.isEmpty()) throw new IllegalArgumentException("Informe a pasta de destino no quadro \u201CPara onde enviar os backups\u201D.");
        boolean unc = text.startsWith("\\\\");
        if (unc) {
            String[] parts = text.substring(2).split("\\\\");
            if (parts.length < 2 || parts[0].isBlank() || parts[1].isBlank()) {
                throw new IllegalArgumentException("Informe o compartilhamento de rede completo, por exemplo:\n\\\\172.16.200.14\\Backups\n\nSomente o endereço do servidor não identifica uma pasta.");
            }
        }
        String user = networkUser();
        if (!user.isBlank() && networkPassword.length == 0) {
            throw new NetworkCredentialsMissing("Informe a senha da rede do usuário “" + user + "” em\nDefinições › Usuário e senha da rede.");
        }
        if (!user.isBlank() && !unc) {
            throw new IllegalArgumentException("Com usuário e senha de rede, a pasta de destino precisa ser o caminho completo da rede, por exemplo:\n\\\\servidor\\compartilhamento\\pasta\n\nPara usar o login atual do Windows, deixe o usuário vazio em Definições › Usuário e senha da rede.");
        }
        Path destination = path(text, "pasta de destino");
        if (source != null && (source.equals(destination) || destination.startsWith(source))) {
            throw new IllegalArgumentException("A pasta de destino não pode ficar dentro da origem que está sendo enviada.");
        }
        return new Destination(false, destination, user, null, "");
    }

    private static Path path(String text, String description) {
        try {
            return Path.of(text.trim()).toAbsolutePath().normalize();
        } catch (InvalidPathException ex) {
            throw new IllegalArgumentException("O caminho informado para " + description + " é inválido:\n" + text.trim());
        }
    }

    private LocalTime selectedScheduleTime() {
        try {
            scheduleTimeSpinner.commitEdit();
        } catch (java.text.ParseException ex) {
            throw new IllegalArgumentException("Informe o horário no formato HH:mm, por exemplo 02:00.");
        }
        Date value = (Date) scheduleTimeSpinner.getValue();
        return value.toInstant().atZone(ZoneId.systemDefault()).toLocalTime().withSecond(0).withNano(0);
    }

    private static boolean hasDriveAuthorization() {
        Path tokenDirectory = Path.of(System.getProperty("user.home"), ".esus-backup-transfer", "tokens");
        try (var tokenFiles = Files.list(tokenDirectory)) {
            return tokenFiles.anyMatch(Files::isRegularFile);
        } catch (Exception ex) {
            return false;
        }
    }

    private void saveBackupPreferences() {
        preferences.put("pgDump", pgDumpField.getText().trim());
        preferences.put("pgPort", pgPortField.getText().trim());
        preferences.put("pgUser", pgUserField.getText().trim());
        preferences.put("pgDatabase", pgDatabaseField.getText().trim());
        preferences.put("backupOutput", outputDirectoryField.getText().trim());
        preferences.put("networkUsername", networkUser());
        preferences.put("destination", destinationField.getText().trim());
        preferences.put("driveFolder", driveFolderField.getText().trim());
        preferences.put("credentials", credentialsField.getText().trim());
        preferences.put("destinationType", (String) destinationType.getSelectedItem());
    }

    // ------------------------------------------------------------------ Diálogos e utilidades

    private void showInvalidInput(Exception ex) {
        if (ex instanceof NetworkCredentialsMissing) {
            Object[] options = {"Informar agora", "Cancelar"};
            int choice = JOptionPane.showOptionDialog(this, friendlyMessage(ex), "Confira os dados", JOptionPane.DEFAULT_OPTION,
                    JOptionPane.WARNING_MESSAGE, null, options, options[0]);
            if (choice == 0) editNetworkCredentials();
            return;
        }
        JOptionPane.showMessageDialog(this, friendlyMessage(ex), "Confira os dados", JOptionPane.WARNING_MESSAGE);
    }

    private static String friendlyMessage(Throwable error) {
        String message = error.getMessage();
        if (message == null || message.isBlank()) return "Erro inesperado (" + error.getClass().getSimpleName() + ").";
        return message;
    }

    private void showSuccess(String message, TransferResult result) {
        String location = result.location();
        boolean isUrl = location.startsWith("http://") || location.startsWith("https://");
        Object[] options = {isUrl ? "Abrir no navegador" : "Abrir pasta de destino", "Fechar"};
        String details = message + "\n\n" + result.fileCount() + " arquivo(s) enviado(s).\nLocal: " + location;
        int choice = JOptionPane.showOptionDialog(this, details, "Concluído", JOptionPane.DEFAULT_OPTION,
                JOptionPane.INFORMATION_MESSAGE, null, options, options[1]);
        if (choice != 0) return;
        if (isUrl) {
            try {
                Desktop.getDesktop().browse(URI.create(location));
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Não foi possível abrir o navegador.\nEndereço: " + location, "Aviso", JOptionPane.WARNING_MESSAGE);
            }
        } else {
            openFolder(location);
        }
    }

    private void openFolder(String folder) {
        try {
            File file = Path.of(folder).toFile();
            if (folder.isBlank() || !file.exists()) {
                JOptionPane.showMessageDialog(this, "A pasta ainda não existe:\n" + folder, "Pasta não encontrada", JOptionPane.INFORMATION_MESSAGE);
                return;
            }
            Desktop.getDesktop().open(file);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Não foi possível abrir a pasta:\n" + folder, "Aviso", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void openScheduleLog() {
        if (!Files.isRegularFile(SCHEDULE_LOG)) {
            JOptionPane.showMessageDialog(this, "Ainda não há execuções automáticas registradas.", "Histórico", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        try {
            Desktop.getDesktop().open(SCHEDULE_LOG.toFile());
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Não foi possível abrir o histórico:\n" + SCHEDULE_LOG, "Aviso", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void chooseInto(JTextField field, String title, boolean directories, FileNameExtensionFilter filter) {
        JFileChooser chooser = new JFileChooser(startDirectory(field.getText()));
        chooser.setDialogTitle(title);
        if (directories) {
            chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            chooser.setAcceptAllFileFilterUsed(false);
        }
        if (filter != null) chooser.setFileFilter(filter);
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            field.setText(chooser.getSelectedFile().getAbsolutePath());
        }
    }

    private void chooseSource() {
        JFileChooser chooser = new JFileChooser(startDirectory(sourceField.getText()));
        chooser.setDialogTitle("Selecione um arquivo ou pasta de backup");
        chooser.setFileSelectionMode(JFileChooser.FILES_AND_DIRECTORIES);
        chooser.setApproveButtonText("Selecionar");
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            setSource(chooser.getSelectedFile());
        }
    }

    private void setSource(File file) {
        sourceField.setText(file.getAbsolutePath());
        appendLog("Origem escolhida: " + file.getAbsolutePath());
    }

    private static File startDirectory(String current) {
        try {
            if (!current.isBlank()) {
                File file = new File(current.trim());
                File dir = file.isDirectory() ? file : file.getParentFile();
                if (dir != null && dir.isDirectory()) return dir;
            }
        } catch (Exception ignored) {
            // Usa a pasta padrão.
        }
        return FileSystemView.getFileSystemView().getDefaultDirectory();
    }

    private void exitApplication() {
        if (busy) {
            int answer = JOptionPane.showConfirmDialog(this,
                    "Um backup ainda está em andamento.\nSe fechar agora, ele será interrompido e ficará incompleto.\n\nDeseja fechar mesmo assim?",
                    "Backup em andamento", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (answer != JOptionPane.YES_OPTION) return;
        }
        Arrays.fill(networkPassword, '\0');
        dispose();
        System.exit(0);
    }

    // ------------------------------------------------------------------ Créditos e doações

    /** Rodapé fixo: autoria à esquerda e chave PIX para doações à direita. */
    private JComponent createCreditsBar() {
        JPanel bar = new JPanel(new BorderLayout(10, 0));
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UIManager.getColor("Separator.foreground") == null
                        ? Color.LIGHT_GRAY : UIManager.getColor("Separator.foreground")),
                BorderFactory.createEmptyBorder(4, 12, 4, 12)));
        JLabel author = new JLabel("Desenvolvido por " + Credits.AUTHOR);
        author.setForeground(Ui.HINT);
        bar.add(author, BorderLayout.WEST);

        if (Credits.hasPixKey()) {
            JLabel pix = new JLabel("Apoie o projeto — PIX: " + Credits.PIX_KEY);
            pix.setForeground(Ui.HINT);
            JButton copy = new JButton("Copiar chave PIX");
            copy.setMargin(new Insets(1, 8, 1, 8));
            copy.addActionListener(e -> copyPixKey());
            bar.add(Ui.left(pix, copy), BorderLayout.EAST);
        }
        return bar;
    }

    private void copyPixKey() {
        java.awt.Toolkit.getDefaultToolkit().getSystemClipboard()
                .setContents(new java.awt.datatransfer.StringSelection(Credits.PIX_KEY), null);
        appendLog("Chave PIX copiada para a área de transferência. Obrigado pelo apoio!");
    }

    private void showAbout() {
        Ui.Form form = new Ui.Form();
        form.full(Ui.bold("e-SUS Backup " + Credits.VERSION));
        form.full(new JLabel(Ui.html("Gera backups do banco de dados do e-SUS e envia\npara uma pasta de rede, NAS ou Google Drive.")),
                new Insets(2, 0, 10, 0));
        form.full(new JLabel("Desenvolvido por " + Credits.AUTHOR));
        java.awt.Image logo = AppIcon.sized(64);
        javax.swing.Icon aboutIcon = logo == null ? UIManager.getIcon("OptionPane.informationIcon") : new javax.swing.ImageIcon(logo);
        if (Credits.hasPixKey()) {
            JTextField key = new JTextField(Credits.PIX_KEY);
            key.setEditable(false);
            key.setColumns(Math.min(Math.max(Credits.PIX_KEY.length(), 20), 40));
            form.full(new JLabel("Gostou? Apoie o projeto com uma doação via PIX:"), new Insets(10, 0, 3, 0));
            form.full(Ui.left(key));
            Object[] options = {"Copiar chave PIX", "Fechar"};
            int choice = JOptionPane.showOptionDialog(this, form.panel, "Sobre", JOptionPane.DEFAULT_OPTION,
                    JOptionPane.INFORMATION_MESSAGE, aboutIcon, options, options[1]);
            if (choice == 0) copyPixKey();
        } else {
            JOptionPane.showMessageDialog(this, form.panel, "Sobre", JOptionPane.INFORMATION_MESSAGE, aboutIcon);
        }
    }

    private void appendLog(String message) {
        log.append("[" + LocalTime.now().format(LOG_TIME) + "]  " + message + System.lineSeparator());
        log.setCaretPosition(log.getDocument().getLength());
    }

    static String backupFolderName(Path source) {
        String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS"));
        String name = source.getFileName() == null ? "backup" : source.getFileName().toString();
        return "eSUS-" + name.replaceAll("[^A-Za-z0-9._-]", "_") + "-" + stamp;
    }

    /** Aceita arquivos arrastados do Explorer; demais operações (copiar/colar texto) seguem o comportamento original. */
    private static final class FileDropHandler extends TransferHandler {
        private final TransferHandler delegate;
        private final Consumer<File> onDrop;

        FileDropHandler(TransferHandler delegate, Consumer<File> onDrop) {
            this.delegate = delegate;
            this.onDrop = onDrop;
        }

        @Override public boolean canImport(TransferSupport support) {
            return support.isDataFlavorSupported(DataFlavor.javaFileListFlavor)
                    || (delegate != null && delegate.canImport(support));
        }

        @Override public boolean importData(TransferSupport support) {
            if (support.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                try {
                    List<?> files = (List<?>) support.getTransferable().getTransferData(DataFlavor.javaFileListFlavor);
                    if (!files.isEmpty() && files.get(0) instanceof File file) {
                        onDrop.accept(file);
                        return true;
                    }
                } catch (Exception ignored) {
                    return false;
                }
                return false;
            }
            return delegate != null && delegate.importData(support);
        }

        @Override public int getSourceActions(JComponent c) {
            return delegate == null ? NONE : delegate.getSourceActions(c);
        }

        @Override public void exportAsDrag(JComponent comp, InputEvent e, int action) {
            if (delegate != null) delegate.exportAsDrag(comp, e, action);
        }

        @Override public void exportToClipboard(JComponent comp, Clipboard clip, int action) {
            if (delegate != null) delegate.exportToClipboard(comp, clip, action);
        }
    }
}
