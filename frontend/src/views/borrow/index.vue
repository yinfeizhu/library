<script setup>
import { ref, onMounted, computed } from 'vue';
import { queryPageApi, updateApi, addApi, deleteBatchApi,
  queryBorrowQueueApi,deleteBorrowQueueApi, saveBorrowQueueApi,
  queryReturnQueueApi, deleteReturnQueueApi, saveReturnQueueApi
 } from '@/api/borrow';
import { ElMessage, ElMessageBox } from 'element-plus';
import { queryPageApi as queryUserPageApi } from '@/api/user';
import { queryPageApi as queryBookPageApi } from '@/api/bookAdmin';
import { logoutApi } from '@/api/login';
import { useRouter } from 'vue-router';
import SockJS from 'sockjs-client';
import Stomp from 'stompjs';
// 搜索表单对象
const searchForm = ref({
  readerName: '',
  bookBarcode: '',
  bookTitle: ''
});
const router = useRouter();

// 借阅记录列表
const borrowList = ref([]);
// 分页相关数据
const currentPage = ref(1);
const pageSize = ref(10);
const total = ref(0);

// 每页条数改变时触发
const handleSizeChange = (val) => {
  pageSize.value = val;
  search();
}
// 当前页改变时触发
const handleCurrentChange = (val) => {
  currentPage.value = val;
  search();
}
const readerIdValue = () => { 
  if(!isAdmin.value){
    return userInfo.value.id
  }else{
    return '';
  }
}
// 查询借阅记录列表
const search = async () => {
  const params = {
    page: currentPage.value,
    pageSize: pageSize.value,
    readerName: searchForm.value.readerName,
    bookBarcode: searchForm.value.bookBarcode,
    bookTitle: searchForm.value.bookTitle,
    // 非管理员添加当前用户ID筛选
    readerId: readerIdValue(),
  };
  const result = await queryPageApi(
    params.page, params.pageSize,
    params.readerName, 
    params.bookBarcode,
    params.bookTitle,
    params.readerId);
  if (result.code == 200) {
    borrowList.value = result.data.rows;
    total.value = result.data.total;
  }
}

// 清空查询条件
const onReset = () => {
  searchForm.value = { readerName: '', bookBarcode: '', bookTitle: '' };
  search();
}

// 日期格式化函数
const dateFormat = (row, column, cellValue, index) => {
  if (!cellValue) return '';
  
  // 处理借书时间、应还时间、实还时间、更新时间
  if (['borrowTime', 'dueTime', 'returnTime', 'updateTime'].includes(column.property)) {
    if (typeof cellValue === 'string' && cellValue.includes('T')) {
      return cellValue.replace('T', ' ').substring(0, 16);
    }
    return cellValue;
  }
  
  return cellValue;
};

// 还书操作
const handleReturn = async (id) => {
  ElMessageBox.confirm('确认还书吗？', '提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning'
  }).then(async () => {
    let result;
    if(isAdmin.value){
      // 管理员直接还书
       result = await updateApi(id);
    }else{ 
      // 非管理员提交到还书队列
      console.log('提交还书请求:', id);
      result = await saveReturnQueueApi(id);
      console.log('还书请求结果:', result);
    }
    if (result.code == 200) {
      ElMessage.success(isAdmin.value ? '还书成功' : '还书请求已提交，请等待管理员审核');
      search();
    } else {
      ElMessage.error(result.msg ||(isAdmin.value ? '还书失败' : '还书请求提交失败'));
    }
  }).catch(() => {
    ElMessage.info('已取消还书');
  });
}

// 借阅信息弹窗相关数据
const dialogVisible = ref(false);
const dialogTitle = ref(''); // 新增：弹窗标题
const borrowFormRef = ref()
const record = ref({
  readerId: '',
  bookAdminId: '',
  dueTime: '',
});

// 添加借阅信息
const handleAdd = () => {
  dialogVisible.value = true;
  dialogTitle.value = '添加借阅信息';
  // 重置表单数据
  record.value = { readerId: '', bookAdminId: '', dueTime: '' };
  
  // 非管理员默认填充当前用户ID
  if (!isAdmin.value && userInfo.value.id) {
    record.value.readerId = userInfo.value.id;
  }
  
  // 重置表单校验状态
  if (borrowFormRef.value) {
    borrowFormRef.value.resetFields();
  }
}

