package com.campus.bookmarket.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Date;

@Component
public class JwtUtil {

    private static final ObjectMapper HEADER_READER = new ObjectMapper();

    /** 正常 JWS 头只有十几字节，超过该长度的一律视为畸形令牌 */
    private static final int MAX_HEADER_CHARS = 1024;

    @Value("${app.jwt.secret}")
    private String secret;

    @Value("${app.jwt.expire-hours:24}")
    private long expireHours;

    private SecretKey key() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public String generateToken(Long userId, String role, Integer tokenVersion) {
        Date now = new Date();
        Date exp = new Date(now.getTime() + expireHours * 3600_000L);
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("userId", userId)
                .claim("role", role)
                .claim("tokenVersion", tokenVersion == null ? 0 : tokenVersion)
                .issuedAt(now)
                .expiration(exp)
                .signWith(key())
                .compact();
    }

    public Claims parse(String token) {
        requireCompactJws(token);
        return Jwts.parser().verifyWith(key()).build().parseSignedClaims(token).getPayload();
    }

    /**
     * 只放行三段式 JWS 进入 jjwt：JWE（五段式）或声明了 zip 压缩的令牌直接拒绝。
     *
     * <p>GHSA-j78m-9gg8-cf67（CVE-2026-14242）：jjwt &lt;= 0.13.0 的 JWE 解压没有长度上限，
     * 攻击者可用几 KB、解压后数 GB 的压缩令牌耗尽内存。本项目只签发和校验 JWS，
     * 也没有配置任何解密密钥，但这里仍先做形状校验，保证令牌永远进不了解密/解压分支。</p>
     */
    private void requireCompactJws(String token) {
        if (token == null || token.isEmpty()) {
            throw new MalformedJwtException("令牌为空");
        }
        String[] parts = token.split("\\.", -1);
        if (parts.length == 5) {
            throw new MalformedJwtException("不支持 JWE 令牌，仅接受三段式 JWS");
        }
        if (parts.length != 3 || parts[0].isEmpty() || parts[2].isEmpty()) {
            throw new MalformedJwtException("仅接受三段式 JWS 令牌");
        }
        if (parts[0].length() > MAX_HEADER_CHARS) {
            throw new MalformedJwtException("令牌头过长");
        }
        JsonNode header;
        try {
            header = HEADER_READER.readTree(Base64.getUrlDecoder().decode(parts[0]));
        } catch (Exception e) {
            throw new MalformedJwtException("令牌头不是合法的 Base64URL JSON");
        }
        if (header == null || !header.isObject() || !header.path("alg").isTextual()) {
            throw new MalformedJwtException("令牌头缺少 alg");
        }
        if (header.has("enc") || header.has("zip")) {
            throw new MalformedJwtException("不支持 JWE 或压缩令牌头");
        }
    }
}
