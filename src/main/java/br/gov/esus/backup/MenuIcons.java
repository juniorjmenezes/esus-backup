package br.gov.esus.backup;

import javax.swing.Icon;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.function.Consumer;

/** Ícones 16x16 desenhados em vetor para os itens de menu (nítidos em qualquer escala de tela). */
final class MenuIcons {
    private static final Color BLUE = new Color(30, 110, 190);
    private static final Color DARK = new Color(70, 80, 90);
    private static final Color FOLDER = new Color(232, 176, 60);
    private static final Color FOLDER_EDGE = new Color(176, 122, 20);
    private static final Color RED = new Color(196, 60, 50);
    private static final Color KEY = new Color(200, 150, 30);

    private MenuIcons() {}

    static Icon folder() {
        return icon(g -> {
            Path2D back = new Path2D.Double();
            back.moveTo(1.5, 3.5); back.lineTo(6, 3.5); back.lineTo(7.5, 5); back.lineTo(14.5, 5);
            back.lineTo(14.5, 13.5); back.lineTo(1.5, 13.5); back.closePath();
            g.setColor(FOLDER);
            g.fill(back);
            g.setColor(FOLDER_EDGE);
            g.draw(back);
            g.setColor(new Color(250, 210, 110));
            g.fill(new RoundRectangle2D.Double(2, 7, 12, 6, 1, 1));
        });
    }

    static Icon history() {
        return icon(g -> {
            g.setColor(Color.WHITE);
            g.fill(new Ellipse2D.Double(1.5, 1.5, 13, 13));
            g.setColor(BLUE);
            g.setStroke(new BasicStroke(1.3f));
            g.draw(new Ellipse2D.Double(1.5, 1.5, 13, 13));
            g.setColor(DARK);
            g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D hands = new Path2D.Double();
            hands.moveTo(8, 4.5); hands.lineTo(8, 8); hands.lineTo(10.8, 9.8);
            g.draw(hands);
        });
    }

    static Icon clear() {
        return icon(g -> {
            // Folha com linhas e um "x" vermelho.
            g.setColor(Color.WHITE);
            g.fill(new RoundRectangle2D.Double(2.5, 1.5, 9, 12, 1.5, 1.5));
            g.setColor(DARK);
            g.draw(new RoundRectangle2D.Double(2.5, 1.5, 9, 12, 1.5, 1.5));
            g.setColor(new Color(150, 160, 170));
            for (int y = 4; y <= 10; y += 2) g.drawLine(4, y, 10, y);
            g.setColor(RED);
            g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawLine(9, 9, 14, 14);
            g.drawLine(14, 9, 9, 14);
        });
    }

    static Icon exit() {
        return icon(g -> {
            // Porta com seta saindo.
            g.setColor(new Color(150, 110, 70));
            g.fill(new RoundRectangle2D.Double(2, 1.5, 7, 13, 1, 1));
            g.setColor(new Color(110, 75, 40));
            g.draw(new RoundRectangle2D.Double(2, 1.5, 7, 13, 1, 1));
            g.setColor(Color.WHITE);
            g.fill(new Ellipse2D.Double(6.6, 7.5, 1.4, 1.4));
            g.setColor(RED);
            g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawLine(8, 8, 14, 8);
            Path2D head = new Path2D.Double();
            head.moveTo(11.5, 5.5); head.lineTo(14, 8); head.lineTo(11.5, 10.5);
            g.draw(head);
        });
    }

    static Icon networkKey() {
        return icon(g -> {
            // Chave dourada.
            g.setColor(KEY);
            g.fill(new Ellipse2D.Double(1.5, 3.5, 7, 7));
            g.setStroke(new BasicStroke(2f, BasicStroke.CAP_SQUARE, BasicStroke.JOIN_MITER));
            g.drawLine(7, 7, 14, 7);
            g.drawLine(12, 7, 12, 10);
            g.drawLine(14, 7, 14, 9);
            g.setColor(Color.WHITE);
            g.fill(new Ellipse2D.Double(3.5, 5.5, 3, 3));
            g.setColor(new Color(150, 105, 10));
            g.setStroke(new BasicStroke(0.8f));
            g.draw(new Ellipse2D.Double(1.5, 3.5, 7, 7));
        });
    }

    static Icon info() {
        return icon(g -> {
            g.setColor(BLUE);
            g.fill(new Ellipse2D.Double(1, 1, 14, 14));
            g.setColor(Color.WHITE);
            g.fill(new Ellipse2D.Double(7, 3.5, 2, 2));
            g.fill(new RoundRectangle2D.Double(7, 6.5, 2, 6, 1, 1));
        });
    }

    private static Icon icon(Consumer<Graphics2D> painter) {
        return new Icon() {
            @Override public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                g2.translate(x, y);
                if (c != null && !c.isEnabled()) {
                    g2.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, 0.4f));
                }
                painter.accept(g2);
                g2.dispose();
            }

            @Override public int getIconWidth() { return 16; }
            @Override public int getIconHeight() { return 16; }
        };
    }
}