// 取消按钮点击事件
const handleCancel = () => {
  dialogVisible.value = false;
  record.value = { readerId: '', bookAdminId: '', dueTime: '' };
  if (borrowFormRef.value) {
    borrowFormRef.value.resetFields();
  }
}

// 读者姓名下拉框数据（仅管理员需要）
const readers = ref([]);
// 查询所有读者姓名（仅管理员调用）
const queryReaderName = async () => {
  const result = await queryUserPageApi(1, 1000, '', '', '');
  if (result.code == 200) {
    readers.value = result.data.rows;
  } else {
    ElMessage.error('读者查询失败');
  }
}

// 书名下拉框数据
const books = ref([]);
// 查询所有书名
const queryBookTitle = async () => {
  const result = await queryBookPageApi(1, 1000, '', '', 1);
  if (result.code == 200) {
    books.value = result.data.rows;
  } else {
    ElMessage.error('图书查询失败');
  }
}

// 动态校验规则：非管理员不需要校验借阅人
const rules = computed(() => ({
  readerId: isAdmin.value 
    ? [{ required: true, message: '请选择借阅人', trigger: 'blur' }] 
    : [],
  bookAdminId: [{ required: true, message: '请选择图书条码', trigger: 'blur' }],
  dueTime: [{ required: false, message: '请选择应还时间', trigger: 'blur' }],
}));

// 保存借阅信息
const save = async () => {
  if (borrowFormRef.value) {
    borrowFormRef.value.validate(async (valid) => {
      if (valid) {
        let result;
        if (isAdmin.value) {
          // 管理员直接添加到借阅表
          result = await addApi(record.value);
        } else {
          // 非管理员提交到借阅队列
          result = await saveBorrowQueueApi(record.value);
        }
        if (result.code == 200) {
          ElMessage.success(isAdmin.value ? '借阅成功' : '借阅请求已提交，请等待管理员审核');
          dialogVisible.value = false;
          search(); // 刷新借阅列表（管理员）
        } else {
          ElMessage.error(result.msg || (isAdmin.value ? '借阅失败' : '提交借阅请求失败'));
        }
      } else {
        ElMessage.error('请填写必填项');
        return false;
      }
    });
  }
};

// 记录勾选的图书id
const selectedIds = ref([]);
const handleSelectionChange = (selections) => {
  selectedIds.value = selections.map(book => book.id);
}

// 批量删除
const deleteSelected = async () => {
  ElMessageBox.confirm('确认删除吗？', '提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning'
  }).then(async () => {
    if (!selectedIds.value || selectedIds.value.length === 0) {
      ElMessage.error('请选择要删除的图书');
      return;
    }
    const result = await deleteBatchApi(selectedIds.value);
    if (result.code == 200) {
      ElMessage.success('删除成功');
      search();
    } else {
      ElMessage.error(result.msg || '删除失败');
    }
  }).catch(() => {
    ElMessage.info('已取消删除');
  });
}

// 当前登录用户信息
const userInfo = ref({});
const getUserInfo = async () => {
  try {
    const loginUser = JSON.parse(localStorage.getItem('loginUserData'));
    if (loginUser) {
      userInfo.value = loginUser;
    } else {
      throw new Error('用户信息不存在');
    }
  } catch (error) {
    await logoutApi();
    ElMessage.error('用户信息查询失败，请重新登录');
    router.push('/login');
  }
}
// ------------------------借阅队列------------------------
// 借阅队列对话框相关
const dialogQueueVisible = ref(false);
const borrowQueueList = ref([]);
//const queuePollingTimer = ref(null); // 轮询定时器
// WebSocket相关状态
const stompClient = ref(null); // STOMP客户端实例
const isWebSocketConnected = ref(false); // WebSocket连接状态
// 查询借阅队列
const queryBorrowQueue = async () => {
  const result = await queryBorrowQueueApi();
  if (result.code == 200) {
    borrowQueueList.value = result.data;
  } else {
    ElMessage.error('查询借阅队列失败');
  }
};

