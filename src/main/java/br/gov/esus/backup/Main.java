package br.gov.esus.backup;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

public final class Main {
    private Main() {}

    public static void main(String[] args) {
        if (args.length == 1 && "--scheduled".equals(args[0])) {
            System.exit(ScheduledBackupRunner.run());
        }
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
                // Mantém o tema padrão caso o tema nativo não esteja disponível.
            }
            fixMenuIconGutter();
            new BackupWindow().setVisible(true);
        });
    }

    /**
     * No tema Windows do Java 17, itens de menu comuns reservam uma coluna vazia para a marca de seleção
     * e desenham o ícone depois dela, deixando um recuo grande à esquerda. Um "check icon" de largura zero
     * remove essa coluna (mantendo a altura original das linhas); menus com caixa de seleção
     * (JCheckBoxMenuItem) não são afetados.
     */
    static void fixMenuIconGutter() {
        if (!UIManager.getLookAndFeel().getClass().getName().contains("windows")) return;
        javax.swing.Icon original = UIManager.getIcon("MenuItem.checkIcon");
        int rowHeight = original == null ? 16 : original.getIconHeight();
        UIManager.put("MenuItem.checkIcon", new javax.swing.Icon() {
            @Override public void paintIcon(java.awt.Component c, java.awt.Graphics g, int x, int y) {}
            @Override public int getIconWidth() { return 0; }
            @Override public int getIconHeight() { return rowHeight; }
        });
        UIManager.put("MenuItem.minimumTextOffset", 0);
        UIManager.put("MenuItem.afterCheckIconGap", 6);
    }
}
