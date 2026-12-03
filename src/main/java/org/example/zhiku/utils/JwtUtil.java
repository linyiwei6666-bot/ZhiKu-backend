package org.example.zhiku.utils;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.interfaces.DecodedJWT;
import org.example.zhiku.common.enums.ErrorCode;
import org.example.zhiku.common.exception.BusinessException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.types.Expiration;
import org.springframework.stereotype.Component;
import java.util.Date;
import java.util.concurrent.TimeUnit;

@Component
public class JwtUtil {

    @Value("${zhiku.jwt.secret}")
    private String SECRET;

    @Value("${zhiku.jwt.ttl}")
    private long EXPIRATION;

    /**
     * 已不再单独使用。token 在 Redis 中的 TTL 与 jwt.ttl 对齐，避免 JWT 过期后 Redis 仍长期保留。
     */
    @Value("${zhiku.redis.expire-days:7}")
    private long EXPIRE_DAYS;

    public static final String TOKEN_PREFIX = "token:user:";

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    //生成token
    public String createToken(Long userId, String userName){
        String token = JWT.create()
                .withClaim("userId", userId)
                .withClaim("userName", userName)
                .withExpiresAt(new Date(System.currentTimeMillis() + EXPIRATION))
                .sign(Algorithm.HMAC256(SECRET));

        //Expiration: 新版本包装时间和单位
        // Redis TTL 与 JWT 过期时间保持一致（zhiku.jwt.ttl，单位毫秒）
        stringRedisTemplate.opsForValue().set(
                TOKEN_PREFIX + userId,
                token,
                Expiration.from(EXPIRATION, TimeUnit.MILLISECONDS)
        );

        return token;

    }

    //解析token
    public DecodedJWT verifyToken(String token){
        try {
            return JWT.require(Algorithm.HMAC256(SECRET))
                    .build()
                    .verify(token);
        }catch (Exception e){
            throw new BusinessException(ErrorCode.INVALID);
        }
    }

    //验证token
    public Boolean validateToken(String token){
        try {
            verifyToken(token);
            Long userId = getUserIdFromToken(token);
            String redisToken = stringRedisTemplate.opsForValue().get(TOKEN_PREFIX + userId);
            return token.equals(redisToken);
        } catch (Exception e) {
            return false;
        }
    }

    public Long getUserIdIfValid(String token) {
        if (!validateToken(token)) {
            throw new BusinessException(ErrorCode.INVALID);
        }
        return getUserIdFromToken(token);
    }

    //获取userId
    public Long getUserIdFromToken(String token) {
        return JWT.decode(token).getClaim("userId").asLong();
    }

    // 删除 token（退出登录用）
    public void deleteToken(Long userId) {
        stringRedisTemplate.delete(TOKEN_PREFIX + userId);
    }
}
