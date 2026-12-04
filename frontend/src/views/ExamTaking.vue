<template>
  <div class="exam-shell" v-loading="loading">
    <header class="exam-header">
      <div class="left">
        <span class="title">{{ session.paperTitle }}</span>
        <el-tag size="small" type="info">共 {{ questions.length }} 题 · 满分 {{ session.totalScore }} 分</el-tag>
      </div>
      <div class="right">
        <span class="answered">已答 {{ answeredCount }} / {{ questions.length }}</span>
        <span class="clock" :class="{ danger: remaining <= 300 }">{{ clockText }}</span>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">交卷</el-button>
      </div>
    </header>

    <div class="exam-body">
      <main class="paper">
        <div v-for="(q, idx) in questions" :key="q.questionId" class="question" :id="`q-${q.questionId}`">
          <div class="q-head">
            <span class="q-no">{{ idx + 1 }}</span>
            <el-tag size="small">{{ typeLabels[q.type] || q.type }}</el-tag>
            <span class="q-score">{{ q.itemScore }} 分</span>
          </div>
          <p class="q-stem">{{ q.stem }}</p>
          <el-image v-if="q.imageUrl" :src="q.imageUrl" fit="contain" class="q-image" />

          <div v-if="q.type === 'SINGLE'" class="q-body">
            <el-radio-group v-model="answers[q.questionId]">
              <el-radio v-for="opt in parseOptions(q.options)" :key="opt.key" :value="opt.key" class="opt">
                {{ opt.key }}. {{ opt.content }}
              </el-radio>
            </el-radio-group>
          </div>
          <div v-else-if="q.type === 'MULTIPLE'" class="q-body">
            <el-checkbox-group v-model="multiAnswers[q.questionId]">
              <el-checkbox v-for="opt in parseOptions(q.options)" :key="opt.key" :value="opt.key" class="opt">
                {{ opt.key }}. {{ opt.content }}
              </el-checkbox>
            </el-checkbox-group>
          </div>
          <div v-else-if="q.type === 'JUDGE'" class="q-body">
            <el-radio-group v-model="answers[q.questionId]">
              <el-radio value="T">正确</el-radio>
              <el-radio value="F">错误</el-radio>
            </el-radio-group>
          </div>
          <div v-else-if="q.type === 'FILL'" class="q-body">
            <el-input v-model="answers[q.questionId]" placeholder="多个空用竖线分隔，如：封装|继承" />
          </div>
          <div v-else class="q-body">
            <el-input v-model="answers[q.questionId]" type="textarea" :rows="5"
                      placeholder="请分点作答，命中采分点越多得分越高" />
          </div>
        </div>
      </main>

      <aside class="card-panel">
        <h4>答题卡</h4>
        <div class="cards">
          <button v-for="(q, idx) in questions" :key="q.questionId" class="card"
                  :class="{ done: isAnswered(q.questionId) }" @click="goto(q.questionId)">
            {{ idx + 1 }}
          </button>
        </div>
        <div class="legend">
          <span><i class="dot done"></i>已作答</span>
          <span><i class="dot"></i>未作答</span>
        </div>
        <el-button class="submit-btn" type="primary" :loading="submitting" @click="handleSubmit">
          交卷并自动判分
        </el-button>
        <p class="tip">系统每 5 秒自动暂存答案，掉线后重新进入可继续作答。</p>
      </aside>
    </div>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter, onBeforeRouteLeave } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'

const typeLabels = {
  SINGLE: '单选题', MULTIPLE: '多选题', JUDGE: '判断题', FILL: '填空题', SHORT: '简答题'
}

const route = useRoute()
const router = useRouter()
const recordId = Number(route.params.recordId)
const loading = ref(false)
const submitting = ref(false)
const session = ref({})
const questions = ref([])
const answers = reactive({})
const multiAnswers = reactive({})
const remaining = ref(0)
let timer = null
let saveTimer = null
let submitted = false
const lastSaved = {}

const clockText = computed(() => {
  const total = Math.max(remaining.value, 0)
  const h = String(Math.floor(total / 3600)).padStart(2, '0')
  const m = String(Math.floor((total % 3600) / 60)).padStart(2, '0')
  const s = String(total % 60).padStart(2, '0')
  return `${h}:${m}:${s}`
})

const answeredCount = computed(() => questions.value.filter((q) => isAnswered(q.questionId)).length)

function parseOptions(json) {
  if (!json) return []
  try {
    return JSON.parse(json)
  } catch (e) {
    return []
  }
}

function isAnswered(questionId) {
  const val = answers[questionId]
  return val !== undefined && val !== null && String(val).trim() !== ''
}

function goto(questionId) {
  const el = document.getElementById(`q-${questionId}`)
  if (el) {
    el.scrollIntoView({ behavior: 'smooth', block: 'start' })
  }
}

async function load() {
  loading.value = true
  try {
    const data = await api.resumeExam(recordId)
    session.value = data
    questions.value = data.questions || []
    remaining.value = data.remainingSeconds || 0
    const saved = data.answers || {}
    questions.value.forEach((q) => {
      const val = saved[q.questionId] ?? saved[String(q.questionId)]
      if (q.type === 'MULTIPLE') {
        multiAnswers[q.questionId] = val ? String(val).split(',').filter(Boolean) : []
      } else {
        answers[q.questionId] = val || ''
      }
      if (val) {
        lastSaved[q.questionId] = String(val)
      }
    })
    startTimer()
    scheduleSave()
  } finally {
    loading.value = false
  }
}

