<template>
  <div class="login-page">
    <div class="login-card">
      <h2>在线考试系统</h2>
      <p class="sub">Computer System Comprehensive Development Training</p>
      <el-form :model="form" @submit.prevent>
        <el-form-item>
          <el-input v-model="form.username" size="large" placeholder="用户名" autocomplete="username" />
        </el-form-item>
        <el-form-item>
          <el-input v-model="form.password" size="large" type="password" placeholder="密码"
                    show-password autocomplete="current-password" @keyup.enter="handleLogin" />
        </el-form-item>
        <el-button type="primary" size="large" style="width: 100%" :loading="loading"
                   @click="handleLogin">
          登录
        </el-button>
      </el-form>
      <div class="tips">
        <p>测试账号（密码同用户名 + 123）</p>
        <p>管理员：admin / admin123　教师：teacher / teacher123</p>
        <p>学生：student / student123</p>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '../stores/auth'

const auth = useAuthStore()
const router = useRouter()
const loading = ref(false)
const form = reactive({ username: '', password: '' })

async function handleLogin() {
  if (!form.username || !form.password) {
    ElMessage.warning('请输入用户名和密码')
    return
  }
  loading.value = true
  try {
    await auth.login(form.username, form.password)
    ElMessage.success('登录成功')
    router.push('/dashboard')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #1f2d3d 0%, #3a7bd5 100%);
}
.login-card {
  width: 380px;
  background: #fff;
  border-radius: 8px;
  padding: 32px 30px 24px;
  box-shadow: 0 10px 40px rgba(0, 0, 0, 0.2);
}
h2 {
  margin: 0;
  text-align: center;
}
.sub {
  text-align: center;
  color: #909399;
  font-size: 12px;
  margin: 6px 0 22px;
}
.tips {
  margin-top: 18px;
  font-size: 12px;
  color: #909399;
  line-height: 1.8;
}
.tips p {
  margin: 0;
}
</style>