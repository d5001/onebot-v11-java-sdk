package cn.mcdcs.onebot.server;

import java.nio.charset.Charset;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * HTTP POST 上报的 HMAC-SHA1 签名校验。
 *
 * <p>协议 {@code communication/http-post.md}：以 {@code secret} 为密钥、
 * HTTP 正文为消息计算 HMAC-SHA1，放在请求头
 * {@code X-Signature: sha1=<hex>} 中。</p>
 */
public final class SignatureVerifier {

    private static final Charset UTF_8 = Charset.forName("UTF-8");
    private static final char[] HEX = "0123456789abcdef".toCharArray();
    private static final String PREFIX = "sha1=";

    private SignatureVerifier() {
    }

    /** 计算签名，返回 {@code sha1=<hex>} 形式。 */
    public static String sign(String secret, byte[] body) {
        if (secret == null) {
            throw new IllegalArgumentException("secret 不能为空");
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(secret.getBytes(UTF_8), "HmacSHA1"));
            byte[] digest = mac.doFinal(body == null ? new byte[0] : body);
            return PREFIX + toHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("当前 JVM 不支持 HmacSHA1", e);
        } catch (InvalidKeyException e) {
            throw new IllegalArgumentException("secret 无效", e);
        }
    }

    /** 计算签名，返回纯 hex（不含前缀）。 */
    public static String signToHex(String secret, byte[] body) {
        String signature = sign(secret, body);
        return signature.substring(PREFIX.length());
    }

    /**
     * 校验签名。{@code signature} 允许带或不带 {@code sha1=} 前缀。
     */
    public static boolean verify(String secret, byte[] body, String signature) {
        if (secret == null || signature == null) {
            return false;
        }
        String received = signature.trim();
        if (received.regionMatches(true, 0, PREFIX, 0, PREFIX.length())) {
            received = received.substring(PREFIX.length()).trim();
        }
        String expected = signToHex(secret, body);
        // 定长比较，避免时序侧信道
        return MessageDigest.isEqual(
                expected.getBytes(UTF_8),
                received.toLowerCase().getBytes(UTF_8));
    }

    private static String toHex(byte[] bytes) {
        char[] chars = new char[bytes.length * 2];
        for (int i = 0; i < bytes.length; i++) {
            int value = bytes[i] & 0xFF;
            chars[i * 2] = HEX[value >>> 4];
            chars[i * 2 + 1] = HEX[value & 0x0F];
        }
        return new String(chars);
    }
}
