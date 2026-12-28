<script setup lang="ts">
import { ref } from 'vue'
import { Eye, EyeOff, ArrowRight, ArrowLeft, LockKeyhole, UserRound } from '@lucide/vue'
import { signIn } from './api'
const username = ref(''),
  password = ref(''),
  busy = ref(false),
  visible = ref(false),
  error = ref('')
async function login() {
  if (busy.value) return
  busy.value = true
  error.value = ''
  try {
    await signIn(username.value.trim(), password.value)
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <main class="login-page">
    <a class="back-to-space" href="/"><ArrowLeft :size="16" />应用中心</a>
    <div class="login-box">
      <div class="login-scene">
        <div class="brand">
          <img src="/favicon.svg" alt="" />
          <strong>知序教务</strong>
        </div>
        <div class="intro">
          <span>ZHIXU &nbsp; / &nbsp; CAMPUS</span>
          <h1>学生管理系统</h1>
          <p>学籍档案 · 班级课程 · 学业成绩</p>
        </div>
      </div>
      <form class="signin" @submit.prevent="login">
        <h2>欢迎回来</h2>
        <p>请使用教务账号登录</p>
        <label for="username">登录账号</label>
        <div class="input">
          <UserRound :size="18" />
          <input
            id="username"
            placeholder="请输入账号"
            autocomplete="username"
            v-model="username"
            required
            maxlength="40"
          />
        </div>
        <label for="password">登录密码</label>
        <div class="input">
          <LockKeyhole :size="18" />
          <input
            id="password"
            placeholder="请输入密码"
            :type="visible ? 'text' : 'password'"
            autocomplete="current-password"
            v-model="password"
            required
            maxlength="72"
          />
          <button type="button" :aria-label="visible ? '隐藏密码' : '显示密码'" @click="visible = !visible">
            <component :is="visible ? EyeOff : Eye" :size="17" />
          </button>
        </div>
        <div class="error" role="alert">{{ error }}</div>
        <button class="btn primary" :disabled="busy">
          {{ busy ? '正在登录…' : '登录系统' }}
          <ArrowRight :size="17" />
        </button>
      </form>
    </div>
  </main>
</template>

<style scoped>
.login-page {
  display: grid;
  place-items: center;
  min-height: 100dvh;
  max-width: none;
  background:
    radial-gradient(ellipse at 76% 18%, #e2eeff, transparent 65%), linear-gradient(140deg, #f7faff, #e8f1fe);
  padding: 28px;
}
.back-to-space {display:inline-flex;align-items:center;gap:8px;position:absolute;top:24px;left:28px;color:#385479;font-weight:600}
.back-to-space:hover {color:var(--primary)}
.login-page {padding-top:72px}
@media(max-width:780px){.login-page.login-page {padding-top:64px}}
.login-box {
  display: grid;
  grid-template-columns: 1.15fr 1fr;
  max-width: 1020px;
  width: 100%;
  min-height: 568px;
  background: white;
  border-radius: 26px;
  overflow: hidden;
  box-shadow: 0 22px 74px #2850801a;
  border: 7px solid #fff;
}
.login-scene {
  display: flex;
  flex-direction: column;
  background:
    url('/campus.svg') 69% bottom/auto 52% no-repeat,
    linear-gradient(#eff7ff, #d7edff);
  border-radius: 19px;
  padding: 40px;
}
.login-scene .brand {
  padding: 0;
}
.intro {
  margin-top: 70px;
  color: #4d6788;
}
.intro span {
  font-size: 11px;
  letter-spacing: 0.2em;
  font-weight: 650;
  color: #3671d9;
}
.intro h1 {
  font-size: 36px;
  margin: 7px 0 11px;
  letter-spacing: 0.06em;
}
.intro p {
  font-size: 15px;
  letter-spacing: 0.08em;
}
.signin {
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: 48px clamp(34px, 5vw, 62px);
}
.signin h2 {
  font-size: 26px;
}
.signin > p {
  color: var(--muted);
  margin: 8px 0 32px;
}
.signin label {
  margin-bottom: 8px;
  font-weight: 550;
}
.input {
  height: 46px;
  border-radius: 10px;
  border: 1px solid #d7dfeb;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 14px;
  color: #77869e;
}
.input:focus-within {
  box-shadow: 0 0 0 3px #4168ff12;
  border-color: var(--primary);
}
.input input:not([type='checkbox']) {
  flex: 1;
  padding: 0;
  box-shadow: none;
  border: 0;
  height: 42px;
}
.input + label {
  margin-top: 21px;
}
.error {
  color: #bc3042;
  min-height: 38px;
  font-size: 13px;
  padding-top: 5px;
}
.signin > .btn {
  height: 46px;
  font-size: 15px;
  border-radius: 10px;
}
@media (max-width: 780px) {
  .login-page {
    padding: 15px;
  }
  .login-box {
    max-width: 470px;
    grid-template-columns: 1fr;
    min-height: 0;
  }
  .login-scene {
    background-size:
      auto 100%,
      cover;
    background-position: 80% bottom;
    padding: 21px;
    height: 136px;
  }
  .login-scene .brand {
    background: #f1f8ffdd;
    width: max-content;
    height: 42px;
    border-radius: 11px;
    padding-right: 9px;
    gap: 8px;
  }
  .login-scene .brand strong {
    font-size: 18px;
  }
  .intro {
    display: none;
  }
  .signin {
    padding: 26px 22px 34px;
  }
  .signin h2 {
    font-size: 22px;
  }
  .signin > p {
    margin-bottom: 22px;
  }
}
</style>
