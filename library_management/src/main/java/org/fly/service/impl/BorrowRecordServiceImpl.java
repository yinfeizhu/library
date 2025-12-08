package org.fly.service.impl;

import com.alibaba.fastjson.JSON;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import lombok.extern.slf4j.Slf4j;
import org.fly.entity.*;
import org.fly.mapper.BookAdminMapper;
import org.fly.mapper.BookReaderMapper;
import org.fly.mapper.BorrowRecordMapper;
import org.fly.mapper.UserMapper;
import org.fly.service.BorrowRecordService;
import org.fly.utils.CurrentHolder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
public class BorrowRecordServiceImpl implements BorrowRecordService {
    @Autowired
    private BorrowRecordMapper borrowRecordMapper;
    @Autowired
    private BookAdminMapper bookAdminMapper;
    @Autowired
    private FineRecordHandler fineRecordHandler;
    @Autowired
    private UserMapper userMapper;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    @Autowired
    private BookReaderMapper bookReaderMapper;
    @Autowired
    private NotificationService notificationService;
    //分页查询
    @Override
    public PageResult<BorrowRecord> selectPage(
            Integer page, Integer pageSize, String readerName, String bookBarcode,
            String bookTitle, Integer readerId) {
        //1.设置分页参数
        PageHelper.startPage(page, pageSize);
        //2.执行查询
        List<BorrowRecord> rows = borrowRecordMapper.selectPage(readerName, bookBarcode, bookTitle, readerId);
        //3.返回结果
        Page<BorrowRecord> p = (Page<BorrowRecord>) rows;
        return new PageResult<BorrowRecord>(p.getTotal(), p.getResult());
    }

    //添加到MySQL
    @Transactional(rollbackFor = {Exception.class})
    @Override
    public void add(BorrowRecord borrowRecord) {
        //1.设置借书时间和应还时间,以及操作员id
        if (borrowRecord.getBorrowTime() == null){
        borrowRecord.setBorrowTime(LocalDateTime.now());}
        //应还时间如果为空，则设置当前时间+30天
        if (borrowRecord.getDueTime() == null) {
            borrowRecord.setDueTime(LocalDateTime.now().plusDays(30));
        } else {
            borrowRecord.setDueTime(borrowRecord.getDueTime());
        }
        //设置操作员id
        borrowRecord.setOperatorId(CurrentHolder.getCurrentUserId());
        //2.调用mapper添加
        borrowRecordMapper.add(borrowRecord);
        //3.更新对应图书的状态
        //3.1获取图书id
        Integer bookId = borrowRecord.getBookAdminId();
        //3.2根据id查询图书
        BookAdmin book = bookAdminMapper.getById(bookId);
        //3.3获取图书状态
        if (book != null && book.getStatus() == 1) {
            book.setStatus(2);
            //3.4更新图书
            bookAdminMapper.update(book);
            //4.0获取图书元数据表book_reader的ID
            String bookCode = book.getBookCode();
            BookReader bookReader = bookReaderMapper.getByBookCode(bookCode);
            String hotBookId = bookReader.getId().toString();
            //4.更新缓存中热门图书借阅信息，缓存中的ID为图书元数据ID
            //4.1根据元数据ID更新热门图书排行榜的数据到Redis的sorted:hotBooks
            //4.1.1获取指定元素的score
            Double score = stringRedisTemplate.opsForZSet().score(
                    "sorted:hotBooks", hotBookId);
            if (score != null) {
                //4.1.2更新缓存中热门图书排行榜的数据
                stringRedisTemplate.opsForZSet().incrementScore(
                        "sorted:hotBooks", hotBookId, 1);
            } else {
                //4.1.3添加图书数据到排行榜
                stringRedisTemplate.opsForZSet().add(
                        "sorted:hotBooks", hotBookId, 1);
            }
            //4.2更新缓存中完整热门图书信息
            String jsonBook =stringRedisTemplate.opsForValue()
                    .get("hotBook:info:" + hotBookId);
            if (jsonBook != null){
                //4.2.1不为空转化为Java对象
                HotBook hotBook = JSON.parseObject(jsonBook, HotBook.class);
                //4.2.2让count加1
                hotBook.setCount(hotBook.getCount() + 1);
                //4.2.3转化为JSON字符串
                String json = JSON.toJSONString(hotBook);
                //4.2.4更新缓存
                stringRedisTemplate.opsForValue().set("hotBook:info:" + hotBookId, json);
            }else {
                //4.2.4如果为空，则需要再次查询MySQL把获取的数据更新到Redis的hotBook:info:
                HotBook newhotBook = borrowRecordMapper.getHotBookById(hotBookId);
                if (newhotBook != null){
                    //4.2.5转化为JSON字符串
                    String json = JSON.toJSONString(newhotBook);
                    //4.2.6更新缓存
                    stringRedisTemplate.opsForValue().set("hotBook:info:" + hotBookId, json);
                }else
                {throw new RuntimeException("图书不存在");}
            }
        }
    }

