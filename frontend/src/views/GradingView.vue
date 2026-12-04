<template>
  <div>
    <el-card shadow="never">
      <div class="toolbar">
        <div class="filters">
          <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 140px" @change="reload">
            <el-option label="待复核" value="GRADING" />
            <el-option label="已完成" value="FINISHED" />
            <el-option label="已交卷" value="SUBMITTED" />
          </el-select>
          <el-input v-model="query.keyword" placeholder="学员账号/姓名" clearable style="width: 200px"
                    @keyup.enter="reload" />
          <el-button type="primary" @click="reload">查询</el-button>
        </div>
        <el-button @click="exportRecords">导出成绩明细 CSV</el-button>
      </div>

      <el-table :data="page.records" v-loading="loading" border stripe>
        <el-table-column prop="id" label="记录号" width="90" />
        <el-table-column prop="paperTitle" label="考试名称" min-width="200" show-overflow-tooltip />
        <el-table-column prop="realName" label="姓名" width="110" />
        <el-table-column prop="username" label="账号" width="120" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag size="small" :type="statusType[row.status]">{{ statusText[row.status] || row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="objectiveScore" label="客观题" width="90" />
        <el-table-column prop="subjectiveScore" label="主观题" width="90" />
        <el-table-column label="总分" width="90">
          <template #default="{ row }">
            <b :class="row.passed ? 'pass' : 'fail'">{{ row.totalScore ?? '—' }}</b>
          </template>
        </el-table-column>
        <el-table-column label="判卷方式" width="110">
          <template #default="{ row }">
            {{ row.autoGraded ? '自动判卷' : '人工复核' }}
          </template>
        </el-table-column>
        <el-table-column prop="submitTime" label="交卷时间" width="170" />
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">复核</el-button>
            <el-button link type="warning" @click="aiRegrade(row)">AI 重判</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination class="pager" background layout="total, prev, pager, next" :total="page.total"
                     v-model:current-page="query.page" v-model:page-size="query.size"
                     @current-change="load" />
    </el-card>

    <el-drawer v-model="drawerVisible" size="720px" title="答卷复核">
      <div v-if="detail" v-loading="detailLoading">
        <el-descriptions :column="3" border size="small">
          <el-descriptions-item label="记录号">{{ detail.recordId }}</el-descriptions-item>
          <el-descriptions-item label="状态">{{ statusText[detail.status] }}</el-descriptions-item>
          <el-descriptions-item label="总分">{{ detail.totalScore }}</el-descriptions-item>
          <el-descriptions-item label="客观题">{{ detail.objectiveScore }}</el-descriptions-item>
          <el-descriptions-item label="主观题">{{ detail.subjectiveScore }}</el-descriptions-item>
          <el-descriptions-item label="及格线">{{ detail.passScore }}</el-descriptions-item>
        </el-descriptions>

        <el-divider content-position="left">主观题复核（仅未判定的题目需要录入）</el-divider>
        <div v-for="a in subjectiveAnswers" :key="a.id" class="subjective">
          <p class="stem">{{ a.stem }}</p>
          <div class="line"><b>考生作答：</b>{{ a.answer || '未作答' }}</div>
          <div class="line"><b>参考答案：</b>{{ a.standardAnswer }}</div>
          <div class="line"><b>采分点：</b>{{ a.keywords || '—' }}</div>
          <div v-if="a.comment" class="line ai"><b>机器评语：</b>{{ a.comment }}</div>
          <div class="grade-row">
            <span>得分</span>
            <el-input-number v-model="gradeForm[a.id].score" :min="0" :max="a.fullScore" size="small" />
            <span class="full">满分 {{ a.fullScore }}</span>
            <el-input v-model="gradeForm[a.id].comment" size="small" placeholder="复核评语（可选）"
                      style="width: 260px" />
          </div>
        </div>

        <div class="drawer-actions">
          <el-button @click="drawerVisible = false">关闭</el-button>
          <el-button type="primary" :loading="saving" @click="submitManual">提交复核结果</el-button>
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api, downloadBlob } from '../api'

const statusText = { ONGOING: '作答中', SUBMITTED: '已交卷', GRADING: '待复核', FINISHED: '已完成' }
const statusType = { ONGOING: 'warning', SUBMITTED: 'info', GRADING: 'warning', FINISHED: 'success' }

const loading = ref(false)
const detailLoading = ref(false)
const saving = ref(false)
const drawerVisible = ref(false)
const page = reactive({ records: [], total: 0 })
const query = reactive({ page: 1, size: 10, status: 'GRADING', keyword: '' })
const detail = ref(null)
const gradeForm = reactive({})

const subjectiveAnswers = computed(() =>
  (detail.value?.answers || []).filter((a) => a.type === 'SHORT')
)

async function load() {
  loading.value = true
  try {
    const data = await api.gradingRecords({
      page: query.page,
      size: query.size,
      status: query.status || undefined,
      keyword: query.keyword || undefined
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

async function openDetail(row) {
  drawerVisible.value = true
  detailLoading.value = true
  try {
    detail.value = await api.gradingDetail(row.id)
    subjectiveAnswers.value.forEach((a) => {
      gradeForm[a.id] = { score: a.score ?? 0, comment: a.comment || '' }
    })
  } finally {
    detailLoading.value = false
  }
}

async function aiRegrade(row) {
  await ElMessageBox.confirm('将使用 AI 判卷服务重新评阅主观题（未配置大模型时使用规则引擎），确认继续？', 'AI 重判',
    { type: 'warning' })
  const summary = await api.aiRegrade(row.id)
  ElMessage.success(`重判完成，当前总分 ${summary.totalScore}`)
  await load()
}

async function submitManual() {
  const items = subjectiveAnswers.value.map((a) => ({
    answerId: a.id,
    score: gradeForm[a.id].score,
    comment: gradeForm[a.id].comment || undefined
  }))
  if (!items.length) {
    ElMessage.warning('本卷没有主观题')
    return
  }
  saving.value = true
  try {
    const summary = await api.manualGrade(detail.value.recordId, { items })
    ElMessage.success(`复核完成，总分 ${summary.totalScore}，状态 ${statusText[summary.status] || summary.status}`)
    drawerVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function exportRecords() {
  const res = await api.exportRecords()
  downloadBlob(res.data, '成绩明细.csv')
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
.filters {
  display: flex;
  gap: 8px;
}
.pager {
  margin-top: 14px;
  justify-content: flex-end;
}
.pass {
  color: #67c23a;
}
.fail {
  color: #f56c6c;
}
.subjective {
  border-bottom: 1px dashed #ebeef5;
  padding: 12px 0;
}
.stem {
  margin: 0 0 8px;
  line-height: 1.7;
  font-weight: 500;
}
.line {
  font-size: 13px;
  line-height: 1.9;
  color: #303133;
}
.ai {
  color: #e6a23c;
}
.grade-row {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 8px;
}
.full {
  color: #909399;
  font-size: 12px;
}
.drawer-actions {
  margin-top: 18px;
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}
</style>