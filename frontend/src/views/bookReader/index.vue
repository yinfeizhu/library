<script setup>
import { ref, watch, onMounted } from 'vue';
import { queryPageApi, addApi, queryByIdApi, updateApi, deleteApi } from '@/api/bookReader';
import { ElMessage, ElMessageBox } from 'element-plus';
import { Plus } from '@element-plus/icons-vue';

// 图书分类列表数据（假设一些常见分类）
const categories = ref([
  { name: '文学小说类', value: '文学小说类' },
  { name: '科学技术类', value: '科学技术类' },
  { name: '经管法律类', value: '经管法律类' },
  { name: '生活艺术类', value: '生活艺术类' },
  { name: '人文社科类', value: '人文社科类' },
  { name: '电子资源类', value: '电子资源类' }
]);

// 搜索表单对象
const searchBook = ref({
  bookTitle: '',
  category: ''
});
// 图书列表
const bookList = ref([]);
// 分页相关数据
const currentPage = ref(1);
const pageSize = ref(5);
const total = ref(0);

// 图片加载失败状态（表格用）
const tableImageError = ref({});
// 表单图片加载失败状态
const formImageError = ref(false);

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

// 查询图书列表
const search = async () => {
  const params = {
    page: currentPage.value,
    pageSize: pageSize.value,
    bookTitle: searchBook.value.bookTitle,
    category: searchBook.value.category
  };
  const result = await queryPageApi(params.page, params.pageSize, params.bookTitle, params.category);
  
  if (result.code == 200) {
    bookList.value = result.data.rows;
    total.value = result.data.total;
    // 重置表格图片错误状态
    tableImageError.value = {};
  }
}
// 清空查询条件
const onReset = () => {
  searchBook.value = { bookTitle: '', category: '' };
  search();
}

// 日期格式化函数
const dateFormat = (row, column, cellValue, index) => {
  if (!cellValue) return '';
  
  // 处理上架日期
  if (column.property === 'acquire_date') {
    if (typeof cellValue === 'string' && /^\d{4}-\d{2}-\d{2}/.test(cellValue)) {
      return cellValue.substring(0, 10);
    }
    
    const date = new Date(cellValue);
    const year = date.getFullYear();
    const month = String(date.getMonth() + 1).padStart(2, '0');
    const day = String(date.getDate()).padStart(2, '0');
    return `${year}-${month}-${day}`;
  }
  
  // 处理创建/更新时间
  if (column.property === 'create_time' || column.property === 'update_time') {
    if (typeof cellValue === 'string' && cellValue.includes('T')) {
      return cellValue.replace('T', ' ');
    }
    return cellValue;
  }
  
  return cellValue;
};

// 记录勾选的图书id
const selectedIds = ref([]);
// 复选框发生变化时触发
const handleSelectionChange = (selections) => {
  selectedIds.value = selections.map(book => book.id);
}
// 查看图书描述
const showDescription = (description) => {
  ElMessageBox.alert(
    `<div style="font-size: 20px; line-height: 1.6; white-space: pre-wrap;">${description || '无描述信息'}</div>`, 
    '图书描述', 
    {
      confirmButtonText: '确定',
      type: 'info',
      dangerouslyUseHTMLString: true,
      size: 'large'
    }
  );
}
// 新增图书
const addBook = () => {
  dialogVisible.value = true;
  dialogTitle.value = '新增图书';
  book.value = {
    code: '',
    title: '',
    coverImage: '',
    location: '',
    description: '',
    publisher: '',
    acquireDate: '',
    category: '',
    availableNum: 0,
  };
  // 重置表单图片错误状态
  formImageError.value = false;
  // 清空表单校验
  if (bookForm.value) {
    bookForm.value.resetFields();
  }
}
// 新增/修改表单数据
const book = ref({
  code: '',
  title: '',
  coverImage: '',
  location: '',
  description: '',
  publisher: '',
  acquireDate: '',
  category: '',
  availableNum: ''
})

// 控制弹窗
const dialogVisible = ref(false)
const dialogTitle = ref('');

