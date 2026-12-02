<template>
  <el-container class="layout">
    <el-aside width="210px" class="aside">
      <div class="brand">在线考试系统</div>
      <el-menu :default-active="activeMenu" router background-color="#1f2d3d" text-color="#c0c4cc"
               active-text-color="#409eff">
        <el-menu-item index="/dashboard">
          <span>工作台</span>
        </el-menu-item>
        <template v-if="auth.isTeacher">
          <el-menu-item index="/questions">题库管理</el-menu-item>
          <el-menu-item index="/categories">分类维护</el-menu-item>
          <el-menu-item index="/papers">试卷管理</el-menu-item>
          <el-menu-item index="/grading">判卷中心</el-menu-item>
          <el-menu-item index="/statistics">数据统计</el-menu-item>
        </template>
        <template v-else>
          <el-menu-item index="/practice">智能刷题</el-menu-item>
          <el-menu-item index="/exams">在线考试</el-menu-item>
          <el-menu-item index="/records">我的成绩</el-menu-item>
        </template>
      </el-menu>
    </el-aside>
    <el-container>
      <el-header class="header">
        <div class="crumb">{{ route.meta.title || '工作台' }}</div>
        <div class="user">
          <el-tag size="small" type="info">{{ roleText }}</el-tag>
          <span class="name">{{ auth.user?.realName }}（{{ auth.user?.username }}）</span>
          <el-button link type="primary" @click="handleLogout">退出登录</el-button>
        </div>
      </el-header>
      <el-main>
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '../stores/auth'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const activeMenu = computed(() => route.path)
const roleText = computed(() => ({
  ADMIN: '管理员',
  TEACHER: '教师',
  STUDENT: '学生'
}[auth.user?.role] || '未知'))

async function handleLogout() {
  await auth.logout()
  ElMessage.success('已退出登录')
  router.push('/login')
}
</script>

<style scoped>
.layout {
  min-height: 100vh;
}
.aside {
  background: #1f2d3d;
}
.brand {
  color: #fff;
  font-size: 17px;
  font-weight: 600;
  padding: 18px 20px;
  border-bottom: 1px solid #2c3e50;
}
.aside :deep(.el-menu) {
  border-right: none;
}
.header {
  background: #fff;
  display: flex;
  align-items: center;
  justify-content: space-between;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.06);
}
.crumb {
  font-weight: 600;
}
.user {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 13px;
}
.name {
  color: #606266;
}
</style>