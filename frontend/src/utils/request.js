import axios from 'axios';
import { ElMessage } from 'element-plus';
import { useRouter } from 'vue-router';
import {logoutApi} from '@/api/login';
//创建axios实例对象
const request = axios.create({
  baseURL: '/api',
  timeout: 600000
})
const router = useRouter();
// 添加防抖逻辑
let errorTimeout = null;
let lastErrorMessage = '';

const showErrorOnce = (message) => {
  // 如果消息不同或者距离上次显示超过3秒，则显示新消息
  if (lastErrorMessage !== message || !errorTimeout) {
    ElMessage.error(message);
    lastErrorMessage = message;
    clearTimeout(errorTimeout);
    errorTimeout = setTimeout(() => {
      errorTimeout = null;
    }, 3000); // 3秒内不重复显示相同类型错误
  }
};

//axios的响应 response 拦截器
request.interceptors.response.use(
  (response) => { //成功回调
    return response.data
  },
  (error) => { //失败回调
    if (error.response.status === 401) {//全等于比较值和类型
      //登出，在线人数减一
      logoutApi();
      //提示信息
      showErrorOnce.error('登录过期，请重新登录');
      //跳转到登录页面
      router.push('/login');
    }else{
      showErrorOnce.error('接口访问异常');
    }
    return Promise.reject(error)
  }
)


//axios的请求 request 拦截器
request.interceptors.request.use(
  (config) => {
    //从localStorage中获取token
    const loginUser = JSON.parse(localStorage.getItem('loginUserData'));
    if (loginUser && loginUser.token) {
      //如果token存在，则添加到请求头中
      config.headers.token = loginUser.token;
    }
    return config;
  },
  (error) => {
    return Promise.reject(error);
  }
);

export default request