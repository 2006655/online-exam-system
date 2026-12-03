<template>
  <div>
    <el-card shadow="never">
      <div class="toolbar">
        <span class="title">智能刷题</span>
        <div class="filters">
          <el-select v-model="query.categoryId" placeholder="全部分类" clearable style="width: 170px">
            <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
          <el-select v-model="query.type" placeholder="全部题型" clearable style="width: 130px">
            <el-option v-for="(label, value) in typeLabels" :key="value" :label="label" :value="value" />
          </el-select>
          <el-select v-model="query.count" style="width: 110px">
            <el-option v-for="n in [5, 10, 20]" :key="n" :label="`每组 ${n} 题`" :value="n" />
          </el-select>
          <el-switch v-model="query.wrongFirst" active-text="错题优先" />
          <el-button type="primary" :loading="loading" @click="loadQuestions">换一组</el-button>
        </div>
      </div>

      <div class="stats">
        <span>累计作答 <b>{{ stats.answered }}</b> 题</span>
        <span>答对 <b>{{ stats.correct }}</b> 题</span>
        <span>正确率 <b>{{ stats.accuracy }}%</b></span>
        <span>错题本 <b>{{ stats.wrongCount }}</b> 题</span>
        <el-tag v-if="query.wrongFirst" size="small" type="warning">错题优先已开启</el-tag>
      </div>
    </el-card>

    <el-empty v-if="!loading && !questions.length" description="当前筛选条件下没有可练习的题目" />

    <el-card v-for="(q, idx) in questions" :key="q.questionId" shadow="never" class="question">
      <div class="q-head">
        <span class="q-no">{{ idx + 1 }}</span>
        <el-tag size="small">{{ typeLabels[q.type] || q.type }}</el-tag>
        <el-tag v-if="q.fromWrongBook" size="small" type="danger">错题本</el-tag>
        <span class="q-score">{{ q.score }} 分 · 难度 {{ q.difficulty }}</span>
      </div>
      <p class="q-stem">{{ q.stem }}</p>

      <div class="q-body">
        <el-radio-group v-if="q.type === 'SINGLE'" v-model="answers[q.questionId]">
          <el-radio v-for="opt in parseOptions(q.options)" :key="opt.key" :value="opt.key" class="opt">
            {{ opt.key }}. {{ opt.content }}
          </el-radio>
        </el-radio-group>
        <el-checkbox-group v-else-if="q.type === 'MULTIPLE'" v-model="multiAnswers[q.questionId]">
          <el-checkbox v-for="opt in parseOptions(q.options)" :key="opt.key" :value="opt.key" class="opt">
            {{ opt.key }}. {{ opt.content }}
          </el-checkbox>
        </el-checkbox-group>
        <el-radio-group v-else-if="q.type === 'JUDGE'" v-model="answers[q.questionId]">
          <el-radio value="T">正确</el-radio>
          <el-radio value="F">错误</el-radio>
        </el-radio-group>
        <el-input v-else-if="q.type === 'FILL'" v-model="answers[q.questionId]"
                  placeholder="多个空用竖线分隔，如：封装|继承" />
        <el-input v-else v-model="answers[q.questionId]" type="textarea" :rows="4"
                  placeholder="按采分点分条作答，命中采分点即可得分" />
      </div>

      <div class="q-foot">
        <el-button type="primary" size="small" :loading="submitting[q.questionId]"
                   :disabled="!!feedback[q.questionId]" @click="submit(q)">
          提交作答
        </el-button>
        <div v-if="feedback[q.questionId]" class="feedback" :class="{ ok: feedback[q.questionId].correct }">
          <div class="line">
            <el-tag size="small" :type="feedback[q.questionId].correct ? 'success' : 'danger'">
              {{ feedback[q.questionId].correct ? '回答正确' : '回答错误' }}
            </el-tag>
            <span>得分 {{ feedback[q.questionId].score }} / {{ feedback[q.questionId].fullScore }}</span>
            <span class="comment">{{ feedback[q.questionId].comment }}</span>
          </div>
          <div class="line">
            <span class="label">标准答案：</span>
            <span>{{ feedback[q.questionId].correctAnswer }}</span>
          </div>
          <div v-if="feedback[q.questionId].analysis" class="line">
            <span class="label">解析：</span>
            <span>{{ feedback[q.questionId].analysis }}</span>
          </div>
        </div>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../api'

const typeLabels = {
  SINGLE: '单选题', MULTIPLE: '多选题', JUDGE: '判断题', FILL: '填空题', SHORT: '简答题'
}

const loading = ref(false)
const categories = ref([])
const questions = ref([])
const answers = reactive({})
const multiAnswers = reactive({})
const feedback = reactive({})
const submitting = reactive({})
const stats = reactive({ answered: 0, correct: 0, accuracy: 0, wrongCount: 0 })
const query = reactive({ categoryId: undefined, type: undefined, count: 5, wrongFirst: true })

function parseOptions(json) {
  if (!json) return []
  try {
    return JSON.parse(json)
  } catch (e) {
    return []
  }
}

function answerOf(question) {
  if (question.type === 'MULTIPLE') {
    return [...(multiAnswers[question.questionId] || [])].sort().join(',')
  }
  return (answers[question.questionId] || '').trim()
}

async function loadStats() {
  const data = await api.practiceStats()
  Object.assign(stats, data)
}

async function loadQuestions() {
  loading.value = true
  try {
    const data = await api.practiceQuestions({
      categoryId: query.categoryId,
      type: query.type,
      count: query.count,
      wrongFirst: query.wrongFirst
    })
    questions.value = data
    Object.keys(answers).forEach((key) => delete answers[key])
    Object.keys(multiAnswers).forEach((key) => delete multiAnswers[key])
    Object.keys(feedback).forEach((key) => delete feedback[key])
  } finally {
    loading.value = false
  }
}

async function submit(question) {
  const value = answerOf(question)
  if (!value) {
    ElMessage.warning('请先作答再提交')
    return
  }
  submitting[question.questionId] = true
  try {
    const result = await api.practiceAnswer({ questionId: question.questionId, answer: value })
    feedback[question.questionId] = result
    Object.assign(stats, result.stats)
  } finally {
    submitting[question.questionId] = false
  }
}

onMounted(async () => {
  categories.value = await api.categories()
  await Promise.all([loadStats(), loadQuestions()])
})
</script>

<style scoped>
.toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}
.title {
  font-weight: 600;
}
.filters {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.stats {
  display: flex;
  align-items: center;
  gap: 18px;
  margin-top: 12px;
  font-size: 13px;
  color: #606266;
  flex-wrap: wrap;
}
.stats b {
  color: #303133;
}
.question {
  margin-top: 14px;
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
.q-body {
  display: flex;
  flex-direction: column;
}
.opt {
  display: flex;
  margin-bottom: 8px;
}
.q-foot {
  margin-top: 8px;
}
.feedback {
  margin-top: 12px;
  padding: 10px 12px;
  border-radius: 4px;
  background: #fef0f0;
  font-size: 13px;
  line-height: 1.8;
}
.feedback.ok {
  background: #f0f9eb;
}
.line {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}
.label {
  color: #909399;
}
.comment {
  color: #606266;
}
</style>