// 打开借阅队列对话框
const handleQueueOpen = () => {
  dialogQueueVisible.value = true;
  queryBorrowQueue(); // 首次加载
  // 2. 初始化WebSocket连接并订阅主题
  initWebSocket();
  // 启动定时轮询（每6秒刷新一次）
  // queuePollingTimer.value = setInterval(() => {
  //   queryBorrowQueue();
  // }, 6000);
};
// 关闭借阅队列对话框
const handleQueueClose = () => {
  dialogQueueVisible.value = false;
   // 断开WebSocket连接
  disconnectWebSocket();
  // 清除轮询定时器，避免内存泄漏
  // if (queuePollingTimer.value) {
  //   clearInterval(queuePollingTimer.value);
  //   queuePollingTimer.value = null;
  // }
};
// WebSocket初始化函数
const initWebSocket = () => {
  if (stompClient.value) return; // 避免重复创建
  
  const socket = new SockJS('http://localhost:8080/ws'); // 后端WebSocket端点
  stompClient.value = Stomp.over(socket);
  // 获取登录用户信息
  const loginUser = JSON.parse(localStorage.getItem('loginUserData'));
  // 启用心跳机制
  stompClient.value.heartbeat.outgoing = 30000; // 客户端每30秒发送一次心跳
  stompClient.value.heartbeat.incoming = 30000; // 期望服务器每30秒发送一次心跳
  
  // 获取token
  const token = loginUser.token;
  // 连接配置
  stompClient.value.connect({ token: token }, 
    // 连接成功回调
    (frame) => {
      console.log('WebSocket连接成功:', frame);
      isWebSocketConnected.value = true;
      
      // 订阅借阅队列主题（后端发送完整队列数据）
      stompClient.value.subscribe('/topic/admin/borrowQueue', (message) => {
        try {
          // 解析JSON数据并更新队列
          const queueData = JSON.parse(message.body);
          borrowQueueList.value = queueData;
          console.log('收到借阅队列更新:', queueData);
        } catch (error) {
          console.error('解析借阅队列数据失败:', error);
        }
      });
    },
    // 连接错误/断开回调
    (error) => {
      console.error('WebSocket连接失败:', error);
      isWebSocketConnected.value = false;
      // 重连逻辑
      setTimeout(initWebSocket, 3000);
    }
  );
};
// 断开WebSocket连接
const disconnectWebSocket = () => {
  if (stompClient.value && isWebSocketConnected.value) {
    stompClient.value.disconnect();
    stompClient.value = null;
    isWebSocketConnected.value = false;
    console.log('WebSocket已断开');
  }
};
// 同意借阅请求
const handleAgree = async (item) => {
  try {
    // 先添加到借阅表
    await addApi({
      readerId: item.readerId,
      bookAdminId: item.bookAdminId,
      dueTime: item.dueTime
    });
    // 再删除队列记录
    const res = await deleteBorrowQueueApi(item.readerId,item.bookAdminId);
    if (res.code = 200) {
      ElMessage.success('同意借阅请求成功');
      queryBorrowQueue(); // 刷新队列
    }else {
      ElMessage.error(res.msg || '同意借阅保存失败');
    }
  } catch (error) {
    ElMessage.error('同意借阅请求失败');
  }
};

// 拒绝借阅请求
const handleReject = async (item) => {
  ElMessageBox.confirm('确认拒绝该请求吗？', '提示', {
    type: 'warning'
  }).then(async () => {
    const result = await deleteBorrowQueueApi(item.readerId,item.bookAdminId);
    if (result.code == 200) {
      ElMessage.success('拒绝借阅请求成功');
      queryBorrowQueue(); // 刷新队列
    } else {
      ElMessage.error(result.msg || '拒绝借阅请求失败');
    }
  }).catch(() => {
    ElMessage.info('已取消拒绝');
  });
};
// ------------------------还书队列------------------------
// 还书队列对话框相关
const dialogReturnQueueVisible = ref(false);
const returnQueueList = ref([]);
const returnQueuePollingTimer = ref(null); // 轮询定时器

