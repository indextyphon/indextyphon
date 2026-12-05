<template>
  <div class="app-container">
    <el-form
      :model="queryParams"
      ref="queryRef"
      :inline="true"
      v-show="showSearch"
      label-width="68px"
    >
      <el-form-item label="工单编号" prop="taskCode">
        <el-input
          v-model="queryParams.taskCode"
          placeholder="请输入工单编号"
          clearable
          @keyup.enter="handleQuery"
        />
      </el-form-item>
      <el-form-item label="工单状态" prop="taskStatus">
        <el-select
          v-model="queryParams.taskStatus"
          placeholder="请选择工单状态"
          clearable
        >
          <el-option
            v-for="dict in task_status"
            :key="dict.value"
            :label="dict.label"
            :value="dict.value"
          />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleQuery"
          >搜索</el-button
        >
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button
          type="primary"
          plain
          icon="Plus"
          @click="handleAdd"
          v-hasPermi="['manage:task:add']"
          >新增</el-button
        >
        <el-button type="primary" plain @click="openTaskConfig"
          >工单配置</el-button
        >
      </el-col>
      <right-toolbar
        v-model:showSearch="showSearch"
        @queryTable="getList"
      ></right-toolbar>
    </el-row>

    <el-table
      v-loading="loading"
      :data="taskList"
      @selection-change="handleSelectionChange"
    >
      <el-table-column type="selection" width="55" align="center" />
      <el-table-column
        label="序号"
        type="index"
        width="50"
        align="center"
        prop="taskId"
      />
      <el-table-column label="工单编号" align="center" prop="taskCode" />
      <el-table-column label="设备编号" align="center" prop="innerCode" />
      <el-table-column
        label="工单类型"
        align="center"
        prop="taskType.typeName"
      />
      <el-table-column label="工单方式" align="center" prop="createType">
        <template #default="scope">
          <dict-tag :options="task_create_type" :value="scope.row.createType" />
        </template>
      </el-table-column>
      <el-table-column label="工单状态" align="center" prop="taskStatus">
        <template #default="scope">
          <dict-tag :options="task_status" :value="scope.row.taskStatus" />
        </template>
      </el-table-column>
      <el-table-column label="运营人员" align="center" prop="userName" />
      <el-table-column
        label="创建时间"
        align="center"
        prop="createTime"
        width="180"
      >
        <template #default="scope">
          <span>{{
            parseTime(scope.row.createTime, '{y}-{m}-{d} {h}:{i}:{s}')
          }}</span>
        </template>
      </el-table-column>
      <el-table-column
        label="操作"
        align="center"
        class-name="small-padding fixed-width"
      >
        <template #default="scope">
          <el-button
            link
            type="primary"
            @click="openTaskDetailDialog(scope.row)"
            v-hasPermi="['manage:task:edit']"
            >查看详情</el-button
          >
        </template>
      </el-table-column>
    </el-table>

    <pagination
      v-show="total > 0"
      :total="total"
      v-model:page="queryParams.pageNum"
      v-model:limit="queryParams.pageSize"
      @pagination="getList"
    />

    <!-- 添加工单对话框 -->
    <el-dialog :title="title" v-model="open" width="500px" append-to-body>
      <!-- ===== 新增：AI 预填提示条 ===== -->
      <el-alert
        v-if="prefillTip"
        type="success"
        show-icon
        :closable="false"
        :title="prefillTip"
        style="margin-bottom: 12px"
      />
      <!-- ===== end ===== -->
      <el-form ref="taskRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="设备编号" prop="innerCode">
          <el-input
            v-model="form.innerCode"
            placeholder="请输入设备编号"
            @blur="handleCode"
          />
        </el-form-item>
        <el-form-item label="工单类型" prop="productTypeId">
          <el-select
            v-model="form.productTypeId"
            placeholder="请选择工单类型"
            clearable
          >
            <el-option
              v-for="dict in taskTypeList"
              :key="dict.typeId"
              :label="dict.typeName"
              :value="dict.typeId"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="补货数量：" prop="details">
          <el-button type="text" @click="channelDetails">
            <el-icon> <List /> </el-icon>补货清单
            <span
              v-if="form.details && form.details.length"
              style="color: #f56c6c; margin-left: 4px"
            >
              （{{ form.details.length }} 个货道 /
              {{ detailTotalQty() }} 件）
            </span>
          </el-button>
        </el-form-item>
        <el-form-item label="运营人员：" prop="userId">
          <el-select
            v-model="form.userId"
            placeholder="请选择"
            :filterable="true"
          >
            <el-option
              v-for="(item, index) in userList"
              :key="index"
              :label="item.userName"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="备注" prop="desc">
          <el-input
            type="textarea"
            v-model="form.desc"
            placeholder="请输入备注"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" @click="submitForm">确 定</el-button>
          <el-button @click="cancel">取 消</el-button>
        </div>
      </template>
    </el-dialog>
    <!-- 查看详情组件 -->
    <DetailDialog
      :detailVisible="detailVisible"
      :taskId="taskId"
      :taskDada="form"
      :detailData="detailData"
      @getList="getList"
      @handleClose="handleClose"
      @handleAdd="handleAdd"
    ></DetailDialog>
    <!-- end -->
    <!-- 补货详情 -->
    <ReplenishmentDialog
      :channelVisible="channelVisible"
      :innerCode="form.innerCode"
      :prefillItems="prefillItems"
      @getDetailList="getDetailList"
      @handleClose="channelDetailsClose"
    ></ReplenishmentDialog>
    <!-- end -->
    <!-- 工单配置 -->
    <TaskConfig
      :taskConfigVisible="taskConfigVisible"
      @handleClose="handleConfigClose"
    ></TaskConfig>
    <!-- end -->
  </div>
