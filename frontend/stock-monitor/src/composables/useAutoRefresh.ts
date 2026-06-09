import { ref, onMounted, onUnmounted, type Ref } from 'vue'

/**
 * 自动定时刷新 + 鼠标悬停暂停
 *
 * @param fetchFn  数据获取函数
 * @param interval 刷新间隔(ms)，默认 10000
 * @returns { loading, data, currentPage, setPage }
 */
export function useAutoRefresh<T>(
  fetchFn: () => Promise<T>,
  interval = 10000,
) {
  const loading: Ref<boolean> = ref(false)
  const data: Ref<T | null> = ref(null)
  const paused: Ref<boolean> = ref(false)

  let timer: number | null = null

  async function refresh() {
    if (paused.value) return
    loading.value = true
    try {
      data.value = await fetchFn()
    } catch {
      // 错误在 request 拦截器中已处理
    } finally {
      loading.value = false
    }
  }

  function startTimer() {
    stopTimer()
    timer = window.setInterval(refresh, interval)
  }

  function stopTimer() {
    if (timer !== null) {
      clearInterval(timer)
      timer = null
    }
  }

  function onMouseEnter() {
    paused.value = true
    stopTimer()
  }

  function onMouseLeave() {
    paused.value = false
    startTimer()
    refresh() // 立即刷新一次
  }

  onMounted(() => {
    refresh()
    startTimer()
  })

  onUnmounted(() => {
    stopTimer()
  })

  return { loading, data, paused, onMouseEnter, onMouseLeave, refresh }
}

/**
 * 分页自动翻页 + 悬停暂停
 */
export function useAutoPage(
  totalPages: Ref<number>,
  interval = 10000,
) {
  const currentPage: Ref<number> = ref(1)
  const paused: Ref<boolean> = ref(false)
  let timer: number | null = null

  function startTimer() {
    stopTimer()
    timer = window.setInterval(() => {
      if (!paused.value && totalPages.value > 1) {
        currentPage.value =
          currentPage.value >= totalPages.value ? 1 : currentPage.value + 1
      }
    }, interval)
  }

  function stopTimer() {
    if (timer !== null) {
      clearInterval(timer)
      timer = null
    }
  }

  function onMouseEnter() {
    paused.value = true
    stopTimer()
  }

  function onMouseLeave() {
    paused.value = false
    startTimer()
  }

  onMounted(() => startTimer())
  onUnmounted(() => stopTimer())

  return { currentPage, paused, onMouseEnter, onMouseLeave }
}