// 保存图书
const save = async () => {
  if (!bookForm.value) return;
  bookForm.value.validate(async (valid) => {
    if (valid) {
      try {
        if (dialogTitle.value == '新增图书') {
          const result = await addApi(book.value);
          if (result.code == 200) {
            ElMessage.success('新增成功');
            dialogVisible.value = false;
            search();
          } else {
            ElMessage.error(result.msg);
          }
        } else if (dialogTitle.value == '修改图书') {
          const result = await updateApi(book.value);
          if (result.code == 200) {
            ElMessage.success('修改成功');
            dialogVisible.value = false;
            search();
          } else {
            ElMessage.error(result.msg);
          }
        }
      } catch (err) {
        ElMessage.error('保存失败');
      }
    } else {
      ElMessage.error('请填写正确的图书信息');
    }
  });
}

// 监听弹窗关闭，重置状态
watch(dialogVisible, (newVal) => {
  if (!newVal) {
    // 弹窗关闭时清空图片路径和错误状态
    book.value.coverImage = '';
    formImageError.value = false;
  }
});

// 表单的引用
const bookForm = ref(null);
// 表单校验规则
const rules = ref({
  code: [
    { required: true, message: '请输入书籍编号', trigger: 'blur' },
    { min: 1, max: 10, message: '书籍编号长度应在1到10个字符之间', trigger: 'blur' }
  ],
  title: [
    { required: true, message: '请输入书名', trigger: 'blur' },
    { min: 1, max: 100, message: '书名长度应在1到100个字符之间', trigger: 'blur' }
  ],
  publisher: [
    { required: true, message: '请输入出版社', trigger: 'blur' },
    { min: 1, max: 16, message: '出版社长度应在1到16个字符之间', trigger: 'blur' }
  ],
  location: [
    { required: true, message: '请输入存放位置', trigger: 'blur' },
    { min: 1, max: 18, message: '存放位置长度应在1到18个字符之间', trigger: 'blur' }
  ]
});

// 修改图书
const editBook = async (id) => {
  const result = await queryByIdApi(id);
  if (result.code == 200) {
    dialogVisible.value = true;
    book.value = result.data;
    // 重置表单图片错误状态
    formImageError.value = false;
    dialogTitle.value = '修改图书';
  } else {
    ElMessage.error(result.msg);
  }
}
// 删除图书
const deleteById = async (id) => {
  // 确认删除
  ElMessageBox.confirm('确定删除该图书吗？', '提示',
    { confirmButtonText: '确定', cancelButtonText: '取消', type: 'warning' })
    .then(async () => {
      // 确定删除
      const result = await deleteApi(id);
      if (result.code == 200) {
        ElMessage.success('删除成功');
        search();
      } else {
        ElMessage.error(result.msg);
      }
    }).catch(() => {
      // 取消删除
      ElMessage.info('已取消删除');
    });
}
// 批量删除图书
const deleteBatch = async () => {
  // 确认删除
  ElMessageBox.confirm('确定删除选中的图书吗？', '提示',
    { confirmButtonText: '确定', cancelButtonText: '取消', type: 'warning' })
    .then(async () => { // 确定删除
      if (selectedIds.value.length > 0) {
        const result = await deleteApi(selectedIds.value);
        if (result.code == 200) {
          ElMessage.success('删除成功');
          search();
        } else {
          ElMessage.error(result.msg);
        }
      } else { // 没有选择图书
        ElMessage.warning('请选择要删除的记录');
      }
    }).catch(() => {
      // 取消删除
      ElMessage.info('已取消删除');
    });
}

//获取token,单独处理图片上传
const getToken = () => { 
  const loginUser = JSON.parse(localStorage.getItem('loginUserData'));
  if(loginUser && loginUser.token) {
    return loginUser.token;
  }
}

// 文件上传之前触发
const beforeCoverUpload = (rawFile) => {
  if (rawFile.type !== 'image/png' && rawFile.type !== 'image/jpeg') {
    ElMessage.error('只支持上传图片')
    return false
  }
  if (rawFile.size > 10 * 1024 * 1024) { // 10MB
    ElMessage.error('只能上传10M以内图片')
    return false
  }
  return true
}

// 文件上传成功时触发
const handleCoverSuccess = (response) => {
  console.log('上传成功响应:', response);
  if (response.code == 200) {
    book.value.coverImage = response.data;
    formImageError.value = false; // 重置错误状态
    ElMessage.success('图片上传成功');
  } else {
    ElMessage.error('图片上传失败，请重试');
  }
}

