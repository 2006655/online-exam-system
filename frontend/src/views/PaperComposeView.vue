<template>
  <div>
    <el-card shadow="never">
      <el-tabs v-model="mode">
        <el-tab-pane label="手动组卷" name="manual">
          <el-form :model="base" label-width="90px" class="base-form">
            <el-row :gutter="12">
              <el-col :span="12">
                <el-form-item label="试卷标题">
                  <el-input v-model="base.title" maxlength="100" placeholder="如：Java 程序设计期中考试" />
                </el-form-item>
              </el-col>
              <el-col :span="6">
                <el-form-item label="时长(分)">
                  <el-input-number v-model="base.durationMinutes" :min="1" :max="600" />
                </el-form-item>
              </el-col>
              <el-col :span="6">
                <el-form-item label="及格分">
                  <el-input-number v-model="base.passScore" :min="1" :max="1000" />
                </el-form-item>
              </el-col>
            </el-row>
            <el-row :gutter="12">
              <el-col :span="12">
                <el-form-item label="开始时间">
                  <el-date-picker v-model="base.startTime" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss"
                                  placeholder="留空表示不限制" style="width: 100%" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="结束时间">
                  <el-date-picker v-model="base.endTime" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss"
                                  placeholder="留空表示不限制" style="width: 100%" />
                </el-form-item>
              </el-col>
            </el-row>
            <el-form-item label="试卷说明">
              <el-input v-model="base.description" type="textarea" :rows="2" maxlength="500" />
            </el-form-item>
          </el-form>

          <el-divider content-position="left">选择题目（默认按题目分值计入，可逐题调整）</el-divider>
          <div class="filters">
            <el-select v-model="query.categoryId" placeholder="全部分类" clearable style="width: 160px" @change="reload">
              <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
            </el-select>
            <el-select v-model="query.type" placeholder="全部题型" clearable style="width: 140px" @change="reload">
              <el-option v-for="(label, key) in typeLabels" :key="key" :label="label" :value="key" />
            </el-select>
            <el-input v-model="query.keyword" placeholder="题干关键字" clearable style="width: 200px"
                      @keyup.enter="reload" />
            <el-button type="primary" @click="reload">查询</el-button>
          </div>

          <el-table :data="page.records" v-loading="loading" border height="360"
                    @selection-change="onSelectionChange" ref="tableRef" row-key="id">
            <el-table-column type="selection" width="45" reserve-selection />
            <el-table-column prop="id" label="ID" width="70" />
            <el-table-column label="题型" width="90">
              <template #default="{ row }">
                <el-tag size="small">{{ typeLabels[row.type] }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="stem" label="题干" min-width="280" show-overflow-tooltip />
            <el-table-column prop="categoryName" label="分类" width="110" />
            <el-table-column prop="score" label="默认分值" width="90" />
          </el-table>

          <el-divider content-position="left">
            已选 {{ selected.length }} 题，合计 {{ totalScore }} 分
          </el-divider>
          <el-table :data="selected" border size="small" max-height="240">
            <el-table-column label="序号" width="70">
              <template #default="{ $index }">{{ $index + 1 }}</template>
            </el-table-column>
            <el-table-column prop="stem" label="题干" min-width="300" show-overflow-tooltip />
            <el-table-column label="分值" width="150">
              <template #default="{ row }">
                <el-input-number v-model="row.itemScore" :min="1" :max="100" size="small" />
              </template>
            </el-table-column>
            <el-table-column label="操作" width="90">
              <template #default="{ row }">
                <el-button link type="danger" @click="removeSelected(row.id)">移除</el-button>
              </template>
            </el-table-column>
          </el-table>

          <div class="actions">
            <el-button @click="router.push('/papers')">返回列表</el-button>
            <el-button type="primary" :loading="saving" @click="submitManual">保存为草稿</el-button>
          </div>
        </el-tab-pane>

        <el-tab-pane label="智能组卷（按规则随机抽题）" name="random">
          <el-form :model="base" label-width="90px" class="base-form">
            <el-row :gutter="12">
              <el-col :span="12">
                <el-form-item label="试卷标题">
                  <el-input v-model="base.title" maxlength="100" placeholder="如：计算机网络随堂测验" />
                </el-form-item>
              </el-col>
              <el-col :span="6">
                <el-form-item label="时长(分)">
                  <el-input-number v-model="base.durationMinutes" :min="1" :max="600" />
                </el-form-item>
              </el-col>
              <el-col :span="6">
                <el-form-item label="及格分">
                  <el-input-number v-model="base.passScore" :min="1" :max="1000" />
                </el-form-item>
              </el-col>
            </el-row>
            <el-form-item label="试卷说明">
              <el-input v-model="base.description" type="textarea" :rows="2" maxlength="500" />
            </el-form-item>
          </el-form>

          <el-divider content-position="left">抽题规则</el-divider>
          <el-table :data="rules" border size="small">
            <el-table-column label="分类" min-width="180">
              <template #default="{ row }">
                <el-select v-model="row.categoryId" placeholder="选择分类" size="small">
                  <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="题型" width="140">
              <template #default="{ row }">
                <el-select v-model="row.type" size="small">
                  <el-option v-for="(label, key) in typeLabels" :key="key" :label="label" :value="key" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="抽题数量" width="130">
              <template #default="{ row }">
                <el-input-number v-model="row.count" :min="1" :max="100" size="small" />
              </template>
            </el-table-column>
            <el-table-column label="每题分值" width="130">
              <template #default="{ row }">
                <el-input-number v-model="row.score" :min="1" :max="100" size="small" />
              </template>
            </el-table-column>
            <el-table-column label="小计" width="90">
              <template #default="{ row }">{{ row.count * row.score }}</template>
            </el-table-column>
            <el-table-column label="操作" width="80">
              <template #default="{ $index }">
                <el-button link type="danger" @click="rules.splice($index, 1)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
          <div class="rule-actions">
            <el-button size="small" @click="addRule">添加规则</el-button>
            <span class="hint">合计 {{ randomTotalScore }} 分；题库中同分类同题型题量不足时服务端会拒绝组卷并返回缺口信息。</span>
          </div>

          <div class="actions">
            <el-button @click="router.push('/papers')">返回列表</el-button>
            <el-button type="primary" :loading="saving" @click="submitRandom">智能组卷</el-button>
          </div>
        </el-tab-pane>
      </el-tabs>
    </el-card>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { api } from '../api'

const router = useRouter()
const typeLabels = {
  SINGLE: '单选题', MULTIPLE: '多选题', JUDGE: '判断题', FILL: '填空题', SHORT: '简答题'
}

const mode = ref('manual')
const categories = ref([])
const loading = ref(false)
const saving = ref(false)
const tableRef = ref(null)
const page = reactive({ records: [], total: 0 })
const query = reactive({ page: 1, size: 50, categoryId: null, type: null, keyword: '' })
const base = reactive({
  title: '',
  description: '',
  durationMinutes: 60,
  passScore: 60,
  startTime: null,
  endTime: null
})
const selected = ref([])
const rules = ref([
  { categoryId: null, type: 'SINGLE', count: 10, score: 4 },
  { categoryId: null, type: 'JUDGE', count: 5, score: 2 }
])

const totalScore = computed(() => selected.value.reduce((sum, item) => sum + (item.itemScore || 0), 0))
const randomTotalScore = computed(() => rules.value.reduce((sum, r) => sum + r.count * r.score, 0))

async function loadCategories() {
  categories.value = await api.categories()
}

async function load() {
  loading.value = true
  try {
    const data = await api.questions({
      page: 1,
      size: 200,
      categoryId: query.categoryId || undefined,
      type: query.type || undefined,
      keyword: query.keyword || undefined
    })
    page.records = data.records
    page.total = data.total
  } finally {
    loading.value = false
  }
}

function reload() {
  load()
}

function onSelectionChange(rows) {
  const kept = selected.value.filter((item) => rows.some((r) => r.id === item.id))
  const added = rows
    .filter((r) => !selected.value.some((item) => item.id === r.id))
    .map((r) => ({ id: r.id, stem: r.stem, itemScore: r.score }))
  selected.value = [...kept, ...added]
}

function addRule() {
  rules.value.push({ categoryId: categories.value[0]?.id || null, type: 'SINGLE', count: 5, score: 2 })
}

function removeSelected(id) {
  selected.value = selected.value.filter((item) => item.id !== id)
  const row = page.records.find((r) => r.id === id)
  if (row && tableRef.value) {
    tableRef.value.toggleRowSelection(row, false)
  }
}

function checkBase() {
  if (!base.title.trim()) {
    ElMessage.warning('请填写试卷标题')
    return false
  }
  if (base.startTime && base.endTime && base.startTime >= base.endTime) {
    ElMessage.warning('结束时间必须晚于开始时间')
    return false
  }
  return true
}

async function submitManual() {
  if (!checkBase()) return
  if (!selected.value.length) {
    ElMessage.warning('请至少选择一道题')
    return
  }
  saving.value = true
  try {
    await api.composePaper({
      ...base,
      title: base.title.trim(),
      questions: selected.value.map((item, index) => ({
        questionId: item.id,
        score: item.itemScore,
        sortNo: index + 1
      }))
    })
    ElMessage.success('试卷已保存为草稿，可在试卷管理中发布')
    router.push('/papers')
  } finally {
    saving.value = false
  }
}

async function submitRandom() {
  if (!checkBase()) return
  const invalid = rules.value.find((r) => !r.categoryId)
  if (invalid) {
    ElMessage.warning('每条规则都必须选择分类')
    return
  }
  if (!rules.value.length) {
    ElMessage.warning('请至少添加一条抽题规则')
    return
  }
  saving.value = true
  try {
    await api.randomPaper({ ...base, title: base.title.trim(), rules: rules.value })
    ElMessage.success('智能组卷完成，草稿已生成')
    router.push('/papers')
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  await loadCategories()
  rules.value.forEach((r) => { r.categoryId = categories.value[0]?.id || null })
  await load()
})
</script>

<style scoped>
.base-form {
  max-width: 1000px;
}
.filters {
  display: flex;
  gap: 8px;
  margin-bottom: 12px;
}
.rule-actions {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 10px;
}
.hint {
  color: #909399;
  font-size: 12px;
}
.actions {
  margin-top: 18px;
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}
</style>