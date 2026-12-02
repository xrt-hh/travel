<template>
  <div class="login-page">
    <div class="login-card">
      <h1 class="title">登录</h1>
      <p class="subtitle">登录后即可发布结伴招募</p>

      <el-form @submit.prevent>
        <el-form-item>
          <el-input v-model="phone" placeholder="手机号" maxlength="11" clearable />
        </el-form-item>
        <el-form-item>
          <el-input
            v-model="password"
            type="password"
            placeholder="密码"
            show-password
            @keyup.enter="doLogin"
          />
        </el-form-item>
        <el-button type="primary" class="submit-btn" :loading="loading" @click="doLogin">
          登录
        </el-button>
      </el-form>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { login } from '../api/auth'
import { useUserStore } from '../store'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

const phone = ref('')
const password = ref('')
const loading = ref(false)

async function doLogin() {
  if (!phone.value) {
    ElMessage.warning('请输入手机号')
    return
  }
  if (!password.value) {
    ElMessage.warning('请输入密码')
    return
  }
  loading.value = true
  try {
    const res = await login(phone.value, password.value)
    const data = res.data || {}
    userStore.setLogin(data.token, data.user)
    ElMessage.success('登录成功')
    router.replace(route.query.redirect || '/publish')
  } catch (e) {
    ElMessage.error(e.message || '登录失败')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #eef4ff, #f7f8fa);
  padding: 16px;
}

.login-card {
  width: 100%;
  max-width: 360px;
  background: #fff;
  border-radius: 12px;
  padding: 32px 28px;
  box-shadow: 0 6px 24px rgba(0, 0, 0, 0.08);
}

.title {
  font-size: 22px;
  font-weight: 600;
  margin: 0 0 6px;
  text-align: center;
}

.subtitle {
  font-size: 13px;
  color: #909399;
  text-align: center;
  margin: 0 0 24px;
}

.submit-btn {
  width: 100%;
}
</style>
