<template>
  <!-- 货道弹层 -->
  <el-dialog
    width="940px"
    title="货道设置"
    v-model="visible"
    :close-on-click-modal="false"
    :close-on-press-escape="false"
    @open="handleGoodOpen"
    @close="handleGoodcClose"
  >
    <div class="vm-config-channel-dialog-wrapper">
      <div class="channel-basic">
        <span class="vm-row">货道行数：{{ vmType.vmRow }}</span>
        <span class="vm-col">货道列数：{{ vmType.vmCol }}</span>
        <span class="channel-max-capacity"
          >货道容量（个）：{{ vmType.channelMaxCapacity }}</span
        >
        <!-- 新增：智能补货入口 -->
        <el-button
          type="warning"
          size="small"
          :loading="aiLoading"
          style="margin-left: 16px"
          @click="handleReplenishSuggest"
        >
          {{ aiLoading ? 'AI 分析中…' : '智能补货建议' }}
        </el-button>
      </div>
      <el-scrollbar ref="scroll" v-loading="listLoading" class="scrollbar">
        <el-row
          v-for="vmRowIndex in vmType.vmRow"
          :key="vmRowIndex"
          type="flex"
          :gutter="16"
          class="space"
        >
          <el-col
            v-for="vmColIndex in vmType.vmCol"
            :key="vmColIndex"
            :span="vmType.vmCol <= 5 ? 5 : 12"
          >
            <ChannelDialogItem
              :current-index="computedCurrentIndex(vmRowIndex, vmColIndex)"
              :channel="channels[computedCurrentIndex(vmRowIndex, vmColIndex)]"
              @openSetSkuDialog="openSetSkuDialog"
              @openRemoveSkuDialog="openRemoveSkuDialog"
            >
            </ChannelDialogItem>
          </el-col>
        </el-row>
      </el-scrollbar>
      <el-icon
        v-if="vmType.vmCol > 5"
        class="arrow arrow-left"
        :class="scrollStatus === 'LEFT' ? 'disabled' : ''"
        @click="handleClickPrevButton"
        ><ArrowLeft
      /></el-icon>
      <el-icon
        v-if="vmType.vmCol > 5"
        class="arrow arrow-right"
        :class="scrollStatus === 'RIGHT' ? 'disabled' : ''"
        @click="handleClickNextButton"
        ><ArrowRight
      /></el-icon>
    </div>
    <div class="dialog-footer">
      <el-button
        type="primary"
        class="el-button--primary1"
        @click="handleClick"
      >
        确认
      </el-button>
    </div>

    <!-- 商品选择 -->
    <el-dialog
      width="858px"
      title="选择商品"
      v-model="skuDialogVisible"
      :close-on-click-modal="false"
      :close-on-press-escape="false"
      append-to-body
      @open="handleListOpen"
      @close="handleListClose"
    >
      <div class="vm-select-sku-dialog-wrapper">
        <!-- 搜索区 -->
        <el-form
          ref="form"
          class="search"
          :model="listQuery"
          :label-width="formLabelWidth"
        >
          <el-form-item label="商品名称：">
            <el-row type="flex" justify="space-between">
              <el-col>
                <el-input
                  v-model="listQuery.skuName"
                  placeholder="请输入"
                  clearable
                  class="sku-name"
                  @input="resetPageIndex"
                />
              </el-col>
              <el-col>
                <el-button
                  type="primary"
                  class="el-button--primary1"
                  @click="handleListOpen"
                >
                  <el-icon><Search /></el-icon>&nbsp;&nbsp;查询
                </el-button>
              </el-col>
            </el-row>
          </el-form-item>
        </el-form>
        <el-scrollbar
          ref="scroll2"
          v-loading="listSkuLoading"
          class="scrollbar"
        >
          <el-row v-loading="listSkuLoading" :gutter="20">
            <el-col
              v-for="(item, index) in listSkuData.rows"
              :key="index"
              :span="5"
            >
              <div class="item">
                <!-- TODO: 只有一行的时候考虑 -->
                <div
                  class="sku"
                  :class="index < 5 ? 'space' : ''"
                  @click="handleCurrentChange(index)"
                >
                  <img
                    v-show="currentRow.skuId === item.skuId"
                    class="selected"
                    src="@/assets/vm/selected.png"
                  />
                  <img class="img" :src="item.skuImage" />
                  <div class="name" :title="item.skuName">
                    {{ item.skuName }}
                  </div>
                </div>
              </div>
            </el-col>
          </el-row>
        </el-scrollbar>
        <el-icon
          v-if="pageCount > 1"
          class="arrow arrow-left"
          :class="pageCount === 1 ? 'disabled' : ''"
          @click="handleClickPrev"
          ><ArrowLeft
        /></el-icon>
        <el-icon
          v-if="pageCount > 1"
          class="arrow arrow-right"
          :class="listQuery.pageIndex === pageCount ? 'disabled' : ''"
          @click="handleClickNext"
          ><ArrowRight
        /></el-icon>
      </div>
      <div class="dialog-footer">
        <el-button
          type="primary"
          class="el-button--primary1"
          @click="handleSelectClick"
        >
          确认
        </el-button>
      </div>
    </el-dialog>
    <!-- end -->

    <!-- ========== 新增：智能补货建议弹窗 ========== -->
    <el-dialog
      width="900px"
      title="智能补货建议"
      v-model="suggestVisible"
      :close-on-click-modal="false"
      append-to-body
    >
      <div v-loading="aiLoading">
        <el-alert
          v-if="fromFallback"
          type="info"
          :closable="false"
          show-icon
          title="补货量由规则引擎计算，本次 AI 理由未采纳，下表理由为规则原文（数量不受影响）"
          style="margin-bottom: 12px"
        />

        <div style="margin-bottom: 10px; font-size: 12px; color: #909399">
          决策 {{ aiMeta.modelName }} · 耗时 {{ aiMeta.costMs }} ms · 建议合计
          <b>{{ aiMeta.totalSuggest }}</b> 件
        </div>

        <!-- AI 整机观察 -->
        <div
          v-if="aiMeta.insight"
          style="
            margin-bottom: 10px;
            padding: 8px 12px;
            font-size: 13px;
            line-height: 1.6;
            color: #409eff;
            background: #ecf5ff;
            border-left: 3px solid #409eff;
            border-radius: 4px;
          "
        >
          <b>AI 观察：</b>{{ aiMeta.insight }}
        </div>

        <!-- AI 异常提示 -->
        <div
          v-if="aiMeta.risks && aiMeta.risks.length"
          style="margin-bottom: 10px"
        >
          <el-alert
            v-for="(r, i) in aiMeta.risks"
            :key="i"
            type="warning"
            :closable="false"
            :title="r"
            style="margin-bottom: 6px"
          />
        </div>

        <el-table :data="sortedSuggest()" max-height="420" border size="small">
          <el-table-column label="货道" prop="channelCode" width="70" align="center" />
          <el-table-column label="商品" prop="skuName" min-width="110" show-overflow-tooltip />
          <el-table-column label="库存" width="90" align="center">
            <template #default="s">
              {{ s.row.currentCapacity }}/{{ s.row.maxCapacity }}
            </template>
          </el-table-column>
          <el-table-column label="近7天" prop="sales7" width="70" align="center" />
          <el-table-column label="建议补货" width="95" align="center">
            <template #default="s">
              <span
                :style="{
                  color: s.row.replenishQty > 0 ? '#f56c6c' : '#c0c4cc',
                  fontWeight: 600,
                }"
              >
                {{ s.row.replenishQty }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="优先级" width="90" align="center">
            <template #default="s">
              <el-tag :type="tagType(s.row.priority)" size="small">
                {{ s.row.priority }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="理由" prop="reason" min-width="200" show-overflow-tooltip />
        </el-table>

        <div style="margin-top: 10px; font-size: 12px; color: #909399">
          共 {{ suggestList.length }} 个货道，其中 {{ needCount() }} 个需要补货。
          采纳只生成工单，库存要等工单执行完成才变化。
        </div>
      </div>

      <template #footer>
        <div class="dialog-footer">
          <el-button @click="suggestVisible = false">取 消</el-button>
          <el-button
            type="primary"
            :disabled="needCount() === 0"
            @click="handleAdopt"
          >
            带入补货清单（{{ needCount() }} 个货道 / {{ aiMeta.totalSuggest }} 件）
          </el-button>
        </div>
      </template>
    </el-dialog>
    <!-- ========== end ========== -->
  </el-dialog>
  <!-- end -->
</template>

<script setup>
import { require } from '@/utils/validate';
const { proxy } = getCurrentInstance();
// 滚动插件
import { ElScrollbar } from 'element-plus';
// 接口
import {
  getGoodsList,
  getGoodsType,
  channelConfig,
  getReplenishSuggest,
} from '@/api/manage/channel';
import { listSku } from '@/api/manage/sku';
// 内部组件
import ChannelDialogItem from './ChannelDialogItem.vue';
import { watch } from 'vue';
// 获取父组件参数
const props = defineProps({
  //  弹层隐藏显示
  goodVisible: {
    type: Boolean,
    default: false,
  },
  //   触发的货道信息
  goodData: {
    type: Object,
    default: () => {},
  },
});
// 获取父组件的方法
const emit = defineEmits(['handleCloseGood']);
// ******定义变量******
const visible = ref(false); //货道弹层显示隐藏
const scrollStatus = ref('LEFT');
const listLoading = ref(false);
const vmType = ref({}); //获取货道基本信息
const channels = ref({}); //货道数据
const scroll = ref(null); //滚动条ref
// 监听货道弹层显示/隐藏
watch(
  () => props.goodVisible,
  (val) => {
    visible.value = val;
  }
);
// ******定义方法******
// 获取货道基本信息
const handleGoodOpen = () => {
  getVmType();
  channelList();
};
// 获取货道基本信息
const getVmType = async () => {
  const { data } = await getGoodsType(props.goodData.vmTypeId);
  vmType.value = data;
};
// 获取货道列表
const channelList = async () => {
  listLoading.value = true;
  const { data } = await getGoodsList(props.goodData.innerCode);
  channels.value = data;
  listLoading.value = false;
};
const computedCurrentIndex = (vmRowIndex, vmColIndex) => {
  return (vmRowIndex - 1) * vmType.value.vmCol + vmColIndex - 1;
};
// 关闭货道弹窗

const handleGoodcClose = () => {
    visible.value = false
    emit('handleCloseGood');
};
const handleClickPrevButton = () => {
  scroll.value.wrapRef.scrollLeft = 0;
  scrollStatus.value = 'LEFT';
};

const handleClickNextButton = () => {
  scroll.value.wrapRef.scrollLeft = scroll.value.wrapRef.scrollWidth;
  scrollStatus.value = 'RIGHT';
};
const currentIndex = ref(0);
const channelCode = ref('');
const skuDialogVisible = ref(false); //添加商品弹层
// 删除选中的商品
const openRemoveSkuDialog = (index, code) => {
  currentIndex.value = index;
  channelCode.value = code;
  channels.value[currentIndex.value].skuId = '0';
  channels.value[currentIndex.value].sku = undefined;
  // 删品 → 库存清零
  channels.value[currentIndex.value].currentCapacity = 0;
};
// 添加商品
const listQuery = ref({
  pageIndex: 1,
  pageSize: 10,
}); //搜索商品
const listSkuLoading = ref(false); //商品列表loading
const listSkuData = ref({}); //商品数据
const currentRow = ref({});
const pageCount = ref(0); //总页数
const channelModelView = ref({});
// 商品弹层列表
const handleListOpen = async () => {
  listSkuLoading.value = true;
  listQuery.value.skuName = listQuery.value.skuName || undefined;
  const data = await listSku(listQuery.value);
  listSkuData.value = data;
  pageCount.value = Math.ceil(data.total / 10);
  listSkuLoading.value = false;
};
// 打开商品选择弹层
const openSetSkuDialog = (index, code) => {
  currentIndex.value = index;
  channelCode.value = code;
  skuDialogVisible.value = true;
};
// 关闭商品详情
const handleListClose = () => {
  skuDialogVisible.value = false;
};
// 商品上一页
const handleClickPrev = () => {
  if (listQuery.value.pageIndex === 1) {
    return;
  }
  listQuery.value.pageIndex--;
  handleListOpen();
};
// 商品下一页
const handleClickNext = () => {
  if (listQuery.value.pageIndex === pageCount.value) {
    return;
  }
  listQuery.value.pageIndex++;
  handleListOpen();
};
// 搜索
const resetPageIndex = () => {
  listQuery.value.pageIndex = 1;
  handleListOpen();
};
// 商品选择
const handleCurrentChange = (i) => {
  // TODO：点击取消选中功能
  currentRow.value = listSkuData.value.rows[i];
};
// 确认商品选择
const handleSelectClick = (sku) => {
  handleListClose();
  const ch = channels.value[currentIndex.value];
  const oldSkuId = ch.skuId == null ? '0' : String(ch.skuId);
  const newSkuId = currentRow.value.skuId == null ? '0' : String(currentRow.value.skuId);

  ch.skuId = currentRow.value.skuId;
  ch.sku = {
    skuName: currentRow.value.skuName,
    skuImage: currentRow.value.skuImage,
  };

  // 换品 → 该货道库存清零（同一个商品重复选则不动库存）
  // 数据库那边的清零在 ChannelServiceImpl.setChannel 里做，这里只是让界面立刻正确
  if (oldSkuId !== newSkuId) {
    ch.currentCapacity = 0;
  }
};
// 确认货道提交
const handleClick = async () => {
  channelModelView.value.innerCode = props.goodData.innerCode;
  channelModelView.value.channelList = channels.value.map((item) => {
    return {
      innerCode: props.goodData.innerCode,
      channelCode: item.channelCode,
      skuId: item.skuId,
    };
  });
  const res = await channelConfig(channelModelView.value);
  if (res.code === 200) {
    proxy.$modal.msgSuccess('操作成功');
    visible.value = false
    emit('handleCloseGood');
  }
};

/* ========== 新增：智能补货建议 ========== */
const aiLoading = ref(false);

const suggestVisible = ref(false);
const suggestList = ref([]);
const fromFallback = ref(false);
const aiMeta = ref({ aiRecordId: '', modelName: '', costMs: 0, totalSuggest: 0, insight: '', risks: [] });

// 全部用普通函数，不用 computed，避免和项目的自动导入冲突
function needCount() {
  return suggestList.value.filter((i) => i.replenishQty > 0).length;
}

// 按优先级排序：紧急 > 关注 > 充足 > 空货道，同级别按建议量倒序
function sortedSuggest() {
  const order = { 紧急: 0, 关注: 1, 充足: 2, 空货道: 3 };
  return suggestList.value.slice().sort((a, b) => {
    const d = (order[a.priority] ?? 9) - (order[b.priority] ?? 9);
    if (d !== 0) return d;
    return (b.replenishQty || 0) - (a.replenishQty || 0);
  });
}

function tagType(priority) {
  if (priority === '紧急') return 'danger';
  if (priority === '关注') return 'warning';
  if (priority === '充足') return 'success';
  return 'info';
}

// 拉取建议
async function handleReplenishSuggest() {
  aiLoading.value = true;
  try {
    const { data } = await getReplenishSuggest(props.goodData.innerCode);
    suggestList.value = data.items || [];
    aiMeta.value = {
      aiRecordId: data.aiRecordId,
      modelName: data.modelName,
      costMs: data.costMs,
      totalSuggest: data.totalSuggest,
      insight: data.insight || '',
      risks: data.risks || [],
    };
    fromFallback.value = !!data.fromFallback;
    suggestVisible.value = true;
  } catch (e) {
    proxy.$modal.msgError('生成补货建议失败，请稍后重试');
  } finally {
    aiLoading.value = false;
  }
}

// ============================================================
// 采纳 → 不建单，只把建议预填到「添加运营工单」弹窗，由人确认
//
// 数据契约（工单页按这个结构读）：
// sessionStorage['replenish_prefill'] = {
//   innerCode: 'A1000001',
//   aiRecordId: 'xxx',
//   items: [{ channelCode, skuId, skuName, skuImage,
//             maxCapacity, currentCapacity, qty }]
// }
// skuId / skuImage 从本地 channels 里补，工单明细必须要 skuId
// ============================================================
const PREFILL_KEY = 'replenish_prefill';

// ------------------------------------------------------------
// 工单管理页的路由
//
// 按你的 sys_menu 实际配置：
//   2060 工单管理  parent_id=0     path=task      menu_type=M
//   2061 运营工单  parent_id=2060  path=business  menu_type=C
//   → 前端生成的路由是 /task/business（一级目录 path 前面自动补 /）
//
// 踩过的坑：Vue Router 的 404 兜底路由 /:pathMatch(.*)* 会匹配任意路径，
// 所以 resolve().matched.length > 0 恒成立，不能用来判断路由是否存在。
// 必须把「匹配到通配路由」的情况排除掉。
// ------------------------------------------------------------
const TASK_ROUTE_CANDIDATES = [
  '/task/business', // ← sys_menu 推导出来的真实路径
  '/manage/task/business',
  '/manage/business',
  '/task/index',
  '/business',
];

// 判断某条路由记录是不是 404 通配记录
function isWildcardRecord(record) {
  const p = (record && record.path) || '';
  return /\(\.\*\)/.test(p) || p.indexOf(':pathMatch') > -1;
}

// 真实存在的路由：matched 非空，且没有任何一条是通配记录
function routeExists(router, path) {
  try {
    const r = router.resolve(path);
    if (!r || !r.matched || !r.matched.length) return false;
    return r.matched.every((m) => !isWildcardRecord(m));
  } catch (e) {
    return false;
  }
}

// 从已注册路由里挑出所有「非通配」的记录
function realRoutes(router) {
  try {
    const all = router.getRoutes() || [];
    return all.filter((r) => !isWildcardRecord(r));
  } catch (e) {
    return [];
  }
}

function findTaskRoute() {
  const router = proxy.$router;

  // 1) 候选逐个验证（已排除通配路由干扰）
  for (let i = 0; i < TASK_ROUTE_CANDIDATES.length; i++) {
    const p = TASK_ROUTE_CANDIDATES[i];
    if (routeExists(router, p)) {
      console.log('[补货采纳] 命中工单页路由：', p);
      return p;
    }
  }

  // 2) 兜底：从已注册路由里精确找 path 含 business 的（排除运维 operation/repair）
  const list = realRoutes(router);
  const byBusiness = list.filter(
    (r) => /business/i.test(r.path || '') && !/repair|operation/i.test(r.path || '')
  );
  if (byBusiness.length) {
    console.log('[补货采纳] 兜底命中工单页路由：', byBusiness[0].path);
    return byBusiness[0].path;
  }

  // 3) 再兜底：path 含 task 的
  const byTask = list.filter((r) => /task/i.test(r.path || ''));
  if (byTask.length) {
    console.log('[补货采纳] 兜底命中工单页路由(task)：', byTask[0].path);
    return byTask[0].path;
  }

  // 打印一下现有路由，方便你在控制台直接看
  console.warn(
    '[补货采纳] 没找到工单页路由。当前已注册路由：',
    list.map((r) => r.path)
  );
  return null;
}

function handleAdopt() {
  // 货道号 → 货道对象，用来补 skuId / skuImage
  const channelMap = {};
  (channels.value || []).forEach((c) => {
    if (c && c.channelCode != null) {
      channelMap[String(c.channelCode)] = c;
    }
  });

  const items = suggestList.value
    .filter((i) => i.replenishQty > 0)
    .map((i) => {
      const ch = channelMap[String(i.channelCode)] || {};
      return {
        channelCode: i.channelCode,
        skuId: ch.skuId != null ? ch.skuId : i.skuId,
        skuName: i.skuName || (ch.sku ? ch.sku.skuName : ''),
        skuImage: ch.sku ? ch.sku.skuImage : '',
        maxCapacity: i.maxCapacity != null ? i.maxCapacity : ch.maxCapacity,
        currentCapacity:
          i.currentCapacity != null ? i.currentCapacity : ch.currentCapacity,
        qty: i.replenishQty,
      };
    });

  if (!items.length) {
    proxy.$modal.msgWarning('没有需要补货的货道');
    return;
  }

  try {
    sessionStorage.setItem(
      PREFILL_KEY,
      JSON.stringify({
        innerCode: props.goodData.innerCode,
        aiRecordId: aiMeta.value.aiRecordId,
        items,
      })
    );
  } catch (e) {
    proxy.$modal.msgError('浏览器存储不可用，无法携带建议数据');
    return;
  }

  suggestVisible.value = false;

  // 跳转到工单管理，页面 mounted / activated 时读 sessionStorage 自动打开新增弹窗
  const route = findTaskRoute();
  if (route) {
    proxy.$modal.msgSuccess(
      `已带入 ${items.length} 个货道的建议，请在工单弹窗中确认后再提交`
    );
    proxy.$router.push(route);
  } else {
    // 探测不到路由：不跳，避免白屏 404。数据已存，手动进菜单照样生效
    proxy.$modal.msgWarning(
      `建议数据已保存（${items.length} 个货道），请从左侧菜单打开「运营工单」页面，弹窗会自动带出`
    );
  }
}
</script>
// <style lang="scss" scoped src="../index.scss"></style>
