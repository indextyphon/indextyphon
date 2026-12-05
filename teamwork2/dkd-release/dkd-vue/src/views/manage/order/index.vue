<template>
  <div class="app-container">
    <!-- ========== 搜索区 ========== -->
    <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" label-width="80px">
      <el-form-item label="订单编号" prop="orderNo">
        <el-input v-model="queryParams.orderNo" placeholder="请输入订单编号" clearable style="width: 190px"
                  @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="设备编号" prop="innerCode">
        <el-input v-model="queryParams.innerCode" placeholder="如 A1000001" clearable style="width: 150px"
                  @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="货道编号" prop="channelCode">
        <el-input v-model="queryParams.channelCode" placeholder="如 1-1" clearable style="width: 110px"
                  @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="商品名称" prop="skuName">
        <el-input v-model="queryParams.skuName" placeholder="请输入商品名称" clearable style="width: 150px"
                  @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="订单状态" prop="status">
        <el-select v-model="queryParams.status" placeholder="全部" clearable style="width: 130px">
          <el-option v-for="d in ORDER_STATUS" :key="d.value" :label="d.label" :value="d.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="支付状态" prop="payStatus">
        <el-select v-model="queryParams.payStatus" placeholder="全部" clearable style="width: 130px">
          <el-option v-for="d in PAY_STATUS" :key="d.value" :label="d.label" :value="d.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="交易时间">
        <el-date-picker v-model="daterangeTradeTime" type="daterange" value-format="YYYY-MM-DD"
                        range-separator="-" start-placeholder="开始日期" end-placeholder="结束日期"
                        style="width: 240px" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <!-- ========== 工具栏 ========== -->
    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button type="primary" plain icon="Plus" @click="handleAdd"
                   v-hasPermi="['manage:order:add']">新增</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="success" plain icon="Edit" :disabled="single" @click="handleUpdate"
                   v-hasPermi="['manage:order:edit']">修改</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="danger" plain icon="Delete" :disabled="multiple" @click="handleDelete"
                   v-hasPermi="['manage:order:remove']">删除</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="warning" plain icon="Download" @click="handleExport"
                   v-hasPermi="['manage:order:export']">导出</el-button>
      </el-col>
      <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
    </el-row>

    <!-- ========== 列表 ========== -->
    <el-table v-loading="loading" :data="orderList" @selection-change="handleSelectionChange"
              show-summary :summary-method="summaryMethod" border>
      <el-table-column type="selection" width="50" align="center" />
      <el-table-column label="订单编号" align="center" prop="orderNo" width="180" show-overflow-tooltip />
      <el-table-column label="交易时间" align="center" prop="tradeTime" width="160">
        <template #default="scope">
          <span>{{ parseTime(scope.row.tradeTime, '{y}-{m}-{d} {h}:{i}:{s}') }}</span>
        </template>
      </el-table-column>
      <el-table-column label="设备编号" align="center" prop="innerCode" width="110" />
      <el-table-column label="货道" align="center" prop="channelCode" width="70" />
      <el-table-column label="商品名称" align="center" prop="skuName" min-width="110" show-overflow-tooltip />
      <el-table-column label="单价" align="center" prop="price" width="90">
        <template #default="scope">
          <span>{{ fenToYuan(scope.row.price) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="实付金额" align="center" prop="amount" width="100">
        <template #default="scope">
          <span class="money">{{ fenToYuan(scope.row.amount) }}</span>
        </template>
      </el-table-column>

      <!-- 支付方式：本地映射，兼容 alipay/1、wechat/2 两种历史写法 -->
      <el-table-column label="支付方式" align="center" prop="payType" width="95">
        <template #default="scope">
          <span>{{ payTypeLabel(scope.row.payType) }}</span>
        </template>
      </el-table-column>

      <!-- 支付状态：本地映射，不依赖字典 -->
      <el-table-column label="支付状态" align="center" prop="payStatus" width="100">
        <template #default="scope">
          <el-tag :type="payStatusTag(scope.row.payStatus)" size="small" effect="light">
            {{ mapLabel(PAY_STATUS, scope.row.payStatus) }}
          </el-tag>
        </template>
      </el-table-column>

      <!-- 订单状态：本地映射，不依赖字典 -->
      <el-table-column label="订单状态" align="center" prop="status" width="100">
        <template #default="scope">
          <el-tag :type="orderStatusTag(scope.row.status)" size="small" effect="light">
            {{ mapLabel(ORDER_STATUS, scope.row.status) }}
          </el-tag>
        </template>
      </el-table-column>

      <el-table-column label="数据来源" align="center" prop="dataSource" width="95">
        <template #default="scope">
          <el-tag v-if="Number(scope.row.dataSource) === 1" type="warning" size="small">模拟</el-tag>
          <el-tag v-else type="success" size="small">真实</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="点位地址" align="center" prop="addr" min-width="170" show-overflow-tooltip />
      <el-table-column label="操作" align="center" width="130" fixed="right" class-name="small-padding fixed-width">
        <template #default="scope">
          <el-button link type="primary" icon="Edit" @click="handleUpdate(scope.row)"
                     v-hasPermi="['manage:order:edit']">修改</el-button>
          <el-button link type="primary" icon="Delete" @click="handleDelete(scope.row)"
                     v-hasPermi="['manage:order:remove']">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum"
                v-model:limit="queryParams.pageSize" @pagination="getList" />

    <!-- ========== 新增 / 修改 ========== -->
    <el-dialog :title="title" v-model="open" width="640px" append-to-body>
      <el-form ref="orderRef" :model="form" :rules="rules" label-width="90px">
        <el-row>
          <el-col :span="12">
            <el-form-item label="订单编号" prop="orderNo">
              <el-input v-model="form.orderNo" placeholder="请输入订单编号" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="交易时间" prop="tradeTime">
              <el-date-picker v-model="form.tradeTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss"
                              placeholder="请选择交易时间" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="设备编号" prop="innerCode">
              <el-input v-model="form.innerCode" placeholder="请输入设备编号" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="货道编号" prop="channelCode">
              <el-input v-model="form.channelCode" placeholder="如 1-1" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="商品名称" prop="skuName">
              <el-input v-model="form.skuName" placeholder="请输入商品名称" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="skuId" prop="skuId">
              <el-input v-model="form.skuId" placeholder="请输入 skuId" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="商品单价" prop="price">
              <el-input v-model="form.price" placeholder="单位：分，如 300">
                <template #append>分</template>
              </el-input>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="实付金额" prop="amount">
              <el-input v-model="form.amount" placeholder="单位：分，如 300">
                <template #append>分</template>
              </el-input>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="支付方式" prop="payType">
              <el-select v-model="form.payType" placeholder="请选择支付方式" style="width: 100%">
                <el-option v-for="d in PAY_TYPES" :key="d.value" :label="d.label" :value="d.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="支付状态" prop="payStatus">
              <el-select v-model="form.payStatus" placeholder="请选择支付状态" style="width: 100%">
                <el-option v-for="d in PAY_STATUS" :key="d.value" :label="d.label" :value="d.value" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="订单状态" prop="status">
              <el-select v-model="form.status" placeholder="请选择订单状态" style="width: 100%">
                <el-option v-for="d in ORDER_STATUS" :key="d.value" :label="d.label" :value="d.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="数据来源" prop="dataSource">
              <el-select v-model="form.dataSource" placeholder="请选择数据来源" style="width: 100%">
                <el-option label="真实设备" :value="0" />
                <el-option label="模拟生成" :value="1" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="点位地址" prop="addr">
          <el-input v-model="form.addr" placeholder="请输入点位地址" />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" @click="submitForm">确 定</el-button>
          <el-button @click="cancel">取 消</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup name="Order">
import { listOrder, getOrder, delOrder, addOrder, updateOrder } from "@/api/manage/order";

const { proxy } = getCurrentInstance();

/* ==========================================================
 * 状态字典：改成本地常量，不再依赖 sys_dict_data
 * 原因：库里 vm_pay_status 的 1 被配成了「未支付」，
 *      导致 payStatus=1 的订单在列表显示错误。
 * 若以后要恢复字典驱动，把这里的常量删掉、
 * 并把模板里的映射换回 <dict-tag> 即可。
 * ========================================================== */

// 订单状态：0-待支付 1-支付完成 2-出货成功 3-出货失败 4-已取消
const ORDER_STATUS = [
  { value: 0, label: "待支付" },
  { value: 1, label: "支付完成" },
  { value: 2, label: "出货成功" },
  { value: 3, label: "出货失败" },
  { value: 4, label: "已取消" }
];

// 支付状态：0-未支付 1-支付完成 2-退款中 3-退款完成
const PAY_STATUS = [
  { value: 0, label: "未支付" },
  { value: 1, label: "支付完成" },
  { value: 2, label: "退款中" },
  { value: 3, label: "退款完成" }
];

// 支付方式：历史数据存 alipay/wechat，新代码可能存 1/2，这里统一兼容
const PAY_TYPES = [
  { value: "alipay", label: "支付宝" },
  { value: "wxpay",   label: "微信" },
  { value: "wechat", label: "微信" }
];

// 数字写法 -> 字符串写法的别名表
const PAY_TYPE_ALIAS = { "1": "alipay", "2": "wechat" };

const orderList = ref([]);
const open = ref(false);
const loading = ref(true);
const showSearch = ref(true);
const ids = ref([]);
const single = ref(true);
const multiple = ref(true);
const total = ref(0);
const title = ref("");
const daterangeTradeTime = ref([]);

const data = reactive({
  form: {},
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    orderNo: null,
    innerCode: null,
    channelCode: null,
    skuName: null,
    status: null,
    payStatus: null,
    tradeTime: null
  },
  rules: {
    orderNo: [{ required: true, message: "订单编号不能为空", trigger: "blur" }],
    innerCode: [{ required: true, message: "设备编号不能为空", trigger: "blur" }],
    amount: [{ required: true, message: "实付金额不能为空", trigger: "blur" }],
    price: [{ required: true, message: "商品单价不能为空", trigger: "blur" }]
  }
});

const { queryParams, form, rules } = toRefs(data);

/** 通用取值 -> 标签，类型不用管（0 和 "0" 都能匹配） */
function mapLabel(list, val) {
  if (val === null || val === undefined || val === "") return "-";
  const hit = list.find(d => String(d.value) === String(val));
  return hit ? hit.label : String(val);
}

/** 支付方式标签，兼容 alipay/1、wechat/2 */
function payTypeLabel(val) {
  if (val === null || val === undefined || val === "") return "-";
  const key = PAY_TYPE_ALIAS[String(val)] || String(val);
  const hit = PAY_TYPES.find(d => d.value === key);
  return hit ? hit.label : String(val);
}

/** 支付状态标签颜色 */
function payStatusTag(val) {
  const v = String(val);
  if (v === "1") return "success";
  if (v === "2" || v === "3") return "warning";
  return "info";
}

/** 订单状态标签颜色 */
function orderStatusTag(val) {
  const v = String(val);
  if (v === "2") return "success";
  if (v === "3") return "danger";
  if (v === "1") return "primary";
  return "info";
}

/** 分 -> 元 */
function fenToYuan(val) {
  if (val === null || val === undefined || val === "") return "-";
  return "¥" + (Number(val) / 100).toFixed(2);
}

/** 表格底部合计 */
function summaryMethod({ columns, data }) {
  const moneyCols = ["price", "amount", "bill"];
  return columns.map((col, index) => {
    if (index === 0) return "合计";
    if (moneyCols.includes(col.property)) {
      const sum = data.reduce((acc, row) => acc + (Number(row[col.property]) || 0), 0);
      return "¥" + (sum / 100).toFixed(2);
    }
    return "";
  });
}

/** 查询订单列表 */
function getList() {
  loading.value = true;
  proxy.addDateRange(queryParams.value, daterangeTradeTime.value, "TradeTime");
  listOrder(queryParams.value).then(response => {
    orderList.value = response.rows;
    total.value = response.total;
    loading.value = false;
  }).catch(() => {
    loading.value = false;
  });
}

function cancel() {
  open.value = false;
  reset();
}

function reset() {
  form.value = {
    id: null,
    orderNo: null,
    tradeTime: null,
    innerCode: null,
    channelCode: null,
    skuId: null,
    skuName: null,
    price: null,
    amount: null,
    payType: null,
    payStatus: null,
    status: null,
    dataSource: 1,
    addr: null
  };
  proxy.resetForm("orderRef");
}

function handleQuery() {
  queryParams.value.pageNum = 1;
  getList();
}

function resetQuery() {
  daterangeTradeTime.value = [];
  proxy.resetForm("queryRef");
  handleQuery();
}

function handleSelectionChange(selection) {
  ids.value = selection.map(item => item.id);
  single.value = selection.length != 1;
  multiple.value = !selection.length;
}

function handleAdd() {
  reset();
  open.value = true;
  title.value = "添加订单";
}

function handleUpdate(row) {
  reset();
  const _id = row.id || ids.value;
  getOrder(_id).then(response => {
    form.value = response.data;
    open.value = true;
    title.value = "修改订单";
  });
}

function submitForm() {
  proxy.$refs["orderRef"].validate(valid => {
    if (valid) {
      if (form.value.id != null) {
        updateOrder(form.value).then(() => {
          proxy.$modal.msgSuccess("修改成功");
          open.value = false;
          getList();
        });
      } else {
        addOrder(form.value).then(() => {
          proxy.$modal.msgSuccess("新增成功");
          open.value = false;
          getList();
        });
      }
    }
  });
}

function handleDelete(row) {
  const _ids = row.id || ids.value;
  proxy.$modal.confirm('是否确认删除订单编号为"' + (row.orderNo || _ids) + '"的数据项？').then(function () {
    return delOrder(_ids);
  }).then(() => {
    getList();
    proxy.$modal.msgSuccess("删除成功");
  }).catch(() => {});
}

function handleExport() {
  proxy.addDateRange(queryParams.value, daterangeTradeTime.value, "TradeTime");
  proxy.download('manage/order/export', {
    ...queryParams.value
  }, `订单_${new Date().getTime()}.xlsx`);
}

getList();
</script>

<style scoped>
.money {
  color: #f56c6c;
  font-weight: 600;
}
</style>