// 文件上传失败时触发
const handleCoverError = () => {
  ElMessage.error('图片上传失败，请检查网络或文件格式');
}

// 表格图片加载失败处理
const handleTableImageError = (id) => {
  tableImageError.value[id] = true;
}

// 表单图片加载失败处理
const handleFormImageError = () => {
  formImageError.value = true;
}

// 页面加载时查询数据
onMounted(() => {
  search(); // 查询图书列表
})
</script>

<template> 
<h2>图书管理</h2>
  <!-- 搜索栏 -->
  <div class="container">
    <el-form :inline="true" :model="searchBook" class="demo-form-inline">
      <el-form-item label="书名">
        <el-input v-model="searchBook.bookTitle" placeholder="请输入书名" clearable />
      </el-form-item>
      <el-form-item label="类别">
        <el-select v-model="searchBook.category" placeholder="请选择类别" clearable>
          <el-option v-for="category in categories" :key="category.value" 
            :label="category.name" :value="category.value" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button type="info" @click="onReset">清空</el-button>
      </el-form-item>
    </el-form>
  </div>
   <!-- 功能按钮 -->
  <div>
    <el-button type="primary" @click="addBook()">新增图书</el-button>
    <el-button type="danger" @click="deleteBatch">批量删除</el-button>
  </div>
  
  <!-- 数据表格 -->
  <div class="table-container">
    <el-table :data="bookList" style="width: 100%" border @selection-change="handleSelectionChange">
      <el-table-column type="selection" width="30" align="center" />
      <el-table-column prop="code" label="编号" width="90" align="center" />
      <el-table-column prop="title" label="书名" width="130" align="center" />
      <el-table-column prop="bookAuthor" label="作者" width="140" align="center" />
      <!-- 封面图片列：修复居中问题 -->
      <el-table-column prop="coverImage" label="封面图片" width="100" align="center">
        <template #default="scope">
          <!-- 核心：用flex容器强制居中，覆盖inline-block的默认对齐 -->
          <div class="table-img-wrapper">
            <!-- 图片存在且未加载失败时显示图片 -->
            <el-image 
              v-show="scope.row.coverImage && !tableImageError[scope.row.id]"
              :src="scope.row.coverImage"
              :preview-src-list="[scope.row.coverImage]"
              preview-teleported
              fit="cover"
              class="table-img"
              :zoom-rate="1.2"
              :max-scale="7"
              :min-scale="0.2"
              :initial-index="0"
              hide-on-click-modal
              @error="handleTableImageError(scope.row.id)"
            />
            <!-- 图片不存在或加载失败时显示上传图标 -->
            <el-icon 
              v-show="!scope.row.coverImage || tableImageError[scope.row.id]"
              class="table-img-icon"
            >
              <Plus />
            </el-icon>
          </div>
        </template>
      </el-table-column>
      <el-table-column prop="location" label="位置" width="180" align="center" />
      <el-table-column prop="description" label="描述" width="80" align="center">
        <template #default="scope">
          <el-button type="text" @click="showDescription(scope.row.description)" >查看</el-button>
        </template>
      </el-table-column>
      <el-table-column prop="publisher" label="出版社" width="160" align="center" />
      <el-table-column prop="acquireDate" label="上架日期" :formatter="dateFormat" width="130" align="center" />
      <el-table-column prop="category" label="类别" width="100" align="center" />
      <el-table-column prop="availableNum" label="可借数量" width="90" align="center" />
      <el-table-column label="操作" align="center">
        <template #default="scope">
          <el-button type="primary" size="small" @click="editBook(scope.row.id)">编辑</el-button>
          <el-button type="danger" size="small" @click="deleteById(scope.row.id)">删除</el-button>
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

   <!-- 新增/修改图书对话框 -->
  <div class="container">
    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="50%">
      <el-form :model="book" label-width="80px" :rules="rules" ref="bookForm">
        <!-- 第一行：编号、书名 -->
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="编号" prop="code">
              <el-input v-model="book.code" placeholder="请输入书籍编号，1-10个字符"></el-input>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="书名" prop="title">
              <el-input v-model="book.title" placeholder="请输入书名，1-100个字符"></el-input>
            </el-form-item>
          </el-col>
        </el-row>

        <!-- 第二行：位置、 上架时间 -->
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="位置" prop="location">
              <el-input v-model="book.location" placeholder="请输入图书位置"></el-input>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="上架日期">
              <el-date-picker v-model="book.acquireDate" type="date" style="width: 100%;" 
                placeholder="选择日期" format="YYYY-MM-DD" value-format="YYYY-MM-DD"></el-date-picker>
            </el-form-item>
          </el-col>
        </el-row>

        <!-- 第三行：出版社、类别 -->
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="出版社">
              <el-input v-model="book.publisher" placeholder="请输入出版社"></el-input>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="类别" prop="category">
              <el-select v-model="book.category" placeholder="请选择图书类别" style="width: 100%;">
                <el-option v-for="category in categories" :key="category.value" 
                  :label="category.name" :value="category.value"></el-option>
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>

        <!-- 第四行：描述 -->
        <el-row :gutter="20">
          <el-col :span="24">
            <el-form-item label="描述">
              <el-input v-model="book.description" placeholder="请输入图书描述" type="textarea" 
                :rows="4"></el-input>
            </el-form-item>
          </el-col>
        </el-row>

        <!-- 第五行：图片上传 -->
        <el-row :gutter="20">
          <el-col :span="24">
            <el-form-item label="封面图片">
              <el-upload
                class="avatar-uploader"
                action="/api/bookReader/upload"  
                :show-file-list="false"
                :on-success="handleCoverSuccess"
                :on-error="handleCoverError"
                :before-upload="beforeCoverUpload"
                :headers="{'token': getToken()}"
              >
                <div class="form-img-wrapper">
                  <img 
                    v-show="book.coverImage && !formImageError" 
                    :src="book.coverImage" 
                    class="form-img"
                    alt="图书封面"
                    @error="handleFormImageError"
                  />
                  <el-icon 
                    v-show="!book.coverImage || formImageError"
                    class="form-img-icon"
                  >
                    <Plus />
                  </el-icon>
                </div>
              </el-upload>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <!-- 底部按钮 -->
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="dialogVisible = false">取消</el-button>
          <el-button type="primary" @click="save">保存</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.container {
  margin-top: 20px;
}
.table-container {
  margin-top: 20px;
  overflow-x: auto;
  -webkit-overflow-scrolling: touch;
  width: 100%;
  max-width: 100vw;
}

