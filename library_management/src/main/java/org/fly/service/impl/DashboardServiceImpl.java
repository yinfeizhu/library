package org.fly.service.impl;

import com.alibaba.fastjson.JSON;
import lombok.extern.slf4j.Slf4j;
import org.fly.entity.BookReader;
import org.fly.entity.BookReaderParams;
import org.fly.entity.HotBook;
import org.fly.mapper.BookAdminMapper;
import org.fly.mapper.BookReaderMapper;
import org.fly.mapper.BorrowRecordMapper;
import org.fly.mapper.UserMapper;
import org.fly.service.DashboardService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@Service
public class DashboardServiceImpl implements DashboardService {
    @Autowired
    private BookAdminMapper bookAdminMapper;
    @Autowired
    private BorrowRecordMapper borrowRecordMapper;
    @Autowired
    private BookReaderMapper bookReaderMapper;
    @Autowired
    private UserMapper userMapper;
    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    //获取图书总数
    @Override
    public Object getBookCount() {
        String key = "bookTotal";
        // 缓存命中：直接返回缓存数据
        String total =stringRedisTemplate.opsForValue().get( key);
        if (total != null && !total.isEmpty()) {
            log.info("从缓存中获取图书总数：{}", total);
            return total;
        }
        total = bookAdminMapper.getBookCount().toString();
        if (total != null && !total.isEmpty()) {
            stringRedisTemplate.opsForValue().set(key, total);
        }
        return total;
    }

    //即将到期的借阅记录
    @Override
    public Object getSoonExpire() {
        String key = "soonExpire";
        // 缓存命中：直接返回缓存数据
        String soonExpire =stringRedisTemplate.opsForValue().get( key);
        if (soonExpire != null && !soonExpire.isEmpty()) {
            log.info("从缓存中获取即将过期的借阅记录数量：{}", soonExpire);
            return soonExpire;
        }
        soonExpire = borrowRecordMapper.getSoonExpire().toString();
        if (soonExpire != null && !soonExpire.isEmpty()) {
            stringRedisTemplate.opsForValue().set(key, soonExpire);
        }
        return soonExpire;
    }

    //热门借阅图书
    @Override
    public List<HotBook> getHotBookData() {

        String key = "sorted:hotBooks";
        //1. 从Redis的sorted set中获取前四名热门图书排行
        Set<ZSetOperations.TypedTuple<String>> jsonTop4 =
                stringRedisTemplate.opsForZSet().reverseRangeWithScores(key, 0, 3);
        // 检查是否有任意热门图书信息键
        Set<String> keys = stringRedisTemplate.keys("hotBook:info:*");
        //2. 缓存没有数据去mysql查询数据，同时批量存储数据到缓存
        if (jsonTop4 == null || jsonTop4.isEmpty() || keys.isEmpty()){
            log.info("从数据库中获取数据");
            //2.1获取热门图书
            List<HotBook> hotBooks = borrowRecordMapper.getHotBookData();
            //2.2遍历热门图书，转为JSON字符串,再存入Redis的String
            // 构建String的key-value Map：key="hotBook:info:{bookId}", value=图书JSON
            Map<String, String> bookInfoMap = new HashMap<>();
            for (HotBook book : hotBooks) {
                String infoKey = "hotBook:info:" + book.getBookId(); // 唯一key
                bookInfoMap.put(infoKey, JSON.toJSONString(book)); // 图书完整信息JSON
            }
            //2.3 批量存储数据到Redis
            stringRedisTemplate.opsForValue().multiSet(bookInfoMap);
            //2.4 批量设置过期时间（24小时）
            stringRedisTemplate.executePipelined((RedisCallback<Void>)
                    connection -> {
                for (String key2 : bookInfoMap.keySet()) {
                    connection.keyCommands().expire(key2.getBytes(),   60 *60);
                }
                return null;
            });
            // 获取bookId作为member ，获取count作为score ，存入到Redis的sorted set中
            // 2.5 使用Set<TypedTuple<String>>存储热门图书的ID与count
            Set<ZSetOperations.TypedTuple<String>> typedTuples = new HashSet<>();
            for (HotBook book : hotBooks) {
                String bookIdStr = book.getBookId().toString();
                Double count = book.getCount().doubleValue();
                // 2.6创建TypedTuple对象（元素+分数）
                ZSetOperations.TypedTuple<String> tuple =
                        ZSetOperations.TypedTuple.of(bookIdStr, count);
                typedTuples.add(tuple);
            }
            // 2.7 批量添加到Sorted Set
            stringRedisTemplate.opsForZSet().add(key, typedTuples);
            //2.8.只返回前四条数据
            return hotBooks.stream()
                    .limit(4) // 只取前4条
                    .collect(Collectors.toList());
        }

        //定义列表存储4本热门图书
        List<HotBook> listTop4 = new ArrayList<>();
        //3.缓存中有数据，获取ID和score,用于从Redis的String中获取完整热门图书信息
        for (ZSetOperations.TypedTuple<String> tuple : jsonTop4) {
            // 3.1 提取Sorted Set中的数据：图书ID（String→Long）、借阅次数（Double→Integer）
            String bookId = tuple.getValue(); // member是图书ID字符串（比如"1"）
            // score转成借阅次数
            //String borrowCount = tuple.getScore().toString();

            // 3.2 根据图书ID查Redis String的完整图书信息
            String bookInfoKey = "hotBook:info:" + bookId; // String缓存的key（比如"hotBook:info:1"）
            String bookInfoJson = stringRedisTemplate.opsForValue().get(bookInfoKey);

            // 3.3 JSON字符串转成Java对象（HotBook）
            HotBook hotBook = JSON.parseObject(bookInfoJson, HotBook.class);

            // 3.4 添加到
            if (hotBook != null) {
                listTop4.add(hotBook);
            }
        }

        return listTop4;

    }

