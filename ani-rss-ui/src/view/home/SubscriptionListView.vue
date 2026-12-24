<template>
  <EditAniView ref="editAniRef"/>
  <CoverView ref="coverRef"/>
  <DelAniView ref="delAniRef"/>
  <BgmRateView ref="bgmRateRef"/>
  <div class="list-container">
    <el-scrollbar class="hide-scrollbar">
      <div class="list-content">
        <div v-if="loading" class="list-skeleton" aria-busy="true" aria-label="正在加载订阅列表">
          <div v-for="(count, groupIndex) in skeletonGroups" :key="groupIndex">
            <div v-if="showWeek" class="skeleton-week-title sk-shimmer"/>
            <div class="grid-container cover-grid-container">
              <AniCoverSkeletonView v-for="idx in count" :key="idx"/>
            </div>
          </div>
        </div>
        <template v-else-if="showWeek">
          <div v-for="weekItem in filterList" :key="weekItem.weekLabel">
            <h2 class="list-week-title">
              {{ weekItem.weekLabel }}
            </h2>
            <div class="grid-container cover-grid-container">
              <div v-for="item in weekItem.items" :key="item.id">
                <AniCoverView
                    :item="item"
                    @edit="editAniRef?.show"
                    @playlist="openPlayDetail"
                    @cover="coverRef?.show"
                    @del="delAniRef?.show"
                    @rate="bgmRateRef?.show"
                />
              </div>
            </div>
          </div>
        </template>
        <template v-else>
          <div class="grid-container cover-grid-container">
            <div v-for="item in flatFilterList" :key="item.id">
              <AniCoverView
                  :item="item"
                  @edit="editAniRef?.show"
                  @playlist="openPlayDetail"
                  @cover="coverRef?.show"
                  @del="delAniRef?.show"
                  @rate="bgmRateRef?.show"
              />
            </div>
          </div>
        </template>
        <div class="list-bottom-spacer"></div>
      </div>
    </el-scrollbar>
  </div>
</template>

<script setup>
import {computed, onMounted, ref} from "vue";
import {useRouter} from "vue-router";
import EditAniView from "./EditAniView.vue";
import CoverView from "./CoverView.vue";
import DelAniView from "./DelAniView.vue";
import BgmRateView from "./BgmRateView.vue";
import {fromNow} from "@/js/format.js";
import {listAni} from "@/js/http.js";
import AniCoverView from "@/view/home/AniCoverView.vue";
import AniCoverSkeletonView from "@/view/home/AniCoverSkeletonView.vue";
import {showWeek} from "@/js/global.js";

const props = defineProps({
  title: String,
  filter: Function
})
const emit = defineEmits(['loaded'])

const router = useRouter()
const editAniRef = ref()
const delAniRef = ref()
const coverRef = ref()
const bgmRateRef = ref()

const openPlayDetail = item => {
  if (item?.id) {
    router.push(`/play/${item.id}`)
  }
}

const weekList = ref([])
const filterList = ref([])
const flatFilterList = ref([])
const releaseDateList = ref([])

const loading = ref(true)
const skeletonGroups = computed(() => showWeek.value ? [8, 6] : [12])
const changeFilterList = (text = '') => {
  let tempList = weekList.value;
  tempList = JSON.parse(JSON.stringify(tempList))

  const filter = item => {
    if (text.length < 1) {
      return true
    }
    let {title, pinyin, pinyinInitials} = item
    return title.indexOf(text) > -1 ||
        pinyin.indexOf(text) > -1 ||
        pinyinInitials.indexOf(text) > -1;
  }

  filterList.value = tempList
      .map(it => {
        let items = it.items;
        items = items
            .filter(props.filter)
            .filter(filter)
            .map(it => {
              return {...it, lastDownloadFormat: fromNow(it['lastDownloadTime'])}
            });
        return {
          weekLabel: it.weekLabel,
          items
        }
      })
      .filter(it => it.items.length)

  // 当不按星期展示时，展平并排序
  flatFilterList.value = Array.from(filterList.value)
      .flatMap(it => it.items)
      .sort((a, b) => a.sort - b.sort)
}

const getList = () => {
  loading.value = true

  listAni()
      .then(res => {
        let data = res.data
        weekList.value = data.weekList
        releaseDateList.value = data.releaseDateList
        emit('loaded', {
          releaseDateList: releaseDateList.value,
          total: weekList.value.reduce((total, week) => total + week.items.length, 0)
        })

        changeFilterList(props.title)
      })
      .finally(() => {
        loading.value = false
      })
}

onMounted(() => {
  window.$reLoadList = getList
  getList()
})

defineExpose({
  releaseDateList,
  changeFilterList,
  getList
})

</script>

<style scoped>
.grid-container {
  display: grid;
  grid-gap: 8px;
  width: 100%;
}

.list-container {
  height: 100%;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.hide-scrollbar {
  flex: 1;
  min-height: 0;
}

.list-content {
  margin: 0;
}

.list-week-title {
  margin-top: 12px;
  margin-bottom: 4px;
}

.list-bottom-spacer {
  height: 8px;
}

.cover-grid-container {
  grid-template-columns: repeat(auto-fill, minmax(160px, 1fr));
  grid-gap: 24px;
}

.list-skeleton {
  pointer-events: none;
  user-select: none;
}

.skeleton-week-title {
  width: 72px;
  height: 24px;
  margin-top: 12px;
  margin-bottom: 10px;
  border-radius: 6px;
}

.sk-shimmer {
  background: linear-gradient(
      90deg,
      var(--el-fill-color) 25%,
      var(--el-fill-color-light) 50%,
      var(--el-fill-color) 75%
  );
  background-size: 220% 100%;
  animation: subscription-shimmer 1.35s ease-in-out infinite;
}

@keyframes subscription-shimmer {
  0% {
    background-position: 100% 0;
  }
  100% {
    background-position: -100% 0;
  }
}

@media (prefers-reduced-motion: reduce) {
  .sk-shimmer {
    animation: none;
  }
}

@media (max-width: 800px) {
  .cover-grid-container {
    grid-template-columns: repeat(auto-fill, minmax(140px, 1fr));
    grid-gap: 12px;
  }
}
</style>
