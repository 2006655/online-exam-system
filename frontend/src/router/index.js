import { createRouter, createWebHashHistory } from 'vue-router'
import { useAuthStore } from '../stores/auth'

const routes = [
  { path: '/login', name: 'login', component: () => import('../views/Login.vue') },
  {
    path: '/',
    component: () => import('../layouts/MainLayout.vue'),
    redirect: '/dashboard',
    children: [
      { path: 'dashboard', name: 'dashboard', component: () => import('../views/Dashboard.vue') },
      {
        path: 'questions',
        name: 'questions',
        component: () => import('../views/QuestionView.vue'),
        meta: { roles: ['TEACHER', 'ADMIN'], title: '题库管理' }
      },
      {
        path: 'categories',
        name: 'categories',
        component: () => import('../views/CategoryView.vue'),
        meta: { roles: ['TEACHER', 'ADMIN'], title: '分类维护' }
      },
      {
        path: 'papers',
        name: 'papers',
        component: () => import('../views/PaperView.vue'),
        meta: { roles: ['TEACHER', 'ADMIN'], title: '试卷管理' }
      },
      {
        path: 'papers/compose',
        name: 'paperCompose',
        component: () => import('../views/PaperComposeView.vue'),
        meta: { roles: ['TEACHER', 'ADMIN'], title: '组卷' }
      },
      {
        path: 'grading',
        name: 'grading',
        component: () => import('../views/GradingView.vue'),
        meta: { roles: ['TEACHER', 'ADMIN'], title: '判卷' }
      },
      {
        path: 'statistics',
        name: 'statistics',
        component: () => import('../views/StatisticsView.vue'),
        meta: { roles: ['TEACHER', 'ADMIN'], title: '数据统计' }
      },
      {
        path: 'exams',
        name: 'exams',
        component: () => import('../views/StudentExamList.vue'),
        meta: { roles: ['STUDENT'], title: '在线考试' }
      },
      {
        path: 'practice',
        name: 'practice',
        component: () => import('../views/PracticeView.vue'),
        meta: { roles: ['STUDENT'], title: '智能刷题' }
      },
      {
        path: 'records',
        name: 'records',
        component: () => import('../views/MyRecords.vue'),
        meta: { roles: ['STUDENT'], title: '我的成绩' }
      },
      {
        path: 'records/:id/result',
        name: 'result',
        component: () => import('../views/ResultView.vue'),
        meta: { roles: ['STUDENT', 'TEACHER', 'ADMIN'], title: '成绩详情' }
      }
    ]
  },
  {
    path: '/exams/taking/:recordId',
    name: 'taking',
    component: () => import('../views/ExamTaking.vue'),
    meta: { roles: ['STUDENT'], fullscreen: true }
  },
  { path: '/:pathMatch(.*)*', redirect: '/dashboard' }
]

const router = createRouter({
  history: createWebHashHistory(),
  routes
})

router.beforeEach((to) => {
  const auth = useAuthStore()
  if (to.name === 'login') {
    return true
  }
  if (!auth.isLogin) {
    return { name: 'login' }
  }
  const roles = to.meta.roles
  if (roles && !roles.includes(auth.user?.role)) {
    return { name: 'dashboard' }
  }
  return true
})

export default router