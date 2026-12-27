package com.campus.bookmarket;

import com.campus.bookmarket.entity.User;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import org.junit.jupiter.api.Test;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * GHSA-j78m-9gg8-cf67 / CVE-2026-14242 回归测试。
 *
 * <p>用 2MB 明文构造一个 zip=DEF 的 JWE，压缩后只有约 3KB（压缩比约 700:1），
 * 远小于 Tomcat 的请求头上限，所以限制请求体/请求头大小挡不住它；
 * 必须在解析入口按令牌形状拒绝，令牌不允许进入 jjwt 的解密/解压路径。</p>
 */
class JwtJweRejectionTest extends IntegrationTestSupport {

    private static final int BOMB_BYTES = 2 * 1024 * 1024;

    @Test
    void compressedJweIsRejectedBeforeAnyDecryption() {
        String bomb = compressedJwe();
        assertThat(bomb.split("\\.", -1)).hasSize(5);
        assertThat(bomb.length()).isLessThan(8192);

        assertThatThrownBy(() -> jwtUtil.parse(bomb))
                .isInstanceOf(MalformedJwtException.class)
                .hasMessageContaining("JWE");
    }

    @Test
    void compressedJweGetsUnauthorizedWithoutMemorySpike() throws Exception {
        String bomb = compressedJwe();
        Runtime runtime = Runtime.getRuntime();
        long usedBefore = runtime.totalMemory() - runtime.freeMemory();

        long start = System.nanoTime();
        mvc.perform(get("/api/user/me").header("Authorization", "Bearer " + bomb))
                .andExpect(status().isUnauthorized());
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;

        long grownBytes = (runtime.totalMemory() - runtime.freeMemory()) - usedBefore;
        assertThat(elapsedMs).isLessThan(2000L);
        // 请求被拒时不应出现接近明文大小的内存增长（允许 8MB 抖动）
        assertThat(grownBytes).isLessThan(BOMB_BYTES * 4L);
    }

    @Test
    void jwsHeaderDeclaringCompressionIsRejected() {
        String header = base64Url("{\"alg\":\"HS256\",\"zip\":\"DEF\"}");
        String token = header + "." + base64Url("{\"userId\":1}") + ".signature";

        assertThatThrownBy(() -> jwtUtil.parse(token))
                .isInstanceOf(MalformedJwtException.class)
                .hasMessageContaining("压缩");
    }

    @Test
    void normalSignedTokenStillAuthenticates() throws Exception {
        User user = newUser("USER");
        mvc.perform(get("/api/user/me").header("Authorization", "Bearer " + token(user)))
                .andExpect(status().isOk());
    }

    private String compressedJwe() {
        char[] filler = new char[BOMB_BYTES];
        Arrays.fill(filler, 'A');
        return Jwts.builder()
                .subject("1")
                .claim("role", "USER")
                .claim("tokenVersion", 0)
                .claim("padding", new String(filler))
                .compressWith(Jwts.ZIP.DEF)
                .encryptWith(new SecretKeySpec(new byte[32], "AES"), Jwts.ENC.A256GCM)
                .compact();
    }

    private String base64Url(String value) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }
}