// 查询还书队列
const queryReturnQueue = async () => {
  const result = await queryReturnQueueApi();
  if (result.code == 200) {
    returnQueueList.value = result.data;
  } else {
    ElMessage.error('查询还书队列失败');
  }
};
// 打开还书队列对话框
const handleReturnQueueOpen = () => {
  dialogReturnQueueVisible.value = true;
  // 1. 首次加载
  queryReturnQueue(); 
  
  // 启动定时轮询（每5秒刷新一次）
  returnQueuePollingTimer.value = setInterval(() => {
   queryReturnQueue();
  }, 5000);
};
// 关闭还书队列对话框
const handleReturnQueueClose = () => {
  dialogReturnQueueVisible.value = false;
 
  //清除轮询定时器
  if (returnQueuePollingTimer.value) {
   clearInterval(returnQueuePollingTimer.value);
   returnQueuePollingTimer.value = null;
  }
};
// 同意还书请求
const handleReturnAgree = async (item) => {
  try {
    let result;
    // 更新借阅记录状态（完成还书）
    result = await updateApi(item.id);
    // 删除队列记录（传递借阅记录id）
    const res = await deleteReturnQueueApi(item.id);
    if (res.code == 200) {
      ElMessage.success('同意还书成功');
      queryReturnQueue(); // 刷新队列
      search(); // 刷新借阅列表
    } else {
      ElMessage.error(res.msg || '同意还书保存失败');
    }
  } catch (error) {
    ElMessage.error('同意还书失败');
  }
};
// 拒绝还书请求
const handleReturnReject = async (item) => {
  ElMessageBox.confirm('确认拒绝该还书请求吗？', '提示', {
    type: 'warning'
  }).then(async () => {
    const result = await deleteReturnQueueApi(item.id); // 传递借阅记录id
    if (result.code == 200) {
      ElMessage.success('成功拒绝还书');
      queryReturnQueue(); // 刷新队列
    } else {
      ElMessage.error(result.msg || '拒绝还书失败');
    }
  }).catch(() => {
    ElMessage.info('已取消拒绝');
  });
};

// 检查是否为管理员（role==2）
const isAdmin = computed(() => {
  return userInfo.value && userInfo.value.role == 2;
});

// 页面加载时初始化数据
onMounted(async () => {
  await getUserInfo(); // 先获取用户信息
  search();
  if (isAdmin.value) {
    queryReaderName(); // 仅管理员查询读者列表
  }
  queryBookTitle();
})
// 组件销毁时断开WebSocket连接
  disconnectWebSocket();
</script>

