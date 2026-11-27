package br.com.ingressos.util;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.qrcode.QRCodeWriter;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Map;

public final class QrCodeDemo {
    private QrCodeDemo() { }

    /** O conteúdo informa explicitamente que não é um QR de cobrança. */
    public static byte[] png(String conteudo) throws IOException {
        if (!conteudo.startsWith("DEMONSTRACAO_SEM_VALOR_FINANCEIRO|PEDIDO=")) {
            throw new IllegalArgumentException("Conteúdo demonstrativo inválido.");
        }
        try {
            var matriz = new QRCodeWriter().encode(conteudo, BarcodeFormat.QR_CODE, 320, 320,
                    Map.of(EncodeHintType.CHARACTER_SET, "UTF-8", EncodeHintType.MARGIN, 2));
            var imagem = new BufferedImage(320, 320, BufferedImage.TYPE_INT_RGB);
            for (int y = 0; y < 320; y++) {
                for (int x = 0; x < 320; x++) imagem.setRGB(x, y, matriz.get(x, y) ? 0x000000 : 0xffffff);
            }
            var output = new ByteArrayOutputStream();
            ImageIO.write(imagem, "png", output);
            return output.toByteArray();
        } catch (WriterException exception) {
            throw new IOException("Não foi possível gerar o QR demonstrativo.", exception);
        }
    }
}
