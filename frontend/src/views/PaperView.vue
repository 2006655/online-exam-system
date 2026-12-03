<template>
  <div>
    <el-card shadow="never">
      <div class="toolbar">
        <div class="filters">
          <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 140px" @change="reload">
            <el-option label="草稿" value="DRAFT" />
            <el-option label="已发布" value="PUBLISHED" />
            <el-option label="已结束" value="CLOSED" />
          </el-select>
          <el-input v-model="query.keyword" placeholder="按试卷标题搜索" clearable style="width: 220px"
                    @keyup.enter="reload" />
          <el-button type="primary" @click="reload">查询</el-button>
        </div>
        <el-button type="primary" @click="router.push('/papers/compose')">新建试卷</el-button>
      </div>

      <el-table :data="page.records" v-loading="loading" border stripe>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="title" label="试卷标题" min-width="220" show-overflow-tooltip />
        <el-table-column prop="questionCount" label="题量" width="70" />
        <el-table-column prop="totalScore" label="总分" width="70" />
        <el-table-column prop="passScore" label="及格分" width="80" />
        <el-table-column prop="durationMinutes" label="时长(分)" width="90" />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="statusType[row.status]" size="small">{{ statusText[row.status] }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="startTime" label="开始时间" width="170" />
        <el-table-column prop="endTime" label="结束时间" width="170" />
        <el-table-column label="操作" width="230" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="showDetail(row)">查看</el-button>
            <el-button v-if="row.status === 'DRAFT'" link type="success" @click="changeStatus(row, 'publish')">
              发布
            </el-button>
            <el-button v-if="row.status === 'PUBLISHED'" link type="warning" @click="changeStatus(row, 'close')">
              结束
            </el-button>
            <el-button v-if="row.status === 'DRAFT'" link type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination class="pager" background layout="total, prev, pager, next" :total="page.total"
                     v-model:current-page="query.page" v-model:page-size="query.size"
                     @current-change="load" />
    </el-card>

    <el-drawer v-model="detailVisible" size="640px" :title="detail?.title || '试卷详情'">
      <div v-if="detail" class="detail">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="题量">{{ detail.questionCount }}</el-descriptions-item>
          <el-descriptions-item label="总分">{{ detail.totalScore }}</el-descriptions-item>
          <el-descriptions-item label="及格分">{{ detail.passScore }}</el-descriptions-item>
          <el-descriptions-item label="时长">{{ detail.durationMinutes }} 分钟</el-descriptions-item>
          <el-descriptions-item label="状态">{{ statusText[detail.status] }}</el-descriptions-item>
          <el-descriptions-item label="说明">{{ detail.description || '—' }}</el-descriptions-item>
        </el-descriptions>
        <el-divider content-position="left">题目清单</el-divider>
        <div v-for="(q, idx) in detail.questions" :key="q.questionId" class="question">
          <div class="q-head">
            <span class="q-no">{{ idx + 1 }}.</span>
            <el-tag size="small">{{ typeLabels[q.type] || q.type }}</el-tag>
            <span class="q-score">{{ q.itemScore }} 分</span>
          </div>
          <p class="q-stem">{{ q.stem }}</p>
          <p class="q-answer">标准答案：{{ q.answer }}</p>
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'

const router = useRouter()
const statusText = { DRAFT: '草稿', PUBLISHED: '已发布', CLOSED: '已结束' }
const statusType = { DRAFT: 'info', PUBLISHED: 'success', CLOSED: 'warning' }
const typeLabels = {
  SINGLE: '单选题', MULTIPLE: '多选题', JUDGE: '判断题', FILL: '填空题', SHORT: '简答题'
}

const loading = ref(false)
const page = reactive({ records: [], total: 0 })
const query = reactive({ page: 1, size: 10, status: null, keyword: '' })
const detailVisible = ref(false)
const detail = ref(null)

async function load() {
  loading.value = true
  try {
    const data = await api.papers({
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

async function showDetail(row) {
  detail.value = await api.paper(row.id)
  detailVisible.value = true
}

async function changeStatus(row, action) {
  const label = action === 'publish' ? '发布' : '结束'
  await ElMessageBox.confirm(`确认${label}试卷“${row.title}”？`, '提示', { type: 'warning' })
  if (action === 'publish') {
    await api.publishPaper(row.id)
  } else {
    await api.closePaper(row.id)
  }
  ElMessage.success(`${label}成功`)
  await load()
}

async function handleDelete(row) {
  await ElMessageBox.confirm(`确认删除试卷“${row.title}”？`, '提示', { type: 'warning' })
  await api.deletePaper(row.id)
  ElMessage.success('删除成功')
  await load()
}

onMounted(load)
</script>

<style scoped>
.toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  margin-bottom: 14px;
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
.question {
  border-bottom: 1px dashed #ebeef5;
  padding: 10px 0;
}
.q-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;
}
.q-no {
  font-weight: 600;
}
.q-score {
  color: #909399;
  font-size: 12px;
}
.q-stem {
  margin: 0 0 4px;
  line-height: 1.7;
}
.q-answer {
  margin: 0;
  color: #67c23a;
  font-size: 13px;
}
</style>