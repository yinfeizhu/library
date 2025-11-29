package org.fly.service;

import org.fly.entity.BorrowRecord;
import org.fly.entity.PageResult;

import java.util.List;

public interface BorrowRecordService {
    PageResult<BorrowRecord> selectPage(
            Integer page, Integer pageSize, String readerName,
            String bookBarcode, String bookTitle,Integer readerId);

    void add(BorrowRecord borrowRecord);

    void deleteByIds(List<Integer> ids);

    BorrowRecord getById(Integer id);

    void update(Integer id) throws Exception;

    void addQueue(BorrowRecord borrowRecord);

    List<BorrowRecord> getBorrowQueue();

    void deleteBorrowQueue(Integer readerId, Integer bookAdminId);

    void addReturnQueue(Integer  id);

    List<BorrowRecord> getReturnQueue();

    void deleteReturnQueue(Integer id);
}
