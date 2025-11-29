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
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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
        return borrowRecordMapper.getHotBookData();
    }

    //推荐图书
    @Override
    public List<HotBook> getRecommendBookData() {
        String key = "list:recommend:books";
        // 缓存命中：直接返回缓存数据
        List<String> jsonList = stringRedisTemplate.opsForList().range(key, 0, 2);
        if (jsonList != null && !jsonList.isEmpty()) {
            log.info("从缓存中获取数据：{}", jsonList);
            return jsonList.stream()
                    .map(json -> JSON.parseObject(json, HotBook.class))
                    .collect(Collectors.toList());
        }
        // 缓存没有数据去mysql查询
        List<HotBook> hotBooks = borrowRecordMapper.getHotBookData();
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
                stringRedisTemplate.expire(key, 12 * 60 * 60 * 1000, TimeUnit.MILLISECONDS);
            } else {
                // 缓存空结果防止缓存穿透
                stringRedisTemplate.opsForValue().set(key + ":empty", "empty", 3 * 60 * 1000, TimeUnit.MILLISECONDS);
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