</template>

<script setup name="Task">
import {
  listTask,
  getTask,
  delTask,
  addTask,
  updateTask,
  getBusinessList,
  getTaskDetails,
} from '@/api/manage/task';
import { listTaskType } from '@/api/manage/taskType';
import { loadAllParams } from '@/api/page';
// 组件
import DetailDialog from './components/business-detail-dialog.vue'; //详情组件
import ReplenishmentDialog from './components/business-replenishment-dialog.vue'; //补货组件
import TaskConfig from './components/task-config.vue';
const { proxy } = getCurrentInstance();
const { task_status, task_create_type } = proxy.useDict(
  'task_status',
  'task_create_type'
);

const taskList = ref([]);
const open = ref(false);
const loading = ref(true);
const showSearch = ref(true);
const ids = ref([]);
const single = ref(true);
const multiple = ref(true);
const total = ref(0);
const title = ref('');
const detailVisible = ref(false); //查看详情弹层显示/隐藏
const taskId = ref(null); //工单id
const taskDada = ref({}); //工单详情
const userList = ref([]); //运维人员
const channelVisible = ref(false); //补货弹层
const detailData = ref([]); //货道列表
const taskConfigVisible = ref(false); //工单配置弹层
// ===== 新增：AI 预填相关 =====
const prefillItems = ref([]); // 传给补货详情弹窗的初始建议（[{channelCode, qty}]）
const prefillTip = ref(''); // 弹窗顶部提示文案
const data = reactive({
  form: {},
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    taskCode: null,
    taskStatus: null,
    createType: null,
    innerCode: null,
    userName: null,
    regionId: null,
    desc: null,
    productTypeId: null,
    userId: null,
    addr: null,
    params: { isRepair: false },
  },
  rules: {
    innerCode: [
      { required: true, message: '设备编号不能为空', trigger: 'blur' },
    ],
    productTypeId: [
      { required: true, message: '设备类型不能为空', trigger: 'blur' },
    ],
    // details: [{ required: true, message: '补货数量不能为空', trigger: 'blur' }],

    userId: [{ required: true, message: '人员不能为空', trigger: 'blur' }],
    desc: [{ required: true, message: '备注不能为空', trigger: 'blur' }],
  },
});

const { queryParams, form, rules } = toRefs(data);

/** 查询运营工单列表 */
function getList() {
  loading.value = true;
  listTask(queryParams.value).then((response) => {
    taskList.value = response.rows;
    total.value = response.total;
    loading.value = false;
  });
}

// 取消按钮
function cancel() {
  open.value = false;
  reset();
}

