<template>
  <div>
    <el-row :gutter="14" class="cards">
      <el-col :span="6">
        <el-card shadow="never" class="stat-card">
          <div class="label">题库总量</div>
          <div class="value">{{ overview.questionCount ?? 0 }}</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="never" class="stat-card">
          <div class="label">试卷数量</div>
          <div class="value">{{ overview.paperCount ?? 0 }}</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="never" class="stat-card">
          <div class="label">考试人次</div>
          <div class="value">{{ overview.recordCount ?? 0 }}</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="never" class="stat-card">
          <div class="label">已判定作答数</div>
          <div class="value">{{ overview.answerCount ?? 0 }}</div>
        </el-card>
      </el-col>
    </el-row>

    <el-card shadow="never">
      <div class="toolbar">
        <span class="title">按考试聚合统计</span>
        <div class="filters">
          <el-button @click="exportStatistics">导出统计 CSV</el-button>
          <el-button @click="load">刷新</el-button>
        </div>
      </div>

      <el-table :data="page.records" v-loading="loading" border stripe>
        <el-table-column prop="paperId" label="考试ID" width="90" />
        <el-table-column prop="title" label="考试名称" min-width="200" show-overflow-tooltip />
        <el-table-column prop="totalScore" label="总分" width="80" />
        <el-table-column prop="passScore" label="及格分" width="80" />
        <el-table-column prop="recordCount" label="参考人数" width="100" />
        <el-table-column prop="finishedCount" label="已判卷" width="90" />
        <el-table-column prop="passCount" label="及格人数" width="100" />
        <el-table-column label="及格率" width="110">
          <template #default="{ row }">
            <el-progress :percentage="row.passRate || 0" :stroke-width="10" />
          </template>
        </el-table-column>
        <el-table-column prop="avgScore" label="平均分" width="90" />
        <el-table-column prop="maxScore" label="最高分" width="90" />
        <el-table-column prop="minScore" label="最低分" width="90" />
      </el-table>

      <el-pagination class="pager" background layout="total, prev, pager, next" :total="page.total"
                     v-model:current-page="query.page" v-model:page-size="query.size"
                     @current-change="load" />
      <p class="note">
        说明：聚合统计由 1 条 count + 1 条 GROUP BY 分页 SQL 完成，SQL 条数与参考人数无关；
        导出 CSV 使用 UTF-8 BOM，Excel 直接打开不乱码。
      </p>
    </el-card>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { api, downloadBlob } from '../api'

const loading = ref(false)
const overview = ref({})
const page = reactive({ records: [], total: 0 })
const query = reactive({ page: 1, size: 10 })

async function loadOverview() {
  overview.value = await api.overview()
}

async function load() {
  loading.value = true
  try {
    const data = await api.statistics({ page: query.page, size: query.size })
    page.records = data.records
    page.total = data.total
  } finally {
    loading.value = false
  }
}

async function exportStatistics() {
  const res = await api.exportStatistics()
  downloadBlob(res.data, '考试统计.csv')
}

onMounted(async () => {
  await loadOverview()
  await load()
})
</script>

<style scoped>
.cards {
  margin-bottom: 14px;
}
.stat-card {
  text-align: center;
}
.label {
  color: #909399;
  font-size: 13px;
}
.value {
  font-size: 28px;
  font-weight: 700;
  color: #409eff;
  margin-top: 6px;
}
.toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 14px;
}
.title {
  font-weight: 600;
}
.pager {
  margin-top: 14px;
  justify-content: flex-end;
}
.note {
  color: #909399;
  font-size: 12px;
  line-height: 1.8;
  margin: 10px 0 0;
}
</style>