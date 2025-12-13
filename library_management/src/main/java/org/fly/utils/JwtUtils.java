package org.fly.utils;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;

public class JwtUtils {
    private static final String SECRET_KEY = "Fly6Fly6Fly6Fly6Fly6Fly6Fly6Fly6"; // 需要至少256位（32字符）
    private static final long EXPIRATION_TIME = 60 * 60 * 1000; // 令牌有效期1小时

    // 定义黑名单
    private static final String BLACKLIST_KEY = "blacklist:";
    // 创建安全的密钥
    private static final SecretKey key = Keys.hmacShaKeyFor(
            SECRET_KEY.getBytes(StandardCharsets.UTF_8)
    );

    // 生成令牌
    public static String generateToken(Map<String, Object> claims) {
        Date expirationDate = new Date(System.currentTimeMillis() + EXPIRATION_TIME);

        return Jwts.builder()
                .setClaims(claims)
                .setExpiration(expirationDate)
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    // 解析令牌
    public static Claims parseToken(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(key)
                .build()
                .parseClaimsJws(token)
                .getBody();
    }
    // 令牌加入黑名单
//    public static void addToBlacklist(String token) {
//        stringRedisTemplate.opsForSet().add(BLACKLIST_KEY, token);
//    }

}