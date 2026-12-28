<script setup lang="ts">
import { ref } from 'vue'
import { Eye, EyeOff, ArrowRight } from '@lucide/vue'
import { signIn } from './api'

const emit = defineEmits<{ signed: [] }>()
const username = ref(''),
  password = ref(''),
  error = ref(''),
  busy = ref(false),
  visible = ref(false)
async function login() {
  if (busy.value) return
  busy.value = true
  error.value = ''
  try {
    await signIn(username.value.trim(), password.value)
    password.value = ''
    emit('signed')
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    busy.value = false
  }
}
</script>
<template>
  <form class="space-login" @submit.prevent="login">
    <label class="field">
      登录账号
      <input
        autofocus
        v-model="username"
        required
        maxlength="40"
        autocomplete="username"
        placeholder="请输入账号"
      />
    </label>
    <div class="psw">
      <label class="field">
        登录密码
        <input
          v-model="password"
          required
          :type="visible ? 'text' : 'password'"
          placeholder="请输入密码"
          autocomplete="current-password"
          maxlength="72"
        />
      </label>
      <button
        class="icon-btn"
        :aria-label="visible ? '隐藏密码' : '显示密码'"
        type="button"
        @click="visible = !visible"
      >
        <component :is="visible ? EyeOff : Eye" :size="17" />
      </button>
    </div>
    <p role="alert" v-if="error">{{ error }}</p>
    <button class="btn primary" :disabled="busy">
      {{ busy ? '正在登录…' : '登录' }}
      <ArrowRight :size="16" />
    </button>
  </form>
</template>
<style scoped>
.space-login {
  display: grid;
  gap: 18px;
  text-align: left;
}
.space-login input,
.space-login .btn {
  height: 44px;
}
.psw {
  position: relative;
}
.psw input {
  padding-right: 46px;
}
.psw .icon-btn {
  position: absolute;
  bottom: 5px;
  right: 6px;
}
.space-login p {
  color: #a12828;
  font-size: 13px;
}
</style>