// 表单重置
function reset() {
  form.value = {
    taskId: null,
    taskCode: null,
    taskStatus: null,
    createType: null,
    innerCode: null,
    userId: null,
    userName: null,
    regionId: null,
    desc: null,
    productTypeId: null,
    addr: null,
    createTime: null,
    updateTime: null,
    details: [],
  };
  proxy.resetForm('taskRef');
}

/** 搜索按钮操作 */
function handleQuery() {
  queryParams.value.pageNum = 1;
  getList();
}

/** 重置按钮操作 */
function resetQuery() {
  proxy.resetForm('queryRef');
  handleQuery();
}

// 多选框选中数据
function handleSelectionChange(selection) {
  ids.value = selection.map((item) => item.taskId);
  single.value = selection.length != 1;
  multiple.value = !selection.length;
}

/** 新增按钮操作 */
function handleAdd(val) {
  if (val === 'anew') {
    taskInfo();
    getUserList();
  } else {
    taskId.value = '';
  }
  reset();
  open.value = true;
  title.value = '添加运营工单';
}

/** 提交按钮 */
function submitForm() {
  proxy.$refs['taskRef'].validate((valid) => {
    if (valid) {
      const data = form.value;
      form.value = {
        innerCode: data.innerCode,
        userId: data.userId,
        productTypeId: data.productTypeId,
        desc: data.desc,
        createType: 1,
        details: data.details,
      };
      addTask(form.value).then((response) => {
        proxy.$modal.msgSuccess('新增成功');
        open.value = false;
        getList();
      });
    }
  });
}

/** 删除按钮操作 */
function handleDelete(row) {
  const _taskIds = row.taskId || ids.value;
  proxy.$modal
    .confirm('是否确认删除运营工单编号为"' + _taskIds + '"的数据项？')
    .then(function () {
      return delTask(_taskIds);
    })
    .then(() => {
      getList();
      proxy.$modal.msgSuccess('删除成功');
    })
    .catch(() => {});
}

/** 导出按钮操作 */
function handleExport() {
  proxy.download(
    'manage/task/export',
    {
      ...queryParams.value,
    },
    `task_${new Date().getTime()}.xlsx`
  );
}

// 查询工单类型列表
const taskTypeList = ref([]);
function getTaskTypeList() {
  // 默认时获取所有得工单类型，需要用type区别开，1:运维工单类型，2:运营工单类型
  const page = {
    ...loadAllParams,
    type: 2,
  };
  return listTaskType(page).then((response) => {
    taskTypeList.value = response.rows;
  });
}
// 填写设备编号后
const handleCode = () => {
  if (form.value.innerCode) {
    getUserList();
  }
};
// 获取运营人员列表
const getUserList = () => {
  getBusinessList(form.value.innerCode).then((response) => {
    userList.value = response.data;
  });
};
// 获取工单详情
const taskInfo = () => {
  let dataArr = [];
  let obj = {};
  getTask(taskId.value).then((response) => {
    form.value = response.data;
  });
  // 获取货道列表
  getTaskDetails(taskId.value).then((res) => {
    detailData.value = res.data;
    detailData.value.map((taskDetail) => {
      obj = {
        channelCode: taskDetail.channelCode,
        expectCapacity: taskDetail.expectCapacity,
        skuId: taskDetail.skuId,
        skuName: taskDetail.skuName,
        skuImage: taskDetail.skuImage,
      };
      dataArr.push(obj);
    });
    form.value.details = dataArr;
  });
};
// 查看详情
const openTaskDetailDialog = (row) => {
  taskId.value = row.taskId;
  taskInfo();
  detailVisible.value = true;
};
// 关闭详情弹层
const handleClose = () => {
  detailVisible.value = false;
};
// 补货清单
const channelDetails = () => {
  proxy.$refs['taskRef'].validateField('innerCode', (error) => {
    if (!error) {
      return;
    }
    channelVisible.value = true;
  });
};
// 关闭补货清单
const channelDetailsClose = () => {
  channelVisible.value = false;
};
// 获取货道清单数据
const getDetailList = (val) => {
  form.value.details = val;
  // 已经落到表单里了，清掉预填源，下次打开补货清单恢复默认「补满」
  prefillItems.value = [];
};
// 打开工单配置弹层
const openTaskConfig = () => {
  taskConfigVisible.value = true;
};
// 关闭工单配置弹层
const handleConfigClose = () => {
  taskConfigVisible.value = false;
};
// 补货清单总件数（弹窗上展示）
const detailTotalQty = () => {
  const list = form.value.details || [];
  return list.reduce((s, i) => s + (Number(i.expectCapacity) || 0), 0);
};

