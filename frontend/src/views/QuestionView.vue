<template>
  <div>
    <el-card shadow="never">
      <div class="toolbar">
        <div class="filters">
          <el-select v-model="query.categoryId" placeholder="全部分类" clearable style="width: 160px"
                     @change="reload">
            <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
          <el-select v-model="query.type" placeholder="全部题型" clearable style="width: 140px"
                     @change="reload">
            <el-option v-for="(label, key) in typeLabels" :key="key" :label="label" :value="key" />
          </el-select>
          <el-input v-model="query.keyword" placeholder="按题干关键字搜索" clearable style="width: 220px"
                    @keyup.enter="reload" />
          <el-button type="primary" @click="reload">查询</el-button>
        </div>
        <div>
          <el-button @click="downloadTemplate">下载导入模板</el-button>
          <el-button @click="importVisible = true">批量导入</el-button>
          <el-button type="primary" @click="openCreate">新增题目</el-button>
        </div>
      </div>

      <el-table :data="page.records" v-loading="loading" border stripe>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column label="题型" width="90">
          <template #default="{ row }">
            <el-tag size="small">{{ typeLabels[row.type] || row.type }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="stem" label="题干" min-width="320" show-overflow-tooltip />
        <el-table-column prop="categoryName" label="分类" width="120" />
        <el-table-column prop="answer" label="标准答案" width="130" show-overflow-tooltip />
        <el-table-column prop="difficulty" label="难度" width="80" />
        <el-table-column prop="score" label="分值" width="70" />
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination class="pager" background layout="total, sizes, prev, pager, next"
                     :total="page.total" v-model:current-page="query.page" v-model:page-size="query.size"
                     :page-sizes="[10, 20, 50]" @current-change="load" @size-change="reload" />
    </el-card>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑题目' : '新增题目'" width="760px" top="5vh">
      <el-form :model="form" label-width="90px">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="分类">
              <el-select v-model="form.categoryId" placeholder="请选择分类" style="width: 100%">
                <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="题型">
              <el-select v-model="form.type" style="width: 100%" @change="onTypeChange">
                <el-option v-for="(label, key) in typeLabels" :key="key" :label="label" :value="key" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="题干">
          <el-input v-model="form.stem" type="textarea" :rows="3" maxlength="1000" show-word-limit />
        </el-form-item>

        <el-form-item v-if="needOptions" label="选项">
          <div class="options">
            <div v-for="(opt, idx) in form.options" :key="idx" class="option-row">
              <span class="key">{{ opt.key }}</span>
              <el-input v-model="opt.content" placeholder="选项内容" />
              <el-button link type="danger" @click="removeOption(idx)">删除</el-button>
            </div>
            <el-button size="small" @click="addOption" :disabled="form.options.length >= 8">添加选项</el-button>
          </div>
        </el-form-item>

        <el-form-item label="标准答案">
          <el-radio-group v-if="form.type === 'SINGLE'" v-model="form.answer">
            <el-radio v-for="opt in form.options" :key="opt.key" :value="opt.key">{{ opt.key }}</el-radio>
          </el-radio-group>
          <el-checkbox-group v-else-if="form.type === 'MULTIPLE'" v-model="multipleAnswer">
            <el-checkbox v-for="opt in form.options" :key="opt.key" :value="opt.key">{{ opt.key }}</el-checkbox>
          </el-checkbox-group>
          <el-radio-group v-else-if="form.type === 'JUDGE'" v-model="form.answer">
            <el-radio value="T">正确</el-radio>
            <el-radio value="F">错误</el-radio>
          </el-radio-group>
          <el-input v-else-if="form.type === 'FILL'" v-model="form.answer"
                    placeholder="多个空用竖线分隔，如：封装|继承" />
          <el-input v-else v-model="form.answer" type="textarea" :rows="2" placeholder="参考答案（简答题）" />
        </el-form-item>

        <el-form-item v-if="form.type === 'SHORT'" label="采分点">
          <el-input v-model="form.keywords" placeholder="逗号分隔，如：封装,继承,多态；命中越多得分越高" />
        </el-form-item>

        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="难度">
              <el-rate v-model="form.difficulty" :max="5" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="分值">
              <el-input-number v-model="form.score" :min="1" :max="100" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-form-item label="解析">
          <el-input v-model="form.analysis" type="textarea" :rows="2" maxlength="1000" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="importVisible" title="批量导入题目" width="520px">
      <el-alert type="info" :closable="false" show-icon
                title="支持 .xlsx 与 .csv，格式与导入模板一致；系统按规范化题干自动去重。" />
      <el-form label-width="90px" style="margin-top: 14px">
        <el-form-item label="默认分类">
          <el-select v-model="importCategoryId" clearable placeholder="模板未填分类时使用" style="width: 100%">
            <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="选择文件">
          <input type="file" accept=".xlsx,.csv" @change="onFileChange" />
        </el-form-item>
      </el-form>
      <div v-if="importResult" class="import-result">
        <p>总行数：{{ importResult.total }}　成功：{{ importResult.success }}</p>
        <p>重复拦截：{{ importResult.duplicate }}　失败：{{ importResult.failed }}</p>
        <p>服务端耗时：{{ importResult.costMillis }} ms</p>
        <p v-if="importResult.errors?.length" class="err">
          失败详情：{{ importResult.errors.slice(0, 5).join('；') }}
        </p>
      </div>
      <template #footer>
        <el-button @click="importVisible = false">关闭</el-button>
        <el-button type="primary" :loading="importing" @click="handleImport">开始导入</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api, downloadBlob } from '../api'

