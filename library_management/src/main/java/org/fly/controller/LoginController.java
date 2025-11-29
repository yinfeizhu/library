package org.fly.controller;

import lombok.extern.slf4j.Slf4j;
import org.fly.entity.LoginInfo;
import org.fly.entity.Result;
import org.fly.entity.User;
import org.fly.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping
public class LoginController {

    @Autowired
    private UserService userService;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    //登录
    @PostMapping("/login")
    public Result login(@RequestBody User user) {
        log.info("用户登录：{}", user);
        LoginInfo loginInfo = userService.login(user);
        if (loginInfo != null) {
            return Result.success(loginInfo);
        } else {
            return Result.error("用户名或密码错误");
        }

    }
    //注册
    @PostMapping("/register")
    public Result register(@RequestBody User user) throws Exception{
        log.info("用户注册：{}", user);
        userService.add(user);
        return Result.success();
    }

    //退出登录
    @PostMapping("/logout")
    public Result logout() {
        log.info("用户退出登录");
        //销毁令牌
        userService.logout();
        return Result.success();

    }
    //获取登录人数
    @GetMapping("/onlineCount")
    public Result getOnlineCount() {
        log.info("获取登录人数");
        String count = stringRedisTemplate.opsForValue().get("online:count");
        return Result.success(count);
    }
}