/* ============================================================
 * 新增：接收「智能补货建议 → 带入补货清单」的跳转数据
 *
 * ChannelDialog.vue 里 handleAdopt 写入：
 * sessionStorage['replenish_prefill'] = {
 *   innerCode, aiRecordId,
 *   items: [{ channelCode, skuId, skuName, skuImage,
 *             maxCapacity, currentCapacity, qty }]
 * }
 * 这里读出来后：
 *   1) 打开「添加运营工单」弹窗
 *   2) 回填 设备编号 / 工单类型 / 备注 / 补货明细
 *   3) 自动打开「补货清单」，把每个货道的「补满数量」覆盖成 AI 建议量
 * 最终是否建单，由人点「确定」决定
 * ============================================================ */
const PREFILL_KEY = 'replenish_prefill';
let pendingPrefill = null; // 已从 sessionStorage 取出、尚未落到表单的数据
let prefillApplied = false; // 防止 onMounted / onActivated 重复回填

// 读一次就删，避免 keep-alive 二次激活时重复触发
function readPrefill() {
  if (pendingPrefill) return pendingPrefill;
  let raw = null;
  try {
    raw = sessionStorage.getItem(PREFILL_KEY);
  } catch (e) {
    return null;
  }
  if (!raw) return null;
  try {
    sessionStorage.removeItem(PREFILL_KEY);
  } catch (e) {}
  try {
    pendingPrefill = JSON.parse(raw);
  } catch (e) {
    pendingPrefill = null;
  }
  return pendingPrefill;
}

// 从工单类型里找「补货工单」，返回 typeId；找不到返回 null
function matchReplenishTypeId() {
  const t = taskTypeList.value.find(
    (x) => (x.typeName || '').indexOf('补货') > -1
  );
  return t && t.typeId ? t.typeId : null;
}

function applyPrefill() {
  const data = readPrefill();
  if (!data || prefillApplied) return;
  const items = Array.isArray(data.items) ? data.items : [];
  if (!data.innerCode || !items.length) return;

  // 1. 先走正常的新增流程（内部会 reset，所以必须在 reset 之后再赋值）
  handleAdd();

  // 2. 回填基础信息
  form.value.innerCode = data.innerCode;
  const totalQty = items.reduce((s, i) => s + (Number(i.qty) || 0), 0);
  form.value.desc =
    '【AI补货建议】自动带入 ' + items.length + ' 个货道 / ' + totalQty + ' 件';
  // 类型列表可能还没回来，先给兜底 2（与详情弹窗的判断保持一致），回来后再校正
  form.value.productTypeId = matchReplenishTypeId() || 2;

  // 3. 预填明细：保证用户不进补货清单、直接点「确定」也有数据
  form.value.details = items.map((it) => ({
    channelCode: it.channelCode,
    expectCapacity: Number(it.qty) || 0,
    skuId: it.skuId,
    skuName: it.skuName,
    skuImage: it.skuImage,
  }));

  // 4. 把建议交给补货清单弹窗，打开时按货道号覆盖「补满数量」
  prefillItems.value = items;
  prefillTip.value =
    '已带入 AI 建议：' + items.length + ' 个货道 / ' + totalQty + ' 件，可修改数量后再提交';

  // 5. 拉运营人员、自动展开补货清单
  getUserList();
  channelVisible.value = true;

  prefillApplied = true;
  pendingPrefill = null;
}

// keep-alive 命中时只有 onActivated，未缓存时只有 onMounted，两个都挂，内部幂等
onMounted(() => applyPrefill());
onActivated(() => applyPrefill());

getTaskTypeList().then(() => {
  // 类型列表可能比预填慢回来，回来后再校正一次
  if (!prefillApplied) return;
  const realId = matchReplenishTypeId();
  if (realId) form.value.productTypeId = realId;
});

getList();
</script>
<style lang="scss" scoped src="./index.scss"></style>
