<template>
  <div class="app-container">
    <el-form
      :model="queryParams"
      ref="queryRef"
      :inline="true"
      v-show="showSearch"
      label-width="68px"
    >
      <el-form-item label="设备编号" prop="innerCode">
        <el-input
          v-model="queryParams.innerCode"
          placeholder="请输入设备编号"
          clearable
          @keyup.enter="handleQuery"
        />
      </el-form-item>

      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <el-table
      v-loading="loading"
      :data="vmList"
      @selection-change="handleSelectionChange"
    >
      <el-table-column label="序号" type="index" width="55" align="center" />
      <el-table-column label="设备编号" align="center" prop="innerCode" />
      <el-table-column label="设备型号" align="center" prop="vmTypeId">
        <template #default="scope">
          {{ nameOf('vmType', scope.row.vmTypeId) }}
        </template>
      </el-table-column>
      <el-table-column
        label="详细地址"
        align="left"
        prop="addr"
        show-overflow-tooltip="true"
      />

      <el-table-column label="运营状态" align="center" prop="vmStatus">
        <template #default="scope">
          <span>{{ scope.row.vmStatus == 1 ? '运营中' : '未投放' }}</span>
        </template>
      </el-table-column>

      <el-table-column label="设备状态" align="center" prop="vmStatus">
        <template #default="scope">
          <span>{{ runningText(scope.row.runningStatus) }}</span>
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
            @click="getVmInfo(scope.row)"
            v-hasPermi="['manage:vm:query']"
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

    <!-- ========== 设备详情 ========== -->
    <el-dialog :title="title" v-model="open" width="760px" append-to-body>
      <el-form label-width="110px" class="vm-detail-form">
        <el-row>
          <el-col :span="12">
            <el-form-item label="设备编号：">
              {{ form.innerCode || '--' }}
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="设备型号：">
              {{ nameOf('vmType', form.vmTypeId) }}
            </el-form-item>
          </el-col>

          <el-col :span="12">
            <el-form-item label="所属点位：">
              {{ nameOf('node', form.nodeId) }}
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="所属区域：">
              {{ nameOf('region', form.regionId) }}
            </el-form-item>
          </el-col>

          <el-col :span="12">
            <el-form-item label="合作商：">
              {{ nameOf('partner', form.partnerId) }}
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="商业类型：">
              {{ businessTypeText(form.businessType) }}
            </el-form-item>
          </el-col>

          <el-col :span="12">
            <el-form-item label="运营状态：">
              <el-tag
                :type="form.vmStatus == 1 ? 'success' : 'info'"
                size="small"
              >
                {{ form.vmStatus == 1 ? '运营中' : '未投放' }}
              </el-tag>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="设备状态：">
              <el-tag
                :type="isRunningOk() ? 'success' : 'danger'"
                size="small"
              >
                {{ isRunningOk() ? '正常' : '异常' }}
              </el-tag>
              <span
                v-if="runningRemark()"
                style="margin-left: 6px; color: #909399; font-size: 12px"
              >
                {{ runningRemark() }}
              </span>
            </el-form-item>
          </el-col>

          <el-col :span="12">
            <el-form-item label="货道容量：">
              {{
                form.channelMaxCapacity != null && form.channelMaxCapacity !== ''
                  ? form.channelMaxCapacity + ' 个'
                  : '--'
              }}
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="最后补货：">
              {{ fmtTime(form.lastSupplyTime) }}
            </el-form-item>
          </el-col>

          <el-col :span="24">
            <el-form-item label="详细地址：">
              <div class="addr-text">
                <el-icon><Location /></el-icon>
                <span>{{ form.addr || '--' }}</span>
              </div>
            </el-form-item>
          </el-col>

          <el-col :span="12">
            <el-form-item label="经度：">
              {{ coordOf('lng') }}
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="纬度：">
              {{ coordOf('lat') }}
            </el-form-item>
          </el-col>

          <el-col :span="12">
            <el-form-item label="设备策略：">
              {{ nameOf('policy', form.policyId) }}
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="客户端ID：">
              {{ form.clientId || '--' }}
            </el-form-item>
          </el-col>

          <el-col :span="12">
            <el-form-item label="创建时间：">
              {{ fmtTime(form.createTime) }}
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="更新时间：">
              {{ fmtTime(form.updateTime) }}
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button @click="copyRaw">复制原始数据</el-button>
          <el-button type="primary" @click="cancel">关 闭</el-button>
        </div>
      </template>
    </el-dialog>
    <!-- ========== end ========== -->
  </div>
