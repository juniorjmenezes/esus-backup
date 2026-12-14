package br.gov.esus.backup;

import javax.imageio.ImageIO;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Ícone da aplicação, lido de backup-postgres.ico (copiado da raiz do projeto para dentro do JAR pelo Maven).
 * O Java não lê .ico nativamente; aqui são decodificadas as imagens PNG e BMP de 32/24 bits do arquivo.
 */
final class AppIcon {
    private static final String RESOURCE = "backup-postgres.ico";
    private static List<BufferedImage> images;

    private AppIcon() {}

    /** Todas as resoluções disponíveis (o Windows escolhe a melhor para a barra de título e de tarefas). */
    static synchronized List<BufferedImage> images() {
        if (images == null) {
            List<BufferedImage> loaded;
            try (InputStream in = AppIcon.class.getResourceAsStream(RESOURCE)) {
                loaded = in == null ? List.of() : read(in.readAllBytes());
            } catch (Exception ex) {
                loaded = List.of();
            }
            images = Collections.unmodifiableList(loaded);
        }
        return images;
    }

    /** A imagem mais próxima do tamanho pedido, redimensionada se necessário; null se o ícone não existir. */
    static Image sized(int size) {
        BufferedImage best = images().stream()
                .filter(i -> i.getWidth() >= size)
                .min(Comparator.comparingInt(BufferedImage::getWidth))
                .orElse(images().stream().max(Comparator.comparingInt(BufferedImage::getWidth)).orElse(null));
        if (best == null || best.getWidth() == size) return best;
        return best.getScaledInstance(size, size, Image.SCALE_SMOOTH);
    }

    static List<BufferedImage> read(byte[] data) throws IOException {
        ByteBuffer buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        if (buf.getShort(0) != 0 || buf.getShort(2) != 1) throw new IOException("Arquivo .ico inválido.");
        int count = Short.toUnsignedInt(buf.getShort(4));
        List<BufferedImage> result = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int entry = 6 + 16 * i;
            int size = buf.getInt(entry + 8);
            int offset = buf.getInt(entry + 12);
            if (offset < 0 || size <= 0 || offset + size > data.length) continue;
            try {
                BufferedImage image = isPng(data, offset)
                        ? ImageIO.read(new ByteArrayInputStream(data, offset, size))
                        : readDib(buf, offset);
                if (image != null) result.add(image);
            } catch (Exception ignored) {
                // Ignora apenas a resolução que não pôde ser lida.
            }
        }
        result.sort(Comparator.comparingInt(BufferedImage::getWidth));
        return result;
    }

    private static boolean isPng(byte[] data, int offset) {
        return data.length > offset + 4 && (data[offset] & 0xFF) == 0x89 && data[offset + 1] == 'P'
                && data[offset + 2] == 'N' && data[offset + 3] == 'G';
    }

    /** BITMAPINFOHEADER + pixels de baixo para cima + máscara AND de 1 bit. */
    private static BufferedImage readDib(ByteBuffer buf, int offset) throws IOException {
        int headerSize = buf.getInt(offset);
        int width = buf.getInt(offset + 4);
        int height = buf.getInt(offset + 8) / 2; // altura inclui a máscara
        int bpp = Short.toUnsignedInt(buf.getShort(offset + 14));
        if (width <= 0 || height <= 0 || (bpp != 32 && bpp != 24)) throw new IOException("Formato de ícone não suportado: " + bpp + " bits");

        int pixels = offset + headerSize;
        int rowBytes = ((width * bpp + 31) / 32) * 4;
        int maskStart = pixels + rowBytes * height;
        int maskRowBytes = ((width + 31) / 32) * 4;
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        boolean anyAlpha = false;
        for (int y = 0; y < height; y++) {
            int row = pixels + (height - 1 - y) * rowBytes;
            for (int x = 0; x < width; x++) {
                int p = row + x * (bpp / 8);
                int b = buf.get(p) & 0xFF, g = buf.get(p + 1) & 0xFF, r = buf.get(p + 2) & 0xFF;
                int a = bpp == 32 ? buf.get(p + 3) & 0xFF : 255;
                if (bpp == 32 && a != 0) anyAlpha = true;
                image.setRGB(x, y, (a << 24) | (r << 16) | (g << 8) | b);
            }
        }
        // Sem canal alfa útil: a transparência vem da máscara AND.
        if (!anyAlpha || bpp == 24) {
            for (int y = 0; y < height; y++) {
                int row = maskStart + (height - 1 - y) * maskRowBytes;
                for (int x = 0; x < width; x++) {
                    int idx = row + x / 8;
                    boolean transparent = idx < buf.limit() && ((buf.get(idx) >> (7 - x % 8)) & 1) == 1;
                    int rgb = image.getRGB(x, y) & 0x00FFFFFF;
                    image.setRGB(x, y, (transparent ? 0 : 0xFF000000) | rgb);
                }
            }
        }
        return image;
    }
}