function startTimer() {
  timer = setInterval(() => {
    remaining.value -= 1
    if (remaining.value <= 0) {
      clearInterval(timer)
      autoSubmit()
    }
  }, 1000)
}

function collect() {
  const list = []
  questions.value.forEach((q) => {
    let value = answers[q.questionId]
    if (q.type === 'MULTIPLE') {
      const arr = multiAnswers[q.questionId] || []
      value = [...arr].sort().join(',')
    }
    if (value !== undefined && value !== null && String(value).trim() !== '') {
      list.push({ questionId: q.questionId, answer: String(value).trim() })
    }
  })
  return list
}

function scheduleSave() {
  saveTimer = setInterval(async () => {
    if (submitted) return
    const list = collect().filter((item) => lastSaved[item.questionId] !== item.answer)
    for (const item of list) {
      try {
        await api.saveAnswer(recordId, item)
        lastSaved[item.questionId] = item.answer
      } catch (e) {
        return
      }
    }
  }, 5000)
}

async function doSubmit() {
  submitting.value = true
  try {
    const summary = await api.submitExam({ recordId, answers: collect() })
    submitted = true
    clearInterval(timer)
    clearInterval(saveTimer)
    ElMessage.success(`交卷成功，得分 ${summary.totalScore} 分`)
    router.replace(`/records/${recordId}/result`)
  } finally {
    submitting.value = false
  }
}

async function handleSubmit() {
  const left = questions.value.length - answeredCount.value
  const text = left > 0 ? `还有 ${left} 题未作答，确认交卷？` : '确认交卷？交卷后不可修改。'
  try {
    await ElMessageBox.confirm(text, '确认交卷', { type: 'warning', confirmButtonText: '确认交卷' })
  } catch (e) {
    return
  }
  await doSubmit()
}

async function autoSubmit() {
  ElMessage.warning('考试时间已到，系统自动交卷')
  await doSubmit()
}

onBeforeRouteLeave(async () => {
  if (submitted) return true
  try {
    await ElMessageBox.confirm('离开后计时继续，可稍后重新进入继续作答。确认离开？', '提示', { type: 'warning' })
    return true
  } catch (e) {
    return false
  }
})

function beforeUnload(event) {
  if (!submitted) {
    event.preventDefault()
    event.returnValue = ''
  }
}

onMounted(() => {
  window.addEventListener('beforeunload', beforeUnload)
  load()
})

onBeforeUnmount(() => {
  clearInterval(timer)
  clearInterval(saveTimer)
  window.removeEventListener('beforeunload', beforeUnload)
})
</script>

<style scoped>
.exam-shell {
  min-height: 100vh;
  background: #f4f6f8;
}
.exam-header {
  position: sticky;
  top: 0;
  z-index: 10;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 24px;
  background: #fff;
  box-shadow: 0 1px 6px rgba(0, 0, 0, 0.08);
}
.left {
  display: flex;
  align-items: center;
  gap: 12px;
}
.title {
  font-size: 17px;
  font-weight: 600;
}
.right {
  display: flex;
  align-items: center;
  gap: 16px;
}
.answered {
  color: #606266;
  font-size: 13px;
}
.clock {
  font-family: Consolas, Monaco, monospace;
  font-size: 18px;
  font-weight: 600;
  color: #409eff;
}
.clock.danger {
  color: #f56c6c;
}
.exam-body {
  display: flex;
  gap: 16px;
  padding: 16px 24px 40px;
  align-items: flex-start;
}
.paper {
  flex: 1;
  min-width: 0;
}
.question {
  background: #fff;
  border-radius: 6px;
  padding: 18px 20px;
  margin-bottom: 14px;
}
.q-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 10px;
}
.q-no {
  width: 24px;
  height: 24px;
  border-radius: 50%;
  background: #409eff;
  color: #fff;
  font-size: 13px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}
.q-score {
  color: #909399;
  font-size: 12px;
}
.q-stem {
  font-size: 15px;
  line-height: 1.8;
  margin: 0 0 12px;
}
.q-image {
  max-width: 100%;
  margin-bottom: 10px;
}
.q-body {
  display: flex;
  flex-direction: column;
}
.opt {
  display: flex;
  margin-bottom: 8px;
}
.card-panel {
  position: sticky;
  top: 76px;
  width: 240px;
  background: #fff;
  border-radius: 6px;
  padding: 16px;
}
.card-panel h4 {
  margin: 0 0 12px;
}
.cards {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 8px;
}
.card {
  height: 32px;
  border: 1px solid #dcdfe6;
  border-radius: 4px;
  background: #fff;
  cursor: pointer;
  font-size: 13px;
}
.card.done {
  background: #409eff;
  border-color: #409eff;
  color: #fff;
}
.legend {
  display: flex;
  gap: 14px;
  margin: 12px 0;
  font-size: 12px;
  color: #909399;
}
.dot {
  display: inline-block;
  width: 10px;
  height: 10px;
  border: 1px solid #dcdfe6;
  border-radius: 2px;
  margin-right: 4px;
}
.dot.done {
  background: #409eff;
  border-color: #409eff;
}
.submit-btn {
  width: 100%;
}
.tip {
  color: #909399;
  font-size: 12px;
  line-height: 1.6;
  margin: 10px 0 0;
}
</style>