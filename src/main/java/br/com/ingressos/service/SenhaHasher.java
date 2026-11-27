package br.com.ingressos.service;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/** Hash de senha PBKDF2 com sal aleatório; não persiste nem compara senha em texto puro. */
public final class SenhaHasher {
    private static final String ALGORITMO = "PBKDF2WithHmacSHA256";
    private static final int ITERACOES = 310_000;
    private static final int TAMANHO_SAL = 16;
    private static final int TAMANHO_HASH = 256;
    private static final SecureRandom ALEATORIO = new SecureRandom();
    private static final String HASH_DUMMY = criarHash("senha-dummy-invalida".toCharArray());

    private SenhaHasher() { }

    public static String gerar(String senha) {
        byte[] sal = new byte[TAMANHO_SAL];
        ALEATORIO.nextBytes(sal);
        byte[] hash = derivar(senha.toCharArray(), sal, ITERACOES);
        return "$pbkdf2-sha256$" + ITERACOES + "$"
                + Base64.getUrlEncoder().withoutPadding().encodeToString(sal) + "$"
                + Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
    }

    /** Mesmo faz o trabalho de derivação quando o e-mail não existe, reduzindo diferença de tempo. */
    public static boolean verificar(String senha, String hashArmazenado) {
        String hash = hashArmazenado == null ? HASH_DUMMY : hashArmazenado;
        try {
            String[] partes = hash.split("\\$", -1);
            if (partes.length != 5 || !partes[1].equals("pbkdf2-sha256")) {
                derivar(senha.toCharArray(), new byte[TAMANHO_SAL], ITERACOES);
                return false;
            }
            int iteracoes = Integer.parseInt(partes[2]);
            if (iteracoes < 100_000 || iteracoes > 2_000_000) {
                derivar(senha.toCharArray(), new byte[TAMANHO_SAL], ITERACOES);
                return false;
            }
            byte[] sal = Base64.getUrlDecoder().decode(partes[3]);
            byte[] esperado = Base64.getUrlDecoder().decode(partes[4]);
            byte[] recebido = derivar(senha.toCharArray(), sal, iteracoes);
            return hashArmazenado != null && MessageDigest.isEqual(esperado, recebido);
        } catch (IllegalArgumentException exception) {
            derivar(senha.toCharArray(), new byte[TAMANHO_SAL], ITERACOES);
            return false;
        }
    }

    private static String criarHash(char[] senha) {
        byte[] sal = new byte[TAMANHO_SAL];
        ALEATORIO.nextBytes(sal);
        return "$pbkdf2-sha256$" + ITERACOES + "$"
                + Base64.getUrlEncoder().withoutPadding().encodeToString(sal) + "$"
                + Base64.getUrlEncoder().withoutPadding().encodeToString(derivar(senha, sal, ITERACOES));
    }

    private static byte[] derivar(char[] senha, byte[] sal, int iteracoes) {
        PBEKeySpec especificacao = new PBEKeySpec(senha, sal, iteracoes, TAMANHO_HASH);
        try {
            return SecretKeyFactory.getInstance(ALGORITMO).generateSecret(especificacao).getEncoded();
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("O algoritmo de proteção de senha não está disponível.", exception);
        } finally {
            especificacao.clearPassword();
            java.util.Arrays.fill(senha, '\0');
        }
    }
}
