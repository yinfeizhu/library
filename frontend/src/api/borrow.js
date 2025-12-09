import request from '@/utils/request';

//查询展示借阅记录
export const queryPageApi=(page,pageSize,readerName,bookBarcode,bookTitle,readerId) =>{
  return request.get('/borrowRecord?',{
    params:{
      page,pageSize,readerName,bookBarcode,bookTitle,readerId
    }
  });
}
//查询ById
export const queryByIdApi=(id) =>{
  return request.get(`/borrowRecord/${id}`);
}
//添加借阅记录
export const addApi=(borrowRecord) =>{
  return request.post(`/borrowRecord/borrow`,borrowRecord);
}
//还书操作
export const updateApi=(id) =>{
  return request.put(`/borrowRecord/return/${id}`);
}
//删除借阅记录
export const deleteBatchApi=(ids) =>{
  return request.delete(`/borrowRecord?ids=${ids}`);
}
//查询节约请求队列
export const queryBorrowQueueApi=() =>{
  return request.get(`/borrowRecord/getBorrowQueue`);
}
//节约请求队列-添加请求
export const saveBorrowQueueApi=(borrowRecord) =>{
  return request.post(`/borrowRecord/addBorrowQueue`,borrowRecord);
}
//节约请求队列-删除请求
export const deleteBorrowQueueApi = (readerId, bookAdminId) => {
  return request.delete(`/borrowRecord/deleteBorrowQueue?readerId=${readerId}&bookAdminId=${bookAdminId}`);
}

//查询还书请求队列
export const queryReturnQueueApi = () => {
  return request.get(`/borrowRecord/getReturnQueue`);
}

//还书请求队列-添加请求
export const saveReturnQueueApi = (id) => {
  return request.post(`/borrowRecord/addReturnQueue/${id}`);
}

//还书请求队列-删除请求
export const deleteReturnQueueApi = (id) => {
  return request.delete(`/borrowRecord/deleteReturnQueue/${id}`);
}