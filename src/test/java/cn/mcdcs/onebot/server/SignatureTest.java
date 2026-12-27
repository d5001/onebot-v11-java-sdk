package cn.mcdcs.onebot.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.Charset;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * HMAC-SHA1 上报签名校验。
 */
class SignatureTest {

    private static final Charset UTF_8 = Charset.forName("UTF-8");
    private static final String SECRET = "my-secret";

    @Test
    @DisplayName("签名结果带 sha1= 前缀且为 40 位小写 hex")
    void signatureFormat() {
        String signature = SignatureVerifier.sign(SECRET, "{}".getBytes(UTF_8));
        assertTrue(signature.startsWith("sha1="), signature);
        String hex = signature.substring(5);
        assertEquals(40, hex.length());
        assertTrue(hex.matches("[0-9a-f]{40}"), hex);
    }

    @Test
    @DisplayName("同一密钥与正文，签名稳定")
    void signatureIsStable() {
        byte[] body = "{\"post_type\":\"message\"}".getBytes(UTF_8);
        assertEquals(SignatureVerifier.sign(SECRET, body), SignatureVerifier.sign(SECRET, body));
    }

    @Test
    @DisplayName("正确签名校验通过")
    void verifySucceeds() {
        byte[] body = "{\"a\":1}".getBytes(UTF_8);
        String signature = SignatureVerifier.sign(SECRET, body);
        assertTrue(SignatureVerifier.verify(SECRET, body, signature));
    }

    @Test
    @DisplayName("允许不带前缀，且大小写不敏感")
    void verifyWithoutPrefix() {
        byte[] body = "{\"a\":1}".getBytes(UTF_8);
        String hex = SignatureVerifier.signToHex(SECRET, body);
        assertTrue(SignatureVerifier.verify(SECRET, body, hex));
        assertTrue(SignatureVerifier.verify(SECRET, body, hex.toUpperCase()));
    }

    @Test
    @DisplayName("签名不匹配时拒绝")
    void verifyFailsOnWrongSignature() {
        byte[] body = "{\"a\":1}".getBytes(UTF_8);
        assertFalse(SignatureVerifier.verify(SECRET, body, "sha1=deadbeef"));
        assertFalse(SignatureVerifier.verify("other-secret", body,
                SignatureVerifier.sign(SECRET, body)));
    }

    @Test
    @DisplayName("正文被篡改时拒绝")
    void verifyFailsOnTamperedBody() {
        String signature = SignatureVerifier.sign(SECRET, "{\"a\":1}".getBytes(UTF_8));
        assertFalse(SignatureVerifier.verify(SECRET, "{\"a\":2}".getBytes(UTF_8), signature));
    }

    @Test
    @DisplayName("缺失签名时拒绝")
    void verifyFailsOnNull() {
        assertFalse(SignatureVerifier.verify(SECRET, "{}".getBytes(UTF_8), null));
        assertFalse(SignatureVerifier.verify(null, "{}".getBytes(UTF_8), "sha1=x"));
    }
}