<template>
  <h2>借阅记录</h2>
  <!-- 搜索栏（仅管理员可见） -->
  <div class="container">
    <el-form :inline="true" :model="searchForm" class="demo-form-inline" v-if="isAdmin">
      <el-form-item label="读者姓名">
        <el-input v-model="searchForm.readerName" placeholder="请输入读者姓名" clearable />
      </el-form-item>
      <el-form-item label="图书条码">
        <el-input v-model="searchForm.bookBarcode" placeholder="请输入图书条码" clearable />
      </el-form-item>
      <el-form-item label="书名">
        <el-input v-model="searchForm.bookTitle" placeholder="请输入书名" clearable />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button type="info" @click="onReset">清空</el-button>
      </el-form-item>
    </el-form>
  </div>

  <!-- 功能按钮 -->
  <div>
    <el-button type="success" @click="handleAdd">借阅图书</el-button>
    <el-button type="danger" @click="deleteSelected" v-if="isAdmin">批量删除</el-button>
    <el-button type="info" @click="handleQueueOpen" v-if="isAdmin">借阅请求</el-button>
    <el-button type="primary" @click="handleReturnQueueOpen" v-if="isAdmin">还书请求</el-button>
  </div>

  <!-- 数据表格 -->
  <div class="table-container">
    <el-table 
      :data="borrowList" 
      style="width: 100%" 
      border 
      @selection-change="handleSelectionChange"
    >
      <el-table-column type="selection" width="30" align="center" v-if="isAdmin" />
      <el-table-column prop="readerName" label="读者姓名" width="100" align="center" />
      <el-table-column prop="bookTitle" label="书名" width="180" align="center" />
      <el-table-column prop="readerPhone" label="读者手机号" width="150" align="center" />
      <el-table-column prop="bookBarcode" label="条码号" width="140" align="center" />
      <el-table-column prop="borrowTime" label="借书时间" width="180" align="center" :formatter="dateFormat" />
      <el-table-column prop="dueTime" label="应还时间" width="180" align="center" :formatter="dateFormat" />
      <el-table-column prop="returnTime" label="实还时间" width="180" align="center" :formatter="dateFormat" />
      <el-table-column prop="operatorName" label="操作人" width="100" align="center" />
      <el-table-column label="操作" align="center" auto>
        <template #default="scope">
          <el-button type="warning" size="small" @click="handleReturn(scope.row.id)">还书</el-button>
        </template>
      </el-table-column>
    </el-table>
  </div>

  <!-- 分页 -->
  <div class="container">
    <el-pagination
      v-model:current-page="currentPage"
      v-model:page-size="pageSize"
      :page-sizes="[5, 10, 20, 30, 50]"
      :background="true"
      layout="total, sizes, prev, pager, next, jumper"
      :total="total"
      @size-change="handleSizeChange"
      @current-change="handleCurrentChange"
    />
  </div>

  <!-- 借阅信息弹窗 -->
  <el-dialog v-model="dialogVisible" :title="dialogTitle" width="30%">
    <el-form ref="borrowFormRef" :model="record" :rules="rules" label-width="80px">
      <!-- 管理员：显示借阅人下拉框；非管理员：显示当前用户名（只读） -->
      <el-form-item label="借阅人" prop="readerId" v-if="isAdmin">
        <el-select v-model="record.readerId" placeholder="请选择借阅人" filterable style="width: 80%;">
          <el-option v-for="reader in readers" :value="reader.id" :key="reader.id" :label="reader.name" />
        </el-select>
      </el-form-item>
      <el-form-item label="借阅人" v-else>
        <el-input v-model="userInfo.name" disabled style="width: 80%;" />
        <input type="hidden" v-model="record.readerId" /> <!-- 隐藏传递用户ID -->
      </el-form-item>

      <el-form-item label="图书条码" prop="bookAdminId">
        <el-select v-model="record.bookAdminId" placeholder="请选择图书条码" filterable style="width: 80%;">
          <el-option v-for="book in books" :value="book.id" :key="book.id" :label="book.barcode" />
        </el-select>
      </el-form-item>

      <el-form-item label="应还时间" prop="dueTime">
        <el-date-picker 
          v-model="record.dueTime" 
          type="datetime"  
          placeholder="选择应还时间，默认三十天后" 
          style="width: 80%;"
          format="YYYY-MM-DD HH:mm:ss" 
          value-format="YYYY-MM-DD HH:mm:ss" 
        />
      </el-form-item>
    </el-form>

    <!-- 按钮部分 -->
    <template #footer>
      <span class="dialog-footer">
        <el-button @click="handleCancel">取消</el-button>
        <el-button type="primary" @click="save">保存</el-button>
      </span>
    </template>
  </el-dialog>
  <!-- 借阅队列对话框 -->
  <el-dialog v-model="dialogQueueVisible" @close =handleQueueClose title="借阅请求队列" width="60%" class ="el-dialog--queue">
    <div style="max-height: 400px; overflow-y: auto;">
      <el-table :data="borrowQueueList" border style="width: 100%">
        <el-table-column prop="readerName" label="借阅人" width="80" align="center" />
        <el-table-column prop="bookBarcode" label="图书条码" width="140" align="center" />
        <el-table-column prop="bookTitle" label="书名" width="130" align="center" />
        <el-table-column prop="readerPhone" label="手机号" width="130" align="center" />
        <el-table-column prop="borrowTime" label="借书时间" width="160" align="center" :formatter="dateFormat" />
        <el-table-column prop="dueTime" label="应还时间" width="160" align="center" :formatter="dateFormat" />
        <el-table-column label="操作" align="center">
          <template #default="scope">
            <el-button type="success" size="small" @click="handleAgree(scope.row)">同意</el-button>
            <el-button type="danger" size="small" @click="handleReject(scope.row)">拒绝</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>
      <template #footer>
        <el-button @click="dialogQueueVisible = false">关闭</el-button>
      </template>
  </el-dialog>
  <!-- 还书队列对话框 -->
  <el-dialog v-model="dialogReturnQueueVisible" @close="handleReturnQueueClose" title="还书请求队列" width="60%" class="el-dialog--queue">
    <div style="max-height: 400px; overflow-y: auto;">
      <el-table :data="returnQueueList" border style="width: 100%">
        <el-table-column prop="readerName" label="借阅人" width="80" align="center" />
        <el-table-column prop="bookBarcode" label="图书条码" width="140" align="center" />
        <el-table-column prop="bookTitle" label="书名" width="130" align="center" />
        <el-table-column prop="readerPhone" label="手机号" width="130" align="center" />
        <el-table-column prop="borrowTime" label="借书时间" width="160" align="center" :formatter="dateFormat" />
        <el-table-column prop="dueTime" label="应还时间" width="160" align="center" :formatter="dateFormat" />
        <el-table-column label="操作" align="center">
          <template #default="scope">
            <el-button type="success" size="small" @click="handleReturnAgree(scope.row)">同意</el-button>
            <el-button type="danger" size="small" @click="handleReturnReject(scope.row)">拒绝</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>
    <template #footer>
      <el-button @click="dialogReturnQueueVisible = false">关闭</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.container {
  margin-top: 20px;
  padding: 0 10px;
}
.table-container {
  margin-top: 20px;
  overflow-x: auto;
  -webkit-overflow-scrolling: touch;
  width: 100%;
  max-width: 100vw;
}


