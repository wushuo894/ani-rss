<template>
  <el-config-provider
      :locale="zhCn"
      :link="linkConfig"
      :dialog="dialogConfig">
    <LoginView v-if="!authorization"/>
    <MainLayoutView v-else/>
    <SnowfallEffect/>
  </el-config-provider>
</template>

<script setup>
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import LoginView from "@/view/LoginView.vue";
import MainLayoutView from "@/view/home/MainLayoutView.vue";
import SnowfallEffect from "@/view/custom/SnowfallEffect.vue";
import {authorization, init} from "@/js/global.js";
import {reactive} from "vue";

/**
 * 链接配置
 */
let linkConfig = reactive({
  type: 'primary',
  underline: 'never'
})

let dialogConfig = reactive({
  alignCenter: true
})

init()

</script>
