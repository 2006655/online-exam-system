<template>
  <div>
    <el-card shadow="never">
      <div class="toolbar">
        <span class="title">我的考试记录</span>
        <el-button @click="load">刷新</el-button>
      </div>

      <el-table :data="page.records" v-loading="loading" border stripe>
        <el-table-column prop="id" label="记录号" width="90" />
        <el-table-column prop="paperTitle" label="考试名称" min-width="220" show-overflow-tooltip />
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
        <el-table-column prop="passScore" label="及格分" width="90" />
        <el-table-column label="用时" width="100">
          <template #default="{ row }">
            {{ row.durationSeconds ? Math.round(row.durationSeconds / 60) + ' 分钟' : '—' }}
          </template>
        </el-table-column>
        <el-table-column prop="submitTime" label="交卷时间" width="170" />
        <el-table-column label="操作" width="110" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" :disabled="row.status === 'ONGOING'" @click="viewResult(row)">
              成绩详情
            </el-button>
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
import { api } from '../api'

const router = useRouter()
const loading = ref(false)
const page = reactive({ records: [], total: 0 })
const query = reactive({ page: 1, size: 10 })
const statusText = { ONGOING: '作答中', SUBMITTED: '已交卷', GRADING: '待复核', FINISHED: '已完成' }
const statusType = { ONGOING: 'warning', SUBMITTED: 'info', GRADING: 'warning', FINISHED: 'success' }

async function load() {
  loading.value = true
  try {
    const data = await api.myRecords({ page: query.page, size: query.size })
    page.records = data.records
    page.total = data.total
  } finally {
    loading.value = false
  }
}

function viewResult(row) {
  router.push(`/records/${row.id}/result`)
}

onMounted(load)
</script>

<style scoped>
.toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 14px;
}
.title {
  font-weight: 600;
}
.pass {
  color: #67c23a;
}
.fail {
  color: #f56c6c;
}
.pager {
  margin-top: 14px;
  justify-content: flex-end;
}
</style>