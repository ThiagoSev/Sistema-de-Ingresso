package br.com.ingressos.util;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;

import static org.junit.jupiter.api.Assertions.*;

class QrCodeDemoTest {
    @Test
    void qrGeradoPodeSerDecodificadoEInformaQueEDemonstrativo() throws Exception {
        String conteudo = "DEMONSTRACAO_SEM_VALOR_FINANCEIRO|PEDIDO=123";
        byte[] png = QrCodeDemo.png(conteudo);
        var image = ImageIO.read(new ByteArrayInputStream(png));
        int[] pixels = image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
        var bitmap = new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(image.getWidth(), image.getHeight(), pixels)));
        assertEquals(conteudo, new MultiFormatReader().decode(bitmap).getText());
    }
}