const typeLabels = {
  SINGLE: '单选题',
  MULTIPLE: '多选题',
  JUDGE: '判断题',
  FILL: '填空题',
  SHORT: '简答题'
}

const categories = ref([])
const loading = ref(false)
const saving = ref(false)
const importing = ref(false)
const dialogVisible = ref(false)
const importVisible = ref(false)
const importCategoryId = ref(null)
const importFile = ref(null)
const importResult = ref(null)
const page = reactive({ records: [], total: 0 })
const query = reactive({ page: 1, size: 10, categoryId: null, type: null, keyword: '' })
const form = reactive({
  id: null,
  categoryId: null,
  type: 'SINGLE',
  stem: '',
  options: [],
  answer: '',
  analysis: '',
  keywords: '',
  difficulty: 2,
  score: 5
})

const multipleAnswer = ref([])
const needOptions = computed(() => ['SINGLE', 'MULTIPLE'].includes(form.type))

watch(multipleAnswer, (val) => {
  if (form.type === 'MULTIPLE') {
    form.answer = [...val].sort().join(',')
  }
})

async function loadCategories() {
  categories.value = await api.categories()
}

async function load() {
  loading.value = true
  try {
    const data = await api.questions({
      page: query.page,
      size: query.size,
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
  query.page = 1
  load()
}

function resetForm() {
  Object.assign(form, {
    id: null,
    categoryId: categories.value[0]?.id || null,
    type: 'SINGLE',
    stem: '',
    options: [
      { key: 'A', content: '' },
      { key: 'B', content: '' },
      { key: 'C', content: '' },
      { key: 'D', content: '' }
    ],
    answer: '',
    analysis: '',
    keywords: '',
    difficulty: 2,
    score: 5
  })
  multipleAnswer.value = []
}

function openCreate() {
  resetForm()
  dialogVisible.value = true
}

function openEdit(row) {
  resetForm()
  const options = row.options ? JSON.parse(row.options) : []
  Object.assign(form, {
    id: row.id,
    categoryId: row.categoryId,
    type: row.type,
    stem: row.stem,
    options,
    answer: row.answer,
    analysis: row.analysis || '',
    keywords: row.keywords || '',
    difficulty: row.difficulty || 2,
    score: row.score
  })
  multipleAnswer.value = row.type === 'MULTIPLE' ? row.answer.split(',') : []
  dialogVisible.value = true
}

function onTypeChange() {
  if (!needOptions.value) {
    form.options = []
  } else if (form.options.length < 2) {
    form.options = [
      { key: 'A', content: '' },
      { key: 'B', content: '' }
    ]
  }
  form.answer = ''
  multipleAnswer.value = []
}

function addOption() {
  const key = String.fromCharCode(65 + form.options.length)
  form.options.push({ key, content: '' })
}

function removeOption(idx) {
  form.options.splice(idx, 1)
  form.options.forEach((opt, i) => { opt.key = String.fromCharCode(65 + i) })
}

function buildPayload() {
  return {
    categoryId: form.categoryId,
    type: form.type,
    stem: form.stem.trim(),
    options: needOptions.value ? form.options.filter((o) => o.content.trim()) : undefined,
    answer: form.answer,
    analysis: form.analysis || undefined,
    keywords: form.keywords || undefined,
    difficulty: form.difficulty,
    score: form.score
  }
}

async function handleSave() {
  if (!form.categoryId) {
    ElMessage.warning('请选择分类')
    return
  }
  if (!form.stem.trim() || !form.answer) {
    ElMessage.warning('题干与标准答案不能为空')
    return
  }
  saving.value = true
  try {
    const payload = buildPayload()
    if (form.id) {
      await api.updateQuestion(form.id, payload)
    } else {
      await api.createQuestion(payload)
    }
    ElMessage.success('保存成功')
    dialogVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function handleDelete(row) {
  await ElMessageBox.confirm(`确认删除题目 #${row.id}？`, '提示', { type: 'warning' })
  await api.deleteQuestion(row.id)
  ElMessage.success('删除成功')
  await load()
}

async function downloadTemplate() {
  const res = await api.questionTemplate()
  downloadBlob(res.data, '题目导入模板.xlsx')
}

function onFileChange(event) {
  importFile.value = event.target.files[0] || null
}

async function handleImport() {
  if (!importFile.value) {
    ElMessage.warning('请先选择文件')
    return
  }
  const formData = new FormData()
  formData.append('file', importFile.value)
  if (importCategoryId.value) {
    formData.append('defaultCategoryId', importCategoryId.value)
  }
  importing.value = true
  try {
    importResult.value = await api.importQuestions(formData)
    ElMessage.success('导入完成')
    await load()
  } finally {
    importing.value = false
  }
}

onMounted(async () => {
  await loadCategories()
  await load()
})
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
  flex-wrap: wrap;
}
.pager {
  margin-top: 14px;
  justify-content: flex-end;
}
.options {
  width: 100%;
}
.option-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
}
.key {
  width: 20px;
  font-weight: 600;
}
.import-result {
  margin-top: 12px;
  font-size: 13px;
  color: #606266;
  line-height: 1.9;
}
.import-result p {
  margin: 0;
}
.err {
  color: #f56c6c;
}
</style>