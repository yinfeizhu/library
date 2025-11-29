package org.fly.controller;

import lombok.extern.slf4j.Slf4j;
import org.fly.common.anno.Log;
import org.fly.entity.BorrowRecord;
import org.fly.entity.PageResult;
import org.fly.entity.Result;
import org.fly.service.BorrowRecordService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/borrowRecord")
public class BorrowRecordController {
    @Autowired
    private BorrowRecordService borrowRecordService;

    //分页查询
    @GetMapping
    public Result selectPage(@RequestParam(defaultValue = "1")Integer page,
                             @RequestParam(defaultValue = "10")Integer pageSize,
                             String readerName, String bookBarcode,
                             String bookTitle ,Integer readerId) {
        log.info("获取借阅记录信息：{},{},{},{},{},{}",
                page, pageSize, readerName, bookBarcode,bookTitle ,readerId);
        PageResult<BorrowRecord> pageResult = borrowRecordService.selectPage(
                page, pageSize, readerName, bookBarcode, bookTitle ,readerId);
        return Result.success(pageResult);
    }
    //借书
    @Log
    @PostMapping("/borrow")
    public Result borrowBook(@RequestBody BorrowRecord borrowRecord) {
        log.info("进行借书操作：{}", borrowRecord);
        borrowRecordService.add(borrowRecord);
        return Result.success();
    }
    //还书
    @Log
    @PutMapping("/return/{id}")
    public Result returnBook(@PathVariable Integer id) throws Exception{
        log.info("进行还书操作，{}", id );
        borrowRecordService.update(id);
        return Result.success();
    }
    //删除
    @Log
    @DeleteMapping
    public Result delete(@RequestParam List<Integer> ids){
        log.info("批量删除借阅记录：{}", ids);
        borrowRecordService.deleteByIds(ids);
        return Result.success();
    }

    //根据id查询
    @GetMapping("/{id}")
    public Result getById(@PathVariable Integer id) {
        log.info("根据ID查询借阅记录：{}", id);
        BorrowRecord borrowRecord = borrowRecordService.getById(id);
        return Result.success(borrowRecord);
    }
    //添加记录到借阅队列
    @PostMapping("/addBorrowQueue")
    public Result borrowQueue(@RequestBody BorrowRecord borrowRecord) {
        log.info("向借阅队列添加记录：{}", borrowRecord);
        borrowRecordService.addQueue(borrowRecord);
        return Result.success();
    }
    //查询借阅队列数据
    @GetMapping("/getBorrowQueue")
    public Result getBorrowQueue() {
        log.info("查询借阅队列");
        List<BorrowRecord> borrowRecordList = borrowRecordService.getBorrowQueue();
        return Result.success(borrowRecordList);
    }
    //借书申请通过或拒绝删除借阅队列对应数据
    @DeleteMapping("/deleteBorrowQueue")
    public Result deleteBorrowQueue(@RequestParam Integer readerId, @RequestParam Integer bookAdminId ) {
        log.info("删除借阅队列中该条记录相关的数据：{},{} ",bookAdminId , readerId);
        borrowRecordService.deleteBorrowQueue(readerId,bookAdminId);
        return Result.success();
    }

    //还书消息队列-添加
    @PostMapping("/addReturnQueue/{id}")
    public Result addReturnQueue(@PathVariable Integer id) {
        log.info("添加还书消息队列：{}", id);
        borrowRecordService.addReturnQueue(id);
        return Result.success();
    }
    //还书消息队列-查询
    @GetMapping("/getReturnQueue")
    public Result getReturnQueue() {
        log.info("查询还书消息队列");
        List<BorrowRecord> returnBookList = borrowRecordService.getReturnQueue();
        return Result.success(returnBookList);
    }
    //还书消息队列-删除
    @DeleteMapping("/deleteReturnQueue/{id}")
    public Result deleteReturnQueue(@PathVariable Integer id) {
        log.info("删除还书消息队列：{}", id);
        borrowRecordService.deleteReturnQueue(id);
        return Result.success();
    }
}
