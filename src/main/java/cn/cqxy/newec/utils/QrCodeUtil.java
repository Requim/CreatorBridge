package cn.cqxy.newec.utils;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.client.j2se.MatrixToImageConfig;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

public class QrCodeUtil {

    /**
     * 生成二维码 BufferedImage
     *
     * @param content  二维码内容（如 URL、文本）
     * @param width    宽度（像素）
     * @param height   高度（像素）
     * @return BufferedImage
     */
    public static BufferedImage createQrCode(String content, int width, int height) throws Exception {
        Map<EncodeHintType, Object> hints = new HashMap<>();
        hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
        hints.put(EncodeHintType.ERROR_CORRECTION, com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.M); // 容错率 L/M/Q/H
        hints.put(EncodeHintType.MARGIN, 1); // 白边大小

        BitMatrix bitMatrix = new MultiFormatWriter().encode(content, BarcodeFormat.QR_CODE, width, height, hints);

        // 转为 BufferedImage（黑白）
        return MatrixToImageWriter.toBufferedImage(bitMatrix);
    }

    public static String createQrCodeBase64(String content, int width, int height) throws Exception {
        BufferedImage image = createQrCode(content, width, height);
        // 转为 Base64
        try (ByteArrayOutputStream os = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", os); // 支持 png / jpg 等
            String base64 = Base64.getEncoder().encodeToString(os.toByteArray());
            return "data:image/png;base64," + base64;
        }
    }



    /**
     * 生成带自定义颜色的二维码（例如黑底白码）
     */
    public static BufferedImage createQrCodeWithColor(String content, int width, int height, int onColor, int offColor) throws Exception {
        Map<EncodeHintType, Object> hints = new HashMap<>();
        hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
        hints.put(EncodeHintType.ERROR_CORRECTION, com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.M);
        hints.put(EncodeHintType.MARGIN, 1);

        BitMatrix bitMatrix = new MultiFormatWriter().encode(content, BarcodeFormat.QR_CODE, width, height, hints);
        MatrixToImageConfig config = new MatrixToImageConfig(onColor, offColor); // on=前景色, off=背景色
        return MatrixToImageWriter.toBufferedImage(bitMatrix, config);
    }

    /**
     * 保存二维码到文件
     */
    public static void saveQrCodeToFile(String content, int width, int height, String format, String filePath) throws Exception {
        BufferedImage image = createQrCode(content, width, height);
        File outputFile = new File(filePath);
        ImageIO.write(image, format, outputFile);
    }
}