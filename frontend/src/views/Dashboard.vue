<template>
  <div>
    <div v-if="auth.isTeacher">
      <div class="stat-grid">
        <div class="stat-card">
          <div class="label">题库题量</div>
          <div class="value">{{ overview.questionCount ?? 0 }}</div>
        </div>
        <div class="stat-card">
          <div class="label">试卷数量</div>
          <div class="value">{{ overview.paperCount ?? 0 }}</div>
        </div>
        <div class="stat-card">
          <div class="label">考试人次</div>
          <div class="value">{{ overview.recordCount ?? 0 }}</div>
        </div>
        <div class="stat-card">
          <div class="label">已判分题目</div>
          <div class="value">{{ overview.answerCount ?? 0 }}</div>
        </div>
      </div>
      <el-card shadow="never">
        <template #header>最近考试统计</template>
        <el-table :data="rows" size="small">
          <el-table-column prop="title" label="考试名称" min-width="180" />
          <el-table-column prop="recordCount" label="参考人数" width="100" />
          <el-table-column prop="finishedCount" label="已判卷" width="90" />
          <el-table-column prop="avgScore" label="平均分" width="90" />
          <el-table-column prop="passRate" label="及格率(%)" width="100" />
        </el-table>
      </el-card>
    </div>
    <div v-else>
      <el-card shadow="never">
        <template #header>可参加的考试</template>
        <el-table :data="exams" size="small">
          <el-table-column prop="title" label="考试" min-width="200" />
          <el-table-column prop="durationMinutes" label="时长(分钟)" width="110" />
          <el-table-column prop="totalScore" label="总分" width="80" />
          <el-table-column prop="passScore" label="及格分" width="90" />
          <el-table-column label="状态" width="120">
            <template #default="{ row }">
              <el-tag v-if="row.recordStatus === 'FINISHED'" type="success">已完成</el-tag>
              <el-tag v-else-if="row.recordStatus === 'ONGOING'" type="warning">进行中</el-tag>
              <el-tag v-else type="info">未参加</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="140">
            <template #default="{ row }">
              <el-button v-if="!row.recordStatus" size="small" type="primary"
                         @click="start(row)">进入考试</el-button>
              <el-button v-else-if="row.recordStatus === 'ONGOING'" size="small" type="warning"
                         @click="resume(row)">继续答题</el-button>
              <el-button v-else size="small" @click="viewResult(row)">查看成绩</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-card>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { api } from '../api'
import { useAuthStore } from '../stores/auth'

const auth = useAuthStore()
const router = useRouter()
const overview = ref({})
const rows = ref([])
const exams = ref([])

onMounted(async () => {
  if (auth.isTeacher) {
    overview.value = await api.overview()
    const page = await api.statistics({ page: 1, size: 5 })
    rows.value = page.records
  } else {
    const page = await api.availableExams({ page: 1, size: 10 })
    exams.value = page.records
  }
})

async function start(row) {
  const session = await api.startExam(row.id)
  router.push(`/exams/taking/${session.recordId}`)
}

async function resume(row) {
  try {
    await api.resumeExam(row.recordId)
    router.push(`/exams/taking/${row.recordId}`)
  } catch (e) {
    ElMessage.warning(e.response?.data?.message || '无法恢复考试')
  }
}

function viewResult(row) {
  router.push(`/records/${row.recordId}/result`)
}
</script>