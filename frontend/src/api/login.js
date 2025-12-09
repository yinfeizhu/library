import request from '@/utils/request';


//登录
export const loginApi=(loginForm) =>{
  return request.post('/login',loginForm);
}

//获取在线人数
export const queryOnlineCountApi = () => {
  return request.get(`/onlineCount`);
}

//退出登录
export const logoutApi=() =>{
  return request.post('/logout');
}