</template>

<script setup name="Vm">
import { listVm, getVm, delVm, addVm, updateVm } from '@/api/manage/vm';
import { listVmType } from '@/api/manage/vmType';
import { listPartner } from '@/api/manage/partner';
import { loadAllParams } from '@/api/page';
import { listNode } from '@/api/manage/node';
import { listRegion } from '@/api/manage/region';
import { listPolicy } from '@/api/manage/policy';

const { proxy } = getCurrentInstance();

const vmList = ref([]);
const open = ref(false);
const loading = ref(true);
const showSearch = ref(true);
const ids = ref([]);
const single = ref(true);
const multiple = ref(true);
const total = ref(0);
const title = ref('');

const data = reactive({
  form: {},
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    innerCode: null,
    nodeId: null,
    businessType: null,
    regionId: null,
    partnerId: null,
    vmTypeId: null,
    vmStatus: null,
    runningStatus: null,
    policyId: null,
  },
  rules: {
    nodeId: [{ required: true, message: '点位Id不能为空', trigger: 'blur' }],
    vmTypeId: [
      { required: true, message: '设备型号不能为空', trigger: 'change' },
    ],
  },
});

const { queryParams, form, rules } = toRefs(data);

/** 查询设备管理列表 */
function getList() {
  loading.value = true;
  listVm(queryParams.value).then((response) => {
    vmList.value = response.rows;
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
    id: null,
    innerCode: null,
    channelMaxCapacity: null,
    nodeId: null,
    addr: null,
    lastSupplyTime: null,
    businessType: null,
    regionId: null,
    partnerId: null,
    vmTypeId: null,
    vmStatus: null,
    runningStatus: null,
    longitudes: null,
    latitude: null,
    clientId: null,
    policyId: null,
    createTime: null,
    updateTime: null,
  };
  proxy.resetForm('vmRef');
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
  ids.value = selection.map((item) => item.id);
  single.value = selection.length != 1;
  multiple.value = !selection.length;
}

/** 新增按钮操作 */
function handleAdd() {
  reset();
  open.value = true;
  title.value = '添加设备管理';
}

/** 查看详情操作 */
function getVmInfo(row) {
  reset();
  const _id = row.id || ids.value;
  getVm(_id).then((response) => {
    form.value = response.data || {};
    open.value = true;
    title.value = '设备详情';
  });
}

/** 提交按钮 */
function submitForm() {
  proxy.$refs['vmRef'].validate((valid) => {
    if (valid) {
      if (form.value.id != null) {
        updateVm(form.value).then((response) => {
          proxy.$modal.msgSuccess('修改成功');
          open.value = false;
          getList();
        });
      } else {
        addVm(form.value).then((response) => {
          proxy.$modal.msgSuccess('新增成功');
          open.value = false;
          getList();
        });
      }
    }
  });
}

/** 删除按钮操作 */
function handleDelete(row) {
  const _ids = row.id || ids.value;
  proxy.$modal
    .confirm('是否确认删除设备管理编号为"' + _ids + '"的数据项？')
    .then(function () {
      return delVm(_ids);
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
    'manage/vm/export',
    {
      ...queryParams.value,
    },
    `vm_${new Date().getTime()}.xlsx`
  );
}

/* ============================================================
 * id → 名称映射表
 *
 * 做法：列表接口拉回来后，一次性建好 { id: name } 的字典，
 * 模板里直接查表，O(1)，不用每次渲染遍历数组。
 *
 * 曾经踩的坑：模板里的 ref 会自动解包，把 ref 变量当参数传进函数
 * 拿到的是数组本身而不是 ref，再取 .value 就是 undefined。
 * 所以这里不再往函数里传 ref，只传 key，统一从 nameMaps 取。
 * ============================================================ */
const ALL_PARAMS = { pageNum: 1, pageSize: 1000 };

const nameMaps = reactive({
  vmType: {},
  node: {},
  region: {},
  partner: {},
  policy: {},
});

// 列表没准备好时，界面上显示这个状态，而不是静静的空着
const listState = reactive({
  vmType: '加载中',
  node: '加载中',
  region: '加载中',
  partner: '加载中',
  policy: '加载中',
});

// 兼容 { rows:[] } / { data:[] } / { data:{ rows:[] } } / 纯数组
function pickRows(res) {
  if (!res) return [];
  if (Array.isArray(res)) return res;
  if (Array.isArray(res.rows)) return res.rows;
  if (Array.isArray(res.list)) return res.list;
  if (Array.isArray(res.data)) return res.data;
  if (res.data && Array.isArray(res.data.rows)) return res.data.rows;
  if (res.data && Array.isArray(res.data.list)) return res.data.list;
  if (res.data && Array.isArray(res.data.data)) return res.data.data;
  return [];
}

// 取主键：优先 id，否则任意 xxxId
function pickId(row) {
  if (!row) return '';
  if (row.id !== null && row.id !== undefined && row.id !== '') {
    return String(row.id);
  }
  for (const k in row) {
    if (/Id$/.test(k) && row[k] !== null && row[k] !== undefined) {
      return String(row[k]);
    }
  }
  return '';
}

// 取名称：优先 name / xxxName，其次任意以 Name 结尾的字符串
function pickName(row) {
  if (!row) return '';
  const prefer = [
    'name',
    'nodeName',
    'regionName',
    'partnerName',
    'vmTypeName',
    'policyName',
  ];
  for (let i = 0; i < prefer.length; i++) {
    const v = row[prefer[i]];
    if (typeof v === 'string' && v) return v;
  }
  for (const k in row) {
    if (/name$/i.test(k) && typeof row[k] === 'string' && row[k]) {
      return row[k];
    }
  }
  return '';
}

// 统一加载 + 建映射
function loadNameMap(apiFn, key, label) {
  listState[key] = '加载中';
  apiFn({ ...loadAllParams, ...ALL_PARAMS })
    .then((response) => {
      const rows = pickRows(response);
      const map = {};
      rows.forEach((row) => {
        const id = pickId(row);
        const name = pickName(row);
        if (id) map[id] = name || id;
      });
      nameMaps[key] = map;
      listState[key] = rows.length ? '' : '接口返回空';
    })
    .catch((err) => {
      listState[key] = '接口请求失败';
      console.error('[设备详情] ' + label + ' 加载失败：', err);
    });
}

/**
 * 查名称
 * 返回顺序：映射表命中 → 列表异常状态 → 兜底显示 ID xx
 */
function nameOf(key, id) {
  if (id === null || id === undefined || id === '') return '--';
  const hit = (nameMaps[key] || {})[String(id)];
  if (hit) return hit;
  if (listState[key]) return listState[key];
  return 'ID ' + id;
}

/* 查询设备类型列表 */
function getVmTypeList() {
  loadNameMap(listVmType, 'vmType', '设备型号');
}
/* 查询合作商列表 */
function getPartnerList() {
  loadNameMap(listPartner, 'partner', '合作商');
}
/* 查询点位列表 */
function getNodeList() {
  loadNameMap(listNode, 'node', '点位');
}
/* 查询区域列表 */
function getRegionList() {
  loadNameMap(listRegion, 'region', '区域');
}
/* 查询策略列表 */
function getPolicyList() {
  loadNameMap(listPolicy, 'policy', '策略');
}

/* ========== 其他展示工具 ========== */

// 经纬度：Long 类型，0 表示没填过
function coordOf(kind) {
  const f = form.value || {};
  const keys =
    kind === 'lng'
      ? ['longitudes', 'longitude', 'lng', 'lon', 'long']
      : ['latitude', 'lat'];
  for (let i = 0; i < keys.length; i++) {
    const v = f[keys[i]];
    if (v === null || v === undefined || v === '') continue;
    if (Number(v) === 0) return '0（未设置）';
    return v;
  }
  return '--';
}

// 时间格式化，兼容 '2026-11-28T21:04:41.000+08:00' 这种 ISO 串
function fmtTime(v) {
  if (v === null || v === undefined || v === '') return '--';
  if (typeof v === 'string' && /^\d{4}-\d{2}-\d{2} \d{2}:\d{2}:\d{2}$/.test(v)) {
    return v;
  }
  try {
    const d = new Date(v);
    if (isNaN(d.getTime())) return String(v);
    const p = (n) => String(n).padStart(2, '0');
    return (
      d.getFullYear() +
      '-' +
      p(d.getMonth() + 1) +
      '-' +
      p(d.getDate()) +
      ' ' +
      p(d.getHours()) +
      ':' +
      p(d.getMinutes()) +
      ':' +
      p(d.getSeconds())
    );
  } catch (e) {
    return String(v);
  }
}

// runningStatus 是 JSON 字符串，安全解析（列表和详情共用）
function parseRunning(raw) {
  const s = raw === undefined ? form.value.runningStatus : raw;
  if (!s) return null;
  try {
    return typeof s === 'string' ? JSON.parse(s) : s;
  } catch (e) {
    return null;
  }
}

// 列表里显示「正常 / 异常」，不会再让 JSON.parse 抛错白屏
function runningText(raw) {
  const r = parseRunning(raw);
  return r && r.status === true ? '正常' : '异常';
}

// 设备是否正常
function isRunningOk() {
  const r = parseRunning();
  return !!(r && r.status === true);
}

// 异常时的附加信息（有就显示）
function runningRemark() {
  const r = parseRunning();
  if (!r || r.status === true) return '';
  return r.remark || r.msg || r.message || '';
}

// 商业类型：tb_vending_machine.business_type，按你库里 1=写字楼 起的映射
const BUSINESS_TYPE_MAP = {
  1: '写字楼',
  2: '商场',
  3: '学校',
  4: '医院',
  5: '交通枢纽',
  6: '工厂',
};
function businessTypeText(v) {
  if (v === null || v === undefined || v === '') return '--';
  return BUSINESS_TYPE_MAP[v] || String(v);
}

// 把原始数据复制到剪贴板
function copyRaw() {
  const text = JSON.stringify(form.value, null, 2);
  if (navigator.clipboard) {
    navigator.clipboard.writeText(text).then(
      () => proxy.$modal.msgSuccess('已复制'),
      () => proxy.$modal.msgError('复制失败，请打开控制台复制')
    );
  } else {
    console.log(text);
    proxy.$modal.msgWarning('浏览器不支持剪贴板，已打印到控制台');
  }
}

getNodeList();
getVmTypeList();
getPartnerList();
getRegionList();
getPolicyList();
getList();
</script>

<style lang="scss" scoped>
.vm-detail-form {
  padding: 0 6px;

  :deep(.el-form-item) {
    margin-bottom: 14px;
  }

  :deep(.el-form-item__label) {
    color: #909399;
    font-weight: 400;
  }

  :deep(.el-form-item__content) {
    color: #303133;
    word-break: break-all;
  }

  .addr-text {
    display: flex;
    align-items: flex-start;
    line-height: 1.5;

    .el-icon {
      margin-right: 4px;
      margin-top: 3px;
      color: #909399;
      flex-shrink: 0;
    }
  }
}
</style>