/* ========== 表格图片居中核心样式 ========== */
.table-img-wrapper {
  /* 容器宽高 = 图片/图标宽高，确保居中区域固定 */
  width: 70px;
  height: 90px;
  /* flex强制子元素垂直+水平居中，覆盖inline-block默认行为 */
  display: flex;
  align-items: center;
  justify-content: center;
}
/* 表格图片：设置为block类型，避免基线对齐干扰 */
.table-img {
  width: 100%;
  height: 100%;
  display: flex;
  border-radius: 10%;
}
/* 表格图标：和图片尺寸一致，确保视觉统一 */
.table-img-icon {
  width: 60px;
  height: 80px;
  font-size: 24px;
  color: #8c939d;
  border: 1px dashed var(--el-border-color);
  border-radius: 10%;
  /* 图标自身居中 */
  display: flex;
  align-items: center;
  justify-content: center;
}

/* ========== 表单图片样式 ========== */
.avatar-uploader {
  display: flex;
  align-items: center;
}
.form-img-wrapper {
  width: 120px;
  height: 160px;
  display: flex;
  align-items: center;
  justify-content: center;
}
.form-img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  border-radius: 4px;
  display: block;
}
.form-img-icon {
  width: 120px;
  height: 160px;
  font-size: 28px;
  color: #8c939d;
  border: 1px dashed var(--el-border-color);
  border-radius: 4px;
  display: flex;
  align-items: center;
  justify-content: center;
}

/* ========== 上传组件基础样式 ========== */
.avatar-uploader .el-upload {
  border: 1px dashed var(--el-border-color);
  border-radius: 6px;
  cursor: pointer;
  position: relative;
  overflow: hidden;
  transition: var(--el-transition-duration-fast);
}
.avatar-uploader .el-upload:hover {
  border-color: var(--el-color-primary);
}
</style>