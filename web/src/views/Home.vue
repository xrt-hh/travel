<template>
  <div class="home">
    <h1>主题旅行社交与行程共建平台</h1>
    <p>后端连通状态：{{ status }}</p>
    <p v-if="dbInfo">数据库用户数：{{ dbInfo.userCount }}（库：{{ dbInfo.db }}）</p>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import request from '../utils/request'

const status = ref('检测中...')
const dbInfo = ref(null)

onMounted(async () => {
  try {
    const res = await request.get('/ping')
    status.value = '已连通'
    dbInfo.value = res.data
  } catch (e) {
    status.value = '连接失败：' + e.message
  }
})
</script>

<style scoped>
.home {
  padding: 40px;
  font-family: 'Microsoft YaHei', sans-serif;
}
</style>