    //推荐图书
    @Transactional(rollbackFor = Exception.class)
    @Override
    public List<HotBook> getRecommendBookData() {
        String key = "list:recommend:books";
        // 缓存命中：直接返回缓存数据
        List<String> jsonList = stringRedisTemplate.opsForList().range(key, 0, 2);
        if (jsonList != null && !jsonList.isEmpty()) {
            log.info("从缓存中获取数据：{}", jsonList);
            Collections.reverse(jsonList);//反转字符列表
            return jsonList.stream()
                    .map(json -> JSON.parseObject(json, HotBook.class))
                    .collect(Collectors.toList());
        }
        // 没有数据则调用上面getHotBookData()的获取Redis的"sorted:hotBooks"
        List<HotBook> hotBooks = getHotBookData();// 获取热门图书
        List<HotBook> recommendBooks = new ArrayList<>();
        Set<String> recommendedTitles = new HashSet<>(); // 已推荐的书名
        Set<String> hotBookTitles = new HashSet<>();     // 热门图书标题集合（防止推荐热门书）

        // 提前收集所有热门图书标题
        if (hotBooks != null) {
            for (HotBook hb : hotBooks) {
                hotBookTitles.add(hb.getBookTitle());
            }
        }
        // 判断是否满足推荐条件
        if (hotBooks != null && !hotBooks.isEmpty()) {
            for (HotBook hotBook : hotBooks) {
                if (recommendBooks.size() >= 3) {
                    break;// 最多推荐3本
                }

                BookReaderParams params = new BookReaderParams();// 创建参数对象
                params.setBookTitle(hotBook.getBookTitle());// 设置参数书 名
                List<BookReader> books = bookReaderMapper.listPage(params);

                // 实现获取符合要求的图书一本
                if (books != null && !books.isEmpty()) {
                    String category = books.get(0).getCategory();// 获取类别，get(0)是获取第一个类别
                    if (category != null && !category.isEmpty()) {
                        BookReaderParams categoryParams = new BookReaderParams();
                        categoryParams.setCategory(category);// 设置类别
                        categoryParams.setPageSize(10);
                        List<BookReader> sameCategoryBooks = bookReaderMapper.listPage(categoryParams);

                        for (BookReader book : sameCategoryBooks) {
                            String title = book.getTitle();
                            // 忽略当前热门图书自身
                            if (title.equals(hotBook.getBookTitle())) {
                                continue;
                            }
                            // 忽略其他热门图书（避免推荐热门书）
                            if (hotBookTitles.contains(title)) {
                                continue;
                            }
                            // 避免重复推荐
                            if (recommendedTitles.contains(title)) {
                                continue;
                            }

                            HotBook recommendBook = new HotBook();
                            recommendBook.setBookId(Long.valueOf(book.getId()));
                            recommendBook.setBookTitle(title);
                            recommendBook.setBookAuthor(book.getBookAuthor());
                            recommendBook.setBookCover(book.getCoverImage());
                            recommendBook.setBookDescription(book.getDescription());
                            recommendBooks.add(recommendBook);
                            recommendedTitles.add(title);// 记录已推荐
                            break; // 每个类别只推荐一本
                        }
                    }
                }
            }
            // 保存推荐图书数据到缓存中
            if (!recommendBooks.isEmpty()){
                List<String> list = recommendBooks.stream()
                        .map(JSON::toJSONString)
                        .collect(Collectors.toList());
                stringRedisTemplate.opsForList().leftPushAll(key, list );
                log.info("推荐图书数据已经保存到缓存中：{}", recommendBooks);
                stringRedisTemplate.expire(key, 2 * 60 * 60 , TimeUnit.SECONDS);
            }
        }

        return recommendBooks;
    }

    //获取超时借阅记录数
    @Override
    public Object getOverdue() {
        String key = "overdue";
        String overdue = stringRedisTemplate.opsForValue().get(key);
        if (overdue != null) {
            log.info("从缓存中获取超时记录数：{}", overdue);
            return overdue;
        }
        overdue = borrowRecordMapper.getOverdue().toString();
        if (overdue != null && !overdue.isEmpty()) {
            stringRedisTemplate.opsForValue().set(key, overdue, 12, TimeUnit.HOURS);
        }
        return overdue;
    }
    //获取新增用户数
    @Override
    public Object getNewUser() {
        String key = "newUser";
        String newUser = stringRedisTemplate.opsForValue().get(key);
        if (newUser != null) {
            log.info("从缓存中获取新增用户数：{}", newUser);
            return newUser;
        }
        newUser = userMapper.getNewUser().toString();
        if (newUser != null && !newUser.isEmpty()) {
            stringRedisTemplate.opsForValue().set(key, newUser, 12, TimeUnit.HOURS);
        }
        return newUser;
    }
    //获取新增图书数
    @Override
    public Object getNewBook() {
        String key = "newBook";
        String newBook = stringRedisTemplate.opsForValue().get(key);
        if (newBook != null && !newBook.isEmpty()) {
            log.info("从缓存中获取新增图书数：{}", newBook);
            return newBook;
        }
        newBook = bookAdminMapper.getNewBookCount().toString();
        if (newBook != null && !newBook.isEmpty()) {
            stringRedisTemplate.opsForValue().set(key, newBook, 12, TimeUnit.HOURS);
        }
        return newBook;
    }


}
