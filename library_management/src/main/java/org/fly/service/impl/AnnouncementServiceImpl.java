package org.fly.service.impl;

import com.alibaba.fastjson.JSON;
import lombok.extern.slf4j.Slf4j;
import org.fly.entity.Announcement;
import org.fly.mapper.AnnouncementMapper;
import org.fly.service.AnnouncementService;
import org.fly.utils.CurrentHolder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@Service
public class AnnouncementServiceImpl implements AnnouncementService {

    @Autowired
    private AnnouncementMapper announcementMapper;
    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    @Override
    public List<Announcement> getAll() {
        return announcementMapper.getAll();
    }

    @Override
    public Announcement getById(Integer id) {
        return announcementMapper.getById(id);
    }

    @Override
    public void add(Announcement announcement) {
        //1.设置创建时间和更新时间
        announcement.setCreateTime(LocalDateTime.now());
        announcement.setUpdateTime(LocalDateTime.now());
        announcement.setAdminId(CurrentHolder.getCurrentUserId());
        //2.添加
        announcementMapper.add(announcement);
        //3.删除缓存
        stringRedisTemplate.delete("latestThree:list");
    }

    @Override
    public void update(Announcement announcement) {
        //1.设置更新时间
        announcement.setUpdateTime(LocalDateTime.now());
        //2.获取当前登陆的管理员ID
        announcement.setAdminId(CurrentHolder.getCurrentUserId());
        //3.更新
        announcementMapper.update(announcement);
        //4.删除缓存
        stringRedisTemplate.delete("latestThree:list");
    }

    @Override
    public void delete(Integer id) {
        announcementMapper.delete(id);
        //删除缓存
        stringRedisTemplate.delete("latestThree:list");
    }

    //查询最新的三条公告
    @Override
    public List<Announcement> getLatestThree() {
        log.info("查询最新的三条公告");
        String key = "list:notice:latestThree";

        try {
            //1.先从Redis中获取数据
            List<String> jsonList = stringRedisTemplate.opsForList().range(key, 0, -1);

            // 缓存命中：把List<String>转成List<Announcement>
            if (jsonList != null && !jsonList.isEmpty()) {
                return jsonList.stream()
                        .map(json -> JSON.parseObject(json, Announcement.class))
                        .collect(Collectors.toList());
            }

            //2.如果Redis中没有数据，则从数据库中查询
            List<Announcement> announcementList = announcementMapper.getNewThree();

            //3.将数据保存到Redis中
            if (announcementList != null && !announcementList.isEmpty()) {
                List<String> list = announcementList.stream()
                        .map(JSON::toJSONString)
                        .collect(Collectors.toList());

                stringRedisTemplate.opsForList().leftPushAll(key, list);
                stringRedisTemplate.expire(key, 3 * 60 * 60 * 1000, TimeUnit.MILLISECONDS);
            } else {
                // 缓存空结果防止缓存穿透
                stringRedisTemplate.opsForValue().set(key + ":empty", "empty", 5 * 60 * 1000, TimeUnit.MILLISECONDS);
            }

            return announcementList;

        } catch (Exception e) {
            log.error("redis获取最新公告失败", e);
            // 发生异常时直接查询数据库，不影响主要业务流程
            return announcementMapper.getNewThree();
        }
    }
}