/* 基础响应式设置 */
@media screen and (max-width: 768px) {
  /* 队列对话框适配 */
  .el-dialog--queue {
    width: 90% !important;
  }
  .el-dialog--queue .el-table {
    font-size: 12px;
  }
  .el-dialog--queue .el-table-column {
    min-width: 80px !important;
  }
  h2 {
    font-size: 1.5rem;
    text-align: center;
    margin: 15px 0;
  }
  .demo-form-inline {
    display: flex;
    flex-direction: column;
    gap: 10px;
  }
  .demo-form-inline .el-form-item {
    width: 100%;
    margin-right: 0 !important;
  }
  .demo-form-inline .el-input {
    width: 100% !important;
  }
  .el-button-group,
  div:has(> .el-button) {
    display: flex;
    flex-wrap: wrap;
    gap: 10px;
    padding: 10px;
    justify-content: flex-start;
  }
  .el-button {
    flex: 1;
    min-width: 60px;
  }
  .el-table {
    font-size: 12px;
  }
  .el-table-column:nth-child(4),
  .el-table-column:nth-child(10) {
    display: none;
  }
  .el-table-column {
    min-width: auto !important;
  }
  .el-pagination {
    display: flex;
    flex-wrap: wrap;
    justify-content: center;
    padding: 10px 0;
  }
  .el-pagination__sizes {
    margin-bottom: 10px;
    width: 100%;
    text-align: center;
  }
  .el-dialog {
    width: 90% !important;
    margin: 10px auto !important;
  }
  .el-dialog .el-form-item {
    margin-bottom: 15px;
  }
  .el-dialog .el-select,
  .el-dialog .el-date-picker {
    width: 100% !important;
  }
  .dialog-footer {
    display: flex;
    justify-content: center;
    gap: 10px;
    width: 100%;
  }
  .dialog-footer .el-button {
    flex: 1;
  }
}
@media screen and (max-width: 480px) {
  .el-table-column:nth-child(6),
  .el-table-column:nth-child(7) {
    display: none;
  }
  .el-button {
    padding: 2px 4px;
    font-size: 12px;
  }
  .el-table .el-button--small {
    padding: 4px 8px;
    font-size: 11px;
  }
}
</style>