<!--
  ============================================================
  文件：智能定价建议表格组件（不是页面，是被弹窗引用的子组件）
  路径：dkd-vue/src/views/manage/price/components/price-suggest.vue
  说明：新增文件。由 policy/index.vue 的弹窗 <PriceSuggest /> 使用，
        不配置路由、不注册菜单，没有对应 URL。

  本次改动：折扣列改成可编辑输入框，可以不受 AI 建议限制，直接改成
            自己想要的折扣（如 8 折填 80）后再采纳，不用再去数据库改。
  ============================================================
-->
<template>
  <div class="price-suggest">
    <el-form :inline="true" :model="query" class="mb8">
      <el-form-item label="设备编号">
        <el-input
          v-model="query.innerCode"
          placeholder="留空 = 分析全部设备"
          clearable
          style="width: 200px"
          @keyup.enter="handleScan"
        />
      </el-form-item>
      <el-form-item>
        <el-button
          type="primary"
          icon="Search"
          :loading="loading"
          @click="handleScan"
          >分析</el-button
        >
        <el-button
          type="success"
          icon="Check"
          :disabled="!pendingList.length"
          :loading="applying"
          @click="handleApplyAll"
          >全部采纳（{{ pendingList.length }}）</el-button
        >
      </el-form-item>
      <el-form-item>
        <el-switch v-model="onlyChange" active-text="只看需调价" />
      </el-form-item>
    </el-form>

    <el-alert type="info" :closable="false" show-icon style="margin-bottom: 10px">
      <template #title>
        分析只读，不改任何价格。中间的折扣框<b>可以直接改</b>（80 = 8 折，100 =
        原价，120 = 溢价 20%），改完点「采纳」才写入价签、立即生效。
        依据：动销率（7天销量/容量）+ 库存水位，自动排除设备故障与缺货。
      </template>
    </el-alert>

    <el-table :data="showList" v-loading="loading" border max-height="460">
      <el-table-column label="设备编号" prop="innerCode" width="110" align="center" />
      <el-table-column label="货道" prop="channelCode" width="70" align="center" />
      <el-table-column label="商品" prop="skuName" min-width="110" show-overflow-tooltip />
      <el-table-column label="库存/容量" width="95" align="center">
        <template #default="scope">
          {{ scope.row.currentCapacity }} / {{ scope.row.maxCapacity }}
        </template>
      </el-table-column>
      <el-table-column label="7天销量" prop="sales7" width="80" align="center" />
      <el-table-column label="动销率" width="75" align="center">
        <template #default="scope">{{ pct(scope.row.sellThrough) }}</template>
      </el-table-column>

      <!-- 折扣：当前值 + 可编辑的目标值 -->
      <el-table-column label="折扣调整" width="205" align="center">
        <template #default="scope">
          <div class="rate-cell">
            <span class="rate-cur">{{ rateText(scope.row.currentRate) }}</span>
            <span class="rate-arrow">→</span>
            <el-input-number
              v-model="scope.row.suggestRate"
              :min="70"
              :max="150"
              :step="1"
              :precision="0"
              size="small"
              controls-position="right"
              style="width: 88px"
              @change="onRateChange(scope.row)"
            />
            <span class="rate-unit">%</span>
          </div>
          <div class="rate-tip">
            <span
              v-if="scope.row.suggestRate !== scope.row.currentRate"
              class="rate-new"
              >= {{ rateText(scope.row.suggestRate) }}</span
            >
            <span v-else class="text-muted">保持当前价</span>
            <span
              v-if="drift(scope.row)"
              class="rate-drift"
              :title="
                '整机策略是 ' +
                rateText(scope.row.policyRate) +
                '，但价签是 ' +
                rateText(scope.row.currentRate) +
                '。要么策略改过没点「应用到设备」，要么这个商品被单独调过价。'
              "
              >｜策略{{ rateText(scope.row.policyRate) }}未下发</span
            >
          </div>
        </template>
      </el-table-column>

      <el-table-column label="当前价" width="80" align="center">
        <template #default="scope">¥{{ yuan(scope.row.currentPrice) }}</template>
      </el-table-column>
      <el-table-column label="建议价" width="90" align="center">
        <template #default="scope">
          <span v-if="scope.row.needChange" class="suggest-price">
            ¥{{ yuan(scope.row.suggestPrice) }}
          </span>
          <span v-else class="keep-price">—</span>
        </template>
      </el-table-column>
      <el-table-column label="决策" width="78" align="center">
        <template #default="scope">
          <el-tag :type="actionType(scope.row)" effect="dark">
            {{ actionText(scope.row) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="判断理由" prop="reason" min-width="280" show-overflow-tooltip />
      <el-table-column label="操作" width="92" align="center" fixed="right">
        <template #default="scope">
          <el-button
            link
            type="primary"
            :disabled="!scope.row.needChange"
            @click="handleApply(scope.row)"
            >采纳</el-button
          >
        </template>
      </el-table-column>
    </el-table>

    <div class="summary" v-if="scanned">
      共 {{ list.length }} 个货道，当前需要调价 {{ pendingList.length }} 个
      <span class="text-muted">（手动改过折扣的行也算在「需调价」里）</span>
    </div>
  </div>
</template>

<script setup name="PriceSuggest">
import { ref, computed, reactive, getCurrentInstance } from 'vue'
import { scanPrice, applyPrice, applyPriceBatch } from '@/api/manage/price'

const props = defineProps({
  // 打开弹窗时预填的设备编号（可选）
  defaultInnerCode: { type: String, default: '' }
})

const { proxy } = getCurrentInstance()

const loading = ref(false)
const applying = ref(false)
const scanned = ref(false)
const onlyChange = ref(true)
const list = ref([])
const query = reactive({ innerCode: props.defaultInnerCode || '' })

const pendingList = computed(() => list.value.filter((v) => v.needChange))
const showList = computed(() =>
  onlyChange.value ? pendingList.value : list.value
)

/** 分 → 元 */
function yuan(fen) {
  if (fen === null || fen === undefined) return '0.00'
  return (fen / 100).toFixed(2)
}

/** 小数 → 百分比 */
function pct(v) {
  if (v === null || v === undefined) return '-'
  return (v * 100).toFixed(0) + '%'
}

/** 系数 → 人话：80 → 8折，85 → 8.5折，100 → 原价，120 → 溢价20% */
function rateText(rate) {
  if (rate === null || rate === undefined) return '-'
  if (rate === 100) return '原价'
  if (rate > 100) return '溢价' + (rate - 100) + '%'
  if (rate % 10 === 0) return rate / 10 + '折'
  return (rate / 10).toFixed(1) + '折'
}

/** 策略折扣和价签不一致：提示模板没下发 */
function drift(row) {
  if (row.policyRate === null || row.policyRate === undefined) return false
  return row.policyRate !== row.currentRate
}

/** 决策标签类型：按当前填的折扣实时判断，不再用后端字段 */
function actionText(row) {
  const rate = Number(row.suggestRate)
  if (!rate || rate === row.currentRate) return '维持'
  return rate > row.currentRate ? '涨价' : '降价'
}
function actionType(row) {
  const a = actionText(row)
  if (a === '涨价') return 'danger'
  if (a === '降价') return 'success'
  return 'info'
}

/**
 * 手动改了折扣框：重算建议价、决策、是否需要采纳
 * 金额算法和后端一致：原价 × 系数 / 100，向下取整后四舍五入
 */
function onRateChange(row) {
  const rate = Number(row.suggestRate) || row.currentRate
  row.suggestRate = rate
  row.suggestPrice = Math.round((row.basePrice * rate) / 100)
  row.needChange = rate !== row.currentRate
  row.action = actionText(row)
}

function handleScan() {
  loading.value = true
  scanPrice({ innerCode: query.innerCode || '' })
    .then((res) => {
      list.value = (res.data?.list || []).map((v) => ({
        ...v,
        // 兜底：折扣框绑定的是 suggestRate，确保它是数字
        suggestRate: Number(v.suggestRate)
      }))
      scanned.value = true
      proxy.$modal.msgSuccess(res.msg || '分析完成')
    })
    .finally(() => {
      loading.value = false
    })
}

function handleApply(row) {
  applyPrice({
    innerCode: row.innerCode,
    skuId: row.skuId,
    priceRate: row.suggestRate
  }).then((res) => {
    proxy.$modal.msgSuccess(res.msg || '已生效')
    row.currentRate = row.suggestRate
    row.currentPrice = row.suggestPrice
    row.needChange = false
    row.action = '维持'
  })
}

function handleApplyAll() {
  const items = pendingList.value.map((v) => ({
    innerCode: v.innerCode,
    skuId: v.skuId,
    priceRate: v.suggestRate
  }))
  if (!items.length) return

  proxy.$modal
    .confirm(`将一次性调整 ${items.length} 个货道的价格，确认？`)
    .then(() => {
      applying.value = true
      return applyPriceBatch({ items })
    })
    .then((res) => {
      proxy.$modal.msgSuccess(res.msg || '已生效')
      handleScan()
    })
    .catch(() => {})
    .finally(() => {
      applying.value = false
    })
}

/** 供父组件打开时重扫 */
function refresh() {
  handleScan()
}

defineExpose({ refresh })
</script>

<style lang="scss" scoped>
.rate-cell {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
}
.rate-cur {
  color: #909399;
  font-size: 12px;
  min-width: 34px;
  text-align: right;
}
.rate-arrow {
  color: #c0c4cc;
  font-size: 12px;
}
.rate-unit {
  color: #909399;
  font-size: 12px;
}
.rate-tip {
  margin-top: 2px;
  font-size: 11px;
  line-height: 1.4;
  min-height: 15px;
}
.rate-new {
  color: #f56c6c;
}
.rate-drift {
  color: #e6a23c;
  cursor: help;
}
.suggest-price {
  color: #f56c6c;
  font-weight: 600;
}
.keep-price {
  color: #c0c4cc;
}
.text-muted {
  color: #909399;
  font-size: 12px;
}
.summary {
  margin-top: 8px;
  color: #606266;
  font-size: 13px;
}
</style>
