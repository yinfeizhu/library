package org.fly;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

//@SpringBootTest
//public class RedisDemoTests {
//
//    @Autowired
//    private StringRedisTemplate stringRedisTemplate;
//
//    @Test
//    void testRedis() {
//        //1.保存数据
//        stringRedisTemplate.opsForValue().set("name", "fly");
//        //2.查询数据
//        String name = stringRedisTemplate.opsForValue().get("name");
//        System.out.println(name);
//
//    }
//}
