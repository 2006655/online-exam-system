<template>
  <div>
    <el-card shadow="never">
      <div class="toolbar">
        <span class="title">可参加的考试</span>
        <div class="filters">
          <el-input v-model="keyword" placeholder="按考试名称搜索" clearable style="width: 220px"
                    @keyup.enter="reload" />
          <el-button type="primary" @click="reload">查询</el-button>
        </div>
      </div>

      <el-table :data="page.records" v-loading="loading" border stripe>
        <el-table-column prop="title" label="考试名称" min-width="220" show-overflow-tooltip />
        <el-table-column prop="questionCount" label="题量" width="70" />
        <el-table-column prop="totalScore" label="总分" width="70" />
        <el-table-column prop="passScore" label="及格分" width="80" />
        <el-table-column prop="durationMinutes" label="时长(分)" width="90" />
        <el-table-column prop="startTime" label="开放时间" width="170" />
        <el-table-column prop="endTime" label="截止时间" width="170" />
        <el-table-column label="我的状态" width="110">
          <template #default="{ row }">
            <el-tag v-if="!row.recordStatus" size="small" type="info">未参加</el-tag>
            <el-tag v-else-if="row.recordStatus === 'ONGOING'" size="small" type="warning">作答中</el-tag>
            <el-tag v-else size="small" type="success">
              {{ row.myScore ?? 0 }} 分
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <el-button v-if="!row.recordStatus" type="primary" size="small" @click="startExam(row)">
              开始考试
            </el-button>
            <el-button v-else-if="row.recordStatus === 'ONGOING'" type="warning" size="small"
                       @click="continueExam(row)">
              继续作答
            </el-button>
            <el-button v-else size="small" @click="viewResult(row)">查看成绩</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination class="pager" background layout="total, prev, pager, next" :total="page.total"
                     v-model:current-page="query.page" v-model:page-size="query.size"
                     @current-change="load" />
    </el-card>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'

const router = useRouter()
const loading = ref(false)
const keyword = ref('')
const page = reactive({ records: [], total: 0 })
const query = reactive({ page: 1, size: 10 })

async function load() {
  loading.value = true
  try {
    const data = await api.availableExams({
      page: query.page,
      size: query.size,
      keyword: keyword.value || undefined
    })
    page.records = data.records
    page.total = data.total
  } finally {
    loading.value = false
  }
}

function reload() {
  query.page = 1
  load()
}

async function startExam(row) {
  await ElMessageBox.confirm(
    `即将开始《${row.title}》，时长 ${row.durationMinutes} 分钟，开始后计时不会暂停，确认进入？`,
    '开始考试',
    { type: 'warning', confirmButtonText: '进入考试' }
  )
  const session = await api.startExam(row.id)
  ElMessage.success('已开始计时')
  router.push(`/exams/taking/${session.recordId}`)
}

function continueExam(row) {
  router.push(`/exams/taking/${row.recordId}`)
}

function viewResult(row) {
  router.push(`/records/${row.recordId}/result`)
}

onMounted(load)
</script>

<style scoped>
.toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 14px;
  gap: 10px;
  flex-wrap: wrap;
}
.title {
  font-weight: 600;
}
.filters {
  display: flex;
  gap: 8px;
}
.pager {
  margin-top: 14px;
  justify-content: flex-end;
}
</style>