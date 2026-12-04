<template>
  <div v-loading="loading">
    <el-card shadow="never" class="summary">
      <div class="score-box">
        <div class="score" :class="{ pass: result.passed }">{{ result.totalScore ?? '—' }}</div>
        <div class="score-label">
          <el-tag :type="result.passed ? 'success' : 'danger'" size="small">
            {{ result.passed ? '已达及格线' : '未达及格线' }}
          </el-tag>
          <span>客观题自动判分 + 主观题规则/模型判分</span>
        </div>
      </div>
      <el-descriptions :column="3" border size="small" class="desc">
        <el-descriptions-item label="记录号">{{ result.recordId }}</el-descriptions-item>
        <el-descriptions-item label="状态">{{ statusText[result.status] || result.status }}</el-descriptions-item>
        <el-descriptions-item label="及格分">{{ result.passScore }}</el-descriptions-item>
        <el-descriptions-item label="客观题得分">{{ result.objectiveScore }}</el-descriptions-item>
        <el-descriptions-item label="主观题得分">{{ result.subjectiveScore }}</el-descriptions-item>
        <el-descriptions-item label="用时">
          {{ Math.round((result.durationSeconds || 0) / 60) }} 分钟
        </el-descriptions-item>
        <el-descriptions-item label="交卷时间">{{ result.submitTime || '未交卷' }}</el-descriptions-item>
        <el-descriptions-item label="待人工复核" :span="2">
          {{ result.pendingManual > 0 ? `${result.pendingManual} 题待复核` : '无' }}
        </el-descriptions-item>
      </el-descriptions>
      <el-alert v-if="result.status === 'GRADING'" type="warning" :closable="false" show-icon
                title="存在主观题尚未复核，成绩为暂估分，教师复核后自动更新。" class="alert" />
    </el-card>

    <el-card shadow="never">
      <div class="toolbar">
        <span class="title">逐题得分</span>
        <div>
          <el-button v-if="isStudent" @click="router.push('/records')">返回列表</el-button>
          <el-button v-else @click="router.back()">返回</el-button>
        </div>
      </div>

      <div v-for="(a, idx) in result.answers" :key="a.id" class="answer">
        <div class="a-head">
          <span class="q-no">{{ idx + 1 }}</span>
          <el-tag size="small">{{ typeLabels[a.type] || a.type }}</el-tag>
          <el-tag size="small" :type="a.correct ? 'success' : 'danger'">
            {{ a.correct ? '正确' : (a.graded ? '错误' : '待复核') }}
          </el-tag>
          <span class="a-score">{{ a.score }} / {{ a.fullScore }} 分</span>
        </div>
        <p class="stem">{{ a.stem }}</p>
        <div class="line"><b>你的答案：</b>{{ a.answer || '未作答' }}</div>
        <div class="line"><b>标准答案：</b>{{ a.standardAnswer }}</div>
        <div v-if="a.comment" class="line comment"><b>评语：</b>{{ a.comment }}</div>
        <div v-if="a.analysis" class="line analysis"><b>解析：</b>{{ a.analysis }}</div>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from '../api'
import { useAuthStore } from '../stores/auth'

const typeLabels = {
  SINGLE: '单选题', MULTIPLE: '多选题', JUDGE: '判断题', FILL: '填空题', SHORT: '简答题'
}
const statusText = {
  ONGOING: '作答中', SUBMITTED: '已交卷', GRADING: '待复核', FINISHED: '已完成'
}

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const isStudent = computed(() => auth.user?.role === 'STUDENT')
const loading = ref(false)
const result = ref({ answers: [] })

async function load() {
  loading.value = true
  try {
    result.value = await api.result(Number(route.params.id))
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.summary {
  margin-bottom: 14px;
}
.score-box {
  display: flex;
  align-items: center;
  gap: 18px;
  margin-bottom: 16px;
}
.score {
  font-size: 46px;
  font-weight: 700;
  color: #f56c6c;
  line-height: 1;
}
.score.pass {
  color: #67c23a;
}
.score-label {
  display: flex;
  flex-direction: column;
  gap: 6px;
  color: #909399;
  font-size: 12px;
}
.alert {
  margin-top: 12px;
}
.toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 12px;
}
.title {
  font-weight: 600;
}
.answer {
  border-bottom: 1px dashed #ebeef5;
  padding: 14px 0;
}
.a-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
}
.q-no {
  width: 22px;
  height: 22px;
  border-radius: 50%;
  background: #409eff;
  color: #fff;
  font-size: 12px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}
.a-score {
  color: #606266;
  font-size: 13px;
}
.stem {
  margin: 0 0 8px;
  line-height: 1.7;
}
.line {
  font-size: 13px;
  line-height: 1.9;
  color: #303133;
  word-break: break-all;
}
.comment {
  color: #e6a23c;
}
.analysis {
  color: #909399;
}
</style>