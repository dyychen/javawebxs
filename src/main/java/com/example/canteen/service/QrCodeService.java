package com.example.canteen.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Base64;

/**
 * 动态取餐码二维码：内容 = 取餐码 | 过期时间戳 | 随机串 | 签名。
 * 每次生成使用新的随机串，二维码随之变化，防止截图转发；
 * 服务端校验签名和有效期，过期二维码无法通过核验。
 */
@Service
public class QrCodeService {

    private static final String PREFIX = "CANTEEN|";
    private static final ZoneId ZONE = ZoneId.systemDefault();

    private final String secret;

    public QrCodeService(@Value("${canteen.qr.secret:course-design-canteen-2026}") String secret) {
        this.secret = secret;
    }

    /** 生成动态 token */
    public String createToken(String pickupCode, LocalDateTime expireAt, String nonce) {
        long epoch = expireAt.atZone(ZONE).toEpochSecond();
        String raw = pickupCode + "|" + epoch + "|" + nonce;
        return PREFIX + raw + "|" + sign(raw);
    }

    /** 校验并解析 token，返回其中的取餐码 */
    public String parsePickupCode(String token) {
        if (token == null || !token.startsWith(PREFIX)) {
            throw new IllegalArgumentException("二维码无效");
        }
        String body = token.substring(PREFIX.length());
        String[] parts = body.split("\\|", -1);
        if (parts.length != 4) {
            throw new IllegalArgumentException("二维码格式不正确");
        }
        String raw = parts[0] + "|" + parts[1] + "|" + parts[2];
        if (!sign(raw).equals(parts[3])) {
            throw new IllegalArgumentException("二维码校验失败");
        }
        long epoch;
        try {
            epoch = Long.parseLong(parts[1]);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("二维码格式不正确");
        }
        if (epoch < LocalDateTime.now(ZONE).toEpochSecond(ZONE.getRules().getOffset(LocalDateTime.now()))) {
            throw new IllegalArgumentException("取餐码已过期");
        }
        return parts[0];
    }

    /** 生成二维码 PNG 的 Base64 字符串 */
    public String qrBase64(String content) {
        return Base64.getEncoder().encodeToString(pngBytes(content));
    }

    /** 生成二维码 PNG 字节 */
    public byte[] pngBytes(String content) {
        try {
            QRCodeWriter writer = new QRCodeWriter();
            BitMatrix matrix = writer.encode(content, BarcodeFormat.QR_CODE, 320, 320);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("生成二维码失败", e);
        }
    }

    private String sign(String raw) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] bytes = mac.doFinal((PREFIX + raw).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 6; i++) {
                sb.append(String.format("%02x", bytes[i]));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("二维码签名失败", e);
        }
    }
}