    //借阅请求添加到Redis
    @Override
    public void addQueue(BorrowRecord borrowRecord) {
        String key = "list:borrowRequest";
        Long size = stringRedisTemplate.opsForList().size(key);
        //1.判断是否为空,最大长度设为3
        if (size != null && size >= 5){
            //如果size大于3则提示请求频繁稍后申请
            throw new RuntimeException("系统繁忙请稍后申请");
        }else {
            //2.设置借书时间
            borrowRecord.setBorrowTime(LocalDateTime.now());
            //应还时间如果为空，则设置当前时间+30天
            if (borrowRecord.getDueTime() == null) {
                borrowRecord.setDueTime(LocalDateTime.now().plusDays(30));
            } else {
                borrowRecord.setDueTime(borrowRecord.getDueTime());
            }
            //3.获取读者姓名和联系电话
            User user = userMapper.getById(borrowRecord.getReaderId());
            borrowRecord.setReaderName(user.getName());
            borrowRecord.setReaderPhone(user.getPhone());
            //4.获取图书条码号
            BookAdmin book = bookAdminMapper.getById(borrowRecord.getBookAdminId());
            borrowRecord.setBookBarcode(book.getBarcode());
            borrowRecord.setBookTitle(book.getBookTitle());
            //5.把数据转为json字符串添加到Redis
            String json = JSON.toJSONString(borrowRecord);
            stringRedisTemplate.opsForList().rightPush(key, json);
            //6. 发送WebSocket通知
            List<BorrowRecord> borrowQueue = getBorrowQueue();
            notificationService.sendAdminBorrowQueue(borrowQueue);
        }
    }

    //获取借阅队列
    @Override
    public List<BorrowRecord> getBorrowQueue() {
        //1.获取队列字符串
        List<String> jsonList =stringRedisTemplate.opsForList().range("list:borrowRequest", 0, -1);
        //2.转化为对象
        if (jsonList != null){
           return jsonList.stream()
                    .map(json -> JSON.parseObject(json, BorrowRecord.class))
                    .collect(Collectors.toList());
        }else {
            //如果为空则添加一个空数据，防止缓存穿透
            stringRedisTemplate.opsForList().leftPush("list:borrowRequest", "");
        }
        return null;
    }

