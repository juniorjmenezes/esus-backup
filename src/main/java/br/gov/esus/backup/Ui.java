package br.gov.esus.backup;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Scrollable;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.Rectangle;

/** Utilitários de layout com componentes Swing padrão. */
final class Ui {
    static final Color HINT = new Color(92, 102, 112);
    static final Color SUCCESS = new Color(25, 125, 60);
    static final Color WARNING = new Color(175, 90, 0);

    private Ui() {}

    /** Texto auxiliar em cinza; "\n" vira quebra de linha. */
    static JLabel hint(String text) {
        JLabel label = new JLabel(html(text));
        label.setForeground(HINT);
        return label;
    }

    static JLabel bold(String text) {
        JLabel label = new JLabel(text);
        label.setFont(label.getFont().deriveFont(Font.BOLD));
        return label;
    }

    static String html(String text) {
        String escaped = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>");
        return "<html>" + escaped + "</html>";
    }

    /** Alinha componentes à esquerda sem esticá-los (campos curtos e grupos de botões). */
    static JPanel left(JComponent... components) {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        panel.setOpaque(false);
        for (int i = 0; i < components.length; i++) {
            if (i > 0) panel.add(Box.createHorizontalStrut(8));
            panel.add(components[i]);
        }
        return panel;
    }

    static JPanel section(String title, JComponent content) {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createTitledBorder(title),
                BorderFactory.createEmptyBorder(2, 8, 6, 8)));
        panel.add(content, BorderLayout.CENTER);
        return panel;
    }

    /** Painel que acompanha a largura da área de rolagem, evitando barra horizontal. */
    static final class WidthTrackingPanel extends JPanel implements Scrollable {
        WidthTrackingPanel(LayoutManager layout) {
            super(layout);
        }

        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 16; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return Math.max(r.height - 32, 16); }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() {
            return getParent() != null && getParent().getHeight() > getPreferredSize().height;
        }
    }

    /** Monta formulários em grade: rótulo | campo | botões, com rótulos de largura uniforme. */
    static final class Form {
        static final int LABEL_WIDTH = 190;
        final JPanel panel;
        private int row;

        Form() {
            this(new JPanel(new GridBagLayout()));
        }

        Form(JPanel panel) {
            this.panel = panel;
            panel.setOpaque(false);
        }

        Form row(String label, JComponent field, JComponent... trailing) {
            JLabel caption = new JLabel(label);
            caption.setLabelFor(field);
            Dimension size = caption.getPreferredSize();
            caption.setPreferredSize(new Dimension(Math.max(LABEL_WIDTH, size.width), size.height));
            GridBagConstraints c = base();
            c.gridx = 0; c.weightx = 0;
            panel.add(caption, c);
            c = base();
            c.gridx = 1; c.weightx = 1;
            c.gridwidth = trailing.length == 0 ? GridBagConstraints.REMAINDER : 1;
            panel.add(field, c);
            for (int i = 0; i < trailing.length; i++) {
                c = base();
                c.gridx = 2 + i; c.weightx = 0;
                c.insets = new Insets(3, 6, 3, 0);
                panel.add(trailing[i], c);
            }
            row++;
            return this;
        }

        /** Componente alinhado com a coluna dos campos. */
        Form indented(JComponent component) {
            GridBagConstraints c = base();
            c.gridx = 1; c.gridwidth = GridBagConstraints.REMAINDER; c.weightx = 1;
            c.insets = new Insets(0, 0, 4, 0);
            panel.add(component, c);
            row++;
            return this;
        }

        Form full(JComponent component) {
            return full(component, new Insets(3, 0, 3, 0));
        }

        Form full(JComponent component, Insets insets) {
            GridBagConstraints c = base();
            c.gridx = 0; c.gridwidth = GridBagConstraints.REMAINDER; c.weightx = 1;
            c.insets = insets;
            panel.add(component, c);
            row++;
            return this;
        }

        Form gap(int height) {
            return full((JComponent) Box.createVerticalStrut(height), new Insets(0, 0, 0, 0));
        }

        /** Empurra o conteúdo para o topo. */
        Form fillRemaining() {
            GridBagConstraints c = base();
            c.gridx = 0; c.gridwidth = GridBagConstraints.REMAINDER; c.weightx = 1; c.weighty = 1;
            c.fill = GridBagConstraints.BOTH;
            JPanel filler = new JPanel();
            filler.setOpaque(false);
            panel.add(filler, c);
            row++;
            return this;
        }

        private GridBagConstraints base() {
            GridBagConstraints c = new GridBagConstraints();
            c.gridy = row;
            c.anchor = GridBagConstraints.WEST;
            c.fill = GridBagConstraints.HORIZONTAL;
            c.insets = new Insets(3, 0, 3, 0);
            return c;
        }
    }
}
