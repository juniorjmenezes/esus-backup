package br.gov.esus.backup;

/** Autoria e dados para doação exibidos no rodapé e na janela "Sobre". */
final class Credits {
    static final String VERSION = "1.0.1";
    static final String AUTHOR = "Júnior Menezes";
    /** Chave PIX para doações. Enquanto estiver vazia, a área de doação não é exibida. */
    static final String PIX_KEY = "juniorjmenezes@gmail.com";

    private Credits() {}

    static boolean hasPixKey() {
        return !PIX_KEY.isBlank();
    }
}