    //删除借阅队列，添加过审记录到MySQL
    @Override
    public void deleteBorrowQueue(Integer readerId, Integer bookAdminId) {
        String key = "list:borrowRequest";
        // 获取队列中所有数据
        List<String> jsonList = stringRedisTemplate.opsForList().range(key, 0, -1);
        if (jsonList != null) {
            // 查找并删除特定记录
            for (String s : jsonList) {
                BorrowRecord record = JSON.parseObject(s, BorrowRecord.class);
                // 根据唯一标识比较（如读者ID+图书ID）
                if (record.getReaderId().equals(readerId) &&
                        record.getBookAdminId().equals(bookAdminId)) {
                    stringRedisTemplate.opsForList().remove(key, 1, s);
                    break;
                }
            }
        }
        List<BorrowRecord> borrowQueue = getBorrowQueue();
        notificationService.sendAdminBorrowQueue(borrowQueue);
    }
    //还书请求添加到Redis
    @Override
    public void addReturnQueue(Integer id) {
        String key = "list:returnRequest";
        Long size = stringRedisTemplate.opsForList().size(key);
        if (size != null && size >= 5){
            throw new RuntimeException("系统繁忙请稍后申请");
        }else {
            //获取借阅记录
            BorrowRecord borrowRecord = borrowRecordMapper.getById(id);
            if(borrowRecord.getReturnTime()!= null) {
                throw new RuntimeException("该图书已还");
            }
            //把数据转为json字符串
            String json = JSON.toJSONString(borrowRecord);
            //添加到Redis
            stringRedisTemplate.opsForList().rightPush(key, json);
        }
    }
    //获取还书队列
    @Override
    public List<BorrowRecord> getReturnQueue() {
        List<String> jsonList =stringRedisTemplate.opsForList().range("list:returnRequest", 0, -1);
        if (jsonList != null){
            return jsonList.stream()
                    .map(json -> JSON.parseObject(json, BorrowRecord.class))
                    .collect(Collectors.toList());
        }else {
            //如果为空则添加一个空数据,防止缓存穿透
            stringRedisTemplate.opsForList().leftPush("list:returnRequest", "");
        }
        return null;
    }

    //删除还书队列
    @Override
    public void deleteReturnQueue(Integer id) {
        //1.获取队列所有数据
        List<String> jsonList =stringRedisTemplate.opsForList().range("list:returnRequest", 0, -1);
        //2.不为空则遍历查找，删除id匹配的记录
        if (jsonList != null) {
            for (String s : jsonList) {
                BorrowRecord record = JSON.parseObject(s, BorrowRecord.class);
                if (record.getId().equals(id)) {
                    //借阅队列存的是完整借阅记录，根据ID匹配删除
                    stringRedisTemplate.opsForList().remove("list:returnRequest", 1, s);
                    break;
                }
            }
        }
    }

    //批量删除
    @Override
    public void deleteByIds(List<Integer> ids) {
        borrowRecordMapper.deleteByIds(ids);
    }

    // 根据id查询
    @Override
    public BorrowRecord getById(Integer id) {
        return borrowRecordMapper.getById(id);
    }

    //更新还书时间
    @Transactional(rollbackFor = {Exception.class}) //事务管理的注解 --  默认抛出运行异常RuntimeException才会回滚
    //    (rollbackFor = {Exception.class})加上后所有异常都会回滚
    @Override
    public void update(Integer id) throws Exception {
        try {
            //1.根据id查询借阅记录
            BorrowRecord record = borrowRecordMapper.getById(id);
            //2.1设置还书时间
            record.setReturnTime(LocalDateTime.now());
            //2.2设置操作员id
            record.setOperatorId(CurrentHolder.getCurrentUserId());
            //3.调用mapper更新
            borrowRecordMapper.update(record);
            //3.更新对应图书的状态
            //3.1获取图书id，存在baId中
            Integer baId = record.getBookAdminId();
            //3.2根据图书id查询图书
            BookAdmin book = bookAdminMapper.getById(baId);
            if (book == null) {
                throw new RuntimeException("未找到对应的图书信息");
            }
            //3.3获取图书状态,如果是2借出状态，则改为1在架
            Integer status = book.getStatus();
            if (status == 2) {
                book.setStatus(1);
                log.info("图书{}已还，更新图书编号为{}的状态为在架", book.getBookTitle(), book.getBarcode());
            } else {
                throw new RuntimeException("图书不是借出状态");
            }
            //3.6更新图书状态
            bookAdminMapper.update(book);
            //4.调用方法创建罚款记录
            if (record.getDueTime().isBefore(LocalDateTime.now())) {
                fineRecordHandler.createFineRecord(record);
            }

        } catch (Exception e) {
            log.error("创建罚款记录失败", e);
            throw new RuntimeException(e.getMessage());
        }
    }

}

